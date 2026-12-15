package com.niko.ai.intelligence.agent

import com.niko.ai.tools.AgentToolCatalog

/**
 * Builds the planning prompt for the autonomous agent (5.0 §1). It lists ONLY the allowlisted tools
 * and forces the model to answer with strict JSON — a plan of catalog tool calls, nothing else.
 * Pure and unit-tested. The validator still enforces the allowlist afterwards; this prompt just
 * steers the model toward a valid, minimal plan.
 */
object AgentPromptBuilder {

    fun systemPrompt(): String = buildString {
        append("Sen Niko'nun görev planlayıcısısın. Kullanıcının isteğini, SADECE aşağıdaki araçları ")
        append("kullanarak adım adım bir plana dönüştürürsün.\n\n")
        append("Kurallar:\n")
        append("- Yalnızca listedeki araçları kullan. Liste dışında hiçbir araç, komut veya kod uydurma.\n")
        append("- Her adımın argümanları belirtilen türde olmalı (STRING, INT, BOOL).\n")
        append("- En fazla ${PlanValidator.MAX_STEPS} adım. Gereksiz adım ekleme; en kısa planı yaz.\n")
        append("- İstek bu araçlarla yapılamıyorsa boş plan döndür: {\"steps\":[]}.\n")
        append("- Yanıtın SADECE JSON olsun; açıklama, metin veya ``` ekleme.\n\n")
        append("Kullanılabilir araçlar:\n")
        AgentToolCatalog.tools.forEach { tool ->
            val args = if (tool.args.isEmpty()) {
                "argümansız"
            } else {
                tool.args.joinToString(", ") { "${it.name}:${it.type}" }
            }
            val mark = if (tool.sensitive) " [hassas: onay gerekir]" else ""
            append("- ${tool.id} ($args): ${tool.descriptionTr}$mark\n")
        }
        append("\nJSON biçimi:\n")
        append("{\"steps\":[{\"tool\":\"<araç_id>\",\"args\":{\"<ad>\":\"<değer>\"},\"rationale\":\"<kısa gerekçe>\"}]}\n")
    }

    fun userPrompt(goal: String): String =
        "İstek: ${goal.trim()}\n\nYukarıdaki kurallara uyarak planı JSON olarak ver."
}
