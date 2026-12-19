# ADR-0003: Execution modes and the honesty policy

Status: accepted

## Context

The target agents are written for desktop operating systems. None of them can be assumed to run on
Android. Android also restricts executing binaries from writable app directories on newer target SDKs,
and can kill child processes.

## Decision

- Every agent declares one execution mode: `NATIVE_PROCESS`, `EMBEDDED_RUNTIME`, `REMOTE_SERVER` or
  `REMOTE_API`.
- Every agent has a support level: `VERIFIED`, `EXPERIMENTAL`, `PLANNED`, `UNSUPPORTED`.
- `VERIFIED` requires a recorded run on an Android ARM64 device with the app's own build, and a link to
  the evidence in the compatibility matrix.
- An agent whose mode is `REMOTE_API` is labelled as an API integration in the UI, never as the original
  agent.
- `NATIVE_PROCESS` executables must be delivered in a form Android allows to execute for the chosen
  target SDK. The chosen delivery method is verified on a device before it is documented as working.
- A failed or unverified check lowers the support level. It is never hidden.

## Consequences

Some agents may ship as `REMOTE_SERVER` or `REMOTE_API` only, or not at all. That is acceptable and must
be shown honestly in the compatibility matrix and in the app.
