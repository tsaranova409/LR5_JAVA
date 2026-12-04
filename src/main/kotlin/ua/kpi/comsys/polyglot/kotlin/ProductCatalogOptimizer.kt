package ua.kpi.comsys.polyglot.kotlin

import java.math.BigDecimal
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import kotlinx.coroutines.*
import kotlinx.coroutines.future.future
import ua.kpi.comsys.polyglot.java.JavaProductRepository
import ua.kpi.comsys.polyglot.java.PricingSummary
import ua.kpi.comsys.polyglot.java.ProductBatchQuery

class ProductCatalogOptimizer(
    private val repository: JavaProductRepository
) : AutoCloseable {

    private val LoomDispatcher =
        Executors.newVirtualThreadPerTaskExecutor()
            .asCoroutineDispatcher()

    private val scope =
        CoroutineScope(SupervisorJob() + LoomDispatcher)

    suspend fun calculateBatchValue(
        query: ProductBatchQuery,
        defaultPrice: BigDecimal
    ): PricingSummary = coroutineScope {

        require(defaultPrice >= BigDecimal.ZERO) {
            "Default price must not be negative"
        }

        val prices: List<BigDecimal> = query.productIds().map { id ->
            async(LoomDispatcher) {
                repository.findBasePrice(id) ?: defaultPrice
            }
        }.awaitAll()

        val sum = prices.fold(BigDecimal.ZERO) { total, price ->
            total.add(price)
        }

        PricingSummary(
            prices.size,
            sum,
            listOf(query.categoryFilter())
        )
    }

    @JvmOverloads
    @Throws(IllegalArgumentException::class)
    fun calculateBatchValueAsync(
        productIds: List<Long>,
        defaultPrice: BigDecimal = BigDecimal.TEN
    ): CompletableFuture<PricingSummary> {

        require(defaultPrice >= BigDecimal.ZERO) {
            "Default price must not be negative"
        }

        val query = ProductBatchQuery(productIds, "ALL")

        return scope.future {
            calculateBatchValue(query, defaultPrice)
        }
    }

    companion object {

        @JvmStatic
        @JvmOverloads
        @Throws(IllegalArgumentException::class)
        fun calculateBatchValueAsync(
            service: ProductCatalogOptimizer,
            productIds: List<Long>,
            defaultPrice: BigDecimal = BigDecimal.TEN
        ): CompletableFuture<PricingSummary> {

            return service.calculateBatchValueAsync(
                productIds, defaultPrice
            )
        }
    }

    override fun close() {
        scope.cancel()
        LoomDispatcher.close()
    }
}