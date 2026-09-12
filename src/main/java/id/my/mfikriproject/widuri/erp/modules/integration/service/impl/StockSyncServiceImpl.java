package id.my.mfikriproject.widuri.erp.modules.integration.service.impl;

import id.my.mfikriproject.widuri.erp.modules.integration.EcommerceIntegration;
import id.my.mfikriproject.widuri.erp.modules.integration.service.StockSyncService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Best-effort stock sync. A failing adapter is logged and skipped so one broken
 * marketplace never rolls back the cashier's transaction.
 */
@Slf4j
@Service
public class StockSyncServiceImpl implements StockSyncService {

    private final List<EcommerceIntegration> integrations;

    public StockSyncServiceImpl(List<EcommerceIntegration> integrations) {
        this.integrations = integrations;
    }

    @Override
    public void pushStockUpdate(String sku, int currentStock) {
        for (EcommerceIntegration integration : integrations) {
            try {
                integration.pushStockUpdate(sku, currentStock);
            } catch (Exception e) {
                log.warn("E-commerce stock sync failed for sku={} on {}: {}",
                        sku, integration.getClass().getSimpleName(), e.getMessage());
            }
        }
    }
}
