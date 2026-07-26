package id.my.mfikriproject.widuri.erp.modules.finance.controller;

import id.my.mfikriproject.widuri.erp.core.config.WebMvcConfig;
import id.my.mfikriproject.widuri.erp.core.exception.BusinessRuleException;
import id.my.mfikriproject.widuri.erp.modules.finance.dto.ProfitLossReport;
import id.my.mfikriproject.widuri.erp.modules.finance.service.FinanceReportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@WebMvcTest(FinanceReportController.class)
@Import(WebMvcConfig.class)
class FinanceReportControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private FinanceReportService financeReportService;

    private static final String URL = "/api/finance/reports/profit-loss";
    private static final String STORE_ID_HEADER = "X-Store-Id";
    private static final String RANGE = "?from=2026-05-01&to=2026-05-31";

    @Test
    void getProfitLoss_validRequest_returns200WithReport() {
        given(financeReportService.getProfitLoss(any(), any())).willReturn(
                new ProfitLossReport(
                        LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 31),
                        new BigDecimal("1500.00"), new BigDecimal("900.00"),
                        new BigDecimal("600.00"), new BigDecimal("40.00")));

        MvcTestResult result = mvc.get()
                .uri(URL + RANGE)
                .header(STORE_ID_HEADER, "1")
                .exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson()
                .extractingPath("$.totalRevenue").asNumber().isEqualTo(1500.00);
        assertThat(result).bodyJson()
                .extractingPath("$.totalCost").asNumber().isEqualTo(900.00);
        assertThat(result).bodyJson()
                .extractingPath("$.grossProfit").asNumber().isEqualTo(600.00);
        assertThat(result).bodyJson()
                .extractingPath("$.grossMarginPercent").asNumber().isEqualTo(40.00);
        assertThat(result).bodyJson()
                .extractingPath("$.from").asString().isEqualTo("2026-05-01");
    }

    @Test
    void getProfitLoss_emptyPeriod_returnsNullMargin() {
        given(financeReportService.getProfitLoss(any(), any())).willReturn(
                new ProfitLossReport(
                        LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 31),
                        new BigDecimal("0.00"), new BigDecimal("0.00"),
                        new BigDecimal("0.00"), null));

        MvcTestResult result = mvc.get()
                .uri(URL + RANGE)
                .header(STORE_ID_HEADER, "1")
                .exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.grossMarginPercent").isNull();
    }

    @Test
    void getProfitLoss_bindsIsoDateParams() {
        given(financeReportService.getProfitLoss(any(), any())).willReturn(
                new ProfitLossReport(
                        LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 31),
                        new BigDecimal("0.00"), new BigDecimal("0.00"),
                        new BigDecimal("0.00"), null));

        mvc.get().uri(URL + RANGE).header(STORE_ID_HEADER, "1").exchange();

        verify(financeReportService).getProfitLoss(
                eq(LocalDate.of(2026, 5, 1)),
                eq(LocalDate.of(2026, 5, 31)));
    }

    @Test
    void getProfitLoss_omittedTo_passesNullThroughToService() {
        // The controller must not default `to` itself — only the service knows the
        // reporting zone, so resolving "today" here would use the JVM zone instead.
        given(financeReportService.getProfitLoss(any(), any())).willReturn(
                new ProfitLossReport(
                        LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 20),
                        new BigDecimal("0.00"), new BigDecimal("0.00"),
                        new BigDecimal("0.00"), null));

        MvcTestResult result = mvc.get()
                .uri(URL + "?from=2026-05-01")
                .header(STORE_ID_HEADER, "1")
                .exchange();

        assertThat(result).hasStatusOk();
        // the resolved end date is echoed back, since the request itself did not carry one
        assertThat(result).bodyJson()
                .extractingPath("$.to").asString().isEqualTo("2026-05-20");

        verify(financeReportService).getProfitLoss(eq(LocalDate.of(2026, 5, 1)), isNull());
    }

    @Test
    void getProfitLoss_missingFrom_returns400() {
        assertThat(mvc.get().uri(URL + "?to=2026-05-31").header(STORE_ID_HEADER, "1"))
                .hasStatus(400);
    }

    @Test
    void getProfitLoss_fromAfterTo_returns422() {
        given(financeReportService.getProfitLoss(any(), any()))
                .willThrow(new BusinessRuleException("Report start date must not be after the end date"));

        MvcTestResult result = mvc.get()
                .uri(URL + "?from=2026-05-31&to=2026-05-01")
                .header(STORE_ID_HEADER, "1")
                .exchange();

        assertThat(result).hasStatus(422);
        assertThat(result).bodyJson()
                .extractingPath("$.code").asString().isEqualTo("BUSINESS_RULE_VIOLATION");
    }

    @Test
    void getProfitLoss_missingStoreIdHeader_returns400() {
        assertThat(mvc.get().uri(URL + RANGE))
                .hasStatus(400)
                .bodyJson().extractingPath("$.code").asString().isEqualTo("MISSING_STORE_ID");
    }

    @Test
    void getProfitLoss_missingDateParams_returns400() {
        assertThat(mvc.get().uri(URL).header(STORE_ID_HEADER, "1"))
                .hasStatus(400);
    }
}
