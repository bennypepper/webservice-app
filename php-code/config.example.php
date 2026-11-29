<?php
/**
 * Local database configuration template.
 * Copy this file to `config.local.php` (gitignored) and fill in your credentials,
 * or provide the equivalent environment variables (see `.env.example`).
 */
return [
    'DB_DRIVER'          => 'mysql', // 'mysql' for production/Docker, 'sqlite' for zero-config local dev
    'DB_HOST'            => '127.0.0.1',
    'DB_PORT'            => '3306',
    'DB_USER'            => 'your_mysql_user',
    'DB_PASS'            => 'your_mysql_password',
    'DB_NAME'            => 'webservice_mahasiswa',
    'SQLITE_PATH'        => __DIR__ . '/data/webservice.sqlite',
    'DEFAULT_ADMIN_USER' => 'admin',
    'DEFAULT_ADMIN_PASS' => 'admin123',
];
