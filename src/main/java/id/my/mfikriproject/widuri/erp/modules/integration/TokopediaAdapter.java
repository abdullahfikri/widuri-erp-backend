package id.my.mfikriproject.widuri.erp.modules.integration;

import id.my.mfikriproject.widuri.erp.modules.integration.dto.OrderPayload;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * Tokopedia adapter. Task 6.1 skeleton — logs only; the real HTTP call via {@code RestClient}
 * lands in Task 6.2.
 */
@Slf4j
@Component
@Qualifier("tokopedia")
public final class TokopediaAdapter implements EcommerceIntegration {

    @Override
    public void pushStockUpdate(String sku, int currentStock) {
        log.info("Tokopedia stock update (stub): sku={}, stock={}", sku, currentStock);
    }

    @Override
    public void processIncomingOrder(OrderPayload payload) {
        log.info("Tokopedia incoming order (stub): {}", payload);
    }
}
