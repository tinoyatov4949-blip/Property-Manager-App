package dev.samandar.propertymanager.domain.model

import dev.samandar.propertymanager.data.local.entity.RoomCategory


data class House(
    val id: Int,
    val name: String,
    val address: String
)


data class RoomDomain(
    val id: Int = 0,
    val houseId: Int, // Uyga bog'lash
    val number: String,
    val floor: Int,
    val category: RoomCategory,
    val tariffs: List<TariffDomain>
)
val RoomDomain.totalCapacity: Int get() = tariffs.sumOf { it.totalCapacity }
val RoomDomain.totalOccupied: Int get() = tariffs.sumOf { it.occupiedCount }
val RoomDomain.isFull: Boolean get() = totalOccupied >= totalCapacity && totalCapacity > 0
val RoomDomain.isEmpty: Boolean get() = totalOccupied == 0
val RoomDomain.minPrice: Double get() = tariffs.minOfOrNull { it.price } ?: 0.0

data class TariffDomain(
    val id: Int,
    val roomId: Int, // <-- Shu joyi yetishmayotgan edi
    val price: Double,
    val totalCapacity: Int,
    val occupiedCount: Int,
    val isParted: Boolean
) {
    // UI uchun qulay hisoblagichlar
    val availableCount: Int get() = totalCapacity - occupiedCount
    val isFull: Boolean get() = availableCount <= 0
}




data class TenantDomain(
    val id: Int = 0,
    val houseId: Int, // Uyga bog'lash
    val fullName: String,
    val phoneNumber: String,
    val documentInfo: String, // Bu yerga "AA 1234567" saqlanadi
    val birthDate: Long,
    val photoPath: String? = null,
    val telegramUsername: String? = null  // ← yangi

)

data class ContractDomain(
    val id: Int = 0,
    val houseId: Int, // Uyga bog'lash
    val roomId: Int?,
    val tariffId: Int,
    val tenantId: Int,
    val checkInDate: Long,
    val endDate: Long?,
    val status: ContractStatus,
    val agreedPrice: Double,
    val payments: List<PaymentDomain> = emptyList(),

    // Propiska maydonlari
    val isRegistered: Boolean = false,
    val regStartDate: Long? = null,
    val regEndDate: Long? = null,

    // Keyingi oydan kuchga kiradigan narx (rejalashtirilgan)
    val nextPrice: Double? = null,
    val nextPriceFrom: Long? = null,

    // Narx o'zgargandan keyingi umumiy qarz tuzatishi (ContractEntity.priceAdjustment)
    val priceAdjustment: Double = 0.0,

    // Narxlar tarixi (ContractEntity.priceHistory)
    val priceHistory: String = ""
){
    /** Berilgan oy (month: 1..12) uchun shartnoma narxi. */
    fun priceFor(year: Int, month: Int): Double {
        val target = year * 12 + month - 1
        fun monthIndex(millis: Long): Int {
            val c = java.util.Calendar.getInstance().apply { timeInMillis = millis }
            return c.get(java.util.Calendar.YEAR) * 12 + c.get(java.util.Calendar.MONTH)
        }
        val oldPrice = priceHistory.split(';')
            .filter { it.isNotBlank() }
            .map { it.substringBefore(':').toLong() to it.substringAfter(':').toDouble() }
            .sortedBy { it.first }
            .firstOrNull { monthIndex(it.first) > target }
            ?.second
        if (oldPrice != null) return oldPrice
        if (nextPrice != null && nextPriceFrom != null && target >= monthIndex(nextPriceFrom)) {
            return nextPrice
        }
        return agreedPrice
    }

    val regStatus: RegistrationStatus
        get() = when {
            !isRegistered -> RegistrationStatus.NOT_REGISTERED
            regEndDate != null && regEndDate < System.currentTimeMillis() -> RegistrationStatus.EXPIRED
            else -> RegistrationStatus.ACTIVE
        }
}
enum class RegistrationStatus {
    ACTIVE, EXPIRED, NOT_REGISTERED
}




data class PaymentDomain(
    val id: Int = 0,
    val houseId: Int, // Uyga bog'lash
    val contractId: Int,
    val amount: Double,
    val paymentDate: Long,
    val status: PaymentStatus,
    val note: String,
    val isPaid: Boolean,
    val year: Int,
    val month: Int,


    val fineAmount: Double,       // 20,000 (jarima summasi)
    val delayDays: Int,           // 2 (necha kun kechikkani)
    val totalToPay: Double,       // 720,000 (avtomatik hisoblab yoziladi)
)



enum class ContractStatus { ACTIVE, FINISHED }
enum class PaymentStatus { FULL, PARTIAL, PENDING }