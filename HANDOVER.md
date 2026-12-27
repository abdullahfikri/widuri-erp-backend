# Handover Guide: Claude Code → Gemini / Antigravity (`agy`)

Dokumen ini merangkum status pengembangan **Widuri ERP Backend** pada posisi commit `b851e7f`, catatan teknis yang perlu diketahui, serta mekanisme pengembangan harian menggunakan **Gemini / Antigravity (`agy`)**.

---

## 1. Status Implementasi Saat Ini (Commit `b851e7f`)

### Fondasi & Core (`core/`)
- Multi-store context berbasis Java 25 `ScopedValue<Integer>` (`StoreContext`, `StoreContextFilter`) — mewajibkan header `X-Store-Id` (integer positif) pada seluruh endpoint `/api/*`.
- `GlobalExceptionHandler` terpusat (`BusinessRuleException` 422, `EntityNotFoundException` 404, `DuplicateEntityException` 409, `ObjectOptimisticLockingFailureException` 409, validasi & conflict DB).
- Wrapper paginasi `PageResponse<T>` dan batas `maxPageSize = 100` (`WebMvcConfig`).
- Entitas dasar: `AuditableModel`, `StoreModel`, `AuditLogModel`, `ActionEnum`.

### Database & Flyway (`src/main/resources/db/migration/`)
- `V1__Init_Schema.sql` — tabel `m_store`, `m_product_group`, `m_product` (JSONB + GIN index + constraint harga), `t_sales`, `t_sales_detail`, `sys_audit_log` (BRIN index), trigger `update_updated_at_column()` & `log_product_changes()`, sequence & function `get_next_sku_seq()`.
- `V2__Add_product_group_unique_constraints.sql` — unique constraint `m_product_group` (`name`, `brand`) termasuk kasus `brand IS NULL`.
- `V3__Add_stock_adjustment_notes.sql` — kolom `notes` di `sys_audit_log` + update trigger `log_product_changes()` via `current_setting('app.stock_notes', true)`.
- `V4__Add_product_version.sql` — kolom `version` untuk `@Version` optimistic locking pada `m_product`.
- `V5__Add_invoice_sequence.sql` — tabel `sys_invoice_sequence` + function `get_next_invoice_seq(store_id, date)`.
- `V6__Harden_invoice_sequence.sql` — hardening `get_next_invoice_seq` (`SECURITY INVOKER`, `SET search_path = public, pg_temp`), check constraint `last_seq >= 0`, drop default `0`.

### Modul yang Sudah Selesai
- **`modules/inventory`**:
  - CRUD `ProductGroup` (`/api/product-groups`).
  - CRUD `Product` (`/api/products`) dengan SKU generator otomatis (`[BRAND]-[CAT]-[ATTR]-[SEQ]`) dan optimistic locking (`@Version`).
  - Stock Adjustment In/Out (`/api/products/{id}/stock/in` & `/out`) dengan `@Lock(LockModeType.PESSIMISTIC_WRITE)` dan pencatatan alasan ke `sys_audit_log.notes`.
  - Internal cross-module DTO `ProductCostSnapshot` agar `basePrice` (HPP) tetap tidak terekspos di `ProductResponse`.
- **`modules/sales`**:
  - POS Checkout (`POST /api/sales/checkout`) atomik: validasi `soldPrice >= floorPrice`, snapshot HPP, potong stok lewat `StockAdjustmentService`, nomor invoice `INV-XX-YYYYMMDD-NNNN`.
  - Riwayat transaksi berpaginasi (`GET /api/sales?from=...&to=...`) memakai `PageResponse<SalesSummaryResponse>`.
  - Detail transaksi per invoice (`GET /api/sales/{invoiceNumber}`) dengan `@EntityGraph`.

### Test Suite (12 Kelas Test)
- Unit test service & controller slice test (`@WebMvcTest` + `MockMvcTester` + `@MockitoBean`).
- Integration test PostgreSQL 18 via Testcontainers (`@ServiceConnection`, `@Tag("integration")`):
  - `SalesServiceCheckoutIntegrationTest`
  - `InvoiceSequenceRepositoryIntegrationTest`

---

## 2. Roadmap & Backlog Berikutnya

1. **`modules/finance`** — Laporan HPP, omzet harian/bulanan, dan laba/rugi dari `t_sales` & `t_sales_detail`.
2. **`modules/integration`** — Sealed interface Java 25 untuk integrasi e-commerce (`ShopeeAdapter`, `TokopediaAdapter`) dengan Spring `RestClient`.
3. **Manajemen `m_store`** — Endpoint CRUD cabang toko (entitas `StoreModel` sudah ada).
4. **Pembacaan Audit Log** — Endpoint query `sys_audit_log` untuk pemantauan perubahan harga/stok (entitas `AuditLogModel` sudah ada).
5. **Autentikasi & User Context** — Mengganti hardcoded `'system'` pada `sys_audit_log.changed_by`.
6. **Frontend Vue JS 3** — UI POS dan manajemen inventori (repositori/folder terpisah).

---

## 3. Known Tech Debt

