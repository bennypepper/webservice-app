<?php
declare(strict_types=1);

/**
 * Loads application configuration from environment variables and optional
 * untracked `config.local.php` (never commit secrets to version control).
 */
function app_config(): array
{
    static $config = null;
    if ($config !== null) {
        return $config;
    }

    $fileConfig = [];
    $localPath = __DIR__ . '/config.local.php';
    if (is_file($localPath)) {
        $loaded = require $localPath;
        if (is_array($loaded)) {
            $fileConfig = $loaded;
        }
    }

    $read = static function (string $key, string $default) use ($fileConfig): string {
        $env = getenv($key);
        if ($env !== false && $env !== '') {
            return $env;
        }
        if (isset($fileConfig[$key]) && is_string($fileConfig[$key]) && $fileConfig[$key] !== '') {
            return $fileConfig[$key];
        }
        return $default;
    };

    $config = [
        'DB_DRIVER'          => strtolower($read('DB_DRIVER', 'mysql')),
        'DB_HOST'            => $read('DB_HOST', '127.0.0.1'),
        'DB_PORT'            => $read('DB_PORT', '3306'),
        'DB_USER'            => $read('DB_USER', ''),
        'DB_PASS'            => $read('DB_PASS', ''),
        'DB_NAME'            => $read('DB_NAME', 'webservice_mahasiswa'),
        'SQLITE_PATH'        => $read('SQLITE_PATH', __DIR__ . '/data/webservice.sqlite'),
        'DEFAULT_ADMIN_USER' => $read('DEFAULT_ADMIN_USER', 'admin'),
        'DEFAULT_ADMIN_PASS' => $read('DEFAULT_ADMIN_PASS', 'admin123'),
    ];

    return $config;
}

/**
 * Initializes SQLite tables and default admin user when running in zero-config SQLite mode.
 */
function initialize_sqlite_schema(PDO $pdo, array $cfg): void
{
    $pdo->exec('PRAGMA foreign_keys = ON');
    $pdo->exec('
        CREATE TABLE IF NOT EXISTS data (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            NIM VARCHAR(15) NOT NULL UNIQUE,
            Nama VARCHAR(100) NOT NULL,
            Jurusan VARCHAR(100) NOT NULL,
            Alamat TEXT NOT NULL,
            foto VARCHAR(255) NOT NULL DEFAULT ""
        )
    ');
    $pdo->exec('
        CREATE TABLE IF NOT EXISTS users (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            username VARCHAR(50) NOT NULL UNIQUE,
            password VARCHAR(255) NOT NULL
        )
    ');
    $pdo->exec('
        CREATE TABLE IF NOT EXISTS auth_tokens (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            user_id INTEGER NOT NULL,
            token_hash CHAR(64) NOT NULL UNIQUE,
            expires_at DATETIME NOT NULL,
            created_at DATETIME NOT NULL,
            FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
        )
    ');

    $count = (int) $pdo->query('SELECT COUNT(*) FROM users')->fetchColumn();
    if ($count === 0) {
        $stmt = $pdo->prepare('INSERT INTO users (username, password) VALUES (:username, :password)');
        $stmt->execute([
            ':username' => $cfg['DEFAULT_ADMIN_USER'],
            ':password' => password_hash($cfg['DEFAULT_ADMIN_PASS'], PASSWORD_DEFAULT),
        ]);
    }
}

/**
 * Returns a shared hardened PDO database connection.
 */
function get_db(): PDO
{
    static $pdo = null;
    if ($pdo instanceof PDO) {
        return $pdo;
    }

    $cfg = app_config();
    $options = [
        PDO::ATTR_ERRMODE            => PDO::ERRMODE_EXCEPTION,
        PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        PDO::ATTR_EMULATE_PREPARES   => false,
    ];

    try {
        if ($cfg['DB_DRIVER'] === 'sqlite') {
            $sqlitePath = $cfg['SQLITE_PATH'];
            $dir = dirname($sqlitePath);
            if (!is_dir($dir)) {
                mkdir($dir, 0755, true);
            }
            $pdo = new PDO('sqlite:' . $sqlitePath, null, null, $options);
            initialize_sqlite_schema($pdo, $cfg);
            return $pdo;
        }

        $dsn = sprintf(
            'mysql:host=%s;port=%s;dbname=%s;charset=utf8mb4',
            $cfg['DB_HOST'],
            $cfg['DB_PORT'],
            $cfg['DB_NAME']
        );
        $pdo = new PDO($dsn, $cfg['DB_USER'], $cfg['DB_PASS'], $options);
        return $pdo;
    } catch (PDOException $e) {
        error_log('Database connection error: ' . $e->getMessage());
        if (!headers_sent()) {
            header('Content-Type: application/json; charset=utf-8');
            header('Cache-Control: no-store, no-cache, must-revalidate');
            http_response_code(500);
        }
        echo json_encode([
            'status' => 'gagal',
            'pesan'  => 'Koneksi database gagal. Periksa konfigurasi server.',
        ], JSON_UNESCAPED_UNICODE);
        exit();
    }
}
