package com.gestionStock.model;

import java.time.LocalDate;

public class EcritureMere {
    private Long id;
    private LocalDate date;
    private String libelle;
    private String journal;
    private Long mouvementId;

    public EcritureMere() {
    }

    public Long getId() {
        return id;
    }

    public LocalDate getDate() {
        return date;
    }

    public String getLibelle() {
        return libelle;
    }

    public String getJournal() {
        return journal;
    }

    public Long getMouvementId() {
        return mouvementId;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public void setLibelle(String libelle) {
        this.libelle = libelle;
    }

    public void setJournal(String journal) {
        this.journal = journal;
    }

    public void setMouvementId(Long mouvementId) {
        this.mouvementId = mouvementId;
    }
}
