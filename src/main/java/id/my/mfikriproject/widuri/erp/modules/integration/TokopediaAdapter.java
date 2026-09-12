package id.my.mfikriproject.widuri.erp.modules.integration;

import id.my.mfikriproject.widuri.erp.modules.integration.dto.OrderPayload;
import id.my.mfikriproject.widuri.erp.modules.integration.dto.StockUpdatePayload;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Tokopedia adapter. {@code pushStockUpdate} posts to the Tokopedia stock-update endpoint;
 * {@code processIncomingOrder} is still a stub pending a real marketplace API.
 */
@Slf4j
@Component
@Qualifier("tokopedia")
public final class TokopediaAdapter implements EcommerceIntegration {

    private final RestClient restClient;

    public TokopediaAdapter(RestClient.Builder builder,
                            @Value("${app.ecommerce.tokopedia.base-url}") String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }

    @Override
    public void pushStockUpdate(String sku, int currentStock) {
        restClient.post()
                .uri("/stock-update")
                .body(new StockUpdatePayload(sku, currentStock))
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public void processIncomingOrder(OrderPayload payload) {
        log.info("Tokopedia incoming order (stub): {}", payload);
    }
}
