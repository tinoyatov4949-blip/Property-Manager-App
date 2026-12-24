package dev.samandar.propertymanager.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey




@Entity(
    tableName = "contracts",
    foreignKeys = [
        ForeignKey(entity = HouseEntity::class, parentColumns = ["id"], childColumns = ["houseId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = RoomEntity::class, parentColumns = ["id"], childColumns = ["roomId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = TenantEntity::class, parentColumns = ["id"], childColumns = ["tenantId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("houseId"), Index("roomId"), Index("tenantId")]
)
data class ContractEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val houseId: Int, // Bog'lanish
    val roomId: Int?,
    val tariffId: Int,
    val tenantId: Int,
    val checkInDate: Long,
    val endDate: Long?,
    val status: String,
    val agreedPrice: Double,

    // Propiska maydonlari
    val isRegistered: Int = 0, // 0 = false, 1 = true
    val regStartDate: Long? = null,
    val regEndDate: Long? = null,

    // Rejalashtirilgan narx: tarif narxi o'zgarganda amaldagi shartnoma narxi
    // keyingi oyning 1-sanasidan (nextPriceFrom) shu narxga o'tadi.
    val nextPrice: Double? = null,
    val nextPriceFrom: Long? = null,

    // Narx o'zgargandan keyin umumiy qarzni to'g'ri hisoblash uchun tuzatish:
    // kutilgan summa = agreedPrice × oylar soni + priceAdjustment.
    // Har safar narx o'zgarganda (eski − yangi) × (o'sha paytgacha o'tgan oylar) qo'shiladi.
    @androidx.room.ColumnInfo(defaultValue = "0")
    val priceAdjustment: Double = 0.0,

    // Narxlar tarixi: "kuchgaKirganSana:eskiNarx;..." — o'tgan oylar o'z narxida qoladi
    @androidx.room.ColumnInfo(defaultValue = "''")
    val priceHistory: String = ""
)