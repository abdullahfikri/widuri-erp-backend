package id.my.mfikriproject.widuri.erp.modules.inventory.dto;

import id.my.mfikriproject.widuri.erp.modules.inventory.entity.ProductModel;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record LowStockProductResponse(
        Long id,
        String sku,
        Long productGroupId,
        Integer stockQuantity,
        Integer minStockLevel,
        BigDecimal stockPercentage
) {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int PERCENTAGE_SCALE = 2;

    public static LowStockProductResponse from(ProductModel model) {
        Integer stockQuantity = model.getStockQuantity();
        Integer minStockLevel = model.getMinStockLevel();

        // min = 0 leaves the ratio undefined; the row only qualifies because stock is
        // also 0. A null stockQuantity is likewise unreachable here (the <= predicate
        // filters it out) and is guarded only for symmetry, not because it can occur.
        BigDecimal stockPercentage = (minStockLevel == 0 || stockQuantity == null)
                ? null
                : BigDecimal.valueOf(stockQuantity)
                        .multiply(HUNDRED)
                        .divide(BigDecimal.valueOf(minStockLevel), PERCENTAGE_SCALE, RoundingMode.HALF_UP);

        return new LowStockProductResponse(
                model.getId(),
                model.getSku(),
                model.getProductGroupModel().getId(),
                stockQuantity,
                minStockLevel,
                stockPercentage
        );
    }
}
