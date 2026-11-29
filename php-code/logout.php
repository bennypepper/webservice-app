<?php
declare(strict_types=1);

require_once __DIR__ . '/bootstrap.php';

require_method('POST');
$pdo = get_db();

$bearerToken = get_bearer_token();
if ($bearerToken !== null) {
    $stmt = $pdo->prepare('DELETE FROM auth_tokens WHERE token_hash = :hash');
    $stmt->execute([':hash' => hash('sha256', $bearerToken)]);
} else {
    start_secure_session();
    if (!empty($_SESSION['user_id']) && !verify_csrf_token()) {
        send_json([
            'status' => 'gagal',
            'pesan'  => 'Token keamanan (CSRF) tidak valid.',
        ], 403);
    }
}

start_secure_session();
$_SESSION = [];
if (ini_get('session.use_cookies')) {
    $params = session_get_cookie_params();
    setcookie(session_name(), '', [
        'expires'  => time() - 42000,
        'path'     => $params['path'],
        'domain'   => $params['domain'],
        'secure'   => (bool) $params['secure'],
        'httponly' => (bool) $params['httponly'],
        'samesite' => $params['samesite'] ?: 'Lax',
    ]);
}
session_destroy();

send_json([
    'status' => 'sukses',
    'pesan'  => 'Logout berhasil.',
], 200);
