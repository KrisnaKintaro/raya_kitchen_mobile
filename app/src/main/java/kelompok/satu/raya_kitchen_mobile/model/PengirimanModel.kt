package kelompok.satu.raya_kitchen_mobile.model

data class PengirimanModel(
    val id: String,
    val type: String,
    val courier: String,
    val shippingService: String,
    val trackingNumber: String?,
    val courierStatus: String,
    val orderStatus: String = "siap_diantar",
    val resiFormatHint: String,
    val recipient: String,
    val recipientWhatsapp: String,
    val address: String,
    val latitude: Double?,
    val longitude: Double?,
    val deliveryDate: String,
    val deliveryTime: String,
    val paymentStatus: String,
    val remainingAmount: Int,
    val totalAmount: Int,
    val itemsCount: Int,
    val itemsSummary: String = ""
)