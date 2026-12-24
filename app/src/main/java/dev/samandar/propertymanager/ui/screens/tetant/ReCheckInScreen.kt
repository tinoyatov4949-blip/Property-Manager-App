package dev.samandar.propertymanager.ui.screens.tenant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.samandar.propertymanager.R
import dev.samandar.propertymanager.domain.model.RoomDomain
import dev.samandar.propertymanager.domain.model.totalCapacity
import dev.samandar.propertymanager.domain.model.totalOccupied
import dev.samandar.propertymanager.ui.screens.addScreen.addPayment.AppDatePickerDialog
import dev.samandar.propertymanager.ui.screens.dashboard.components.CustomBackIcon
import dev.samandar.propertymanager.viewmodel.tenant.ReCheckInEvent
import dev.samandar.propertymanager.viewmodel.tenant.ReCheckInViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Eski ijarachini yangi shartnoma bilan qayta joylash.
 * Eski shartnoma o'zgarmaydi; ijarachi dublikat qilinmaydi (bir xil tenantId).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReCheckInScreen(
    viewModel: ReCheckInViewModel = hiltViewModel(),
    onBackClick: () -> Unit,
    onDone: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is ReCheckInEvent.Done -> onDone()
                is ReCheckInEvent.Error -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    if (showDatePicker) {
        AppDatePickerDialog(
            initialDate = uiState.checkInDate,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                viewModel.setCheckInDate(it)
                showDatePicker = false
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { CustomBackIcon(onClick = onBackClick) },
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            stringResource(R.string.recheckin_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (uiState.tenantName.isNotBlank()) {
                            Text(
                                uiState.tenantName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        when {
            uiState.isLoading -> {
                Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                }
            }

            uiState.errorMessage != null -> {
                Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                    Text(
                        uiState.errorMessage ?: "",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.padding(padding).fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Text(
                            stringResource(R.string.recheckin_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (uiState.hasActiveContract) {
                        item {
                            Text(
                                stringResource(R.string.recheckin_error_active),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else if (uiState.rooms.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.recheckin_no_rooms),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        item {
                            Text(
                                stringResource(R.string.recheckin_pick_room),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        items(uiState.rooms, key = { it.id }) { room ->
                            RoomChoiceCard(
                                room = room,
                                selected = room.id == uiState.selectedRoomId,
                                onClick = { viewModel.selectRoom(room.id) },
                            )
                        }

                        val selectedRoom = uiState.rooms.find { it.id == uiState.selectedRoomId }
                        if (selectedRoom != null) {
                            item {
                                Text(
                                    stringResource(R.string.recheckin_pick_tariff),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    selectedRoom.tariffs.filter { !it.isFull }.forEach { tariff ->
                                        FilterChip(
                                            selected = tariff.id == uiState.selectedTariffId,
                                            onClick = { viewModel.selectTariff(tariff.id) },
                                            label = {
                                                Text(
                                                    stringResource(
                                                        R.string.recheckin_tariff_item,
                                                        "%,.0f".format(tariff.price),
                                                        tariff.availableCount,
                                                    )
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                stringResource(R.string.recheckin_date),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        item {
                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
                                        .format(Date(uiState.checkInDate))
                                )
                            }
                        }

                        item { Spacer(Modifier.height(8.dp)) }
                        item {
                            Button(
                                onClick = viewModel::confirm,
                                enabled = uiState.canConfirm,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(R.string.recheckin_confirm))
                            }
                        }
                        item { Spacer(Modifier.height(24.dp)) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomChoiceCard(
    room: RoomDomain,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(
                    R.string.recheckin_room_item,
                    room.number,
                    room.totalCapacity - room.totalOccupied,
                ),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}
