package id.my.mfikriproject.widuri.erp.modules.sales.service.impl;

import id.my.mfikriproject.widuri.erp.core.context.StoreContext;
import id.my.mfikriproject.widuri.erp.core.entity.StoreModel;
import id.my.mfikriproject.widuri.erp.core.exception.BusinessRuleException;
import id.my.mfikriproject.widuri.erp.core.exception.EntityNotFoundException;
import id.my.mfikriproject.widuri.erp.modules.inventory.dto.ProductCostSnapshot;
import id.my.mfikriproject.widuri.erp.modules.inventory.dto.ProductResponse;
import id.my.mfikriproject.widuri.erp.modules.inventory.dto.StockAdjustRequest;
import id.my.mfikriproject.widuri.erp.modules.inventory.entity.ProductModel;
import id.my.mfikriproject.widuri.erp.modules.inventory.service.ProductService;
import id.my.mfikriproject.widuri.erp.modules.inventory.service.StockAdjustmentService;
import id.my.mfikriproject.widuri.erp.modules.integration.service.StockSyncService;
import id.my.mfikriproject.widuri.erp.modules.sales.dto.CheckoutDetailRequest;
import id.my.mfikriproject.widuri.erp.modules.sales.dto.CheckoutItemResponse;
import id.my.mfikriproject.widuri.erp.modules.sales.dto.CheckoutRequest;
import id.my.mfikriproject.widuri.erp.modules.sales.dto.CheckoutResponse;
import id.my.mfikriproject.widuri.erp.modules.sales.dto.SalesAggregate;
import id.my.mfikriproject.widuri.erp.modules.sales.dto.SalesDetailResponse;
import id.my.mfikriproject.widuri.erp.modules.sales.dto.SalesSummaryResponse;
import id.my.mfikriproject.widuri.erp.modules.sales.entity.SalesDetailModel;
import id.my.mfikriproject.widuri.erp.modules.sales.entity.SalesModel;
import id.my.mfikriproject.widuri.erp.modules.sales.repository.SalesDetailRepository;
import id.my.mfikriproject.widuri.erp.modules.sales.repository.SalesRepository;
import id.my.mfikriproject.widuri.erp.modules.sales.service.InvoiceNumberGenerator;
import id.my.mfikriproject.widuri.erp.modules.sales.service.SalesService;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

@Service
public class SalesServiceImpl implements SalesService {
    private final ProductService productService;
    private final StockAdjustmentService stockAdjustmentService;
    private final InvoiceNumberGenerator invoiceNumberGenerator;
    private final SalesRepository salesRepository;
    private final SalesDetailRepository salesDetailRepository;
    private final EntityManager entityManager;
    private final StockSyncService stockSyncService;
    private final ZoneId reportZone;
    private final Clock clock;

    public SalesServiceImpl(ProductService productService,
                            StockAdjustmentService stockAdjustmentService,
                            InvoiceNumberGenerator invoiceNumberGenerator,
                            SalesRepository salesRepository,
                            SalesDetailRepository salesDetailRepository,
                            EntityManager entityManager,
                            StockSyncService stockSyncService,
                            @Value("${app.report-zone:Asia/Jakarta}") String reportZone,
                            Clock clock) {
        this.productService = productService;
        this.stockAdjustmentService = stockAdjustmentService;
        this.invoiceNumberGenerator = invoiceNumberGenerator;
        this.salesRepository = salesRepository;
        this.salesDetailRepository = salesDetailRepository;
        this.entityManager = entityManager;
        this.stockSyncService = stockSyncService;
        this.reportZone = ZoneId.of(reportZone);
        this.clock = clock;
    }

