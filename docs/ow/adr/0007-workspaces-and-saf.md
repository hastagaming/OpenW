# ADR-0007: Workspaces and Storage Access Framework

Status: accepted

## Context

Agents need a directory to read and write. Android scoped storage prevents direct access to arbitrary
shared paths. Agents that run as child processes need real file paths, which SAF tree URIs do not
provide.

## Decision

- Two workspace kinds. `INTERNAL`: a directory inside the app's private storage, usable by every mode.
  `SAF`: a user chosen document tree with a persisted URI permission.
- A session never receives a SAF grant directly. For `NATIVE_PROCESS` and `EMBEDDED_RUNTIME` agents, a
  SAF workspace is mirrored into an internal staging directory, the agent works there, and the Workspace
  Manager syncs changes back with an explicit, visible conflict policy. For remote modes the Workspace
  Manager serves file operations through the document provider.
- Each session gets a grant record: workspace id, access level (`READ` or `READ_WRITE`) and optional
  path allow-list. The Permission Manager checks every file operation against it.
- Paths are canonicalised and rejected if they escape the workspace root.
- Persisted URI permissions are released when a workspace is deleted.

## Consequences

SAF workspaces are slower than internal ones because of mirroring. The sync step is a known limitation
and is shown to the user.
