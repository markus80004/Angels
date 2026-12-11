package com.escudocall.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.escudocall.app.data.local.ContactGroupEntity
import com.escudocall.app.domain.model.ContactRecord
import com.escudocall.app.domain.model.NumberCategory
import com.escudocall.app.ui.components.AvatarCircle
import com.escudocall.app.ui.components.EmptyState
import com.escudocall.app.ui.components.GroupMembersSheet
import com.escudocall.app.ui.components.GroupNameDialog
import com.escudocall.app.ui.components.NumberActionSheetContent
import com.escudocall.app.ui.components.PermissionRequestCard
import com.escudocall.app.ui.components.SearchInputField
import com.escudocall.app.ui.components.openDialerIntent
import com.escudocall.app.ui.theme.SpamRed
import com.escudocall.app.ui.theme.UnknownAmber

private sealed interface ContactFilter {
    data object All : ContactFilter
    data object Vip : ContactFilter
    data class Group(val id: Long) : ContactFilter
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ContactsScreen(
    contacts: List<ContactRecord>,
    vipCount: Int,
    hasContactsPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onToggleVip: (String, String, Boolean) -> Unit,
    onBlockNumber: (String, String) -> Unit,
    onUnblockNumber: (String) -> Unit,
    onChangeCategory: (String, NumberCategory, String) -> Unit,
    onDeleteContact: (ContactRecord) -> Unit,
    groups: List<ContactGroupEntity>,
    /** lookupKey -> ids of the categories the contact belongs to. */
    membership: Map<String, Set<Long>>,
    /** Creates a category; the callback receives the new id (not called if the name already exists). */
    onCreateGroup: (name: String, onCreated: (Long) -> Unit) -> Unit,
    onRenameGroup: (groupId: Long, newName: String) -> Unit,
    onDeleteGroup: (ContactGroupEntity) -> Unit,
    /** Replaces all members of a category with these lookupKeys. */
    onSetGroupMembers: (groupId: Long, lookupKeys: Set<String>) -> Unit,
    onSetContactInGroup: (groupId: Long, lookupKey: String, member: Boolean) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<ContactFilter>(ContactFilter.All) }
    var selectedContact by remember { mutableStateOf<ContactRecord?>(null) }
    var contactToDelete by remember { mutableStateOf<ContactRecord?>(null) }
    // Non-null while the create dialog is open: what to do with the new category (id, name).
    var onGroupCreated by remember { mutableStateOf<((Long, String) -> Unit)?>(null) }
    var groupToRename by remember { mutableStateOf<ContactGroupEntity?>(null) }
    var groupToDelete by remember { mutableStateOf<ContactGroupEntity?>(null) }
    var pickerGroup by remember { mutableStateOf<ContactGroupEntity?>(null) }
    val writeContactsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val contact = contactToDelete
        contactToDelete = null
        if (contact == null) return@rememberLauncherForActivityResult
        if (granted) {
            onDeleteContact(contact)
        } else {
            Toast.makeText(context, "Sin permiso para modificar contactos", Toast.LENGTH_SHORT).show()
        }
    }

    val groupsById = remember(groups) { groups.associateBy { it.id } }
    val takenGroupNames = remember(groups) { groups.mapTo(HashSet()) { it.name.lowercase() } }
    val activeGroup = (filter as? ContactFilter.Group)?.let { groupsById[it.id] }
    // A deleted (or not yet emitted) category falls back to "Todos".
    val activeFilter = if (filter is ContactFilter.Group && activeGroup == null) ContactFilter.All else filter

    val uniqueContacts = remember(contacts) { contacts.distinctBy { it.lookupKey } }
    val groupCounts = remember(uniqueContacts, membership) {
        val counts = HashMap<Long, Int>()
        uniqueContacts.forEach { c ->
            membership[c.lookupKey]?.forEach { id -> counts[id] = (counts[id] ?: 0) + 1 }
        }
        counts
    }
    val groupLabels = remember(membership, groupsById) {
        membership.mapValues { (_, ids) ->
            ids.mapNotNull { groupsById[it]?.name }.sortedWith(String.CASE_INSENSITIVE_ORDER).joinToString(" · ")
        }
    }

    val filteredContacts = remember(contacts, searchQuery, activeFilter, membership) {
        val q = searchQuery.trim().lowercase()
        contacts.filter { c ->
            val matchesFilter = when (activeFilter) {
                ContactFilter.All -> true
                ContactFilter.Vip -> c.isVip
                is ContactFilter.Group -> membership[c.lookupKey]?.contains(activeFilter.id) == true
            }
            val matchesQuery = q.isEmpty() ||
                c.name.lowercase().contains(q) ||
                c.phoneNumber.lowercase().contains(q) ||
                c.organization?.lowercase()?.contains(q) == true
            matchesFilter && matchesQuery
        }
    }

    val chipsState = rememberLazyListState()
    LaunchedEffect(activeGroup?.id) {
        // Bring the selected category chip into view, e.g. right after creating it.
        val id = activeGroup?.id ?: return@LaunchedEffect
        if (chipsState.layoutInfo.visibleItemsInfo.none { it.key == id }) {
            val index = groups.indexOfFirst { it.id == id }
            if (index >= 0) chipsState.animateScrollToItem(index + 2) // after "Todos" and "VIP"
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!hasContactsPermission) {
            PermissionRequestCard(
                title = "Permiso de Contactos requerido",
                description = "Angels necesita leer tus contactos agendados para permitir sus llamadas durante el Modo Silencio Extremo y mostrarlos en esta agenda.",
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

        LazyRow(
            state = chipsState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "all") {
                FilterChip(
                    selected = activeFilter == ContactFilter.All,
                    onClick = { filter = ContactFilter.All },
                    label = { Text("Todos (${contacts.size})") }
                )
            }
            item(key = "vip") {
                FilterChip(
                    selected = activeFilter == ContactFilter.Vip,
                    onClick = { filter = ContactFilter.Vip },
                    label = { Text("VIP ($vipCount)") }
                )
            }
            items(groups, key = { it.id }) { group ->
                FilterChip(
                    selected = group.id == activeGroup?.id,
                    onClick = { filter = ContactFilter.Group(group.id) },
                    label = { Text("${group.name} (${groupCounts[group.id] ?: 0})") }
                )
            }
            item(key = "new") {
                AssistChip(
                    onClick = {
                        onGroupCreated = { id, name ->
                            filter = ContactFilter.Group(id)
                            pickerGroup = ContactGroupEntity(id = id, name = name)
                        }
                    },
                    label = { Text("Nueva categoría") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize))
                    }
                )
            }
        }

        activeGroup?.let { group ->
            val count = groupCounts[group.id] ?: 0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (count == 1) "1 contacto" else "$count contactos",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { pickerGroup = group }) { Text("Agregar contactos") }
                IconButton(onClick = { groupToRename = group }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Renombrar categoría")
                }
                IconButton(onClick = { groupToDelete = group }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Eliminar categoría", tint = SpamRed)
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        if (filteredContacts.isEmpty()) {
            when {
                searchQuery.isNotBlank() -> EmptyState(
                    icon = Icons.Rounded.Contacts,
                    title = "Sin resultados para \"${searchQuery.trim()}\"",
                    message = "Prueba con otro nombre, número o empresa."
                )
                activeGroup != null -> EmptyState(
                    icon = Icons.Rounded.Groups,
                    title = "Sin contactos en ${activeGroup.name}",
                    message = "Toca \"Agregar contactos\" para añadir personas a esta categoría."
                )
                else -> EmptyState(
                    icon = Icons.Rounded.Contacts,
                    title = if (activeFilter == ContactFilter.Vip) "Aún no tienes contactos VIP" else "No se encontraron contactos",
                    message = "Todos tus contactos agendados tienen permiso automático en el Modo Silencio Extremo."
                )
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
                        groupsLabel = groupLabels[contact.lookupKey].orEmpty(),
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
            // Scrollable so "Eliminar contacto" stays reachable when there are many categories.
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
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
                val contactGroupIds = membership[contact.lookupKey].orEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Categorías",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        groups.forEach { group ->
                            val isMember = group.id in contactGroupIds
                            FilterChip(
                                selected = isMember,
                                onClick = { onSetContactInGroup(group.id, contact.lookupKey, !isMember) },
                                label = { Text(group.name) }
                            )
                        }
                        AssistChip(
                            onClick = { onGroupCreated = { id, _ -> onSetContactInGroup(id, contact.lookupKey, true) } },
                            label = { Text("Nueva") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize))
                            }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        selectedContact = null
                        contactToDelete = contact
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 16.dp)
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = SpamRed)
                    Spacer(Modifier.width(8.dp))
                    Text("Eliminar contacto", color = SpamRed)
                }
            }
        }
    }

    contactToDelete?.let { contact ->
        AlertDialog(
            onDismissRequest = { contactToDelete = null },
            title = { Text("¿Eliminar contacto?") },
            text = {
                Text("Se borrará \"${contact.name}\" con todos sus números de la agenda del teléfono. No se puede deshacer.")
            },
            confirmButton = {
                TextButton(onClick = {
                    val canWrite = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.WRITE_CONTACTS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (canWrite) {
                        onDeleteContact(contact)
                        contactToDelete = null
                    } else {
                        writeContactsLauncher.launch(Manifest.permission.WRITE_CONTACTS)
                    }
                }) { Text("Eliminar", color = SpamRed) }
            },
            dismissButton = {
                TextButton(onClick = { contactToDelete = null }) { Text("Cancelar") }
            }
        )
    }

    onGroupCreated?.let { onCreated ->
        GroupNameDialog(
            title = "Nueva categoría",
            confirmLabel = "Crear",
            initialName = "",
            takenNames = takenGroupNames,
            onDismiss = { onGroupCreated = null },
            onConfirm = { name ->
                onGroupCreated = null
                onCreateGroup(name) { id -> onCreated(id, name) }
            }
        )
    }

    groupToRename?.let { group ->
        GroupNameDialog(
            title = "Renombrar categoría",
            confirmLabel = "Guardar",
            initialName = group.name,
            takenNames = takenGroupNames - group.name.lowercase(),
            onDismiss = { groupToRename = null },
            onConfirm = { name ->
                groupToRename = null
                onRenameGroup(group.id, name)
            }
        )
    }

    groupToDelete?.let { group ->
        AlertDialog(
            onDismissRequest = { groupToDelete = null },
            title = { Text("¿Eliminar la categoría ${group.name}?") },
            text = { Text("Tus contactos no se borran.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteGroup(group)
                    filter = ContactFilter.All
                    groupToDelete = null
                }) { Text("Eliminar", color = SpamRed) }
            },
            dismissButton = {
                TextButton(onClick = { groupToDelete = null }) { Text("Cancelar") }
            }
        )
    }

    pickerGroup?.let { group ->
        GroupMembersSheet(
            groupId = group.id,
            groupName = group.name,
            contacts = uniqueContacts,
            membership = membership,
            onDismiss = { pickerGroup = null },
            onSave = { lookupKeys ->
                onSetGroupMembers(group.id, lookupKeys)
                pickerGroup = null
            }
        )
    }
}

@Composable
private fun ContactItemCard(
    contact: ContactRecord,
    groupsLabel: String,
    onToggleVip: () -> Unit,
    onQuickCall: () -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp)) // keeps the ripple inside the rounded corners
            .clickable(onClickLabel = "Ver acciones", onClick = onClick),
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
                if (groupsLabel.isNotEmpty()) {
                    Text(
                        text = groupsLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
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
                    contentDescription = if (contact.isVip) "Quitar VIP" else "Marcar VIP",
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
