<?php
$host = "REDACTED_DB_HOST";
$user = "REDACTED_DB_USER";
$pass = "REDACTED_DB_PASSWORD";
$db   = "REDACTED_DB_NAME";

$koneksi = mysqli_connect($host, $user, $pass, $db);

if (mysqli_connect_errno()) {
    echo "Koneksi Gagal: " . mysqli_connect_error();
    exit();
}
?>