<?php
declare(strict_types=1);

require_once __DIR__ . '/koneksi.php';

const MAX_PHOTO_BYTES = 2097152; // 2 MB
const MAX_IMAGE_DIMENSION = 4096;
const TOKEN_TTL_SECONDS = 604800; // 7 days

const ALLOWED_IMAGE_MIMES = [
    'image/jpeg' => ['ext' => 'jpg',  'type' => IMAGETYPE_JPEG],
    'image/png'  => ['ext' => 'png',  'type' => IMAGETYPE_PNG],
    'image/webp' => ['ext' => 'webp', 'type' => IMAGETYPE_WEBP],
];

function send_security_headers(): void
{
    if (headers_sent()) {
        return;
    }
    header('X-Content-Type-Options: nosniff');
    header('X-Frame-Options: DENY');
    header('Referrer-Policy: strict-origin-when-cross-origin');
}

function send_json(array $payload, int $status = 200): never
{
    send_security_headers();
    header('Content-Type: application/json; charset=utf-8');
    header('Cache-Control: no-store, no-cache, must-revalidate');
    header('Pragma: no-cache');
    http_response_code($status);
    echo json_encode($payload, JSON_UNESCAPED_UNICODE);
    exit();
}

function require_method(string $expected): void
{
    $method = strtoupper($_SERVER['REQUEST_METHOD'] ?? 'GET');
    if ($method !== strtoupper($expected)) {
        send_json([
            'status' => 'gagal',
            'pesan'  => 'Metode HTTP tidak diizinkan.',
        ], 405);
    }
}

function is_https_request(): bool
{
    if (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off') {
        return true;
    }
    if (isset($_SERVER['HTTP_X_FORWARDED_PROTO']) && strtolower((string) $_SERVER['HTTP_X_FORWARDED_PROTO']) === 'https') {
        return true;
    }
    return false;
}

function start_secure_session(): void
{
    if (session_status() === PHP_SESSION_ACTIVE) {
        return;
    }

    ini_set('session.use_strict_mode', '1');
    ini_set('session.use_only_cookies', '1');

    session_set_cookie_params([
        'lifetime' => 0,
        'path'     => '/',
        'secure'   => is_https_request(),
        'httponly' => true,
        'samesite' => 'Lax',
    ]);
    session_start();
}

function get_csrf_token(): string
{
    start_secure_session();
    if (empty($_SESSION['csrf_token']) || !is_string($_SESSION['csrf_token'])) {
        $_SESSION['csrf_token'] = bin2hex(random_bytes(32));
    }
    return $_SESSION['csrf_token'];
}

function get_bearer_token(): ?string
{
    $header = $_SERVER['HTTP_AUTHORIZATION'] ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION'] ?? null;
    if ($header === null && function_exists('getallheaders')) {
        foreach (getallheaders() as $name => $value) {
            if (strcasecmp((string) $name, 'Authorization') === 0) {
                $header = (string) $value;
                break;
            }
        }
    }

    if (!is_string($header) || $header === '') {
        return null;
    }

    if (preg_match('/^\s*Bearer\s+([A-Za-z0-9._-]{16,256})\s*$/i', $header, $matches) === 1) {
        return $matches[1];
    }

    return null;
}

function verify_csrf_token(): bool
{
    start_secure_session();
    $expected = $_SESSION['csrf_token'] ?? '';
    if (!is_string($expected) || $expected === '') {
        return false;
    }

    $provided = $_SERVER['HTTP_X_CSRF_TOKEN'] ?? ($_POST['_csrf'] ?? '');
    if (!is_string($provided) || $provided === '') {
        return false;
    }

    return hash_equals($expected, $provided);
}

/**
 * Enforces authentication via Bearer token (mobile/API) or hardened PHP session (web panel).
 * When authenticated via web session on a mutating request, validates the CSRF token.
 */
