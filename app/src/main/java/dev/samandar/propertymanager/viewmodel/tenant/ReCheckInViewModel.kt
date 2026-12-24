package dev.samandar.propertymanager.viewmodel.tenant

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.samandar.propertymanager.R
import dev.samandar.propertymanager.domain.model.ContractDomain
import dev.samandar.propertymanager.domain.model.ContractStatus
import dev.samandar.propertymanager.domain.model.RoomDomain
import dev.samandar.propertymanager.domain.model.totalCapacity
import dev.samandar.propertymanager.domain.model.totalOccupied
import dev.samandar.propertymanager.domain.repository.ContractRepository
import dev.samandar.propertymanager.domain.repository.RoomRepository
import dev.samandar.propertymanager.domain.repository.TenantRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReCheckInUiState(
    val tenantName: String = "",
    /** Faqat bo'sh joyi bor xonalar. */
    val rooms: List<RoomDomain> = emptyList(),
    val hasActiveContract: Boolean = false,
    val selectedRoomId: Int? = null,
    val selectedTariffId: Int? = null,
    val checkInDate: Long = System.currentTimeMillis(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
) {
    val canConfirm: Boolean
        get() = !isLoading && !isSaving && !hasActiveContract &&
                selectedRoomId != null && selectedTariffId != null
}

sealed class ReCheckInEvent {
    data object Done : ReCheckInEvent()
    data class Error(val message: String) : ReCheckInEvent()
}

/**
 * Eski ijarachini YANGI shartnoma bilan qayta joylash.
 *
 * Qoidalar:
 *  - Ijarachi (tenant) qayta yaratilmaydi — shu bir xil tenantId ishlatiladi, shuning
 *    uchun bir odamning barcha shartnomalari bitta tarixda qoladi.
 *  - Faqat YANGI shartnoma qo'shiladi (id = 0 → yangi qator). Eski shartnomalar
 *    (status, sanalar, to'lovlar) hech qachon o'zgartirilmaydi.
 *  - Ijarachining allaqachon ACTIVE shartnomasi bo'lsa — joylashtirilmaydi.
 */
@HiltViewModel
class ReCheckInViewModel @Inject constructor(
    private val tenantRepository: TenantRepository,
    private val contractRepository: ContractRepository,
    private val roomRepository: RoomRepository,
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val houseId: Int = savedStateHandle.get<Int>("houseId") ?: 0
    private val tenantId: Int = savedStateHandle.get<Int>("tenantId") ?: 0

    private val _uiState = MutableStateFlow(ReCheckInUiState())
    val uiState: StateFlow<ReCheckInUiState> = _uiState.asStateFlow()

    private val _uiEvent = Channel<ReCheckInEvent>()
    val uiEvent = _uiEvent.receiveAsFlow()

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            runCatching {
                val tenant = tenantRepository.getTenantById(tenantId, houseId)
                    ?: error(context.getString(R.string.error_tenant_not_found))
                val contracts = contractRepository.getContractsByTenantId(tenantId, houseId)
                val rooms = roomRepository.getAllRooms(houseId).first()
                    .filter { room ->
                        room.totalOccupied < room.totalCapacity && room.tariffs.any { !it.isFull }
                    }
                    .sortedBy { it.number }

                _uiState.update {
                    it.copy(
                        tenantName = tenant.fullName,
                        rooms = rooms,
                        hasActiveContract = contracts.any { c -> c.status == ContractStatus.ACTIVE },
                        isLoading = false,
                    )
                }
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) }
            }
        }
    }

    fun selectRoom(roomId: Int) {
        val room = _uiState.value.rooms.find { it.id == roomId } ?: return
        val freeTariffs = room.tariffs.filter { !it.isFull }
        _uiState.update {
            it.copy(
                selectedRoomId = roomId,
                // Bitta tarif bo'lsa — avtomatik tanlanadi
                selectedTariffId = freeTariffs.singleOrNull()?.id,
            )
        }
    }

    fun selectTariff(tariffId: Int) {
        _uiState.update { it.copy(selectedTariffId = tariffId) }
    }

    fun setCheckInDate(millis: Long) {
        _uiState.update { it.copy(checkInDate = millis) }
    }

    fun confirm() {
        val state = _uiState.value
        val roomId = state.selectedRoomId
        val tariffId = state.selectedTariffId
        if (state.isSaving) return
        if (roomId == null || tariffId == null) {
            viewModelScope.launch {
                _uiEvent.send(ReCheckInEvent.Error(context.getString(R.string.recheckin_error_pick)))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }

            runCatching {
                // Ma'lumot eskirgan bo'lishi mumkin — saqlashdan oldin bazadan qayta tekshiramiz.
                val existing = contractRepository.getContractsByTenantId(tenantId, houseId)
                if (existing.any { it.status == ContractStatus.ACTIVE }) {
                    error(context.getString(R.string.recheckin_error_active))
                }

                val room = roomRepository.getRoomById(roomId, houseId)
                    ?: error(context.getString(R.string.recheckin_error_pick))
                val tariff = room.tariffs.find { it.id == tariffId }
                    ?: error(context.getString(R.string.recheckin_error_pick))
                if (room.totalOccupied >= room.totalCapacity || tariff.isFull) {
                    error(context.getString(R.string.recheckin_error_full))
                }

                // id = 0 → bazada yangi qator; mavjud shartnomalar o'zgarmaydi.
                contractRepository.addContract(
                    ContractDomain(
                        tenantId = tenantId,
                        roomId = roomId,
                        tariffId = tariffId,
                        checkInDate = state.checkInDate,
                        endDate = null,
                        agreedPrice = tariff.price,
                        status = ContractStatus.ACTIVE,
                        houseId = houseId,
                    )
                )
            }.onSuccess {
                _uiEvent.send(ReCheckInEvent.Done)
            }.onFailure { e ->
                _uiEvent.send(
                    ReCheckInEvent.Error(e.localizedMessage ?: context.getString(R.string.error_unknown))
                )
            }

            _uiState.update { it.copy(isSaving = false) }
        }
    }
}
