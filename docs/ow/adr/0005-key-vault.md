# ADR-0005: Key Vault

Status: accepted

## Context

OpenW uses bring-your-own-key. API keys and tokens must not be stored in plaintext and must be
available only to the session that needs them.

## Decision

- A non-exportable AES-256 key is generated in the Android Keystore under a fixed alias per scope.
  Where the device supports it, the key is requested in StrongBox and falls back to the normal
  Keystore otherwise. The result is recorded.
- Secrets are encrypted with AES-GCM using a fresh random 96-bit nonce for every write. The nonce is
  stored with the ciphertext. The credential id and scope are bound as GCM associated data so a blob
  cannot be moved to another credential.
- The database stores only the encrypted blob and metadata (label, provider, creation time, last used
  time). It never stores the secret or a prefix of it.
- Access is scoped: a session receives a decrypted secret only for the credential grants attached to it
  at creation. Decryption happens in memory immediately before use, and the buffer is zeroed after.
- Optional user authentication can be required per credential, using Keystore key authentication.
- Secrets are excluded from Android backup and device transfer.
- Secrets are never logged and never passed on command lines. They reach a child process only through
  an environment variable or a pipe that is not visible to other apps.

## Consequences

If the Keystore key is lost (for example after a lock screen change when authentication is required, or
after a factory reset), the credential cannot be decrypted and the user must enter it again. The app
must show that state clearly.
