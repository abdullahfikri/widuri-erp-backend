package id.my.mfikriproject.widuri.erp.modules.finance.service.impl;

import id.my.mfikriproject.widuri.erp.core.exception.BusinessRuleException;
import id.my.mfikriproject.widuri.erp.modules.finance.dto.ProfitLossReport;
import id.my.mfikriproject.widuri.erp.modules.finance.service.FinanceReportService;
import id.my.mfikriproject.widuri.erp.modules.sales.dto.SalesAggregate;
import id.my.mfikriproject.widuri.erp.modules.sales.service.SalesService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * Builds the profit/loss report from sales aggregates.
 *
 * <p>Module boundary: this class never queries {@code t_sales_detail}. It goes through
 * {@link SalesService#getProfitLossAggregate}, which resolves {@code storeId} from
 * {@code StoreContext} on its own side — so no store identifier crosses the boundary.
 */
@Service
public class FinanceReportServiceImpl implements FinanceReportService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int MARGIN_SCALE = 2;

    private final SalesService salesService;
    private final ZoneId reportZone;

    public FinanceReportServiceImpl(
            SalesService salesService,
            @Value("${app.report-zone:Asia/Jakarta}") String reportZone) {
        this.salesService = salesService;
        this.reportZone = ZoneId.of(reportZone);
    }

    @Override
    public ProfitLossReport getProfitLoss(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new BusinessRuleException("Report start date must not be after the end date");
        }

        // Half-open instant range in the store's reporting zone, so day boundaries do not
        // depend on the server clock. `to` is inclusive for the caller, hence plusDays(1).
        OffsetDateTime fromInstant = from.atStartOfDay(reportZone).toOffsetDateTime();
        OffsetDateTime toInstant = to.plusDays(1).atStartOfDay(reportZone).toOffsetDateTime();

        SalesAggregate aggregate = salesService.getProfitLossAggregate(fromInstant, toInstant);

        BigDecimal totalRevenue = aggregate.totalRevenue();
        BigDecimal grossProfit = totalRevenue.subtract(aggregate.totalCost());

        // Multiply before dividing: dividing first would truncate at MARGIN_SCALE and lose precision.
        BigDecimal grossMarginPercent = totalRevenue.signum() == 0
                ? null
                : grossProfit.multiply(HUNDRED)
                        .divide(totalRevenue, MARGIN_SCALE, RoundingMode.HALF_UP);

        return new ProfitLossReport(from, to, totalRevenue, aggregate.totalCost(),
                grossProfit, grossMarginPercent);
    }
}
