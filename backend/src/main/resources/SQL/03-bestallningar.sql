USE restaurant_db;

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
