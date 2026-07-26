package id.my.mfikriproject.widuri.erp.modules.sales.repository;

import id.my.mfikriproject.widuri.erp.modules.sales.dto.SalesAggregate;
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

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test for {@link SalesRepository#aggregateByStoreAndDateRange} against real
 * PostgreSQL. Also acts as the guard for the fully-qualified class name inside the JPQL
 * constructor expression — a rename or package move of {@code SalesAggregate} fails here.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers
@Tag("integration")
@Execution(ExecutionMode.SAME_THREAD)
class SalesAggregateQueryIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

    @Autowired
    private SalesRepository salesRepository;

    @Autowired
    private JdbcClient jdbcClient;

    private static final int STORE_1 = 1;
    private static final int STORE_2 = 2;

    // Range under test: 2026-05-01 00:00+07 (inclusive) .. 2026-06-01 00:00+07 (exclusive)
    private static final OffsetDateTime FROM =
            OffsetDateTime.of(2026, 5, 1, 0, 0, 0, 0, ZoneOffset.ofHours(7));
    private static final OffsetDateTime TO =
            OffsetDateTime.of(2026, 6, 1, 0, 0, 0, 0, ZoneOffset.ofHours(7));

    @BeforeEach
    void setUp() {
        jdbcClient.sql("""
                INSERT INTO m_store (id, name) OVERRIDING SYSTEM VALUE
                VALUES (1, 'Store One'), (2, 'Store Two')
                ON CONFLICT (id) DO NOTHING
                """).update();
        jdbcClient.sql("""
                INSERT INTO m_product_group (id, name, brand, category) OVERRIDING SYSTEM VALUE
                VALUES (1, 'Test Group', 'TestBrand', 'TestCat')
                ON CONFLICT (id) DO NOTHING
                """).update();
        jdbcClient.sql("""
                INSERT INTO m_product
                    (id, store_id, product_group_id, sku, base_price, label_price,
                     floor_price, stock_quantity, min_stock_level, attributes)
                OVERRIDING SYSTEM VALUE
                VALUES (1, 1, 1, 'SKU-AGG-1', 100.00, 300.00, 150.00, 100, 5, '{}'::jsonb)
                ON CONFLICT (id) DO NOTHING
                """).update();
    }

    @AfterEach
    void tearDown() {
        jdbcClient.sql("DELETE FROM t_sales_detail").update();
        jdbcClient.sql("DELETE FROM t_sales").update();
    }

    @Test
    void aggregate_sumsRevenueAndCostAcrossLinesAndSales() {
        // Sale A: 2 x (sold 200.00, cost 100.00) => revenue 400.00, cost 200.00
        insertSale(1L, STORE_1, "INV-AGG-0001", "2026-05-10T10:00:00+07:00", "400.00");
        insertDetail(1L, 1L, 2, "100.00", "200.00", "400.00");
        // Sale B: 3 x (sold 150.00, cost 100.00) => revenue 450.00, cost 300.00
        insertSale(2L, STORE_1, "INV-AGG-0002", "2026-05-20T15:30:00+07:00", "450.00");
        insertDetail(2L, 2L, 3, "100.00", "150.00", "450.00");

        SalesAggregate aggregate = salesRepository.aggregateByStoreAndDateRange(STORE_1, FROM, TO);

        assertThat(aggregate.totalRevenue()).isEqualByComparingTo("850.00");
        assertThat(aggregate.totalCost()).isEqualByComparingTo("500.00");
    }

    @Test
    void aggregate_emptyRange_returnsZerosNotNull() {
        SalesAggregate aggregate = salesRepository.aggregateByStoreAndDateRange(STORE_1, FROM, TO);

        assertThat(aggregate).isNotNull();
        assertThat(aggregate.totalRevenue()).isEqualByComparingTo("0.00");
        assertThat(aggregate.totalCost()).isEqualByComparingTo("0.00");
    }

    @Test
    void aggregate_excludesOtherStores() {
        insertSale(1L, STORE_1, "INV-AGG-0001", "2026-05-10T10:00:00+07:00", "400.00");
        insertDetail(1L, 1L, 2, "100.00", "200.00", "400.00");
        insertSale(2L, STORE_2, "INV-AGG-0002", "2026-05-11T10:00:00+07:00", "999.00");
        insertDetail(2L, 2L, 1, "500.00", "999.00", "999.00");

        SalesAggregate aggregate = salesRepository.aggregateByStoreAndDateRange(STORE_1, FROM, TO);

        assertThat(aggregate.totalRevenue()).isEqualByComparingTo("400.00");
        assertThat(aggregate.totalCost()).isEqualByComparingTo("200.00");
    }

    @Test
    void aggregate_rangeIsHalfOpen_includesFromExcludesTo() {
        // Exactly at FROM — must be counted
        insertSale(1L, STORE_1, "INV-AGG-0001", "2026-05-01T00:00:00+07:00", "100.00");
        insertDetail(1L, 1L, 1, "60.00", "100.00", "100.00");
        // Exactly at TO — must be excluded
        insertSale(2L, STORE_1, "INV-AGG-0002", "2026-06-01T00:00:00+07:00", "700.00");
        insertDetail(2L, 2L, 1, "400.00", "700.00", "700.00");
        // One second before TO — must be counted
        insertSale(3L, STORE_1, "INV-AGG-0003", "2026-05-31T23:59:59+07:00", "20.00");
        insertDetail(3L, 3L, 1, "10.00", "20.00", "20.00");

        SalesAggregate aggregate = salesRepository.aggregateByStoreAndDateRange(STORE_1, FROM, TO);

        assertThat(aggregate.totalRevenue()).isEqualByComparingTo("120.00");
        assertThat(aggregate.totalCost()).isEqualByComparingTo("70.00");
    }

    private void insertSale(long id, int storeId, String invoiceNumber,
                            String transactionDate, String totalAmount) {
        jdbcClient.sql("""
                        INSERT INTO t_sales
                            (id, store_id, invoice_number, total_amount, payment_method, transaction_date)
                        OVERRIDING SYSTEM VALUE
                        VALUES (:id, :storeId, :invoiceNumber, CAST(:totalAmount AS DECIMAL),
                                'Cash', CAST(:transactionDate AS TIMESTAMPTZ))
                        """)
                .param("id", id)
                .param("storeId", storeId)
                .param("invoiceNumber", invoiceNumber)
                .param("totalAmount", totalAmount)
                .param("transactionDate", transactionDate)
                .update();
    }

    private void insertDetail(long id, long salesId, int quantity,
                             String costPrice, String soldPrice, String subtotal) {
        jdbcClient.sql("""
                        INSERT INTO t_sales_detail
                            (id, sales_id, product_id, quantity,
                             cost_price_at_time, sold_price_at_time, subtotal)
                        OVERRIDING SYSTEM VALUE
                        VALUES (:id, :salesId, 1, :quantity,
                                CAST(:costPrice AS DECIMAL), CAST(:soldPrice AS DECIMAL),
                                CAST(:subtotal AS DECIMAL))
                        """)
                .param("id", id)
                .param("salesId", salesId)
                .param("quantity", quantity)
                .param("costPrice", costPrice)
                .param("soldPrice", soldPrice)
                .param("subtotal", subtotal)
                .update();
    }
}
