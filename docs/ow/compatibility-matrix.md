# Agent compatibility matrix

Research date: 2026-12-19. Method: official documentation and repositories first, then issue trackers and
third-party ports, each labelled. **OpenW has not yet run any agent on a device.** Every status below that
says `none` means OW has no test evidence of its own. Statements from third parties are reported as their
claims, not as OW results.

Evidence labels: **[official]** from the vendor's own docs or repository, **[issue]** from the vendor's issue
tracker, **[3rd-party]** from a port or blog by someone else.

## Summary

| Agent | License | Official Linux arm64 build | Official Android build | Runtime needs | Possible OW modes | OW verification | Support level |
| --- | --- | --- | --- | --- | --- | --- | --- |
| OpenCode | MIT | Yes, standalone binary per platform | No | Bun-compiled binary (glibc), or Node/Bun | `REMOTE_SERVER` (exists in upstream app), `NATIVE_PROCESS` (third-party Bionic build only) | none | `EXPERIMENTAL` for `REMOTE_SERVER`, `PLANNED` for native |
| OpenClaw | MIT | Node package, no native binary | No (Android app is a companion node, not a gateway host) | Node 22 LTS or 24 | `REMOTE_SERVER` | none | `PLANNED` |
| OpenAI Codex | Apache-2.0 | Yes, static musl binary | No | Rust binary; Node only for the npm wrapper | `NATIVE_PROCESS` (third-party Android build only), `REMOTE_API` (OW's own loop, not Codex) | none | `PLANNED` |
| Claude Code | Proprietary, all rights reserved | Yes, native binary (glibc and musl) | No | Native binary; ripgrep, libgcc, libstdc++ on musl | User-installed binary only; `REMOTE_API` (OW's own loop, not Claude Code) | none | `PLANNED`, not bundled |
| Gemini CLI | Apache-2.0 | Node package, no native binary | No | Node 20+, native addons (node-pty and others) | `EMBEDDED_RUNTIME` (needs a Node runtime for Android, not researched), `REMOTE_API` (OW's own loop, not Gemini CLI) | none | `PLANNED` |

No agent is `VERIFIED`. OW must not show any of them as supported until a run on an Android ARM64
device is recorded here with evidence.

## OpenCode

- **License** [official]: MIT (https://github.com/anomalyco/opencode). Redistribution in an APK is allowed with the notice.
- **Runtime** [official]: written for Bun. The contributing guide builds a standalone executable per
  platform with names like `darwin-arm64` and `linux-x64`, so a Linux arm64 build exists. It also provides
  a headless API server: `opencode serve`, default port 4096.
- **Android** [issue]: the official Linux binary does not run natively on Termux. Issue #10504 reports a
  glibc interpreter path (`/lib/ld-linux-aarch64.so.1`) and a non position-independent executable. Issue
  #11689 reports the error `has unexpected e_type: 2` and that the npm package looks for a missing
  `opencode-android-arm64` package. Issue #12515 reports the same missing package.
- **Android ports** [3rd-party]: `HanSoBored/opencode-termux` wraps the glibc binary with Termux's glibc
  loader and a small seccomp shim, aimed at Android 10 and 11, "inert on Android 12+" by its own README.
  `murafdev/opencode-termux` publishes builds on a Bionic Bun runtime and says its checks were done on a
  single device (release v2.3.2 notes).
- **Authentication** [official]: `opencode auth login` and the TUI `/connect` command. Methods are API key,
  OAuth, and command login. Environment variables are also read per provider. Current docs state that
  credentials are stored in OpenCode's own SQLite database and must not be edited by hand. Older docs
  describe `~/.local/share/opencode/auth.json`.
- **Modes**:
  - `REMOTE_SERVER`: OW (through the upstream `:server` module) talks to an `opencode serve` instance. The
    upstream app already does this. OW has not re-verified it.
  - `NATIVE_PROCESS`: only possible with a Bionic build produced by a third party or by OW itself. The
    official binary is not usable. Requires the Android execution rules in `android-constraints.md`.
- **OW integration rule**: OW passes provider keys to a spawned OpenCode through environment variables
  and never touches its database.

## OpenClaw

- **License** [official]: MIT (https://docs.openclaw.ai).
- **What it is** [official]: a self-hosted Gateway that connects chat apps to coding agents (the docs
  name Pi). It is not itself a coding agent. The Gateway owns sessions, routing and channels. iOS and
  Android apps are nodes that pair to a Gateway for Canvas, camera and voice. The default dashboard is
  `http://127.0.0.1:18789/`.
- **Runtime** [official]: Node 24 recommended, or Node 22 LTS. The minimum 22.x patch version differs
  between revisions of the docs (22.14 and 22.19 are both stated).
- **Android** [3rd-party]: `AidanPark/openclaw-android` runs the official Node linux-arm64 build through
  a glibc loader in Termux and also ships a standalone APK. `mithun50/openclaw-termux` installs Ubuntu
  with proot and Node 22 and ships a Flutter app. Neither is from the OpenClaw project.
- **Authentication** [official]: an API key from the chosen model provider, Gateway tokens, and pairing
  flows for nodes. Channel plugins have their own logins.
- **Modes**: `REMOTE_SERVER` only. OW acts as a client of a Gateway running on a server or, if the user
  installs a third-party port, on the same device. OW does not bundle or run the Gateway.
- **Naming rule**: the UI labels it "OpenClaw Gateway" because the Gateway is not the agent.

## OpenAI Codex

- **License** [official]: Apache-2.0 (https://github.com/openai/codex README). Redistribution requires the
  license text and notices.
- **Linux arm64** [official]: release asset `codex-aarch64-unknown-linux-musl.tar.gz`, plus the npm package
  `@openai/codex`.
- **Android** [3rd-party, one secondary source]: a July 2026 article states Codex CLI has macOS, Linux and
  Windows builds but not Android, and that the upstream musl static binary (type `ET_EXEC`) cannot run on
  Android 14+ because of SELinux. A Termux gist reports the error `unexpected e_type: 2`. Community ports
  build the `aarch64-linux-android` target with the NDK: `aryanispe/codex-termux`, `DioNanos/codex-termux`,
  `Ameer-Jamal/codex-android` (Android 10+, installed through npm). All are independent of OpenAI.
- **Authentication** [official]: sign in with a ChatGPT account (browser OAuth) or an API key. Issue #6632
  reports the OAuth token exchange failing in a Termux build on Android 13; its resolution was not
  checked. A port documents `codex login --device-auth` as its flow.
- **Modes**: `NATIVE_PROCESS` only with an Android-target build (third-party or built by OW from the
  Apache-2.0 source). `REMOTE_API` would be OW's own agent loop against a provider API and must not be
  labelled Codex.

## Claude Code

- **License** [official]: proprietary. The legal page says "All rights reserved" and use is subject to
  Anthropic's Commercial Terms or Consumer Terms (https://code.claude.com/docs/en/legal-and-compliance).
  Conditions stated for products that run Claude Code: the binary must not be modified, it must be
  installed and run as published by Anthropic, built-in authentication methods must not be removed or
  restricted, and developers may not collect, store or intermediate Claude.ai credentials or session
  tokens. OAuth sign-in is for subscription purchasers' ordinary use. Products are directed to API key
  authentication through the Claude Console or a supported cloud provider.
- **Platforms** [official]: macOS 13+, Windows 10 1809+, Ubuntu 20.04+, Debian 10+, Alpine 3.19+; x64 or
  ARM64; 4 GB RAM. Android is not listed. On Alpine and other musl systems it needs libgcc, libstdc++ and
  ripgrep.
- **Android** [3rd-party]: community guides run the Linux arm64 binary in Termux. One guide patches the
  binary's ELF interpreter, which would conflict with the "must not be modified" condition. Another runs
  the unmodified musl binary with a patched musl runtime and reports that patching the binary caused
  crashes. A third-party Android client describes downloading Anthropic's binary at runtime on the user's
  device and driving it with `claude --print --input-format stream-json --output-format stream-json`.
- **Authentication** [official]: Claude subscription sign-in, Console API key, or Bedrock, Vertex or
  Foundry. Community guides report OAuth caveats on Android 8 and 9.
- **OW policy**: OW does not bundle, download, patch or repackage Claude Code. OW does not store or
  proxy Claude.ai tokens; the Key Vault accepts only API keys for it. Any integration is limited to a
  binary the user installed themselves, started unmodified, and is `EXPERIMENTAL` at most. A legal review
  of Anthropic's terms is required before any such integration ships.

## Gemini CLI

- **License** [official]: Apache-2.0 (https://github.com/google-gemini/gemini-cli).
- **Runtime** [official]: Node.js 20 or higher; macOS, Linux or Windows are the stated platforms. Android is
  not listed.
- **Android** [issue]: issue #11254 reports the build failing on Termux because of native modules
  (keytar, node-pty, `@vscode/vsce-sign`). Issue #21836 (open at the time of research) reports
  `spawn .../rg ENOENT` because the bundled ripgrep is incompatible. [3rd-party] workarounds: install with
  `--ignore-scripts`, build node-pty by hand with `GYP_DEFINES="android_ndk_path=''"` (node-pty issue #665
  shows the underlying error), and symlink a Termux ripgrep.
- **Authentication** [official]: Login with Google (browser OAuth), Gemini API key (`GEMINI_API_KEY`), or
  Vertex AI (`GOOGLE_API_KEY` with `GOOGLE_GENAI_USE_VERTEXAI=true`, or application default credentials).
  Credentials from OAuth are stored in `~/.gemini/`.
- **Modes**: `EMBEDDED_RUNTIME` needs a Node.js build for Android plus working native addons; no Node runtime
  for Android has been evaluated yet. `REMOTE_API` would be OW's own loop against the Gemini API and must
  not be labelled Gemini CLI.

## What this changes in the design

1. `REMOTE_SERVER` is the only mode with an existing, working code path (OpenCode, through upstream
   `:server`). It is the first adapter to implement.
2. `NATIVE_PROCESS` depends on shipping an Android-target (Bionic) executable in a form Android allows
   to run. See `android-constraints.md`. No official build of any of the five agents meets this.
3. The Key Vault must hold API keys only for Claude Code, never subscription tokens.
4. A custom agent contract (`AgentRuntime`) stays vendor neutral so third-party builds can be plugged
   in by the user without OW redistributing them.

## Open items

- Run each candidate on the maintainer's Realme Note 50 and record Android version, ABI, page size and
  result. Until then every `OW verification` cell stays `none`.
- Evaluate Node.js runtimes for Android for `EMBEDDED_RUNTIME`.
- Legal review for Claude Code terms and for bundling Apache-2.0 third-party Android builds.
