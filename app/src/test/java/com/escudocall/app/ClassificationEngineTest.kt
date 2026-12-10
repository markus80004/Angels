package com.escudocall.app

import com.escudocall.app.domain.ClassificationEngine
import com.escudocall.app.domain.model.NumberCategory
import com.escudocall.app.domain.model.ProtectionMode
import com.escudocall.app.domain.model.ProtectionSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassificationEngineTest {

    @Test
    fun `extreme silence blocks unknown numbers and allows contacts or VIPs`() {
        val settings = ProtectionSettings(mode = ProtectionMode.EXTREME_SILENCE)

        val unknownClass = ClassificationEngine.classifyCall("+51944111222", isSavedContact = false)
        val unknownDecision = ClassificationEngine.decideCallScreening(
            rawNumber = "+51944111222",
            settings = settings,
            classification = unknownClass,
            isSavedContact = false,
            isVip = false,
            isExplicitlyBlocked = false
        )
        assertTrue(unknownDecision.shouldBlock)
        assertFalse(unknownDecision.shouldShowOverlay)

        val contactClass = ClassificationEngine.classifyCall(
            rawNumber = "+51987654321",
            isSavedContact = true,
            contactName = "Mamá"
        )
        val contactDecision = ClassificationEngine.decideCallScreening(
            rawNumber = "+51987654321",
            settings = settings,
            classification = contactClass,
            isSavedContact = true,
            isVip = false,
            isExplicitlyBlocked = false
        )
        assertFalse(contactDecision.shouldBlock)

        val vipDecision = ClassificationEngine.decideCallScreening(
            rawNumber = "+51911222333",
            settings = settings,
            classification = unknownClass,
            isSavedContact = false,
            isVip = true,
            isExplicitlyBlocked = false
        )
        assertFalse(vipDecision.shouldBlock)
    }

    @Test
    fun `identify mode shows overlay for unknown callers and blocks explicit blacklist`() {
        val settings = ProtectionSettings(
            mode = ProtectionMode.IDENTIFY_AND_DECIDE,
            showOverlayDuringCall = true
        )

        val unknownClass = ClassificationEngine.classifyCall("+51948112309", isSavedContact = false)
        val identifyDecision = ClassificationEngine.decideCallScreening(
            rawNumber = "+51948112309",
            settings = settings,
            classification = unknownClass,
            isSavedContact = false,
            isVip = false,
            isExplicitlyBlocked = false
        )
        assertFalse(identifyDecision.shouldBlock)
        assertTrue(identifyDecision.shouldShowOverlay)

        val blockedClass = ClassificationEngine.classifyCall(
            rawNumber = "+51948112309",
            isSavedContact = false,
            isExplicitlyBlocked = true
        )
        val blockedDecision = ClassificationEngine.decideCallScreening(
            rawNumber = "+51948112309",
            settings = settings,
            classification = blockedClass,
            isSavedContact = false,
            isVip = false,
            isExplicitlyBlocked = true
        )
        assertTrue(blockedDecision.shouldBlock)
        assertEquals(NumberCategory.SPAM, blockedClass.category)
    }

    @Test
    fun `scheduled overnight extreme silence activates inside window`() {
        val settings = ProtectionSettings(
            mode = ProtectionMode.IDENTIFY_AND_DECIDE,
            scheduleEnabled = true,
            scheduleStartHour = 22,
            scheduleStartMinute = 0,
            scheduleEndHour = 7,
            scheduleEndMinute = 0
        )
        val unknownClass = ClassificationEngine.classifyCall("+51900111222", isSavedContact = false)

        val nightDecision = ClassificationEngine.decideCallScreening(
            rawNumber = "+51900111222",
            settings = settings,
            classification = unknownClass,
            isSavedContact = false,
            isVip = false,
            isExplicitlyBlocked = false,
            currentHour = 23,
            currentMinute = 30
        )
        assertEquals(ProtectionMode.EXTREME_SILENCE, nightDecision.effectiveMode)
        assertTrue(nightDecision.shouldBlock)

        val dayDecision = ClassificationEngine.decideCallScreening(
            rawNumber = "+51900111222",
            settings = settings,
            classification = unknownClass,
            isSavedContact = false,
            isVip = false,
            isExplicitlyBlocked = false,
            currentHour = 14,
            currentMinute = 15
        )
        assertEquals(ProtectionMode.IDENTIFY_AND_DECIDE, dayDecision.effectiveMode)
        assertFalse(dayDecision.shouldBlock)
    }

    @Test
    fun `call classification detects business toll-free and spoofed spam`() {
        val tollFree = ClassificationEngine.classifyCall("0800 12345", isSavedContact = false)
        assertEquals(NumberCategory.BUSINESS, tollFree.category)

        val spoofed = ClassificationEngine.classifyCall("000000000", isSavedContact = false)
        assertEquals(NumberCategory.SPAM, spoofed.category)

        val hidden = ClassificationEngine.classifyCall("", isSavedContact = false)
        assertEquals(NumberCategory.SPAM, hidden.category)
    }

    @Test
    fun `sms classification separates phishing spam, business OTP, and saved contacts`() {
        val phishing = ClassificationEngine.classifySms(
            sender = "+51912345678",
            body = "URGENTE: Tu cuenta bloqueada, verifica tu cuenta en http://bit.ly/estafa123",
            isSavedContact = false
        )
        assertEquals(NumberCategory.SPAM, phishing.category)
        assertNull(phishing.otpCode)

        val otpSms = ClassificationEngine.classifySms(
            sender = "BBVA",
            body = "Tu código de verificación BBVA es 482910. No compartas este código.",
            isSavedContact = false
        )
        assertEquals(NumberCategory.BUSINESS, otpSms.category)
        assertEquals("482910", otpSms.otpCode)

        val contactSms = ClassificationEngine.classifySms(
            sender = "+51987654321",
            body = "Hola, ¿ya llegaste a casa?",
            isSavedContact = true,
            contactName = "Carlos"
        )
        assertEquals(NumberCategory.CONTACT, contactSms.category)
    }
}
