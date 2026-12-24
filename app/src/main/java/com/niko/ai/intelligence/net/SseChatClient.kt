package com.niko.ai.intelligence.net

import com.niko.ai.domain.ai.AiChatRequest
import com.niko.ai.domain.ai.AiStreamEvent
import com.niko.ai.domain.ai.ChatMessage
import com.niko.ai.domain.ai.Role
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Streams an OpenAI-compatible /chat/completions SSE response as [AiStreamEvent]s.
 * Collecting with cancellation cancels the underlying HTTP call (Part 4: request cancellation).
 */
class SseChatClient(
    private val client: OkHttpClient,
    private val json: Json,
) {

    fun stream(
        url: String,
        authHeader: Pair<String, String>?,
        request: AiChatRequest,
    ): Flow<AiStreamEvent> = flow {
        val dto = ChatRequestDto(
            model = request.model,
            messages = request.messages.map { ChatMsgDto(it.role.wire(), it.content) },
            temperature = request.temperature.toDouble(),
            maxTokens = request.maxTokens,
            stream = true,
            reasoningEffort = request.reasoningEffort,
        )
        val body = json.encodeToString(ChatRequestDto.serializer(), dto)
            .toRequestBody("application/json; charset=utf-8".toMediaType())

        val builder = Request.Builder()
            .url(url)
            .addHeader("Accept", "text/event-stream")
            .post(body)
        authHeader?.let { (name, value) -> builder.addHeader(name, value) }

        val call = client.newCall(builder.build())
        val full = StringBuilder()
        try {
            val response = call.execute()
            response.use { resp ->
                if (!resp.isSuccessful) {
                    val detail = runCatching { resp.body?.string()?.take(300) }.getOrNull().orEmpty()
                    emit(
                        AiStreamEvent.Failed(
                            reason = httpError(resp.code, detail),
                            recoverable = resp.code == 429 || resp.code in 500..599,
                        ),
                    )
                    return@use
                }
                val source = resp.body?.source()
                if (source == null) {
                    emit(AiStreamEvent.Failed("Sunucudan boş yanıt geldi."))
                    return@use
                }
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = source.readUtf8Line() ?: break
                    if (line.isBlank() || !line.startsWith("data:")) continue
                    val payload = line.removePrefix("data:").trim()
                    if (payload == "[DONE]") break
                    val chunk = runCatching { json.decodeFromString(ChatChunkDto.serializer(), payload) }.getOrNull()
                        ?: continue
                    val delta = chunk.choices.firstOrNull()?.delta?.content
                    if (!delta.isNullOrEmpty()) {
                        full.append(delta)
                        emit(AiStreamEvent.Token(delta))
                    }
                }
                emit(AiStreamEvent.Completed(full.toString(), usage = null))
            }
        } catch (e: CancellationException) {
            call.cancel()
            throw e
        } catch (e: Exception) {
            emit(AiStreamEvent.Failed(e.message ?: "Ağ hatası", recoverable = true))
        } finally {
            if (!call.isCanceled()) call.cancel()
        }
    }.flowOn(Dispatchers.IO)

    private fun Role.wire(): String = when (this) {
        Role.SYSTEM -> "system"
        Role.USER -> "user"
        Role.ASSISTANT -> "assistant"
    }

    private fun httpError(code: Int, detail: String): String = when (code) {
        401, 403 -> "Yetki hatası (HTTP $code). API anahtarını kontrol et."
        429 -> "Kullanım sınırı aşıldı (HTTP 429). Sağlayıcının kotası dolmuş olabilir."
        in 500..599 -> "Sağlayıcı sunucu hatası (HTTP $code). Biraz sonra tekrar dene."
        else -> "İstek başarısız (HTTP $code). ${detail.take(140)}"
    }

    companion object {
        /** Helper so callers can build a message list fluently. */
        fun messages(vararg msgs: ChatMessage): List<ChatMessage> = msgs.toList()
    }
}
