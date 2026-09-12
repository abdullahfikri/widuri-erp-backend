package id.my.mfikriproject.widuri.erp.modules.integration.dto;

/**
 * Body for the e-commerce stock-update call ({@code POST /stock-update}).
 */
public record StockUpdatePayload(
        String sku,
        int currentStock
) {
}
