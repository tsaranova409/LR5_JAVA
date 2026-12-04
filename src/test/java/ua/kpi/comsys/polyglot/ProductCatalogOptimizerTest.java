package ua.kpi.comsys.polyglot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import ua.kpi.comsys.polyglot.java.JavaProductRepository;
import ua.kpi.comsys.polyglot.java.ProductBatchQuery;
import ua.kpi.comsys.polyglot.java.PricingSummary;
import ua.kpi.comsys.polyglot.kotlin.ProductCatalogOptimizer;
import ua.kpi.comsys.polyglot.kotlin.RepositoryExtensionsKt;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(5)
class ProductCatalogOptimizerTest {


    @Test
    void returnsPriceForKnownProduct() {
        var repository = new JavaProductRepository();

        assertEquals(
                new BigDecimal("250.00"),
                repository.findBasePrice(1L)
        );
    }

    @Test
    void returnsNullForUnknownProduct() {
        var repository = new JavaProductRepository();

        assertNull(repository.findBasePrice(999L));
    }


    @Test
    void rejectsNullProductIds() {
        assertThrows(
                NullPointerException.class,
                () -> new ProductBatchQuery(null, "ALL")
        );
    }

    @Test
    void rejectsNullCategory() {
        assertThrows(
                NullPointerException.class,
                () -> new ProductBatchQuery(List.of(1L), null)
        );
    }

    @Test
    void productBatchQueryUsesImmutableList() {
        List<Long> ids = new ArrayList<>(List.of(1L, 2L));

        var query = new ProductBatchQuery(ids, "ALL");

        ids.add(3L);

        assertEquals(List.of(1L, 2L), query.productIds());

        assertThrows(
                UnsupportedOperationException.class,
                () -> query.productIds().add(4L)
        );
    }

    @Test
    void pricingSummaryUsesImmutableCategories() {
        List<String> categories =
                new ArrayList<>(List.of("ALL"));

        var summary = new PricingSummary(
                1,
                new BigDecimal("250.00"),
                categories
        );

        categories.add("OTHER");

        assertEquals(List.of("ALL"), summary.categories());

        assertThrows(
                UnsupportedOperationException.class,
                () -> summary.categories().add("NEW")
        );
    }

    @Test
    void rejectsNegativeProcessedCount() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new PricingSummary(
                        -1,
                        BigDecimal.ZERO,
                        List.of("ALL")
                )
        );
    }


    @Test
    void returnsCorrectStoreHeader() {
        var repository = new JavaProductRepository();

        assertEquals(
                "<< STORE: KPI-COMSYS-MAIN >>",
                RepositoryExtensionsKt.storeHeader(repository)
        );
    }


    @Test
    void calculatesTotalForKnownProducts() {
        var repository = new JavaProductRepository();

        try (var service = new ProductCatalogOptimizer(repository)) {

            PricingSummary result = service
                    .calculateBatchValueAsync(List.of(1L, 2L, 3L))
                    .join();

            assertEquals(3, result.processedCount());

            assertEquals(
                    new BigDecimal("820.00"),
                    result.totalCatalogValue()
            );

            assertEquals(List.of("ALL"), result.categories());
        }
    }

    @Test
    void usesDefaultPriceForUnknownProduct() {
        var repository = new JavaProductRepository();

        try (var service = new ProductCatalogOptimizer(repository)) {

            PricingSummary result = service
                    .calculateBatchValueAsync(List.of(1L, 999L))
                    .join();

            assertEquals(2, result.processedCount());

            assertEquals(
                    new BigDecimal("260.00"),
                    result.totalCatalogValue()
            );
        }
    }

    @Test
    void usesCustomDefaultPrice() {
        var repository = new JavaProductRepository();

        try (var service = new ProductCatalogOptimizer(repository)) {

            PricingSummary result = service
                    .calculateBatchValueAsync(
                            List.of(1L, 999L),
                            new BigDecimal("50.00")
                    )
                    .join();

            assertEquals(
                    new BigDecimal("300.00"),
                    result.totalCatalogValue()
            );
        }
    }

    @Test
    void handlesEmptyProductList() {
        var repository = new JavaProductRepository();

        try (var service = new ProductCatalogOptimizer(repository)) {

            PricingSummary result = service
                    .calculateBatchValueAsync(List.of())
                    .join();

            assertEquals(0, result.processedCount());
            assertEquals(BigDecimal.ZERO, result.totalCatalogValue());
        }
    }

    @Test
    void handlesAllUnknownProducts() {
        var repository = new JavaProductRepository();

        try (var service = new ProductCatalogOptimizer(repository)) {

            PricingSummary result = service
                    .calculateBatchValueAsync(
                            List.of(997L, 998L, 999L)
                    )
                    .join();

            assertEquals(3, result.processedCount());

            assertEquals(
                    new BigDecimal("30"),
                    result.totalCatalogValue()
            );
        }
    }

    @Test
    void rejectsNegativeDefaultPrice() {
        var repository = new JavaProductRepository();

        try (var service = new ProductCatalogOptimizer(repository)) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> service.calculateBatchValueAsync(
                            List.of(1L),
                            new BigDecimal("-10.00")
                    )
            );
        }
    }


    @Test
    void callsStaticFacadeWithDefaultArguments() {
        var repository = new JavaProductRepository();

        try (var service = new ProductCatalogOptimizer(repository)) {

            CompletableFuture<PricingSummary> future =
                    ProductCatalogOptimizer.calculateBatchValueAsync(
                            service,
                            List.of(1L, 999L)
                    );

            PricingSummary result = future.join();

            assertEquals(
                    new BigDecimal("260.00"),
                    result.totalCatalogValue()
            );
        }
    }

    @Test
    void callsStaticFacadeWithCustomPrice() {
        var repository = new JavaProductRepository();

        try (var service = new ProductCatalogOptimizer(repository)) {

            PricingSummary result =
                    ProductCatalogOptimizer.calculateBatchValueAsync(
                            service,
                            List.of(1L, 999L),
                            new BigDecimal("50.00")
                    ).join();

            assertEquals(
                    new BigDecimal("300.00"),
                    result.totalCatalogValue()
            );
        }
    }


    @Test
    void processesProductsConcurrentlyOnVirtualThreads() {
        CyclicBarrier barrier = new CyclicBarrier(3);

        var repository = new JavaProductRepository() {

            @Override
            public BigDecimal findBasePrice(long productId) {

                assertTrue(Thread.currentThread().isVirtual());

                try {
                    barrier.await(2, TimeUnit.SECONDS);

                } catch (Exception e) {
                    throw new IllegalStateException(
                            "Products were not processed concurrently",
                            e
                    );
                }

                return new BigDecimal("100.00");
            }
        };

        try (var service = new ProductCatalogOptimizer(repository)) {

            PricingSummary result = service
                    .calculateBatchValueAsync(List.of(1L, 2L, 3L))
                    .get(3, TimeUnit.SECONDS);

            assertEquals(3, result.processedCount());

            assertEquals(
                    new BigDecimal("300.00"),
                    result.totalCatalogValue()
            );

        } catch (Exception e) {
            fail("Parallel processing failed", e);
        }
    }
}