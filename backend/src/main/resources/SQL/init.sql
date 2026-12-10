-- Antons Skafferi: fresh installation and in-place upgrade.
-- Menu schema
CREATE DATABASE IF NOT EXISTS restaurant_db CHARACTER SET utf8mb4;
USE restaurant_db;

CREATE TABLE IF NOT EXISTS meny_kategorier (
    id INT AUTO_INCREMENT PRIMARY KEY,
    namn VARCHAR(100) NOT NULL UNIQUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Same primary key, name and price as origin/database.
CREATE TABLE IF NOT EXISTS meny_ratter (
    id INT AUTO_INCREMENT PRIMARY KEY,
    namn VARCHAR(100) NOT NULL,
    pris INT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Upgrade the original table in place. Legacy dishes can be categorized later.
DROP PROCEDURE IF EXISTS uppgradera_servitrismeny;
DELIMITER //
CREATE PROCEDURE uppgradera_servitrismeny()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'meny_ratter' AND COLUMN_NAME = 'beskrivning'
    ) THEN
        ALTER TABLE meny_ratter ADD beskrivning VARCHAR(255) CHARACTER SET utf8mb4;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'meny_ratter' AND COLUMN_NAME = 'kategori_id'
    ) THEN
        ALTER TABLE meny_ratter ADD kategori_id INT;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'meny_ratter' AND COLUMN_NAME = 'kategori_id'
            AND REFERENCED_TABLE_NAME = 'meny_kategorier' AND REFERENCED_COLUMN_NAME = 'id'
    ) THEN
        ALTER TABLE meny_ratter ADD CONSTRAINT fk_meny_ratter_kategori
            FOREIGN KEY (kategori_id) REFERENCES meny_kategorier(id);
    END IF;
END//
DELIMITER ;
CALL uppgradera_servitrismeny();
DROP PROCEDURE uppgradera_servitrismeny;

