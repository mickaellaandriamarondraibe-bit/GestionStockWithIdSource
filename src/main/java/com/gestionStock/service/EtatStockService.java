package com.gestionStock.service;

import com.gestionStock.dao.GenericDao;
import com.gestionStock.dto.LigneStockGlobalDto;
import com.gestionStock.dto.LigneStockResteDto;
import com.gestionStock.model.Article;
import com.gestionStock.model.Methode;
import com.gestionStock.model.Mouvement;
import com.gestionStock.model.MouvementSource;
import com.gestionStock.model.TypeMouvement;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EtatStockService {

    private static final int CUMP_CALC_SCALE = 10;
    private static final int MONTANT_SCALE = 2;

    private final GenericDao<Mouvement> mouvementDao;
    private final GenericDao<MouvementSource> mouvementSourceDao;
    private final GenericDao<Article> articleDao;
    private final GenericDao<Methode> methodeDao;

    public EtatStockService() {
        this.mouvementDao = new GenericDao<>(Mouvement.class);
        this.mouvementSourceDao = new GenericDao<>(MouvementSource.class);
        this.articleDao = new GenericDao<>(Article.class);
        this.methodeDao = new GenericDao<>(Methode.class);
    }

    public List<Mouvement> getStockGlobalByDate(LocalDate dateLimite) throws Exception {
        List<Mouvement> mouvements = mouvementDao.findAll();
        List<Mouvement> result = new ArrayList<>();

        for (Mouvement mouvement : mouvements) {
            if (mouvement.getDateMouvement().isAfter(dateLimite)) {
                continue;
            }

            Mouvement dernier = findByArticleId(result, mouvement.getArticleId());

            if (dernier == null) {
                result.add(mouvement);
            } else if (isMouvementApres(dernier, mouvement)) {
                result.remove(dernier);
                result.add(mouvement);
            }
        }

        return result;
    }

    private boolean isMouvementApres(Mouvement dernier, Mouvement candidat) {
        int comparaisonDate = candidat.getDateMouvement().compareTo(dernier.getDateMouvement());
        if (comparaisonDate != 0) {
            return comparaisonDate > 0;
        }

        return candidat.getId() > dernier.getId();
    }

    private Mouvement findByArticleId(List<Mouvement> mouvements, Long articleId) {
        for (Mouvement mouvement : mouvements) {
            if (mouvement.getArticleId().equals(articleId)) {
                return mouvement;
            }
        }

        return null;
    }

    private List<Mouvement> getStockDetailByDate(Long articleId, LocalDate dateLimite) throws Exception {
        List<Mouvement> mouvements = mouvementDao.findAll();
        List<Mouvement> result = new ArrayList<>();

        for (Mouvement mouvement : mouvements) {
            if (mouvement.getArticleId().equals(articleId) && !mouvement.getDateMouvement().isAfter(dateLimite)) {
                result.add(mouvement);
            }
        }

        return result;
    }

    public List<LigneStockResteDto> getStockDetailLignesByDate(Long articleId, LocalDate dateLimite) throws Exception {
        List<Mouvement> mouvements = getStockDetailByDate(articleId, dateLimite);
        mouvements.sort(Comparator.comparing(Mouvement::getDateMouvement).thenComparing(Mouvement::getId));

        Article article = articleDao.findById(articleId);
        String libelleMethode = "";
        if (article != null && article.getMethodeId() != null) {
            Methode methode = methodeDao.findById(article.getMethodeId());
            if (methode != null && methode.getLibelle() != null) {
                libelleMethode = methode.getLibelle().trim().toUpperCase();
            }
        }

        if ("CUMP".equals(libelleMethode)) {
            EtatCump etatCump = calculerEtatCump(mouvements, articleId, dateLimite);
            if (etatCump == null || etatCump.stock.compareTo(BigDecimal.ZERO) <= 0) {
                return new ArrayList<>();
            }

            List<LigneStockResteDto> lignesCump = new ArrayList<>();
            lignesCump.add(new LigneStockResteDto(
                    etatCump.dateDernierMouvement,
                    etatCump.stock,
                    etatCump.cump,
                    etatCump.valeurStock
            ));
            return lignesCump;
        }

        List<Mouvement> entrees = new ArrayList<>();
        List<Mouvement> sorties = new ArrayList<>();
        for (Mouvement mouvement : mouvements) {
            if (mouvement.getTypeMouvement() == TypeMouvement.ENTREE) {
                entrees.add(mouvement);
            } else {
                sorties.add(mouvement);
            }
        }

        Map<Long, BigDecimal> restantParEntree = new HashMap<>();
        for (Mouvement entree : entrees) {
            restantParEntree.put(entree.getId(), entree.getQte());
        }

        Map<Long, List<MouvementSource>> sourcesParSortieId = new HashMap<>();
        for (MouvementSource source : mouvementSourceDao.findAll()) {
            Long sortieId = source.getMouvementSortieId();
            sourcesParSortieId.computeIfAbsent(sortieId, k -> new ArrayList<>()).add(source);
        }

        for (Mouvement sortie : sorties) {
            List<MouvementSource> sources = sourcesParSortieId.get(sortie.getId());
            if (sources != null && !sources.isEmpty()) {
                for (MouvementSource source : sources) {
                    BigDecimal restant = restantParEntree.getOrDefault(source.getMouvementEntreeId(), BigDecimal.ZERO);
                    restantParEntree.put(source.getMouvementEntreeId(), restant.subtract(source.getQteUtilisee()));
                }
                continue;
            }
            consommerSansSources(sortie.getQte(), entrees, restantParEntree, libelleMethode);
        }

        List<LigneStockResteDto> lignes = new ArrayList<>();
        for (Mouvement entree : entrees) {
            BigDecimal restant = restantParEntree.getOrDefault(entree.getId(), BigDecimal.ZERO);
            if (restant.compareTo(BigDecimal.ZERO) > 0) {
                lignes.add(new LigneStockResteDto(entree.getDateMouvement(), restant, entree.getPu()));
            }
        }
        lignes.sort(Comparator.comparing(LigneStockResteDto::getDateEntree));
        return lignes;
    }

    public List<LigneStockGlobalDto> getStockGlobalLignesByDate(LocalDate dateLimite) throws Exception {
        List<Mouvement> mouvements = getStockGlobalByDate(dateLimite);
        List<Mouvement> tousLesMouvements = mouvementDao.findAll();

        Map<Long, String> libelleArticleParId = new HashMap<>();
        for (Article article : articleDao.findAll()) {
            libelleArticleParId.put(article.getId(), article.getLibelle());
        }

        Map<Long, String> libelleMethodeParId = new HashMap<>();
        for (Methode methode : methodeDao.findAll()) {
            libelleMethodeParId.put(methode.getId(), methode.getLibelle());
        }

        List<LigneStockGlobalDto> lignes = new ArrayList<>();
        for (Mouvement mouvement : mouvements) {
            String methode = libelleMethodeParId.getOrDefault(mouvement.getMethodeId(), "#" + mouvement.getMethodeId());
            BigDecimal stock = mouvement.getStockApres();
            BigDecimal valeurStock = mouvement.getValeurStockApres();
            BigDecimal cump = mouvement.getCumpApres();
            LocalDate dateDernierMouvement = mouvement.getDateMouvement();

            if ("CUMP".equals(methode)) {
                EtatCump etatCump = calculerEtatCump(tousLesMouvements, mouvement.getArticleId(), dateLimite);
                if (etatCump != null) {
                    stock = etatCump.stock;
                    valeurStock = etatCump.valeurStock;
                    cump = etatCump.cump;
                    dateDernierMouvement = etatCump.dateDernierMouvement;
                }
            }

            lignes.add(new LigneStockGlobalDto(
                    libelleArticleParId.getOrDefault(mouvement.getArticleId(), "#" + mouvement.getArticleId()),
                    stock,
                    valeurStock,
                    cump,
                    methode,
                    dateDernierMouvement,
                    mouvement.getArticleId()
            ));
        }
        return lignes;
    }

    public BigDecimal sumValeurDuStock(List<LigneStockGlobalDto> lignes) {
        BigDecimal total = BigDecimal.ZERO;
        for (LigneStockGlobalDto ligne : lignes) {
            Object valeurObj = ligne.getValeurDuStock();
            if (valeurObj instanceof BigDecimal) {
                total = total.add((BigDecimal) valeurObj);
            } else if (valeurObj instanceof Number) {
                total = total.add(BigDecimal.valueOf(((Number) valeurObj).doubleValue()));
            }
        }
        return total;
    }

    private void consommerSansSources(
            BigDecimal qteSortie,
            List<Mouvement> entrees,
            Map<Long, BigDecimal> restantParEntree,
            String libelleMethode
    ) {
        List<Mouvement> ordre = new ArrayList<>(entrees);
        if ("LIFO".equals(libelleMethode)) {
            ordre.sort(Comparator.comparing(Mouvement::getDateMouvement).thenComparing(Mouvement::getId).reversed());
        } else {
            ordre.sort(Comparator.comparing(Mouvement::getDateMouvement).thenComparing(Mouvement::getId));
        }

        BigDecimal resteASoustraire = qteSortie;
        for (Mouvement entree : ordre) {
            if (resteASoustraire.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal restant = restantParEntree.getOrDefault(entree.getId(), BigDecimal.ZERO);
            if (restant.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            BigDecimal consommee = restant.min(resteASoustraire);
            restantParEntree.put(entree.getId(), restant.subtract(consommee));
            resteASoustraire = resteASoustraire.subtract(consommee);
        }
    }

    private EtatCump calculerEtatCump(List<Mouvement> mouvements, Long articleId, LocalDate dateLimite) {
        List<Mouvement> mouvementsArticle = new ArrayList<>();
        for (Mouvement mouvement : mouvements) {
            if (articleId.equals(mouvement.getArticleId()) && !mouvement.getDateMouvement().isAfter(dateLimite)) {
                mouvementsArticle.add(mouvement);
            }
        }

        if (mouvementsArticle.isEmpty()) {
            return null;
        }

        mouvementsArticle.sort(Comparator.comparing(Mouvement::getDateMouvement).thenComparing(Mouvement::getId));

        BigDecimal stock = BigDecimal.ZERO;
        BigDecimal valeurStock = BigDecimal.ZERO;
        BigDecimal cump = BigDecimal.ZERO;
        LocalDate dateDernierMouvement = null;

        for (Mouvement mouvement : mouvementsArticle) {
            if (mouvement.getTypeMouvement() == TypeMouvement.ENTREE) {
                stock = stock.add(mouvement.getQte());
                valeurStock = valeurStock.add(mouvement.getQte().multiply(mouvement.getPu()));
                cump = stock.compareTo(BigDecimal.ZERO) == 0
                        ? BigDecimal.ZERO
                        : valeurStock.divide(stock, CUMP_CALC_SCALE, RoundingMode.HALF_UP);
            } else {
                BigDecimal valeurSortie = mouvement.getQte().multiply(cump);
                stock = stock.subtract(mouvement.getQte());
                valeurStock = valeurStock.subtract(valeurSortie);
            }

            dateDernierMouvement = mouvement.getDateMouvement();
        }

        return new EtatCump(
                dateDernierMouvement,
                arrondirMontant(stock),
                arrondirMontant(valeurStock),
                arrondirMontant(cump)
        );
    }

    private BigDecimal arrondirMontant(BigDecimal valeur) {
        return valeur.setScale(MONTANT_SCALE, RoundingMode.HALF_UP);
    }

    private static class EtatCump {
        private final LocalDate dateDernierMouvement;
        private final BigDecimal stock;
        private final BigDecimal valeurStock;
        private final BigDecimal cump;

        private EtatCump(LocalDate dateDernierMouvement, BigDecimal stock, BigDecimal valeurStock, BigDecimal cump) {
            this.dateDernierMouvement = dateDernierMouvement;
            this.stock = stock;
            this.valeurStock = valeurStock;
            this.cump = cump;
        }
    }
}
