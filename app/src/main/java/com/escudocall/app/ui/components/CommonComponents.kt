package com.escudocall.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.escudocall.app.domain.PhoneNumberNormalizer
import com.escudocall.app.domain.model.NumberCategory
import com.escudocall.app.ui.theme.BusinessBlue
import com.escudocall.app.ui.theme.BusinessBlueBgDark
import com.escudocall.app.ui.theme.BusinessBlueBgLight
import com.escudocall.app.ui.theme.ContactGreen
import com.escudocall.app.ui.theme.ContactGreenBgDark
import com.escudocall.app.ui.theme.ContactGreenBgLight
import com.escudocall.app.ui.theme.LocalIsDarkTheme
import com.escudocall.app.ui.theme.SpamRed
import com.escudocall.app.ui.theme.LocalIsDarkTheme
import com.escudocall.app.ui.theme.SpamRedBgDark
import com.escudocall.app.ui.theme.LocalIsDarkTheme
import com.escudocall.app.ui.theme.SpamRedBgLight
import com.escudocall.app.ui.theme.UnknownAmber
import com.escudocall.app.ui.theme.UnknownAmberBgDark
import com.escudocall.app.ui.theme.UnknownAmberBgLight
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun categoryColors(category: NumberCategory): Pair<Color, Color> {
    val isDark = LocalIsDarkTheme.current
    return when (category) {
        NumberCategory.SPAM -> SpamRed to if (isDark) SpamRedBgDark else SpamRedBgLight
        NumberCategory.BUSINESS -> BusinessBlue to if (isDark) BusinessBlueBgDark else BusinessBlueBgLight
        NumberCategory.CONTACT -> ContactGreen to if (isDark) ContactGreenBgDark else ContactGreenBgLight
        NumberCategory.UNKNOWN -> UnknownAmber to if (isDark) UnknownAmberBgDark else UnknownAmberBgLight
    }
}

fun categoryIcon(category: NumberCategory): ImageVector = when (category) {
    NumberCategory.SPAM -> Icons.Rounded.Report
    NumberCategory.BUSINESS -> Icons.Rounded.Business
    NumberCategory.CONTACT -> Icons.Rounded.Person
    NumberCategory.UNKNOWN -> Icons.AutoMirrored.Rounded.HelpOutline
}

@Composable
fun CategoryBadge(
    category: NumberCategory,
    modifier: Modifier = Modifier,
    customText: String? = null
) {
    val (fg, bg) = categoryColors(category)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = categoryIcon(category),
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = customText ?: category.label,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
fun AvatarCircle(
    initials: String,
    category: NumberCategory,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = categoryColors(category)
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        if (initials == "#" || initials.isEmpty()) {
            Icon(
                imageVector = categoryIcon(category),
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Text(
                text = initials,
                color = fg,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
fun SearchInputField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Borrar búsqueda")
                }
            }
        } else {
            null
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String
) {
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
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun PermissionRequestCard(
    title: String,
    description: String,
    buttonLabel: String,
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onGrantClick,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(buttonLabel)
            }
        }
    }
}