CREATE TABLE IF NOT EXISTS ratt_stekgrader (
    ratt_id INT NOT NULL,
    namn VARCHAR(100) NOT NULL,
    PRIMARY KEY (ratt_id, namn),
    FOREIGN KEY (ratt_id) REFERENCES meny_ratter(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ratt_tillbehor (
    ratt_id INT NOT NULL,
    namn VARCHAR(100) NOT NULL,
    PRIMARY KEY (ratt_id, namn),
    FOREIGN KEY (ratt_id) REFERENCES meny_ratter(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Import bookkeeping. A renamed dish retains its identity when the seed is rerun.
CREATE TABLE IF NOT EXISTS servitrismeny_import (
    layout_kod VARCHAR(12) PRIMARY KEY,
    ratt_id INT NOT NULL UNIQUE,
    FOREIGN KEY (ratt_id) REFERENCES meny_ratter(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Tables, visits, orders and kitchen tickets
CREATE TABLE IF NOT EXISTS bord (
    nr INT PRIMARY KEY,
    platser INT NOT NULL
) ENGINE=InnoDB;

INSERT INTO bord (nr, platser) VALUES
    (1,2),(2,4),(3,2),(4,4),(5,4),(6,2),(7,6),(8,4),(9,2),(10,4),(11,4),(12,6)
ON DUPLICATE KEY UPDATE nr = bord.nr;

CREATE TABLE IF NOT EXISTS bordsbesok (
    id INT AUTO_INCREMENT PRIMARY KEY,
    bord_nr INT NOT NULL,
    startad_tid TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    avslutad_tid TIMESTAMP(6) NULL,
    gastnamn VARCHAR(100),
    gastantal INT NOT NULL,
    aktivt_bord INT GENERATED ALWAYS AS (CASE WHEN avslutad_tid IS NULL THEN bord_nr END) STORED,
    UNIQUE KEY uq_bordsbesok_aktivt_bord (aktivt_bord),
    FOREIGN KEY (bord_nr) REFERENCES bord(nr)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Original table from database. Older rows may lack a visit and are retained.
CREATE TABLE IF NOT EXISTS bestallningar (
    id INT AUTO_INCREMENT PRIMARY KEY,
    bord_nr INT NOT NULL,
    skapad_tid TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB;

DROP PROCEDURE IF EXISTS uppgradera_servitrisbestallningar;
DELIMITER //
CREATE PROCEDURE uppgradera_servitrisbestallningar()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'bestallningar' AND COLUMN_NAME = 'besok_id'
    ) THEN
        ALTER TABLE bestallningar ADD besok_id INT,
            ADD FOREIGN KEY (besok_id) REFERENCES bordsbesok(id);
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'bestallningar' AND COLUMN_NAME = 'status'
    ) THEN
        ALTER TABLE bestallningar ADD status VARCHAR(16) NOT NULL DEFAULT 'SPARAD';
    END IF;
END//
DELIMITER ;
CALL uppgradera_servitrisbestallningar();
DROP PROCEDURE uppgradera_servitrisbestallningar;

CREATE TABLE IF NOT EXISTS bestallningsrader (
    id INT AUTO_INCREMENT PRIMARY KEY,
    bestallning_id INT NOT NULL,
    ratt_id INT NOT NULL,
    namn VARCHAR(100) NOT NULL,
    kategori VARCHAR(100) NOT NULL,
    antal INT NOT NULL CHECK (antal BETWEEN 1 AND 99),
    enhetspris INT NOT NULL CHECK (enhetspris >= 0),
    stekgrad VARCHAR(100),
    tillbehor VARCHAR(100),
    kommentar VARCHAR(500),
    FOREIGN KEY (bestallning_id) REFERENCES bestallningar(id),
    FOREIGN KEY (ratt_id) REFERENCES meny_ratter(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS kokslappar (
    id VARCHAR(40) PRIMARY KEY,
    bestallning_id INT NOT NULL,
    rattgang VARCHAR(16) NOT NULL,
    status VARCHAR(8) NOT NULL DEFAULT 'LAGA' CHECK (status IN ('LAGA','KLAR')),
    klar_tid TIMESTAMP(6) NULL,
    UNIQUE KEY uq_kokslapp_rattgang (bestallning_id, rattgang),
    FOREIGN KEY (bestallning_id) REFERENCES bestallningar(id)
) ENGINE=InnoDB;

-- The request key is locked before checking or creating its order.
CREATE TABLE IF NOT EXISTS bestallningsanrop (
    request_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    innehall MEDIUMTEXT NOT NULL,
    bestallning_id INT UNIQUE,
    FOREIGN KEY (bestallning_id) REFERENCES bestallningar(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Import the 13 layout menu items
SET NAMES utf8mb4;

CREATE TEMPORARY TABLE layout_meny (
    kod VARCHAR(12) PRIMARY KEY,
    kategori VARCHAR(100) NOT NULL,
    namn VARCHAR(100) NOT NULL,
    pris INT NOT NULL,
    beskrivning VARCHAR(255) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- origin/layout-framsida, android-servitris MainActivity.kt
INSERT INTO layout_meny VALUES
    ('d1','Dryck','Mineralvatten',35,'33 cl · naturell eller citron'),
    ('d2','Dryck','Läsk',39,'33 cl · välj sort'),
    ('d3','Dryck','Alkoholfri öl',55,'33 cl'),
    ('d4','Dryck','Kaffe',32,'Bryggkaffe'),
    ('d5','Dryck','Husets lemonad',45,'Citron · mynta · sodavatten'),
    ('f1','Förrätt','Toast Skogen',145,'Räkor · dill · smörstekt bröd'),
    ('f2','Förrätt','Dagens soppa',125,'Serveras med bröd'),
    ('v1','Varmrätt','Grillad oxfilé',349,'Potatisgratäng · rödvinssås'),
    ('v2','Varmrätt','Ugnsbakad röding',289,'Potatis · citronsås'),
    ('v3','Varmrätt','Svamprisotto',195,'Kantareller · parmesan · örter'),
    ('e1','Efterrätt','Chokladfondant',115,'Serveras med vaniljglass'),
    ('e2','Efterrätt','Crème brûlée',105,'Klassisk vaniljkräm'),
    ('e3','Efterrätt','Vaniljglass med bär',85,'Svenska sommarbär');

START TRANSACTION;
INSERT INTO meny_kategorier (namn) VALUES ('Dryck'), ('Förrätt'), ('Varmrätt'), ('Efterrätt')
ON DUPLICATE KEY UPDATE id = meny_kategorier.id;

-- Work only with source rows that have not been imported yet.
DELETE s FROM layout_meny s JOIN servitrismeny_import i ON i.layout_kod = s.kod;
INSERT INTO meny_ratter (namn, pris, beskrivning, kategori_id)
SELECT s.namn, s.pris, s.beskrivning, k.id
FROM layout_meny s
JOIN meny_kategorier k ON k.namn = s.kategori
WHERE NOT EXISTS (
    SELECT 1 FROM meny_ratter r
    WHERE BINARY CONVERT(r.namn USING utf8mb4) = BINARY s.namn
)
ORDER BY k.id, s.kod;

-- Keep the earliest existing exact-name match, including its current price.
INSERT INTO servitrismeny_import (layout_kod, ratt_id)
SELECT s.kod, MIN(r.id)
FROM layout_meny s
JOIN meny_ratter r ON BINARY CONVERT(r.namn USING utf8mb4) = BINARY s.namn
LEFT JOIN servitrismeny_import i ON i.ratt_id = r.id
WHERE i.ratt_id IS NULL
GROUP BY s.kod;

UPDATE meny_ratter r
JOIN servitrismeny_import i ON i.ratt_id = r.id
JOIN layout_meny s ON s.kod = i.layout_kod
JOIN meny_kategorier k ON k.namn = s.kategori
SET r.beskrivning = COALESCE(r.beskrivning, s.beskrivning),
    r.kategori_id = COALESCE(r.kategori_id, k.id);

INSERT INTO ratt_stekgrader (ratt_id, namn)
SELECT i.ratt_id, a.namn FROM layout_meny s
JOIN servitrismeny_import i ON i.layout_kod = s.kod
JOIN (SELECT 'v1' AS kod, 'Rare' AS namn UNION ALL SELECT 'v1','Medium'
      UNION ALL SELECT 'v1','Well-done') a ON a.kod = s.kod
ON DUPLICATE KEY UPDATE ratt_id = ratt_stekgrader.ratt_id;

INSERT INTO ratt_tillbehor (ratt_id, namn)
SELECT i.ratt_id, a.namn FROM layout_meny s
JOIN servitrismeny_import i ON i.layout_kod = s.kod
JOIN (SELECT 'v1' AS kod, 'Potatisgratäng' AS namn UNION ALL SELECT 'v1','Pommes frites'
      UNION ALL SELECT 'v1','Rostat ris' UNION ALL SELECT 'v2','Kokt potatis'
      UNION ALL SELECT 'v2','Sötpotatispuré') a ON a.kod = s.kod
ON DUPLICATE KEY UPDATE ratt_id = ratt_tillbehor.ratt_id;

COMMIT;
DROP TEMPORARY TABLE layout_meny;
