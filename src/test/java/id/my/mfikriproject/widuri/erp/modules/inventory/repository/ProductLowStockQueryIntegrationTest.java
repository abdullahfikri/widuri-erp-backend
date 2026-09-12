package id.my.mfikriproject.widuri.erp.modules.inventory.repository;

import id.my.mfikriproject.widuri.erp.modules.inventory.entity.ProductModel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test for {@link ProductRepository#findLowStock} against real PostgreSQL.
 * Inventory module's first repository integration test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers
@Tag("integration")
@Execution(ExecutionMode.SAME_THREAD)
class ProductLowStockQueryIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private JdbcClient jdbcClient;

    private static final int STORE_1 = 1;
    private static final int STORE_2 = 2;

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
    }

    @AfterEach
    void tearDown() {
        jdbcClient.sql("DELETE FROM m_product").update();
    }

    private void insertProduct(long id, int storeId, String sku, int stockQuantity, int minStockLevel) {
        jdbcClient.sql("""
                        INSERT INTO m_product
                            (id, store_id, product_group_id, sku, base_price, label_price,
                             floor_price, stock_quantity, min_stock_level, attributes)
                        OVERRIDING SYSTEM VALUE
                        VALUES (:id, :storeId, 1, :sku, 100.00, 300.00, 150.00,
                                :stockQuantity, :minStockLevel, '{}'::jsonb)
                        """)
                .param("id", id)
                .param("storeId", storeId)
                .param("sku", sku)
                .param("stockQuantity", stockQuantity)
                .param("minStockLevel", minStockLevel)
                .update();
    }

    @Test
    void findLowStock_ordersByStockPercentageAscending_idAsTiebreak() {
        insertProduct(1L, STORE_1, "SKU-50PCT", 5, 10);   // 50%
        insertProduct(2L, STORE_1, "SKU-0PCT-A", 0, 5);   // 0%, lower id
        insertProduct(3L, STORE_1, "SKU-0PCT-B", 0, 5);   // 0%, higher id
        insertProduct(4L, STORE_1, "SKU-20PCT", 1, 5);    // 20%

        Page<ProductModel> result = productRepository.findLowStock(STORE_1, PageRequest.of(0, 10));

        assertThat(result.getContent()).extracting(ProductModel::getSku)
                .containsExactly("SKU-0PCT-A", "SKU-0PCT-B", "SKU-20PCT", "SKU-50PCT");
    }

    @Test
    void findLowStock_minStockLevelZero_sortsAsZero_andOnlyQualifiesWhenStockAlsoZero() {
        insertProduct(1L, STORE_1, "SKU-MIN0", 0, 0);     // qualifies, min=0 -> ranked as 0
        insertProduct(2L, STORE_1, "SKU-10PCT", 1, 10);   // 10%

        Page<ProductModel> result = productRepository.findLowStock(STORE_1, PageRequest.of(0, 10));

        assertThat(result.getContent()).extracting(ProductModel::getSku)
                .containsExactly("SKU-MIN0", "SKU-10PCT");
    }

    @Test
    void findLowStock_boundary_stockEqualsMinIncluded_stockOneAboveMinExcluded() {
        insertProduct(1L, STORE_1, "SKU-EQUAL", 5, 5);       // stock == min -> included
        insertProduct(2L, STORE_1, "SKU-ABOVE", 6, 5);       // stock == min + 1 -> excluded

        Page<ProductModel> result = productRepository.findLowStock(STORE_1, PageRequest.of(0, 10));

        assertThat(result.getContent()).extracting(ProductModel::getSku)
                .containsExactly("SKU-EQUAL");
    }

    @Test
    void findLowStock_excludesOtherStores() {
        insertProduct(1L, STORE_1, "SKU-STORE1", 0, 5);
        insertProduct(2L, STORE_2, "SKU-STORE2", 0, 5);

        Page<ProductModel> result = productRepository.findLowStock(STORE_1, PageRequest.of(0, 10));

        assertThat(result.getContent()).extracting(ProductModel::getSku)
                .containsExactly("SKU-STORE1");
    }

    @Test
    void findLowStock_countQuery_isCorrectUnderPagination() {
        insertProduct(1L, STORE_1, "SKU-1", 0, 5);
        insertProduct(2L, STORE_1, "SKU-2", 0, 5);
        insertProduct(3L, STORE_1, "SKU-3", 0, 5);

        Pageable firstPage = PageRequest.of(0, 2);
        Page<ProductModel> result = productRepository.findLowStock(STORE_1, firstPage);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.hasNext()).isTrue();
    }

    @Test
    void findLowStock_noQualifyingRows_returnsEmptyPage() {
        insertProduct(1L, STORE_1, "SKU-HEALTHY", 100, 5);

        Page<ProductModel> result = productRepository.findLowStock(STORE_1, PageRequest.of(0, 10));

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }
}
