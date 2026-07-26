package id.my.mfikriproject.widuri.erp.modules.sales.dto;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class SalesAggregateTest {

    @Test
    void nullSums_areNormalisedToZeroAtScale2() {
        SalesAggregate aggregate = new SalesAggregate(null, null);

        assertThat(aggregate.totalRevenue()).isEqualByComparingTo("0.00");
        assertThat(aggregate.totalRevenue().scale()).isEqualTo(2);
        assertThat(aggregate.totalCost()).isEqualByComparingTo("0.00");
        assertThat(aggregate.totalCost().scale()).isEqualTo(2);
    }

    @Test
    void onlyRevenueNull_normalisesRevenueAndKeepsCost() {
        SalesAggregate aggregate = new SalesAggregate(null, new BigDecimal("900.00"));

        assertThat(aggregate.totalRevenue()).isEqualByComparingTo("0.00");
        assertThat(aggregate.totalCost()).isEqualByComparingTo("900.00");
    }

    @Test
    void presentSums_arePreservedUnchanged() {
        SalesAggregate aggregate = new SalesAggregate(
                new BigDecimal("1500.00"), new BigDecimal("900.00"));

        assertThat(aggregate.totalRevenue()).isEqualByComparingTo("1500.00");
        assertThat(aggregate.totalCost()).isEqualByComparingTo("900.00");
    }
}
