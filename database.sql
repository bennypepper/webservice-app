-- Schema for Student CRUD PHP Web Service (MySQL 8 / MariaDB 10.6+)
-- Import this file into your target database (e.g. `webservice_mahasiswa`).

CREATE TABLE IF NOT EXISTS `data` (
  `id` INT(11) NOT NULL AUTO_INCREMENT,
  `NIM` VARCHAR(15) NOT NULL,
  `Nama` VARCHAR(100) NOT NULL,
  `Jurusan` VARCHAR(100) NOT NULL,
  `Alamat` TEXT NOT NULL,
  `foto` VARCHAR(255) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uniq_nim` (`NIM`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `users` (
  `id` INT(11) NOT NULL AUTO_INCREMENT,
  `username` VARCHAR(50) NOT NULL,
  `password` VARCHAR(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uniq_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `auth_tokens` (
  `id` INT(11) NOT NULL AUTO_INCREMENT,
  `user_id` INT(11) NOT NULL,
  `token_hash` CHAR(64) NOT NULL,
  `expires_at` DATETIME NOT NULL,
  `created_at` DATETIME NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uniq_token_hash` (`token_hash`),
  KEY `idx_user_expires` (`user_id`, `expires_at`),
  CONSTRAINT `fk_auth_tokens_user`
    FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
    ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Default development admin account: username `admin`, password `admin123` (bcrypt).
-- Change this password immediately in any non-local deployment.
INSERT INTO `users` (`username`, `password`)
VALUES ('admin', '$2b$10$X1QnHjjP8GKbwRVWyt1qtu/t5ywU2xrni.Odm.oxG.u0pI5g.rVAG')
ON DUPLICATE KEY UPDATE `password` = VALUES(`password`);
