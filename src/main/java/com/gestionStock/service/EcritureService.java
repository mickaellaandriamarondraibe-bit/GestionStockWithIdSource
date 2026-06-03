package com.gestionStock.service;

import com.gestionStock.dao.GenericDao;
import com.gestionStock.model.EcritureFille;
import com.gestionStock.model.EcritureMere;

import java.util.ArrayList;
import java.util.List;

public class EcritureService {

    private final GenericDao<EcritureMere> ecritureMereDao;
    private final GenericDao<EcritureFille> ecritureFilleDao;

    public EcritureService() {
        this.ecritureMereDao = new GenericDao<>(EcritureMere.class);
        this.ecritureFilleDao = new GenericDao<>(EcritureFille.class);
    }

    public List<EcritureMere> getToutesLesEcrituresMeres() throws Exception {
        return ecritureMereDao.findAll();
    }

    public List<EcritureFille> getToutesLesEcrituresFilles() throws Exception {
        return ecritureFilleDao.findAll();
    }

    public List<EcritureFille> getEcrituresFillesParEcritureMere(Long ecritureMereId) throws Exception {
        List<EcritureFille> resultat = new ArrayList<>();
        for (EcritureFille ecritureFille : ecritureFilleDao.findAll()) {
            if (ecritureMereId.equals(ecritureFille.getEcritureMereId())) {
                resultat.add(ecritureFille);
            }
        }
        return resultat;
    }
}
