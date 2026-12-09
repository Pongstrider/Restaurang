CREATE DATABASE IF NOT EXISTS restaurant_db;
USE restaurant_db;

-- ============================================================
-- Meny & beställningar (befintligt)
-- ============================================================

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

-- ============================================================
-- Personal
-- ============================================================

CREATE TABLE IF NOT EXISTS employees (
    id   VARCHAR(36)  NOT NULL PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(180) NOT NULL UNIQUE,
    password_hash VARCHAR(64) NOT NULL,
    role VARCHAR(30) NOT NULL DEFAULT 'STAFF'
);

-- ============================================================
-- Arbetspass
-- ============================================================

CREATE TABLE IF NOT EXISTS shifts (
    id         VARCHAR(36)  NOT NULL PRIMARY KEY,
    employee_id VARCHAR(36) NOT NULL,
    shift_date DATE         NOT NULL,
    type       VARCHAR(30)  NOT NULL,
    start_time TIME         NOT NULL,
    end_time   TIME         NOT NULL,
    status     VARCHAR(30)  NOT NULL DEFAULT 'ASSIGNED',
    release_reason      VARCHAR(255),
    released_by         VARCHAR(36),
    released_at         TIMESTAMP NULL,
    released_to         VARCHAR(30),
    released_to_employee_id VARCHAR(36),
    FOREIGN KEY (employee_id) REFERENCES employees(id),
    FOREIGN KEY (released_by) REFERENCES employees(id),
    FOREIGN KEY (released_to_employee_id) REFERENCES employees(id)
);

-- ============================================================
-- Passbyten
-- ============================================================

CREATE TABLE IF NOT EXISTS swap_requests (
    id               VARCHAR(36)  NOT NULL PRIMARY KEY,
    shift_id         VARCHAR(36)  NOT NULL,
    from_employee_id VARCHAR(36)  NOT NULL,
    to_employee_id   VARCHAR(36),
    status           VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (shift_id) REFERENCES shifts(id),
    FOREIGN KEY (from_employee_id) REFERENCES employees(id),
    FOREIGN KEY (to_employee_id) REFERENCES employees(id)
);

-- ============================================================
-- Notiser
-- ============================================================

CREATE TABLE IF NOT EXISTS notifications (
    id          VARCHAR(36)  NOT NULL PRIMARY KEY,
    employee_id VARCHAR(36)  NOT NULL,
    type        VARCHAR(30)  NOT NULL,
    title       VARCHAR(255) NOT NULL,
    body        VARCHAR(500),
    swap_id     VARCHAR(36),
    is_read     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (employee_id) REFERENCES employees(id),
    FOREIGN KEY (swap_id) REFERENCES swap_requests(id)
);

-- ============================================================
-- Testdata
-- ============================================================

-- Lösenord: "password" → SHA-256
-- 5e884898da28047151d0e56f8dc6292773603d0d6aabbdd62a11ef721d1542d8

INSERT IGNORE INTO employees (id, name, email, password_hash, role) VALUES
('emp-1', 'Anna Lind',    'anna@restaurant.se',  '5e884898da28047151d0e56f8dc6292773603d0d6aabbdd62a11ef721d1542d8', 'STAFF'),
('emp-2', 'Erik Berg',    'erik@restaurant.se',  '5e884898da28047151d0e56f8dc6292773603d0d6aabbdd62a11ef721d1542d8', 'STAFF'),
('emp-3', 'Sara Holm',    'sara@restaurant.se',  '5e884898da28047151d0e56f8dc6292773603d0d6aabbdd62a11ef721d1542d8', 'STAFF'),
('emp-4', 'Alex Nilsson', 'alex@restaurant.se',  '5e884898da28047151d0e56f8dc6292773603d0d6aabbdd62a11ef721d1542d8', 'STAFF'),
('emp-admin', 'Admin',    'admin@restaurant.se', '5e884898da28047151d0e56f8dc6292773603d0d6aabbdd62a11ef721d1542d8', 'ADMIN');
