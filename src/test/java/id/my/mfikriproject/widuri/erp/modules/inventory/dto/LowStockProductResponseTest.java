package id.my.mfikriproject.widuri.erp.modules.inventory.dto;

import id.my.mfikriproject.widuri.erp.modules.inventory.entity.ProductGroupModel;
import id.my.mfikriproject.widuri.erp.modules.inventory.entity.ProductModel;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class LowStockProductResponseTest {

    @Test
    void from_computesPercentage_multipliesBeforeDividing_halfUpRounded() {
        ProductModel model = mock(ProductModel.class);
        ProductGroupModel group = mock(ProductGroupModel.class);
        given(model.getId()).willReturn(1L);
        given(model.getProductGroupModel()).willReturn(group);
        given(group.getId()).willReturn(10L);
        given(model.getSku()).willReturn("SKU-001");
        given(model.getStockQuantity()).willReturn(1);
        given(model.getMinStockLevel()).willReturn(3);

        LowStockProductResponse result = LowStockProductResponse.from(model);

        // 1/3 * 100 = 33.333... -> HALF_UP at scale 2
        assertThat(result.stockPercentage()).isEqualByComparingTo("33.33");
    }

    @Test
    void from_zeroStock_returnsZeroPercent() {
        ProductModel model = mock(ProductModel.class);
        ProductGroupModel group = mock(ProductGroupModel.class);
        given(model.getId()).willReturn(1L);
        given(model.getProductGroupModel()).willReturn(group);
        given(group.getId()).willReturn(10L);
        given(model.getSku()).willReturn("SKU-001");
        given(model.getStockQuantity()).willReturn(0);
        given(model.getMinStockLevel()).willReturn(5);

        LowStockProductResponse result = LowStockProductResponse.from(model);

        assertThat(result.stockPercentage()).isEqualByComparingTo("0.00");
    }

    @Test
    void from_minStockLevelZero_returnsNullPercentage() {
        ProductModel model = mock(ProductModel.class);
        ProductGroupModel group = mock(ProductGroupModel.class);
        given(model.getId()).willReturn(1L);
        given(model.getProductGroupModel()).willReturn(group);
        given(group.getId()).willReturn(10L);
        given(model.getSku()).willReturn("SKU-001");
        given(model.getStockQuantity()).willReturn(0);
        given(model.getMinStockLevel()).willReturn(0);

        LowStockProductResponse result = LowStockProductResponse.from(model);

        assertThat(result.stockPercentage()).isNull();
    }

    @Test
    void from_nullStockQuantity_returnsNullPercentage() {
        ProductModel model = mock(ProductModel.class);
        ProductGroupModel group = mock(ProductGroupModel.class);
        given(model.getId()).willReturn(1L);
        given(model.getProductGroupModel()).willReturn(group);
        given(group.getId()).willReturn(10L);
        given(model.getSku()).willReturn("SKU-001");
        given(model.getStockQuantity()).willReturn(null);
        given(model.getMinStockLevel()).willReturn(5);

        LowStockProductResponse result = LowStockProductResponse.from(model);

        assertThat(result.stockPercentage()).isNull();
    }
}
