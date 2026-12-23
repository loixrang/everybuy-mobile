package com.everybuy.mobile.ui.stock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.everybuy.mobile.core.search.DebouncedFuzzySearch
import com.everybuy.mobile.data.ProductDto
import com.everybuy.mobile.data.StockMovementDto
import com.everybuy.mobile.data.StockRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface StockMovementsState {
    data object Loading : StockMovementsState
    data class Ready(
        val movements: List<StockMovementDto>,
        val products: List<ProductDto>,
        val page: Int,
        val total: Int,
        val query: String = "",
        val type: String = "ALL",
        val productId: String = "ALL",
        val searchResults: List<StockMovementDto> = movements,
        val searching: Boolean = false,
        val loadingMore: Boolean = false,
        val moreError: String? = null,
        /** True when the list is a full product ledger (no further pages). */
        val productScoped: Boolean = false,
    ) : StockMovementsState
    data object SessionExpired : StockMovementsState
    data class Failed(val message: String) : StockMovementsState
}

@HiltViewModel
class StockMovementsViewModel @Inject constructor(
    private val repository: StockRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<StockMovementsState>(StockMovementsState.Loading)
    val state = _state.asStateFlow()
    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()
    private val fuzzySearch = DebouncedFuzzySearch<StockMovementDto>(viewModelScope)

    private var query = ""
    private var type = "ALL"
    private var productId = "ALL"
    private var productsCache: List<ProductDto> = emptyList()
    private var bootstrapped = false

    fun bootstrap(initialProductId: String?) {
        if (!bootstrapped && !initialProductId.isNullOrBlank()) productId = initialProductId
        bootstrapped = true
        refresh()
    }

    fun refresh() = viewModelScope.launch {
        fuzzySearch.cancel()
        if (_state.value is StockMovementsState.Ready) _refreshing.value = true else _state.value = StockMovementsState.Loading
        try {
            val scoped = productId != "ALL" && productId.isNotBlank()
            data class Loaded(
                val movements: List<StockMovementDto>,
                val page: Int,
                val total: Int,
                val products: List<ProductDto>,
            )
            val loaded = coroutineScope {
                val productsDeferred = async {
                    try {
                        repository.products()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        productsCache
                    }
                }
                if (scoped) {
                    val ledger = async { repository.movementsForProduct(productId) }
                    val list = ledger.await()
                    Loaded(list, 1, list.size, productsDeferred.await())
                } else {
                    val pageDeferred = async { repository.movements(1) }
                    val page = pageDeferred.await()
                    Loaded(page.data, page.page, page.total, productsDeferred.await())
                }
            }
            productsCache = loaded.products
            val ready = StockMovementsState.Ready(
                movements = loaded.movements,
                products = loaded.products,
                page = loaded.page,
                total = loaded.total,
                query = query,
                type = type,
                productId = productId,
                searching = query.isNotBlank(),
                productScoped = scoped,
            )
            _state.value = ready
            publishVisible(ready)
        } catch (e: CancellationException) {
            throw e
        } catch (e: retrofit2.HttpException) {
            _state.value = if (e.code() == 401) {
                StockMovementsState.SessionExpired
            } else {
                StockMovementsState.Failed("Stock movements could not be loaded (${e.code()}).")
            }
        } catch (e: java.io.IOException) {
            _state.value = StockMovementsState.Failed("Couldn’t connect. Check your internet and retry.")
        } catch (_: Exception) {
            _state.value = StockMovementsState.Failed("Stock movements could not be loaded. Try again.")
        } finally {
            _refreshing.value = false
        }
    }

    fun loadMore() = viewModelScope.launch {
        val current = _state.value as? StockMovementsState.Ready ?: return@launch
        if (current.productScoped || current.loadingMore || current.movements.size >= current.total) return@launch
        _state.value = current.copy(loadingMore = true, moreError = null)
        try {
            val next = repository.movements(current.page + 1)
            val merged = current.movements + next.data
            val updated = current.copy(
                movements = merged,
                page = next.page,
                total = next.total,
                loadingMore = false,
                searching = current.query.isNotBlank(),
            )
            _state.value = updated
            publishVisible(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: retrofit2.HttpException) {
            if (e.code() == 401) {
                _state.value = StockMovementsState.SessionExpired
            } else {
                _state.value = current.copy(
                    loadingMore = false,
                    moreError = "More movements could not be loaded (${e.code()}).",
                )
            }
        } catch (e: java.io.IOException) {
            _state.value = current.copy(loadingMore = false, moreError = "Couldn’t connect to load more movements.")
        } catch (_: Exception) {
            _state.value = current.copy(loadingMore = false, moreError = "More movements could not be loaded.")
        }
    }

    fun setQuery(value: String) {
        query = value
        val current = _state.value as? StockMovementsState.Ready ?: return
        val updated = current.copy(query = value, searching = value.isNotBlank())
        _state.value = updated
        publishVisible(updated)
    }

    fun setType(value: String) {
        if (type == value) return
        type = value
        val current = _state.value as? StockMovementsState.Ready ?: return
        val updated = current.copy(type = value)
        _state.value = updated
        publishVisible(updated)
    }

    fun setProductId(value: String) {
        val normalized = value.ifBlank { "ALL" }
        if (productId == normalized) return
        productId = normalized
        refresh()
    }

    private fun publishVisible(current: StockMovementsState.Ready) {
        val typed = if (current.type == "ALL") {
            current.movements
        } else {
            current.movements.filter { it.type == current.type }
        }
        val products = current.products.associateBy { it.id }
        fuzzySearch.search(
            items = typed,
            query = current.query,
            searchableText = { movement ->
                val product = products[movement.productId]
                listOf(
                    product?.name.orEmpty(),
                    product?.size.orEmpty(),
                    product?.packName.orEmpty(),
                    movement.type,
                    movement.note.orEmpty(),
                    movement.requestId.orEmpty(),
                    movement.saleItemId.orEmpty(),
                ).joinToString(" ")
            },
        ) { results ->
            val latest = _state.value as? StockMovementsState.Ready ?: return@search
            if (
                latest.movements === current.movements &&
                latest.query == current.query &&
                latest.type == current.type
            ) {
                _state.value = latest.copy(searchResults = results, searching = false)
            }
        }
    }
}
