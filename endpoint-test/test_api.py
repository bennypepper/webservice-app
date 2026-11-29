"""
Deterministic integration test suite for the Student CRUD PHP Web Service.

Runs against a local PHP server (e.g., `DB_DRIVER=sqlite php -S 127.0.0.1:8080 -t php-code`
or `docker compose up`) with zero third-party hosting or browser workarounds.

Usage:
    BASE_URL=http://127.0.0.1:8080 python -m unittest discover -s endpoint-test -v
"""

from __future__ import annotations

import json
import os
import struct
import unittest
import urllib.error
import urllib.parse
import urllib.request
import uuid
import zlib


BASE_URL = os.environ.get("BASE_URL", "http://127.0.0.1:8080").rstrip("/")
ADMIN_USER = os.environ.get("TEST_ADMIN_USER", "admin")
ADMIN_PASS = os.environ.get("TEST_ADMIN_PASS", "admin123")


def _make_valid_png_1x1() -> bytes:
    """Generates a valid minimal 1x1 RGB PNG image in pure Python."""
    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", 1, 1, 8, 2, 0, 0, 0)
    raw_scanline = b"\x00\x20\x40\x2c"
    idat = zlib.compress(raw_scanline)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")


def _encode_multipart(fields: dict[str, str], files: dict[str, tuple[str, bytes, str]]) -> tuple[bytes, str]:
    boundary = "----WebServiceTestBoundary" + uuid.uuid4().hex
    parts: list[bytes] = []
    for name, value in fields.items():
        parts.append(
            f"--{boundary}\r\n"
            f'Content-Disposition: form-data; name="{name}"\r\n\r\n'
            f"{value}\r\n".encode("utf-8")
        )
    for field_name, (filename, content, content_type) in files.items():
        header = (
            f"--{boundary}\r\n"
            f'Content-Disposition: form-data; name="{field_name}"; filename="{filename}"\r\n'
            f"Content-Type: {content_type}\r\n\r\n"
        ).encode("utf-8")
        parts.append(header + content + b"\r\n")
    parts.append(f"--{boundary}--\r\n".encode("utf-8"))
    return b"".join(parts), f"multipart/form-data; boundary={boundary}"


