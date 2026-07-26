package id.my.mfikriproject.widuri.erp.modules.finance.service;

import id.my.mfikriproject.widuri.erp.modules.finance.dto.ProfitLossReport;

import java.time.LocalDate;

public interface FinanceReportService {

    /**
     * Gross profit/loss for the current store over an inclusive date range.
     *
     * @param from inclusive start date
     * @param to   inclusive end date
     * @throws id.my.mfikriproject.widuri.erp.core.exception.BusinessRuleException
     *         if {@code from} is after {@code to}
     * @throws IllegalStateException if store context is not bound on this thread
     */
    ProfitLossReport getProfitLoss(LocalDate from, LocalDate to);
}
