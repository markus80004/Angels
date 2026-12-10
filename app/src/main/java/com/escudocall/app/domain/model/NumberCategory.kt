package com.escudocall.app.domain.model

enum class NumberCategory(
    val label: String,
    val pluralLabel: String
) {
    CONTACT(
        label = "Contacto",
        pluralLabel = "Contactos"
    ),
    BUSINESS(
        label = "Empresarial",
        pluralLabel = "Empresariales"
    ),
    SPAM(
        label = "Spam",
        pluralLabel = "Spam"
    ),
    UNKNOWN(
        label = "Desconocido",
        pluralLabel = "Desconocidos"
    );

    companion object {
        fun fromNameOrDefault(name: String?, default: NumberCategory = UNKNOWN): NumberCategory {
            if (name.isNullOrBlank()) return default
            return entries.firstOrNull { it.name == name } ?: default
        }
    }
}
