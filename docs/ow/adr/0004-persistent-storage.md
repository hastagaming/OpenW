# ADR-0004: Persistent storage

Status: accepted

## Context

OpenW needs durable sessions, events, tasks and checkpoints. The upstream build has DataStore and
WorkManager but no database library. Adding Room means adding a code generation plugin whose
compatibility with the pinned Android Gradle Plugin and Kotlin versions in `libs.versions.toml` has not
been verified.

## Decision

- Use the platform SQLite API (`android.database.sqlite`) behind a small typed data access layer in
  `:ow:storage`. No code generation.
- Schema versions are explicit. Each migration is a numbered SQL step with a test that migrates from
  every previous version.
- DataStore stays for small UI preferences only.
- Secrets are never stored here in plaintext. The database holds only ciphertext references produced by
  the Key Vault (see ADR-0005).

## Consequences

More hand written data access code, but no build tool risk. This decision can be revisited by a new ADR
if Room is verified to work with the pinned toolchain.
