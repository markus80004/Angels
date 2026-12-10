package com.escudocall.app.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Settings
import android.telecom.TelecomManager
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.escudocall.app.R
import com.escudocall.app.data.repository.EscudoRepository
import com.escudocall.app.domain.PhoneNumberNormalizer
import com.escudocall.app.domain.model.NumberCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

data class OverlayCallerInfo(
    val rawNumber: String,
    val displayName: String?,
    val category: NumberCategory,
    val reason: String,
    val isSavedContact: Boolean,
    val isSimulated: Boolean = false
)

class CallerIdOverlayManager(
    private val context: Context,
    private val repository: EscudoRepository
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var currentView: View? = null
    private var currentParams: WindowManager.LayoutParams? = null
    private var currentInfo: OverlayCallerInfo? = null
    private var autoDismissRunnable: Runnable? = null

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun showIncomingCall(info: OverlayCallerInfo): Boolean {
        if (!canDrawOverlays()) return false

        mainHandler.post {
            showOnMainThread(info)
        }
        return true
    }

    fun onCallEnded(showPostCallSummary: Boolean) {
        mainHandler.post {
            val view = currentView ?: return@post
            val info = currentInfo ?: return@post
            if (info.isSimulated) return@post

            if (showPostCallSummary && !info.isSavedContact) {
                val subtitle = view.findViewById<TextView>(R.id.tv_overlay_subtitle)
                subtitle?.text = "Llamada finalizada · ¿Deseas bloquear o agregar este número?"
                scheduleDismiss(15_000L)
            } else {
                scheduleDismiss(2_000L)
            }
        }
    }

    fun dismiss() {
        mainHandler.post {
            dismissOnMainThread()
        }
    }

    @SuppressLint("ClickableViewAccessibility", "InflateParams")
    private fun showOnMainThread(info: OverlayCallerInfo) {
        dismissOnMainThread()

        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        val themedContext = ContextThemeWrapper(context, R.style.Theme_EscudoCall_Overlay)
        val view = LayoutInflater.from(themedContext).inflate(R.layout.overlay_caller_id, null)

        val brandTv = view.findViewById<TextView>(R.id.tv_overlay_brand)
        val categoryTv = view.findViewById<TextView>(R.id.tv_overlay_category)
        val titleTv = view.findViewById<TextView>(R.id.tv_overlay_title)
        val numberTv = view.findViewById<TextView>(R.id.tv_overlay_number)
        val subtitleTv = view.findViewById<TextView>(R.id.tv_overlay_subtitle)
        val closeBtn = view.findViewById<TextView>(R.id.btn_overlay_close)
        val blockBtn = view.findViewById<TextView>(R.id.btn_overlay_block)
        val addBtn = view.findViewById<TextView>(R.id.btn_overlay_add)
        val markBusinessBtn = view.findViewById<TextView>(R.id.btn_overlay_mark_business)
        val markSpamBtn = view.findViewById<TextView>(R.id.btn_overlay_mark_spam)
        val secondaryRow = view.findViewById<LinearLayout>(R.id.row_overlay_secondary)

        val formattedNumber = PhoneNumberNormalizer.formatForDisplay(info.rawNumber)
        val isPrivate = PhoneNumberNormalizer.isPrivateOrEmpty(info.rawNumber)

        brandTv.text = if (info.isSimulated) {
            "EscudoCall · Vista previa en vivo"
        } else {
            "EscudoCall · Identificador activo"
        }

        applyCategoryBadge(categoryTv, info.category)

        titleTv.text = when {
            !info.displayName.isNullOrBlank() -> info.displayName
            isPrivate -> "Número privado / oculto"
            info.category == NumberCategory.SPAM -> "Posible llamada Spam"
            info.category == NumberCategory.BUSINESS -> "Llamada Empresarial"
            else -> "Número desconocido"
        }

        numberTv.text = formattedNumber
        subtitleTv.text = "${info.reason} · Arrastra para mover"

        if (isPrivate) {
            addBtn.visibility = View.GONE
            secondaryRow.visibility = View.GONE
        } else if (info.isSavedContact) {
            addBtn.text = "Ya en contactos ✓"
            addBtn.alpha = 0.65f
            addBtn.isEnabled = false
        } else {
            addBtn.text = "Agregar contacto"
            addBtn.alpha = 1.0f
            addBtn.isEnabled = true
        }

        closeBtn.setOnClickListener {
            dismissOnMainThread()
        }

        blockBtn.setOnClickListener {
            if (!isPrivate) {
                scope.launch {
                    repository.blockNumber(
                        rawNumber = info.rawNumber,
                        note = "Bloqueado desde pantalla de llamada"
                    )
                }
            }
            if (!info.isSimulated) {
                tryEndRingingCall()
            }
            blockBtn.text = "Bloqueado ✓"
            blockBtn.isEnabled = false
            Toast.makeText(
                context,
                if (isPrivate) "Llamada rechazada" else "Número bloqueado: $formattedNumber",
                Toast.LENGTH_SHORT
            ).show()
            scheduleDismiss(1_400L)
        }

        addBtn.setOnClickListener {
            if (!isPrivate) {
                openInsertContact(info.rawNumber, info.displayName)
                dismissOnMainThread()
            }
        }

        markBusinessBtn.setOnClickListener {
            if (!isPrivate) {
                scope.launch {
                    repository.setManualCategory(
                        rawNumber = info.rawNumber,
                        category = NumberCategory.BUSINESS,
                        customLabel = info.displayName ?: "Empresarial"
                    )
                }
                applyCategoryBadge(categoryTv, NumberCategory.BUSINESS)
                subtitleTv.text = "Clasificado como Empresarial ✓"
                Toast.makeText(context, "Marcado como Empresarial", Toast.LENGTH_SHORT).show()
            }
        }

        markSpamBtn.setOnClickListener {
            if (!isPrivate) {
                scope.launch {
                    repository.setManualCategory(
                        rawNumber = info.rawNumber,
                        category = NumberCategory.SPAM,
                        customLabel = "Spam reportado"
                    )
                }
                applyCategoryBadge(categoryTv, NumberCategory.SPAM)
                subtitleTv.text = "Reportado como Spam ✓"
                Toast.makeText(context, "Reportado como Spam", Toast.LENGTH_SHORT).show()
            }
        }

        @Suppress("DEPRECATION")
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 140
        }

        // Allow vertical dragging so the card never obstructs call controls
        var initialY = 0
        var initialTouchY = 0f
        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = params.y
                    initialTouchY = event.rawY
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val deltaY = (event.rawY - initialTouchY).toInt()
                    if (kotlin.math.abs(deltaY) > 10) {
                        params.y = (initialY + deltaY).coerceIn(40, 1400)
                        try {
                            windowManager.updateViewLayout(view, params)
                        } catch (_: Exception) {
                            // View already detached
                        }
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }

        try {
            windowManager.addView(view, params)
            currentView = view
            currentParams = params
            currentInfo = info
            scheduleDismiss(if (info.isSimulated) 25_000L else 45_000L)
        } catch (_: Exception) {
            currentView = null
            currentParams = null
            currentInfo = null
        }
    }

    private fun applyCategoryBadge(badgeView: TextView, category: NumberCategory) {
        badgeView.text = category.label.uppercase()
        val colorHex = when (category) {
            NumberCategory.SPAM -> "#EF4444"
            NumberCategory.BUSINESS -> "#0EA5E9"
            NumberCategory.CONTACT -> "#10B981"
            NumberCategory.UNKNOWN -> "#F59E0B"
        }
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 24f
            setColor(Color.parseColor(colorHex))
        }
        badgeView.background = bg
    }

    @Suppress("DEPRECATION")
    private fun tryEndRingingCall() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ANSWER_PHONE_CALLS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return
        try {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecomManager?.endCall()
        } catch (_: Exception) {
            // Best-effort call termination
        }
    }

    private fun openInsertContact(phoneNumber: String, displayName: String?) {
        val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            putExtra(ContactsContract.Intents.Insert.PHONE, phoneNumber)
            if (!displayName.isNullOrBlank()) {
                putExtra(ContactsContract.Intents.Insert.NAME, displayName)
            }
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "No se pudo abrir la app de Contactos", Toast.LENGTH_SHORT).show()
        }
    }

    private fun scheduleDismiss(delayMs: Long) {
        autoDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = Runnable { dismissOnMainThread() }
        autoDismissRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun dismissOnMainThread() {
        autoDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        autoDismissRunnable = null
        val view = currentView ?: return
        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        try {
            windowManager?.removeViewImmediate(view)
        } catch (_: Exception) {
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
                // Already removed
            }
        }
        currentView = null
        currentParams = null
        currentInfo = null
    }
}
