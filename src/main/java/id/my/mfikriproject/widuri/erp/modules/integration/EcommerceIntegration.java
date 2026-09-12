package id.my.mfikriproject.widuri.erp.modules.integration;

import id.my.mfikriproject.widuri.erp.modules.integration.dto.OrderPayload;

/**
 * Contract for syncing stock and ingesting orders from external e-commerce platforms.
 *
 * <p>Sealed so the compiler knows every valid implementation: adding a new adapter
 * requires an explicit {@code permits} entry here, which forces a deliberate decision
 * rather than allowing the interface to be implemented arbitrarily from outside the module.
 */
public sealed interface EcommerceIntegration
        permits ShopeeAdapter, TokopediaAdapter {

    void pushStockUpdate(String sku, int currentStock);

    void processIncomingOrder(OrderPayload payload);
}
