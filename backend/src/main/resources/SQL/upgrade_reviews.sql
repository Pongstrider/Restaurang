-- Kör en gång mot en befintlig restaurant_db innan backendversionen driftsätts.
USE restaurant_db;

-- Anders är den förvalda administratören; inga extra personalrader skapas.
UPDATE employees SET role = 'ADMIN' WHERE id = 'e-anders';

CREATE TABLE IF NOT EXISTS performances (
    id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    band_name   VARCHAR(150) NOT NULL,
    description TEXT NULL,
    starts_at   DATETIME NOT NULL,
    image_path  VARCHAR(255) NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_performances_starts_at (starts_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS reviews (
    id             BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    review_type    ENUM('FOOD', 'MUSIC') NOT NULL,
    performance_id BIGINT UNSIGNED NULL,
    guest_name     VARCHAR(100) NULL,
    rating         TINYINT UNSIGNED NOT NULL,
    `comment`     VARCHAR(500) NULL,
    image_path     VARCHAR(255) NULL,
    status         ENUM('VISIBLE', 'HIDDEN') NOT NULL DEFAULT 'VISIBLE',
    ip_hash        CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reviews_performance FOREIGN KEY (performance_id)
        REFERENCES performances(id) ON DELETE CASCADE,
    CONSTRAINT chk_reviews_target CHECK (
        (review_type = 'FOOD' AND performance_id IS NULL)
        OR (review_type = 'MUSIC' AND performance_id IS NOT NULL)
    ),
    CONSTRAINT chk_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    INDEX idx_reviews_performance_status_created (performance_id, status, created_at),
    INDEX idx_reviews_type_status_created (review_type, status, created_at),
    INDEX idx_reviews_ip_created (ip_hash, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS settings (
    setting_key   VARCHAR(100) PRIMARY KEY,
    setting_value VARCHAR(255) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Recensionstestdata: tre uppträdanden och fyra recensioner.
-- Fasta ID:n gör att INSERT IGNORE fungerar även om uppgraderingen körs igen.
INSERT IGNORE INTO performances
    (id, band_name, description, starts_at, image_path)
VALUES
    (900001, 'Testband igår', 'Testuppträdande från igår', TIMESTAMP(DATE_SUB(CURRENT_DATE, INTERVAL 1 DAY), '19:00:00'), NULL),
    (900002, 'Testband idag', 'Testuppträdande idag klockan 19', TIMESTAMP(CURRENT_DATE, '19:00:00'), NULL),
    (900003, 'Testband nästa vecka', 'Testuppträdande nästa vecka', TIMESTAMP(DATE_ADD(CURRENT_DATE, INTERVAL 7 DAY), '19:00:00'), NULL);

INSERT IGNORE INTO reviews
    (id, review_type, performance_id, guest_name, rating, `comment`, image_path, status, ip_hash, created_at)
VALUES
    (910001, 'MUSIC', 900001, 'Anna', 5, 'En fantastisk kväll!', NULL, 'VISIBLE', REPEAT('a', 64), TIMESTAMP(DATE_SUB(CURRENT_DATE, INTERVAL 1 DAY), '21:00:00')),
    (910002, 'MUSIC', 900001, 'Johan', 4, 'Bra musik och fin stämning.', NULL, 'VISIBLE', REPEAT('b', 64), TIMESTAMP(DATE_SUB(CURRENT_DATE, INTERVAL 1 DAY), '22:00:00')),
    (910003, 'FOOD', NULL, 'Sara', 5, 'Väldigt gott, kommer gärna tillbaka.', NULL, 'VISIBLE', REPEAT('c', 64), DATE_SUB(CURRENT_TIMESTAMP, INTERVAL 90 MINUTE)),
    (910004, 'FOOD', NULL, 'Erik', 4, 'Smakrik mat och trevlig service.', NULL, 'VISIBLE', REPEAT('d', 64), DATE_SUB(CURRENT_TIMESTAMP, INTERVAL 45 MINUTE));
