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
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@code @Lock(PESSIMISTIC_WRITE)} on
 * {@link ProductRepository#findByIdAndStoreModelIdForUpdate} actually serializes concurrent stock
 * deductions on the same row.
 * <p>
 * Without the lock, two threads would each read the same starting stock and write back
 * {@code start - qty}, losing one deduction (classic lost update). With it, the second thread
 * blocks until the first commits, so both deductions land.
 * <p>
 * Sanity check when editing: swap {@code adjustOut} to the non-locking
 * {@code findByIdAndStoreModelId} and this test must FAIL — if it still passes, it isn't proving
 * serialization.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers
@Tag("integration")
@Execution(ExecutionMode.SAME_THREAD)
class ProductStockLockIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

    @Autowired
    private StockAdjustmentService stockAdjustmentService;

    @Autowired
    private JdbcClient jdbcClient;

    private static final int STORE_ID = 1;
    private static final long PRODUCT_ID = 1L;
    private static final int INITIAL_STOCK = 100;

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
                        VALUES (:id, 1, 1, 'SKU-LOCK', '{}'::jsonb,
                                :base, :label, :floor, :stock, 5)
                        """)
                .param("id", PRODUCT_ID)
                .param("base", new BigDecimal("100.00"))
                .param("label", new BigDecimal("300.00"))
                .param("floor", new BigDecimal("150.00"))
                .param("stock", INITIAL_STOCK)
                .update();
    }

    @AfterEach
    void tearDown() {
        jdbcClient.sql("DELETE FROM sys_audit_log").update();
        jdbcClient.sql("DELETE FROM m_product WHERE id = :id").param("id", PRODUCT_ID).update();
        jdbcClient.sql("DELETE FROM m_product_group WHERE id = 1").update();
        jdbcClient.sql("DELETE FROM m_store WHERE id = 1").update();
    }

    @Test
    void adjustOut_twoConcurrentThreadsSameProduct_noLostUpdate() throws Exception {
        int threads = 2;
        int quantityPerThread = 10;

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < threads; i++) {
                executor.submit(() ->
                        // ScopedValue bindings are NOT inherited by raw virtual threads, so each
                        // task must bind STORE_ID itself or adjustOut's assertBound() throws.
                        ScopedValue.where(StoreContext.STORE_ID, STORE_ID).run(() ->
                                stockAdjustmentService.adjustOut(PRODUCT_ID,
                                        new StockAdjustRequest(quantityPerThread, "concurrent sale"))));
            }
        }

        // Both deductions must be reflected: 100 - 10 - 10 = 80, not 90.
        assertThat(stockOf(PRODUCT_ID)).isEqualTo(INITIAL_STOCK - (threads * quantityPerThread));
    }

    @Test
    void adjustOut_tenConcurrentThreads_allDeductionsApplied() throws Exception {
        int threads = 10;
        int quantityPerThread = 5;

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < threads; i++) {
                executor.submit(() ->
                        ScopedValue.where(StoreContext.STORE_ID, STORE_ID).run(() ->
                                stockAdjustmentService.adjustOut(PRODUCT_ID,
                                        new StockAdjustRequest(quantityPerThread, "concurrent sale"))));
            }
        }

        assertThat(stockOf(PRODUCT_ID)).isEqualTo(INITIAL_STOCK - (threads * quantityPerThread));
    }

    private int stockOf(long productId) {
        return jdbcClient.sql("SELECT stock_quantity FROM m_product WHERE id = :id")
                .param("id", productId)
                .query(Integer.class)
                .single();
    }
}
