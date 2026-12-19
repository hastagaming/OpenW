# ADR-0001: Fork base, branches and upstream sync

Status: accepted

## Context

OpenW forks `anomalyco/opencode-mobile`, a monorepo whose default branch is `dev`. The upstream
repository has dozens of feature branches and a protected `production` branch used for the notification
relay. The OpenW repository was imported with the full upstream `dev` history; its `dev` branch is
at upstream commit `a25a2dfc008beea37fb75a27d96787fe6a97860f`.

## Decision

- Base branch is upstream `dev`. Upstream feature branches and `production` are not imported.
- OpenW `dev` is the integration branch. Work happens on `ow/<topic>` branches merged by pull request.
- Upstream changes are merged into a dedicated `upstream-sync` branch first, tested, then merged to `dev`.
- The git remote named `upstream` points at the upstream repository.
- The MIT license and notice are preserved (see `NOTICE.md`).
- `ios/`, `relay/` and `packages/` are kept untouched. They are not built by OpenW and are not removed,
  so upstream merges stay conflict free and no upstream functionality is silently dropped.
- Upstream release workflows publish to Google Play with upstream credentials. They are disabled in the
  fork by changing their triggers, not by deleting them, and OpenW's own release workflow is added in
  Stage 6.

## Consequences

Merging upstream stays possible. The repository carries unused upstream folders. The upstream rules in
`android/AGENTS.md` that concern coordination between upstream's parallel agents (fixed module list,
iOS parity tracking) no longer bind OpenW, see ADR-0002. Rules about code quality, logging, design
system and tests still apply.