1. **Inkonsistensi paginasi**: `ProductController` dan `ProductGroupController` masih mengembalikan `Page<T>` mentah, sedangkan `SalesController` sudah memakai `PageResponse<T>`.
2. **Link mati di `README.md`**: masih merujuk ke `issue.md` yang di-ignore oleh `.gitignore`.
3. **Audit `changed_by`**: trigger `log_product_changes()` masih mengisi `'system'`.

---

## 4. Setup Lingkungan Lokal (OrbStack + PostgreSQL 18 + pgAdmin 4)

1. **File environment**: salin `.env.example` menjadi `.env` (sudah di-ignore oleh Git).
2. **Docker Socket pada OrbStack**:
   Di mesin ini `/var/run/docker.sock` tidak tersedia; socket Docker OrbStack ada di `~/.orbstack/run/docker.sock`.
   Tambahkan ke `~/.zshrc` jika Testcontainers atau Spring Boot Docker Compose gagal menemukan Docker:
   ```bash
   export DOCKER_HOST="unix://$HOME/.orbstack/run/docker.sock"
   ```
3. **Jalankan infrastruktur**:
   ```bash
   docker compose up -d
   docker compose ps
   ```
4. **Akses pgAdmin 4**:
   - URL: `http://localhost:5050` (email & password sesuai `.env`).
   - Saat *Register Server* di pgAdmin, gunakan **Host name/address: `postgres`** (bukan `localhost`), Port `5432`, DB `widuri_erp`.
5. **Jalankan aplikasi**:
   ```bash
   ./mvnw spring-boot:run
   ```
   - Health check: `http://localhost:8080/actuator/health`
   - Semua endpoint `/api/*` wajib menyertakan header `X-Store-Id: 1` (pastikan minimal 1 row ada di `m_store`).
6. **Jalankan test**:
   ```bash
   # Cepat tanpa Docker
   ./mvnw test -Dgroups='!integration'

   # Lengkap dengan Testcontainers PostgreSQL 18
   ./mvnw test
   ```

---

## 5. Cara Developing dengan Antigravity (`agy`)

### Aturan & Skills Otomatis
- **[GEMINI.md](GEMINI.md)** dimuat otomatis (*always-on rule*) di setiap sesi `agy` untuk menjaga konsistensi stack, isolasi modul, `StoreContext`, locking, exception, Flyway, dan testing.
- **Workspace Skills** di `.agents/skills/` dimuat secara *progressive disclosure* (hanya saat relevan agar hemat konteks):

| Skill | Kapan Dipakai | Contoh Prompt |
| :--- | :--- | :--- |
| `widuri-feature-dev` | Menambah endpoint, service, atau modul baru | *"Tambahkan modul finance untuk laporan laba/rugi harian sesuai konvensi project"* |
| `widuri-code-review` | Review perubahan lokal sebelum commit / PR | *"Review git diff saat ini dengan checklist Widuri ERP"* |
| `widuri-flyway-migration` | Membuat migrasi PostgreSQL 18 baru (`V7+`) | *"Buatkan migrasi Flyway untuk tabel baru dan index-nya"* |

### Slash Commands `agy` yang Direkomendasikan
- **`/plan`** — sebelum membangun modul baru (mis. `finance` / `integration`) agar arsitektur & batas modul disepakati dulu.
- **`/grill-me`** — saat requirement bisnis belum final (mis. aturan laporan laba/rugi atau alur retur).
- **`/boost`** — untuk bug kompleks, investigasi concurrency/locking, atau refactor lintas modul.
- **`/learn`** — setelah menyelesaikan masalah/setup baru agar `agy` mengingat konvensi tersebut di sesi berikutnya.
- **`/compact`** — saat percakapan mulai panjang agar konteks tetap ringan dan fokus.

---

## 6. GitHub Actions CI & Gemini Code Assist Review

| Mekanisme | File | Trigger | Biaya / Secret |
| :--- | :--- | :--- | :--- |
| **CI (Maven Test)** | `.github/workflows/ci.yml` | `push` ke `main`, setiap `pull_request` ke `main`, `workflow_dispatch` | **0 token** (deterministik Java 25 + `./mvnw --batch-mode test`) |
| **Gemini Code Assist GitHub App** | `.gemini/config.yaml` & `.gemini/styleguide.md` | Auto-summary & auto-review saat PR dibuka (non-draft), atau manual via komentar `/gemini review` / `/gemini summary` | **Gratis untuk developer individu** (tanpa billing AI Studio & tanpa `GEMINI_API_KEY`) |

**Setup di GitHub**:
1. Install **Gemini Code Assist** dari GitHub Marketplace (`https://github.com/marketplace/gemini-code-assist`) dan pilih repositori ini.
2. Tidak perlu menambahkan `GEMINI_API_KEY` maupun `CLAUDE_CODE_OAUTH_TOKEN` di GitHub Secrets (boleh dihapus bila sebelumnya sempat ditambahkan).
3. Review lokal mendalam tetap bisa dijalankan dengan **Antigravity (`agy`)** menggunakan skill `widuri-code-review`.
