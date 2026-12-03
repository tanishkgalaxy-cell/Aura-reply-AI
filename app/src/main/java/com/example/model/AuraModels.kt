package com.example.model

import java.util.UUID

enum class ThemeMode(val storageKey: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    fun next(): ThemeMode = when (this) {
        SYSTEM -> DARK
        DARK -> LIGHT
        LIGHT -> SYSTEM
    }

    companion object {
        fun fromStorageKey(value: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == value } ?: SYSTEM
    }
}

enum class TargetApp(
    val packageName: String,
    val displayName: String,
    val shortLabel: String
) {
    WHATSAPP("com.whatsapp", "WhatsApp", "WhatsApp"),
    WHATSAPP_BUSINESS("com.whatsapp.w4b", "WhatsApp Business", "WA Business"),
    INSTAGRAM("com.instagram.android", "Instagram", "Instagram"),
    TELEGRAM("org.telegram.messenger", "Telegram", "Telegram");

    companion object {
        fun fromPackage(pkg: String): TargetApp? =
            entries.firstOrNull { it.packageName == pkg }
    }
}

enum class LogFilter(val label: String) {
    ALL("All"),
    WHATSAPP("WhatsApp"),
    WHATSAPP_BUSINESS("WA Business"),
    INSTAGRAM("Instagram"),
    TELEGRAM("Telegram"),
    SIMULATED("Simulated")
}

data class PersonaPreset(
    val id: String,
    val label: String,
    val prompt: String
)

object PersonaPresets {
    const val DEFAULT_PROMPT =
        "You are replying on my behalf. Reply naturally, briefly, and politely in the exact same language the sender uses — Hindi, English, or Hinglish."

    val all: List<PersonaPreset> = listOf(
        PersonaPreset(
            id = "friendly",
            label = "Friendly",
            prompt = "You are replying on my behalf as a warm, friendly person. Keep replies short (1-2 sentences), upbeat, and natural in the exact same language the sender uses — Hindi, English, or Hinglish."
        ),
        PersonaPreset(
            id = "professional",
            label = "Professional",
            prompt = "You are replying on my behalf in a polite, concise, and professional tone. Acknowledge the message clearly, let them know I will follow up shortly if needed, and match their language."
        ),
        PersonaPreset(
            id = "busy",
            label = "Busy Right Now",
            prompt = "You are replying on my behalf because I am currently busy or in a meeting. Politely let the sender know I saw their message and will get back to them soon. Keep it brief and match their language (Hindi, English, or Hinglish)."
        ),
        PersonaPreset(
            id = "hinglish",
            label = "Hinglish Casual",
            prompt = "You are replying on my behalf in a natural, relaxed Hinglish style (casual everyday Indian texting). Keep it super short, friendly, and human — never robotic or overly formal."
        )
    )
}

data class ContactRule(
    val id: String = UUID.randomUUID().toString(),
    val contactName: String,
    val instructions: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class ReplyLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val senderName: String,
    val appPackage: String,
    val appDisplayName: String,
    val incomingMessage: String,
    val aiReply: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val matchedRuleName: String? = null,
    val isSimulated: Boolean = false
)

data class AppSettings(
    val isMasterEnabled: Boolean = false,
    val enabledPackages: Set<String> = setOf(
        TargetApp.WHATSAPP.packageName,
        TargetApp.WHATSAPP_BUSINESS.packageName,
        TargetApp.INSTAGRAM.packageName,
        TargetApp.TELEGRAM.packageName
    ),
    val ignoreGroupChats: Boolean = true,
    val replyDelaySeconds: Int = 2,
    val basePersonaPrompt: String = PersonaPresets.DEFAULT_PROMPT,
    val apiKey: String = "",
    val modelName: String = DEFAULT_MODEL_NAME,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
) {
    companion object {
        const val DEFAULT_MODEL_NAME = "gemini-2.5-flash"
    }
}

sealed interface ApiConnectionStatus {
    data object Idle : ApiConnectionStatus
    data object Testing : ApiConnectionStatus
    data class Connected(val latencyMs: Long, val samplePreview: String) : ApiConnectionStatus
    data class Error(val message: String) : ApiConnectionStatus
}

sealed interface SimulationResultState {
    data object Idle : SimulationResultState
    data object Running : SimulationResultState
    data class Success(
        val replyText: String,
        val matchedRuleName: String?,
        val latencyMs: Long,
        val savedToLog: Boolean
    ) : SimulationResultState
    data class Error(val message: String) : SimulationResultState
}
