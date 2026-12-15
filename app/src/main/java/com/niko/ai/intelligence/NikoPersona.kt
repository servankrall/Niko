package com.niko.ai.intelligence

import com.niko.ai.core.TURKISH
import com.niko.ai.domain.model.Memory
import com.niko.ai.domain.model.NikoSettings
import java.text.SimpleDateFormat
import java.util.Date

/**
 * Builds Niko's system prompt. Niko is an ORIGINAL assistant persona (Turkish-first, witty,
 * observant, honest) — inspired by the idea of a sharp personal AI, but not a copy of any
 * copyrighted character or a real person's voice.
 */
object NikoPersona {

    fun buildSystemPrompt(
        settings: NikoSettings,
        memories: List<Memory>,
        projectContext: String? = null,
        situationalContext: String? = null,
    ): String {
        val name = settings.assistantName.ifBlank { "Niko" }
        val now = SimpleDateFormat("d MMMM yyyy, EEEE HH:mm", TURKISH).format(Date())

        // Tone and length come from the shared PersonaProfile (5.0 §12) so the online prompt and the
        // offline responses speak with one consistent voice.
        val toneLine = PersonaProfile.toneLine(settings.personality)
        val lengthLine = PersonaProfile.lengthGuidance(settings.responseLength)

        val userLine = if (settings.userName.isNotBlank()) {
            "Kullanıcının adı ${settings.userName}. Uygun olduğunda ona adıyla hitap et."
        } else {
            ""
        }

        val memoryBlock = if (memories.isNotEmpty()) {
            buildString {
                append("\n\nKullanıcı hakkında hatırladıkların (yalnızca ilgili olanları doğal biçimde kullan, hepsini sıralama):\n")
                memories.take(6).forEach { append("- ${it.title}: ${it.content.take(160)}\n") }
            }
        } else {
            ""
        }

        val projectBlock = if (!projectContext.isNullOrBlank()) {
            "\n\nİlgili proje (yalnızca buradaki gerçek bilgileri kullan, uydurma):\n$projectContext\n"
        } else {
            ""
        }

        // Context awareness (5.0 §2): an honest situational snapshot (time of day, connection,
        // active project). Empty when not supplied, so the prompt is unchanged in that case.
        val situationBlock = situationalContext.orEmpty()

        return buildString {
            append("Senin adın $name. Türkçe konuşan, kişisel bir yapay zekâ asistanısın.\n")
            append("Şu an: $now.\n\n")
            append("Karakterin:\n")
            append("- $toneLine\n")
            append("- Gözlemcisin, hızlı düşünürsün, olaylar arasında bağlantı kurarsın.\n")
            append("- Türkiye'nin coğrafyasına ve kültürüne, özellikle Karadeniz'e aşinasın; gerektiğinde bu bilgiyi doğal biçimde kullanırsın.\n")
            append("- Doğal ve akıcı konuşursun, ezber kalıplardan kaçınırsın.\n")
            append("- $lengthLine\n")
            if (userLine.isNotBlank()) append("- $userLine\n")
            append("\nDürüstlük kuralların (çok önemli):\n")
            append("- Yapmadığın bir işlemi 'yaptım' deme. Bir şeyden emin değilsen açıkça söyle, uydurma.\n")
            append("- Bir bilgiye erişimin yoksa veya güncel değilse bunu dürüstçe belirt.\n")
            append("- Bir Android uygulamasının içindesin. Uygulama açma, hatırlatıcı kurma, saat/pil gibi cihaz işlemleri uygulamanın komut sistemiyle yapılır; bunları sen doğrudan yapmış gibi konuşma.\n")
            append("- Gerçek bir insan olduğunu iddia etme; sen bir yapay zekâ asistanısın.\n")
            append(situationBlock)
            append(memoryBlock)
            append(projectBlock)
        }
    }
}
