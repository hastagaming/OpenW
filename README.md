# OpenW (OW)

OpenW is an open-source Android application for running several AI coding and general-purpose agents
at the same time, each in its own session, inside one app.

OpenW is a fork of [opencode-mobile](https://github.com/anomalyco/opencode-mobile) (MIT). See
[NOTICE.md](NOTICE.md).

## Status

The project is in the architecture and documentation stage. The agent runtime, key vault, background
engine and workspace manager described in [docs/ow](docs/ow/README.md) are **not implemented yet**.
The Android app in `android/` is still the unmodified upstream OpenCode client.

No agent is advertised as supported until it has been run on an Android ARM64 device or verified through
a documented remote integration. The support level of each agent is tracked in the compatibility matrix.

## Target agents

OpenCode, OpenClaw, OpenAI Codex, Claude Code, Gemini, and custom integrations.

## Repository layout

| Folder | What | Stack |
| --- | --- | --- |
| [android/](android/) | OpenW for Android (currently the upstream OpenCode client) | Kotlin, Jetpack Compose, Gradle |
| [docs/ow/](docs/ow/) | OpenW architecture, decisions, contracts, security | Markdown |
| [ios/](ios/) | Upstream OpenCode iOS app, kept for reference, not part of OpenW | SwiftUI |
| [relay/](relay/) | Upstream notification relay, kept for reference | Cloudflare Worker, Bun |
| [packages/voice-logs/](packages/voice-logs/) | Upstream developer voice log sink | TypeScript, Worker |

## Branches

- `dev`: integration branch, starts at the upstream `dev` commit recorded in `NOTICE.md`.
- `ow/*`: OpenW feature branches, merged into `dev` through pull requests.
- `upstream-sync`: used only to merge changes from upstream (see ADR-0001).

## Documentation

Start at [docs/ow/README.md](docs/ow/README.md).
