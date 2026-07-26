package id.my.mfikriproject.widuri.erp.modules.finance.service;

import id.my.mfikriproject.widuri.erp.modules.finance.dto.ProfitLossReport;

import java.time.LocalDate;

public interface FinanceReportService {

    /**
     * Gross profit/loss for the current store over an inclusive date range.
     *
     * @param from inclusive start date
     * @param to   inclusive end date; when {@code null}, resolved to today in the
     *             configured reporting zone, so the report covers the current day so far
     * @throws id.my.mfikriproject.widuri.erp.core.exception.BusinessRuleException
     *         if {@code from} is after the resolved end date
     * @throws IllegalStateException if store context is not bound on this thread
     */
    ProfitLossReport getProfitLoss(LocalDate from, LocalDate to);
}
