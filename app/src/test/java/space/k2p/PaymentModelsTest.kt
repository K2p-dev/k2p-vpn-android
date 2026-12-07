package space.k2p

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import space.k2p.data.api.model.CreatePaymentRequest
import space.k2p.data.api.model.PriceListResponse

class PaymentModelsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        encodeDefaults = true
    }

    @Test
    fun deserializesPricesWithActiveDiscountAndNewPriceFields() {
        val payload = """
            {
              "discount_percent": 0,
              "active_discount": {
                "title": "Летняя распродажа",
                "percent": 30,
                "color": "rainbow"
              },
              "tariffs": [
                {
                  "months": 1,
                  "title": "1 месяц",
                  "original_price": 200,
                  "price": 140
                }
              ]
            }
        """.trimIndent()

        val parsed = json.decodeFromString<PriceListResponse>(payload)
        assertEquals("Летняя распродажа", parsed.activeDiscount?.title)
        assertEquals(30, parsed.activeDiscount?.percent)
        assertEquals("rainbow", parsed.activeDiscount?.color)
        assertEquals(1, parsed.tariffs.size)
        assertEquals(200, parsed.tariffs[0].effectiveOriginalPrice)
        assertEquals(140, parsed.tariffs[0].effectivePrice)
    }

    @Test
    fun deserializesLegacyPricesWithoutActiveDiscount() {
        val payload = """
            {
              "discount_percent": 10,
              "tariffs": [
                {
                  "months": 3,
                  "title": "3 месяца",
                  "base_price": 500,
                  "final_price": 450
                }
              ]
            }
        """.trimIndent()

        val parsed = json.decodeFromString<PriceListResponse>(payload)
        assertNull(parsed.activeDiscount)
        assertEquals(10, parsed.discountPercent)
        assertEquals(500, parsed.tariffs[0].effectiveOriginalPrice)
        assertEquals(450, parsed.tariffs[0].effectivePrice)
    }

    @Test
    fun serializesCreatePaymentRequestWithAndroidSource() {
        val encoded = json.encodeToString(CreatePaymentRequest(months = 1))
        assertEquals("""{"months":1,"source":"android"}""", encoded)
    }
}
