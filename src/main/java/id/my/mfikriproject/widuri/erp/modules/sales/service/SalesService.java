package id.my.mfikriproject.widuri.erp.modules.sales.service;

import id.my.mfikriproject.widuri.erp.modules.sales.dto.CheckoutRequest;
import id.my.mfikriproject.widuri.erp.modules.sales.dto.CheckoutResponse;
import id.my.mfikriproject.widuri.erp.modules.sales.dto.SalesAggregate;
import id.my.mfikriproject.widuri.erp.modules.sales.dto.SalesDetailResponse;
import id.my.mfikriproject.widuri.erp.modules.sales.dto.SalesSummaryResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public interface SalesService {
    CheckoutResponse checkout(CheckoutRequest request);

    /**
     * Paginated transaction history for the current store.
     * @param from start date inclusive
     * @param to   end date inclusive
     */
    Page<SalesSummaryResponse> getHistory(LocalDate from, LocalDate to, Pageable pageable);

    /**
     * Single transaction detail by invoice number, scoped to the current store.
     * @throws id.my.mfikriproject.widuri.erp.core.exception.EntityNotFoundException
     *         if no sale with that invoice exists for the current store
     */
    SalesDetailResponse getByInvoiceNumber(String invoiceNumber);

    /**
     * Raw revenue and cost sums for the current store over a half-open instant range.
     * Exposed for the finance module's profit/loss report — the caller owns the
     * calendar-to-instant conversion (including which zone defines a day boundary);
     * this method takes the instants as given.
     *
     * <p>{@code storeId} is deliberately not a parameter: it is read from
     * {@code StoreContext} inside the implementation, so no caller can request
     * another store's figures.
     *
     * @param from inclusive lower bound
     * @param to   exclusive upper bound
     * @throws IllegalStateException if store context is not bound on this thread
     */
    SalesAggregate getProfitLossAggregate(OffsetDateTime from, OffsetDateTime to);
}
