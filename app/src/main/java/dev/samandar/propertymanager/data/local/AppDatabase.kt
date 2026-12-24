package dev.samandar.propertymanager.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.samandar.propertymanager.data.local.converter.Converters
import dev.samandar.propertymanager.data.local.dao.*
import dev.samandar.propertymanager.data.local.entity.*

@Database(
    entities = [
        RoomEntity::class,
        TenantEntity::class,
        ContractEntity::class,
        PaymentEntity::class,
        RoomTariffEntity::class,
        HouseEntity::class

    ],
    version = 16,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun roomDao(): RoomDao
    abstract fun tenantDao(): TenantDao
    abstract fun contractDao(): ContractDao
    abstract fun paymentDao(): PaymentDao
    abstract fun houseDao(): HouseDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val DB_NAME = "property_manager_db"

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_14_15, MIGRATION_15_16)
                .build()
        }

        /**
         * 14 -> 15: shartnomaga "keyingi oydan kuchga kiradigan narx" maydonlari qo'shildi.
         * Faqat ustun qo'shiladi — mavjud ma'lumotlar o'zgarmaydi.
         */
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE contracts ADD COLUMN nextPrice REAL")
                db.execSQL("ALTER TABLE contracts ADD COLUMN nextPriceFrom INTEGER")
                db.execSQL("ALTER TABLE contracts ADD COLUMN priceAdjustment REAL NOT NULL DEFAULT 0")
            }
        }

        /** 15 -> 16: narxlar tarixi. Faqat ustun qo'shiladi. */
        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE contracts ADD COLUMN priceHistory TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * Restore dan keyin chaqiriladi.
         * Eski instance yopiladi, yangi quriladi —
         * Room yangi fayl bilan ishlaydi.
         */
        fun rebuildAfterRestore(context: Context): AppDatabase {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
                return buildDatabase(context).also { INSTANCE = it }
            }
        }
    }
}