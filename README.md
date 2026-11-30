<p align="center">
  <img src="docs/screenshots/records-light.png" alt="Student Registry directory (Light)" width="260" />
  <img src="docs/screenshots/records-dark.png" alt="Student Registry directory (Dark)" width="260" />
  <img src="docs/screenshots/editor.png" alt="Student Registry add record form" width="260" />
</p>

# Student Registry (Android CRUD + PHP Web Service)

An Android native Kotlin MVVM student directory application paired with a hardened PHP 8.2 + MySQL/SQLite REST Web Service and Admin Web Panel, originally built for the Web Service Final Project (Informatics, Ma Chung University) and modernized to `v2.0.0`.

## Highlights

- **Modern Android App (`android/`):** Kotlin 2.1, MVVM (`ViewModel` + `StateFlow`), ViewBinding, Room SQLite, Retrofit 2.11 + OkHttp 4.12, Glide 4.16, R8 release shrinking, `compileSdk/targetSdk 35`, `minSdk 24` (full Android 10+ compatibility), zero Lint errors/warnings.
- **Built-in Offline Demo Mode:** Install the APK and explore full CRUD, real-time search, major filter chips, and permissionless photo picking (`PickVisualMedia`) immediately with pre-seeded Informatics records persisted locally in Room SQLite, with zero server setup required.
- **Self-Hostable PHP Server Mode:** Switch to `PHP Server` mode inside the app, configure any HTTPS backend URL (or local Docker/emulator `http://10.0.2.2:8080/`), and authenticate with Bearer tokens.
- **Academic Index-Card UI (Light & Dark Mode):** Deep Forest Green, Warm Paper, and Antique Gold design system across both Android and the PHP Admin Web Panel, with full Light/Dark mode switching and edge-to-edge `WindowInsets`.
- **Hardened PHP Web Service (`php-code/`):**
  - 100% PDO prepared statements (immune to SQL injection).
  - `password_hash()` / `password_verify()` bcrypt authentication (no plaintext passwords).
  - Enforced dual authentication on every CRUD endpoint: Bearer tokens (`auth_tokens`) for Android and hardened `HttpOnly` sessions + CSRF tokens for the Web Panel.
  - RCE-proof photo uploads: `finfo` + `getimagesize()` validation, server-mapped extensions (`jpg`/`png`/`webp`), GD re-encoding, 2 MB limit, `uploads/.htaccess` script execution block, and automatic cleanup of orphaned photos.
  - XSS-safe Admin Web Panel (`index.php`) built strictly with DOM `textContent` APIs and CSP headers.

## Project Structure

```text
webservice-app/
├── android/                   # Buildable Kotlin MVVM Android Studio / Gradle project
│   ├── app/src/main/          # Kotlin source, Material 3 Light/Dark layouts, vector icons, Room DB
│   └── app/src/test/          # JUnit 4 + MockWebServer + Coroutines unit tests
├── php-code/                  # Hardened PHP 8.2 REST Web Service & Web Admin Panel
│   ├── bootstrap.php          # Security headers, dual auth, CSRF, validation, safe photo upload
│   ├── koneksi.php            # PDO loader (MySQL or zero-config SQLite via env / config.local.php)
│   ├── config.example.php     # Safe local configuration template
│   ├── login.php              # POST: Authenticate user and issue session + Bearer token
│   ├── logout.php             # POST: Revoke Bearer token and destroy session
│   ├── mahasiswa.php          # GET: List or search students (auth required)
│   ├── insert.php             # POST: Create student with optional multipart photo (auth required)
│   ├── update.php             # POST: Update student by id/NIM + photo replace/remove (auth required)
│   ├── delete.php             # POST: Delete student and remove uploaded photo (auth required)
│   ├── index.php              # Academic Light/Dark Web Admin Panel (CSRF + XSS-safe)
│   └── uploads/.htaccess      # Disables PHP/script execution inside uploads/
├── endpoint-test/
│   └── test_api.py            # Deterministic Python API CRUD & security integration tests
├── database.sql               # MySQL 8 schema + bcrypt-seeded development admin user
├── Dockerfile                 # PHP 8.2 Apache image (PDO MySQL/SQLite + GD + hardened config)
├── docker-compose.yml         # 1-command local PHP 8.2 + MySQL 8 stack
└── .github/workflows/ci.yml   # GitHub Actions CI (Android build/test/lint + PHP API tests)
```

## Quick Start

### 1. Android App (Offline Demo or Self-Hosted Server)

Requirements: JDK 17 and Android SDK 35.

```bash
cd android
./gradlew testDebugUnitTest lintDebug assembleDebug
```

- Install `android/app/build/outputs/apk/debug/app-debug.apk` on an Android 7.0+ (API 24+) device or emulator.
- On launch, tap **Enter Offline Demo** to test full CRUD, search, major filtering, Light/Dark mode, and photo picking immediately.
- To connect to your own backend, switch to **PHP Server**, tap **Configure Server**, enter your URL (default `http://10.0.2.2:8080/` for Android Emulator talking to local Docker/PHP), and sign in (default local dev credentials: `admin` / `admin123`).

### 2. Run the PHP Web Service Locally

#### Option A: Docker Compose (PHP 8.2 + MySQL 8)

```bash
cp .env.example .env
docker compose up --build
```

Open `http://127.0.0.1:8080/` in your browser for the Web Admin Panel, or connect the Android Emulator to `http://10.0.2.2:8080/`.

#### Option B: Zero-Config PHP Built-in Server (SQLite)

```bash
DB_DRIVER=sqlite php -S 127.0.0.1:8080 -t php-code
```

#### Option C: Traditional PHP + MySQL Hosting

1. Create a MySQL database and import `database.sql`.
2. Copy `php-code/config.example.php` to `php-code/config.local.php` (never commit `config.local.php`) and fill in your credentials, or configure `DB_HOST`, `DB_USER`, `DB_PASS`, and `DB_NAME` environment variables.
3. Upload `php-code/` to your web root and ensure `uploads/` is writable while `.htaccess` is respected.
4. Change the default `admin` password immediately in production.

### 3. Run Backend Integration Tests

With the local PHP server running on `http://127.0.0.1:8080`:

```bash
BASE_URL=http://127.0.0.1:8080 python -m unittest discover -s endpoint-test -v
```

## REST API Reference

All CRUD endpoints require either an `Authorization: Bearer <token>` header (from `POST /login.php`) or an authenticated session cookie plus `X-CSRF-Token` header on `POST` requests.

| Endpoint | Method | Auth | Description |
|---|---|---|---|
| `/login.php` | `POST` | Public | `username`, `password` -> returns Bearer `token`, `csrf`, and `user` |
| `/logout.php` | `POST` | Bearer / Session+CSRF | Revokes active Bearer token and destroys session |
| `/mahasiswa.php` | `GET` | Required | Lists students (`?cari=` search, `?jurusan=` exact filter) |
| `/insert.php` | `POST` | Required | Multipart/form fields `NIM`, `Nama`, `Jurusan`, `Alamat`, optional `foto` |
| `/update.php` | `POST` | Required | Updates by `id` (or `NIM`), optional `foto` or `remove_foto=1` |
| `/delete.php` | `POST` | Required | Deletes by `id` (or `NIM`) and cleans up stored photo |

## Team Members (Original Academic Project)

- Alfond Manuel Joseph
- Benedict Michael Pepper
- Ivan Lie Nagasena
- Rivian Naufal Dzakki Pradana
- Steven Surya Putra

## License

MIT License. See [LICENSE](LICENSE).
