package dev.samandar.propertymanager.ui.screens.dashboard.arxivScreen

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import dev.samandar.propertymanager.ui.screens.dashboard.components.CustomBackIcon
import dev.samandar.propertymanager.ui.screens.tenant.EmptyState
import dev.samandar.propertymanager.ui.screens.tenant.TenantSearchBar
import dev.samandar.propertymanager.viewmodel.archive.ArchiveItem
import dev.samandar.propertymanager.viewmodel.archive.ArchiveUiState
import dev.samandar.propertymanager.viewmodel.archive.ArchiveViewModel
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Arxiv: barcha davrdagi tugagan shartnomalar.
 *
 * - Yil va oy bo'yicha filtr ("Barcha davr" — hammasi).
 * - Ism yoki xona raqami bo'yicha qidiruv.
 * - Qatorni bosish — ijarachi sahifasi (u yerda shartnomalarning to'liq tarixi).
 * - "Qayta joylash" — eski ijarachini YANGI shartnoma bilan joylash
 *   (eski shartnoma o'zgarmaydi).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArxivScreen(
    viewModel: ArchiveViewModel = hiltViewModel(),
    onBackClick: () -> Unit = {},
    onTenantClick: (Int) -> Unit,
    onReCheckInClick: (Int) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                TopAppBar(
                    navigationIcon = { CustomBackIcon(onClick = onBackClick) },
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                stringResource(R.string.archive_title),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                stringResource(R.string.archive_subtitle_contracts, uiState.items.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )

                TenantSearchBar(
                    query = uiState.searchQuery,
                    onQueryChange = viewModel::setSearchQuery,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )

                PeriodFilterRow(
                    uiState = uiState,
                    onYearSelected = viewModel::setYear,
                    onMonthSelected = viewModel::setMonth,
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        when {
            uiState.isLoading -> {
                Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                }
            }

            uiState.items.isEmpty() -> {
                EmptyState(uiState.searchQuery, Modifier.padding(padding))
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .padding(padding)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.items, key = { it.contractId }) { item ->
                        ArchiveContractCard(
                            item = item,
                            onClick = { onTenantClick(item.tenantId) },
                            onReCheckIn = { onReCheckInClick(item.tenantId) },
                        )
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

// ─── Davr filtri: [Barcha davr] [Yil ▾] [Oy ▾] ────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodFilterRow(
    uiState: ArchiveUiState,
    onYearSelected: (Int?) -> Unit,
    onMonthSelected: (Int?) -> Unit,
) {
    var yearMenuOpen by remember { mutableStateOf(false) }
    var monthMenuOpen by remember { mutableStateOf(false) }
    val monthNames = remember { DateFormatSymbols.getInstance().months.take(12) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = uiState.selectedYear == null,
            onClick = { onYearSelected(null) },
            label = { Text(stringResource(R.string.archive_filter_all_periods)) },
        )

        Box {
            FilterChip(
                selected = uiState.selectedYear != null,
                onClick = { yearMenuOpen = true },
                label = {
                    Text(uiState.selectedYear?.toString() ?: stringResource(R.string.archive_filter_year))
                },
                trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
            )
            DropdownMenu(expanded = yearMenuOpen, onDismissRequest = { yearMenuOpen = false }) {
                uiState.years.forEach { year ->
                    DropdownMenuItem(
                        text = { Text(year.toString()) },
                        onClick = {
                            yearMenuOpen = false
                            onYearSelected(year)
                        },
                    )
                }
            }
        }

        if (uiState.selectedYear != null) {
            Box {
                FilterChip(
                    selected = uiState.selectedMonth != null,
                    onClick = { monthMenuOpen = true },
                    label = {
                        val selected = uiState.selectedMonth
                        Text(
                            if (selected == null) stringResource(R.string.archive_filter_all_months)
                            else monthNames[selected - 1].replaceFirstChar { it.uppercase() }
                        )
                    },
                    trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                )
                DropdownMenu(expanded = monthMenuOpen, onDismissRequest = { monthMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.archive_filter_all_months)) },
                        onClick = {
                            monthMenuOpen = false
                            onMonthSelected(null)
                        },
                    )
                    monthNames.forEachIndexed { index, name ->
                        DropdownMenuItem(
                            text = { Text(name.replaceFirstChar { it.uppercase() }) },
                            onClick = {
                                monthMenuOpen = false
                                onMonthSelected(index + 1)
                            },
                        )
                    }
                }
            }
        }
    }
}

// ─── Bitta shartnoma kartochkasi ──────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchiveContractCard(
    item: ArchiveItem,
    onClick: () -> Unit,
    onReCheckIn: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                item.tenantName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                stringResource(R.string.archive_room_label, item.roomNumber),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "${formatDate(item.checkInDate)} – ${item.endDate?.let { formatDate(it) } ?: "—"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (item.debt > 0.0) {
                Text(
                    stringResource(R.string.archive_debt, "%,.0f".format(item.debt)),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.archive_price, "%,.0f".format(item.agreedPrice)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(onClick = onReCheckIn) {
                    Text(stringResource(R.string.archive_recheckin))
                }
            }
        }
    }
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(millis))
