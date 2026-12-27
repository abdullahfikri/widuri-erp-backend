package id.my.mfikriproject.widuri.erp.modules.inventory.dto;

import jakarta.validation.constraints.*;

public record StockAdjustRequest(
        @NotNull @Min(1) @Max(1_000_000) Integer quantity,
        @NotBlank @Size(max = 500) String reason
) {}