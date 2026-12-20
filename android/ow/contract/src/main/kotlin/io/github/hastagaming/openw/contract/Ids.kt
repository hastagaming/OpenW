package io.github.hastagaming.openw.contract

private val ID_PATTERN = Regex("^[A-Za-z0-9._:-]{1,128}$")

private fun checkId(kind: String, value: String) {
    require(ID_PATTERN.matches(value)) { "Invalid $kind: must be 1-128 characters of letters, digits, '.', '_', ':' or '-'" }
}

@JvmInline
value class AgentId(val value: String) {
    init { checkId("AgentId", value) }
    override fun toString(): String = value
}

@JvmInline
value class SessionId(val value: String) {
    init { checkId("SessionId", value) }
    override fun toString(): String = value
}

@JvmInline
value class ExecutionId(val value: String) {
    init { checkId("ExecutionId", value) }
    override fun toString(): String = value
}

@JvmInline
value class CredentialId(val value: String) {
    init { checkId("CredentialId", value) }
    override fun toString(): String = value
}

@JvmInline
value class WorkspaceId(val value: String) {
    init { checkId("WorkspaceId", value) }
    override fun toString(): String = value
}
