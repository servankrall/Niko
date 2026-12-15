package com.niko.ai.tools

import com.niko.ai.domain.agent.ArgType

/**
 * The agent's tool framework (5.0 §4): the ONLY actions an AI-proposed plan may contain. It mirrors
 * the [ToolRegistry] allowlist — nothing outside this catalog can be planned or executed, and every
 * argument is validated against these specs. No shell, no arbitrary code, ever.
 *
 * Pure (no Android imports) so the catalog and all validation are unit-testable.
 */
object AgentToolCatalog {

    data class ArgSpec(val name: String, val type: ArgType, val required: Boolean = true)

    data class ToolSpec(
        val id: String,
        val titleTr: String,
        val descriptionTr: String,
        val args: List<ArgSpec> = emptyList(),
        /** Sensitive = writes data, changes state, or touches hardware → needs explicit confirmation. */
        val sensitive: Boolean = false,
    )

    val tools: List<ToolSpec> = listOf(
        // --- Read-only / benign ---
        ToolSpec("read_time", "Saati söyle", "Şu anki saati söyler."),
        ToolSpec("read_date", "Tarihi söyle", "Bugünün tarihini söyler."),
        ToolSpec(
            "calculate", "Hesapla", "Bir aritmetik işlemi hesaplar.",
            args = listOf(ArgSpec("expression", ArgType.STRING)),
        ),
        ToolSpec("read_battery", "Pil durumu", "Pil yüzdesini ve şarj durumunu söyler."),
        ToolSpec("read_storage", "Depolama durumu", "Boş ve toplam depolamayı söyler."),
        ToolSpec("read_network", "Bağlantı durumu", "İnternet bağlantı türünü söyler."),
        ToolSpec(
            "open_app", "Uygulama aç", "İzin listesindeki bir uygulamayı açar.",
            args = listOf(ArgSpec("app", ArgType.STRING)),
        ),
        ToolSpec("show_reminders", "Hatırlatıcıları göster", "Aktif hatırlatıcıları listeler."),
        ToolSpec("show_projects", "Projeleri göster", "Kayıtlı projeleri listeler."),
        ToolSpec("open_notes", "Notları aç", "Hafıza/not ekranını açar."),

        // --- Sensitive (write / state change / hardware) → confirmation required ---
        ToolSpec(
            "set_reminder", "Hatırlatıcı kur", "Belirtilen dakika sonrasına hatırlatıcı kurar.",
            args = listOf(ArgSpec("title", ArgType.STRING), ArgSpec("delay_minutes", ArgType.INT)),
            sensitive = true,
        ),
        ToolSpec(
            "remember_note", "Not kaydet", "Bir notu kalıcı hafızaya kaydeder.",
            args = listOf(ArgSpec("content", ArgType.STRING)),
            sensitive = true,
        ),
        ToolSpec(
            "toggle_flashlight", "Fener", "Feneri açar veya kapatır.",
            args = listOf(ArgSpec("on", ArgType.BOOL)),
            sensitive = true,
        ),
        ToolSpec(
            "set_connectivity", "Çevrimiçi/çevrimdışı", "Çevrimiçi veya çevrimdışı moda geçer.",
            args = listOf(ArgSpec("online", ArgType.BOOL)),
            sensitive = true,
        ),
    )

    private val byId: Map<String, ToolSpec> = tools.associateBy { it.id }

    fun find(id: String): ToolSpec? = byId[id]

    fun isKnown(id: String): Boolean = id in byId

    fun isSensitive(id: String): Boolean = byId[id]?.sensitive == true
}
