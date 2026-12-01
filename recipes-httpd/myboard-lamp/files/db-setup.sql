-- Eigene Tabellen, Benutzer und root-Passwort in MariaDB (Pixy 1000).
-- Laeuft bei jedem Start ueber myboard-db-setup.service, nach den Tabellen
-- des Applikationsingenieurs (icn_setup.sql, Export aus phpMyAdmin, nur in
-- neuer Fassung eingespielt). Unsere Tabellen liegen in derselben Datenbank
-- icn; alles mit IF NOT EXISTS, damit bestehende Daten erhalten bleiben.

-- mariadb-install-db --rpm (install_db.service) legt anonyme Benutzer
-- ''@'localhost' und ''@'<hostname>' an. ''@'localhost' ist spezifischer
-- als 'admin'@'%' und wuerde die Anmeldung von admin am Geraet (phpMyAdmin)
-- abweisen. Weg damit und mit der offenen Datenbank test - wie
-- mariadb-secure-installation.
DELETE FROM mysql.global_priv WHERE User = '';
DELETE FROM mysql.db WHERE Db = 'test' OR Db = 'test\\_%';
FLUSH PRIVILEGES;
DROP DATABASE IF EXISTS test;

-- legt schon myboard-db-setup an, vor icn_setup.sql
CREATE DATABASE IF NOT EXISTS icn
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- Bis 2026-10 lagen unsere Tabellen in der Datenbank myboard: mit Inhalt
-- nach icn umziehen (nur beim ersten Start mit diesem Stand), dann myboard
-- samt ihrer Rechte loeschen.
RENAME TABLE IF EXISTS myboard.werte TO icn.werte;
RENAME TABLE IF EXISTS myboard.dds_meldungen TO icn.dds_meldungen;
RENAME TABLE IF EXISTS myboard.dds_stand TO icn.dds_stand;
RENAME TABLE IF EXISTS myboard.tasten TO icn.tasten;
DROP DATABASE IF EXISTS myboard;
DELETE FROM mysql.db WHERE Db = 'myboard';
DELETE FROM mysql.tables_priv WHERE Db = 'myboard';
FLUSH PRIVILEGES;

-- Messwerte von streamd (TCP-Port 9100), Verlauf auf 100000 Zeilen begrenzt
CREATE TABLE IF NOT EXISTS icn.werte (
    id    BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    zeit  DATETIME(3)     NOT NULL,
    wert  VARCHAR(1024)   NOT NULL,
    KEY werte_zeit (zeit)
) ENGINE=InnoDB;

-- DDS-Meldungen von DIA1, geschrieben von idu2-mvb (als root ueber den
-- Unix-Socket). Gilt fuer eine Version des DDS-Caches bei DIA1: aendert
-- sich der Cache_index, ersetzt idu2-mvb den ganzen Inhalt; beim Blaettern
-- (gleicher Cache_index) kommen die Seiten dazu. Spalten wie auf der Seite
-- DDS-Speicher; Zeiten so, wie die Oberflaeche sie zeigt, NULL = keine.
CREATE TABLE IF NOT EXISTS icn.dds_meldungen (
    ereignisnr   SMALLINT UNSIGNED NOT NULL PRIMARY KEY,
    pos          SMALLINT UNSIGNED NULL,     -- Platz in der Liste, ab 1
    seite        SMALLINT UNSIGNED NULL,     -- NULL: DIA1 schickte von sich aus
    uic          CHAR(4)           NOT NULL, -- UIC/Sub
    prio         VARCHAR(2)        NOT NULL,
    zaehler      SMALLINT UNSIGNED NOT NULL,
    kommt        DATETIME          NULL,
    geht         DATETIME          NULL,
    status       VARCHAR(10)       NOT NULL,
    knoten       CHAR(2)           NOT NULL,
    knoten2      CHAR(2)           NOT NULL,
    meldung      VARCHAR(1000)     NOT NULL,
    meldnr       SMALLINT UNSIGNED NOT NULL,
    stoer        SMALLINT UNSIGNED NOT NULL,
    ref7         SMALLINT UNSIGNED NOT NULL,
    ref8         SMALLINT UNSIGNED NOT NULL,
    nr           TINYINT UNSIGNED  NOT NULL, -- Index im Satz + 1
    roh          VARCHAR(100)      NOT NULL, -- 32 Byte ab 00 80 00
    cache_index  SMALLINT UNSIGNED NOT NULL,
    abgerufen    DATETIME          NOT NULL,
    KEY dds_pos (pos)
) ENGINE=InnoDB;

-- Stand der Tabelle oben, eine Zeile (id = 1)
CREATE TABLE IF NOT EXISTS icn.dds_stand (
    id            TINYINT UNSIGNED  NOT NULL PRIMARY KEY,
    cache_index   SMALLINT UNSIGNED NOT NULL,
    geaendert     DATETIME          NOT NULL, -- seit wann dieser Cache_index
    aktualisiert  DATETIME          NOT NULL, -- letzte Seite geschrieben
    vollstaendig  BOOLEAN           NOT NULL  -- bis zur letzten Seite geholt
) ENGINE=InnoDB;

