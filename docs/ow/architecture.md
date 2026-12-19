# OpenW architecture

## 1. Starting point

The upstream Android app (`android/`) is a client for an OpenCode **server**. It talks to that server over
REST and SSE through the `:server` module and renders sessions with Compose. It contains no agent
runtime, no credential vault for provider keys, no task scheduler and no workspace layer. Its stack is
Kotlin, Jetpack Compose, Navigation 3, OkHttp, DataStore, WorkManager and Glance, with a TCA-style store
(`ai.opencode.core.store`) and a dependency-client system (`ai.opencode.core.dependencies`).

OpenW keeps all of that and adds an embedded agent layer next to it. Upstream modules are reused, not
rewritten.

## 2. Layers

```
Android app layer      :app, :feature:*            Compose UI, navigation, notifications
-----------------------------------------------------------------------------------------
OW Core Engine         :ow:engine                  session lifecycle, event bus, orchestration
  Task Scheduler       :ow:engine                  queue, concurrency limits, cancellation
  Runtime Manager      :ow:runtime                 registry and lifecycle of AgentRuntime instances
  Permission Manager   :ow:engine                  workspace and capability grants per session
-----------------------------------------------------------------------------------------
Agent Runtime API      :ow:contract                pure Kotlin contract (no Android types)
Agent Adapters         :ow:adapter:<agent>         one module per agent
Provider Adapters      :ow:provider                direct API providers, custom gateways
-----------------------------------------------------------------------------------------
Key Vault              :ow:vault                   Android Keystore backed secret storage
Workspace Manager      :ow:workspace               internal workspaces and SAF trees
Background Engine      :ow:background             foreground service, WorkManager, checkpoints
Persistent Storage     :ow:storage                 SQLite database, migrations
```

## 3. Module boundaries

The graph is acyclic. An arrow means "depends on".

| Module | Depends on | Notes |
| --- | --- | --- |
| `:ow:contract` | none | Kotlin/JVM only. Runtime, provider, event, model types. |
| `:ow:storage` | `:ow:contract` | Database, DAOs, migrations. |
| `:ow:vault` | `:ow:contract` | Keystore wrapping keys, encrypted blobs. |
| `:ow:workspace` | `:ow:contract` | Internal directories, SAF persisted grants. |
| `:ow:provider` | `:ow:contract`, `:ow:vault` | HTTP provider clients built on OkHttp. |
| `:ow:runtime` | `:ow:contract`, `:ow:workspace`, `:ow:vault` | Process hosting, runtime registry. |
| `:ow:adapter:*` | `:ow:contract`, `:ow:runtime`, `:ow:provider` | One per agent. |
| `:ow:engine` | `:ow:contract`, `:ow:storage`, `:ow:runtime`, `:ow:workspace`, `:ow:vault` | Orchestration and event bus. |
| `:ow:background` | `:ow:engine` | Services and workers. |
| `:feature:agents` | `:ow:engine`, `:core` | New UI for agents and sessions. |
| `:app` | everything | Wires dependencies. |

Upstream modules (`:core`, `:server`, `:feature:*`, `:devtools`) keep their current dependencies. `:server`
stays the transport for the OpenCode remote-server mode. No `:ow:*` module may be depended on by `:core`
or `:server`.

## 4. Execution modes

Every agent is exposed through exactly one declared **execution mode**. The mode is shown in the UI and
recorded in the compatibility matrix. A mode is never inferred from a name.

| Mode | Meaning |
| --- | --- |
| `NATIVE_PROCESS` | The agent's own executable runs as a child process on the device. |
| `EMBEDDED_RUNTIME` | The agent runs inside a language runtime bundled with OpenW (for example a JavaScript engine or the JVM). |
| `REMOTE_SERVER` | OpenW is a client for an agent server running elsewhere (this is what upstream does for OpenCode). |
| `REMOTE_API` | OpenW implements the agent loop itself on top of a provider HTTP API. |

A **support level** is separate from the mode: `VERIFIED` (run on an ARM64 device, test evidence linked),
`EXPERIMENTAL`, `PLANNED`, or `UNSUPPORTED`. Only `VERIFIED` may be shown without a warning. The UI must
not call an agent fully supported when only `REMOTE_API` emulation of part of its behaviour exists.

## 5. Compatibility requirements per agent

Before an adapter is accepted, its entry in the compatibility matrix must answer, from evidence:

1. Does an Android ARM64 build exist or can one be produced (libc, ABI, runtime version)?
2. Runtime and native dependencies, and how they are bundled.
3. Authentication flows (API key, OAuth, device login) and whether they work without a desktop browser.
4. License and redistribution terms for bundling binaries or code in an APK.
5. Background execution limits that affect it.
6. Modifications required to run it on Android.

The matrix is written only after these checks run on a real device. Until then no agent is listed as
supported.

## 6. Process model and Android constraints

These constraints drive the design. Each one must be re-checked against the target SDK and a real device
at implementation time, and the result recorded in the matrix.

- **Executing files.** Android restricts executing binaries from writable app data directories on newer
  target SDKs. A `NATIVE_PROCESS` agent must be shipped so that it can legally execute (for example as
  a native library packaged in the APK) or must use another mode. ADR-0003 records the rule.
- **Child process limits.** Newer Android versions can kill background child processes. The runtime
  manager supervises children, treats an unexpected exit as a recoverable event, and restarts from a
  checkpoint instead of assuming the process lives.
- **Foreground service rules.** Long running work needs a foreground service with a declared type, and
  some types have time limits on recent Android versions. The background engine must handle service
  timeout callbacks by checkpointing and releasing work. See ADR-0006.
- **Process death.** The app process can be killed at any time. All session and task state needed to
  continue is written to storage as checkpoints before it is needed.

## 7. Sessions and parallelism

A **session** belongs to one agent, one workspace and one credential scope. Sessions are independent:
each has its own event stream, working directory grant, credential grant and cancellation scope.
The Task Scheduler enforces a global concurrency limit and a per-agent limit. Defaults come from device
memory class at startup and the user can lower them. Queued tasks persist across process death.

## 8. Event bus

One in-process event bus carries `AgentEvent` values (see the runtime contract) and engine events
(task queued, started, checkpointed, cancelled, recovered). Events are persisted by the engine before
they are delivered to the UI, so the UI can rebuild a session after process death. Logs go through the
upstream `AppLog` rule: IDs, counts, lengths, statuses and timings only. Never keys, prompts, file
contents or server addresses.

## 9. UI

New screens live in `:feature:agents` and follow the upstream design system (`OpenCodeAppTheme`,
tokens, `OpenCodeSurfaces`). Strings go in string resources. Non-critical feedback uses snackbars.

## 10. Distribution

Debug APK, release APK and AAB are built by Gradle from the `:app` module. Signing is described in the
release documentation, written in Stage 6. Upstream Play Store workflows are disabled in the fork
(ADR-0001) until OpenW has its own.
