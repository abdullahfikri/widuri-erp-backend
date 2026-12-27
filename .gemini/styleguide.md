# Widuri ERP Backend — Gemini Code Assist Review Guide

Gunakan Bahasa Indonesia yang jelas, ringkas, dan konstruktif saat menulis ringkasan dan komentar review PR. Selalu ikuti aturan di `GEMINI.md` dan checklist di bawah ini.

## Arsitektur Modular Monolith
- Tech stack: Java 25, Spring Boot `4.1.0`, PostgreSQL 18, Flyway (`ddl-auto: validate`), Virtual Threads aktif.
- Root package: `id.my.mfikriproject.widuri.erp`.
- **Module isolation**: modul **tidak boleh** meng-query tabel atau repository milik modul lain secara langsung. Komunikasi lintas modul wajib lewat public `Service` interface dan internal DTO khusus (contoh: `ProductCostSnapshot`).

## StoreContext (`ScopedValue<Integer>`)
- Semua endpoint `/api/*` di-guard oleh `StoreContextFilter` menggunakan header wajib `X-Store-Id`.
- Method service yang store-scoped wajib memanggil `StoreContext.assertBound()` dan memfilter query repository berdasarkan `storeId` (pola: `findByIdAndStoreModelId`).
- **Dilarang** memakai `Thread.ofVirtual().start()` mentah atau `ExecutorService` untuk logic store-scoped karena tidak mewarisi `ScopedValue` (gunakan carrier thread atau `StructuredTaskScope`).

## Keamanan & Proteksi HPP
- **Dilarang** mengekspos `basePrice` (HPP/modal) pada response API publik (misalnya `ProductResponse`).
- Wajib menjaga invariant harga `base_price <= floor_price <= label_price` dan pada checkout `soldPrice >= floorPrice`.
- Gunakan domain exception di `core/exception/`: `BusinessRuleException` (422), `EntityNotFoundException` (404), `DuplicateEntityException` (409) dengan pesan aman untuk client (tanpa detail SQL/DB mentah atau stack trace).
- Gunakan parameterized query pada JPQL/native SQL (tanpa string concatenation) dan validasi input dengan `@Valid`.

## Concurrency, Locking & Transaksi
- Mutasi/pengurangan stok pada `m_product` wajib memakai `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`findByIdAndStoreModelIdForUpdate`).
- Update master produk wajib menjaga optimistic locking `@Version` pada `ProductModel`.
- Boundary `@Transactional` harus atomik (jangan memakai `REQUIRES_NEW` yang dapat merusak rollback checkout + pengurangan stok).
- Perhitungan uang wajib memakai `BigDecimal` dan perbandingan memakai `compareTo`.

## Database & Flyway (PostgreSQL 18)
- **Jangan pernah** mengubah file migrasi yang sudah diterapkan (`V1`–`V6`); setiap perubahan skema baru wajib dibuat di file migrasi baru (`V7+`).
- Hibernate `ddl-auto` selalu `validate` — pastikan skema migrasi cocok persis dengan JPA entity.
- Semua function PostgreSQL baru wajib memakai `SECURITY INVOKER` dan `SET search_path = public, pg_temp`.
- Perubahan stok/harga tercatat oleh trigger `log_product_changes()` ke `sys_audit_log`; sertakan alasan perubahan stok lewat `set_config('app.stock_notes', :reason, true)` di dalam transaksi yang sama.

## Konvensi API & Library
- Gunakan Jackson 3 (`tools.jackson.databind.*`), bukan `com.fasterxml.jackson`.
- Gunakan Spring `RestClient` untuk panggilan HTTP keluar (bukan `RestTemplate` / `WebClient`).
- Gunakan Java `record` untuk DTO request/response.
- Endpoint list terpaginasi baru wajib mengembalikan `PageResponse<T>` (`core/web/PageResponse.java`), bukan `Page<T>` mentah.
- Entity turunan `AuditableModel` wajib memakai `@SuperBuilder`, `@NoArgsConstructor`, dan `@AllArgsConstructor(access = AccessLevel.PROTECTED)`.

## Testing
- Sertakan unit test untuk happy path dan edge case bisnis.
- Controller slice tests memakai `@WebMvcTest`, `MockMvcTester`, `@MockitoBean`, dan `@Import(WebMvcConfig.class)` termasuk uji missing `X-Store-Id` (400 `MISSING_STORE_ID`).
- Perubahan SQL, trigger, locking, atau transaksi wajib diverifikasi dengan integration test Testcontainers (`@SpringBootTest(webEnvironment = WebEnvironment.NONE)`, `@Testcontainers`, `@ServiceConnection`, `postgres:18`, `@Tag("integration")`, `@Execution(ExecutionMode.SAME_THREAD)`).
