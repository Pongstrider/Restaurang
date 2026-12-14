-- Schema för personalschema-appen (MySQL 8)
-- Kör detta mot databasen innan backend startas.

CREATE DATABASE IF NOT EXISTS restaurant_db;
USE restaurant_db;

-- Publika restaurangtabeller
CREATE TABLE IF NOT EXISTS meny_ratter (
    id INT AUTO_INCREMENT PRIMARY KEY,
    namn VARCHAR(100) NOT NULL,
    pris INT NOT NULL
);

CREATE TABLE IF NOT EXISTS bestallningar (
    id INT AUTO_INCREMENT PRIMARY KEY,
    bord_nr INT NOT NULL,
    skapad_tid TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Personalschema
CREATE TABLE IF NOT EXISTS employees (
    id          VARCHAR(50)  PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    email       VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(128) NOT NULL,
    role        VARCHAR(50)  NOT NULL DEFAULT 'SERVITOR',
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS shifts (
    id                      VARCHAR(50)  PRIMARY KEY,
    shift_date              DATE         NOT NULL,
    type                    VARCHAR(20)  NOT NULL,
    start_time              TIME         NOT NULL,
    end_time                TIME         NOT NULL,
    employee_id             VARCHAR(50)  NOT NULL,
    status                  VARCHAR(20)  NOT NULL DEFAULT 'ASSIGNED',
    release_reason          VARCHAR(255),
    released_by             VARCHAR(50),
    released_at             TIMESTAMP    NULL,
    released_to             VARCHAR(20),
    released_to_employee_id VARCHAR(50),
    FOREIGN KEY (employee_id) REFERENCES employees(id),
    FOREIGN KEY (released_by) REFERENCES employees(id)
);

CREATE TABLE IF NOT EXISTS swap_requests (
    id               VARCHAR(50) PRIMARY KEY,
    shift_id         VARCHAR(50) NOT NULL,
    from_employee_id VARCHAR(50) NOT NULL,
    to_employee_id   VARCHAR(50) NOT NULL,
    status           VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at       TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (shift_id)         REFERENCES shifts(id),
    FOREIGN KEY (from_employee_id) REFERENCES employees(id),
    FOREIGN KEY (to_employee_id)   REFERENCES employees(id)
);

CREATE TABLE IF NOT EXISTS notifications (
    id          VARCHAR(50)  PRIMARY KEY,
    employee_id VARCHAR(50)  NOT NULL,
    type        VARCHAR(30)  NOT NULL,
    title       VARCHAR(255) NOT NULL,
    body        TEXT         NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_read     BOOLEAN      NOT NULL DEFAULT FALSE,
    swap_id     VARCHAR(50),
    FOREIGN KEY (employee_id) REFERENCES employees(id)
);

CREATE TABLE IF NOT EXISTS device_tokens (
    id          INT          AUTO_INCREMENT PRIMARY KEY,
    employee_id VARCHAR(50)  NOT NULL,
    fcm_token   VARCHAR(255) NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (employee_id) REFERENCES employees(id),
    UNIQUE (employee_id, fcm_token)
);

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

-- ========== TESTDATA ==========
-- Lösenord: "storgatan" → SHA-256
-- echo -n "storgatan" | sha256sum = nedan

INSERT INTO employees (id, name, email, password_hash, role) VALUES
('e-erik',   'Erik',   'erik@storgatan.se',   'b09abb72d950da01b7c1ead0a931338ad1f16d732771579c1c9d87e7475f0736', 'SERVITOR'),
('e-sara',   'Sara',   'sara@storgatan.se',   'b09abb72d950da01b7c1ead0a931338ad1f16d732771579c1c9d87e7475f0736', 'SERVITOR'),
('e-lina',   'Lina',   'lina@storgatan.se',   'b09abb72d950da01b7c1ead0a931338ad1f16d732771579c1c9d87e7475f0736', 'SERVITOR'),
('e-omar',   'Omar',   'omar@storgatan.se',   'b09abb72d950da01b7c1ead0a931338ad1f16d732771579c1c9d87e7475f0736', 'SERVITOR'),
('e-maja',   'Maja',   'maja@storgatan.se',   'b09abb72d950da01b7c1ead0a931338ad1f16d732771579c1c9d87e7475f0736', 'SERVITOR'),
('e-johan',  'Johan',  'johan@storgatan.se',  'b09abb72d950da01b7c1ead0a931338ad1f16d732771579c1c9d87e7475f0736', 'SERVITOR'),
('e-elin',   'Elin',   'elin@storgatan.se',   'b09abb72d950da01b7c1ead0a931338ad1f16d732771579c1c9d87e7475f0736', 'SERVITOR'),
('e-anders', 'Anders', 'anders@storgatan.se', 'b09abb72d950da01b7c1ead0a931338ad1f16d732771579c1c9d87e7475f0736', 'MANAGER');

-- Eriks pass
INSERT INTO shifts (id, shift_date, type, start_time, end_time, employee_id, status) VALUES
('p-101', '2026-12-01', 'MIDDAG', '16:00', '23:00', 'e-erik', 'ASSIGNED'),
('p-102', '2026-12-02', 'LUNCH',  '10:00', '15:00', 'e-erik', 'ASSIGNED'),
('p-103', '2026-12-04', 'MIDDAG', '16:00', '23:00', 'e-erik', 'ASSIGNED'),
('p-104', '2026-12-05', 'MIDDAG', '16:00', '23:00', 'e-erik', 'ASSIGNED');

-- Kollegors pass dag 1
INSERT INTO shifts (id, shift_date, type, start_time, end_time, employee_id, status) VALUES
('p-201', '2026-12-01', 'MIDDAG', '16:00', '23:00', 'e-maja',  'ASSIGNED'),
('p-202', '2026-12-01', 'MIDDAG', '16:00', '23:00', 'e-omar',  'ASSIGNED'),
('p-203', '2026-12-01', 'MIDDAG', '16:00', '23:00', 'e-elin',  'ASSIGNED'),
('p-204', '2026-12-01', 'MIDDAG', '16:00', '23:00', 'e-johan', 'ASSIGNED');

-- Dag 2
INSERT INTO shifts (id, shift_date, type, start_time, end_time, employee_id, status) VALUES
('p-211', '2026-12-02', 'LUNCH', '10:00', '15:00', 'e-sara', 'ASSIGNED'),
('p-212', '2026-12-02', 'LUNCH', '10:00', '15:00', 'e-maja', 'ASSIGNED');

-- Dag 4
INSERT INTO shifts (id, shift_date, type, start_time, end_time, employee_id, status) VALUES
('p-221', '2026-12-04', 'MIDDAG', '16:00', '23:00', 'e-lina',  'ASSIGNED'),
('p-222', '2026-12-04', 'MIDDAG', '16:00', '23:00', 'e-omar',  'ASSIGNED'),
('p-223', '2026-12-04', 'MIDDAG', '16:00', '23:00', 'e-johan', 'ASSIGNED');

-- Dag 5
INSERT INTO shifts (id, shift_date, type, start_time, end_time, employee_id, status) VALUES
('p-231', '2026-12-05', 'MIDDAG', '16:00', '23:00', 'e-sara',  'ASSIGNED'),
('p-232', '2026-12-05', 'MIDDAG', '16:00', '23:00', 'e-elin',  'ASSIGNED'),
('p-233', '2026-12-05', 'MIDDAG', '16:00', '23:00', 'e-maja',  'ASSIGNED'),
('p-234', '2026-12-05', 'MIDDAG', '16:00', '23:00', 'e-johan', 'ASSIGNED');

-- Övriga pass
INSERT INTO shifts (id, shift_date, type, start_time, end_time, employee_id, status) VALUES
('p-301', '2026-12-03', 'LUNCH',  '10:00', '15:00', 'e-lina',  'ASSIGNED'),
('p-302', '2026-12-03', 'MIDDAG', '16:00', '23:00', 'e-omar',  'ASSIGNED'),
('p-303', '2026-12-03', 'MIDDAG', '16:00', '23:00', 'e-johan', 'ASSIGNED'),
('p-311', '2026-12-04', 'LUNCH',  '10:00', '15:00', 'e-lina',  'ASSIGNED'),
('p-321', '2026-12-05', 'LUNCH',  '10:00', '15:00', 'e-sara',  'ASSIGNED'),
('p-331', '2026-12-06', 'LUNCH',  '10:00', '15:00', 'e-elin',  'ASSIGNED');

-- Utlagda pass (RELEASED)
INSERT INTO shifts (id, shift_date, type, start_time, end_time, employee_id, status,
                    release_reason, released_by, released_at, released_to) VALUES
('p-401', '2026-12-05', 'LUNCH', '10:00', '15:00', 'e-johan', 'RELEASED',
 'Ska på bröllop', 'e-johan', '2026-11-25 18:40:00', 'ALL'),
('p-402', '2026-12-04', 'LUNCH', '10:00', '15:00', 'e-maja',  'RELEASED',
 'Tandläkartid', 'e-maja', '2026-11-26 08:15:00', 'ALL'),
('p-403', '2026-12-03', 'MIDDAG', '16:00', '23:00', 'e-maja', 'RELEASED',
 'Min son är sjuk', 'e-maja', '2026-11-26 07:30:00', 'ALL');

-- Utlagt till specifik kollega (Erik)
INSERT INTO shifts (id, shift_date, type, start_time, end_time, employee_id, status,
                    release_reason, released_by, released_at, released_to, released_to_employee_id) VALUES
('p-404', '2026-12-06', 'LUNCH', '10:00', '15:00', 'e-maja', 'RELEASED',
 'Kan du ta min söndag?', 'e-maja', '2026-11-26 09:05:00', 'COLLEAGUE', 'e-erik');

-- Swap-request för p-404
INSERT INTO swap_requests (id, shift_id, from_employee_id, to_employee_id, status, created_at) VALUES
('swap-p-404', 'p-404', 'e-maja', 'e-erik', 'PENDING', '2026-11-26 09:05:00');

-- Notiser för Erik
INSERT INTO notifications (id, employee_id, type, title, body, created_at, is_read, swap_id) VALUES
('n-1', 'e-erik', 'SWAP_REQUEST', 'Maja vill ge dig ett pass',
 'Sön 6 dec, lunch 10–15. "Kan du ta min söndag?"', '2026-11-26 09:05:00', FALSE, 'swap-p-404'),
('n-2', 'e-erik', 'SHIFT_RELEASED', 'Nytt ledigt pass',
 'Maja har lagt ut tor 3 dec, middag 16–23.', '2026-11-26 07:30:00', FALSE, NULL),
('n-3', 'e-erik', 'INFO', 'Schemat för vecka 49 är klart',
 'Du har fyra pass den här veckan.', '2026-11-23 12:00:00', TRUE, NULL);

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
