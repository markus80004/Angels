package com.escudocall.app.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.escudocall.app.domain.model.CallDirectionStatus
import com.escudocall.app.domain.model.CallFilterCounts
import com.escudocall.app.domain.model.CallRecord
import com.escudocall.app.domain.model.NumberCategory
import com.escudocall.app.ui.components.AvatarCircle
import com.escudocall.app.ui.components.CategoryBadge
import com.escudocall.app.ui.components.NumberActionSheetContent
import com.escudocall.app.ui.components.PermissionRequestCard
import com.escudocall.app.ui.components.SearchInputField
import com.escudocall.app.ui.components.formatDuration
import com.escudocall.app.ui.theme.ContactGreen
import com.escudocall.app.ui.theme.SpamRed
import com.escudocall.app.ui.theme.UnknownAmber

private enum class CallFilter(val label: String) {
    ALL("Todas"),
    SPAM("Spam"),
    BUSINESS("Empresariales"),
    CONTACT("Contactos"),
    BLOCKED("Bloqueadas")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsScreen(
    calls: List<CallRecord>,
    counts: CallFilterCounts,
    hasCallLogPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onBlockNumber: (String, String) -> Unit,
    onUnblockNumber: (String) -> Unit,
    onToggleVip: (String, String, Boolean) -> Unit,
    onChangeCategory: (String, NumberCategory, String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(CallFilter.ALL) }
    var selectedCall by remember { mutableStateOf<CallRecord?>(null) }

    val filteredCalls = remember(calls, searchQuery, selectedFilter) {
        calls.filter { call ->
            val matchesFilter = when (selectedFilter) {
                CallFilter.ALL -> true
                CallFilter.SPAM -> call.category == NumberCategory.SPAM
                CallFilter.BUSINESS -> call.category == NumberCategory.BUSINESS
                CallFilter.CONTACT -> call.category == NumberCategory.CONTACT
                CallFilter.BLOCKED -> call.status == CallDirectionStatus.BLOCKED || call.status == CallDirectionStatus.REJECTED || call.isBlockedNumber
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                call.rawNumber.lowercase().contains(q) ||
                call.displayName?.lowercase()?.contains(q) == true ||
                call.reason?.lowercase()?.contains(q) == true
            matchesFilter && matchesQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!hasCallLogPermission && calls.isEmpty()) {
            PermissionRequestCard(
                title = "Permiso de registro de llamadas",
                description = "Permite leer las llamadas entrantes para clasificarlas automáticamente en Spam, Empresariales y Contactos agendados.",
                buttonLabel = "Conceder permiso de llamadas",
                onGrantClick = onRequestPermissions
            )
        }

        SearchInputField(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Buscar llamada por número o nombre...",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(CallFilter.entries, key = { it.name }) { filter ->
                val count = when (filter) {
                    CallFilter.ALL -> counts.all
                    CallFilter.SPAM -> counts.spam
                    CallFilter.BUSINESS -> counts.business
                    CallFilter.CONTACT -> counts.contact
                    CallFilter.BLOCKED -> counts.blocked
                }
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text("${filter.label} ($count)") }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (filteredCalls.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneDisabled,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "No hay llamadas en esta categoría",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Las llamadas entrantes y bloqueadas aparecerán aquí clasificadas automáticamente.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredCalls, key = { it.id }, contentType = { "call_row" }) { call ->
                    CallItemCard(
                        call = call,
                        onClick = { selectedCall = call }
                    )
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    selectedCall?.let { call ->
        ModalBottomSheet(onDismissRequest = { selectedCall = null }) {
            NumberActionSheetContent(
                title = call.displayTitle,
                phoneNumber = call.formattedNumber,
                category = call.category,
                reason = call.reason,
                isSavedContact = call.isSavedContact,
                isBlocked = call.isBlockedNumber,
                isVip = call.isVipNumber,
                context = context,
                onBlockToggle = {
                    if (call.isBlockedNumber) {
                        onUnblockNumber(call.rawNumber)
                    } else {
                        onBlockNumber(call.rawNumber, "Bloqueado desde historial de llamadas")
                    }
                },
                onVipToggle = {
                    onToggleVip(call.rawNumber, call.displayTitle, call.isVipNumber)
                },
                onChangeCategory = { newCategory ->
                    onChangeCategory(call.rawNumber, newCategory, call.displayName.orEmpty())
                },
                onDismiss = { selectedCall = null }
            )
        }
    }
}

@Composable
private fun CallItemCard(
    call: CallRecord,
    onClick: () -> Unit
) {
    val formatted = call.formattedNumber
    val displayTitle = call.displayTitle

    val (statusIcon, statusTint, statusLabel) = when (call.status) {
        CallDirectionStatus.BLOCKED -> Triple(Icons.Rounded.Block, SpamRed, "Bloqueada")
        CallDirectionStatus.REJECTED -> Triple(Icons.Rounded.Block, SpamRed, "Rechazada")
        CallDirectionStatus.MISSED -> Triple(Icons.AutoMirrored.Rounded.CallMissed, UnknownAmber, "Perdida")
        CallDirectionStatus.INCOMING -> Triple(
            Icons.AutoMirrored.Rounded.CallReceived,
            ContactGreen,
            if (call.durationSeconds > 0) "Entrante · ${formatDuration(call.durationSeconds)}" else "Entrante"
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AvatarCircle(initials = call.avatarInitials, category = call.category)

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = call.formattedTime,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (displayTitle != formatted) {
                    Text(
                        text = formatted,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = statusTint,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = statusTint
                    )
                    CategoryBadge(category = call.category)
                }

                if (!call.reason.isNullOrBlank()) {
                    Text(
                        text = call.reason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
