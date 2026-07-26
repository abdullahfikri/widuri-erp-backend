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
     * Query params: {@code from} (required), {@code to} (optional) — ISO dates, e.g.
     * 2026-05-01, both inclusive.
     *
     * <p>Omitting {@code to} ends the report at today in the store's reporting zone.
     * The zone is only known to the service, so the {@code null} is passed straight
     * through rather than defaulted here. The resolved dates are echoed back in the
     * response, because a request without {@code to} yields a different report each day.
     */
    @GetMapping(value = "/profit-loss", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.OK)
    public ProfitLossReport getProfitLoss(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return financeReportService.getProfitLoss(from, to);
    }
}
