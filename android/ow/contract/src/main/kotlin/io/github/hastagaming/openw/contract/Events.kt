package io.github.hastagaming.openw.contract

/** Per session, `sequence` starts at 1 and increases by exactly one with no gaps. */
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

/** Names used in storage and logs. Stable: never rename a value. */
val AgentEvent.typeName: String
    get() = when (this) {
        is AgentEvent.Started -> "started"
        is AgentEvent.TextDelta -> "text_delta"
        is AgentEvent.ToolCall -> "tool_call"
        is AgentEvent.ToolOutput -> "tool_output"
        is AgentEvent.PermissionRequest -> "permission_request"
        is AgentEvent.Checkpointed -> "checkpointed"
        is AgentEvent.Completed -> "completed"
        is AgentEvent.Failed -> "failed"
        is AgentEvent.Cancelled -> "cancelled"
    }

/** True when no further events are expected for the execution that produced this event. */
val AgentEvent.isTerminal: Boolean
    get() = this is AgentEvent.Completed || this is AgentEvent.Failed || this is AgentEvent.Cancelled

/** Returns the first sequence gap or duplicate in [events] (ordered as received), or null if contiguous from [expectedFirst]. */
fun findSequenceProblem(events: List<AgentEvent>, expectedFirst: Long = 1L): String? {
    var expected = expectedFirst
    for (event in events) {
        if (event.sequence != expected) {
            return "expected sequence $expected but got ${event.sequence} for session ${event.sessionId}"
        }
        expected++
    }
    return null
}
