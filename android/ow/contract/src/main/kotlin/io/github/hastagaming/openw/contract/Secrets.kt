package io.github.hastagaming.openw.contract

/**
 * Short-lived holder for a decrypted secret. The bytes are zeroed by [close]. Never log, copy into a
 * String, or keep a reference to the array passed to [withSecret].
 */
class SecretHandle(bytes: ByteArray) : AutoCloseable {
    private var secret: ByteArray? = bytes

    val isClosed: Boolean
        @Synchronized get() = secret == null

    @Synchronized
    fun <T> withSecret(block: (ByteArray) -> T): T {
        val current = checkNotNull(secret) { "SecretHandle is closed" }
        return block(current)
    }

    @Synchronized
    override fun close() {
        secret?.fill(0)
        secret = null
    }

    override fun toString(): String = "SecretHandle(closed=$isClosed)"
}

/** A credential encrypted by the Key Vault. Holds no plaintext and no prefix of it. */
class SealedCredential(
    val id: CredentialId,
    val label: String,
    val provider: String,
    val keyAlias: String,
    nonce: ByteArray,
    ciphertext: ByteArray,
    val authBound: Boolean,
    val createdAtMillis: Long,
    val lastUsedAtMillis: Long?,
) {
    val nonce: ByteArray = nonce.copyOf()
        get() = field.copyOf()
    val ciphertext: ByteArray = ciphertext.copyOf()
        get() = field.copyOf()

    init {
        require(label.isNotBlank()) { "label must not be blank" }
        require(provider.isNotBlank()) { "provider must not be blank" }
        require(keyAlias.isNotBlank()) { "keyAlias must not be blank" }
        require(nonce.isNotEmpty()) { "nonce must not be empty" }
        require(ciphertext.isNotEmpty()) { "ciphertext must not be empty" }
    }

    fun withLastUsed(atMillis: Long): SealedCredential =
        SealedCredential(id, label, provider, keyAlias, nonce, ciphertext, authBound, createdAtMillis, atMillis)

    override fun toString(): String = "SealedCredential(id=$id, provider=$provider, label=$label)"
}

/** Persistence for sealed credentials. Implemented by `:ow:storage`, consumed by `:ow:vault`. */
interface SealedCredentialStore {
    fun put(credential: SealedCredential)
    fun get(id: CredentialId): SealedCredential?
    fun list(): List<SealedCredential>
    fun delete(id: CredentialId): Boolean
    fun markUsed(id: CredentialId, atMillis: Long)
}
