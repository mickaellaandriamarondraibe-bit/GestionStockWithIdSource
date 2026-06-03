DROP TABLE IF EXISTS ecriture_fille CASCADE;
DROP TABLE IF EXISTS ecriture_mere CASCADE;
DROP TABLE IF EXISTS mouvement_source CASCADE;
DROP TABLE IF EXISTS mouvement CASCADE;
DROP TABLE IF EXISTS article CASCADE;
DROP TABLE IF EXISTS methode CASCADE;
DROP TYPE IF EXISTS type_mouvement CASCADE;

CREATE TYPE type_mouvement AS ENUM ('ENTREE', 'SORTIE');

CREATE TABLE methode (
    id BIGSERIAL PRIMARY KEY,
    libelle VARCHAR(50) NOT NULL UNIQUE
);

CREATE TABLE article (
    id BIGSERIAL PRIMARY KEY,
    libelle VARCHAR(255) NOT NULL,
    methode_id BIGINT NOT NULL REFERENCES methode(id)
);

CREATE TABLE mouvement (
    id BIGSERIAL PRIMARY KEY,

    article_id BIGINT NOT NULL REFERENCES article(id),
    methode_id BIGINT NOT NULL REFERENCES methode(id),

    date_mouvement DATE NOT NULL,
    type_mouvement type_mouvement NOT NULL,

    qte NUMERIC(15,2) NOT NULL,
    pu NUMERIC(15,2) NOT NULL,
    valeur NUMERIC(15,2) NOT NULL,

    stock_apres NUMERIC(15,2) NOT NULL,
    valeur_stock_apres NUMERIC(15,2) NOT NULL,
    cump_apres NUMERIC(15,2)
);

CREATE TABLE mouvement_source (
    id BIGSERIAL PRIMARY KEY,

    mouvement_sortie_id BIGINT NOT NULL REFERENCES mouvement(id),
    mouvement_entree_id BIGINT NOT NULL REFERENCES mouvement(id),

    qte_utilisee NUMERIC(15,2) NOT NULL,
    pu_utilise NUMERIC(15,2) NOT NULL,
    valeur_utilisee NUMERIC(15,2) NOT NULL
);

CREATE TABLE ecriture_mere (
    id BIGSERIAL PRIMARY KEY,
    date DATE NOT NULL,
    libelle VARCHAR(255) NOT NULL,
    journal VARCHAR(50) NOT NULL,
    mouvement_id BIGINT NOT NULL UNIQUE REFERENCES mouvement(id) ON DELETE CASCADE
);

CREATE TABLE ecriture_fille (
    id BIGSERIAL PRIMARY KEY,
    ecriture_mere_id BIGINT NOT NULL REFERENCES ecriture_mere(id) ON DELETE CASCADE,
    compte INTEGER NOT NULL,
    libelle VARCHAR(255) NOT NULL,
    debit NUMERIC(15,2) NOT NULL DEFAULT 0,
    credit NUMERIC(15,2) NOT NULL DEFAULT 0,
    mouvement_id BIGINT NOT NULL REFERENCES mouvement(id) ON DELETE CASCADE
);

INSERT INTO methode(libelle) VALUES
('FIFO'),
('LIFO'),
('CUMP');

INSERT INTO article(id, libelle, methode_id) VALUES
(1, 'Biscuit', 1),
(2, 'Bonbon', 2),
(3, 'Soda', 3);

INSERT INTO mouvement (
    id, article_id, methode_id, date_mouvement, type_mouvement,
    qte, pu, valeur, stock_apres, valeur_stock_apres, cump_apres
) VALUES
(1, 1, 1, '2026-05-01', 'ENTREE', 100.00, 500.00, 50000.00, 100.00, 50000.00, 500.00),
(2, 1, 1, '2026-05-03', 'ENTREE', 80.00, 550.00, 44000.00, 180.00, 94000.00, 522.22),
(3, 1, 1, '2026-05-05', 'ENTREE', 60.00, 600.00, 36000.00, 240.00, 130000.00, 541.67),
(4, 2, 2, '2026-05-01', 'ENTREE', 200.00, 50.00, 10000.00, 200.00, 10000.00, 50.00),
(5, 2, 2, '2026-05-03', 'ENTREE', 150.00, 55.00, 8250.00, 350.00, 18250.00, 52.14),
(6, 2, 2, '2026-05-05', 'ENTREE', 100.00, 60.00, 6000.00, 450.00, 24250.00, 53.89),
(7, 3, 3, '2026-05-01', 'ENTREE', 50.00, 1200.00, 60000.00, 50.00, 60000.00, 1200.00),
(8, 3, 3, '2026-05-03', 'ENTREE', 40.00, 1250.00, 50000.00, 90.00, 110000.00, 1222.22),
(9, 3, 3, '2026-05-20', 'ENTREE', 60.00, 600.00, 36000.00, 120.00, 109333.33, 911.11),
(10, 1, 1, '2026-05-20', 'SORTIE', 150.00, 516.67, 77500.00, 90.00, 52500.00, 583.33),
(11, 2, 2, '2026-05-20', 'SORTIE', 180.00, 57.78, 10400.00, 270.00, 13850.00, 51.30),
(12, 3, 3, '2026-05-05', 'SORTIE', 30.00, 1222.22, 36666.67, 60.00, 73333.33, 1222.22);

INSERT INTO mouvement_source (
    id, mouvement_sortie_id, mouvement_entree_id, qte_utilisee, pu_utilise, valeur_utilisee
) VALUES
(1, 10, 1, 100.00, 500.00, 50000.00),
(2, 10, 2, 50.00, 550.00, 27500.00),
(3, 11, 6, 100.00, 60.00, 6000.00),
(4, 11, 5, 80.00, 55.00, 4400.00),
(5, 12, 7, 30.00, 1200.00, 36000.00);


ALTER TABLE mouvement_source DROP CONSTRAINT mouvement_source_mouvement_sortie_id_fkey;
ALTER TABLE mouvement_source DROP CONSTRAINT mouvement_source_mouvement_entree_id_fkey;

ALTER TABLE mouvement_source
  ADD CONSTRAINT mouvement_source_mouvement_sortie_id_fkey
  FOREIGN KEY (mouvement_sortie_id) REFERENCES mouvement(id) ON DELETE CASCADE;

ALTER TABLE mouvement_source
  ADD CONSTRAINT mouvement_source_mouvement_entree_id_fkey
  FOREIGN KEY (mouvement_entree_id) REFERENCES mouvement(id) ON DELETE CASCADE;

SELECT setval('methode_id_seq', (SELECT MAX(id) FROM methode));
SELECT setval('article_id_seq', (SELECT MAX(id) FROM article));
SELECT setval('mouvement_id_seq', (SELECT MAX(id) FROM mouvement));
SELECT setval('mouvement_source_id_seq', (SELECT MAX(id) FROM mouvement_source));
SELECT setval('ecriture_mere_id_seq', (SELECT MAX(id) FROM ecriture_mere));
SELECT setval('ecriture_fille_id_seq', (SELECT MAX(id) FROM ecriture_fille));
