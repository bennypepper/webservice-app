<?php
declare(strict_types=1);

require_once __DIR__ . '/bootstrap.php';

require_method('GET');
$pdo = get_db();
require_auth($pdo, false);

$keyword = trim((string) ($_GET['cari'] ?? ''));
$jurusan = trim((string) ($_GET['jurusan'] ?? ''));

$conditions = [];
$params = [];

if ($keyword !== '') {
    $conditions[] = '(Nama LIKE :kw OR NIM LIKE :kw OR Jurusan LIKE :kw OR Alamat LIKE :kw)';
    $params[':kw'] = '%' . $keyword . '%';
}

if ($jurusan !== '') {
    $conditions[] = 'Jurusan = :jurusan';
    $params[':jurusan'] = $jurusan;
}

$sql = 'SELECT id, NIM, Nama, Jurusan, Alamat, foto FROM data';
if ($conditions !== []) {
    $sql .= ' WHERE ' . implode(' AND ', $conditions);
}
$sql .= ' ORDER BY id DESC';

$stmt = $pdo->prepare($sql);
$stmt->execute($params);
$rows = $stmt->fetchAll();

// Normalize id to string for backward compatibility with existing JSON consumers.
$response = array_map(static function (array $row): array {
    return [
        'id'      => (string) $row['id'],
        'NIM'     => (string) $row['NIM'],
        'Nama'    => (string) $row['Nama'],
        'Jurusan' => (string) $row['Jurusan'],
        'Alamat'  => (string) $row['Alamat'],
        'foto'    => (string) ($row['foto'] ?? ''),
    ];
}, $rows);

send_json($response, 200);
