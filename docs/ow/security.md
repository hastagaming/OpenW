# Security

## Assets

1. Provider API keys and tokens.
2. Files in user workspaces.
3. Session history and prompts.
4. The device itself (agents can run commands).

## Threats and controls

| Threat | Control |
| --- | --- |
| Secret read from database or backup | Secrets only as AES-GCM ciphertext under a non-exportable Keystore key. Database and credential data excluded from backup and device transfer. |
| Secret leaked through logs | Only `AppLog` is used. It records IDs, counts, lengths, statuses, timings. Secrets, prompts, file contents and server addresses are never logged. |
| Secret leaked to another session | Credential grants are bound to a session at creation. The vault resolves only grants present on the calling session. |
| Secret visible to other apps or processes | Never passed on command lines. Child processes get secrets through environment variables or private pipes only. |
| Agent reads or writes outside its workspace | Paths are canonicalised and checked against the session's grant and allow-list. Symlinks that leave the workspace root are rejected. |
| SAF workspace overreach | The session sees only the internal staging mirror. Sync back is explicit and shows conflicts. |
| Dangerous commands | Shell and file-write capabilities require a permission event answered by the user, unless the user set an explicit allow rule for that session. |
| Malicious custom gateway or agent | Custom gateways require HTTPS. Custom agents run in the same restricted way as built-in ones and are labelled `EXPERIMENTAL`. |
| Prompt injection from files or web content | Agent output that asks for tools passes through the same permission checks. Content from tools is never treated as user instructions by the engine. |
| Unvalidated input | Every public engine entry point validates ids, paths, URLs, sizes and enum values before use. Invalid input returns an error and does not reach a runtime. |
| Session isolation | Each session has its own working directory, environment, event stream and cancellation scope. Where a runtime is a separate process, each session uses its own process. |
| Tampered adapter or binary | Bundled binaries are hashed at build time. The runtime manager verifies the hash before the first execution. |

## Limits that must be stated

- Android app sandboxing is the main isolation boundary. Sessions inside one app share the same
  Linux user id, so separation between sessions is enforced by OpenW, not by the operating system.
- A rooted device or a compromised OS defeats Keystore protection.
- Agents the user allows to run shell commands can run any command the app's user id may run.

## Reporting

Security problems should be reported privately to the repository owner through GitHub security
advisories, not as public issues.

## Verification

Security tests listed in the test plan must exist and run before a release: vault round trip and
nonce uniqueness, ciphertext not equal to plaintext, grant scoping, path escape rejection including
symlinks, log redaction, and database content inspection for plaintext secrets. A release is not
described as tested for any item whose test has not actually run.
