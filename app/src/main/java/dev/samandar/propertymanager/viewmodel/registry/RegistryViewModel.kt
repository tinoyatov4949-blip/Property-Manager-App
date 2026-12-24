package dev.samandar.propertymanager.viewmodel.registry

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.samandar.propertymanager.domain.model.ContractStatus
import dev.samandar.propertymanager.domain.repository.ContractRepository
import dev.samandar.propertymanager.domain.repository.TenantRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Ijarachining bitta shartnomasi (yashash tarixidagi bir qator). */
data class RegistryStay(
    val contractId: Int,
    val roomNumber: String,
    val checkInDate: Long,
    val endDate: Long?,
    val isActive: Boolean,
)

/** Reyestrdagi bitta odam: shaxsiy ma'lumotlar + butun yashash tarixi. */
data class RegistryEntry(
    val tenantId: Int,
    val fullName: String,
    val documentInfo: String,
    val phoneNumber: String,
    val birthDate: Long,
    val stays: List<RegistryStay>,
) {
    val isCurrent: Boolean get() = stays.any { it.isActive }
}

data class RegistryUiState(
    val entries: List<RegistryEntry> = emptyList(),
    val searchQuery: String = "",
    val total: Int = 0,
    val isLoading: Boolean = true,
)

/**
 * Reyestr: shu uyda HECH QACHON yashagan barcha odamlar (hozirgi va avvalgi).
 * Qidiruv: F.I.Sh., pasport (hujjat) va telefon bo'yicha. Faqat o'qish — hech narsa o'zgarmaydi.
 */
@HiltViewModel
class RegistryViewModel @Inject constructor(
    tenantRepository: TenantRepository,
    contractRepository: ContractRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val houseId: Int = savedStateHandle.get<Int>("houseId") ?: 0
    private val _query = MutableStateFlow("")

    val uiState: StateFlow<RegistryUiState> = combine(
        tenantRepository.getAllTenants(houseId),
        contractRepository.getContractHistory(houseId),
        _query,
    ) { tenants, history, query ->
        val staysByTenant = history.groupBy { it.contract.tenantId }

        val all = tenants.map { tenant ->
            RegistryEntry(
                tenantId = tenant.id,
                fullName = tenant.fullName,
                documentInfo = tenant.documentInfo,
                phoneNumber = tenant.phoneNumber,
                birthDate = tenant.birthDate,
                stays = staysByTenant[tenant.id].orEmpty()
                    .sortedByDescending { it.contract.checkInDate }
                    .map { d ->
                        RegistryStay(
                            contractId = d.contract.id,
                            roomNumber = d.roomNumber,
                            checkInDate = d.contract.checkInDate,
                            endDate = d.contract.endDate,
                            isActive = d.contract.status == ContractStatus.ACTIVE,
                        )
                    },
            )
        }.sortedBy { it.fullName.lowercase() }

        val needle = query.trim().lowercase()
        val digits = needle.filter { it.isDigit() }
        val filtered = if (needle.isEmpty()) all else all.filter { e ->
            e.fullName.lowercase().contains(needle) ||
                    e.documentInfo.lowercase().replace(" ", "").contains(needle.replace(" ", "")) ||
                    (digits.length >= 3 && e.phoneNumber.filter { it.isDigit() }.contains(digits))
        }

        RegistryUiState(
            entries = filtered,
            searchQuery = query,
            total = all.size,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RegistryUiState(),
    )

    fun setSearchQuery(query: String) {
        _query.value = query
    }
}
