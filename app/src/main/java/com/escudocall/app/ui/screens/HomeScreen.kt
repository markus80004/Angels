package com.escudocall.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.escudocall.app.domain.model.DashboardStats
import com.escudocall.app.domain.model.NumberCategory
import com.escudocall.app.domain.model.ProtectionMode
import com.escudocall.app.domain.model.ProtectionSettings
import com.escudocall.app.ui.SystemStatusState
import com.escudocall.app.ui.theme.BusinessBlue
import com.escudocall.app.ui.theme.ContactGreen
import com.escudocall.app.ui.theme.ExtremePurple
import com.escudocall.app.ui.theme.ShieldCyan
import com.escudocall.app.ui.theme.SpamRed
import com.escudocall.app.ui.theme.UnknownAmber

@Composable
fun HomeScreen(
    settings: ProtectionSettings,
    systemStatus: SystemStatusState,
    stats: DashboardStats,
    blockedRulesCount: Int,
    totalBlockedScreened: Int,
    onSelectMode: (ProtectionMode) -> Unit,
    onRequestCallScreeningRole: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestCorePermissions: () -> Unit,
    onOpenManualBlock: () -> Unit,
    onOpenSettings: () -> Unit,
    onSimulateCall: (number: String, label: String?, category: NumberCategory) -> Unit
) {
    val blockedCallsCount = maxOf(totalBlockedScreened, stats.blockedCalls)
    val spamTotalCount = stats.spamTotal
    val businessTotalCount = stats.businessTotal
    val contactsCount = stats.contactsTotal

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Default Call Screener & Permissions Status Banner
        item {
            SetupStatusCard(
                systemStatus = systemStatus,
                onRequestCallScreeningRole = onRequestCallScreeningRole,
                onRequestOverlayPermission = onRequestOverlayPermission,
                onRequestCorePermissions = onRequestCorePermissions
            )
        }

        // 2. Main Protection Mode Switcher (The 2 Core Modes requested by user)
        item {
            Text(
                text = "Modo de protección de llamadas",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeOptionCard(
                    title = "1. Modo Silencio Extremo",
                    subtitle = "Bloquea automáticamente todas las llamadas entrantes excepto a tus contactos agendados y lista VIP.",
                    badgeText = "SOLO CONTACTOS",
                    icon = Icons.Rounded.DoNotDisturbOn,
                    accentColor = ExtremePurple,
                    selected = settings.mode == ProtectionMode.EXTREME_SILENCE,
                    onClick = { onSelectMode(ProtectionMode.EXTREME_SILENCE) }
                )

                ModeOptionCard(
                    title = "2. Identificador Interactivo",
                    subtitle = "Te muestra en pantalla qué número llama, su categoría y botones rápidos para Bloquear o Agregar.",
                    badgeText = "IDENTIFICAR Y DECIDIR",
                    icon = Icons.Rounded.NotificationsActive,
                    accentColor = ShieldCyan,
                    selected = settings.mode == ProtectionMode.IDENTIFY_AND_DECIDE,
                    onClick = { onSelectMode(ProtectionMode.IDENTIFY_AND_DECIDE) }
                )

                // Compact Pause toggle
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (settings.mode == ProtectionMode.PAUSED) {
                        UnknownAmber.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (settings.mode == ProtectionMode.PAUSED) UnknownAmber else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .toggleable(
                            value = settings.mode == ProtectionMode.PAUSED,
                            role = Role.Switch,
                            onValueChange = { pause ->
                                onSelectMode(if (pause) ProtectionMode.PAUSED else ProtectionMode.IDENTIFY_AND_DECIDE)
                            }
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PauseCircle,
                            contentDescription = null,
                            tint = if (settings.mode == ProtectionMode.PAUSED) UnknownAmber else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (settings.mode == ProtectionMode.PAUSED) "Protección pausada" else "Pausar protección temporalmente",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = if (settings.mode == ProtectionMode.PAUSED) {
                                    "Toca para reactivar el identificador"
                                } else {
                                    "Permite todas las llamadas sin bloquear ni mostrar tarjeta"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 3. Metrics Summary Grid
        item {
            Text(
                text = "Resumen de actividad",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCard(
                        title = "Bloqueadas",
                        value = blockedCallsCount.toString(),
                        subtitle = "$blockedRulesCount en lista negra",
                        icon = Icons.Rounded.Block,
                        accent = SpamRed,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Spam detectado",
                        value = spamTotalCount.toString(),
                        subtitle = "Llamadas y SMS",
                        icon = Icons.Rounded.Report,
                        accent = UnknownAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCard(
                        title = "Empresariales",
                        value = businessTotalCount.toString(),
                        subtitle = "Bancos y servicios",
                        icon = Icons.Rounded.Business,
                        accent = BusinessBlue,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Contactos",
                        value = contactsCount.toString(),
                        subtitle = "Agendados seguros",
                        icon = Icons.Rounded.Contacts,
                        accent = ContactGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Interactive Live Simulator Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = ShieldCyan
                        )
                        Text(
                            text = "Probar identificador y bloqueo",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "Simula una llamada entrante para probar el comportamiento del modo actual (${settings.mode.shortTitle}) y la tarjeta flotante.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onSimulateCall("+51 948 112 309", null, NumberCategory.UNKNOWN) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Text("Desconocido", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = { onSimulateCall("0800 12345", "Atención Bancaria", NumberCategory.BUSINESS) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Text("Empresa", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = { onSimulateCall("0900 888 777", "Posible Telemarketing", NumberCategory.SPAM) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Text("Spam", maxLines = 1)
                        }
                    }
                }
            }
        }

        // 5. Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenManualBlock,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SpamRed)
                ) {
                    Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bloquear número")
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reglas y listas")
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SetupStatusCard(
    systemStatus: SystemStatusState,
    onRequestCallScreeningRole: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestCorePermissions: () -> Unit
) {
    if (systemStatus.allCoreReady) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = ContactGreen.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, ContactGreen.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = ContactGreen,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reconocedor de llamadas activo",
                        style = MaterialTheme.typography.titleMedium,
                        color = ContactGreen
                    )
                    Text(
                        text = "EscudoCall está configurado como identificador y bloqueador predeterminado.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, UnknownAmber.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = UnknownAmber,
                        modifier = Modifier.size(26.dp)
                    )
                    Column {
                        Text(
                            text = "Configuración inicial necesaria",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Activa estos pasos para que el bloqueo y la alerta en pantalla funcionen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                SetupStepRow(
                    title = "1. Elegir como Reconocedor de Llamadas",
                    done = systemStatus.isDefaultCallScreener,
                    actionLabel = "Activar",
                    icon = Icons.Rounded.Shield,
                    onClick = onRequestCallScreeningRole
                )

                SetupStepRow(
                    title = "2. Ventana flotante sobre llamadas",
                    done = systemStatus.hasOverlayPermission,
                    actionLabel = "Permitir",
                    icon = Icons.Rounded.Layers,
                    onClick = onRequestOverlayPermission
                )

                val allPerms = systemStatus.hasContactsPermission &&
                    systemStatus.hasCallLogPermission &&
                    systemStatus.hasSmsPermission &&
                    systemStatus.hasPhoneStatePermission
                SetupStepRow(
                    title = "3. Permisos de Contactos, Llamadas y SMS",
                    done = allPerms,
                    actionLabel = "Conceder",
                    icon = Icons.Rounded.Security,
                    onClick = onRequestCorePermissions
                )
            }
        }
    }
}

@Composable
private fun SetupStepRow(
    title: String,
    done: Boolean,
    actionLabel: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (done) Icons.Rounded.CheckCircle else icon,
            contentDescription = null,
            tint = if (done) ContactGreen else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (done) FontWeight.Normal else FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        if (!done) {
            FilledTonalButton(
                onClick = onClick,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        } else {
            Text(
                text = "Listo",
                style = MaterialTheme.typography.labelLarge,
                color = ContactGreen
            )
        }
    }
}

@Composable
private fun ModeOptionCard(
    title: String,
    subtitle: String,
    badgeText: String,
    icon: ImageVector,
    accentColor: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accentColor else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accentColor.copy(alpha = if (selected) 0.28f else 0.14f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(26.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Activo",
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
