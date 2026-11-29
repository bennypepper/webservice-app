<?php
declare(strict_types=1);

require_once __DIR__ . '/bootstrap.php';

require_method('POST');
$pdo = get_db();
require_auth($pdo, true);

$id  = trim((string) ($_POST['id'] ?? ''));
$nim = trim((string) ($_POST['NIM'] ?? ''));

if ($id === '' && $nim === '') {
    send_json([
        'status' => 'gagal',
        'pesan'  => 'Parameter id atau NIM diperlukan.',
    ], 422);
}

if ($id !== '') {
    if (ctype_digit($id) === false) {
        send_json(['status' => 'gagal', 'pesan' => 'Parameter id tidak valid.'], 422);
    }
    $findStmt = $pdo->prepare('SELECT id, foto FROM data WHERE id = :id LIMIT 1');
    $findStmt->execute([':id' => (int) $id]);
} else {
    $findStmt = $pdo->prepare('SELECT id, foto FROM data WHERE NIM = :nim LIMIT 1');
    $findStmt->execute([':nim' => $nim]);
}

$existing = $findStmt->fetch();
if ($existing === false) {
    send_json([
        'status' => 'gagal',
        'pesan'  => 'Data mahasiswa tidak ditemukan.',
    ], 404);
}

try {
    $delStmt = $pdo->prepare('DELETE FROM data WHERE id = :id');
    $delStmt->execute([':id' => (int) $existing['id']]);

    delete_photo_file((string) ($existing['foto'] ?? ''));

    send_json([
        'status' => 'sukses',
        'pesan'  => 'Data berhasil dihapus.',
    ], 200);
} catch (PDOException $e) {
    error_log('Delete student error: ' . $e->getMessage());
    send_json([
        'status' => 'gagal',
        'pesan'  => 'Gagal menghapus data mahasiswa.',
    ], 500);
}
