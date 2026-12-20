package io.github.hastagaming.openw.contract

/** Incremented on every incompatible change to this module. See docs/ow/runtime-contract.md. */
object ContractVersion {
    const val CURRENT: Int = 1
}

enum class ExecutionMode { NATIVE_PROCESS, EMBEDDED_RUNTIME, REMOTE_SERVER, REMOTE_API }

enum class SupportLevel { VERIFIED, EXPERIMENTAL, PLANNED, UNSUPPORTED }

enum class Access { READ, READ_WRITE }

enum class Capability {
    STREAMING_OUTPUT,
    TOOL_CALLS,
    FILE_READ,
    FILE_WRITE,
    SHELL_COMMANDS,
    SESSION_RESUME,
    MULTI_TURN,
    IMAGE_INPUT,
    CUSTOM_PROVIDER,
}

data class RuntimeDescriptor(
    val agentId: AgentId,
    val displayName: String,
    val runtimeVersion: String,
    val mode: ExecutionMode,
    val supportLevel: SupportLevel,
    val contractVersion: Int,
) {
    init {
        require(displayName.isNotBlank()) { "displayName must not be blank" }
        require(contractVersion >= 1) { "contractVersion must be >= 1" }
    }
}

data class CapabilitySet(
    val supported: Set<Capability>,
    val notes: Map<Capability, String> = emptyMap(),
) {
    init {
        require(notes.keys.all { it in supported }) { "notes may only describe supported capabilities" }
    }

    operator fun contains(capability: Capability): Boolean = capability in supported

    companion object {
        val NONE = CapabilitySet(emptySet())
    }
}

data class RuntimeConfig(
    val dataDir: String,
    val maxConcurrentSessions: Int,
    val environment: Map<String, String> = emptyMap(),
) {
    init {
        require(dataDir.isNotBlank()) { "dataDir must not be blank" }
        require(maxConcurrentSessions in 1..MAX_SESSIONS) { "maxConcurrentSessions must be in 1..$MAX_SESSIONS" }
        require(environment.keys.all { ENV_NAME.matches(it) }) { "environment names must match [A-Za-z_][A-Za-z0-9_]*" }
    }

    private companion object {
        const val MAX_SESSIONS = 64
        val ENV_NAME = Regex("^[A-Za-z_][A-Za-z0-9_]*$")
    }
}

sealed interface InitResult {
    data object Ready : InitResult
    data class Failed(val reason: String) : InitResult
}

data class WorkspaceGrant(
    val workspaceId: WorkspaceId,
    val rootPath: String,
    val access: Access,
    val allowedPaths: List<String> = emptyList(),
) {
    init {
        require(rootPath.isNotBlank()) { "rootPath must not be blank" }
        require(allowedPaths.none { it.startsWith("/") || ".." in it.split('/') }) {
            "allowedPaths must be relative and must not contain '..'"
        }
    }
}

data class CredentialGrant(val credentialId: CredentialId, val scope: String) {
    init {
        require(SCOPE.matches(scope)) { "scope must be 1-64 characters of letters, digits, '.', '_' or '-'" }
    }

    private companion object {
        val SCOPE = Regex("^[A-Za-z0-9._-]{1,64}$")
    }
}

data class OpenSessionRequest(
    val requestId: String,
    val workspace: WorkspaceGrant,
    val credentials: List<CredentialGrant> = emptyList(),
    val providerProfileId: String? = null,
    val systemPrompt: String? = null,
) {
    init {
        require(requestId.isNotBlank()) { "requestId must not be blank" }
    }
}

data class Attachment(val name: String, val mimeType: String, val path: String)

sealed interface AgentCommand {
    data class Prompt(val text: String, val attachments: List<Attachment> = emptyList()) : AgentCommand {
        init { require(text.isNotBlank()) { "prompt text must not be blank" } }
    }

    data class ToolResult(val callId: String, val output: String, val isError: Boolean) : AgentCommand
}

sealed interface CancelReason {
    data object User : CancelReason
    data object Timeout : CancelReason
    data object Shutdown : CancelReason
}

class SessionCheckpoint(
    val sessionId: SessionId,
    val agentId: AgentId,
    val schemaVersion: Int,
    payload: ByteArray,
) {
    val payload: ByteArray = payload.copyOf()
        get() = field.copyOf()

    init { require(schemaVersion >= 1) { "schemaVersion must be >= 1" } }

    override fun equals(other: Any?): Boolean =
        other is SessionCheckpoint &&
            sessionId == other.sessionId &&
            agentId == other.agentId &&
            schemaVersion == other.schemaVersion &&
            payload.contentEquals(other.payload)

    override fun hashCode(): Int {
        var h = sessionId.hashCode()
        h = 31 * h + agentId.hashCode()
        h = 31 * h + schemaVersion
        h = 31 * h + payload.contentHashCode()
        return h
    }

    override fun toString(): String = "SessionCheckpoint(sessionId=$sessionId, agentId=$agentId, schemaVersion=$schemaVersion, payloadBytes=${payload.size})"
}
