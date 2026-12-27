# Widuri ERP Backend — Workspace Rules

Aturan kerja untuk agen AI (Gemini / Antigravity) di repositori **Widuri ERP Backend** (Toko Pancing Retail Edition).

## Project Overview

- **Arsitektur**: Modular Monolith
- **Root package**: `id.my.mfikriproject.widuri.erp`
- **Struktur modul** di bawah `src/main/java/id/my/mfikriproject/widuri/erp/`:
  - `core/` — Infrastruktur lintas modul (`context/`, `filter/`, `handler/`, `exception/`, `config/` termasuk `WebMvcConfig` & `TimeConfig` UTC `Clock` bean, `dto/`, `entity/`, `enums/`, `web/` termasuk `PageResponse`).
  - `modules/inventory/` — Manajemen `ProductGroup`, `Product` (SKU otomatis, optimistic locking), `StockAdjustment` (`PESSIMISTIC_WRITE`), `/api/products/low-stock` alert, dan `PageResponse`.
  - `modules/sales/` — POS checkout (dengan post-checkout stock sync opt-in), invoice generator, riwayat (batas hari memakai `app.report-zone`), detail transaksi, dan `SalesAggregate` untuk `finance`.
  - `modules/finance/` — `GET /api/finance/reports/profit-loss` (`to` opsional, memakai `Clock` + `app.report-zone`).
  - `modules/integration/` — Sealed interface `EcommerceIntegration` (`ShopeeAdapter`, `TokopediaAdapter`), `StockSyncService` opt-in (`app.ecommerce.enabled=false` default), dan `IntegrationConfig` prototype `RestClient.Builder` dengan bounded connect/read timeouts.

## Tech Stack

- **Runtime**: Java 25 (Temurin 25 LTS)
- **Framework**: Spring Boot `4.1.0` / Spring Framework 7
- **JSON**: Jackson 3 (`tools.jackson.databind.ObjectMapper`, bukan `com.fasterxml.jackson`)
- **Database**: PostgreSQL 18 (JSONB, GIN/BRIN indexes, triggers, sequences)
- **Migration**: Flyway (Hibernate `ddl-auto` selalu `validate`)
- **Concurrency**: Virtual Threads wajib aktif (`spring.threads.virtual.enabled=true`)
- **Helpers**: Lombok, Spring Validation, Spring Actuator
- **Testing**: JUnit 5, AssertJ, `MockMvcTester`, `@MockitoBean`, Testcontainers (`postgres:18`)

## Standard Commands

```bash
# Start PostgreSQL 18 + pgAdmin 4 (via OrbStack / Docker Compose)
docker compose up -d

# Run app in dev mode (port 8080, profile: dev)
./mvnw spring-boot:run

# Package without tests
./mvnw package -DskipTests

# Fast unit & slice tests (no Docker needed)
./mvnw test -Dgroups='!integration'

# Full test suite including Testcontainers PostgreSQL 18 integration tests
./mvnw test

# Run a single test class
./mvnw test -Dtest=SalesControllerTest
```

> Catatan: Jika `/var/run/docker.sock` tidak tersedia saat memakai OrbStack, set `DOCKER_HOST=unix://$HOME/.orbstack/run/docker.sock`.

## Strict Architecture & Coding Rules

1. **Module Isolation**:
   - Modul **tidak boleh** meng-query tabel atau repository milik modul lain secara langsung.
   - Komunikasi antar modul wajib lewat public `Service` interface dan internal DTO khusus (contoh: `ProductCostSnapshot` dari `inventory` untuk `sales`).
2. **Store Context (Java 25 `ScopedValue`)**:
   - `StoreContext.STORE_ID` di-bind oleh `StoreContextFilter` dari header wajib `X-Store-Id` pada seluruh path `/api/*`.
   - Panggil `StoreContext.assertBound()` di awal setiap method service yang bersifat store-scoped dan selalu filter query repository dengan `storeId` (pola: `findByIdAndStoreModelId`).
   - **Dilarang** memakai `Thread.ofVirtual().start()` mentah atau `ExecutorService` untuk logic store-scoped karena tidak mewarisi `ScopedValue`. Jalankan sinkron di carrier thread atau gunakan `StructuredTaskScope`.
