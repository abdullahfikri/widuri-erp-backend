---
name: widuri-flyway-migration
description: >-
  Use this skill when creating or modifying database schema migrations with Flyway and
  PostgreSQL 18 in the Widuri ERP backend, including new tables, columns, indexes, triggers,
  or SQL functions.
---

# Widuri ERP Flyway Migration Runbook (PostgreSQL 18)

Ikuti langkah berikut saat menambahkan perubahan skema database.

## 1. Aturan Wajib

1. **Immutability**: **Jangan pernah** mengubah file migrasi yang sudah diterapkan (`V1`–`V6`, atau migrasi mana pun yang sudah ada di history) karena akan merusak validasi checksum Flyway.
2. **Penamaan file**: Simpan di `src/main/resources/db/migration/` dengan format `V<next>__Deskripsi_Singkat.sql` (cek nomor terakhir dengan `ls src/main/resources/db/migration/`).
3. **Hibernate parity**: Karena `ddl-auto: validate`, setiap tabel/kolom/tipe yang dipetakan oleh JPA entity harus cocok persis dengan migrasi SQL.

## 2. Konvensi PostgreSQL 18

- **Prefix tabel**:
  - `m_` — master/reference data (punya `created_at`, `updated_at` + trigger `update_updated_at_column()`).
  - `t_` — transaksi immutable (tanpa `updated_at`).
  - `sys_` — utilitas/audit/sequence.
- **Primary key**: gunakan `BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY` (atau `INT` untuk master kecil seperti `m_store`).
- **Constraints eksplisit**: beri nama constraint (`uq_*`, `fk_*`, `chk_*`) agar penanganan `ConstraintViolationException` konsisten.
- **Indexes**:
  - `GIN` untuk kolom `JSONB`.
  - `BRIN` untuk timestamp append-only bervolume besar (seperti `sys_audit_log.changed_at`).
  - `B-Tree` untuk foreign key dan kolom filter/sort utama.
- **Hardening function PostgreSQL** (ikuti pola `V6__Harden_invoice_sequence.sql`):
  - Selalu sertakan `SECURITY INVOKER` dan `SET search_path = public, pg_temp` agar aman dari schema shadowing.
- **Audit trigger**: jika tabel baru/kolom baru memengaruhi stok atau harga `m_product`, perbarui function trigger via migrasi baru dan pertahankan null-safety `current_setting('app.stock_notes', true)`.

## 3. Verifikasi

1. Pastikan JPA entity dan migrasi cocok.
2. Jalankan integration test berbasis Testcontainers (otomatis menjalankan seluruh migrasi `V1`..`Vn` pada PostgreSQL 18 bersih dan memvalidasi skema Hibernate):

```bash
./mvnw test -Dgroups=integration
```

3. Jika ada container dev lokal yang berjalan, restart `./mvnw spring-boot:run` lalu cek:

```bash
docker exec widuri-postgres psql -U widuri -d widuri_erp -c "SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;"
```
