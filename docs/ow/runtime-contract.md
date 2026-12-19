# Runtime and provider contracts

These are the stable contracts in `:ow:contract` (package `io.github.hastagaming.openw.contract`). The
module is plain Kotlin/JVM and has no Android types. Everything below is the definition the
implementation must match.

## Identifiers and descriptors

```kotlin
@JvmInline value class AgentId(val value: String)
@JvmInline value class SessionId(val value: String)
@JvmInline value class ExecutionId(val value: String)
@JvmInline value class CredentialId(val value: String)
@JvmInline value class WorkspaceId(val value: String)

enum class ExecutionMode { NATIVE_PROCESS, EMBEDDED_RUNTIME, REMOTE_SERVER, REMOTE_API }
enum class SupportLevel { VERIFIED, EXPERIMENTAL, PLANNED, UNSUPPORTED }

data class RuntimeDescriptor(
    val agentId: AgentId,
    val displayName: String,
    val runtimeVersion: String,
    val mode: ExecutionMode,
    val supportLevel: SupportLevel,
    val contractVersion: Int,
)
```

`contractVersion` is an integer that increases on every incompatible change. The engine refuses to load an
adapter whose `contractVersion` it does not support.

## Capabilities

```kotlin
enum class Capability {
    STREAMING_OUTPUT, TOOL_CALLS, FILE_READ, FILE_WRITE, SHELL_COMMANDS,
    SESSION_RESUME, MULTI_TURN, IMAGE_INPUT, CUSTOM_PROVIDER,
}

data class CapabilitySet(val supported: Set<Capability>, val notes: Map<Capability, String>)
```

Capabilities are discovered at runtime by `discoverCapabilities()` and shown in the UI. An adapter must
report only what it has verified through the running agent, never what its documentation claims.

## Runtime interface

```kotlin
interface AgentRuntime {
    val descriptor: RuntimeDescriptor

    suspend fun initialize(config: RuntimeConfig): InitResult
    suspend fun discoverCapabilities(): CapabilitySet

    suspend fun openSession(request: OpenSessionRequest): SessionId
    suspend fun resumeSession(checkpoint: SessionCheckpoint): SessionId
    suspend fun checkpoint(session: SessionId): SessionCheckpoint
    suspend fun closeSession(session: SessionId)

    fun events(session: SessionId): Flow<AgentEvent>
    suspend fun execute(session: SessionId, command: AgentCommand): ExecutionId
    suspend fun cancel(execution: ExecutionId, reason: CancelReason)

    suspend fun shutdown(deadlineMillis: Long)
}
```

Rules:

- `initialize` is called once per runtime instance before anything else. It returns `InitResult.Ready` or
  `InitResult.Failed(reason)`. It never throws for expected failures such as a missing binary.
- `openSession` and `resumeSession` are idempotent for the same request id.
- `execute` returns as soon as the execution is accepted. Progress and the final result arrive on
  `events(session)`.
- `cancel` is cooperative. The runtime emits `AgentEvent.Cancelled` when it has stopped. If it does not
  within the engine's deadline, the engine terminates the runtime's process or coroutine scope.
- `checkpoint` must be callable at any time from any state and must not block on the model.
- `shutdown` stops all sessions within `deadlineMillis`, then releases native resources.

## Requests

```kotlin
data class RuntimeConfig(
    val dataDir: String,
    val maxConcurrentSessions: Int,
    val environment: Map<String, String>,
)

data class OpenSessionRequest(
    val requestId: String,
    val workspace: WorkspaceGrant,
    val credentials: List<CredentialGrant>,
    val providerProfileId: String?,
    val systemPrompt: String?,
)

data class WorkspaceGrant(val workspaceId: WorkspaceId, val rootPath: String, val access: Access, val allowedPaths: List<String>)
enum class Access { READ, READ_WRITE }

data class CredentialGrant(val credentialId: CredentialId, val scope: String)

sealed interface AgentCommand {
    data class Prompt(val text: String, val attachments: List<Attachment>) : AgentCommand
    data class ToolResult(val callId: String, val output: String, val isError: Boolean) : AgentCommand
}

sealed interface CancelReason { data object User : CancelReason; data object Timeout : CancelReason; data object Shutdown : CancelReason }

data class SessionCheckpoint(val sessionId: SessionId, val agentId: AgentId, val schemaVersion: Int, val payload: ByteArray)
```

Credential grants carry ids, not secrets. The runtime asks the Key Vault facade it was given at
initialisation to resolve a grant at the moment it needs the value.

## Events

```kotlin
sealed interface AgentEvent {
    val sessionId: SessionId
    val sequence: Long

    data class Started(override val sessionId: SessionId, override val sequence: Long, val executionId: ExecutionId) : AgentEvent
    data class TextDelta(override val sessionId: SessionId, override val sequence: Long, val text: String) : AgentEvent
    data class ToolCall(override val sessionId: SessionId, override val sequence: Long, val callId: String, val name: String, val argumentsJson: String) : AgentEvent
    data class ToolOutput(override val sessionId: SessionId, override val sequence: Long, val callId: String, val output: String) : AgentEvent
    data class PermissionRequest(override val sessionId: SessionId, override val sequence: Long, val requestId: String, val action: String, val target: String) : AgentEvent
    data class Checkpointed(override val sessionId: SessionId, override val sequence: Long) : AgentEvent
    data class Completed(override val sessionId: SessionId, override val sequence: Long, val executionId: ExecutionId) : AgentEvent
    data class Failed(override val sessionId: SessionId, override val sequence: Long, val code: String, val message: String, val retryable: Boolean) : AgentEvent
    data class Cancelled(override val sessionId: SessionId, override val sequence: Long, val executionId: ExecutionId) : AgentEvent
}
```

`sequence` increases by one per session with no gaps. The engine stores events by `(sessionId,
sequence)` and uses the sequence to detect lost events after recovery.

## Provider contract

Providers are HTTP clients for model APIs. They are used by `REMOTE_API` adapters and by agents that
need a model endpoint.

```kotlin
interface ModelProvider {
    val id: String
    suspend fun listModels(credential: SecretHandle?): List<ModelInfo>
    fun stream(request: ChatRequest, credential: SecretHandle?): Flow<ChatChunk>
}

data class ProviderProfile(
    val id: String,
    val kind: ProviderKind,
    val baseUrl: String,
    val credentialId: CredentialId?,
    val extraHeaders: Map<String, String>,
)

enum class ProviderKind { DIRECT, CUSTOM_GATEWAY }
```

`SecretHandle` is a short lived object that exposes the secret bytes once and zeroes them on `close()`.
Custom gateway base URLs must use HTTPS. Cleartext is allowed only for loopback in debug builds, as
upstream does for `10.0.2.2`.

Concrete provider request and response formats are written in each provider module's documentation
from the provider's own published API reference when that module is implemented. They are not
defined here.

## Versioning

Adding an optional field or event type is a compatible change. Removing or changing the meaning of a
field, or changing a rule above, increments `contractVersion`.
