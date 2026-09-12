package id.my.mfikriproject.widuri.erp.modules.integration;

import id.my.mfikriproject.widuri.erp.modules.integration.dto.OrderPayload;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EcommerceIntegrationTest {

    @Test
    void interface_isSealed_andPermitsBothAdapters() {
        assertThat(EcommerceIntegration.class.isSealed()).isTrue();
        assertThat(EcommerceIntegration.class.getPermittedSubclasses())
                .extracting(Class::getSimpleName)
                .containsExactlyInAnyOrder("ShopeeAdapter", "TokopediaAdapter");
    }

    @Test
    void adapters_implementInterface_andStubMethodsRunWithoutThrowing() {
        assertThat(EcommerceIntegration.class).isAssignableFrom(ShopeeAdapter.class);
        assertThat(EcommerceIntegration.class).isAssignableFrom(TokopediaAdapter.class);

        List<EcommerceIntegration> adapters = List.of(new ShopeeAdapter(), new TokopediaAdapter());
        for (EcommerceIntegration adapter : adapters) {
            adapter.pushStockUpdate("SKU-001", 5);
            adapter.processIncomingOrder(new OrderPayload("ORD-1", "SKU-001", 2));
        }
    }
}
