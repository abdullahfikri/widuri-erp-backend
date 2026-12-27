# Handover Guide: Claude Code → Gemini / Antigravity (`agy`)

Dokumen ini merangkum status pengembangan **Widuri ERP Backend** pada posisi commit `b851e7f`, catatan teknis yang perlu diketahui, serta mekanisme pengembangan harian menggunakan **Gemini / Antigravity (`agy`)**.

---

## 1. Status Implementasi Saat Ini (`develop/task-7.3-pre-push-fixes`)

### Fondasi & Core (`core/`)
- Multi-store context berbasis Java 25 `ScopedValue<Integer>` (`StoreContext`, `StoreContextFilter`) — mewajibkan header `X-Store-Id` (integer positif) pada seluruh endpoint `/api/*`.
- `GlobalExceptionHandler` terpusat (`BusinessRuleException` 422, `EntityNotFoundException` 404, `DuplicateEntityException` 409, `ObjectOptimisticLockingFailureException` 409, validasi & conflict DB).
- `TimeConfig` (UTC `Clock` bean) dan `app.report-zone: Asia/Jakarta` untuk resolusi tanggal & batas hari yang konsisten serta mudah di-test.
- Wrapper paginasi `PageResponse<T>` dan batas `maxPageSize = 100` (`WebMvcConfig`).
- Entitas dasar: `AuditableModel`, `StoreModel`, `AuditLogModel`, `ActionEnum`.

### Database & Flyway (`src/main/resources/db/migration/`)
- `V1__Init_Schema.sql` — tabel `m_store`, `m_product_group`, `m_product` (JSONB + GIN index + constraint harga), `t_sales`, `t_sales_detail`, `sys_audit_log` (BRIN index), trigger `update_updated_at_column()` & `log_product_changes()`, sequence & function `get_next_sku_seq()`.
- `V2__Add_product_group_unique_constraints.sql` — unique constraint `m_product_group` (`name`, `brand`) termasuk kasus `brand IS NULL`.
- `V3__Add_stock_adjustment_notes.sql` — kolom `notes` di `sys_audit_log` + update trigger `log_product_changes()` via `current_setting('app.stock_notes', true)`.
- `V4__Add_product_version.sql` — kolom `version` untuk `@Version` optimistic locking pada `m_product`.
- `V5__Add_invoice_sequence.sql` — tabel `sys_invoice_sequence` + function `get_next_invoice_seq(store_id, date)`.
- `V6__Harden_invoice_sequence.sql` — hardening `get_next_invoice_seq` (`SECURITY INVOKER`, `SET search_path = public, pg_temp`), check constraint `last_seq >= 0`, drop default `0`.
- `V7__Product_min_stock_not_null.sql` — backfill nilai NULL `min_stock_level` ke default `5` lalu menambahkan constraint `NOT NULL` agar low-stock alert akurat.

### Modul yang Sudah Selesai
- **`modules/inventory`**:
  - CRUD `ProductGroup` (`/api/product-groups`) dan `Product` (`/api/products`) memakai `PageResponse<T>`, SKU generator otomatis (`[BRAND]-[CAT]-[ATTR]-[SEQ]`), dan optimistic locking (`@Version`).
  - Endpoint low-stock alert (`GET /api/products/low-stock`).
  - Stock Adjustment In/Out (`/api/products/{id}/stock/in` & `/out`) dengan `@Lock(LockModeType.PESSIMISTIC_WRITE)` dan pencatatan alasan ke `sys_audit_log.notes`.
  - Internal cross-module DTO `ProductCostSnapshot` agar `basePrice` (HPP) tetap tidak terekspos di `ProductResponse`.
- **`modules/sales`**:
  - POS Checkout (`POST /api/sales/checkout`) atomik: validasi `soldPrice >= floorPrice`, snapshot HPP, potong stok lewat `StockAdjustmentService`, nomor invoice `INV-XX-YYYYMMDD-NNNN`, dan post-checkout stock sync opt-in ke modul `integration`.
  - Riwayat transaksi berpaginasi (`GET /api/sales?from=...&to=...`) memakai `PageResponse<SalesSummaryResponse>` dengan batas hari berdasarkan `app.report-zone`.
  - Detail transaksi per invoice (`GET /api/sales/{invoiceNumber}`) dengan `@EntityGraph`.
  - Internal cross-module aggregate `SalesAggregate` untuk laporan `finance`.