function require_auth(PDO $pdo, bool $requireCsrf = false): array
{
    $token = get_bearer_token();
    if ($token !== null) {
        $hash = hash('sha256', $token);
        $nowUtc = gmdate('Y-m-d H:i:s');
        $stmt = $pdo->prepare('
            SELECT u.id, u.username
            FROM auth_tokens t
            INNER JOIN users u ON u.id = t.user_id
            WHERE t.token_hash = :hash AND t.expires_at > :now
            LIMIT 1
        ');
        $stmt->execute([
            ':hash' => $hash,
            ':now'  => $nowUtc,
        ]);
        $user = $stmt->fetch();
        if ($user !== false) {
            return [
                'id'       => (int) $user['id'],
                'username' => (string) $user['username'],
                'mode'     => 'bearer',
            ];
        }
        send_json([
            'status' => 'gagal',
            'pesan'  => 'Sesi token tidak valid atau telah kedaluwarsa.',
        ], 401);
    }

    start_secure_session();
    if (!empty($_SESSION['user_id']) && !empty($_SESSION['username'])) {
        if ($requireCsrf && !verify_csrf_token()) {
            send_json([
                'status' => 'gagal',
                'pesan'  => 'Token keamanan (CSRF) tidak valid. Muat ulang halaman.',
            ], 403);
        }
        return [
            'id'       => (int) $_SESSION['user_id'],
            'username' => (string) $_SESSION['username'],
            'mode'     => 'session',
        ];
    }

    send_json([
        'status' => 'gagal',
        'pesan'  => 'Autentikasi diperlukan. Silakan login terlebih dahulu.',
    ], 401);
}

/**
 * Validates and normalizes student CRUD form inputs.
 *
 * @return array{0: array<string, string>, 1: list<string>}
 */
function validate_student_input(array $source): array
{
    $nim     = trim((string) ($source['NIM'] ?? ''));
    $nama    = trim((string) ($source['Nama'] ?? ''));
    $jurusan = trim((string) ($source['Jurusan'] ?? ''));
    $alamat  = trim((string) ($source['Alamat'] ?? ''));

    $errors = [];
    if ($nim === '') {
        $errors[] = 'NIM wajib diisi.';
    } elseif (preg_match('/^[A-Za-z0-9._-]{3,15}$/', $nim) !== 1) {
        $errors[] = 'NIM harus 3-15 karakter (huruf, angka, titik, atau tanda hubung).';
    }

    if ($nama === '') {
        $errors[] = 'Nama wajib diisi.';
    } elseif (mb_strlen($nama, 'UTF-8') > 100) {
        $errors[] = 'Nama maksimal 100 karakter.';
    }

    if ($jurusan === '') {
        $errors[] = 'Jurusan wajib diisi.';
    } elseif (mb_strlen($jurusan, 'UTF-8') > 100) {
        $errors[] = 'Jurusan maksimal 100 karakter.';
    }

    if ($alamat === '') {
        $errors[] = 'Alamat wajib diisi.';
    } elseif (mb_strlen($alamat, 'UTF-8') > 500) {
        $errors[] = 'Alamat maksimal 500 karakter.';
    }

    return [
        [
            'NIM'     => $nim,
            'Nama'    => $nama,
            'Jurusan' => $jurusan,
            'Alamat'  => $alamat,
        ],
        $errors,
    ];
}

function get_upload_dir(): string
{
    $dir = __DIR__ . '/uploads/';
    if (!is_dir($dir)) {
        mkdir($dir, 0755, true);
    }
    return $dir;
}

/**
 * Validates and saves an uploaded student photo securely.
 * Never trusts client filenames or extensions; strips polyglot payloads via GD when available.
 */
function handle_photo_upload(array $file): string
{
    $error = (int) ($file['error'] ?? UPLOAD_ERR_NO_FILE);
    if ($error === UPLOAD_ERR_INI_SIZE || $error === UPLOAD_ERR_FORM_SIZE) {
        send_json(['status' => 'gagal', 'pesan' => 'Ukuran foto maksimal 2 MB.'], 422);
    }
    if ($error !== UPLOAD_ERR_OK) {
        send_json(['status' => 'gagal', 'pesan' => 'Gagal mengunggah file foto.'], 400);
    }

    $size = (int) ($file['size'] ?? 0);
    if ($size <= 0 || $size > MAX_PHOTO_BYTES) {
        send_json(['status' => 'gagal', 'pesan' => 'Ukuran foto harus antara 1 byte dan 2 MB.'], 422);
    }

    $tmpPath = (string) ($file['tmp_name'] ?? '');
    if ($tmpPath === '' || !is_uploaded_file($tmpPath)) {
        send_json(['status' => 'gagal', 'pesan' => 'File unggahan tidak valid.'], 400);
    }

    $finfo = new finfo(FILEINFO_MIME_TYPE);
    $mime = $finfo->file($tmpPath);
    if (!is_string($mime) || !isset(ALLOWED_IMAGE_MIMES[$mime])) {
        send_json([
            'status' => 'gagal',
            'pesan'  => 'Tipe file tidak diizinkan. Gunakan JPG, PNG, atau WEBP.',
        ], 422);
    }

    $imageInfo = @getimagesize($tmpPath);
    $expected = ALLOWED_IMAGE_MIMES[$mime];
    if (
        $imageInfo === false
        || (int) $imageInfo[0] < 1
        || (int) $imageInfo[1] < 1
        || (int) $imageInfo[0] > MAX_IMAGE_DIMENSION
        || (int) $imageInfo[1] > MAX_IMAGE_DIMENSION
        || (int) $imageInfo[2] !== $expected['type']
    ) {
        send_json([
            'status' => 'gagal',
            'pesan'  => 'File bukan gambar JPG, PNG, atau WEBP yang valid.',
        ], 422);
    }

    $filename = bin2hex(random_bytes(16)) . '.' . $expected['ext'];
    $destPath = get_upload_dir() . $filename;

    // Defense-in-depth: re-encode through GD when available to strip any trailing polyglot bytes.
    if (reencode_image_with_gd($tmpPath, $destPath, $mime)) {
        return $filename;
    }

    if (!move_uploaded_file($tmpPath, $destPath)) {
        send_json(['status' => 'gagal', 'pesan' => 'Gagal menyimpan file foto di server.'], 500);
    }

    return $filename;
}

function reencode_image_with_gd(string $srcPath, string $destPath, string $mime): bool
{
    if (!extension_loaded('gd')) {
        return false;
    }

    $img = match ($mime) {
        'image/jpeg' => function_exists('imagecreatefromjpeg') ? @imagecreatefromjpeg($srcPath) : false,
        'image/png'  => function_exists('imagecreatefrompng')  ? @imagecreatefrompng($srcPath)  : false,
        'image/webp' => function_exists('imagecreatefromwebp') ? @imagecreatefromwebp($srcPath) : false,
        default      => false,
    };

    if ($img === false) {
        send_json([
            'status' => 'gagal',
            'pesan'  => 'Gambar rusak atau tidak dapat diproses.',
        ], 422);
    }

    $saved = match ($mime) {
        'image/jpeg' => @imagejpeg($img, $destPath, 88),
        'image/png'  => (function ($im, $dest): bool {
            imagesavealpha($im, true);
            return @imagepng($im, $dest, 6);
        })($img, $destPath),
        'image/webp' => function_exists('imagewebp') ? @imagewebp($img, $destPath, 85) : false,
        default      => false,
    };

    imagedestroy($img);
    return $saved;
}

function delete_photo_file(?string $filename): void
{
    if ($filename === null || $filename === '') {
        return;
    }
    $clean = basename($filename);
    if (preg_match('/^[A-Za-z0-9._-]+\.(jpg|jpeg|png|webp)$/i', $clean) !== 1) {
        return;
    }
    $uploadRoot = realpath(__DIR__ . '/uploads');
    if ($uploadRoot === false) {
        return;
    }
    $target = realpath($uploadRoot . DIRECTORY_SEPARATOR . $clean);
    if ($target !== false && str_starts_with($target, $uploadRoot . DIRECTORY_SEPARATOR) && is_file($target)) {
        @unlink($target);
    }
}

function is_duplicate_key_error(PDOException $e): bool
{
    $sqlState = (string) $e->getCode();
    if ($sqlState === '23000') {
        return true;
    }
    $msg = strtolower($e->getMessage());
    return str_contains($msg, 'duplicate') || str_contains($msg, 'unique constraint');
}
