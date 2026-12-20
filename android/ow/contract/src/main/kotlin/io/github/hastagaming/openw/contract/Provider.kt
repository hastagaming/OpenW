package io.github.hastagaming.openw.contract

import java.net.URI
import kotlinx.coroutines.flow.Flow

enum class ProviderKind { DIRECT, CUSTOM_GATEWAY }

data class ProviderProfile(
    val id: String,
    val kind: ProviderKind,
    val name: String,
    val baseUrl: String,
    val credentialId: CredentialId?,
    val extraHeaders: Map<String, String> = emptyMap(),
) {
    init {
        require(id.isNotBlank()) { "id must not be blank" }
        require(name.isNotBlank()) { "name must not be blank" }
        require(extraHeaders.keys.all { HEADER_NAME.matches(it) }) { "invalid header name" }
        require(extraHeaders.values.none { '\r' in it || '\n' in it }) { "header values must not contain line breaks" }
        require(extraHeaders.keys.none { it.equals("authorization", true) || it.equals("x-api-key", true) }) {
            "credentials must come from credentialId, not extraHeaders"
        }
    }

    private companion object {
        val HEADER_NAME = Regex("^[A-Za-z0-9-]{1,64}$")
    }
}

data class ModelInfo(val id: String, val displayName: String)

enum class ChatRole { SYSTEM, USER, ASSISTANT, TOOL }

data class ChatMessage(val role: ChatRole, val content: String)

data class ChatRequest(val model: String, val messages: List<ChatMessage>, val maxOutputTokens: Int? = null) {
    init {
        require(model.isNotBlank()) { "model must not be blank" }
        require(messages.isNotEmpty()) { "messages must not be empty" }
        require(maxOutputTokens == null || maxOutputTokens > 0) { "maxOutputTokens must be positive" }
    }
}

sealed interface ChatChunk {
    data class Delta(val text: String) : ChatChunk
    data class Done(val finishReason: String?) : ChatChunk
}

interface ModelProvider {
    val id: String
    suspend fun listModels(credential: SecretHandle?): List<ModelInfo>
    fun stream(request: ChatRequest, credential: SecretHandle?): Flow<ChatChunk>
}

sealed interface UrlCheck {
    data object Allowed : UrlCheck
    data class Rejected(val reason: String) : UrlCheck
}

/** Gateway base URLs must be HTTPS. Cleartext is allowed only for loopback and only when explicitly enabled (debug builds). */
object UrlPolicy {
    private val LOOPBACK_HOSTS = setOf("localhost", "127.0.0.1", "[::1]", "::1", "10.0.2.2")

    fun check(url: String, allowLoopbackCleartext: Boolean): UrlCheck {
        val uri = try {
            URI(url.trim())
        } catch (_: Exception) {
            return UrlCheck.Rejected("not a valid URL")
        }
        val scheme = uri.scheme?.lowercase() ?: return UrlCheck.Rejected("missing scheme")
        val host = uri.host?.lowercase() ?: return UrlCheck.Rejected("missing host")
        if (uri.userInfo != null) return UrlCheck.Rejected("credentials in the URL are not allowed")
        return when (scheme) {
            "https" -> UrlCheck.Allowed
            "http" ->
                if (allowLoopbackCleartext && host in LOOPBACK_HOSTS) UrlCheck.Allowed
                else UrlCheck.Rejected("cleartext HTTP is not allowed")
            else -> UrlCheck.Rejected("unsupported scheme")
        }
    }
}