- **`modules/finance`**:
  - Laporan laba/rugi kotor (`GET /api/finance/reports/profit-loss?from=...&to=...`) dengan `to` opsional (default hari ini di `app.report-zone` memakai bean `Clock`).
- **`modules/integration`**:
  - Sealed interface Java 25 `EcommerceIntegration` dengan `ShopeeAdapter` & `TokopediaAdapter` (stub siap dihubungkan ke API marketplace nyata).
  - `StockSyncService` opt-in (`app.ecommerce.enabled=false` default) dan `IntegrationConfig` (prototype `RestClient.Builder` dengan connect timeout 2s & read timeout 3s).

### Test Suite (25 Kelas Test / 268 Test)
- Unit test service & controller slice test (`@WebMvcTest` + `MockMvcTester` + `@MockitoBean`).
- Integration test PostgreSQL 18 via Testcontainers (`@ServiceConnection`, `@Tag("integration")`): checkout, invoice sequence, sales aggregate query, audit trigger, low-stock query, pessimistic stock lock, dan SKU generator concurrency.

---

## 2. Roadmap & Backlog Berikutnya

1. **Integrasi E-commerce Nyata (`modules/integration`)** — Implementasi HTTP call nyata ke API Shopee/Tokopedia serta endpoint/webhook `processIncomingOrder`.
2. **Manajemen `m_store`** — Endpoint CRUD cabang toko (entitas `StoreModel` sudah ada).
3. **Pembacaan Audit Log** — Endpoint query `sys_audit_log` untuk pemantauan perubahan harga/stok (entitas `AuditLogModel` sudah ada).
4. **Autentikasi & User Context** — Mengganti hardcoded `'system'` pada `sys_audit_log.changed_by`.
5. **Frontend Vue JS 3** — UI POS dan manajemen inventori (repositori/folder terpisah).

---

## 3. Known Tech Debt

1. **Link mati di `README.md`**: masih merujuk ke `issue.md` yang di-ignore oleh `.gitignore`.
2. **Audit `changed_by`**: trigger `log_product_changes()` masih mengisi `'system'`.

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
| `widuri-flyway-migration` | Membuat migrasi PostgreSQL 18 baru (`V8+`) | *"Buatkan migrasi Flyway untuk tabel baru dan index-nya"* |

### Slash Commands `agy` yang Direkomendasikan
- **`/plan`** — sebelum membangun modul baru (mis. `finance` / `integration`) agar arsitektur & batas modul disepakati dulu.
- **`/grill-me`** — saat requirement bisnis belum final (mis. aturan laporan laba/rugi atau alur retur).
- **`/boost`** — untuk bug kompleks, investigasi concurrency/locking, atau refactor lintas modul.
- **`/learn`** — setelah menyelesaikan masalah/setup baru agar `agy` mengingat konvensi tersebut di sesi berikutnya.
- **`/compact`** — saat percakapan mulai panjang agar konteks tetap ringan dan fokus.

---

## 6. GitHub Actions CI & Strategi Code Review

| Mekanisme | File / Tool | Trigger | Biaya / Secret |
| :--- | :--- | :--- | :--- |
| **CI (Maven Test)** | `.github/workflows/ci.yml` | `push` ke `main`, setiap `pull_request` ke `main`, `workflow_dispatch` | **0 token** (deterministik Java 25 + `./mvnw --batch-mode test`) |
| **Code Review Lokal** | **Antigravity (`agy`)** + skill `widuri-code-review` | Sebelum push / merge PR (mengikuti aturan `GEMINI.md`) | **Tercakup di Google AI Pro** (tanpa `GEMINI_API_KEY` atau GitHub App tambahan) |

**Catatan**: Tidak ada AI secret (`GEMINI_API_KEY` / `CLAUDE_CODE_OAUTH_TOKEN`) yang diperlukan di GitHub repository Secrets.
