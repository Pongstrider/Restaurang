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
