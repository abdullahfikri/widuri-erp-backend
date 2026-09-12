package id.my.mfikriproject.widuri.erp.modules.inventory.repository;

import id.my.mfikriproject.widuri.erp.core.context.StoreContext;
import id.my.mfikriproject.widuri.erp.modules.inventory.dto.StockAdjustRequest;
import id.my.mfikriproject.widuri.erp.modules.inventory.service.StockAdjustmentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the PostgreSQL audit trigger {@code trg_audit_m_product_changes} →
 * {@code log_product_changes()} (defined in V1, redefined in V3 to add {@code notes}).
 * <p>
 * This is behaviour that lives entirely in the database — no Java code writes
 * {@code sys_audit_log} — so only an integration test against real PostgreSQL can prove that
 * stock and price changes are always recorded.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers
@Tag("integration")
@Execution(ExecutionMode.SAME_THREAD)
class ProductAuditTriggerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private StockAdjustmentService stockAdjustmentService;

    private static final int STORE_ID = 1;
    private static final long PRODUCT_ID = 1L;

    @BeforeEach
    void setUp() {
        jdbcClient.sql("""
                INSERT INTO m_store (id, name) OVERRIDING SYSTEM VALUE VALUES (1, 'Test Store')
                ON CONFLICT (id) DO NOTHING
                """).update();
        jdbcClient.sql("""
                INSERT INTO m_product_group (id, name, brand, category) OVERRIDING SYSTEM VALUE
                VALUES (1, 'Test Group', 'TestBrand', 'TestCat')
                ON CONFLICT (id) DO NOTHING
                """).update();
        jdbcClient.sql("""
                        INSERT INTO m_product
                            (id, product_group_id, store_id, sku, attributes,
                             base_price, label_price, floor_price, stock_quantity, min_stock_level)
                        OVERRIDING SYSTEM VALUE
                        VALUES (:id, 1, 1, 'SKU-AUDIT', '{}'::jsonb,
                                100.00, 300.00, 150.00, 50, 5)
                        """)
                .param("id", PRODUCT_ID)
                .update();
        // Insert does not fire the trigger (AFTER UPDATE only) — start from a clean log.
        jdbcClient.sql("DELETE FROM sys_audit_log").update();
    }

    @AfterEach
    void tearDown() {
        jdbcClient.sql("DELETE FROM sys_audit_log").update();
        jdbcClient.sql("DELETE FROM m_product WHERE id = :id").param("id", PRODUCT_ID).update();
        jdbcClient.sql("DELETE FROM m_product_group WHERE id = 1").update();
        jdbcClient.sql("DELETE FROM m_store WHERE id = 1").update();
    }

    @Test
    void priceUpdate_writesAuditRowWithBeforeAndAfterValues() {
        jdbcClient.sql("UPDATE m_product SET base_price = :price WHERE id = :id")
                .param("price", new BigDecimal("123.45"))
                .param("id", PRODUCT_ID)
                .update();

        assertThat(auditCount()).isEqualTo(1);

        var row = jdbcClient.sql("""
                        SELECT table_name, record_id, action, changed_by,
                               old_data ->> 'base_price' AS old_price,
                               new_data ->> 'base_price' AS new_price
                        FROM sys_audit_log
                        """)
                .query((rs, n) -> new Object[]{
                        rs.getString("table_name"),
                        rs.getLong("record_id"),
                        rs.getString("action"),
                        rs.getString("changed_by"),
                        rs.getString("old_price"),
                        rs.getString("new_price")
                }).single();

        assertThat(row[0]).isEqualTo("m_product");
        assertThat(row[1]).isEqualTo(PRODUCT_ID);
        assertThat(row[2]).isEqualTo("UPDATE");
        assertThat(row[3]).isEqualTo("system");
        assertThat(new BigDecimal((String) row[4])).isEqualByComparingTo("100.00");
        assertThat(new BigDecimal((String) row[5])).isEqualByComparingTo("123.45");
    }

    @Test
    void stockUpdate_writesAuditRow() {
        jdbcClient.sql("UPDATE m_product SET stock_quantity = 42 WHERE id = :id")
                .param("id", PRODUCT_ID)
                .update();

        assertThat(auditCount()).isEqualTo(1);

        String oldStock = jdbcClient.sql("SELECT old_data ->> 'stock_quantity' FROM sys_audit_log")
                .query(String.class).single();
        String newStock = jdbcClient.sql("SELECT new_data ->> 'stock_quantity' FROM sys_audit_log")
                .query(String.class).single();

        assertThat(oldStock).isEqualTo("50");
        assertThat(newStock).isEqualTo("42");
    }

    @Test
    void nonAuditedColumnUpdate_writesNoAuditRow() {
        // sku is not in the trigger's IS DISTINCT FROM guard — must not be logged.
        jdbcClient.sql("UPDATE m_product SET sku = 'SKU-RENAMED' WHERE id = :id")
                .param("id", PRODUCT_ID)
                .update();

        assertThat(auditCount()).isZero();
    }

    @Test
    void updateWithUnchangedValues_writesNoAuditRow() {
        // Same value written back: IS DISTINCT FROM is false, so no row.
        jdbcClient.sql("UPDATE m_product SET stock_quantity = 50 WHERE id = :id")
                .param("id", PRODUCT_ID)
                .update();

        assertThat(auditCount()).isZero();
    }

    @Test
    void adjustOut_recordsStockNotesFromSessionVariable() {
        ScopedValue.where(StoreContext.STORE_ID, STORE_ID).run(() ->
                stockAdjustmentService.adjustOut(PRODUCT_ID, new StockAdjustRequest(5, "sold")));

        assertThat(auditCount()).isEqualTo(1);

        // V3 added notes, populated from current_setting('app.stock_notes') which
        // StockAdjustmentServiceImpl sets via set_config before the update.
        Optional<String> notes = jdbcClient.sql("SELECT notes FROM sys_audit_log")
                .query(String.class).optional();
        assertThat(notes).contains("sold");
    }

    @Test
    void bareSqlPriceUpdate_leavesNotesNull() {
        // No set_config call in this path — current_setting(..., true) returns NULL.
        jdbcClient.sql("UPDATE m_product SET label_price = 999.00 WHERE id = :id")
                .param("id", PRODUCT_ID)
                .update();

        Long nullNotes = jdbcClient.sql("SELECT count(*) FROM sys_audit_log WHERE notes IS NULL")
                .query(Long.class).single();
        assertThat(nullNotes).isEqualTo(1L);
    }

    private long auditCount() {
        return jdbcClient.sql("SELECT count(*) FROM sys_audit_log WHERE table_name = 'm_product'")
                .query(Long.class)
                .single();
    }
}
