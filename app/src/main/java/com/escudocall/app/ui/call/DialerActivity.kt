package com.escudocall.app.ui.call

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.escudocall.app.ui.theme.ContactGreen
import com.escudocall.app.ui.theme.EscudoCallTheme

/** Dial pad. Handling ACTION_DIAL is required for EscudoCall to hold the default phone app role. */
class DialerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialNumber = intent?.data?.schemeSpecificPart.orEmpty()

        setContent {
            EscudoCallTheme {
                var number by rememberSaveable { mutableStateOf(initialNumber) }
                val callPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        placeCall(number)
                    } else {
                        Toast.makeText(this, "Sin permiso para hacer llamadas", Toast.LENGTH_SHORT).show()
                    }
                }
                DialerScreen(
                    number = number,
                    onNumberChange = { number = it },
                    onCall = {
                        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) ==
                            PackageManager.PERMISSION_GRANTED
                        if (granted) placeCall(number) else callPermission.launch(Manifest.permission.CALL_PHONE)
                    }
                )
            }
        }
    }

    @SuppressLint("MissingPermission") // checked by the caller; SecurityException handled below
    private fun placeCall(number: String) {
        if (number.isBlank()) return
        try {
            getSystemService(TelecomManager::class.java)?.placeCall(Uri.fromParts("tel", number, null), Bundle())
            finish()
        } catch (_: SecurityException) {
            Toast.makeText(this, "No se pudo iniciar la llamada", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun DialerScreen(number: String, onNumberChange: (String) -> Unit, onCall: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = number.ifEmpty { "Marca un número" },
                    style = if (number.isEmpty()) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge,
                    color = if (number.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (number.isNotEmpty()) {
                    IconButton(onClick = { onNumberChange(number.dropLast(1)) }) {
                        Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Borrar dígito")
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
            Dialpad(
                onKey = { onNumberChange(number + it) },
                onLongPressZero = { onNumberChange("$number+") }
            )
            Spacer(Modifier.height(32.dp))
            FilledIconButton(
                onClick = onCall,
                enabled = number.isNotBlank(),
                modifier = Modifier.size(72.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = ContactGreen, contentColor = Color.White)
            ) {
                Icon(Icons.Rounded.Call, contentDescription = "Llamar", modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
