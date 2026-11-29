<?php
declare(strict_types=1);

require_once __DIR__ . '/bootstrap.php';

require_method('POST');
$pdo = get_db();
require_auth($pdo, true);

$id          = trim((string) ($_POST['id'] ?? ''));
$originalNim = trim((string) ($_POST['original_nim'] ?? ($_POST['NIM'] ?? '')));

if ($id === '' && $originalNim === '') {
    send_json([
        'status' => 'gagal',
        'pesan'  => 'Parameter id atau NIM diperlukan.',
    ], 422);
}

[$data, $errors] = validate_student_input($_POST);
if ($errors !== []) {
    send_json([
        'status' => 'gagal',
        'pesan'  => implode(' ', $errors),
    ], 422);
}

if ($id !== '') {
    if (ctype_digit($id) === false) {
        send_json(['status' => 'gagal', 'pesan' => 'Parameter id tidak valid.'], 422);
    }
    $findStmt = $pdo->prepare('SELECT id, NIM, foto FROM data WHERE id = :id LIMIT 1');
    $findStmt->execute([':id' => (int) $id]);
} else {
    $findStmt = $pdo->prepare('SELECT id, NIM, foto FROM data WHERE NIM = :nim LIMIT 1');
    $findStmt->execute([':nim' => $originalNim]);
}

$existing = $findStmt->fetch();
if ($existing === false) {
    send_json([
        'status' => 'gagal',
        'pesan'  => 'Data mahasiswa tidak ditemukan.',
    ], 404);
}

$oldFoto    = (string) ($existing['foto'] ?? '');
$newFoto    = null;
$removeFoto = in_array(strtolower(trim((string) ($_POST['remove_foto'] ?? ''))), ['1', 'true', 'yes'], true);

if (isset($_FILES['foto']) && (int) ($_FILES['foto']['error'] ?? UPLOAD_ERR_NO_FILE) !== UPLOAD_ERR_NO_FILE) {
    $newFoto = handle_photo_upload($_FILES['foto']);
}

$finalFoto = $oldFoto;
if ($newFoto !== null) {
    $finalFoto = $newFoto;
} elseif ($removeFoto) {
    $finalFoto = '';
}

try {
    $updateStmt = $pdo->prepare('
        UPDATE data
        SET NIM = :nim, Nama = :nama, Jurusan = :jurusan, Alamat = :alamat, foto = :foto
        WHERE id = :id
    ');
    $updateStmt->execute([
        ':nim'     => $data['NIM'],
        ':nama'    => $data['Nama'],
        ':jurusan' => $data['Jurusan'],
        ':alamat'  => $data['Alamat'],
        ':foto'    => $finalFoto,
        ':id'      => (int) $existing['id'],
    ]);

    if (($newFoto !== null || $removeFoto) && $oldFoto !== '' && $oldFoto !== $finalFoto) {
        delete_photo_file($oldFoto);
    }

    send_json([
        'status' => 'sukses',
        'pesan'  => 'Data berhasil diupdate.',
        'data'   => [
            'id'      => (string) $existing['id'],
            'NIM'     => $data['NIM'],
            'Nama'    => $data['Nama'],
            'Jurusan' => $data['Jurusan'],
            'Alamat'  => $data['Alamat'],
            'foto'    => $finalFoto,
        ],
    ], 200);
} catch (PDOException $e) {
    if ($newFoto !== null) {
        delete_photo_file($newFoto);
    }

    if (is_duplicate_key_error($e)) {
        send_json([
            'status' => 'gagal',
            'pesan'  => 'NIM sudah digunakan oleh mahasiswa lain.',
        ], 409);
    }

    error_log('Update student error: ' . $e->getMessage());
    send_json([
        'status' => 'gagal',
        'pesan'  => 'Gagal memperbarui data mahasiswa.',
    ], 500);
}
