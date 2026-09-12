package id.my.mfikriproject.widuri.erp.modules.integration;

import id.my.mfikriproject.widuri.erp.modules.integration.dto.OrderPayload;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * Shopee adapter. Task 6.1 skeleton — logs only; the real HTTP call via {@code RestClient}
 * lands in Task 6.2.
 */
@Slf4j
@Component
@Qualifier("shopee")
public final class ShopeeAdapter implements EcommerceIntegration {

    @Override
    public void pushStockUpdate(String sku, int currentStock) {
        log.info("Shopee stock update (stub): sku={}, stock={}", sku, currentStock);
    }

    @Override
    public void processIncomingOrder(OrderPayload payload) {
        log.info("Shopee incoming order (stub): {}", payload);
    }
}
