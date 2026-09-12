package id.my.mfikriproject.widuri.erp.modules.integration.dto;

/**
 * Placeholder payload for an incoming order from an e-commerce platform.
 *
 * <p>Fields are provisional — the shape is not yet driven by a real marketplace API and
 * will be finalized when {@code processIncomingOrder} gets a real implementation (Task 6.2+).
 */
public record OrderPayload(
        String orderId,
        String sku,
        Integer quantity
) {
}
