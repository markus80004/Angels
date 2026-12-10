package com.escudocall.app.domain

import com.escudocall.app.domain.model.NumberCategory
import com.escudocall.app.domain.model.ProtectionMode
import com.escudocall.app.domain.model.ProtectionSettings

data class ClassificationResult(
    val category: NumberCategory,
    val displayLabel: String?,
    val reason: String,
    val otpCode: String? = null
)

data class ScreeningDecision(
    val shouldBlock: Boolean,
    val shouldSilenceOnly: Boolean,
    val shouldShowOverlay: Boolean,
    val effectiveMode: ProtectionMode,
    val classification: ClassificationResult,
    val decisionReason: String
)

object ClassificationEngine {

    private val tollFreeOrBusinessPrefixes = listOf(
        "0800", "800", "01800", "1800", "018000", "888", "877", "866", "855", "844", "900", "902"
    )

    private val suspiciousSpamPrefixes = listOf(
        "0900", "905", "809", "829", "849" // Premium-rate / common spoof zones if unmatched
    )

    private val shortenerOrRiskyDomains = listOf(
        "bit.ly", "tinyurl.com", "t.co", "cutt.ly", "rb.gy", "shorturl", "is.gd",
        "ow.ly", "tiny.cc", ".xyz/", ".top/", ".click/", ".buzz/", ".tk/", ".ml/", "wa.me/"
    )

    private val phishingUrgencyKeywords = listOf(
        "cuenta bloqueada", "cuenta suspendida", "verifica tu cuenta", "actualiza tus datos",
        "paquete retenido", "aduana", "entrega fallida", "haz clic", "ingresa aqui", "ingresa aquí",
        "reclama tu premio", "has ganado", "felicidades ganaste", "ganador", "sorteo",
        "prestamo aprobado", "préstamo aprobado", "credito inmediato", "crédito inmediato",
        "credito preaprobado", "crédito preaprobado", "bono disponible", "trabajo desde casa",
        "gana dinero", "multa pendiente", "evita el bloqueo", "ultimo aviso", "último aviso",
        "urgente", "suspended", "claim your prize", "click here", "verify your account"
    )

    private val promotionalSpamKeywords = listOf(
        "oferta exclusiva", "solo por hoy", "descuento de hasta", "casino", "apuesta gratis",
        "envia baja", "envía baja", "responde stop", "suscripcion renovada", "gana s/",
        "gana $", "regalo exclusivo", "promocion especial", "promoción especial"
    )

    private val otpKeywords = listOf(
        "codigo de verificacion", "código de verificación", "clave dinamica", "clave dinámica",
        "codigo de seguridad", "código de seguridad", "tu codigo", "tu código", "codigo sms",
        "código sms", "clave sms", "token", "otp", "verification code", "security code",
        "one-time password", "no compartas este codigo", "no compartas este código",
        "clave de acceso", "pin de verificacion", "pin de verificación"
    )

    private val businessSmsKeywords = listOf(
        "bcp", "bbva", "interbank", "scotiabank", "yape", "plin", "santander", "banamex",
        "bancolombia", "mercado pago", "mercadopago", "paypal", "visa", "mastercard",
        "transferencia", "consumo", "tarjeta", "estado de cuenta", "factura", "recibo",
        "vencimiento", "pago recibido", "compra aprobada", "operacion exitosa", "operación exitosa",
        "pedido", "repartidor", "en camino", "entregado", "envio", "envío", "tracking",
        "cita medica", "cita médica", "recordatorio de cita", "reserva confirmada",
        "vuelo", "boarding", "rappi", "uber", "didi", "pedidosya", "amazon", "mercadolibre",
        "movistar", "claro", "entel", "bitel", "telcel", "at&t", "vodafone", "sunat", "reniec"
    )

    private val otpRegex = Regex("""(?<!\d)(\d{4,8})(?!\d)""")
    private val urlRegex = Regex("""(https?://|www\.)\S+""", RegexOption.IGNORE_CASE)