3. **Flexible Pricing & HPP Protection**:
   - Tiga harga per SKU: `base_price` (HPP/modal), `label_price` (harga display), `floor_price` (batas tawar terendah).
   - Wajib jaga invariant `base_price <= floor_price <= label_price` dan pada checkout wajib validasi `soldPrice >= floorPrice`.
   - **Dilarang** mengekspos `basePrice` pada response API publik (seperti `ProductResponse`).
4. **Exception Handling & Error Safety**:
   - Gunakan exception domain di `core/exception/`: `BusinessRuleException` (422), `EntityNotFoundException` (404), `DuplicateEntityException` (409).
   - Pesan exception domain diteruskan langsung ke client oleh `GlobalExceptionHandler` — pastikan pesannya selalu aman untuk client (tanpa detail internal SQL/stack trace).
   - `IllegalArgumentException` sengaja tidak meneruskan `ex.getMessage()` ke client.
5. **Locking & Concurrency**:
   - Penyesuaian/pengurangan stok pada `m_product` wajib menggunakan `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`findByIdAndStoreModelIdForUpdate`).
   - Update master produk memakai optimistic locking `@Version` pada `ProductModel`.
6. **Database & Flyway**:
   - Prefix tabel: `m_` (master), `t_` (transaksi immutable, tanpa `updated_at`), `sys_` (utility/audit append-only).
   - **Jangan pernah** mengedit file migrasi yang sudah diterapkan (`V1`–`V7`); buat file migrasi baru (`V8__*.sql`, dst.).
   - Kolom `updated_at` dikelola oleh trigger PostgreSQL (`update_updated_at_column()`), bukan layer aplikasi.
   - Audit perubahan stok/harga dilakukan oleh trigger `log_product_changes()` ke `sys_audit_log`; sertakan alasan perubahan stok lewat `set_config('app.stock_notes', :reason, true)` di dalam transaksi yang sama.
   - Semua function PostgreSQL baru wajib memakai `SECURITY INVOKER` dan `SET search_path = public, pg_temp`.
7. **Entities, DTOs, Time & Outbound HTTP**:
   - Entity turunan `AuditableModel` wajib memakai `@SuperBuilder`, `@NoArgsConstructor`, dan `@AllArgsConstructor(access = AccessLevel.PROTECTED)`.
   - Gunakan Java `record` untuk DTO request/response.
   - Endpoint list terpaginasi baru wajib mengembalikan `PageResponse<T>` (`core/web/PageResponse.java`), bukan `Page<T>` mentah.
   - Gunakan bean `Clock` (UTC dari `TimeConfig`) dan `app.report-zone` (`Asia/Jakarta`) untuk perhitungan tanggal/batas hari yang testable dan konsisten.
   - Gunakan Spring `RestClient` (melalui prototype `RestClient.Builder` dari `IntegrationConfig` dengan bounded timeout) untuk panggilan HTTP keluar (bukan `RestTemplate` / `WebClient`).
8. **Testing Conventions**:
   - Controller slice tests: `@WebMvcTest`, `MockMvcTester`, `@MockitoBean`, dan `@Import(WebMvcConfig.class)`.
   - Database integration tests: `@SpringBootTest(webEnvironment = WebEnvironment.NONE)`, `@Testcontainers`, `@ServiceConnection` (`PostgreSQLContainer("postgres:18")`), `@Tag("integration")`, dan `@Execution(ExecutionMode.SAME_THREAD)`.

## References & Workflow

- Panduan transisi Claude → Gemini, roadmap, tech debt, dan workflow harian: lihat [HANDOVER.md](HANDOVER.md).
- Runbook terstruktur tersedia di `.agents/skills/`:
  - `widuri-feature-dev` — alur end-to-end menambah fitur/endpoint/modul.
  - `widuri-code-review` — checklist code review lokal sebelum commit/PR.
  - `widuri-flyway-migration` — panduan aman membuat migrasi PostgreSQL 18 + Flyway (`V8+`).
