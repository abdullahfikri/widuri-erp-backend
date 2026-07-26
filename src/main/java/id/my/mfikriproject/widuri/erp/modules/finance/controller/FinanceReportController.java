package id.my.mfikriproject.widuri.erp.modules.finance.controller;

import id.my.mfikriproject.widuri.erp.modules.finance.dto.ProfitLossReport;
import id.my.mfikriproject.widuri.erp.modules.finance.service.FinanceReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("${app.api-path-prefix}finance/reports")
public class FinanceReportController {

    private final FinanceReportService financeReportService;

    public FinanceReportController(FinanceReportService financeReportService) {
        this.financeReportService = financeReportService;
    }

    /**
     * Gross profit/loss for the current store.
     * Query params: {@code from}, {@code to} (ISO date, e.g. 2026-05-01), both inclusive.
     */
    @GetMapping(value = "/profit-loss", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.OK)
    public ProfitLossReport getProfitLoss(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return financeReportService.getProfitLoss(from, to);
    }
}