    fun classifyCall(
        rawNumber: String?,
        isSavedContact: Boolean,
        contactName: String? = null,
        contactOrganization: String? = null,
        isExplicitlyBlocked: Boolean = false,
        blockNote: String? = null,
        manualCategory: NumberCategory? = null,
        manualLabel: String? = null
    ): ClassificationResult {
        if (isExplicitlyBlocked) {
            return ClassificationResult(
                category = NumberCategory.SPAM,
                displayLabel = manualLabel ?: contactName ?: blockNote?.takeIf { it.isNotBlank() },
                reason = blockNote?.takeIf { it.isNotBlank() } ?: "Número en tu lista de bloqueados"
            )
        }

        if (manualCategory != null) {
            val defaultReason = when (manualCategory) {
                NumberCategory.SPAM -> "Marcado como Spam por ti"
                NumberCategory.BUSINESS -> "Clasificado como Empresarial por ti"
                NumberCategory.CONTACT -> "Clasificado como Contacto por ti"
                NumberCategory.UNKNOWN -> "Clasificado manualmente"
            }
            return ClassificationResult(
                category = manualCategory,
                displayLabel = manualLabel ?: contactName,
                reason = defaultReason
            )
        }

        if (isSavedContact) {
            val subtitle = if (!contactOrganization.isNullOrBlank()) {
                "Contacto agendado · $contactOrganization"
            } else {
                "Contacto agendado"
            }
            return ClassificationResult(
                category = NumberCategory.CONTACT,
                displayLabel = contactName,
                reason = subtitle
            )
        }

        if (PhoneNumberNormalizer.isPrivateOrEmpty(rawNumber)) {
            return ClassificationResult(
                category = NumberCategory.SPAM,
                displayLabel = "Número oculto",
                reason = "Identificador de llamada oculto o restringido"
            )
        }

        val digits = PhoneNumberNormalizer.digitsOnly(rawNumber)

        // Spoofed / impossible patterns (e.g. 0000000, 11111111, >15 digits)
        if (digits.length >= 6 && (digits.toSet().size <= 1 || digits == "123456789" || digits == "1234567890")) {
            return ClassificationResult(
                category = NumberCategory.SPAM,
                displayLabel = "Posible Spam",
                reason = "Patrón de número sospechoso o falsificado"
            )
        }
        if (digits.length > 15) {
            return ClassificationResult(
                category = NumberCategory.SPAM,
                displayLabel = "Posible Spam",
                reason = "Formato de número inusual (posible spoofing)"
            )
        }

        // Toll-free / enterprise customer service lines
        if (tollFreeOrBusinessPrefixes.any { prefix ->
                PhoneNumberNormalizer.matchesPrefixRule(rawNumber, prefix)
            }
        ) {
            return ClassificationResult(
                category = NumberCategory.BUSINESS,
                displayLabel = "Línea Empresarial",
                reason = "Prefijo corporativo o línea de atención al cliente"
            )
        }

        // Short service numbers (3 to 6 digits)
        if (digits.length in 3..6) {
            return ClassificationResult(
                category = NumberCategory.BUSINESS,
                displayLabel = "Servicio / Empresa",
                reason = "Número corto de servicio empresarial"
            )
        }

        // Premium-rate or high-risk prefixes
        if (suspiciousSpamPrefixes.any { prefix ->
                PhoneNumberNormalizer.matchesPrefixRule(rawNumber, prefix)
            }
        ) {
            return ClassificationResult(
                category = NumberCategory.SPAM,
                displayLabel = "Posible Spam",
                reason = "Prefijo de tarifa especial o alto índice de spam"
            )
        }

        return ClassificationResult(
            category = NumberCategory.UNKNOWN,
            displayLabel = null,
            reason = "Número no registrado en tus contactos"
        )
    }

    fun isWithinSchedule(
        currentHour: Int,
        currentMinute: Int,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ): Boolean {
        val current = currentHour * 60 + currentMinute
        val start = startHour * 60 + startMinute
        val end = endHour * 60 + endMinute
        if (start == end) return false
        return if (start < end) {
            current in start until end
        } else {
            // Overnight schedule (e.g. 22:00 to 07:00)
            current >= start || current < end
        }
    }

