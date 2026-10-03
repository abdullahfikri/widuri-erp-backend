package id.my.mfikriproject.widuri.erp.modules.sales.dto;

import java.math.BigDecimal;

/**
 * Internal cross-module DTO — raw revenue and cost sums over a date range for one store.
 * Consumed by the finance module through {@code SalesService#getProfitLossAggregate}.
 * Not returned by the sales API itself: per-product HPP stays out of client-facing payloads
 * (same rule as {@code ProductCostSnapshot}). Finance does publish the period total as
 * {@code ProfitLossReport.totalCost} — an aggregate, never a per-item cost.
 *
 * <p>The compact constructor normalises the {@code NULL} that a JPQL {@code SUM()} returns for
 * an empty range into {@code 0.00}, so no consumer has to null-check an aggregate.
 */
public record SalesAggregate(BigDecimal totalRevenue, BigDecimal totalCost) {

    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2);

    public SalesAggregate {
        totalRevenue = totalRevenue == null ? ZERO_MONEY : totalRevenue;
        totalCost = totalCost == null ? ZERO_MONEY : totalCost;
    }
}
