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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.escudocall.app.domain.model.ContactRecord
import com.escudocall.app.domain.model.NumberCategory
import com.escudocall.app.ui.components.AvatarCircle
import com.escudocall.app.ui.components.NumberActionSheetContent
import com.escudocall.app.ui.components.PermissionRequestCard
import com.escudocall.app.ui.components.SearchInputField
import com.escudocall.app.ui.components.openDialerIntent
import com.escudocall.app.ui.theme.SpamRed
import com.escudocall.app.ui.theme.UnknownAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(
    contacts: List<ContactRecord>,
    vipCount: Int,
    hasContactsPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onToggleVip: (String, String, Boolean) -> Unit,
    onBlockNumber: (String, String) -> Unit,
    onUnblockNumber: (String) -> Unit,
    onChangeCategory: (String, NumberCategory, String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var onlyVip by remember { mutableStateOf(false) }
    var selectedContact by remember { mutableStateOf<ContactRecord?>(null) }

    val filteredContacts = remember(contacts, searchQuery, onlyVip) {
        contacts.filter { c ->
            val matchesVip = !onlyVip || c.isVip
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                c.name.lowercase().contains(q) ||
                c.phoneNumber.lowercase().contains(q) ||
                c.organization?.lowercase()?.contains(q) == true
            matchesVip && matchesQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!hasContactsPermission) {
            PermissionRequestCard(
                title = "Permiso de Contactos requerido",
                description = "EscudoCall necesita leer tus contactos agendados para permitir sus llamadas durante el Modo Silencio Extremo y mostrarlos en esta agenda.",
                buttonLabel = "Conceder permiso de Contactos",
                onGrantClick = onRequestPermissions
            )
        }

        SearchInputField(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = "Buscar contacto por nombre, número o empresa...",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !onlyVip,
                onClick = { onlyVip = false },
                label = { Text("Todos (${contacts.size})") }
            )
            FilterChip(
                selected = onlyVip,
                onClick = { onlyVip = true },
                label = { Text("VIP ($vipCount)") }
            )
        }

        Spacer(Modifier.height(6.dp))

        if (filteredContacts.isEmpty()) {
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
                        imageVector = Icons.Rounded.Contacts,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = if (onlyVip) "Aún no tienes contactos VIP" else "No se encontraron contactos",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Todos tus contactos agendados tienen permiso automático en el Modo Silencio Extremo.",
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
                items(filteredContacts, key = { "${it.contactId}_${it.normalizedNumber}" }, contentType = { "contact_row" }) { contact ->
                    ContactItemCard(
                        contact = contact,
                        onToggleVip = { onToggleVip(contact.phoneNumber, contact.name, contact.isVip) },
                        onQuickCall = { openDialerIntent(context, contact.phoneNumber) },
                        onClick = { selectedContact = contact }
                    )
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    selectedContact?.let { contact ->
        ModalBottomSheet(onDismissRequest = { selectedContact = null }) {
            NumberActionSheetContent(
                title = contact.name,
                phoneNumber = contact.formattedNumber,
                category = if (contact.isBlocked) NumberCategory.SPAM else NumberCategory.CONTACT,
                reason = contact.organization?.let { "Empresa: $it" } ?: "Contacto agendado (permitido en Silencio Extremo)",
                isSavedContact = true,
                isBlocked = contact.isBlocked,
                isVip = contact.isVip,
                context = context,
                onBlockToggle = {
                    if (contact.isBlocked) {
                        onUnblockNumber(contact.phoneNumber)
                    } else {
                        onBlockNumber(contact.phoneNumber, "Contacto bloqueado manualmente")
                    }
                },
                onVipToggle = {
                    onToggleVip(contact.phoneNumber, contact.name, contact.isVip)
                },
                onChangeCategory = { cat ->
                    onChangeCategory(contact.phoneNumber, cat, contact.name)
                },
                onDismiss = { selectedContact = null }
            )
        }
    }
}

@Composable
private fun ContactItemCard(
    contact: ContactRecord,
    onToggleVip: () -> Unit,
    onQuickCall: () -> Unit,
    onClick: () -> Unit
) {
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
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AvatarCircle(
                initials = contact.avatarInitials,
                category = if (contact.isBlocked) NumberCategory.SPAM else NumberCategory.CONTACT
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = contact.formattedNumber,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!contact.organization.isNullOrBlank()) {
                    Text(
                        text = contact.organization,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (contact.isBlocked) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = null,
                            tint = SpamRed,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Bloqueado",
                            style = MaterialTheme.typography.labelSmall,
                            color = SpamRed
                        )
                    }
                }
            }

            IconButton(onClick = onToggleVip) {
                Icon(
                    imageVector = if (contact.isVip) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = "VIP",
                    tint = if (contact.isVip) UnknownAmber else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onQuickCall) {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = "Llamar",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
