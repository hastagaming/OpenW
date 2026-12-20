package io.github.hastagaming.openw.contract

import kotlinx.coroutines.flow.Flow

/**
 * The runtime contract every agent adapter implements. Rules are in docs/ow/runtime-contract.md.
 * Implementations must be safe to call from any coroutine context.
 */
interface AgentRuntime {
    val descriptor: RuntimeDescriptor

    /** Called once before anything else. Expected failures return [InitResult.Failed], they do not throw. */
    suspend fun initialize(config: RuntimeConfig): InitResult

    /** Reports only what the running agent was observed to support. */
    suspend fun discoverCapabilities(): CapabilitySet

    /** Idempotent for the same [OpenSessionRequest.requestId]. */
    suspend fun openSession(request: OpenSessionRequest): SessionId

    suspend fun resumeSession(checkpoint: SessionCheckpoint): SessionId

    /** Callable in any state. Must not wait for the model. */
    suspend fun checkpoint(session: SessionId): SessionCheckpoint

    suspend fun closeSession(session: SessionId)

    fun events(session: SessionId): Flow<AgentEvent>

    /** Returns once the execution is accepted. Progress and result arrive on [events]. */
    suspend fun execute(session: SessionId, command: AgentCommand): ExecutionId

    /** Cooperative. The runtime emits [AgentEvent.Cancelled] when it has stopped. */
    suspend fun cancel(execution: ExecutionId, reason: CancelReason)

    /** Stops every session within [deadlineMillis], then releases native resources. */
    suspend fun shutdown(deadlineMillis: Long)
}
