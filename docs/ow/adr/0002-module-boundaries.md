# ADR-0002: Module boundaries and the fixed module list

Status: accepted

## Context

`android/AGENTS.md` says the module list is fixed and `settings.gradle.kts` must never be edited. The
rule exists so that many upstream agents can work in parallel without conflicts. OpenW needs new
modules (see architecture.md section 3), so the rule cannot apply to the fork.

## Decision

- OpenW may edit `android/settings.gradle.kts` to add `:ow:*` and `:feature:agents` modules.
- Existing upstream modules are not renamed or restructured. Changes to them are limited to wiring in
  `:app` and to additive extension points.
- New modules use the existing convention plugins (`opencode.android.library`, `opencode.android.feature`)
  where they apply. `:ow:contract` is a plain Kotlin/JVM module so contracts can be unit tested without
  Android.
- New third party dependencies go through `gradle/libs.versions.toml` with a one-line justification in
  `android/AGENTS.md`, as upstream requires.
- Kotlin package root for new code is `io.github.hastagaming.openw`.

## Consequences

The fork can grow. Merging upstream changes to `settings.gradle.kts` may conflict and must be resolved
by hand during `upstream-sync`.
