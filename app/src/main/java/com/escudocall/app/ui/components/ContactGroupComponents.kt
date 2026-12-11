package com.escudocall.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.escudocall.app.data.repository.MAX_GROUP_NAME_LENGTH
import com.escudocall.app.domain.model.ContactRecord
import com.escudocall.app.domain.model.NumberCategory

private val GROUP_NAME_SUGGESTIONS = listOf("Familia", "Amigos", "Trabajo")

/** Create/rename dialog. [takenNames] are lowercased names of the other categories. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupNameDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    takenNames: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (name: String) -> Unit
) {
    var field by remember { mutableStateOf(TextFieldValue(initialName, TextRange(initialName.length))) }
    val focusRequester = remember { FocusRequester() }
    val name = field.text.trim()
    val isDuplicate = name.lowercase() in takenNames
    val canConfirm = name.isNotEmpty() && !isDuplicate
    val suggestions = remember(takenNames) { GROUP_NAME_SUGGESTIONS.filter { it.lowercase() !in takenNames } }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = field,
                    onValueChange = { field = it.copy(text = it.text.take(MAX_GROUP_NAME_LENGTH)) },
                    label = { Text("Nombre de la categoría") },
                    isError = isDuplicate,
                    supportingText = {
                        Text(
                            if (isDuplicate) "Ya existe una categoría con ese nombre"
                            else "${field.text.length}/$MAX_GROUP_NAME_LENGTH"
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { if (canConfirm) onConfirm(name) }),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
                if (suggestions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggestions.forEach { suggestion ->
                            SuggestionChip(
                                onClick = { field = TextFieldValue(suggestion, TextRange(suggestion.length)) },
                                label = { Text(suggestion) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name) }, enabled = canConfirm) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

/**
 * Member picker for one category. [contacts] must be unique per lookupKey.
 * Saves the full member set; members not in [contacts] right now are kept.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupMembersSheet(
    groupId: Long,
    groupName: String,
    contacts: List<ContactRecord>,
    membership: Map<String, Set<Long>>,
    onDismiss: () -> Unit,
    onSave: (lookupKeys: Set<String>) -> Unit
) {
    val visibleKeys = remember(contacts) { contacts.mapTo(HashSet()) { it.lookupKey } }
    val initialMembers = remember(groupId) { membership.filterValues { groupId in it }.keys }
    var selected by remember(groupId) { mutableStateOf(initialMembers intersect visibleKeys) }
    var query by remember { mutableStateOf("") }
    val shownContacts = remember(contacts, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) contacts
        else contacts.filter { it.name.lowercase().contains(q) || it.phoneNumber.contains(q) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Contactos en $groupName",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            SearchInputField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Buscar por nombre o número...",
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
            )
            if (shownContacts.isEmpty()) {
                Text(
                    text = if (contacts.isEmpty()) "No hay contactos en tu agenda" else "Sin resultados",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)
                )
            }
            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                items(shownContacts, key = { it.lookupKey }, contentType = { "group_member_row" }) { contact ->
                    val checked = contact.lookupKey in selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = checked,
                                role = Role.Checkbox,
                                onValueChange = { isChecked ->
                                    selected = if (isChecked) selected + contact.lookupKey else selected - contact.lookupKey
                                }
                            )
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AvatarCircle(initials = contact.avatarInitials, category = NumberCategory.CONTACT)
                        Column(modifier = Modifier.weight(1f)) {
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
                        }
                        Checkbox(checked = checked, onCheckedChange = null)
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                TextButton(onClick = onDismiss) { Text("Cancelar") }
                Button(onClick = { onSave(selected + (initialMembers - visibleKeys)) }) {
                    Text("Guardar (${selected.size})")
                }
            }
        }
    }
}
