USE restaurant_db;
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
