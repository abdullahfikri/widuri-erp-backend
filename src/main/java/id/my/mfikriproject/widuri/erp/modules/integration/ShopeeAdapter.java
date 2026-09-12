package id.my.mfikriproject.widuri.erp.modules.integration;

import id.my.mfikriproject.widuri.erp.modules.integration.dto.OrderPayload;
import id.my.mfikriproject.widuri.erp.modules.integration.dto.StockUpdatePayload;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Shopee adapter. {@code pushStockUpdate} posts to the Shopee stock-update endpoint;
 * {@code processIncomingOrder} is still a stub pending a real marketplace API.
 */
@Slf4j
@Component
@Qualifier("shopee")
public final class ShopeeAdapter implements EcommerceIntegration {

    private final RestClient restClient;

    public ShopeeAdapter(RestClient.Builder builder,
                         @Value("${app.ecommerce.shopee.base-url}") String baseUrl) {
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
        log.info("Shopee incoming order (stub): {}", payload);
    }
}
