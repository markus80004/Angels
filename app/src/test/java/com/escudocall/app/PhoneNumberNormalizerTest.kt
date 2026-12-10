package com.escudocall.app

import com.escudocall.app.domain.PhoneNumberNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumberNormalizerTest {

    @Test
    fun `normalize strips formatting and preserves leading plus`() {
        assertEquals("+51987654321", PhoneNumberNormalizer.normalize("+51 987-654-321"))
        assertEquals("987654321", PhoneNumberNormalizer.normalize("(987) 654.321"))
        assertEquals("BBVA", PhoneNumberNormalizer.normalize(" bbva "))
        assertEquals("", PhoneNumberNormalizer.normalize("Private"))
        assertEquals("", PhoneNumberNormalizer.normalize(null))
    }

    @Test
    fun `numbersMatch handles international and local formats`() {
        assertTrue(PhoneNumberNormalizer.numbersMatch("+51 987 654 321", "987654321"))
        assertTrue(PhoneNumberNormalizer.numbersMatch("+1 (555) 234-5678", "5552345678"))
        assertTrue(PhoneNumberNormalizer.numbersMatch("Interbank", "INTERBANK"))
        assertFalse(PhoneNumberNormalizer.numbersMatch("987654321", "987654322"))
    }

    @Test
    fun `matchesPrefixRule detects both exact and country-code prefixes`() {
        assertTrue(PhoneNumberNormalizer.matchesPrefixRule("017001234", "01700"))
        assertTrue(PhoneNumberNormalizer.matchesPrefixRule("+5117001234", "1700"))
        assertTrue(PhoneNumberNormalizer.matchesPrefixRule("+51 0800 12345", "0800"))
        assertFalse(PhoneNumberNormalizer.matchesPrefixRule("+51999111222", "1700"))
    }
}
