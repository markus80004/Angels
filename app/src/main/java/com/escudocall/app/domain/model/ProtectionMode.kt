package com.escudocall.app.domain.model

enum class ProtectionMode(
    val title: String,
    val shortTitle: String,
    val description: String
) {
    EXTREME_SILENCE(
        title = "Modo Silencio Extremo",
        shortTitle = "Silencio Extremo",
        description = "Bloquea todas las llamadas entrantes excepto a tus contactos agendados y lista VIP."
    ),
    IDENTIFY_AND_DECIDE(
        title = "Modo Identificador Activo",
        shortTitle = "Identificador",
        description = "Muestra en pantalla quién te llama con opciones rápidas para bloquearlo o agregarlo."
    ),
    PAUSED(
        title = "Protección Pausada",
        shortTitle = "Pausado",
        description = "Permite todas las llamadas temporalmente sin bloqueos ni ventanas flotantes."
    )
}

enum class BlockAction(
    val title: String,
    val description: String
) {
    REJECT_SILENT(
        title = "Rechazar silenciosamente",
        description = "Cuelga automáticamente la llamada sin hacer sonar el teléfono."
    ),
    SILENCE_ONLY(
        title = "Solo silenciar",
        description = "No suena ni vibra, enviando la llamada directo al buzón."
    )
}

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Oscuro")
}
