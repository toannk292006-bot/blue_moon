-- BlueMoon: khoi tao MySQL 8.0+ cai tren may.
-- Mo file trong MySQL Workbench, ket noi root va chay toan bo script.
-- Mat khau duoi day khop voi scripts/run.ps1, chi danh cho demo local.
-- Script khong xoa du lieu va khong doi mat khau tai khoan da ton tai.
-- Dung backend truoc khi chay script.

CREATE DATABASE IF NOT EXISTS bluemoon_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

-- Ho tro ket noi local qua localhost va TCP 127.0.0.1.
CREATE USER IF NOT EXISTS 'bluemoon'@'localhost'
    IDENTIFIED BY 'bluemoon_local';
CREATE USER IF NOT EXISTS 'bluemoon'@'127.0.0.1'
    IDENTIFIED BY 'bluemoon_local';

-- CREATE can cho lenh CREATE TABLE IF NOT EXISTS khi backend khoi dong.
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE
    ON bluemoon_db.* TO 'bluemoon'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE
    ON bluemoon_db.* TO 'bluemoon'@'127.0.0.1';

USE bluemoon_db;

-- Giu dung cau truc ma Application.java dang su dung.
CREATE TABLE IF NOT EXISTS records (
    id VARCHAR(64) PRIMARY KEY,
    kind VARCHAR(30) NOT NULL,
    payload TEXT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS accounts (
    username VARCHAR(80) PRIMARY KEY,
    full_name VARCHAR(200),
    salt VARCHAR(100),
    password_hash VARCHAR(200)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS app_lock (
    id INTEGER PRIMARY KEY
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO app_lock (id)
SELECT 1 WHERE NOT EXISTS (SELECT 1 FROM app_lock WHERE id = 1);

-- De accounts va records trong: backend tu tao admin (mat khau bam
-- PBKDF2) va du lieu mau khi khoi dong lan dau. Khong chen mat khau ro.
-- CREATE TABLE IF NOT EXISTS khong nang cap bang cu neu khac cau truc.

SELECT DATABASE() AS database_name, VERSION() AS mysql_version;
SHOW TABLES;
SHOW GRANTS FOR 'bluemoon'@'localhost';
SHOW GRANTS FOR 'bluemoon'@'127.0.0.1';
