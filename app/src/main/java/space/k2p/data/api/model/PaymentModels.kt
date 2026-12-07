package space.k2p.data.api.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ActiveDiscountDto(
    @SerialName("title") val title: String = "",
    @SerialName("percent") val percent: Int = 0,
    @SerialName("color") val color: String = "white"
)

@Serializable
data class TariffDto(
    @SerialName("months") val months: Int,
    @SerialName("title") val title: String,
    @SerialName("base_price") val basePrice: Int? = null,
    @SerialName("final_price") val finalPrice: Int? = null,
    @SerialName("original_price") val originalPrice: Int? = null,
    @SerialName("price") val price: Int? = null
) {
    val effectivePrice: Int
        get() = price ?: finalPrice ?: originalPrice ?: basePrice ?: 0

    val effectiveOriginalPrice: Int
        get() = originalPrice ?: basePrice ?: effectivePrice
}

@Serializable
data class PriceListResponse(
    @SerialName("discount_percent") val discountPercent: Int = 0,
    @SerialName("active_discount") val activeDiscount: ActiveDiscountDto? = null,
    @SerialName("tariffs") val tariffs: List<TariffDto> = emptyList()
)

@Serializable
data class CreatePaymentRequest(
    @SerialName("months") val months: Int,
    @SerialName("source") val source: String = "android"
)

@Serializable
data class CreatePaymentResponse(
    @SerialName("order_id") val orderId: String? = null,
    @SerialName("amount") val amount: Int? = null,
    @SerialName("pay_url") val payUrl: String? = null,
    @SerialName("error") val error: String? = null,
    @SerialName("code") val code: String? = null,
    @SerialName("message") val message: String? = null
)