@Composable
fun ManualBlockDialog(
    onDismiss: () -> Unit,
    onConfirm: (number: String, note: String, isPrefix: Boolean) -> Unit
) {
    var number by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var isPrefix by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bloquear número o prefijo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text(if (isPrefix) "Prefijo (ej. 01700 o +511700)" else "Número telefónico") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Motivo o etiqueta (opcional)") },
                    placeholder = { Text("Ej. Telemarketing, cobranza") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(checked = isPrefix, onCheckedChange = { isPrefix = it })
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Bloquear todos los números que empiecen con este prefijo",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (number.trim().isNotEmpty()) {
                        onConfirm(
                            number.trim(),
                            note.trim().ifEmpty { if (isPrefix) "Prefijo bloqueado" else "Bloqueado manualmente" },
                            isPrefix
                        )
                        onDismiss()
                    }
                },
                enabled = number.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = SpamRed)
            ) {
                Text("Bloquear")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun AddVipDialog(
    onDismiss: () -> Unit,
    onConfirm: (number: String, label: String) -> Unit
) {
    var number by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agregar a lista VIP") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Los números VIP siempre podrán llamarte incluso con Silencio Extremo activado.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text("Número telefónico") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Nombre o relación (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (number.trim().isNotEmpty()) {
                        onConfirm(number.trim(), label.trim())
                        onDismiss()
                    }
                },
                enabled = number.isNotBlank()
            ) {
                Text("Guardar VIP")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun NumberActionSheetContent(
    title: String,
    phoneNumber: String,
    category: NumberCategory,
    reason: String?,
    isSavedContact: Boolean,
    isBlocked: Boolean,
    isVip: Boolean,
    extraBody: String? = null,
    otpCode: String? = null,
    context: Context,
    onBlockToggle: () -> Unit,
    onVipToggle: (() -> Unit)? = null,
    onChangeCategory: (NumberCategory) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = phoneNumber,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            CategoryBadge(category = category)
        }

        if (!reason.isNullOrBlank()) {
            Text(
                text = reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!extraBody.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = extraBody,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        if (!otpCode.isNullOrBlank()) {
            Button(
                onClick = {
                    copyToClipboard(context, "Código de verificación", otpCode)
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Copiar código OTP: $otpCode")
            }
        }

        val isDialable = !PhoneNumberNormalizer.isPrivateOrEmpty(phoneNumber) &&
            !PhoneNumberNormalizer.isAlphanumericSender(phoneNumber)

        // Primary actions: Bloquear / Agregar contacto
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    onBlockToggle()
                    onDismiss()
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isBlocked) ContactGreen else SpamRed
                )
            ) {
                Icon(
                    imageVector = if (isBlocked) Icons.Rounded.LockOpen else Icons.Rounded.Block,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (isBlocked) "Desbloquear" else "Bloquear")
            }

            if (!isSavedContact && isDialable) {
                Button(
                    onClick = {
                        openAddContactIntent(context, phoneNumber, title.takeIf { it != phoneNumber })
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Agregar")
                }
            } else if (isSavedContact && onVipToggle != null) {
                OutlinedButton(
                    onClick = {
                        onVipToggle()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = if (isVip) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isVip) "Quitar VIP" else "Marcar VIP")
                }
            }
        }

        // Quick communication shortcuts
        if (isDialable) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        openDialerIntent(context, phoneNumber)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Llamar")
                }

                OutlinedButton(
                    onClick = {
                        openSmsIntent(context, phoneNumber)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Enviar SMS")
                }
            }
        }

        HorizontalDivider()

        // Re-categorize section
        Text(
            text = "Cambiar categoría manualmente",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(NumberCategory.SPAM, NumberCategory.BUSINESS, NumberCategory.CONTACT).forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = {
                        onChangeCategory(cat)
                        onDismiss()
                    },
                    label = { Text(cat.label) }
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

fun formatRelativeTimestamp(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = timestamp }
    val sameDay = now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)

    return if (sameDay) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
    } else {
        SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()).format(Date(timestamp))
    }
}

fun formatDuration(seconds: Long): String {
    if (seconds <= 0L) return "0s"
    val mins = seconds / 60
    val secs = seconds % 60
    return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
}

fun openAddContactIntent(context: Context, phoneNumber: String, name: String? = null) {
    val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
        type = ContactsContract.RawContacts.CONTENT_TYPE
        if (phoneNumber.isNotBlank()) {
            putExtra(ContactsContract.Intents.Insert.PHONE, phoneNumber)
        }
        if (!name.isNullOrBlank()) {
            putExtra(ContactsContract.Intents.Insert.NAME, name)
        }
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "No se pudo abrir Contactos", Toast.LENGTH_SHORT).show()
    }
}

fun openDialerIntent(context: Context, phoneNumber: String) {
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phoneNumber)}"))
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "No se pudo abrir el marcador", Toast.LENGTH_SHORT).show()
    }
}

fun openSmsIntent(context: Context, phoneNumber: String) {
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phoneNumber)}"))
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "No se pudo abrir la app de Mensajes", Toast.LENGTH_SHORT).show()
    }
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copiado: $text", Toast.LENGTH_SHORT).show()
}
