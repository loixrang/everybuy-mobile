package com.everybuy.mobile.data

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SalesRepositoryTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Test fun `sales page and detail decode the backend envelopes`() {
        val page = json.decodeFromString<SalesPageDto>(
            """{"data":[{"id":"s1","reference":"SL-20261117-ABC123","createdAt":"2026-11-17T10:00:00.000Z","customer":{"id":"c1","name":"Ada"},"itemsTotal":"2400.00","amountPaid":"1000.00","balance":"1400.00","status":"PARTIAL"}],"page":1,"limit":20,"total":1,"totalPages":1}""",
        )
        assertEquals(1, page.total)
        assertEquals("Ada", page.data.single().customer?.name)
        assertEquals("PARTIAL", page.data.single().status)

        val sale = json.decodeFromString<SaleDetailDto>(
            """{"id":"s1","saleNumber":"SL-20261117-ABC123","customerId":"c1","itemsTotal":"2400.00","requestId":"r1","createdBy":"u1","soldAt":"2026-11-17T10:00:00.000Z","items":[{"id":"i1","saleId":"s1","productId":"p1","productName":"Rice","unit":"Bag","quantity":1,"costPerPack":"800.0000","packsPerUnit":24,"unitPrice":"2400.00","lineTotal":"2400.00"}],"payments":[{"id":1,"saleId":"s1","amount":"1000.00","method":"transfer","paidAt":"2026-11-17T10:05:00.000Z"}]}""",
        )
        assertEquals("Bag", sale.items.single().unit)
        assertEquals("transfer", sale.payments.single().method)
        assertNull(sale.payments.single().reference)
    }

    @Test fun `create sale result decodes backend payload without stockPacks`() {
        val created = json.decodeFromString<CreateSaleResultDto>(
            """{"sale":{"id":"s1","saleNumber":"SL-0042","customerId":null,"itemsTotal":"2400.00","requestId":"r1","createdBy":"u1","soldAt":"2026-11-17T10:00:00.000Z"},"items":[{"id":"i1","saleId":"s1","productId":"p1","productName":"Rice","unit":"Pack","quantity":2,"costPerPack":"800.0000","packsPerUnit":1,"unitPrice":"1200.00","lineTotal":"2400.00"}],"payment":[{"id":7,"saleId":"s1","amount":"2400.00","method":"cash","reference":null,"recordedBy":"u1","requestId":"p-req-1","paidAt":"2026-11-17T10:00:00.000Z"}],"updatedProduct":[{"id":"p1"}],"stockMovement":[{"id":"m1","productId":"p1","type":"Sale","changePacks":-2,"supplierId":null,"saleItemId":"i1","requestId":null,"costPerPack":null,"stockTakeItemId":null,"note":null,"createdBy":"u1","createdAt":"2026-11-17T10:00:00.000Z"}],"replayed":false}""",
        )
        assertEquals("SL-0042", created.sale.saleNumber)
        assertEquals("p1", created.updatedProduct.single().id)
        assertEquals("2400.00", created.payment.single().amount)
        assertEquals(-2, created.stockMovement.single().changePacks)
        assertEquals(false, created.replayed)

        val replayed = json.decodeFromString<CreateSaleResultDto>(
            """{"sale":{"id":"s2","saleNumber":"SL-0043","customerId":"c1","itemsTotal":"1200.00","requestId":"r2","createdBy":"u1","soldAt":"2026-11-17T10:05:00.000Z"},"items":[{"id":"i2","saleId":"s2","productId":"p1","productName":"Rice","unit":"Pack","quantity":1,"costPerPack":null,"packsPerUnit":1,"unitPrice":"1200.00","lineTotal":"1200.00"}],"payment":[],"updatedProduct":[{"id":"p1"}],"stockMovement":[{"id":"m2","productId":"p1","type":"Sale","changePacks":-1,"supplierId":null,"saleItemId":"i2","requestId":null,"costPerPack":null,"stockTakeItemId":null,"note":null,"createdBy":"u1","createdAt":"2026-11-17T10:05:00.000Z"}],"replayed":true}""",
        )
        assertEquals(true, replayed.replayed)
        assertEquals(emptyList<PaymentDto>(), replayed.payment)
        assertEquals("p1", replayed.updatedProduct.single().id)
    }

    @Test fun `create sends the verified request shape`() = runTest {
        val api = FakeSalesApi()
        val repository = SalesRepository(api)

        repository.create(
            CreateSaleInput(
                requestId = "00000000-0000-0000-0000-000000000001",
                customerId = "c1",
                amountPaid = "1000.00",
                method = "transfer",
                reference = "TRX-1",
                items = listOf(
                    SaleLineInput(productId = "p1", unit = "Bag", quantity = 2, unitPrice = "24000.00"),
                    SaleLineInput(productId = "p2", unit = "Pack", quantity = 3),
                ),
            ),
        )

        val body = api.createBody!!
        assertEquals("00000000-0000-0000-0000-000000000001", body["requestId"]?.jsonPrimitive?.content)
        assertEquals("c1", body["customerId"]?.jsonPrimitive?.content)
        assertEquals("1000.00", body["amountPaid"]?.jsonPrimitive?.content)
        assertEquals("transfer", body["method"]?.jsonPrimitive?.content)
        assertEquals("TRX-1", body["reference"]?.jsonPrimitive?.content)

        val items = body["items"]!!.jsonArray
        assertEquals(2, items.size)
        assertEquals("p1", items[0].jsonObject["productId"]?.jsonPrimitive?.content)
        assertEquals("2", items[0].jsonObject["quantity"]?.jsonPrimitive?.content)
        assertEquals("24000.00", items[0].jsonObject["unitPrice"]?.jsonPrimitive?.content)
        assertEquals("p2", items[1].jsonObject["productId"]?.jsonPrimitive?.content)
        assertNull(items[1].jsonObject["unitPrice"])
    }

    @Test fun `create omits payment fields when nothing is paid`() = runTest {
        val api = FakeSalesApi()
        val repository = SalesRepository(api)

        repository.create(
            CreateSaleInput(
                requestId = "00000000-0000-0000-0000-000000000002",
                customerId = null,
                amountPaid = "0",
                method = "cash",
                reference = null,
                items = listOf(SaleLineInput(productId = "p1", unit = "Pack", quantity = 1)),
            ),
        )

        val body = api.createBody!!
        assertNull(body["customerId"])
        assertNull(body["reference"])
        assertEquals("0", body["amountPaid"]?.jsonPrimitive?.content)
    }

    @Test fun `create replays the same idempotent request after a transport failure`() = runTest {
        val api = FakeSalesApi().apply { failNextCreate = true }
        val repository = SalesRepository(api)
        val input = CreateSaleInput(
            requestId = "stable-request-id",
            customerId = null,
            amountPaid = "0",
            method = "cash",
            reference = null,
            items = listOf(SaleLineInput(productId = "p1", unit = "Pack", quantity = 1)),
        )

        val result = repository.create(input)

        assertEquals("s1", result.sale.id)
        assertEquals(2, api.createBodies.size)
        assertEquals(api.createBodies[0], api.createBodies[1])
        assertEquals("stable-request-id", api.createBodies[1]["requestId"]?.jsonPrimitive?.content)
    }

    @Test fun `list forwards filters to the query parameters`() = runTest {
        val api = FakeSalesApi()
        val repository = SalesRepository(api)

        repository.list(page = 2, from = "2026-11-01", to = "2026-11-17", query = "Ada", paymentStatus = "UNPAID")

        assertEquals(2, api.lastPage)
        assertEquals("2026-11-01", api.lastFrom)
        assertEquals("2026-11-17", api.lastTo)
        assertEquals("Ada", api.lastQuery)
        assertEquals("UNPAID", api.lastStatus)
    }

    private class FakeSalesApi : SalesApi {
        var createBody: JsonObject? = null
        val createBodies = mutableListOf<JsonObject>()
        var failNextCreate = false
        var lastPage: Int? = null
        var lastFrom: String? = null
        var lastTo: String? = null
        var lastQuery: String? = null
        var lastStatus: String? = null

        override suspend fun sales(page: Int, limit: Int, from: String?, to: String?, q: String?, paymentStatus: String?): SalesPageDto {
            lastPage = page
            lastFrom = from
            lastTo = to
            lastQuery = q
            lastStatus = paymentStatus
            return SalesPageDto()
        }

        override suspend fun summary(from: String?, to: String?) = SalesSummaryDto()

        override suspend fun sale(id: String) = SaleDetailDto(id = id)

        override suspend fun create(body: JsonObject): CreateSaleResultDto {
            createBody = body
            createBodies += body
            if (failNextCreate) {
                failNextCreate = false
                throw IOException("temporary response failure")
            }
            return CreateSaleResultDto(sale = SaleDto(id = "s1"))
        }
    }
}
