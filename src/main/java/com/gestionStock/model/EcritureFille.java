package com.gestionStock.model;

import java.math.BigDecimal;

public class EcritureFille {
    private Long id;
    private Long ecritureMereId;
    private Integer compte;
    private String libelle;
    private BigDecimal debit;
    private BigDecimal credit;
    private Long mouvementId;

    public EcritureFille() {
    }

    public Long getId() {
        return id;
    }

    public Long getEcritureMereId() {
        return ecritureMereId;
    }

    public Integer getCompte() {
        return compte;
    }

    public String getLibelle() {
        return libelle;
    }

    public BigDecimal getDebit() {
        return debit;
    }

    public BigDecimal getCredit() {
        return credit;
    }

    public Long getMouvementId() {
        return mouvementId;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public void setEcritureMereId(Long ecritureMereId) {
        this.ecritureMereId = ecritureMereId;
    }

    public void setCompte(Integer compte) {
        this.compte = compte;
    }

    public void setLibelle(String libelle) {
        this.libelle = libelle;
    }

    public void setDebit(BigDecimal debit) {
        this.debit = debit;
    }

    public void setCredit(BigDecimal credit) {
        this.credit = credit;
    }

    public void setMouvementId(Long mouvementId) {
        this.mouvementId = mouvementId;
    }
}
