package com.everybuy.mobile.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ProductsRepositoryTest {
    @Test fun `inventory shows active products and excludes archived rows`() = runBlocking {
        val api = object : ProductsApi {
            override suspend fun products(page: Int, limit: Int) = listOf(
                ProductDto(id = "active", name = "Rice", active = true),
                ProductDto(id = "archived", name = "Old rice", active = false),
            )
            override suspend fun product(id: String) = emptyList<ProductDto>()
            override suspend fun create(body: kotlinx.serialization.json.JsonObject) = emptyList<ProductDto>()
            override suspend fun update(id: String, body: kotlinx.serialization.json.JsonObject) = ProductDto(id = id, name = "Rice")
        }
        val catalog = object : CatalogApi {
            override suspend fun categories() = listOf(CategoryDto("c1", "Food", active = true))
            override suspend fun brands() = listOf(BrandDto("b1", "Legacy", active = false))
        }

        val inventory = ProductsRepository(api, catalog).load()

        assertEquals(listOf("active"), inventory.products.map { it.id })
        assertEquals(listOf("Food"), inventory.categories.map { it.name })
        assertEquals(emptyList<String>(), inventory.brands.map { it.name })
    }

    @Test fun `save returns the updated product from the single-object backend response`() = runBlocking {
        val api = object : ProductsApi {
            override suspend fun products(page: Int, limit: Int) = emptyList<ProductDto>()
            override suspend fun product(id: String) = emptyList<ProductDto>()
            override suspend fun create(body: kotlinx.serialization.json.JsonObject) = emptyList<ProductDto>()
            override suspend fun update(id: String, body: kotlinx.serialization.json.JsonObject) = ProductDto(id = id, name = "Rice")
        }
        val catalog = object : CatalogApi {
            override suspend fun categories() = emptyList<CategoryDto>()
            override suspend fun brands() = emptyList<BrandDto>()
        }
        val mutation = ProductMutation("Rice", "c1", "b1", "Small Pack", null, 10, null, "8000", "7000", null, null, "900", "800", null, true)

        val saved = ProductsRepository(api, catalog).save("p1", mutation)

        assertEquals("p1", saved.id)
        assertEquals("Rice", saved.name)
    }
}
