<?php
declare(strict_types=1);

require_once __DIR__ . '/bootstrap.php';

require_method('POST');
$pdo = get_db();

$username = trim((string) ($_POST['username'] ?? ''));
$password = (string) ($_POST['password'] ?? '');

if ($username === '' || $password === '') {
    send_json([
        'status' => 'gagal',
        'pesan'  => 'Username dan password wajib diisi.',
    ], 422);
}

$stmt = $pdo->prepare('SELECT id, username, password FROM users WHERE username = :username LIMIT 1');
$stmt->execute([':username' => $username]);
$user = $stmt->fetch();

// Constant-work verification to avoid username timing enumeration.
$dummyHash = '$2y$10$usesomesillystringfore7hnbRJHxXVLeakoG8K30oukPsA.ztMG';
$storedHash = is_array($user) ? (string) $user['password'] : $dummyHash;
$valid = password_verify($password, $storedHash) && is_array($user);

if (!$valid) {
    send_json([
        'status' => 'gagal',
        'pesan'  => 'Username atau password salah.',
    ], 401);
}

// Upgrade hash algorithm transparently if needed.
if (password_needs_rehash($storedHash, PASSWORD_DEFAULT)) {
    $rehashStmt = $pdo->prepare('UPDATE users SET password = :hash WHERE id = :id');
    $rehashStmt->execute([
        ':hash' => password_hash($password, PASSWORD_DEFAULT),
        ':id'   => (int) $user['id'],
    ]);
}

start_secure_session();
session_regenerate_id(true);
$_SESSION['user_id']    = (int) $user['id'];
$_SESSION['username']   = (string) $user['username'];
$_SESSION['csrf_token'] = bin2hex(random_bytes(32));

// Issue Bearer token for native Android / API clients and prune expired tokens.
$rawToken   = bin2hex(random_bytes(32));
$tokenHash  = hash('sha256', $rawToken);
$nowUtc     = gmdate('Y-m-d H:i:s');
$expiresUtc = gmdate('Y-m-d H:i:s', time() + TOKEN_TTL_SECONDS);

$pruneStmt = $pdo->prepare('DELETE FROM auth_tokens WHERE expires_at <= :now');
$pruneStmt->execute([':now' => $nowUtc]);

$insertTokenStmt = $pdo->prepare('
    INSERT INTO auth_tokens (user_id, token_hash, expires_at, created_at)
    VALUES (:user_id, :token_hash, :expires_at, :created_at)
');
$insertTokenStmt->execute([
    ':user_id'    => (int) $user['id'],
    ':token_hash' => $tokenHash,
    ':expires_at' => $expiresUtc,
    ':created_at' => $nowUtc,
]);

send_json([
    'status' => 'sukses',
    'pesan'  => 'Login berhasil.',
    'token'  => $rawToken,
    'csrf'   => $_SESSION['csrf_token'],
    'user'   => [
        'id'       => (int) $user['id'],
        'username' => (string) $user['username'],
    ],
], 200);
