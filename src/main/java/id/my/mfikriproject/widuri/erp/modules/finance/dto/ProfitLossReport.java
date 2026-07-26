package id.my.mfikriproject.widuri.erp.modules.finance.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Gross profit/loss over a closed date range for one store.
 *
 * @param from                 inclusive start date, echoed back from the request
 * @param to                   inclusive end date, echoed back from the request
 * @param totalRevenue         sum of persisted line subtotals
 * @param totalCost            sum of line HPP snapshots
 * @param grossProfit          {@code totalRevenue - totalCost}
 * @param grossMarginPercent   {@code grossProfit / totalRevenue * 100}, scale 2;
 *                             {@code null} when revenue is zero, because margin is
 *                             undefined rather than 0% for a period with no sales
 */
public record ProfitLossReport(
        LocalDate from,
        LocalDate to,
        BigDecimal totalRevenue,
        BigDecimal totalCost,
        BigDecimal grossProfit,
        BigDecimal grossMarginPercent
) {
}
