package ua.kpi.comsys.java;

import ua.kpi.comsys.polyglot.java.JavaProductRepository;
import ua.kpi.comsys.polyglot.java.PricingSummary;
import ua.kpi.comsys.polyglot.kotlin.ProductCatalogOptimizer;
import ua.kpi.comsys.polyglot.kotlin.RepositoryExtensionsKt;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class HybridApp {

    public static void main(String[] args) {

        System.out.println(
                "=== Java 25 - Kotlin Polyglot Interop Application ==="
        );

        var repo = new JavaProductRepository();


        String badge = RepositoryExtensionsKt.storeHeader(repo);

        System.out.println("Extension Result: " + badge);

        try (var service = new ProductCatalogOptimizer(repo)) {

            List<Long> productIds = List.of(
                    1L, 2L, 3L, 999L, 5L
            );

            long startTime = System.nanoTime();

            CompletableFuture<PricingSummary> future =
                    ProductCatalogOptimizer.calculateBatchValueAsync(
                            service, productIds
                    );

            PricingSummary result = future.join();

            long durationMs =
                    (System.nanoTime() - startTime) / 1_000_000;

            System.out.println();
            System.out.println("=== Default Price Processing ===");
            System.out.println("Product IDs: " + productIds);
            System.out.println("Default price: 10.00");
            System.out.println("Processed result: " + result);
            System.out.println("Processed products: "
                    + result.processedCount());
            System.out.println("Total catalog value: "
                    + result.totalCatalogValue());
            System.out.println("Categories: "
                    + result.categories());
            System.out.println("Processing time: "
                    + durationMs + " ms");

            CompletableFuture<PricingSummary> customFuture =
                    service.calculateBatchValueAsync(
                            productIds,
                            new BigDecimal("50.00")
                    );

            PricingSummary customResult = customFuture.join();

            System.out.println();
            System.out.println("=== Custom Price Processing ===");
            System.out.println("Default price: 50.00");
            System.out.println("Processed result: " + customResult);
            System.out.println("Total catalog value: "
                    + customResult.totalCatalogValue());

        } catch (IllegalArgumentException e) {

            System.err.println(
                    "Invalid input: " + e.getMessage()
            );
        }
    }
}