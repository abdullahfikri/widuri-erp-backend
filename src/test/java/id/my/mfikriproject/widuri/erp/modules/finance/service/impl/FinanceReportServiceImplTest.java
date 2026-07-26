package id.my.mfikriproject.widuri.erp.modules.finance.service.impl;

import id.my.mfikriproject.widuri.erp.core.exception.BusinessRuleException;
import id.my.mfikriproject.widuri.erp.modules.finance.dto.ProfitLossReport;
import id.my.mfikriproject.widuri.erp.modules.sales.dto.SalesAggregate;
import id.my.mfikriproject.widuri.erp.modules.sales.service.SalesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class FinanceReportServiceImplTest {

    @Mock
    private SalesService salesService;

    private FinanceReportServiceImpl service;

    private static final LocalDate FROM = LocalDate.of(2026, 5, 1);
    private static final LocalDate TO = LocalDate.of(2026, 5, 31);

    /** 2026-05-20 10:00 in Asia/Jakarta — same calendar day in UTC and in the report zone. */
    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-05-20T03:00:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        service = new FinanceReportServiceImpl(salesService, "Asia/Jakarta", FIXED_CLOCK);
    }

    @Test
    void getProfitLoss_computesGrossProfitAndMargin() {
        given(salesService.getProfitLossAggregate(any(), any())).willReturn(
                new SalesAggregate(new BigDecimal("1500.00"), new BigDecimal("900.00")));

        ProfitLossReport report = service.getProfitLoss(FROM, TO);

        assertThat(report.from()).isEqualTo(FROM);
        assertThat(report.to()).isEqualTo(TO);
        assertThat(report.totalRevenue()).isEqualByComparingTo("1500.00");
        assertThat(report.totalCost()).isEqualByComparingTo("900.00");
        assertThat(report.grossProfit()).isEqualByComparingTo("600.00");
        assertThat(report.grossMarginPercent()).isEqualByComparingTo("40.00");
    }

    @Test
    void getProfitLoss_emptyPeriod_returnsZerosAndNullMargin() {
        given(salesService.getProfitLossAggregate(any(), any()))
                .willReturn(new SalesAggregate(null, null));

        ProfitLossReport report = service.getProfitLoss(FROM, TO);

        assertThat(report.totalRevenue()).isEqualByComparingTo("0.00");
        assertThat(report.totalCost()).isEqualByComparingTo("0.00");
        assertThat(report.grossProfit()).isEqualByComparingTo("0.00");
        assertThat(report.grossMarginPercent()).isNull();
    }

    @Test
    void getProfitLoss_marginRoundsHalfUpToTwoDecimals() {
        // 100 / 300 = 33.333...% → 33.33
        given(salesService.getProfitLossAggregate(any(), any())).willReturn(
                new SalesAggregate(new BigDecimal("300.00"), new BigDecimal("200.00")));

        ProfitLossReport report = service.getProfitLoss(FROM, TO);

        assertThat(report.grossMarginPercent()).isEqualByComparingTo("33.33");
        assertThat(report.grossMarginPercent().scale()).isEqualTo(2);
    }

    @Test
    void getProfitLoss_sellingBelowCost_yieldsNegativeProfitAndMargin() {
        given(salesService.getProfitLossAggregate(any(), any())).willReturn(
                new SalesAggregate(new BigDecimal("100.00"), new BigDecimal("150.00")));

        ProfitLossReport report = service.getProfitLoss(FROM, TO);

        assertThat(report.grossProfit()).isEqualByComparingTo("-50.00");
        assertThat(report.grossMarginPercent()).isEqualByComparingTo("-50.00");
    }

    @Test
    void getProfitLoss_singleDayRange_isAccepted() {
        given(salesService.getProfitLossAggregate(any(), any())).willReturn(
                new SalesAggregate(new BigDecimal("10.00"), new BigDecimal("4.00")));

        ProfitLossReport report = service.getProfitLoss(FROM, FROM);

        assertThat(report.grossProfit()).isEqualByComparingTo("6.00");
    }

    @Test
    void getProfitLoss_fromAfterTo_throwsBusinessRuleExceptionAndSkipsQuery() {
        assertThatThrownBy(() -> service.getProfitLoss(TO, FROM))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("start date");

        verify(salesService, never()).getProfitLossAggregate(any(), any());
    }

    @Test
    void getProfitLoss_convertsDatesToHalfOpenRangeInReportZone() {
        given(salesService.getProfitLossAggregate(any(), any()))
                .willReturn(new SalesAggregate(null, null));

        service.getProfitLoss(FROM, TO);

        ArgumentCaptor<OffsetDateTime> fromCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<OffsetDateTime> toCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(salesService).getProfitLossAggregate(fromCaptor.capture(), toCaptor.capture());

        assertThat(fromCaptor.getValue())
                .isEqualTo(OffsetDateTime.parse("2026-05-01T00:00:00+07:00"));
        // to is exclusive: start of the day AFTER the requested end date
        assertThat(toCaptor.getValue())
                .isEqualTo(OffsetDateTime.parse("2026-06-01T00:00:00+07:00"));
    }

    @Test
    void getProfitLoss_nullTo_defaultsToTodayInReportZone() {
        given(salesService.getProfitLossAggregate(any(), any()))
                .willReturn(new SalesAggregate(null, null));

        ProfitLossReport report = service.getProfitLoss(FROM, null);

        assertThat(report.to()).isEqualTo(LocalDate.of(2026, 5, 20));

        ArgumentCaptor<OffsetDateTime> toCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(salesService).getProfitLossAggregate(any(), toCaptor.capture());
        // exclusive upper bound: start of the day after today, so today is fully covered
        assertThat(toCaptor.getValue())
                .isEqualTo(OffsetDateTime.parse("2026-05-21T00:00:00+07:00"));
    }

    @Test
    void getProfitLoss_nullTo_usesReportZoneDateNotUtcDate() {
        // 2026-05-31T18:00Z is still May 31 in UTC but already June 1 in Asia/Jakarta.
        // The report must follow the store's zone, otherwise a late-evening request
        // would silently drop the current day's sales.
        Clock lateEvening = Clock.fixed(Instant.parse("2026-05-31T18:00:00Z"), ZoneOffset.UTC);
        FinanceReportServiceImpl jakartaService =
                new FinanceReportServiceImpl(salesService, "Asia/Jakarta", lateEvening);
        given(salesService.getProfitLossAggregate(any(), any()))
                .willReturn(new SalesAggregate(null, null));

        ProfitLossReport report = jakartaService.getProfitLoss(FROM, null);

        assertThat(report.to()).isEqualTo(LocalDate.of(2026, 6, 1));
    }

    @Test
    void getProfitLoss_nullToWithFutureFrom_throwsBusinessRuleException() {
        assertThatThrownBy(() -> service.getProfitLoss(LocalDate.of(2026, 12, 1), null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("start date");

        verify(salesService, never()).getProfitLossAggregate(any(), any());
    }

    @Test
    void getProfitLoss_honoursConfiguredZone() {
        FinanceReportServiceImpl utcService =
                new FinanceReportServiceImpl(salesService, "UTC", FIXED_CLOCK);
        given(salesService.getProfitLossAggregate(any(), any()))
                .willReturn(new SalesAggregate(null, null));

        utcService.getProfitLoss(FROM, TO);

        ArgumentCaptor<OffsetDateTime> fromCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(salesService).getProfitLossAggregate(fromCaptor.capture(), any());

        assertThat(fromCaptor.getValue())
                .isEqualTo(OffsetDateTime.parse("2026-05-01T00:00:00Z"));
    }
}