def _request(
    method: str,
    path: str,
    *,
    data: dict[str, str] | None = None,
    files: dict[str, tuple[str, bytes, str]] | None = None,
    token: str | None = None,
) -> tuple[int, dict[str, str], str]:
    url = BASE_URL + path
    headers: dict[str, str] = {"Accept": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"

    body: bytes | None = None
    if files is not None:
        body, content_type = _encode_multipart(data or {}, files)
        headers["Content-Type"] = content_type
    elif data is not None:
        body = urllib.parse.urlencode(data).encode("utf-8")
        headers["Content-Type"] = "application/x-www-form-urlencoded"

    req = urllib.request.Request(url, data=body, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            return resp.status, dict(resp.headers.items()), resp.read().decode("utf-8")
    except urllib.error.HTTPError as err:
        return err.code, dict(err.headers.items()), err.read().decode("utf-8")


class StudentWebServiceIntegrationTest(unittest.TestCase):
    token: str = ""

    @classmethod
    def setUpClass(cls) -> None:
        status, _, raw = _request(
            "POST",
            "/login.php",
            data={"username": ADMIN_USER, "password": ADMIN_PASS},
        )
        if status != 200:
            raise AssertionError(f"Admin login failed ({status}): {raw}")
        payload = json.loads(raw)
        cls.token = payload["token"]

    def test_01_unauthenticated_endpoints_return_401(self) -> None:
        for method, path in [
            ("GET", "/mahasiswa.php"),
            ("POST", "/insert.php"),
            ("POST", "/update.php"),
            ("POST", "/delete.php"),
        ]:
            status, _, raw = _request(method, path)
            self.assertEqual(status, 401, f"{method} {path} should require auth: {raw}")

    def test_02_login_rejects_invalid_and_sqli_payloads(self) -> None:
        for username, password in [
            ("admin", "wrong-password"),
            ("admin' OR '1'='1", "anything"),
            ("' UNION SELECT 1,'admin','x' -- ", "x"),
        ]:
            status, _, raw = _request(
                "POST",
                "/login.php",
                data={"username": username, "password": password},
            )
            self.assertEqual(status, 401, f"Login should reject ({username}): {raw}")

    def test_03_crud_lifecycle_validation_and_security(self) -> None:
        nim = "3126" + uuid.uuid4().hex[:6].upper()

        # Validation rejects empty required fields
        status, _, _ = _request(
            "POST",
            "/insert.php",
            data={"NIM": "", "Nama": "", "Jurusan": "", "Alamat": ""},
            token=self.token,
        )
        self.assertEqual(status, 422)

        # Reject fake PHP script upload disguised as image
        status, _, raw = _request(
            "POST",
            "/insert.php",
            data={
                "NIM": nim,
                "Nama": "Invalid Upload",
                "Jurusan": "Teknik Informatika",
                "Alamat": "Malang",
            },
            files={"foto": ("evil.php", b"<?php echo 'pwned'; ?>", "image/jpeg")},
            token=self.token,
        )
        self.assertEqual(status, 422, f"Plain PHP upload must be rejected: {raw}")

        # Polyglot PNG with .php filename must NEVER be saved with .php extension
        polyglot_png = _make_valid_png_1x1() + b"<?php echo 'polyglot'; ?>"
        status, _, raw = _request(
            "POST",
            "/insert.php",
            data={
                "NIM": nim,
                "Nama": "Ma'ruf <script>alert(1)</script>",
                "Jurusan": "Teknik Informatika",
                "Alamat": "Jl. Villa Puncak Tidar, Malang",
            },
            files={"foto": ("shell.php", polyglot_png, "image/png")},
            token=self.token,
        )
        self.assertEqual(status, 201, f"Valid insert failed: {raw}")
        created = json.loads(raw)["data"]
        student_id = created["id"]
        saved_foto = created["foto"]
        self.assertTrue(saved_foto.endswith(".png"), f"Uploaded file must force .png extension, got: {saved_foto}")
        self.assertNotIn(".php", saved_foto.lower())

        # Duplicate NIM returns 409 Conflict
        status, _, _ = _request(
            "POST",
            "/insert.php",
            data={
                "NIM": nim,
                "Nama": "Duplicate Student",
                "Jurusan": "Teknik Informatika",
                "Alamat": "Malang",
            },
            token=self.token,
        )
        self.assertEqual(status, 409)

        # Search finds created record and SQLi search payload is safely parameterized
        status, _, raw = _request("GET", f"/mahasiswa.php?cari={urllib.parse.quote(nim)}", token=self.token)
        self.assertEqual(status, 200)
        rows = json.loads(raw)
        self.assertEqual(len(rows), 1)
        self.assertEqual(rows[0]["id"], student_id)

        sqli_query = urllib.parse.quote("' UNION SELECT 1,2,3,4,5,6 -- ")
        status, _, raw = _request("GET", f"/mahasiswa.php?cari={sqli_query}", token=self.token)
        self.assertEqual(status, 200)
        self.assertEqual(json.loads(raw), [])

        # Update record by id (including photo replacement)
        status, _, raw = _request(
            "POST",
            "/update.php",
            data={
                "id": student_id,
                "NIM": nim,
                "Nama": "Ma'ruf Updated",
                "Jurusan": "Sistem Informasi",
                "Alamat": "Jl. Dieng Atas No. 12, Malang",
            },
            token=self.token,
        )
        self.assertEqual(status, 200, f"Update failed: {raw}")
        self.assertEqual(json.loads(raw)["data"]["Nama"], "Ma'ruf Updated")

        # Update non-existent ID returns 404
        status, _, _ = _request(
            "POST",
            "/update.php",
            data={
                "id": "9999999",
                "NIM": "9999999",
                "Nama": "Ghost",
                "Jurusan": "TI",
                "Alamat": "Nowhere",
            },
            token=self.token,
        )
        self.assertEqual(status, 404)

        # SQLi delete attempt must NOT delete anything and must return 404
        status, _, _ = _request(
            "POST",
            "/delete.php",
            data={"NIM": "' OR '1'='1"},
            token=self.token,
        )
        self.assertEqual(status, 404)

        # Verify record still exists after SQLi delete attempt
        status, _, raw = _request("GET", f"/mahasiswa.php?cari={urllib.parse.quote(nim)}", token=self.token)
        self.assertEqual(status, 200)
        self.assertEqual(len(json.loads(raw)), 1)

        # Clean delete returns 200, second delete returns 404
        status, _, raw = _request("POST", "/delete.php", data={"id": student_id}, token=self.token)
        self.assertEqual(status, 200, f"Delete failed: {raw}")

        status, _, _ = _request("POST", "/delete.php", data={"id": student_id}, token=self.token)
        self.assertEqual(status, 404)

    def test_04_logout_revokes_bearer_token(self) -> None:
        status, _, raw = _request(
            "POST",
            "/login.php",
            data={"username": ADMIN_USER, "password": ADMIN_PASS},
        )
        self.assertEqual(status, 200)
        temp_token = json.loads(raw)["token"]

        status, _, _ = _request("POST", "/logout.php", token=temp_token)
        self.assertEqual(status, 200)

        status, _, _ = _request("GET", "/mahasiswa.php", token=temp_token)
        self.assertEqual(status, 401)


if __name__ == "__main__":
    unittest.main()
