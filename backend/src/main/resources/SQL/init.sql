CREATE DATABASE IF NOT EXISTS restaurant_db;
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

-- Inventory system. Recipe amounts are per one ordered dish and are stored in grams.
CREATE TABLE IF NOT EXISTS `Ingrediens` (
    ingrediens_id INT NOT NULL AUTO_INCREMENT,
    namn VARCHAR(100) NOT NULL,
    PRIMARY KEY (ingrediens_id),
    UNIQUE KEY uq_ingredient_name (namn)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS recept_ingredienser (
    ratt_id INT NOT NULL,
    ingrediens_id INT NOT NULL,
    `mängd_gram` DECIMAL(12,3) NOT NULL,
    PRIMARY KEY (ratt_id, ingrediens_id),
    CONSTRAINT chk_recipe_amount_positive CHECK (`mängd_gram` > 0),
    CONSTRAINT fk_recipe_dish FOREIGN KEY (ratt_id) REFERENCES meny_ratter(id),
    CONSTRAINT fk_recipe_ingredient FOREIGN KEY (ingrediens_id)
        REFERENCES `Ingrediens`(ingrediens_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `Inventory` (
    id INT NOT NULL AUTO_INCREMENT,
    ingrediens_id INT NOT NULL,
    `mängd_gram` DECIMAL(12,3) NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_inventory_ingredient (ingrediens_id),
    CONSTRAINT chk_inventory_amount_nonnegative CHECK (`mängd_gram` >= 0),
    CONSTRAINT fk_inventory_ingredient FOREIGN KEY (ingrediens_id)
        REFERENCES `Ingrediens`(ingrediens_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `Inköpslista` (
    id INT NOT NULL AUTO_INCREMENT,
    ingrediens_id INT NOT NULL,
    `mängd_gram` DECIMAL(12,3) NOT NULL,
    inköpsdatum DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(16) NOT NULL DEFAULT 'PLANERAD',
    PRIMARY KEY (id),
    CONSTRAINT chk_purchase_amount_positive CHECK (`mängd_gram` > 0),
    CONSTRAINT chk_purchase_status CHECK (status IN ('PLANERAD', 'GENOMFORD')),
    CONSTRAINT fk_purchase_ingredient FOREIGN KEY (ingrediens_id)
        REFERENCES `Ingrediens`(ingrediens_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `Använda_ingredienser` (
    id INT NOT NULL AUTO_INCREMENT,
    ingrediens_id INT NOT NULL,
    `mängd_gram` DECIMAL(12,3) NOT NULL DEFAULT 0,
    senast_nollstalld DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_used_ingredient (ingrediens_id),
    CONSTRAINT chk_used_amount_nonnegative CHECK (`mängd_gram` >= 0),
    CONSTRAINT fk_used_ingredient FOREIGN KEY (ingrediens_id)
        REFERENCES `Ingrediens`(ingrediens_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Unique processing records make retries safe and preserve completed purchase history.
CREATE TABLE IF NOT EXISTS inventory_behandlade_bestallningar (
    id INT NOT NULL AUTO_INCREMENT,
    bestallning_id INT NOT NULL,
    behandlad_tid DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_inventory_order (bestallning_id),
    CONSTRAINT fk_inventory_order FOREIGN KEY (bestallning_id) REFERENCES bestallningar(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS inventory_behandlade_inkop (
    id INT NOT NULL AUTO_INCREMENT,
    inkopslista_id INT NOT NULL,
    behandlad_tid DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_inventory_purchase (inkopslista_id),
    CONSTRAINT fk_inventory_purchase FOREIGN KEY (inkopslista_id) REFERENCES `Inköpslista`(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

DROP TRIGGER IF EXISTS trg_bestallningar_inventory_insert;
DROP TRIGGER IF EXISTS trg_bestallningar_inventory_immutable;
DROP TRIGGER IF EXISTS trg_bestallningar_inventory_complete;
DROP TRIGGER IF EXISTS trg_inkopslista_inventory_insert;
DROP TRIGGER IF EXISTS trg_inkopslista_inventory_immutable;
DROP TRIGGER IF EXISTS trg_inkopslista_inventory_complete;
DROP PROCEDURE IF EXISTS nollstall_anvandningsstatistik;

DELIMITER //

CREATE PROCEDURE nollstall_anvandningsstatistik()
BEGIN
    UPDATE `Använda_ingredienser`
    SET `mängd_gram` = 0,
        senast_nollstalld = CURRENT_TIMESTAMP;
END//

-- Completion must happen after all order rows have been inserted.
CREATE TRIGGER trg_bestallningar_inventory_insert
BEFORE INSERT ON bestallningar
FOR EACH ROW
BEGIN
    IF NEW.status = 'GENOMFORD' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Create the order and its rows before marking it GENOMFORD';
    END IF;
END//

CREATE TRIGGER trg_bestallningar_inventory_immutable
BEFORE UPDATE ON bestallningar
FOR EACH ROW
BEGIN
    IF OLD.status = 'GENOMFORD' AND NEW.status <> 'GENOMFORD' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'A processed order cannot be reopened';
    END IF;
END//

CREATE TRIGGER trg_bestallningar_inventory_complete
AFTER UPDATE ON bestallningar
FOR EACH ROW
BEGIN
    IF NEW.status = 'GENOMFORD' AND OLD.status <> 'GENOMFORD' THEN
        IF EXISTS (
            SELECT 1 FROM inventory_behandlade_bestallningar
            WHERE bestallning_id = NEW.id
        ) THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Order inventory has already been processed';
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM bestallningsrader WHERE bestallning_id = NEW.id
        ) THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'An order without rows cannot be completed';
        END IF;

        IF EXISTS (
            SELECT 1
            FROM bestallningsrader br
            LEFT JOIN recept_ingredienser ri ON ri.ratt_id = br.ratt_id
            WHERE br.bestallning_id = NEW.id AND ri.ratt_id IS NULL
        ) THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Every ordered dish must have recipe ingredients';
        END IF;

        IF EXISTS (
            SELECT 1
            FROM (
                SELECT ri.ingrediens_id,
                       SUM(ri.`mängd_gram` * br.antal) AS behov_gram
                FROM bestallningsrader br
                JOIN recept_ingredienser ri ON ri.ratt_id = br.ratt_id
                WHERE br.bestallning_id = NEW.id
                GROUP BY ri.ingrediens_id
            ) AS order_behov
            LEFT JOIN `Inventory` i ON i.ingrediens_id = order_behov.ingrediens_id
            WHERE i.id IS NULL OR i.`mängd_gram` < order_behov.behov_gram
        ) THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Insufficient inventory for this order';
        END IF;

        UPDATE `Inventory` i
        JOIN (
            SELECT ri.ingrediens_id,
                   SUM(ri.`mängd_gram` * br.antal) AS behov_gram
            FROM bestallningsrader br
            JOIN recept_ingredienser ri ON ri.ratt_id = br.ratt_id
            WHERE br.bestallning_id = NEW.id
            GROUP BY ri.ingrediens_id
        ) AS order_behov ON order_behov.ingrediens_id = i.ingrediens_id
        SET i.`mängd_gram` = i.`mängd_gram` - order_behov.behov_gram;

        INSERT INTO `Använda_ingredienser` (ingrediens_id, `mängd_gram`)
        SELECT ri.ingrediens_id,
               SUM(ri.`mängd_gram` * br.antal)
        FROM bestallningsrader br
        JOIN recept_ingredienser ri ON ri.ratt_id = br.ratt_id
        WHERE br.bestallning_id = NEW.id
        GROUP BY ri.ingrediens_id
        ON DUPLICATE KEY UPDATE
            `mängd_gram` = `Använda_ingredienser`.`mängd_gram` + VALUES(`mängd_gram`);

        INSERT INTO inventory_behandlade_bestallningar (bestallning_id)
        VALUES (NEW.id);
    END IF;
END//

-- Purchases can only enter as planned and cannot be reopened after completion.
CREATE TRIGGER trg_inkopslista_inventory_insert
BEFORE INSERT ON `Inköpslista`
FOR EACH ROW
BEGIN
    IF NEW.status = 'GENOMFORD' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Create the purchase as PLANERAD before completing it';
    END IF;
END//

CREATE TRIGGER trg_inkopslista_inventory_immutable
BEFORE UPDATE ON `Inköpslista`
FOR EACH ROW
BEGIN
    IF OLD.status = 'GENOMFORD' AND NEW.status <> 'GENOMFORD' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'A completed purchase cannot be reopened';
    END IF;
END//

CREATE TRIGGER trg_inkopslista_inventory_complete
AFTER UPDATE ON `Inköpslista`
FOR EACH ROW
BEGIN
    IF NEW.status = 'GENOMFORD' AND OLD.status <> 'GENOMFORD' THEN
        IF EXISTS (
            SELECT 1 FROM inventory_behandlade_inkop
            WHERE inkopslista_id = NEW.id
        ) THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'This purchase has already been processed';
        END IF;

        INSERT INTO `Inventory` (ingrediens_id, `mängd_gram`)
        VALUES (NEW.ingrediens_id, NEW.`mängd_gram`)
        ON DUPLICATE KEY UPDATE
            `mängd_gram` = `Inventory`.`mängd_gram` + VALUES(`mängd_gram`);

        INSERT INTO inventory_behandlade_inkop (inkopslista_id)
        VALUES (NEW.id);
    END IF;
END//

DELIMITER ;

-- Stores only the dishes selected for the current menu; dish data stays in meny_ratter.
CREATE TABLE IF NOT EXISTS menyval (
    ratt_id INT NOT NULL,
    PRIMARY KEY (ratt_id),
    CONSTRAINT fk_menyval_ratt FOREIGN KEY (ratt_id) REFERENCES meny_ratter(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Published selections are kept separately so pending admin edits stay private.
CREATE TABLE IF NOT EXISTS publicerad_menyval (
    ratt_id INT NOT NULL,
    PRIMARY KEY (ratt_id),
    CONSTRAINT fk_publicerad_menyval_ratt FOREIGN KEY (ratt_id) REFERENCES meny_ratter(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Lunch drafts and published selections are kept by date and separately from dinner menus.
CREATE TABLE IF NOT EXISTS lunch_ratter (
    id INT AUTO_INCREMENT PRIMARY KEY,
    namn VARCHAR(100) NOT NULL,
    pris INT NOT NULL,
    beskrivning VARCHAR(255)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS lunch_menyval (
    lunch_datum DATE NOT NULL,
    lunch_ratt_id INT NOT NULL,
    publicerad TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (lunch_datum, lunch_ratt_id, publicerad),
    KEY idx_lunch_menyval_datum_publicerad (lunch_datum, publicerad),
    CONSTRAINT fk_lunch_menyval_lunch_ratt FOREIGN KEY (lunch_ratt_id) REFERENCES lunch_ratter(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

DROP PROCEDURE IF EXISTS uppgradera_lunchmeny;
DELIMITER //
CREATE PROCEDURE uppgradera_lunchmeny()
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'lunch_menyval' AND COLUMN_NAME = 'ratt_id'
    ) THEN
        INSERT IGNORE INTO lunch_ratter (id, namn, pris, beskrivning)
        SELECT DISTINCT r.id, r.namn, r.pris, r.beskrivning
        FROM lunch_menyval lm
        JOIN meny_ratter r ON r.id = lm.ratt_id
        ORDER BY r.id;

        ALTER TABLE lunch_menyval
            DROP FOREIGN KEY fk_lunch_menyval_ratt,
            DROP PRIMARY KEY,
            CHANGE COLUMN ratt_id lunch_ratt_id INT NOT NULL,
            ADD PRIMARY KEY (lunch_datum, lunch_ratt_id, publicerad),
            ADD CONSTRAINT fk_lunch_menyval_lunch_ratt
                FOREIGN KEY (lunch_ratt_id) REFERENCES lunch_ratter(id);
    END IF;
END//
DELIMITER ;
CALL uppgradera_lunchmeny();
DROP PROCEDURE uppgradera_lunchmeny;

-- Servitrisen ser "Needs attention" när köket är klart med en rättgång som inte har hämtats.
DROP PROCEDURE IF EXISTS uppgradera_kokslappar_hamtad;
DELIMITER //
CREATE PROCEDURE uppgradera_kokslappar_hamtad()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE()
            AND TABLE_NAME = 'kokslappar' AND COLUMN_NAME = 'hamtad_tid'
    ) THEN
        ALTER TABLE kokslappar ADD hamtad_tid TIMESTAMP(6) NULL;
    END IF;
END//
DELIMITER ;
CALL uppgradera_kokslappar_hamtad();
DROP PROCEDURE uppgradera_kokslappar_hamtad;

-- Bordsbokningar från kundsidan. Servitrisappen placerar dem vid ett bord.
CREATE TABLE IF NOT EXISTS bokningar (
    id INT AUTO_INCREMENT PRIMARY KEY,
    namn VARCHAR(100) NOT NULL,
    epost VARCHAR(150) NULL,
    telefon VARCHAR(30) NULL,
    datum DATE NOT NULL,
    tid TIME NOT NULL,
    antal INT NOT NULL,
    meddelande VARCHAR(500) NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'BOKAD',
    bord_nr INT NULL,
    besok_id INT NULL,
    skapad_tid TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT chk_bokning_antal CHECK (antal BETWEEN 1 AND 10),
    CONSTRAINT chk_bokning_status CHECK (status IN ('BOKAD', 'PLACERAD', 'AVBOKAD')),
    CONSTRAINT chk_bokning_kontakt CHECK (epost IS NOT NULL OR telefon IS NOT NULL),
    KEY idx_bokningar_datum (datum, tid),
    CONSTRAINT fk_bokning_bord FOREIGN KEY (bord_nr) REFERENCES bord(nr),
    CONSTRAINT fk_bokning_besok FOREIGN KEY (besok_id) REFERENCES bordsbesok(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