    fun decideCallScreening(
        rawNumber: String?,
        settings: ProtectionSettings,
        classification: ClassificationResult,
        isSavedContact: Boolean,
        isVip: Boolean,
        isExplicitlyBlocked: Boolean,
        isRepeatedRecentCall: Boolean = false,
        currentHour: Int = 12,
        currentMinute: Int = 0
    ): ScreeningDecision {
        val isPrivate = PhoneNumberNormalizer.isPrivateOrEmpty(rawNumber)
        val silenceOnly = settings.blockAction == com.escudocall.app.domain.model.BlockAction.SILENCE_ONLY

        if (settings.mode == ProtectionMode.PAUSED) {
            return ScreeningDecision(
                shouldBlock = false,
                shouldSilenceOnly = false,
                shouldShowOverlay = false,
                effectiveMode = ProtectionMode.PAUSED,
                classification = classification,
                decisionReason = "Protección pausada"
            )
        }

        // Check if scheduled Extreme Silence is currently active
        val effectiveMode = if (
            settings.mode == ProtectionMode.IDENTIFY_AND_DECIDE &&
            settings.scheduleEnabled &&
            isWithinSchedule(
                currentHour, currentMinute,
                settings.scheduleStartHour, settings.scheduleStartMinute,
                settings.scheduleEndHour, settings.scheduleEndMinute
            )
        ) {
            ProtectionMode.EXTREME_SILENCE
        } else {
            settings.mode
        }

        // 1. Explicit blocklist always takes precedence
        if (isExplicitlyBlocked) {
            return ScreeningDecision(
                shouldBlock = true,
                shouldSilenceOnly = silenceOnly,
                shouldShowOverlay = false,
                effectiveMode = effectiveMode,
                classification = classification,
                decisionReason = "Bloqueado por lista negra"
            )
        }

        // 2. Private / hidden numbers rule
        if (isPrivate && settings.blockPrivateNumbers) {
            return ScreeningDecision(
                shouldBlock = true,
                shouldSilenceOnly = silenceOnly,
                shouldShowOverlay = false,
                effectiveMode = effectiveMode,
                classification = classification,
                decisionReason = "Número oculto bloqueado automáticamente"
            )
        }

        return when (effectiveMode) {
            ProtectionMode.EXTREME_SILENCE -> {
                when {
                    isSavedContact -> ScreeningDecision(
                        shouldBlock = false,
                        shouldSilenceOnly = false,
                        shouldShowOverlay = false,
                        effectiveMode = effectiveMode,
                        classification = classification,
                        decisionReason = "Permitido: contacto agendado"
                    )
                    isVip -> ScreeningDecision(
                        shouldBlock = false,
                        shouldSilenceOnly = false,
                        shouldShowOverlay = false,
                        effectiveMode = effectiveMode,
                        classification = classification,
                        decisionReason = "Permitido: contacto en lista VIP"
                    )
                    settings.allowRepeatedEmergencyCalls && isRepeatedRecentCall -> ScreeningDecision(
                        shouldBlock = false,
                        shouldSilenceOnly = false,
                        shouldShowOverlay = settings.showOverlayDuringCall,
                        effectiveMode = effectiveMode,
                        classification = classification,
                        decisionReason = "Permitido: llamada repetida de emergencia"
                    )
                    else -> ScreeningDecision(
                        shouldBlock = true,
                        shouldSilenceOnly = silenceOnly,
                        shouldShowOverlay = false,
                        effectiveMode = effectiveMode,
                        classification = classification,
                        decisionReason = "Bloqueado por Silencio Extremo (no está en contactos)"
                    )
                }
            }

            ProtectionMode.IDENTIFY_AND_DECIDE -> {
                if (settings.autoBlockKnownSpamInIdentifyMode && classification.category == NumberCategory.SPAM) {
                    ScreeningDecision(
                        shouldBlock = true,
                        shouldSilenceOnly = silenceOnly,
                        shouldShowOverlay = false,
                        effectiveMode = effectiveMode,
                        classification = classification,
                        decisionReason = "Spam bloqueado automáticamente"
                    )
                } else {
                    val showOverlay = settings.showOverlayDuringCall &&
                        (!isSavedContact || settings.showOverlayForContacts)
                    ScreeningDecision(
                        shouldBlock = false,
                        shouldSilenceOnly = false,
                        shouldShowOverlay = showOverlay,
                        effectiveMode = effectiveMode,
                        classification = classification,
                        decisionReason = "Llamada identificada en pantalla"
                    )
                }
            }

            ProtectionMode.PAUSED -> ScreeningDecision(
                shouldBlock = false,
                shouldSilenceOnly = false,
                shouldShowOverlay = false,
                effectiveMode = ProtectionMode.PAUSED,
                classification = classification,
                decisionReason = "Protección pausada"
            )
        }
    }

