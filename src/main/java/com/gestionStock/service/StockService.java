package com.gestionStock.service;

import com.gestionStock.dao.GenericDao;
import com.gestionStock.model.Article;
import com.gestionStock.model.EcritureFille;
import com.gestionStock.model.EcritureMere;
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

public class StockService {

    private static final int CUMP_CALC_SCALE = 10;
    private static final int MONTANT_SCALE = 2;
    private static final String JOURNAL_STOCK = "STK";
    private static final int COMPTE_STOCK = 3;
    private static final int COMPTE_FOURNISSEUR = 401;
    private static final int COMPTE_CHARGE = 6;

    private final GenericDao<Mouvement> mouvementDao;
    private final GenericDao<MouvementSource> mouvementSourceDao;
    private final GenericDao<Methode> methodeDao;
    private final GenericDao<EcritureMere> ecritureMereDao;
    private final GenericDao<EcritureFille> ecritureFilleDao;

    public StockService() {
        this.mouvementDao = new GenericDao<>(Mouvement.class);
        this.mouvementSourceDao = new GenericDao<>(MouvementSource.class);
        this.methodeDao = new GenericDao<>(Methode.class);
        this.ecritureMereDao = new GenericDao<>(EcritureMere.class);
        this.ecritureFilleDao = new GenericDao<>(EcritureFille.class);
    }

    public Mouvement enregistrerEntree(Article article, LocalDate date, BigDecimal qte, BigDecimal pu) throws Exception {
        if (article.getMethodeId() == null) {
            throw new IllegalArgumentException("Aucune methode definie pour cet article.");
        }

        Mouvement dernier = getDernierMouvement(article, date);

        BigDecimal ancienStock = getStockApres(dernier);
        BigDecimal ancienneValeurStock = getValeurStockApres(dernier);

        BigDecimal valeur = qte.multiply(pu);
        BigDecimal stockApres = ancienStock.add(qte);
        BigDecimal valeurStockApres = ancienneValeurStock.add(valeur);

        BigDecimal cumpApres = valeurStockApres.divide(
                stockApres,
                2,
                RoundingMode.HALF_UP    
        );

        Mouvement mouvement = new Mouvement();
        mouvement.setArticleId(article.getId());
        mouvement.setMethodeId(article.getMethodeId());
        mouvement.setDateMouvement(date);
        mouvement.setTypeMouvement(TypeMouvement.ENTREE);
        mouvement.setQte(qte);
        mouvement.setPu(pu);
        mouvement.setValeur(valeur);
        mouvement.setStockApres(stockApres);
        mouvement.setValeurStockApres(valeurStockApres);
        mouvement.setCumpApres(cumpApres);

        Mouvement saved = mouvementDao.save(mouvement);
        if (isMethodeCump(article.getMethodeId())) {
            recalculerMouvementsCumpArticle(article.getId());
            saved = mouvementDao.findById(saved.getId());
        }
        genererEcriture(saved, article);
        return saved;
    }

    public Mouvement enregistrerSortie( Article article, LocalDate date, BigDecimal qte) throws Exception {

    Mouvement dernier = getDernierMouvement(article, date);

    if (dernier == null) {
        throw new IllegalArgumentException("Aucun stock disponible pour cet article.");
    }

    BigDecimal ancienStock = dernier.getStockApres();
    BigDecimal ancienneValeurStock = dernier.getValeurStockApres();
    BigDecimal dernierCump = dernier.getCumpApres();

    if (qte.compareTo(ancienStock) > 0) {
        throw new IllegalArgumentException("Stock insuffisant.");
    }

    BigDecimal pu;
    BigDecimal valeur;
    List<MouvementSource> sources = new ArrayList<>();

    Long methode = article.getMethodeId();
    if (methode == null) {
        throw new IllegalArgumentException("Aucune methode definie pour cet article.");
    }
    Methode methodeEntity = methodeDao.findById(methode);
    if (methodeEntity == null) {
        throw new IllegalArgumentException("Methode introuvable pour cet article.");
    }
    String libelleMethode = methodeEntity.getLibelle();
    
            if ("FIFO".equals(libelleMethode)) {
                    valeur = methode(article.getId(), qte, true, sources);
                    pu = valeur.divide(qte, 2, RoundingMode.HALF_UP);
            } 
            else if ("LIFO".equals(libelleMethode)) {
                    valeur = methode(article.getId(), qte, false, sources);
                    pu = valeur.divide(qte, 2, RoundingMode.HALF_UP);
            } 
            else {
                    pu = dernierCump;
                    valeur = qte.multiply(pu);
                    // Pour tracer chaque sortie, on enregistre aussi les sources (consommation FIFO).
                    methode(article.getId(), qte, true, sources);
            }

    BigDecimal stockApres = ancienStock.subtract(qte);
    BigDecimal valeurStockApres = ancienneValeurStock.subtract(valeur);

    BigDecimal cumpApres;

    if ("CUMP".equals(libelleMethode)) {
        cumpApres = dernierCump;
    } else {
        cumpApres = stockApres.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO
                : valeurStockApres.divide(stockApres, 2, RoundingMode.HALF_UP);
    }

    Mouvement mouvement = new Mouvement();
    mouvement.setArticleId(article.getId());
    mouvement.setMethodeId(methode);
    mouvement.setDateMouvement(date);
    mouvement.setTypeMouvement(TypeMouvement.SORTIE);
    mouvement.setQte(qte);
    mouvement.setPu(pu);
    mouvement.setValeur(valeur);
    mouvement.setStockApres(stockApres);
    mouvement.setValeurStockApres(valeurStockApres);
    mouvement.setCumpApres(cumpApres);

    Mouvement sortie = mouvementDao.save(mouvement);
    for (MouvementSource source : sources) {
        source.setMouvementSortieId(sortie.getId());
        mouvementSourceDao.save(source);
    }
    if (isMethodeCump(article.getMethodeId())) {
        recalculerMouvementsCumpArticle(article.getId());
        sortie = mouvementDao.findById(sortie.getId());
    }
    genererEcriture(sortie, article);
    return sortie;
}



