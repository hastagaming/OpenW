# ADR-0006: Background execution and recovery

Status: accepted

## Context

Android may kill the app process, restrict background work and limit foreground services. Agents can
run for a long time.

## Decision

- A foreground service, started while the user's app is visible or through an allowed trigger, hosts
  tasks that are actively running. It shows one persistent notification with the number of running
  sessions and an action to cancel all.
- The service declares a foreground service type that matches the work. Its timeout callback must
  checkpoint every running task and stop work cleanly.
- WorkManager runs deferred and scheduled tasks and re-enqueues tasks found `RUNNING` after a process
  restart.
- Every task writes a checkpoint at defined points: before a tool call, after each completed step and
  when the app is paused. A checkpoint holds enough state for `resumeSession`.
- On start, the engine scans for tasks in state `RUNNING`, marks them `INTERRUPTED`, and offers
  automatic resume or manual resume according to the task's policy.
- Cancellation is per task and per session and is cooperative first, then forceful after a deadline.
- Concurrency limits live in the Task Scheduler and are persisted.

## Consequences

The app cannot guarantee that a task survives. It guarantees that its state is recoverable and that the
user is told when a task was interrupted. Battery optimisation settings that affect it are explained in
the app and in the documentation.
