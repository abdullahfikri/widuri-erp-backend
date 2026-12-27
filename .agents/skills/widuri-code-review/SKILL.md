---
name: widuri-code-review
description: >-
  Use this skill when reviewing local changes, git diffs, or pull requests in the Widuri ERP
  backend for correctness, security, module isolation, StoreContext safety, locking, Flyway
  compliance, and test coverage.
---

# Widuri ERP Code Review Runbook

Gunakan checklist ini untuk melakukan self-review lokal (pengganti workflow `REVIEW.md` / Claude Code Review).

## 1. Kumpulkan Konteks Perubahan

1. Jalankan `git status -s` dan `git diff` (atau `git diff main...HEAD` untuk review branch/PR).
2. Identifikasi modul, migrasi Flyway, dan file test yang tersentuh.

## 2. Checklist Review

### A. Kebenaran Logika & Transaksi
- [ ] Boundary `@Transactional` tepat (operasi multi-step seperti checkout + pengurangan stok berada dalam satu transaksi atomik, bukan `REQUIRES_NEW` yang merusak rollback).
- [ ] Perhitungan uang memakai `BigDecimal` (bukan `double`/`float`) dan perbandingan memakai `compareTo`.
- [ ] Invariant harga (`basePrice <= floorPrice <= labelPrice` dan `soldPrice >= floorPrice`) terjaga di level service dan DB.
- [ ] Tidak ada N+1 query pada endpoint detail/list (cek `@EntityGraph` atau fetch join bila perlu).

### B. Keamanan & Kebocoran Data
- [ ] `basePrice` (HPP) **tidak** terekspos di response API publik.
- [ ] Pesan exception domain (`BusinessRuleException`, `EntityNotFoundException`, `DuplicateEntityException`) aman untuk client (tanpa raw SQL, nilai sensitif, atau stack trace).
- [ ] Tidak ada string concatenation pada query JPQL/native SQL (wajib bind parameter).
- [ ] Input client divalidasi dengan Bean Validation (`@Valid`) dan guard defense-in-depth di service.

### C. Arsitektur Modular Monolith & Java 25
- [ ] Tidak ada import repository/tabel lintas modul (hanya lewat public `Service` interface + internal DTO).
- [ ] Semua endpoint `/api/*` dan service store-scoped memanggil `StoreContext.assertBound()` dan memfilter query dengan `storeId`.
- [ ] Tidak ada `Thread.ofVirtual().start()` mentah atau `ExecutorService` untuk logic store-scoped.
- [ ] Menggunakan Jackson 3 (`tools.jackson.databind.*`) dan Spring `RestClient` bila ada HTTP keluar.
- [ ] Endpoint paginasi baru mengembalikan `PageResponse<T>`, bukan `Page<T>` mentah.

### D. Concurrency & Locking
- [ ] Mutasi stok pada `m_product` selalu lewat `@Lock(LockModeType.PESSIMISTIC_WRITE)`.
- [ ] Update `ProductModel` tidak merusak `@Version` optimistic locking.

### E. Database & Flyway
- [ ] Tidak ada file migrasi lama (`V1`–`V6` atau yang sudah diterapkan) yang diedit.
- [ ] Migrasi baru memakai prefix/constraint yang benar dan `ddl-auto` tetap `validate`.
- [ ] Function PostgreSQL baru menetapkan `SECURITY INVOKER` dan `SET search_path = public, pg_temp`.

### F. Test Coverage
- [ ] Ada unit test untuk happy path dan error/edge case.
- [ ] Controller test memakai `MockMvcTester` dan memverifikasi header `X-Store-Id`.
- [ ] Perubahan SQL/locking/trigger diverifikasi oleh integration test Testcontainers (`@Tag("integration")`).

## 3. Format Laporan Review

Laporkan temuan secara ringkas dengan tingkat prioritas:
- **Critical / Blocker**: bug, kebocoran data/HPP, pelanggaran isolasi modul, risiko race condition/rollback.
- **Warning / Improvement**: konsistensi konvensi (`PageResponse<T>`, validasi, test gap).
- **OK**: ringkasan area yang sudah solid + saran verifikasi (`./mvnw test`).
