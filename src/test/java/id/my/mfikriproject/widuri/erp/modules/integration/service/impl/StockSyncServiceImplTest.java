package id.my.mfikriproject.widuri.erp.modules.integration.service.impl;

import id.my.mfikriproject.widuri.erp.modules.integration.ShopeeAdapter;
import id.my.mfikriproject.widuri.erp.modules.integration.TokopediaAdapter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StockSyncServiceImplTest {

    @Mock
    private ShopeeAdapter shopee;

    @Mock
    private TokopediaAdapter tokopedia;

    @Test
    void pushStockUpdate_callsAllAdapters() {
        StockSyncServiceImpl service = new StockSyncServiceImpl(List.of(shopee, tokopedia));

        service.pushStockUpdate("SKU-1", 5);

        verify(shopee).pushStockUpdate("SKU-1", 5);
        verify(tokopedia).pushStockUpdate("SKU-1", 5);
    }

    @Test
    void pushStockUpdate_oneAdapterThrows_stillCallsOthersAndDoesNotRethrow() {
        StockSyncServiceImpl service = new StockSyncServiceImpl(List.of(shopee, tokopedia));
        willThrow(new RuntimeException("boom")).given(shopee).pushStockUpdate("SKU-1", 5);

        service.pushStockUpdate("SKU-1", 5);

        verify(tokopedia).pushStockUpdate("SKU-1", 5);
    }
}