    private Mouvement getDernierMouvement(Article article, LocalDate date) throws Exception {
        return mouvementDao.getDernierMouvementArticleAvantOuALaDate(article.getId(), date);
    }

    private BigDecimal methode(Long articleId, BigDecimal qteSortie, boolean fifo, List<MouvementSource> sources) throws Exception {
        BigDecimal qteRestante = qteSortie;
        BigDecimal valeur = BigDecimal.ZERO;
        List<Long> idsExclus = new ArrayList<>();
        Map<Long, BigDecimal> restantParEntree = new HashMap<>();

        while (!verificationQte(qteRestante)) {
            Mouvement articleRef = fifo ? mouvementDao.getPlusAncienArticle(articleId, idsExclus)  : mouvementDao.getPlusRecentArticle(articleId, idsExclus);

            if (articleRef == null) {
                throw new IllegalArgumentException("Stock insuffisant.");
            }

            BigDecimal qteDisponible = restantParEntree.getOrDefault(articleRef.getId(), articleRef.getQte());
            if (qteDisponible.compareTo(BigDecimal.ZERO) <= 0) {
                idsExclus.add(articleRef.getId());
                continue;
            }
            
            BigDecimal qteConsommee = soustraireQte(articleRef.getId(), qteRestante, qteDisponible, restantParEntree);
            BigDecimal valeurUtilisee = qteConsommee.multiply(articleRef.getPu());
            valeur = valeur.add(valeurUtilisee);
            MouvementSource source = new MouvementSource();
            source.setMouvementEntreeId(articleRef.getId());
            source.setQteUtilisee(qteConsommee);
            source.setPuUtilise(articleRef.getPu());
            source.setValeurUtilisee(valeurUtilisee);
            sources.add(source);
            qteRestante = qteRestante.subtract(qteConsommee);

            if (restantParEntree.get(articleRef.getId()).compareTo(BigDecimal.ZERO) <= 0) {
                idsExclus.add(articleRef.getId());
            }
        }

        return valeur;
    }

    private BigDecimal soustraireQte(
            Long entreeId,
            BigDecimal qteSortieRestante,
            BigDecimal qteDisponible,
            Map<Long, BigDecimal> restantParEntree
    ) {
        BigDecimal qteConsommee = qteDisponible.min(qteSortieRestante);
        restantParEntree.put(entreeId, qteDisponible.subtract(qteConsommee));
        return qteConsommee;
    }

    private boolean verificationQte(BigDecimal qteSortieRestante) {
        return qteSortieRestante.compareTo(BigDecimal.ZERO) <= 0;
    }

    private boolean isMethodeCump(Long methodeId) throws Exception {
        if (methodeId == null) {
            return false;
        }
        Methode methode = methodeDao.findById(methodeId);
        return methode != null && "CUMP".equals(methode.getLibelle());
    }

