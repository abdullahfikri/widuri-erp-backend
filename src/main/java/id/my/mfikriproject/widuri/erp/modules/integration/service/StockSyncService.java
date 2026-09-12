package id.my.mfikriproject.widuri.erp.modules.integration.service;

/**
 * Best-effort fan-out of a stock change to every registered e-commerce adapter.
 * A failure in one adapter must never propagate — the caller's transaction stays valid.
 */
public interface StockSyncService {

    void pushStockUpdate(String sku, int currentStock);
}
