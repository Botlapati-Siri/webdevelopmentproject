CREATE DATABASE IF NOT EXISTS iwms_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE iwms_db;

-- Optional dedicated application user.
-- Replace the password before running this script.
CREATE USER IF NOT EXISTS 'iwms_app'@'localhost' IDENTIFIED BY 'ChangeMe_IWMS_2026';
GRANT ALL PRIVILEGES ON iwms_db.* TO 'iwms_app'@'localhost';
FLUSH PRIVILEGES;