    fun classifySms(
        sender: String,
        body: String,
        isSavedContact: Boolean,
        contactName: String? = null,
        isExplicitlyBlocked: Boolean = false,
        manualCategory: NumberCategory? = null,
        manualLabel: String? = null
    ): ClassificationResult {
        val otpCode = extractOtpIfApplicable(body)

        if (isExplicitlyBlocked) {
            return ClassificationResult(
                category = NumberCategory.SPAM,
                displayLabel = manualLabel ?: contactName ?: sender,
                reason = "Remitente en tu lista de bloqueados",
                otpCode = otpCode
            )
        }

        if (manualCategory != null) {
            return ClassificationResult(
                category = manualCategory,
                displayLabel = manualLabel ?: contactName ?: sender,
                reason = "Categoría asignada manualmente",
                otpCode = otpCode
            )
        }

        if (isSavedContact) {
            return ClassificationResult(
                category = NumberCategory.CONTACT,
                displayLabel = contactName ?: sender,
                reason = "Mensaje de contacto agendado",
                otpCode = otpCode
            )
        }

        val normalizedBody = body.lowercase()
        val hasUrl = urlRegex.containsMatchIn(normalizedBody)
        val hasRiskyDomain = shortenerOrRiskyDomains.any { normalizedBody.contains(it) }
        val phishingHits = phishingUrgencyKeywords.count { normalizedBody.contains(it) }
        val promoHits = promotionalSpamKeywords.count { normalizedBody.contains(it) }

        // High-confidence phishing / scam detection
        val spamScore = (if (hasRiskyDomain) 2 else 0) +
            (if (hasUrl && phishingHits >= 1) 2 else 0) +
            (phishingHits * 2) +
            promoHits

        if (spamScore >= 2) {
            val reason = when {
                hasRiskyDomain || (hasUrl && phishingHits >= 1) -> "Posible phishing: enlace sospechoso y mensaje de urgencia"
                phishingHits >= 1 -> "Alerta de posible estafa o suplantación"
                else -> "Mensaje promocional o publicidad no deseada"
            }
            return ClassificationResult(
                category = NumberCategory.SPAM,
                displayLabel = sender,
                reason = reason,
                otpCode = null // Never encourage copying codes from phishing SMS
            )
        }

        // OTP / 2FA verification SMS -> Business
        if (otpCode != null) {
            return ClassificationResult(
                category = NumberCategory.BUSINESS,
                displayLabel = sender,
                reason = "Código de verificación / Seguridad (OTP)",
                otpCode = otpCode
            )
        }

        // Known banking / delivery / enterprise keywords
        val hasBusinessKeyword = businessSmsKeywords.any { normalizedBody.contains(it) || sender.lowercase().contains(it) }
        if (hasBusinessKeyword) {
            return ClassificationResult(
                category = NumberCategory.BUSINESS,
                displayLabel = sender,
                reason = "Notificación empresarial, bancaria o de servicio"
            )
        }

        // Alphanumeric brand sender (e.g. "Google", "BBVA", "Uber") or shortcode (3-6 digits)
        val digits = PhoneNumberNormalizer.digitsOnly(sender)
        if (PhoneNumberNormalizer.isAlphanumericSender(sender) || digits.length in 3..6) {
            return ClassificationResult(
                category = NumberCategory.BUSINESS,
                displayLabel = sender,
                reason = "Remitente corporativo o código corto"
            )
        }

        return ClassificationResult(
            category = NumberCategory.UNKNOWN,
            displayLabel = null,
            reason = "Remitente no guardado en tus contactos"
        )
    }

    fun extractOtpIfApplicable(body: String): String? {
        val lower = body.lowercase()
        val hasOtpContext = otpKeywords.any { lower.contains(it) }
        if (!hasOtpContext) return null
        return otpRegex.find(body)?.groupValues?.getOrNull(1)
    }
}
