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
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StockSyncServiceImplTest {

    @Mock
    private ShopeeAdapter shopee;

    @Mock
    private TokopediaAdapter tokopedia;

    private StockSyncServiceImpl service(boolean enabled) {
        return new StockSyncServiceImpl(List.of(shopee, tokopedia), enabled);
    }

    @Test
    void pushStockUpdate_callsAllAdapters() {
        service(true).pushStockUpdate("SKU-1", 5);

        verify(shopee).pushStockUpdate("SKU-1", 5);
        verify(tokopedia).pushStockUpdate("SKU-1", 5);
    }

    @Test
    void pushStockUpdate_oneAdapterThrows_stillCallsOthersAndDoesNotRethrow() {
        willThrow(new RuntimeException("boom")).given(shopee).pushStockUpdate("SKU-1", 5);

        service(true).pushStockUpdate("SKU-1", 5);

        verify(tokopedia).pushStockUpdate("SKU-1", 5);
    }

    @Test
    void pushStockUpdate_disabled_skipsAdaptersEntirely() {
        service(false).pushStockUpdate("SKU-1", 5);

        verifyNoInteractions(shopee, tokopedia);
    }
}
