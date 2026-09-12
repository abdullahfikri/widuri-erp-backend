package id.my.mfikriproject.widuri.erp.modules.integration.service.impl;

import id.my.mfikriproject.widuri.erp.modules.integration.EcommerceIntegration;
import id.my.mfikriproject.widuri.erp.modules.integration.service.StockSyncService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Best-effort stock sync. A failing adapter is logged and skipped so one broken
 * marketplace never rolls back the cashier's transaction.
 *
 * <p>Disabled by default ({@code app.ecommerce.enabled=false}): the fan-out is skipped
 * entirely, so no outbound HTTP happens. Checkout itself is unaffected either way — this
 * runs after the sale has already committed.
 */
@Slf4j
@Service
public class StockSyncServiceImpl implements StockSyncService {

    private final List<EcommerceIntegration> integrations;
    private final boolean enabled;

    public StockSyncServiceImpl(List<EcommerceIntegration> integrations,
                                @Value("${app.ecommerce.enabled:false}") boolean enabled) {
        this.integrations = integrations;
        this.enabled = enabled;
    }

    @Override
    public void pushStockUpdate(String sku, int currentStock) {
        if (!enabled) {
            log.debug("E-commerce stock sync disabled; skipping sku={}", sku);
            return;
        }

        for (EcommerceIntegration integration : integrations) {
            try {
                integration.pushStockUpdate(sku, currentStock);
            } catch (Exception e) {
                log.warn("E-commerce stock sync failed for sku={} on {}",
                        sku, integration.getClass().getSimpleName(), e);
            }
        }
    }
}
