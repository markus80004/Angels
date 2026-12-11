package com.escudocall.app.ui.call

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.escudocall.app.EscudoCallApp
import com.escudocall.app.domain.PhoneNumberNormalizer
import com.escudocall.app.domain.model.NumberCategory
import com.escudocall.app.service.CallManager
import com.escudocall.app.service.CallSnapshot
import com.escudocall.app.ui.components.AvatarCircle
import com.escudocall.app.ui.components.CategoryBadge
import com.escudocall.app.ui.theme.ContactGreen
import com.escudocall.app.ui.theme.EscudoCallTheme
import com.escudocall.app.ui.theme.SpamRed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Full-screen incoming / ongoing call UI shown instead of the system phone app. */
class InCallActivity : ComponentActivity() {

    companion object {
        const val ACTION_ANSWER = "com.escudocall.app.action.ANSWER_CALL"
    }

    private val proximityLock: PowerManager.WakeLock? by lazy {
        getSystemService(PowerManager::class.java)
            ?.takeIf { it.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK) }
            ?.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "escudocall:proximity")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        answerIfRequested(intent)

        setContent {
            EscudoCallTheme(darkTheme = true) {
                val calls by CallManager.calls.collectAsStateWithLifecycle()
                val audio by CallManager.audioState.collectAsStateWithLifecycle()
                val primary = CallManager.primary(calls)
                var showKeypad by rememberSaveable { mutableStateOf(false) }

                // Screen off near the face, only when the earpiece is in use
                val onEarpiece = (audio?.route ?: CallAudioState.ROUTE_EARPIECE) == CallAudioState.ROUTE_EARPIECE
                val useProximity = primary != null && !primary.isRinging && !showKeypad && onEarpiece &&
                    primary.state != Call.STATE_DISCONNECTED
                DisposableEffect(useProximity) {
                    val lock = proximityLock?.takeIf { useProximity }
                    lock?.acquire(3 * 60 * 60 * 1000L)
                    onDispose { if (lock?.isHeld == true) lock.release() }
                }

                if (primary == null) {
                    LaunchedEffect(Unit) { finish() }
                } else {
                    InCallScreen(
                        primary = primary,
                        held = calls.firstOrNull { it.state == Call.STATE_HOLDING && it.call != primary.call },
                        audio = audio,
                        showKeypad = showKeypad,
                        onToggleKeypad = { showKeypad = !showKeypad },
                        onBlockAndReject = ::blockAndReject
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        CallManager.setUiVisible(true)
    }

    override fun onStop() {
        CallManager.setUiVisible(false)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        answerIfRequested(intent)
    }

    private fun answerIfRequested(intent: Intent?) {
        if (intent?.action != ACTION_ANSWER) return
        CallManager.calls.value.firstOrNull { it.isRinging }?.call?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    private fun blockAndReject(call: CallSnapshot) {
        call.call.reject(false, null)
        val repository = (application as EscudoCallApp).container.repository
        // Not lifecycleScope: the activity finishes as soon as the call is gone
        CoroutineScope(Dispatchers.IO).launch {
            repository.blockNumber(call.number, "Bloqueado desde llamada entrante")
        }
    }
}

@Composable
private fun InCallScreen(
    primary: CallSnapshot,
    held: CallSnapshot?,
    audio: CallAudioState?,
    showKeypad: Boolean,
    onToggleKeypad: () -> Unit,
    onBlockAndReject: (CallSnapshot) -> Unit
) {
    val label = primary.label
    val isPrivate = PhoneNumberNormalizer.isPrivateOrEmpty(primary.number)
    val formattedNumber = PhoneNumberNormalizer.formatForDisplay(primary.number)
    val title = label?.name ?: if (isPrivate) "Número oculto" else formattedNumber

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = callStatus(primary),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
            AvatarCircle(
                initials = initialsOf(label?.name),
                category = label?.category ?: NumberCategory.UNKNOWN,
                modifier = Modifier.size(96.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (label?.name != null && !isPrivate) {
                Text(
                    text = formattedNumber,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (label != null && label.category != NumberCategory.CONTACT) {
                Spacer(Modifier.height(12.dp))
                CategoryBadge(category = label.category)
                Text(
                    text = label.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            Spacer(Modifier.weight(1f))

            if (held != null) HeldCallRow(held)

            when {
                primary.state == Call.STATE_SELECT_PHONE_ACCOUNT -> SimPicker(primary)
                primary.isRinging -> IncomingControls(primary, onBlockAndReject)
                else -> OngoingControls(primary, audio, showKeypad, onToggleKeypad)
            }
        }
    }
}

@Composable
private fun callStatus(call: CallSnapshot): String {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(call.state) {
        while (call.state == Call.STATE_ACTIVE) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    return when (call.state) {
        Call.STATE_RINGING -> "Llamada entrante"
        Call.STATE_NEW, Call.STATE_CONNECTING, Call.STATE_DIALING, Call.STATE_PULLING_CALL -> "Llamando…"
        Call.STATE_SELECT_PHONE_ACCOUNT -> "Elige la SIM"
        Call.STATE_HOLDING -> "En espera"
        Call.STATE_DISCONNECTING, Call.STATE_DISCONNECTED -> "Llamada finalizada"
        Call.STATE_ACTIVE -> if (call.connectTimeMillis > 0) {
            val secs = ((now - call.connectTimeMillis) / 1000).coerceAtLeast(0)
            "%02d:%02d".format(secs / 60, secs % 60)
        } else {
            "En llamada"
        }
        else -> ""
    }
}

@Composable
private fun IncomingControls(call: CallSnapshot, onBlockAndReject: (CallSnapshot) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        RoundAction(Icons.Rounded.CallEnd, "Rechazar", SpamRed) { call.call.reject(false, null) }
        RoundAction(Icons.Rounded.Call, "Contestar", ContactGreen) {
            call.call.answer(VideoProfile.STATE_AUDIO_ONLY)
        }
    }
    val label = call.label
    if (label != null && label.category != NumberCategory.CONTACT && !PhoneNumberNormalizer.isPrivateOrEmpty(call.number)) {
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = { onBlockAndReject(call) }) {
            Icon(Icons.Rounded.Block, contentDescription = null, tint = SpamRed)
            Spacer(Modifier.width(8.dp))
            Text("Bloquear y rechazar", color = SpamRed)
        }
    }
}

@Composable
private fun OngoingControls(
    call: CallSnapshot,
    audio: CallAudioState?,
    showKeypad: Boolean,
    onToggleKeypad: () -> Unit
) {
    if (showKeypad) {
        val scope = rememberCoroutineScope()
        var stopJob by remember { mutableStateOf<Job?>(null) }
        var typed by rememberSaveable { mutableStateOf("") }
        Text(text = typed, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
        Spacer(Modifier.height(12.dp))
        Dialpad(onKey = { key ->
            typed += key
            stopJob?.cancel()
            call.call.playDtmfTone(key)
            stopJob = scope.launch {
                delay(150)
                call.call.stopDtmfTone()
            }
        })
        TextButton(onClick = onToggleKeypad) { Text("Ocultar teclado") }
    } else {
        val muted = audio?.isMuted == true
        val holding = call.state == Call.STATE_HOLDING
        val canHold = call.call.details?.can(Call.Details.CAPABILITY_HOLD) == true
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            ToggleAction(if (muted) Icons.Rounded.MicOff else Icons.Rounded.Mic, "Silenciar", muted) {
                CallManager.setMuted(!muted)
            }
            ToggleAction(Icons.Rounded.Dialpad, "Teclado", false, onToggleKeypad)
            ToggleAction(routeIcon(audio), routeLabel(audio), audio?.route == CallAudioState.ROUTE_SPEAKER) {
                audio?.let { CallManager.setAudioRoute(nextRoute(it)) }
            }
            if (canHold || holding) {
                ToggleAction(Icons.Rounded.Pause, "Espera", holding) {
                    if (holding) call.call.unhold() else call.call.hold()
                }
            }
        }
    }
    Spacer(Modifier.height(24.dp))
    RoundAction(Icons.Rounded.CallEnd, "Colgar", SpamRed) { call.call.disconnect() }
}

@Composable
private fun HeldCallRow(held: CallSnapshot) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Pause, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "En espera: ${held.label?.name ?: PhoneNumberNormalizer.formatForDisplay(held.number)}",
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            TextButton(onClick = { held.call.unhold() }) { Text("Cambiar") }
        }
    }
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun SimPicker(call: CallSnapshot) {
    val context = LocalContext.current
    val telecom = remember { context.getSystemService(TelecomManager::class.java) }
    val accounts = remember(call.call) { availableAccounts(call.call, telecom) }
    Text("¿Con qué SIM quieres llamar?", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(12.dp))
    accounts.forEachIndexed { index, handle ->
        val name = try {
            telecom?.getPhoneAccount(handle)?.label?.toString()
        } catch (_: SecurityException) {
            null
        } ?: "SIM ${index + 1}"
        OutlinedButton(
            onClick = { call.call.phoneAccountSelected(handle, false) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Icon(Icons.Rounded.SimCard, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(name)
        }
    }
    Spacer(Modifier.height(24.dp))
    RoundAction(Icons.Rounded.CallEnd, "Cancelar", SpamRed) { call.call.disconnect() }
}

@SuppressLint("MissingPermission")
@Suppress("DEPRECATION") // typed getParcelableArrayList needs API 33
private fun availableAccounts(call: Call, telecom: TelecomManager?): List<PhoneAccountHandle> =
    call.details?.intentExtras?.getParcelableArrayList<PhoneAccountHandle>(Call.AVAILABLE_PHONE_ACCOUNTS)
        ?: call.details?.extras?.getParcelableArrayList<PhoneAccountHandle>(Call.AVAILABLE_PHONE_ACCOUNTS)
        ?: try {
            telecom?.callCapablePhoneAccounts
        } catch (_: SecurityException) {
            null
        }
        ?: emptyList()

@Composable
private fun RoundAction(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledIconButton(
            onClick = onClick,
            modifier = Modifier.size(72.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = color, contentColor = Color.White)
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.clearAndSetSemantics {})
    }
}

@Composable
private fun ToggleAction(icon: ImageVector, label: String, checked: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconToggleButton(
            checked = checked,
            onCheckedChange = { onClick() },
            modifier = Modifier.size(64.dp)
        ) {
            Icon(icon, contentDescription = label)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics {})
    }
}

/** Cycles earpiece/wired -> bluetooth -> speaker, skipping routes the device doesn't have. */
private fun nextRoute(audio: CallAudioState): Int {
    val earpieceOrWired = CallAudioState.ROUTE_WIRED_OR_EARPIECE
    val routes = listOf(earpieceOrWired, CallAudioState.ROUTE_BLUETOOTH, CallAudioState.ROUTE_SPEAKER)
        .filter { (audio.supportedRouteMask and it) != 0 }
    if (routes.isEmpty()) return audio.route
    val current = if ((audio.route and earpieceOrWired) != 0) earpieceOrWired else audio.route
    return routes[(routes.indexOf(current) + 1) % routes.size]
}

private fun routeIcon(audio: CallAudioState?): ImageVector = when (audio?.route) {
    CallAudioState.ROUTE_BLUETOOTH -> Icons.Rounded.Bluetooth
    CallAudioState.ROUTE_WIRED_HEADSET -> Icons.Rounded.Headset
    else -> Icons.AutoMirrored.Rounded.VolumeUp
}

private fun routeLabel(audio: CallAudioState?): String = when (audio?.route) {
    CallAudioState.ROUTE_BLUETOOTH -> "Bluetooth"
    CallAudioState.ROUTE_WIRED_HEADSET -> "Auricular"
    else -> "Altavoz"
}

private fun initialsOf(name: String?): String =
    name?.split(' ').orEmpty()
        .filter { it.isNotBlank() && it[0].isLetter() }
        .take(2)
        .joinToString("") { it.take(1).uppercase() }
        .ifEmpty { "#" }

private val DIAL_KEYS = listOf(
    '1' to "", '2' to "ABC", '3' to "DEF",
    '4' to "GHI", '5' to "JKL", '6' to "MNO",
    '7' to "PQRS", '8' to "TUV", '9' to "WXYZ",
    '*' to "", '0' to "+", '#' to ""
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Dialpad(
    onKey: (Char) -> Unit,
    modifier: Modifier = Modifier,
    onLongPressZero: (() -> Unit)? = null
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DIAL_KEYS.chunked(3).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { (key, letters) ->
                    Column(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .combinedClickable(
                                role = Role.Button,
                                onLongClick = if (key == '0') onLongPressZero else null,
                                onClick = { onKey(key) }
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(key.toString(), style = MaterialTheme.typography.headlineSmall)
                        if (letters.isNotEmpty()) {
                            Text(
                                letters,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
