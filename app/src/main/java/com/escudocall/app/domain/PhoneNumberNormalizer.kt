package com.escudocall.app.domain

object PhoneNumberNormalizer {

    private val privateLabels = setOf(
        "private", "privado", "unknown", "desconocido", "anonymous",
        "anónimo", "anonimo", "restricted", "restringido", "oculto", "-1", "-2", "-3"
    )

    fun isPrivateOrEmpty(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return true
        return trimmed.lowercase() in privateLabels
    }

    fun isAlphanumericSender(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return false
        return trimmed.any { it.isLetter() }
    }

    /**
     * Normalizes a phone number or alphanumeric SMS sender into a canonical key.
     * - Phone numbers: keeps leading '+' (if present) and digits only.
     * - Alphanumeric senders (e.g., "BBVA", "Interbank"): trimmed uppercase.
     */
    fun normalize(raw: String?): String {
        if (isPrivateOrEmpty(raw)) return ""
        val trimmed = raw!!.trim()
        if (isAlphanumericSender(trimmed)) {
            return trimmed.uppercase()
        }
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return if (hasPlus) "+$digits" else digits
    }

    fun digitsOnly(raw: String?): String {
        if (isPrivateOrEmpty(raw)) return ""
        return raw!!.filter { it.isDigit() }
    }

    /**
     * Loose equality supporting country code differences (e.g., "+51987654321" vs "987654321").
     */
    fun numbersMatch(first: String?, second: String?): Boolean {
        val normA = normalize(first)
        val normB = normalize(second)
        if (normA.isEmpty() || normB.isEmpty()) return false
        if (normA == normB) return true

        if (isAlphanumericSender(normA) || isAlphanumericSender(normB)) {
            return normA.equals(normB, ignoreCase = true)
        }

        val digitsA = digitsOnly(normA)
        val digitsB = digitsOnly(normB)
        if (digitsA == digitsB) return true

        val minLen = minOf(digitsA.length, digitsB.length)
        if (minLen >= 8) {
            val tailA = digitsA.takeLast(minLen)
            val tailB = digitsB.takeLast(minLen)
            if (tailA == tailB) return true
        }
        return false
    }

    fun matchesPrefixRule(candidate: String?, prefixPattern: String?): Boolean {
        val normCandidate = normalize(candidate)
        val normPattern = normalize(prefixPattern)
        if (normCandidate.isEmpty() || normPattern.isEmpty()) return false

        if (normCandidate.startsWith(normPattern, ignoreCase = true)) return true

        val digitsCandidate = digitsOnly(normCandidate)
        val digitsPattern = digitsOnly(normPattern)
        if (digitsPattern.isNotEmpty() && digitsCandidate.startsWith(digitsPattern)) return true

        // Also match local prefix after a 1-3 digit country code (e.g., +511700... matching "1700")
        if (normCandidate.startsWith("+") && digitsPattern.length >= 3 && digitsCandidate.length > digitsPattern.length) {
            for (ccLen in 1..3) {
                if (digitsCandidate.length > ccLen && digitsCandidate.substring(ccLen).startsWith(digitsPattern)) {
                    return true
                }
            }
        }
        return false
    }

    fun formatForDisplay(raw: String?): String {
        if (isPrivateOrEmpty(raw)) return "Número oculto"
        val trimmed = raw!!.trim()
        if (isAlphanumericSender(trimmed)) return trimmed

        val digits = digitsOnly(trimmed)
        val hasPlus = trimmed.startsWith("+")
        return when {
            hasPlus && digits.length == 11 -> "+${digits.substring(0, 2)} ${digits.substring(2, 5)} ${digits.substring(5, 8)} ${digits.substring(8)}"
            hasPlus && digits.length == 12 -> "+${digits.substring(0, 2)} ${digits.substring(2, 5)} ${digits.substring(5, 8)} ${digits.substring(8)}"
            !hasPlus && digits.length == 9 -> "${digits.substring(0, 3)} ${digits.substring(3, 6)} ${digits.substring(6)}"
            !hasPlus && digits.length == 10 -> "${digits.substring(0, 3)} ${digits.substring(3, 6)} ${digits.substring(6)}"
            else -> trimmed
        }
    }
}