    private void recalculerMouvementsCumpArticle(Long articleId) throws Exception {
        List<Mouvement> tous = mouvementDao.findAll();
        List<Mouvement> mouvementsArticle = new ArrayList<>();

        for (Mouvement mouvement : tous) {
            if (articleId.equals(mouvement.getArticleId())) {
                mouvementsArticle.add(mouvement);
            }
        }

        if (mouvementsArticle.isEmpty()) {
            return;
        }

        mouvementsArticle.sort(
                Comparator.comparing(Mouvement::getDateMouvement)
                        .thenComparing(Mouvement::getId)
        );

        BigDecimal stock = BigDecimal.ZERO;
        BigDecimal valeurStock = BigDecimal.ZERO;
        BigDecimal cumpCourant = BigDecimal.ZERO;

        for (Mouvement mouvement : mouvementsArticle) {
            if (mouvement.getTypeMouvement() == TypeMouvement.ENTREE) {
                BigDecimal valeur = mouvement.getQte().multiply(mouvement.getPu());
                stock = stock.add(mouvement.getQte());
                valeurStock = valeurStock.add(valeur);
                cumpCourant = stock.compareTo(BigDecimal.ZERO) == 0
                        ? BigDecimal.ZERO
                        : valeurStock.divide(stock, CUMP_CALC_SCALE, RoundingMode.HALF_UP);

                mouvement.setValeur(arrondirMontant(valeur));
                mouvement.setStockApres(stock);
                mouvement.setValeurStockApres(arrondirMontant(valeurStock));
                mouvement.setCumpApres(arrondirMontant(cumpCourant));
            } else {
                BigDecimal puSortie = cumpCourant;
                BigDecimal valeurSortie = mouvement.getQte().multiply(puSortie);
                stock = stock.subtract(mouvement.getQte());
                valeurStock = valeurStock.subtract(valeurSortie);

                mouvement.setPu(arrondirMontant(puSortie));
                mouvement.setValeur(arrondirMontant(valeurSortie));
                mouvement.setStockApres(stock);
                mouvement.setValeurStockApres(arrondirMontant(valeurStock));
                mouvement.setCumpApres(arrondirMontant(cumpCourant));
            }

            mouvementDao.update(mouvement);
        }
    }

    private BigDecimal arrondirMontant(BigDecimal valeur) {
        return valeur.setScale(MONTANT_SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal getStockApres(Mouvement mouvement) {
        if (mouvement == null) {
            return BigDecimal.ZERO;
        }

        return mouvement.getStockApres();
    }

    private BigDecimal getValeurStockApres(Mouvement mouvement) {
        if (mouvement == null) {
            return BigDecimal.ZERO;
        }

        return mouvement.getValeurStockApres();
    }
    private EcritureMere genererEcriture(Mouvement mouvement, Article article) throws Exception {
        if (mouvement == null || mouvement.getId() == null) {
            return null;
        }

        EcritureMere ecritureMere = new EcritureMere();
        ecritureMere.setDate(mouvement.getDateMouvement());
        ecritureMere.setJournal(JOURNAL_STOCK);
        ecritureMere.setMouvementId(mouvement.getId());
        ecritureMere.setLibelle(construireLibelleEcriture(mouvement, article));
        ecritureMere = ecritureMereDao.save(ecritureMere);

        BigDecimal montant = arrondirMontant(mouvement.getValeur());
        boolean estEntree = mouvement.getTypeMouvement() == TypeMouvement.ENTREE;

        EcritureFille ligneStock = new EcritureFille();
        ligneStock.setEcritureMereId(ecritureMere.getId());
        ligneStock.setMouvementId(mouvement.getId());
        ligneStock.setCompte(COMPTE_STOCK);
        ligneStock.setLibelle("Stock - " + article.getLibelle());
        ligneStock.setDebit(estEntree ? montant : BigDecimal.ZERO);
        ligneStock.setCredit(estEntree ? BigDecimal.ZERO : montant);
        ecritureFilleDao.save(ligneStock);

        EcritureFille ligneVariation = new EcritureFille();
        ligneVariation.setEcritureMereId(ecritureMere.getId());
        ligneVariation.setMouvementId(mouvement.getId());
        ligneVariation.setCompte(estEntree ? COMPTE_FOURNISSEUR : COMPTE_CHARGE);
        ligneVariation.setLibelle(estEntree? "Fournisseur - " + article.getLibelle() : "Charge - " + article.getLibelle());
        ligneVariation.setDebit(estEntree ? BigDecimal.ZERO : montant);
        ligneVariation.setCredit(estEntree ? montant : BigDecimal.ZERO);
        ecritureFilleDao.save(ligneVariation);

        return ecritureMere;
    }

    private String construireLibelleEcriture(Mouvement mouvement, Article article) {
        return "Mouvement "
                + mouvement.getTypeMouvement().name()
                + " - "
                + article.getLibelle()
                + " - Qte "
                + mouvement.getQte();
    }

}
