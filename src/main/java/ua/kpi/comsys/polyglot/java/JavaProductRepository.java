package ua.kpi.comsys.polyglot.java;

import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class JavaProductRepository {


    private final Map<Long, BigDecimal> productPrices = Map.of(
            1L, new BigDecimal("250.00"),
            2L, new BigDecimal("450.00"),
            3L, new BigDecimal("120.00"),
            4L, new BigDecimal("780.00"),
            5L, new BigDecimal("350.00")
    );

    @Nullable
    public BigDecimal findBasePrice(long productId) {

        try {
            Thread.sleep(
                    ThreadLocalRandom.current().nextInt(150, 251)
            );

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Product price request interrupted", e
            );
        }

        return productPrices.get(productId);
    }

    public String getStoreLocation() {
        return "KPI-COMSYS-MAIN";
    }
}