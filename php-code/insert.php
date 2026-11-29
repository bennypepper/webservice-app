<?php
declare(strict_types=1);

require_once __DIR__ . '/bootstrap.php';

require_method('POST');
$pdo = get_db();
require_auth($pdo, true);

[$data, $errors] = validate_student_input($_POST);
if ($errors !== []) {
    send_json([
        'status' => 'gagal',
        'pesan'  => implode(' ', $errors),
    ], 422);
}

$foto = '';
if (isset($_FILES['foto']) && (int) ($_FILES['foto']['error'] ?? UPLOAD_ERR_NO_FILE) !== UPLOAD_ERR_NO_FILE) {
    $foto = handle_photo_upload($_FILES['foto']);
}

try {
    $stmt = $pdo->prepare('
        INSERT INTO data (NIM, Nama, Jurusan, Alamat, foto)
        VALUES (:nim, :nama, :jurusan, :alamat, :foto)
    ');
    $stmt->execute([
        ':nim'     => $data['NIM'],
        ':nama'    => $data['Nama'],
        ':jurusan' => $data['Jurusan'],
        ':alamat'  => $data['Alamat'],
        ':foto'    => $foto,
    ]);

    $insertedId = (string) $pdo->lastInsertId();
    send_json([
        'status' => 'sukses',
        'pesan'  => 'Data berhasil ditambah.',
        'data'   => [
            'id'      => $insertedId,
            'NIM'     => $data['NIM'],
            'Nama'    => $data['Nama'],
            'Jurusan' => $data['Jurusan'],
            'Alamat'  => $data['Alamat'],
            'foto'    => $foto,
        ],
    ], 201);
} catch (PDOException $e) {
    // Roll back uploaded file on DB failure so no orphans remain on disk.
    delete_photo_file($foto);

    if (is_duplicate_key_error($e)) {
        send_json([
            'status' => 'gagal',
            'pesan'  => 'NIM sudah terdaftar.',
        ], 409);
    }

    error_log('Insert student error: ' . $e->getMessage());
    send_json([
        'status' => 'gagal',
        'pesan'  => 'Gagal menyimpan data mahasiswa.',
    ], 500);
}
