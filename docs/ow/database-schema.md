# Database schema

Storage is SQLite through the platform API (ADR-0004). The database file is in the app's private
storage and excluded from backup. Foreign keys are enabled on every connection
(`PRAGMA foreign_keys = ON`) and the journal mode is WAL.

## Version 1

```sql
CREATE TABLE agents (
    id              TEXT PRIMARY KEY,
    display_name    TEXT NOT NULL,
    execution_mode  TEXT NOT NULL CHECK (execution_mode IN ('NATIVE_PROCESS','EMBEDDED_RUNTIME','REMOTE_SERVER','REMOTE_API')),
    support_level   TEXT NOT NULL CHECK (support_level IN ('VERIFIED','EXPERIMENTAL','PLANNED','UNSUPPORTED')),
    runtime_version TEXT,
    enabled         INTEGER NOT NULL DEFAULT 1,
    created_at      INTEGER NOT NULL
);

CREATE TABLE credentials (
    id          TEXT PRIMARY KEY,
    label       TEXT NOT NULL,
    provider    TEXT NOT NULL,
    key_alias   TEXT NOT NULL,
    nonce       BLOB NOT NULL,
    ciphertext  BLOB NOT NULL,
    auth_bound  INTEGER NOT NULL DEFAULT 0,
    created_at  INTEGER NOT NULL,
    last_used_at INTEGER
);

CREATE TABLE provider_profiles (
    id            TEXT PRIMARY KEY,
    kind          TEXT NOT NULL CHECK (kind IN ('DIRECT','CUSTOM_GATEWAY')),
    name          TEXT NOT NULL,
    base_url      TEXT NOT NULL,
    credential_id TEXT REFERENCES credentials(id) ON DELETE SET NULL,
    extra_headers TEXT NOT NULL DEFAULT '{}'
);

CREATE TABLE workspaces (
    id          TEXT PRIMARY KEY,
    kind        TEXT NOT NULL CHECK (kind IN ('INTERNAL','SAF')),
    name        TEXT NOT NULL,
    root_path   TEXT,
    tree_uri    TEXT,
    created_at  INTEGER NOT NULL,
    CHECK ((kind = 'INTERNAL' AND root_path IS NOT NULL) OR (kind = 'SAF' AND tree_uri IS NOT NULL))
);

CREATE TABLE sessions (
    id                  TEXT PRIMARY KEY,
    agent_id            TEXT NOT NULL REFERENCES agents(id),
    workspace_id        TEXT NOT NULL REFERENCES workspaces(id),
    provider_profile_id TEXT REFERENCES provider_profiles(id) ON DELETE SET NULL,
    title               TEXT NOT NULL,
    state               TEXT NOT NULL CHECK (state IN ('OPEN','CLOSED')),
    workspace_access    TEXT NOT NULL CHECK (workspace_access IN ('READ','READ_WRITE')),
    allowed_paths       TEXT NOT NULL DEFAULT '[]',
    created_at          INTEGER NOT NULL,
    updated_at          INTEGER NOT NULL
);

CREATE TABLE session_credentials (
    session_id    TEXT NOT NULL REFERENCES sessions(id) ON DELETE CASCADE,
    credential_id TEXT NOT NULL REFERENCES credentials(id) ON DELETE CASCADE,
    scope         TEXT NOT NULL,
    PRIMARY KEY (session_id, credential_id, scope)
);

CREATE TABLE session_events (
    session_id  TEXT NOT NULL REFERENCES sessions(id) ON DELETE CASCADE,
    sequence    INTEGER NOT NULL,
    type        TEXT NOT NULL,
    payload     TEXT NOT NULL,
    created_at  INTEGER NOT NULL,
    PRIMARY KEY (session_id, sequence)
);

CREATE TABLE tasks (
    id            TEXT PRIMARY KEY,
    session_id    TEXT NOT NULL REFERENCES sessions(id) ON DELETE CASCADE,
    state         TEXT NOT NULL CHECK (state IN ('QUEUED','RUNNING','INTERRUPTED','COMPLETED','FAILED','CANCELLED')),
    resume_policy TEXT NOT NULL CHECK (resume_policy IN ('AUTO','MANUAL','NONE')),
    scheduled_at  INTEGER,
    started_at    INTEGER,
    finished_at   INTEGER,
    failure_code  TEXT,
    created_at    INTEGER NOT NULL
);

CREATE TABLE task_checkpoints (
    task_id         TEXT NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    version         INTEGER NOT NULL,
    schema_version  INTEGER NOT NULL,
    payload         BLOB NOT NULL,
    created_at      INTEGER NOT NULL,
    PRIMARY KEY (task_id, version)
);

CREATE INDEX idx_sessions_agent ON sessions(agent_id);
CREATE INDEX idx_events_created ON session_events(session_id, created_at);
CREATE INDEX idx_tasks_state ON tasks(state);
```

## Rules

- `credentials.ciphertext` and `nonce` are the only place a secret exists, and only encrypted
  (ADR-0005). There is no plaintext or hash column.
- `task_checkpoints` keeps the latest checkpoints per task. Older versions are pruned in the same
  transaction that writes a new one.
- Event `payload` is JSON written by the engine. It must not contain secrets. Adapters redact before
  emitting.
- Every schema change adds a numbered migration with a test that upgrades from each earlier version
  and checks data survives.
