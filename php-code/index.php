<?php
declare(strict_types=1);

require_once __DIR__ . '/bootstrap.php';

send_security_headers();
header("Content-Security-Policy: default-src 'self'; img-src 'self' data: blob:; style-src 'self' 'unsafe-inline'; script-src 'self' 'unsafe-inline'; frame-ancestors 'none'; base-uri 'self'");

start_secure_session();
$isLoggedIn = !empty($_SESSION['user_id']);
$username   = $isLoggedIn ? (string) ($_SESSION['username'] ?? 'admin') : '';
$csrfToken  = get_csrf_token();
?>
<!DOCTYPE html>
<html lang="id">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <meta name="csrf-token" content="<?php echo htmlspecialchars($csrfToken, ENT_QUOTES, 'UTF-8'); ?>">
    <title>Sistem Data Mahasiswa</title>
    <style>
        :root {
            --bg: #EFEAE0;
            --surface: #FCFBF8;
            --surface-alt: #F4F0E7;
            --forest: #1E3D2B;
            --forest-dark: #14281C;
            --gold: #C6973B;
            --gold-soft: #E9D9B0;
            --sage: #E2E7DC;
            --border: #D4DCCB;
            --ink: #1A1F1B;
            --muted: #5F685B;
            --danger: #A4453A;
            --danger-bg: #F9ECEA;
            --success: #25603E;
            --success-bg: #E8F4EC;
        }

        body.dark-mode {
            --bg: #101713;
            --surface: #18221D;
            --surface-alt: #1E2B24;
            --forest: #1C3828;
            --forest-dark: #0D1611;
            --gold: #D9AF5B;
            --gold-soft: #EBD8AC;
            --sage: #23332A;
            --border: #2A3B31;
            --ink: #ECE8DF;
            --muted: #9AA89D;
            --danger: #E07A6E;
            --danger-bg: #2E1B19;
            --success: #6CC78E;
            --success-bg: #182E21;
        }

        * { box-sizing: border-box; }
        body {
            margin: 0;
            font-family: system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
            background: var(--bg);
            color: var(--ink);
            line-height: 1.5;
            transition: background 0.2s ease, color 0.2s ease;
        }

        .topbar {
            background: var(--forest);
            color: #FFFFFF;
            padding: 18px 24px;
            border-bottom: 1px solid rgba(255, 255, 255, 0.08);
        }
        .topbar-inner {
            max-width: 1100px;
            margin: 0 auto;
            display: flex;
            align-items: center;
            justify-content: space-between;
            gap: 16px;
            flex-wrap: wrap;
        }
        .brand-eyebrow {
            font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
            font-size: 11px;
            letter-spacing: 0.12em;
            color: var(--gold-soft);
            text-transform: uppercase;
        }
        .brand-title {
            margin: 2px 0 0;
            font-size: 22px;
            font-weight: 700;
        }
        .topbar-actions {
            display: flex;
            align-items: center;
            gap: 10px;
        }

        .container {
            max-width: 1100px;
            margin: 24px auto;
            padding: 0 20px 48px;
        }

        .card {
            background: var(--surface);
            border: 1px solid var(--border);
            border-radius: 14px;
            padding: 20px;
            margin-bottom: 20px;
            box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
        }

        .login-wrap {
            max-width: 420px;
            margin: 56px auto;
        }

        h2, h3 { margin-top: 0; }
        label {
            display: block;
            font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
            font-size: 11px;
            letter-spacing: 0.08em;
            text-transform: uppercase;
            color: var(--muted);
            margin-bottom: 6px;
        }

        input[type="text"],
        input[type="password"],
        input[type="search"],
        textarea,
        select {
            width: 100%;
            padding: 10px 12px;
            border: 1px solid var(--border);
            border-radius: 10px;
            background: var(--surface-alt);
            color: var(--ink);
            font-size: 14px;
            margin-bottom: 14px;
        }
        input:focus, textarea:focus, select:focus {
            outline: 2px solid var(--gold);
            border-color: var(--gold);
        }

        .btn {
            display: inline-flex;
            align-items: center;
            justify-content: center;
            gap: 6px;
            padding: 10px 16px;
            border-radius: 10px;
            border: 1px solid transparent;
            font-size: 13px;
            font-weight: 600;
            cursor: pointer;
            transition: opacity 0.15s ease;
        }
        .btn:disabled { opacity: 0.55; cursor: not-allowed; }
        .btn-primary { background: var(--forest); color: #FFFFFF; }
        .btn-gold { background: var(--gold); color: var(--forest-dark); }
        .btn-outline { background: transparent; border-color: var(--border); color: var(--ink); }
        .btn-topbar { background: rgba(255, 255, 255, 0.12); border-color: rgba(255, 255, 255, 0.2); color: #FFFFFF; }
        .btn-danger { background: transparent; border-color: var(--danger); color: var(--danger); }
        .btn-sm { padding: 6px 12px; font-size: 12px; }

        .grid-2 {
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
            gap: 14px;
        }

        .toolbar {
            display: flex;
            flex-wrap: wrap;
            gap: 10px;
            align-items: center;
            justify-content: space-between;
            margin-bottom: 14px;
        }
        .toolbar-inputs {
            display: flex;
            flex-wrap: wrap;
            gap: 10px;
            flex: 1;
        }
        .toolbar-inputs input, .toolbar-inputs select {
            margin-bottom: 0;
            max-width: 280px;
        }

        .banner {
            display: none;
            padding: 12px 14px;
            border-radius: 10px;
            margin-bottom: 16px;
            font-size: 13px;
            font-weight: 500;
        }
        .banner.show { display: block; }
        .banner.error { background: var(--danger-bg); color: var(--danger); border: 1px solid var(--danger); }
        .banner.success { background: var(--success-bg); color: var(--success); border: 1px solid var(--success); }

        .table-wrap { overflow-x: auto; }
        table {
            width: 100%;
            border-collapse: collapse;
            font-size: 14px;
        }
        th, td {
            padding: 12px 10px;
            border-bottom: 1px solid var(--border);
            text-align: left;
            vertical-align: middle;
        }
        th {
            font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
            font-size: 11px;
            letter-spacing: 0.08em;
            text-transform: uppercase;
            color: var(--muted);
        }

        .avatar {
            width: 44px;
            height: 44px;
            border-radius: 10px;
            object-fit: cover;
            display: block;
            border: 1px solid var(--border);
            background: var(--sage);
        }
        .avatar-fallback {
            width: 44px;
            height: 44px;
            border-radius: 10px;
            background: var(--sage);
            color: var(--forest);
            display: inline-flex;
            align-items: center;
            justify-content: center;
            font-weight: 700;
            font-size: 14px;
            border: 1px solid var(--border);
        }
        body.dark-mode .avatar-fallback { color: var(--gold-soft); }

        .nim-pill {
            display: inline-block;
            font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
            font-size: 12px;
            padding: 3px 8px;
            border-radius: 6px;
            background: var(--sage);
            color: var(--forest);
            font-weight: 600;
        }
        body.dark-mode .nim-pill { color: var(--gold-soft); }

        .action-row { display: flex; gap: 8px; flex-wrap: wrap; }
        .photo-row {
            display: flex;
            align-items: center;
            gap: 14px;
            margin-bottom: 16px;
            flex-wrap: wrap;
        }
        .muted { color: var(--muted); font-size: 13px; }
        .empty-cell { text-align: center; padding: 32px 16px; color: var(--muted); }
    </style>
</head>
<body>
<header class="topbar">
    <div class="topbar-inner">
        <div>
            <div class="brand-eyebrow">Ma Chung University | Web Service Panel</div>
            <h1 class="brand-title">Sistem Data Mahasiswa</h1>
        </div>
        <div class="topbar-actions">
            <button type="button" id="darkToggle" class="btn btn-topbar">Dark Mode</button>
            <?php if ($isLoggedIn): ?>
                <span class="muted" style="color: var(--gold-soft);">
                    @<?php echo htmlspecialchars($username, ENT_QUOTES, 'UTF-8'); ?>
                </span>
                <button type="button" id="btnLogout" class="btn btn-gold">Keluar</button>
            <?php endif; ?>
        </div>
    </div>
</header>

<main class="container">
    <div id="statusBanner" class="banner" role="alert"></div>

    <?php if (!$isLoggedIn): ?>
        <section class="card login-wrap">
            <h2>Masuk Panel Admin</h2>
            <p class="muted">Gunakan akun terdaftar untuk mengelola data mahasiswa.</p>
            <form id="loginForm" autocomplete="on">
                <label for="loginUsername">Username</label>
                <input type="text" id="loginUsername" name="username" placeholder="admin" required autocomplete="username">

                <label for="loginPassword">Password</label>
                <input type="password" id="loginPassword" name="password" placeholder="Masukkan password" required autocomplete="current-password">

                <button type="submit" id="btnLogin" class="btn btn-gold" style="width: 100%;">Masuk</button>
            </form>
        </section>
    <?php else: ?>
        <section class="card">
            <h2 id="formTitle">Tambah Mahasiswa</h2>
            <form id="mhsForm" enctype="multipart/form-data">
                <input type="hidden" id="hiddenId" name="id">
                <input type="hidden" id="removeFotoFlag" name="remove_foto" value="0">

                <div class="grid-2">
                    <div>
                        <label for="nim">NIM</label>
                        <input type="text" id="nim" name="NIM" maxlength="15" placeholder="Contoh: 312210001" required>
                    </div>
                    <div>
                        <label for="nama">Nama Lengkap</label>
                        <input type="text" id="nama" name="Nama" maxlength="100" placeholder="Nama lengkap mahasiswa" required>
                    </div>
                    <div>
                        <label for="jurusan">Jurusan</label>
                        <input type="text" id="jurusan" name="Jurusan" maxlength="100" placeholder="Contoh: Teknik Informatika" required>
                    </div>
                    <div>
                        <label for="alamat">Alamat</label>
                        <input type="text" id="alamat" name="Alamat" maxlength="500" placeholder="Alamat domisili saat ini" required>
                    </div>
                </div>

                <label for="foto">Foto Profil (Opsional, JPG/PNG/WEBP, maks. 2 MB)</label>
                <div class="photo-row">
                    <img id="photoPreview" class="avatar" alt="Preview foto" style="display: none;">
                    <input type="file" id="foto" name="foto" accept="image/jpeg,image/png,image/webp">
                    <button type="button" id="btnRemovePhoto" class="btn btn-outline btn-sm" style="display: none;">Hapus Foto</button>
                </div>

                <div class="action-row">
                    <button type="submit" id="btnSubmit" class="btn btn-primary">Simpan Data</button>
                    <button type="button" id="btnBatal" class="btn btn-outline" style="display: none;">Batal Edit</button>
                </div>
            </form>
        </section>

        <section class="card">
            <div class="toolbar">
                <div class="toolbar-inputs">
                    <input type="search" id="cari" placeholder="Cari NIM, nama, jurusan, atau alamat...">
                    <select id="filterJurusan" aria-label="Filter jurusan">
                        <option value="">Semua Jurusan</option>
                    </select>
                </div>
                <span id="countBadge" class="nim-pill">0 Mahasiswa</span>
            </div>

            <div class="table-wrap">
                <table>
                    <thead>
                        <tr>
                            <th>Foto</th>
                            <th>NIM</th>
                            <th>Nama</th>
                            <th>Jurusan</th>
                            <th>Alamat</th>
                            <th>Aksi</th>
                        </tr>
                    </thead>
                    <tbody id="tabelData"></tbody>
                </table>
            </div>
        </section>
    <?php endif; ?>
</main>

<script>
    (function () {
        'use strict';

        const csrfMeta = document.querySelector('meta[name="csrf-token"]');
        let csrfToken = csrfMeta ? csrfMeta.getAttribute('content') || '' : '';

        const banner = document.getElementById('statusBanner');
        function showBanner(message, type) {
            banner.textContent = message;
            banner.className = 'banner show ' + (type === 'success' ? 'success' : 'error');
        }
        function clearBanner() {
            banner.textContent = '';
            banner.className = 'banner';
        }

        // Theme toggle
        const body = document.body;
        const btnDark = document.getElementById('darkToggle');
        function applyTheme(dark) {
            body.classList.toggle('dark-mode', dark);
            btnDark.textContent = dark ? 'Light Mode' : 'Dark Mode';
        }
        applyTheme(localStorage.getItem('webservice_theme') === 'dark');
        btnDark.addEventListener('click', function () {
            const nextDark = !body.classList.contains('dark-mode');
            localStorage.setItem('webservice_theme', nextDark ? 'dark' : 'light');
            applyTheme(nextDark);
        });

        // Login form
        const loginForm = document.getElementById('loginForm');
        if (loginForm) {
            loginForm.addEventListener('submit', async function (e) {
                e.preventDefault();
                clearBanner();
                const btnLogin = document.getElementById('btnLogin');
                btnLogin.disabled = true;
                try {
                    const res = await fetch('login.php', {
                        method: 'POST',
                        body: new FormData(loginForm),
                        credentials: 'same-origin'
                    });
                    const data = await res.json();
                    if (res.ok && data.status === 'sukses') {
                        window.location.reload();
                    } else {
                        showBanner(data.pesan || 'Login gagal.', 'error');
                    }
                } catch (err) {
                    showBanner('Gagal terhubung ke server.', 'error');
                } finally {
                    btnLogin.disabled = false;
                }
            });
            return;
        }

        // Authenticated dashboard controls
        const btnLogout = document.getElementById('btnLogout');
        const mForm = document.getElementById('mhsForm');
        const btnSubmit = document.getElementById('btnSubmit');
        const btnBatal = document.getElementById('btnBatal');
        const fotoInput = document.getElementById('foto');
        const photoPreview = document.getElementById('photoPreview');
        const btnRemovePhoto = document.getElementById('btnRemovePhoto');
        const removeFotoFlag = document.getElementById('removeFotoFlag');
        const cariInput = document.getElementById('cari');
        const filterJurusan = document.getElementById('filterJurusan');
        const countBadge = document.getElementById('countBadge');
        const tbody = document.getElementById('tabelData');

        let urlTarget = 'insert.php';
        let allStudents = [];
        let previewObjectUrl = null;

        function getInitials(name) {
            const clean = (name || '').trim();
            if (!clean) return '?';
            const parts = clean.split(/\s+/);
            if (parts.length >= 2) {
                return (parts[0][0] + parts[1][0]).toUpperCase();
            }
            return clean.slice(0, 2).toUpperCase();
        }

        function resetForm() {
            mForm.reset();
            document.getElementById('hiddenId').value = '';
            document.getElementById('formTitle').textContent = 'Tambah Mahasiswa';
            btnSubmit.textContent = 'Simpan Data';
            btnBatal.style.display = 'none';
            removeFotoFlag.value = '0';
            urlTarget = 'insert.php';
            if (previewObjectUrl) {
                URL.revokeObjectURL(previewObjectUrl);
                previewObjectUrl = null;
            }
            photoPreview.style.display = 'none';
            photoPreview.removeAttribute('src');
            btnRemovePhoto.style.display = 'none';
        }

        function startEdit(student) {
            clearBanner();
            document.getElementById('formTitle').textContent = 'Edit Mahasiswa';
            document.getElementById('hiddenId').value = student.id || '';
            document.getElementById('nim').value = student.NIM || '';
            document.getElementById('nama').value = student.Nama || '';
            document.getElementById('jurusan').value = student.Jurusan || '';
            document.getElementById('alamat').value = student.Alamat || '';
            fotoInput.value = '';
            removeFotoFlag.value = '0';
            btnSubmit.textContent = 'Update Data';
            btnBatal.style.display = 'inline-flex';
            urlTarget = 'update.php';

            if (student.foto) {
                photoPreview.src = 'uploads/' + encodeURIComponent(student.foto);
                photoPreview.style.display = 'block';
                btnRemovePhoto.style.display = 'inline-flex';
            } else {
                photoPreview.style.display = 'none';
                btnRemovePhoto.style.display = 'none';
            }
            window.scrollTo({ top: 0, behavior: 'smooth' });
        }

        function populateMajorFilter(list) {
            const previous = filterJurusan.value;
            const majors = Array.from(new Set(list.map(s => (s.Jurusan || '').trim()).filter(Boolean))).sort();
            filterJurusan.textContent = '';
            const allOpt = document.createElement('option');
            allOpt.value = '';
            allOpt.textContent = 'Semua Jurusan';
            filterJurusan.appendChild(allOpt);
            majors.forEach(function (major) {
                const opt = document.createElement('option');
                opt.value = major;
                opt.textContent = major;
                filterJurusan.appendChild(opt);
            });
            if (majors.includes(previous)) {
                filterJurusan.value = previous;
            }
        }

        function renderTable() {
            const q = cariInput.value.trim().toLowerCase();
            const selectedMajor = filterJurusan.value;
            const filtered = allStudents.filter(function (row) {
                if (selectedMajor && row.Jurusan !== selectedMajor) return false;
                if (!q) return true;
                return (row.NIM || '').toLowerCase().includes(q)
                    || (row.Nama || '').toLowerCase().includes(q)
                    || (row.Jurusan || '').toLowerCase().includes(q)
                    || (row.Alamat || '').toLowerCase().includes(q);
            });

            countBadge.textContent = filtered.length + ' Mahasiswa';
            tbody.textContent = '';

            if (filtered.length === 0) {
                const tr = document.createElement('tr');
                const td = document.createElement('td');
                td.colSpan = 6;
                td.className = 'empty-cell';
                td.textContent = 'Belum ada data mahasiswa yang cocok.';
                tr.appendChild(td);
                tbody.appendChild(tr);
                return;
            }

            filtered.forEach(function (row) {
                const tr = document.createElement('tr');

                // Photo cell
                const tdFoto = document.createElement('td');
                if (row.foto) {
                    const img = document.createElement('img');
                    img.className = 'avatar';
                    img.alt = 'Foto ' + (row.Nama || 'mahasiswa');
                    img.src = 'uploads/' + encodeURIComponent(row.foto);
                    img.addEventListener('error', function () {
                        const fallback = document.createElement('span');
                        fallback.className = 'avatar-fallback';
                        fallback.textContent = getInitials(row.Nama);
                        tdFoto.textContent = '';
                        tdFoto.appendChild(fallback);
                    });
                    tdFoto.appendChild(img);
                } else {
                    const fallback = document.createElement('span');
                    fallback.className = 'avatar-fallback';
                    fallback.textContent = getInitials(row.Nama);
                    tdFoto.appendChild(fallback);
                }
                tr.appendChild(tdFoto);

                // NIM cell
                const tdNim = document.createElement('td');
                const pill = document.createElement('span');
                pill.className = 'nim-pill';
                pill.textContent = row.NIM || '-';
                tdNim.appendChild(pill);
                tr.appendChild(tdNim);

                // Text cells (100% XSS-safe textContent)
                [row.Nama, row.Jurusan, row.Alamat].forEach(function (val) {
                    const td = document.createElement('td');
                    td.textContent = val || '-';
                    tr.appendChild(td);
                });

                // Actions cell
                const tdActions = document.createElement('td');
                const wrap = document.createElement('div');
                wrap.className = 'action-row';

                const btnEdit = document.createElement('button');
                btnEdit.type = 'button';
                btnEdit.className = 'btn btn-outline btn-sm';
                btnEdit.textContent = 'Edit';
                btnEdit.addEventListener('click', function () { startEdit(row); });

                const btnDel = document.createElement('button');
                btnDel.type = 'button';
                btnDel.className = 'btn btn-danger btn-sm';
                btnDel.textContent = 'Hapus';
                btnDel.addEventListener('click', function () { deleteStudent(row); });

                wrap.appendChild(btnEdit);
                wrap.appendChild(btnDel);
                tdActions.appendChild(wrap);
                tr.appendChild(tdActions);

                tbody.appendChild(tr);
            });
        }

        async function loadData() {
            try {
                const res = await fetch('mahasiswa.php', { credentials: 'same-origin' });
                if (res.status === 401) {
                    window.location.reload();
                    return;
                }
                const data = await res.json();
                if (!res.ok || !Array.isArray(data)) {
                    showBanner((data && data.pesan) || 'Gagal memuat data.', 'error');
                    return;
                }
                allStudents = data;
                populateMajorFilter(allStudents);
                renderTable();
            } catch (err) {
                showBanner('Gagal terhubung ke server.', 'error');
            }
        }

        async function deleteStudent(row) {
            if (!window.confirm('Yakin ingin menghapus data ' + (row.Nama || row.NIM) + '?')) {
                return;
            }
            clearBanner();
            const fd = new FormData();
            fd.append('id', row.id);
            try {
                const res = await fetch('delete.php', {
                    method: 'POST',
                    headers: { 'X-CSRF-Token': csrfToken },
                    body: fd,
                    credentials: 'same-origin'
                });
                const data = await res.json();
                if (res.ok && data.status === 'sukses') {
                    showBanner(data.pesan || 'Data berhasil dihapus.', 'success');
                    await loadData();
                } else {
                    showBanner(data.pesan || 'Gagal menghapus data.', 'error');
                }
            } catch (err) {
                showBanner('Gagal terhubung ke server.', 'error');
            }
        }

        fotoInput.addEventListener('change', function () {
            if (previewObjectUrl) {
                URL.revokeObjectURL(previewObjectUrl);
                previewObjectUrl = null;
            }
            const file = fotoInput.files && fotoInput.files[0];
            if (file) {
                previewObjectUrl = URL.createObjectURL(file);
                photoPreview.src = previewObjectUrl;
                photoPreview.style.display = 'block';
                btnRemovePhoto.style.display = 'inline-flex';
                removeFotoFlag.value = '0';
            }
        });

        btnRemovePhoto.addEventListener('click', function () {
            fotoInput.value = '';
            removeFotoFlag.value = '1';
            photoPreview.style.display = 'none';
            photoPreview.removeAttribute('src');
            btnRemovePhoto.style.display = 'none';
        });

        btnBatal.addEventListener('click', resetForm);
        cariInput.addEventListener('input', renderTable);
        filterJurusan.addEventListener('change', renderTable);

        mForm.addEventListener('submit', async function (e) {
            e.preventDefault();
            clearBanner();
            btnSubmit.disabled = true;
            try {
                const res = await fetch(urlTarget, {
                    method: 'POST',
                    headers: { 'X-CSRF-Token': csrfToken },
                    body: new FormData(mForm),
                    credentials: 'same-origin'
                });
                const data = await res.json();
                if (res.ok && data.status === 'sukses') {
                    showBanner(data.pesan || 'Data berhasil disimpan.', 'success');
                    resetForm();
                    await loadData();
                } else {
                    showBanner(data.pesan || 'Gagal menyimpan data.', 'error');
                }
            } catch (err) {
                showBanner('Gagal terhubung ke server.', 'error');
            } finally {
                btnSubmit.disabled = false;
            }
        });

        btnLogout.addEventListener('click', async function () {
            try {
                await fetch('logout.php', {
                    method: 'POST',
                    headers: { 'X-CSRF-Token': csrfToken },
                    credentials: 'same-origin'
                });
            } finally {
                window.location.reload();
            }
        });

        loadData();
    })();
</script>
</body>
</html>
