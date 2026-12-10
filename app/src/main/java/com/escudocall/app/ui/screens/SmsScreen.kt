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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.escudocall.app.domain.model.NumberCategory
import com.escudocall.app.domain.model.SmsFilterCounts
import com.escudocall.app.domain.model.SmsRecord
import com.escudocall.app.ui.components.AvatarCircle
import com.escudocall.app.ui.components.CategoryBadge
import com.escudocall.app.ui.components.NumberActionSheetContent
import com.escudocall.app.ui.components.PermissionRequestCard
import com.escudocall.app.ui.components.SearchInputField
import com.escudocall.app.ui.components.copyToClipboard
import com.escudocall.app.ui.theme.BusinessBlue
import com.escudocall.app.ui.theme.SpamRed

private enum class SmsFilter(val label: String) {
    ALL("Todos"),
    SPAM("Spam"),
    BUSINESS("Empresariales"),
    CONTACT("Contactos"),
    UNKNOWN("Otros")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsScreen(
    smsMessages: List<SmsRecord>,
    counts: SmsFilterCounts,
    hasSmsPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onBlockSender: (String, String) -> Unit,
    onUnblockSender: (String) -> Unit,
    onChangeCategory: (String, NumberCategory, String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(SmsFilter.ALL) }
    var selectedSms by remember { mutableStateOf<SmsRecord?>(null) }

    val filteredSms = remember(smsMessages, searchQuery, selectedFilter) {
        smsMessages.filter { sms ->
            val matchesFilter = when (selectedFilter) {
                SmsFilter.ALL -> true
                SmsFilter.SPAM -> sms.category == NumberCategory.SPAM
                SmsFilter.BUSINESS -> sms.category == NumberCategory.BUSINESS
                SmsFilter.CONTACT -> sms.category == NumberCategory.CONTACT
                SmsFilter.UNKNOWN -> sms.category == NumberCategory.UNKNOWN
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                sms.sender.lowercase().contains(q) ||
                sms.displayName?.lowercase()?.contains(q) == true ||
                sms.body.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!hasSmsPermission && smsMessages.isEmpty()) {
            PermissionRequestCard(
                title = "Permiso de mensajes SMS",
                description = "Permite leer y clasificar tus SMS entrantes en Spam/Phishing, Empresariales (bancos y códigos OTP) y Contactos agendados.",
                buttonLabel = "Conceder permiso de SMS",
                onGrantClick = onRequestPermissions
            )
        }

        SearchInputField(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Buscar SMS por remitente o texto...",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SmsFilter.entries, key = { it.name }) { filter ->
                val count = when (filter) {
                    SmsFilter.ALL -> counts.all
                    SmsFilter.SPAM -> counts.spam
                    SmsFilter.BUSINESS -> counts.business
                    SmsFilter.CONTACT -> counts.contact
                    SmsFilter.UNKNOWN -> counts.unknown
                }
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text("${filter.label} ($count)") }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (filteredSms.isEmpty()) {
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
                        imageVector = Icons.Rounded.MarkEmailRead,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "No hay mensajes en esta categoría",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Tus SMS recibidos se organizan automáticamente en Spam, Empresariales y Contactos.",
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
                items(filteredSms, key = { "${it.id}_${it.timestamp}" }, contentType = { "sms_row" }) { sms ->
                    SmsItemCard(
                        sms = sms,
                        onCopyOtp = { otp -> copyToClipboard(context, "Código OTP", otp) },
                        onClick = { selectedSms = sms }
                    )
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    selectedSms?.let { sms ->
        ModalBottomSheet(onDismissRequest = { selectedSms = null }) {
            NumberActionSheetContent(
                title = sms.displayName ?: sms.sender,
                phoneNumber = sms.sender,
                category = sms.category,
                reason = sms.reason,
                isSavedContact = sms.isSavedContact,
                isBlocked = sms.isBlockedSender,
                isVip = false,
                extraBody = sms.body,
                otpCode = sms.otpCode,
                context = context,
                onBlockToggle = {
                    if (sms.isBlockedSender) {
                        onUnblockSender(sms.sender)
                    } else {
                        onBlockSender(sms.sender, "Remitente SMS bloqueado")
                    }
                },
                onChangeCategory = { newCat ->
                    onChangeCategory(sms.sender, newCat, sms.displayName.orEmpty())
                },
                onDismiss = { selectedSms = null }
            )
        }
    }
}

@Composable
private fun SmsItemCard(
    sms: SmsRecord,
    onCopyOtp: (String) -> Unit,
    onClick: () -> Unit
) {
    val title = sms.displayTitle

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
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AvatarCircle(initials = sms.avatarInitials, category = sms.category)

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (sms.isRead) FontWeight.SemiBold else FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = sms.formattedTime,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = sms.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryBadge(category = sms.category)
                    if (!sms.reason.isNullOrBlank()) {
                        Text(
                            text = sms.reason,
                            style = MaterialTheme.typography.labelSmall,
                            color = when (sms.category) {
                                NumberCategory.SPAM -> SpamRed
                                NumberCategory.BUSINESS -> BusinessBlue
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!sms.otpCode.isNullOrBlank()) {
                    AssistChip(
                        onClick = { onCopyOtp(sms.otpCode) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Copiar código: ${sms.otpCode}") }
                    )
                }
            }
        }
    }
}
