package dev.samandar.propertymanager.viewmodel.archive

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.samandar.propertymanager.domain.model.ContractStatus
import dev.samandar.propertymanager.domain.model.monthDebts
import dev.samandar.propertymanager.domain.repository.ContractRepository
import dev.samandar.propertymanager.domain.repository.PaymentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar
import javax.inject.Inject

/** Arxivdagi BITTA shartnoma (bitta ijarachining bir nechta shartnomasi bo'lsa — bir nechta qator). */
data class ArchiveItem(
    val contractId: Int,
    val tenantId: Int,
    val tenantName: String,
    val roomNumber: String,
    val checkInDate: Long,
    val endDate: Long?,
    val agreedPrice: Double,
    val debt: Double,
)

data class ArchiveUiState(
    val items: List<ArchiveItem> = emptyList(),
    /** Arxivda shartnomalari bor yillar (kamayish tartibida). */
    val years: List<Int> = emptyList(),
    /** null = barcha davr. */
    val selectedYear: Int? = null,
    /** 1..12; null = butun yil. Faqat yil tanlanganda ma'noga ega. */
    val selectedMonth: Int? = null,
    val searchQuery: String = "",
    /** Filtrsiz, arxivdagi barcha shartnomalar soni. */
    val totalArchived: Int = 0,
    val isLoading: Boolean = true,
)

/**
 * Arxiv: barcha davrdagi tugagan (FINISHED) shartnomalar.
 *
 * Oldingi ekran faqat tanlangan OYGA tegishli shartnomalarni va har bir ijarachiga
 * bittadan ko'rsatardi. Bu yerda ma'lumot bazadan to'liq tarix sifatida olinadi
 * ([ContractRepository.getContractHistory]) va faqat o'qiladi — arxivdagi hech
 * qanday shartnoma bu ekranda o'zgartirilmaydi.
 */
@HiltViewModel
class ArchiveViewModel @Inject constructor(
    contractRepository: ContractRepository,
    private val paymentRepository: PaymentRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val houseId: Int = savedStateHandle.get<Int>("houseId") ?: 0

    private val _year = MutableStateFlow<Int?>(null)
    private val _month = MutableStateFlow<Int?>(null)
    private val _query = MutableStateFlow("")

    val uiState: StateFlow<ArchiveUiState> = combine(
        contractRepository.getContractHistory(houseId),
        _year,
        _month,
        _query,
    ) { all, year, month, query ->
        val finished = all.filter { it.contract.status == ContractStatus.FINISHED }

        val years = finished
            .map { yearOf(it.contract.endDate ?: it.contract.checkInDate) }
            .distinct()
            .sortedDescending()

        val needle = query.trim().lowercase()

        val items = finished
            .filter { details ->
                val reference = details.contract.endDate ?: details.contract.checkInDate
                val inPeriod = year == null ||
                        (yearOf(reference) == year && (month == null || monthOf(reference) == month))
                val matchesQuery = needle.isEmpty() ||
                        details.tenantName.lowercase().contains(needle) ||
                        details.roomNumber.lowercase().contains(needle)
                inPeriod && matchesQuery
            }
            .sortedByDescending { it.contract.endDate ?: it.contract.checkInDate }
            .map { details ->
                ArchiveItem(
                    contractId = details.contract.id,
                    tenantId = details.contract.tenantId,
                    tenantName = details.tenantName,
                    roomNumber = details.roomNumber,
                    checkInDate = details.contract.checkInDate,
                    endDate = details.contract.endDate,
                    agreedPrice = details.contract.agreedPrice,
                    debt = monthDebts(
                        contract = details.contract,
                        payments = paymentRepository.getPaymentsByContract(details.contract.id, houseId),
                        now = System.currentTimeMillis(),
                    ).sumOf { it.debt },
                )
            }

        ArchiveUiState(
            items = items,
            years = years,
            selectedYear = year,
            selectedMonth = if (year == null) null else month,
            searchQuery = query,
            totalArchived = finished.size,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ArchiveUiState(),
    )

    /** null — barcha davr. Yil o'zgarganda oy filtri tozalanadi. */
    fun setYear(year: Int?) {
        _year.value = year
        _month.value = null
    }

    fun setMonth(month: Int?) {
        _month.value = month
    }

    fun setSearchQuery(query: String) {
        _query.value = query
    }

    private fun yearOf(millis: Long): Int =
        Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.YEAR)

    private fun monthOf(millis: Long): Int =
        Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.MONTH) + 1
}
