package com.gestionStock.ui;

import com.gestionStock.model.EcritureFille;
import com.gestionStock.model.EcritureMere;
import com.gestionStock.service.EcritureService;
import com.gestionStock.ui.generic.FabriqueBouton;
import com.gestionStock.ui.generic.FabriqueTableau;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.List;

public class EcritureFrame extends JFrame {

    private final EcritureService ecritureService;
    private final JPanel panneauTableauMeres;
    private final JPanel panneauTableauFilles;
    private final JLabel labelFiltre;

    private List<EcritureMere> ecrituresMeres;
    private List<EcritureFille> ecrituresFilles;

    public EcritureFrame() {
        this.ecritureService = new EcritureService();

        setTitle("Liste des Ecritures");
        setSize(1100, 650);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        JPanel panneauHaut = new JPanel();
        panneauHaut.add(FabriqueBouton.creer("Actualiser", e -> chargerDonnees()));
        panneauHaut.add(FabriqueBouton.creer("Tout afficher", e -> afficherToutesLesFilles()));

        labelFiltre = new JLabel("Lignes affichees : toutes");
        panneauHaut.add(labelFiltre);

        panneauTableauMeres = new JPanel(new BorderLayout());
        panneauTableauFilles = new JPanel(new BorderLayout());

        JPanel panneauCentral = new JPanel(new GridLayout(2, 1, 0, 12));
        panneauCentral.add(panneauTableauMeres);
        panneauCentral.add(panneauTableauFilles);

        add(panneauHaut, BorderLayout.NORTH);
        add(panneauCentral, BorderLayout.CENTER);

        chargerDonnees();
    }

    private void chargerDonnees() {
        try {
            ecrituresMeres = ecritureService.getToutesLesEcrituresMeres();
            ecrituresFilles = ecritureService.getToutesLesEcrituresFilles();
            afficherTableauMeres();
            afficherTableauFilles(ecrituresFilles);
            labelFiltre.setText("Lignes affichees : toutes");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void afficherTableauMeres() {
        JTable tableau = FabriqueTableau.creerDepuisDonneesEtGetters(
                ecrituresMeres,
                EcritureMere.class,
                "getId",
                "getDate",
                "getLibelle",
                "getJournal",
                "getMouvementId"
        );
        tableau.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableau.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) {
                return;
            }
            int ligne = tableau.getSelectedRow();
            if (ligne < 0 || ecrituresMeres == null || ligne >= ecrituresMeres.size()) {
                return;
            }
            EcritureMere ecritureMere = ecrituresMeres.get(ligne);
            filtrerFilles(ecritureMere);
        });

        panneauTableauMeres.removeAll();
        panneauTableauMeres.add(new JLabel("Ecritures meres"), BorderLayout.NORTH);
        panneauTableauMeres.add(new JScrollPane(tableau), BorderLayout.CENTER);
        panneauTableauMeres.revalidate();
        panneauTableauMeres.repaint();
    }

    private void filtrerFilles(EcritureMere ecritureMere) {
        try {
            List<EcritureFille> filles = ecritureService.getEcrituresFillesParEcritureMere(ecritureMere.getId());
            afficherTableauFilles(filles);
            labelFiltre.setText("Lignes affichees : ecriture mere #" + ecritureMere.getId());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void afficherToutesLesFilles() {
        afficherTableauFilles(ecrituresFilles);
        labelFiltre.setText("Lignes affichees : toutes");
    }

    private void afficherTableauFilles(List<EcritureFille> filles) {
        JTable tableau = FabriqueTableau.creerDepuisDonneesEtGetters(
                filles,
                EcritureFille.class,
                "getId",
                "getEcritureMereId",
                "getCompte",
                "getLibelle",
                "getDebit",
                "getCredit",
                "getMouvementId"
        );

        panneauTableauFilles.removeAll();
        panneauTableauFilles.add(new JLabel("Ecritures filles"), BorderLayout.NORTH);
        panneauTableauFilles.add(new JScrollPane(tableau), BorderLayout.CENTER);
        panneauTableauFilles.revalidate();
        panneauTableauFilles.repaint();
    }
}
