---
name: widuri-feature-dev
description: >-
  Use this skill when implementing a new feature, REST endpoint, service, or module in the
  Widuri ERP backend following repository conventions (modular monolith isolation, StoreContext,
  Flyway, locking, PageResponse, and Testcontainers tests).
---

# Widuri ERP Feature Development Runbook

Ikuti langkah berikut setiap kali menambah fitur, endpoint, atau modul baru di Widuri ERP Backend.

## 1. Design & Module Isolation Check

1. Tentukan modul pemilik (`core`, `modules/inventory`, `modules/sales`, `modules/finance`, atau `modules/integration`).
2. Pastikan tidak ada akses langsung ke repository/tabel modul lain — jika butuh data lintas modul, definisikan internal DTO khusus dan ekspos lewat public `Service` interface modul pemilik (ikuti pola `ProductCostSnapshot`).
3. Jika perlu perubahan skema database, aktifkan skill `widuri-flyway-migration` sebelum menulis entity/repository.

## 2. Entity & Repository

1. Entity turunan `AuditableModel` wajib memiliki `@SuperBuilder`, `@NoArgsConstructor`, dan `@AllArgsConstructor(access = AccessLevel.PROTECTED)`.
2. Entity JSONB gunakan `@JdbcTypeCode(SqlTypes.JSON)` dengan `columnDefinition = "jsonb"`.
3. Repository pada data store-scoped wajib memfilter `storeId` (pola: `findByIdAndStoreModelId`).
4. Jika mengubah stok pada `m_product`, gunakan `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`findByIdAndStoreModelIdForUpdate`).

## 3. DTO & Service

1. Gunakan Java `record` untuk request/response DTO dengan Jakarta Bean Validation (`@Valid`, `@NotNull`, `@Min`, dll.).
2. **Jangan** mengekspos `basePrice` (HPP) ke public response DTO.
3. Di awal method service store-scoped: panggil `StoreContext.assertBound()` lalu ambil `Integer storeId = StoreContext.STORE_ID.get();`.
4. Jangan mem-spawn thread mentah (`Thread.ofVirtual().start()` / `ExecutorService`) untuk logic store-scoped; tetap di carrier thread atau gunakan `StructuredTaskScope`.
5. Gunakan exception domain: `BusinessRuleException` (422), `EntityNotFoundException` (404), `DuplicateEntityException` (409) dengan pesan yang aman untuk client.
6. Saat mengubah stok melalui `StockAdjustmentService`, pastikan alasan tercatat via `set_config('app.stock_notes', :reason, true)` di transaksi yang sama.

## 4. Controller

1. Gunakan `@RequestMapping("${app.api-path-prefix}<resource>")`.
2. Endpoint list berpaginasi wajib mengembalikan `PageResponse<T>` (`PageResponse.from(page)`).
3. Gunakan `MediaType.APPLICATION_JSON_VALUE` secara eksplisit untuk `consumes`/`produces` bila relevan, dan validasi body dengan `@RequestBody @Valid`.

## 5. Testing

1. **Unit test service**: uji happy path, invariant bisnis (mis. harga/stok), dan kegagalan `StoreContext` bila relevan.
2. **Controller slice test**: gunakan `@WebMvcTest`, `MockMvcTester`, `@MockitoBean`, `@Import(WebMvcConfig.class)` — sertakan kasus missing `X-Store-Id` (400 `MISSING_STORE_ID`), happy path, validasi gagal, dan 404/422.
3. **Integration test DB** (bila menyentuh SQL/trigger/locking/transaksi): gunakan `@SpringBootTest(webEnvironment = WebEnvironment.NONE)`, `@Testcontainers`, `@ServiceConnection` (`postgres:18`), `@Tag("integration")`, dan `@Execution(ExecutionMode.SAME_THREAD)`.

## 6. Verification

Jalankan dan pastikan semuanya hijau sebelum selesai:

```bash
# Cepat saat iterasi
./mvnw test -Dgroups='!integration'

# Verifikasi penuh (termasuk Testcontainers PostgreSQL 18)
./mvnw test
```
