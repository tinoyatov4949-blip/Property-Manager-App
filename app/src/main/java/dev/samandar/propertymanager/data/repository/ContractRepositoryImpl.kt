package dev.samandar.propertymanager.data.repository

import dev.samandar.propertymanager.data.local.dao.ContractDao
import dev.samandar.propertymanager.data.local.dao.PaymentDao
import dev.samandar.propertymanager.data.local.model.TenantRegistrationJoin
import dev.samandar.propertymanager.data.mapper.toEntity
import dev.samandar.propertymanager.domain.model.ContractDomain
import dev.samandar.propertymanager.domain.model.ContractStatus
import dev.samandar.propertymanager.domain.model.ContractWithDetails
import dev.samandar.propertymanager.domain.model.TenantWithRegistration
import dev.samandar.propertymanager.domain.repository.ContractRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton
import dev.samandar.propertymanager.data.mapper.toDomain


@Singleton
class ContractRepositoryImpl @Inject constructor(
    private val dao: ContractDao,
    private val paymentDao: PaymentDao, // Agar keyinchalik kassa amallari bog'lansa tayyor turadi
) : ContractRepository {

    override fun getActiveContracts(houseId: Int): Flow<List<ContractWithDetails>> {
        return dao.getActiveContracts(houseId).map { list ->
            list.map { joinResult ->
                ContractWithDetails(
                    contract = joinResult.contract.toDomain(),
                    roomNumber = joinResult.roomNumber,
                    tenantName = joinResult.tenantName,
                    photoPath = joinResult.tenantPhotoPath
                )
            }
        }
    }

    override fun getAllContracts(houseId: Int): Flow<List<ContractWithDetails>> {
        return dao.getAllContracts(houseId).map { list ->
            list.map { joinResult ->
                ContractWithDetails(
                    contract = joinResult.contract.toDomain(),
                    roomNumber = joinResult.roomNumber,
                    tenantName = joinResult.tenantName,
                    photoPath = joinResult.tenantPhotoPath
                )
            }
        }
    }

    override suspend fun scheduleNextPriceForTariff(
        tariffId: Int, houseId: Int, price: Double, now: Long
    ) {
        dao.getActiveContractsByTariff(tariffId, houseId).forEach { contract ->
            if (contract.agreedPrice == price) {
                // Narx joriy narxga teng — oldingi reja bekor qilinadi
                dao.setNextPrice(contract.id, null, null)
            } else {
                dao.setNextPrice(contract.id, price, nextPaymentDate(contract.checkInDate, now))
            }
        }
    }

    /**
     * Keyingi to'lov sanasi: ijarachi joylashgan kunning keyingi oylardagi sanasi
     * (masalan, 5-kuni joylashgan bo'lsa — har oyning 5-si; 31-kuni bo'lsa va oyda 31 kun
     * bo'lmasa — oyning oxirgi kuni). Hozirdan KEYINGI birinchi shunday sana qaytariladi,
     * shuning uchun bugungi to'lov hali eski narxda bo'ladi.
     */
    private fun nextPaymentDate(checkInDate: Long, now: Long): Long {
        val day = java.util.Calendar.getInstance()
            .apply { timeInMillis = checkInDate }
            .get(java.util.Calendar.DAY_OF_MONTH)
        var monthsAhead = 1
        while (true) {
            val candidate = java.util.Calendar.getInstance().apply {
                timeInMillis = checkInDate
                set(java.util.Calendar.DAY_OF_MONTH, 1)
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
                add(java.util.Calendar.MONTH, monthsAhead)
                set(
                    java.util.Calendar.DAY_OF_MONTH,
                    minOf(day, getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
                )
            }.timeInMillis
            if (candidate > now) return candidate
            monthsAhead++
        }
    }

    override suspend fun applyDueNextPrices(now: Long): Int {
        val due = dao.getContractsWithDueNextPrice(now)
        due.forEach { contract ->
            val newPrice = contract.nextPrice ?: return@forEach
            val effective = contract.nextPriceFrom ?: return@forEach
            // Narx o'zgarguncha eski narxda hisoblangan oylar soni (to'lov kuni bo'yicha)
            val monthsAtOldPrice = monthsBetween(contract.checkInDate, effective)
            val adjustment = contract.priceAdjustment +
                    (contract.agreedPrice - newPrice) * monthsAtOldPrice
            val entry = "$effective:${contract.agreedPrice}"
            val history = if (contract.priceHistory.isEmpty()) entry else "${contract.priceHistory};$entry"
            dao.applyNextPrice(contract.id, newPrice, adjustment, history)
        }
        return due.size
    }

    private fun monthsBetween(startMillis: Long, endMillis: Long): Int {
        val start = java.util.Calendar.getInstance().apply { timeInMillis = startMillis }
        val end = java.util.Calendar.getInstance().apply { timeInMillis = endMillis }
        val diff = (end.get(java.util.Calendar.YEAR) - start.get(java.util.Calendar.YEAR)) * 12 +
                (end.get(java.util.Calendar.MONTH) - start.get(java.util.Calendar.MONTH))
        return diff.coerceAtLeast(0)
    }

    override fun getContractHistory(houseId: Int): Flow<List<ContractWithDetails>> {
        return dao.getContractHistory(houseId).map { list ->
            list.map { joinResult ->
                ContractWithDetails(
                    contract = joinResult.contract.toDomain(),
                    roomNumber = joinResult.roomNumber,
                    tenantName = joinResult.tenantName,
                    photoPath = joinResult.tenantPhotoPath
                )
            }
        }
    }

    override suspend fun getActiveContractCountForRoom(roomId: Int, houseId: Int): Int {
        return dao.getActiveContractCountForRoom(roomId, houseId)
    }

    override fun getContractsWithPayments(houseId: Int): Flow<List<ContractDomain>> {
        return dao.getContractsWithPayments(houseId).map { list ->
            list.map { contractWithPayments ->
                contractWithPayments.toDomain()
            }
        }
    }

    override fun getContractsActiveInRange(
        monthStart: Long,
        monthEnd: Long,
        houseId: Int,
    ): Flow<List<ContractWithDetails>> {
        return dao.getContractsActiveInRange(monthStart, monthEnd, houseId).map { list ->
            list.map { joinResult ->
                ContractWithDetails(
                    contract = joinResult.contract.toDomain(),
                    roomNumber = joinResult.roomNumber,
                    tenantName = joinResult.tenantName,
                    photoPath = joinResult.tenantPhotoPath
                )
            }
        }
    }

    override suspend fun getContractCountForRoomInRange(
        roomId: Int,
        monthStart: Long,
        monthEnd: Long,
        houseId: Int,
    ): Int = dao.getContractCountForRoomInRange(roomId, monthStart, monthEnd, houseId)

    override suspend fun getRoomNumberByContractId(contractId: Int, houseId: Int): String? =
        dao.getRoomNumberByContractId(contractId, houseId)

    override suspend fun getContractById(id: Int, houseId: Int): ContractDomain? =
        dao.getContractById(id, houseId)?.toDomain()

    override suspend fun addContract(contract: ContractDomain): Long =
        dao.insertContract(contract.toEntity())

    override suspend fun updateContractStatus(
        contractId: Int,
        newStatus: ContractStatus,
        endDate: Long?,
        houseId: Int,
    ) {
        if (endDate != null) {
            dao.updateStatusAndEndDate(contractId, newStatus.name, endDate, houseId)
        } else {
            dao.updateStatus(contractId, newStatus.name, houseId)
        }
    }

    override suspend fun deleteContract(id: Int, houseId: Int) =
        dao.deleteContractById(id, houseId)

    override suspend fun getContractsByTenantId(tenantId: Int, houseId: Int): List<ContractDomain> {
        return dao.getContractsByTenantId(tenantId, houseId).map { it.toDomain() }
    }

    override suspend fun updateContract(contract: ContractDomain) {
        dao.updateContract(contract.toEntity())
    }

    override suspend fun deleteRoomId(roomId: Int, houseId: Int) {
        dao.deleteRoomById(roomId, houseId)
    }

    override suspend fun getContractCountForTariffInRange(
        tariffId: Int,
        monthStart: Long,
        monthEnd: Long,
        houseId: Int,
    ): Int = dao.getContractCountForTariffInRange(tariffId, monthStart, monthEnd, houseId)








    override fun getUnregisteredContracts(): Flow<List<ContractDomain>> {
        return dao.getUnregisteredContracts().map { list ->
            list.map { it.toDomain() }
        }
    }

    override fun getActiveRegistrationContracts(now: Long): Flow<List<ContractDomain>> {
        return dao.getActiveRegistrationContracts(now).map { list ->
            list.map { it.toDomain() }
        }
    }

    override fun getExpiredRegistrationContracts(now: Long): Flow<List<ContractDomain>> {
        return dao.getExpiredRegistrationContracts(now).map { list ->
            list.map { it.toDomain() }
        }
    }


    private fun Flow<List<TenantRegistrationJoin>>.toDomainFlow(): Flow<List<TenantWithRegistration>> {
        return this.map { list ->
            list.map { join ->
                // Extension functionni chaqirish o'rniga, mapper obyektidan foydalanish
                // yoki aniq funksiyani chaqirish:
                mapJoinToDomain(join)
            }
        }.flowOn(Dispatchers.Default)
    }

    // Xuddi shu fayl ichida yoki tashqarida yordamchi funksiya
    private fun mapJoinToDomain(join: TenantRegistrationJoin): TenantWithRegistration {
        return TenantWithRegistration(
            tenantId = join.tenantId,
            fullName = join.fullName,
            photoPath = join.photoPath,
            contractId = join.contractId,
            isRegistered = join.isRegistered == 1,
            regStartDate = join.regStartDate,
            regEndDate = join.regEndDate
        )
    }

    override fun getUnregisteredTenants(houseId: Int): Flow<List<TenantWithRegistration>> {
        return dao.getTenantsWithoutRegistration(houseId).toDomainFlow()
    }

    override fun getActiveTenants(now: Long, houseId: Int): Flow<List<TenantWithRegistration>> {
        return dao.getActiveTenants(now, houseId).toDomainFlow()
    }

    override fun getExpiredTenants(now: Long, houseId: Int): Flow<List<TenantWithRegistration>> {
        return dao.getExpiredTenants(now, houseId).toDomainFlow()
    }



    override suspend fun updateRegistration(contractId: Int, startDate: Long, endDate: Long) {
        dao.updateRegistration(contractId, startDate, endDate)
    }

    override suspend fun clearRegistration(contractId: Int) {
        dao.clearRegistration(contractId)
    }
}
