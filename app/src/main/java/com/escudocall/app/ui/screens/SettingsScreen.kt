package com.escudocall.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.escudocall.app.data.local.BlockedNumberEntity
import com.escudocall.app.data.local.VipNumberEntity
import com.escudocall.app.domain.model.BlockAction
import com.escudocall.app.domain.model.ProtectionSettings
import com.escudocall.app.domain.model.ThemeMode
import com.escudocall.app.ui.SystemStatusState
import com.escudocall.app.ui.components.AddVipDialog
import com.escudocall.app.ui.theme.ContactGreen
import com.escudocall.app.ui.theme.SpamRed
import com.escudocall.app.ui.theme.UnknownAmber

@Composable
fun SettingsScreen(
    settings: ProtectionSettings,
    systemStatus: SystemStatusState,
    blockedNumbers: List<BlockedNumberEntity>,
    vipNumbers: List<VipNumberEntity>,
    onRequestCallScreeningRole: () -> Unit,
    onRequestDialerRole: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestCorePermissions: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetBlockAction: (BlockAction) -> Unit,
    onSetBlockPrivate: (Boolean) -> Unit,
    onSetAutoBlockSpam: (Boolean) -> Unit,
    onSetShowOverlay: (Boolean) -> Unit,
    onSetShowOverlayForContacts: (Boolean) -> Unit,
    onSetShowPostCall: (Boolean) -> Unit,
    onSetAllowRepeatedEmergency: (Boolean) -> Unit,
    onSetAlertSpamSms: (Boolean) -> Unit,
    onSetSchedule: (Boolean, Int?, Int?, Int?, Int?) -> Unit,
    onOpenAddBlocked: () -> Unit,
    onRemoveBlocked: (String) -> Unit,
    onAddVip: (String, String) -> Unit,
    onRemoveVip: (String) -> Unit
) {
    var showAddVipDialog by remember { mutableStateOf(false) }
    // title, message and action of the list removal awaiting confirmation
    var pendingRemoval by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Appearance / Theme
        item {
            SectionCard(title = "Apariencia") {
                Text(
                    text = "Tono de la interfaz",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        }

        // 2. System Roles & Permissions
        item {
            SectionCard(title = "Rol y permisos del sistema") {
                PermissionDiagnosticRow(
                    title = "Reconocedor de llamadas predeterminado",
                    subtitle = "Permite interceptar y bloquear llamadas nativamente",
                    granted = systemStatus.isDefaultCallScreener,
                    actionLabel = "Elegir app",
                    onClick = onRequestCallScreeningRole
                )
                HorizontalDivider()
                PermissionDiagnosticRow(
                    title = "App de Teléfono predeterminada",
                    subtitle = "Muestra la pantalla de llamada de EscudoCall en vez de la del sistema",
                    granted = systemStatus.isDefaultDialer,
                    actionLabel = "Elegir app",
                    onClick = onRequestDialerRole
                )
                HorizontalDivider()
                PermissionDiagnosticRow(
                    title = "Mostrar sobre otras aplicaciones",
                    subtitle = "Necesario para la tarjeta flotante de Bloquear / Agregar",
                    granted = systemStatus.hasOverlayPermission,
                    actionLabel = "Activar",
                    onClick = onRequestOverlayPermission
                )
                HorizontalDivider()
                val permsReady = systemStatus.hasContactsPermission &&
                    systemStatus.hasCallLogPermission &&
                    systemStatus.hasSmsPermission &&
                    systemStatus.hasPhoneStatePermission &&
                    systemStatus.hasNotificationPermission
                PermissionDiagnosticRow(
                    title = "Contactos, Llamadas, SMS y Notificaciones",
                    subtitle = "Clasificación automática y acciones rápidas",
                    granted = permsReady,
                    actionLabel = "Revisar",
                    onClick = onRequestCorePermissions
                )
            }
        }

        // 2. Blocking Behavior & Smart Rules
        item {
            SectionCard(title = "Reglas de bloqueo e identificador") {
                Text(
                    text = "Acción al bloquear una llamada",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BlockAction.entries.forEach { action ->
                        FilterChip(
                            selected = settings.blockAction == action,
                            onClick = { onSetBlockAction(action) },
                            label = { Text(action.title) }
                        )
                    }
                }
                HorizontalDivider()

                SwitchSettingRow(
                    title = "Bloquear números privados u ocultos",
                    subtitle = "Rechaza automáticamente llamadas sin identificador",
                    checked = settings.blockPrivateNumbers,
                    onCheckedChange = onSetBlockPrivate
                )
                SwitchSettingRow(
                    title = "Auto-bloquear Spam en modo Identificador",
                    subtitle = "Bloquea llamadas detectadas como Spam sin hacer sonar",
                    checked = settings.autoBlockKnownSpamInIdentifyMode,
                    onCheckedChange = onSetAutoBlockSpam
                )
                SwitchSettingRow(
                    title = "Mostrar tarjeta flotante durante llamadas",
                    subtitle = "Muestra número, categoría y botones Bloquear / Agregar",
                    checked = settings.showOverlayDuringCall,
                    onCheckedChange = onSetShowOverlay
                )
                SwitchSettingRow(
                    title = "Mostrar tarjeta también para contactos",
                    subtitle = "Si se desactiva, solo aparece para números no agendados",
                    checked = settings.showOverlayForContacts,
                    onCheckedChange = onSetShowOverlayForContacts
                )
                SwitchSettingRow(
                    title = "Resumen post-llamada para desconocidos",
                    subtitle = "Mantiene opciones de bloquear/agregar al finalizar la llamada",
                    checked = settings.showPostCallSummary,
                    onCheckedChange = onSetShowPostCall
                )
                SwitchSettingRow(
                    title = "Emergencia: permitir llamada repetida",
                    subtitle = "En Silencio Extremo, deja pasar si insisten 2 veces en 3 min",
                    checked = settings.allowRepeatedEmergencyCalls,
                    onCheckedChange = onSetAllowRepeatedEmergency
                )
                SwitchSettingRow(
                    title = "Alerta instantánea de SMS Spam / Phishing",
                    subtitle = "Notifica cuando llega un SMS con enlace sospechoso o estafa",
                    checked = settings.alertOnSpamSms,
                    onCheckedChange = onSetAlertSpamSms
                )
            }
        }

        // 3. Automatic Extreme Silence Schedule
        item {
            SectionCard(title = "Horario automático de Silencio Extremo") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Activar por horario nocturno", style = MaterialTheme.typography.titleMedium)
                            val rangeText = "%02d:%02d – %02d:%02d".format(
                                settings.scheduleStartHour,
                                settings.scheduleStartMinute,
                                settings.scheduleEndHour,
                                settings.scheduleEndMinute
                            )
                            Text(
                                text = "Horario actual: $rangeText",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = settings.scheduleEnabled,
                        onCheckedChange = { onSetSchedule(it, null, null, null, null) }
                    )
                }

                if (settings.scheduleEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val presets = listOf(
                            Triple("22:00 - 07:00", 22, 7),
                            Triple("23:00 - 08:00", 23, 8),
                            Triple("00:00 - 06:00", 0, 6)
                        )
                        presets.forEach { (label, startH, endH) ->
                            FilterChip(
                                selected = settings.scheduleStartHour == startH && settings.scheduleEndHour == endH,
                                onClick = { onSetSchedule(true, startH, 0, endH, 0) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // 4. Blacklist (Lista Negra)
        item {
            SectionCard(
                title = "Lista Negra (${blockedNumbers.size})",
                action = {
                    TextButton(onClick = onOpenAddBlocked) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Agregar")
                    }
                }
            ) {
                if (blockedNumbers.isEmpty()) {
                    Text(
                        text = "No tienes números ni prefijos bloqueados manualmente.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    blockedNumbers.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                tint = SpamRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.displayNumber, style = MaterialTheme.typography.titleMedium)
                                if (entry.note.isNotBlank()) {
                                    Text(
                                        text = if (entry.isPrefix) "Prefijo · ${entry.note}" else entry.note,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = {
                                pendingRemoval = Triple(
                                    "¿Quitar de la Lista Negra?",
                                    "${entry.displayNumber} podrá volver a llamarte y enviarte SMS."
                                ) { onRemoveBlocked(entry.normalizedNumber) }
                            }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Desbloquear ${entry.displayNumber}")
                            }
                        }
                    }
                }
            }
        }

        // 5. VIP Whitelist (Lista Blanca)
        item {
            SectionCard(
                title = "Lista VIP · Siempre permitir (${vipNumbers.size})",
                action = {
                    TextButton(onClick = { showAddVipDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Agregar")
                    }
                }
            ) {
                if (vipNumbers.isEmpty()) {
                    Text(
                        text = "Agrega números que deban pasar siempre en Modo Silencio Extremo aunque no estén en Contactos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    vipNumbers.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = UnknownAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.label.ifBlank { entry.displayNumber },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (entry.label.isNotBlank()) {
                                    Text(
                                        text = entry.displayNumber,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = {
                                pendingRemoval = Triple(
                                    "¿Quitar de la lista VIP?",
                                    "${entry.label.ifBlank { entry.displayNumber }} ya no pasará el Modo Silencio Extremo si no está en tus contactos."
                                ) { onRemoveVip(entry.normalizedNumber) }
                            }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Quitar VIP ${entry.label.ifBlank { entry.displayNumber }}"
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAddVipDialog) {
        AddVipDialog(
            onDismiss = { showAddVipDialog = false },
            onConfirm = onAddVip
        )
    }

    pendingRemoval?.let { (title, message, remove) ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text(title) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = {
                    remove()
                    pendingRemoval = null
                }) { Text("Quitar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                action?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionDiagnosticRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (granted) ContactGreen else UnknownAmber,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!granted) {
            FilledTonalButton(
                onClick = onClick,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(actionLabel)
            }
        } else {
            Text("Activo", color = ContactGreen, style = MaterialTheme.typography.labelLarge)
        }
    }
}