-- Prozessdaten am MVB: idu2-mvb schreibt sie seit 2026-12 in die Tabelle
-- des Applikationsingenieurs, icn_datafields.Value (Rohwert nach Type), und
-- liest dort die Werte, die die Applikation senden will. Unsere eigene
-- Tabelle mvb_prozessdaten (MEMORY) gibt es nicht mehr.
DROP TABLE IF EXISTS icn.mvb_prozessdaten;

-- Hardkeys der Front, geschrieben von myboard-tasten: eine Zeile je Druck,
-- sofort beim Druecken; losgelassen und dauer_ms kommen beim Loslassen
-- dazu (NULL = noch gedrueckt). taste und position nach der
-- Standardbelegung (INC-100 FW User Manual 5.11, Figure 8); zeichen, hid
-- und keycode zeigen, was die Taste wirklich gesendet hat. Hoechstens
-- 100000 Zeilen, die aeltesten fallen weg.
CREATE TABLE IF NOT EXISTS icn.tasten (
    id           BIGINT UNSIGNED   NOT NULL AUTO_INCREMENT PRIMARY KEY,
    gedrueckt    DATETIME(3)       NOT NULL,  -- Zeit des Kernels
    losgelassen  DATETIME(3)       NULL,
    dauer_ms     INT UNSIGNED      NULL,
    taste        VARCHAR(20)       NOT NULL,  -- Beschriftung, z. B. 'F1', 'Pfeil hoch'
    position     VARCHAR(8)        NOT NULL,  -- P41,n; leer: andere Tastatur
    zeichen      VARCHAR(8)        NOT NULL,  -- gesendet, z. B. 'F1', 'Up', 'm'
    hid          TINYINT UNSIGNED  NULL,      -- HID Usage ID
    keycode      SMALLINT UNSIGNED NOT NULL,  -- Linux-Keycode
    kernel_name  VARCHAR(20)       NOT NULL,  -- z. B. KEY_F1
    geraet       VARCHAR(80)       NOT NULL,  -- Name des Eingabegeraets
    KEY tasten_gedrueckt (gedrueckt)
) ENGINE=InnoDB;

-- streamd und PHP melden sich ohne Passwort ueber den Unix-Socket an: der
-- Linux-Benutzer muss so heissen wie der Datenbank-Benutzer (unix_socket).
-- streamd laeuft als Benutzer streamd, php-fpm als nobody.
CREATE USER IF NOT EXISTS 'streamd'@'localhost' IDENTIFIED VIA unix_socket;
GRANT SELECT, INSERT, DELETE ON icn.werte TO 'streamd'@'localhost';

CREATE USER IF NOT EXISTS 'nobody'@'localhost' IDENTIFIED VIA unix_socket;
GRANT SELECT ON icn.* TO 'nobody'@'localhost';

-- myboard-tasten laeuft als Benutzer tasten
CREATE USER IF NOT EXISTS 'tasten'@'localhost' IDENTIFIED VIA unix_socket;
GRANT SELECT, INSERT, UPDATE, DELETE ON icn.tasten TO 'tasten'@'localhost';

-- Benutzer icn der Applikation, Passwort SBB-ICN, alle Rechte auf icn - am
-- Pixy (Socket, localhost) und ueber 127.0.0.1. Stand bis 2026-11 in
-- icn_setup.sql; die Exporte aus phpMyAdmin enthalten keine Benutzer.
CREATE USER IF NOT EXISTS 'icn'@'localhost' IDENTIFIED BY 'SBB-ICN';
ALTER USER 'icn'@'localhost' IDENTIFIED BY 'SBB-ICN';
CREATE USER IF NOT EXISTS 'icn'@'127.0.0.1' IDENTIFIED BY 'SBB-ICN';
ALTER USER 'icn'@'127.0.0.1' IDENTIFIED BY 'SBB-ICN';
GRANT ALL PRIVILEGES ON icn.* TO 'icn'@'localhost', 'icn'@'127.0.0.1';

-- root: Passwort SBB-ICN (phpMyAdmin, mariadb -u root -p). Am Geraet selbst
-- meldet sich root weiter ohne Passwort ueber den Unix-Socket an - so
-- arbeiten idu2-mvb und diese Einrichtung. Gesetzt bei jedem Start, wie das
-- Passwort von icn oben.
ALTER USER 'root'@'localhost'
    IDENTIFIED VIA unix_socket OR mysql_native_password USING PASSWORD('SBB-ICN');

-- Verwaltung ueber das Netz (MySQL Workbench) und phpMyAdmin.
-- Passwort nach der Inbetriebnahme aendern:
--   mariadb -e "ALTER USER 'admin'@'%' IDENTIFIED BY 'neues-passwort';"
CREATE USER IF NOT EXISTS 'admin'@'%' IDENTIFIED BY 'myboard';
GRANT ALL PRIVILEGES ON *.* TO 'admin'@'%' WITH GRANT OPTION;
