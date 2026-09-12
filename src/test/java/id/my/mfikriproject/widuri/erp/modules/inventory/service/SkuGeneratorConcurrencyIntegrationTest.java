package id.my.mfikriproject.widuri.erp.modules.inventory.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test for {@link SkuGeneratorService} against the real PostgreSQL
 * {@code get_next_sku_seq()} sequence.
 * <p>
 * The existing {@code SkuGeneratorServiceTest} is pure Mockito with a stubbed repository, so it
 * proves formatting but never uniqueness. This proves what only a real sequence can: N concurrent
 * generations produce N distinct SKUs with no duplicates.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Testcontainers
@Tag("integration")
@Execution(ExecutionMode.SAME_THREAD)
class SkuGeneratorConcurrencyIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

    @Autowired
    private SkuGeneratorService skuGeneratorService;

    @Test
    void generate_sequentialCalls_produceDistinctSkus() {
        Set<String> skus = ConcurrentHashMap.newKeySet();

        for (int i = 0; i < 10; i++) {
            skus.add(skuGeneratorService.generate("Shimano", "Reel", "Silver"));
        }

        // 10 calls, 10 distinct SKUs — the sequence never hands out the same suffix twice.
        assertThat(skus).hasSize(10);
    }

    @Test
    void generate_concurrentCalls_produceNoDuplicates() {
        int numThreads = 10;
        Set<String> skus = ConcurrentHashMap.newKeySet();

        // No ScopedValue needed here: SKU generation is not store-scoped.
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < numThreads; i++) {
                executor.submit(() -> skus.add(skuGeneratorService.generate("Shimano", "Reel", "Silver")));
            }
        }

        // A PostgreSQL sequence is atomic even under concurrency — no two callers share a suffix.
        assertThat(skus).hasSize(numThreads);
        assertThat(skus).allSatisfy(sku -> assertThat(sku).startsWith("SHIMANO-REEL-SILVER-"));
    }
}