    @Override
    @Transactional
    public CheckoutResponse checkout(CheckoutRequest request) {
        StoreContext.assertBound();

        if (request.details() == null || request.details().isEmpty()) {
            throw new BusinessRuleException("checkout requires at least one item");
        }

        Integer storeId = StoreContext.STORE_ID.get();
        // "Today" is the store's reporting day, not the JVM's: the invoice date must agree
        // with the day this sale lands on in the sales history and the finance report.
        OffsetDateTime transactionDate = OffsetDateTime.now(clock.withZone(reportZone));
        String invoiceNumber = invoiceNumberGenerator.generate(storeId, transactionDate.toLocalDate());

        BigDecimal totalAmount = BigDecimal.ZERO;
        List<PreparedDetail> preparedDetails = new ArrayList<>();
        List<CheckoutItemResponse> itemResponseList = new ArrayList<>();
        Map<String, Integer> skuToStock = new HashMap<>();

        for (CheckoutDetailRequest detailRequest : request.details()) {
            // Defense-in-depth: Bean Validation (@Min(1)) catches this at controller,
            // but guard at service level before any DB call.
            if (detailRequest.quantity() <= 0) {
                throw new BusinessRuleException(
                        "Quantity must be positive, got: " + detailRequest.quantity());
            }

            ProductCostSnapshot snapshot = productService.getCostSnapshot(detailRequest.productId());

            // Sales rule: sold price must never fall below the product's floor price.
            if (detailRequest.soldPrice().compareTo(snapshot.floorPrice()) < 0) {
                throw new BusinessRuleException("Sold price " + detailRequest.soldPrice()
                        + " is below the minimum allowed price for product " + detailRequest.productId());
            }

            // Decrease stock (adjustOut locks the product row with PESSIMISTIC_WRITE).
            ProductResponse adjusted = stockAdjustmentService.adjustOut(detailRequest.productId(),
                    new StockAdjustRequest(detailRequest.quantity(), "sold"));
            skuToStock.put(adjusted.sku(), adjusted.stockQuantity());

            BigDecimal subtotal = detailRequest.soldPrice()
                    .multiply(BigDecimal.valueOf(detailRequest.quantity()));
            totalAmount = totalAmount.add(subtotal);

            preparedDetails.add(new PreparedDetail(detailRequest, snapshot.basePrice(), subtotal));
            itemResponseList.add(new CheckoutItemResponse(
                    detailRequest.productId(),
                    detailRequest.quantity(),
                    detailRequest.soldPrice(),
                    subtotal));
        }

        SalesModel sales = salesRepository.save(SalesModel.builder()
                .storeModel(entityManager.getReference(StoreModel.class, storeId))
                .invoiceNumber(invoiceNumber)
                .totalAmount(totalAmount)
                .paymentMethod(request.paymentMethod())
                .transactionDate(transactionDate)
                .build());

        for (PreparedDetail prepared : preparedDetails) {
            CheckoutDetailRequest detailRequest = prepared.request();
            salesDetailRepository.save(SalesDetailModel.builder()
                    .salesModel(sales)
                    .productModel(entityManager.getReference(ProductModel.class, detailRequest.productId()))
                    .quantity(detailRequest.quantity())
                    .costPriceAtTime(prepared.costPrice())
                    .soldPriceAtTime(detailRequest.soldPrice())
                    .subtotal(prepared.subtotal())
                    .build());
        }

        // Best-effort e-commerce stock sync, fired after the cashier transaction commits so a
        // failed sync can neither roll back the sale nor hold the row lock during the HTTP call.
        Runnable sync = () -> skuToStock.forEach(stockSyncService::pushStockUpdate);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sync.run();
                }
            });
        } else {
            sync.run();
        }

        return CheckoutResponse.builder()
                .invoiceNumber(invoiceNumber)
                .transactionDate(transactionDate)
                .paymentMethod(request.paymentMethod())
                .totalAmount(totalAmount)
                .items(itemResponseList)
                .build();
    }

    @Override
    public Page<SalesSummaryResponse> getHistory(LocalDate from, LocalDate to, Pageable pageable) {
        StoreContext.assertBound();
        Integer storeId = StoreContext.STORE_ID.get();

        // Same day boundaries as FinanceReportServiceImpl, so a day's history adds up to that
        // day's report regardless of the server's time zone.
        OffsetDateTime fromDateTime = from.atStartOfDay(reportZone).toOffsetDateTime();
        OffsetDateTime toDateTime = to.plusDays(1).atStartOfDay(reportZone).toOffsetDateTime();

        return salesRepository.findByStoreAndDateRange(storeId, fromDateTime, toDateTime, pageable)
                .map(SalesSummaryResponse::from);
    }

    @Override
    public SalesDetailResponse getByInvoiceNumber(String invoiceNumber) {
        StoreContext.assertBound();
        Integer storeId = StoreContext.STORE_ID.get();

        return salesRepository.findByStoreModelIdAndInvoiceNumber(storeId, invoiceNumber)
                .map(SalesDetailResponse::from)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Sale not found: " + invoiceNumber));
    }

    @Override
    public SalesAggregate getProfitLossAggregate(OffsetDateTime from, OffsetDateTime to) {
        StoreContext.assertBound();
        Integer storeId = StoreContext.STORE_ID.get();

        return salesRepository.aggregateByStoreAndDateRange(storeId, from, to);
    }

    // Holds per-line data computed during validation so details are persisted only after
    // the parent SalesModel (with the final total) has an id.
    private record PreparedDetail(CheckoutDetailRequest request, BigDecimal costPrice, BigDecimal subtotal) {
    }
}
