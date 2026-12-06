-- Kumepo D1 Initial Schema Migration (v1)
-- Compatible with Cloudflare D1 (SQLite) on Cloudflare Free Plan.
-- Enforces explicit foreign keys, workspace_id tenant scoping, and query-tuned indexes.

PRAGMA foreign_keys = ON;

-- 1. Instance Settings & Bootstrap Control
CREATE TABLE IF NOT EXISTS instance_settings (
  key TEXT PRIMARY KEY,
  value_json TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

-- 2. Users, Auth Identities & Sessions (Section 11.1)
CREATE TABLE IF NOT EXISTS users (
  id TEXT PRIMARY KEY,
  display_name TEXT NOT NULL,
  avatar_url TEXT,
  locale TEXT NOT NULL DEFAULT 'zh-CN',
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  deleted_at TEXT
);

CREATE TABLE IF NOT EXISTS auth_identities (
  id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  provider TEXT NOT NULL, -- 'github' | 'google' | 'bootstrap_owner' | 'device_pair'
  issuer TEXT NOT NULL,
  subject TEXT NOT NULL,
  verified_email TEXT,
  created_at TEXT NOT NULL,
  UNIQUE(provider, issuer, subject)
);

CREATE TABLE IF NOT EXISTS oauth_states (
  state TEXT PRIMARY KEY,
  provider TEXT NOT NULL,
  code_verifier TEXT NOT NULL,
  nonce TEXT,
  redirect_uri TEXT NOT NULL,
  client_kind TEXT NOT NULL DEFAULT 'web', -- 'web' | 'mobile'
  expires_at TEXT NOT NULL,
  consumed_at TEXT
);

CREATE TABLE IF NOT EXISTS sessions (
  id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  refresh_token_hash TEXT NOT NULL UNIQUE,
  client_kind TEXT NOT NULL DEFAULT 'web',
  device_label TEXT,
  expires_at TEXT NOT NULL,
  revoked_at TEXT,
  created_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_sessions_user ON sessions(user_id, revoked_at);

CREATE TABLE IF NOT EXISTS ws_tickets (
  ticket_hash TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL,
  principal_type TEXT NOT NULL, -- 'user' | 'runner'
  principal_id TEXT NOT NULL,
  role TEXT NOT NULL,
  expires_at TEXT NOT NULL,
  consumed_at TEXT
);

-- 3. Workspaces, Members, Invitations & Fine-Grained ACL (Section 11.2 - 11.3)
CREATE TABLE IF NOT EXISTS workspaces (
  id TEXT PRIMARY KEY,
  owner_id TEXT NOT NULL REFERENCES users(id),
  name TEXT NOT NULL,
  kind TEXT NOT NULL DEFAULT 'personal', -- 'personal' | 'team'
  settings_json TEXT NOT NULL DEFAULT '{}',
  sync_cursor INTEGER NOT NULL DEFAULT 0,
  version INTEGER NOT NULL DEFAULT 1,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS workspace_members (
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  role TEXT NOT NULL CHECK (role IN ('owner', 'admin', 'developer', 'member', 'guest')),
  status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'suspended', 'removed')),
  permissions_json TEXT NOT NULL DEFAULT '{}',
  joined_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  PRIMARY KEY (workspace_id, user_id)
);
CREATE INDEX IF NOT EXISTS idx_ws_members_user ON workspace_members(user_id, status);

CREATE TABLE IF NOT EXISTS invitations (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  token_hash TEXT NOT NULL UNIQUE,
  role TEXT NOT NULL CHECK (role IN ('admin', 'developer', 'member', 'guest')),
  project_scope_json TEXT NOT NULL DEFAULT '[]',
  max_uses INTEGER NOT NULL DEFAULT 1,
  use_count INTEGER NOT NULL DEFAULT 0,
  expires_at TEXT NOT NULL,
  revoked_at TEXT,
  created_by TEXT NOT NULL REFERENCES users(id),
  created_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_invitations_ws ON invitations(workspace_id, revoked_at);

CREATE TABLE IF NOT EXISTS resource_acl (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  principal_type TEXT NOT NULL CHECK (principal_type IN ('user', 'agent', 'runner')),
  principal_id TEXT NOT NULL,
  resource_type TEXT NOT NULL, -- 'project' | 'list' | 'provider' | 'runner'
  resource_id TEXT NOT NULL,
  permission TEXT NOT NULL,
  created_at TEXT NOT NULL,
  UNIQUE(workspace_id, principal_type, principal_id, resource_type, resource_id, permission)
);

-- 4. Projects, Repositories & Long-Term Project Memory (Section 15)
CREATE TABLE IF NOT EXISTS projects (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  name TEXT NOT NULL,
  description TEXT NOT NULL DEFAULT '',
  color_token TEXT NOT NULL DEFAULT 'accent.blue',
  repo_ref TEXT,
  status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'archived')),
  settings_json TEXT NOT NULL DEFAULT '{}',
  version INTEGER NOT NULL DEFAULT 1,
  created_by TEXT NOT NULL REFERENCES users(id),
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  deleted_at TEXT
);
CREATE INDEX IF NOT EXISTS idx_projects_ws ON projects(workspace_id, status, updated_at);

CREATE TABLE IF NOT EXISTS repositories (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  project_id TEXT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  provider TEXT NOT NULL DEFAULT 'github', -- 'github' | 'gitlab' | 'gitea' | 'local_git'
  external_repo_id TEXT,
  full_name TEXT NOT NULL,
  default_branch TEXT NOT NULL DEFAULT 'main',
  installation_ref TEXT,
  sync_state_json TEXT NOT NULL DEFAULT '{}',
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS project_memory (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  project_id TEXT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  doc_kind TEXT NOT NULL, -- 'vision' | 'architecture' | 'ui_spec' | 'conventions' | 'adr' | 'bug_history' | 'agents_md'
  title TEXT NOT NULL,
  content TEXT NOT NULL,
  source_ref TEXT NOT NULL DEFAULT 'manual',
  trust_level TEXT NOT NULL DEFAULT 'trusted_project' CHECK (trust_level IN ('trusted_project', 'untrusted_external')),
  approved_by TEXT,
  version INTEGER NOT NULL DEFAULT 1,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_project_memory_proj ON project_memory(workspace_id, project_id, doc_kind);

CREATE TABLE IF NOT EXISTS memory_versions (
  id TEXT PRIMARY KEY,
  memory_id TEXT NOT NULL REFERENCES project_memory(id) ON DELETE CASCADE,
  version INTEGER NOT NULL,
  content TEXT NOT NULL,
  updated_by TEXT NOT NULL,
  created_at TEXT NOT NULL
);

-- 5. Unified Capture Items, Todo Lists, Tasks, Dependencies, Recurrence, Reminders, Tags, Notes (Section 5)
CREATE TABLE IF NOT EXISTS items (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  project_id TEXT REFERENCES projects(id) ON DELETE SET NULL,
  source_type TEXT NOT NULL,
  intent_kind TEXT NOT NULL DEFAULT 'auto',
  original_text TEXT NOT NULL DEFAULT '',
  machine_transcript TEXT,
  edited_transcript TEXT,
  asr_status TEXT,
  source_url TEXT,
  attachment_ids_json TEXT NOT NULL DEFAULT '[]',
  captured_timezone TEXT NOT NULL DEFAULT 'UTC',
  creator_id TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'inbox' CHECK (status IN ('inbox', 'organized', 'archived')),
  version INTEGER NOT NULL DEFAULT 1,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  deleted_at TEXT
);
CREATE INDEX IF NOT EXISTS idx_items_ws ON items(workspace_id, status, created_at);

CREATE TABLE IF NOT EXISTS item_links (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  source_item_id TEXT NOT NULL REFERENCES items(id) ON DELETE CASCADE,
  target_type TEXT NOT NULL, -- 'task' | 'bug_report' | 'note' | 'idea'
  target_id TEXT NOT NULL,
  relation TEXT NOT NULL DEFAULT 'derived_from',
  created_at TEXT NOT NULL,
  UNIQUE(source_item_id, target_type, target_id)
);

CREATE TABLE IF NOT EXISTS todo_lists (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  project_id TEXT REFERENCES projects(id) ON DELETE SET NULL,
  name TEXT NOT NULL,
  color_token TEXT NOT NULL DEFAULT 'brand.primary',
  sort_key TEXT NOT NULL DEFAULT 'V',
  sharing_policy TEXT NOT NULL DEFAULT 'workspace',
  version INTEGER NOT NULL DEFAULT 1,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  deleted_at TEXT
);

CREATE TABLE IF NOT EXISTS tasks (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  project_id TEXT REFERENCES projects(id) ON DELETE SET NULL,
  list_id TEXT REFERENCES todo_lists(id) ON DELETE SET NULL,
  parent_id TEXT REFERENCES tasks(id) ON DELETE SET NULL,
  source_item_id TEXT REFERENCES items(id) ON DELETE SET NULL,
  title TEXT NOT NULL,
  description TEXT NOT NULL DEFAULT '',
  status TEXT NOT NULL DEFAULT 'open' CHECK (status IN ('inbox', 'open', 'in_progress', 'blocked', 'done', 'canceled', 'archived')),
  priority TEXT NOT NULL DEFAULT 'none' CHECK (priority IN ('none', 'low', 'medium', 'high', 'urgent')),
  assignee_type TEXT NOT NULL DEFAULT 'unassigned' CHECK (assignee_type IN ('unassigned', 'human', 'agent')),
  assignee_id TEXT,
  creator_id TEXT NOT NULL,
  due_at TEXT,
  start_at TEXT,
  all_day_date TEXT,
  timezone TEXT NOT NULL DEFAULT 'UTC',
  estimate_minutes INTEGER,
  sort_key TEXT NOT NULL DEFAULT 'V',
  recurrence_rule TEXT,
  recurrence_occurrence_id TEXT,
  reminders_json TEXT NOT NULL DEFAULT '[]',
  tags_json TEXT NOT NULL DEFAULT '[]',
  attachments_json TEXT NOT NULL DEFAULT '[]',
  acceptance_criteria_json TEXT NOT NULL DEFAULT '[]',
  auto_complete_on_agent_pass INTEGER NOT NULL DEFAULT 0,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  completed_at TEXT,
  version INTEGER NOT NULL DEFAULT 1,
  deleted_at TEXT,
  UNIQUE(workspace_id, recurrence_occurrence_id)
);
CREATE INDEX IF NOT EXISTS idx_tasks_ws_status_due ON tasks(workspace_id, status, due_at);
CREATE INDEX IF NOT EXISTS idx_tasks_ws_proj_updated ON tasks(workspace_id, project_id, updated_at);

CREATE TABLE IF NOT EXISTS task_dependencies (
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  task_id TEXT NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
  depends_on_task_id TEXT NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
  created_at TEXT NOT NULL,
  PRIMARY KEY (workspace_id, task_id, depends_on_task_id),
  CHECK (task_id <> depends_on_task_id)
);

CREATE TABLE IF NOT EXISTS recurrence_series (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  template_task_id TEXT NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
  rule TEXT NOT NULL,
  timezone TEXT NOT NULL DEFAULT 'UTC',
  series_anchor TEXT NOT NULL,
  last_generated_occurrence_id TEXT,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS reminders (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  task_id TEXT NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
  reminder_at TEXT NOT NULL,
  delivery_status TEXT NOT NULL DEFAULT 'pending',
  channel TEXT NOT NULL DEFAULT 'local',
  created_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_reminders_pending ON reminders(workspace_id, delivery_status, reminder_at);

CREATE TABLE IF NOT EXISTS tags (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  name TEXT NOT NULL,
  color_token TEXT NOT NULL DEFAULT 'accent.yellow',
  UNIQUE(workspace_id, name)
);

CREATE TABLE IF NOT EXISTS task_tags (
  workspace_id TEXT NOT NULL,
  task_id TEXT NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
  tag_id TEXT NOT NULL REFERENCES tags(id) ON DELETE CASCADE,
  PRIMARY KEY (task_id, tag_id)
);

CREATE TABLE IF NOT EXISTS notes (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  project_id TEXT REFERENCES projects(id) ON DELETE SET NULL,
  source_item_id TEXT REFERENCES items(id) ON DELETE SET NULL,
  kind TEXT NOT NULL DEFAULT 'note' CHECK (kind IN ('note', 'idea')),
  title TEXT NOT NULL,
  content TEXT NOT NULL DEFAULT '',
  status TEXT NOT NULL DEFAULT 'active',
  version INTEGER NOT NULL DEFAULT 1,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  deleted_at TEXT
);

CREATE TABLE IF NOT EXISTS comments (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  entity_type TEXT NOT NULL, -- 'task' | 'bug_report' | 'project' | 'run'
  entity_id TEXT NOT NULL,
  author_type TEXT NOT NULL DEFAULT 'human', -- 'human' | 'agent' | 'public_reporter'
  author_id TEXT NOT NULL,
  body TEXT NOT NULL,
  visibility TEXT NOT NULL DEFAULT 'internal' CHECK (visibility IN ('internal', 'public_reply')),
  created_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_comments_entity ON comments(workspace_id, entity_type, entity_id, created_at);

-- 6. Free-Tier Safe Attachments (D1 chunked BLOB with strict size caps; R2 optional only) (Section 9.3)
CREATE TABLE IF NOT EXISTS attachments (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  owner_id TEXT NOT NULL,
  filename TEXT NOT NULL,
  mime_type TEXT NOT NULL,
  size_bytes INTEGER NOT NULL,
  sha256_hex TEXT NOT NULL,
  storage_kind TEXT NOT NULL DEFAULT 'd1_chunked' CHECK (storage_kind IN ('d1_chunked', 'local_only', 'r2_optional')),
  storage_ref TEXT,
  retention_days INTEGER,
  created_at TEXT NOT NULL,
  deleted_at TEXT
);

CREATE TABLE IF NOT EXISTS attachment_chunks (
  attachment_id TEXT NOT NULL REFERENCES attachments(id) ON DELETE CASCADE,
  chunk_index INTEGER NOT NULL,
  data_b64 TEXT NOT NULL,
  PRIMARY KEY (attachment_id, chunk_index)
);

-- 7. Cloud AI Providers (AEAD Encrypted Credentials), Models & AI Jobs (Section 7 - 8)
CREATE TABLE IF NOT EXISTS providers (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  owner_id TEXT NOT NULL,
  owner_scope TEXT NOT NULL DEFAULT 'workspace' CHECK (owner_scope IN ('personal', 'workspace')),
  credential_location TEXT NOT NULL DEFAULT 'cloud_gateway' CHECK (credential_location IN ('cloud_gateway', 'device_only', 'runner_only')),
  display_name TEXT NOT NULL,
  protocol TEXT NOT NULL,
  base_url TEXT NOT NULL,
  default_model TEXT NOT NULL,
  fallback_model TEXT,
  settings_json TEXT NOT NULL DEFAULT '{}',
  capabilities_json TEXT NOT NULL DEFAULT '{}',
  daily_budget_usd REAL,
  monthly_budget_usd REAL,
  max_requests_per_day INTEGER NOT NULL DEFAULT 500,
  enabled INTEGER NOT NULL DEFAULT 1,
  last_probed_at TEXT,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS provider_credentials (
  provider_id TEXT PRIMARY KEY REFERENCES providers(id) ON DELETE CASCADE,
  ciphertext_b64 TEXT NOT NULL,
  nonce_b64 TEXT NOT NULL,
  key_version TEXT NOT NULL,
  aad TEXT NOT NULL,
  key_hint TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS models (
  id TEXT PRIMARY KEY,
  provider_id TEXT NOT NULL REFERENCES providers(id) ON DELETE CASCADE,
  model_id TEXT NOT NULL,
  display_name TEXT NOT NULL,
  capabilities_json TEXT NOT NULL DEFAULT '{}',
  price_metadata_json TEXT NOT NULL DEFAULT '{}',
  source TEXT NOT NULL DEFAULT 'manual',
  probed_at TEXT,
  UNIQUE(provider_id, model_id)
);

CREATE TABLE IF NOT EXISTS ai_jobs (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  source_id TEXT NOT NULL,
  job_kind TEXT NOT NULL, -- 'organize_item' | 'bug_analyze' | 'daily_summary' | 'weekly_summary'
  provider_id TEXT REFERENCES providers(id) ON DELETE SET NULL,
  status TEXT NOT NULL DEFAULT 'pending', -- 'pending' | 'running' | 'succeeded' | 'failed'
  idempotency_key TEXT NOT NULL,
  result_json TEXT,
  error_code TEXT,
  error_message TEXT,
  is_mock INTEGER NOT NULL DEFAULT 0,
  created_by TEXT NOT NULL,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  UNIQUE(workspace_id, idempotency_key)
);

-- 8. Runners, Device Pairing, Grants, Agents, Sessions, Runs, Events & Approvals (Section 12)
CREATE TABLE IF NOT EXISTS device_pairings (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  code_hash TEXT NOT NULL UNIQUE,
  device_name TEXT,
  created_by TEXT NOT NULL REFERENCES users(id),
  attempts INTEGER NOT NULL DEFAULT 0,
  expires_at TEXT NOT NULL,
  consumed_at TEXT,
  created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS runners (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  owner_user_id TEXT NOT NULL REFERENCES users(id),
  name TEXT NOT NULL,
  platform TEXT NOT NULL DEFAULT 'unknown',
  device_fingerprint TEXT NOT NULL,
  public_key_spki_b64 TEXT NOT NULL,
  token_hash TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'offline' CHECK (status IN ('online', 'offline', 'revoked')),
  shared INTEGER NOT NULL DEFAULT 0,
  capabilities_json TEXT NOT NULL DEFAULT '{}',
  max_concurrency INTEGER NOT NULL DEFAULT 2,
  last_seen_at TEXT,
  revoked_at TEXT,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_runners_ws ON runners(workspace_id, status);

CREATE TABLE IF NOT EXISTS runner_grants (
  id TEXT PRIMARY KEY,
  runner_id TEXT NOT NULL REFERENCES runners(id) ON DELETE CASCADE,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  project_id TEXT REFERENCES projects(id) ON DELETE CASCADE,
  granted_by TEXT NOT NULL REFERENCES users(id),
  policy_json TEXT NOT NULL DEFAULT '{}',
  revoked_at TEXT,
  created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS agents (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  runner_id TEXT NOT NULL REFERENCES runners(id) ON DELETE CASCADE,
  adapter_id TEXT NOT NULL,
  version TEXT,
  name TEXT NOT NULL,
  role TEXT NOT NULL DEFAULT 'developer',
  mascot_variant TEXT NOT NULL DEFAULT 'lavender',
  capabilities_json TEXT NOT NULL DEFAULT '{}',
  models_json TEXT NOT NULL DEFAULT '[]',
  is_test_adapter INTEGER NOT NULL DEFAULT 0,
  updated_at TEXT NOT NULL,
  UNIQUE(runner_id, adapter_id)
);

CREATE TABLE IF NOT EXISTS project_runner_mappings (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  project_id TEXT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  runner_id TEXT NOT NULL REFERENCES runners(id) ON DELETE CASCADE,
  local_project_ref TEXT NOT NULL, -- Opaque logical alias (NOT arbitrary shell path from cloud)
  display_label TEXT,
  permissions_json TEXT NOT NULL DEFAULT '{"read":true,"write":true,"test":true,"pr":false}',
  created_at TEXT NOT NULL,
  UNIQUE(project_id, runner_id)
);

CREATE TABLE IF NOT EXISTS agent_sessions (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  project_id TEXT REFERENCES projects(id) ON DELETE SET NULL,
  runner_id TEXT REFERENCES runners(id) ON DELETE SET NULL,
  agent_id TEXT REFERENCES agents(id) ON DELETE SET NULL,
  remote_session_ref TEXT,
  title TEXT NOT NULL DEFAULT 'Agent Session',
  model_id TEXT,
  sync_policy TEXT NOT NULL DEFAULT 'summary_and_chat',
  created_by TEXT NOT NULL,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS agent_runs (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  task_id TEXT REFERENCES tasks(id) ON DELETE SET NULL,
  project_id TEXT REFERENCES projects(id) ON DELETE SET NULL,
  session_id TEXT NOT NULL REFERENCES agent_sessions(id) ON DELETE CASCADE,
  runner_id TEXT REFERENCES runners(id) ON DELETE SET NULL,
  adapter_id TEXT NOT NULL,
  model_id TEXT,
  prompt TEXT NOT NULL,
  intensity TEXT NOT NULL DEFAULT 'organize' CHECK (intensity IN ('organize', 'inspect', 'verify_and_fix', 'develop', 'test', 'review')),
  status TEXT NOT NULL DEFAULT 'queued',
  attempt_id TEXT NOT NULL,
  lease_owner TEXT,
  lease_token TEXT,
  lease_epoch INTEGER NOT NULL DEFAULT 0,
  lease_expires_at TEXT,
  last_event_seq INTEGER NOT NULL DEFAULT 0,
  diff_summary TEXT,
  test_summary TEXT,
  error_message TEXT,
  created_by TEXT NOT NULL,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  finished_at TEXT
);
CREATE INDEX IF NOT EXISTS idx_runs_ws_status ON agent_runs(workspace_id, status, created_at);

CREATE TABLE IF NOT EXISTS run_event_batches (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  run_id TEXT NOT NULL REFERENCES agent_runs(id) ON DELETE CASCADE,
  lease_epoch INTEGER NOT NULL,
  sequence_from INTEGER NOT NULL,
  sequence_to INTEGER NOT NULL,
  events_json TEXT NOT NULL,
  created_at TEXT NOT NULL,
  UNIQUE(run_id, sequence_from, sequence_to)
);
CREATE INDEX IF NOT EXISTS idx_run_events_seq ON run_event_batches(run_id, sequence_from);

CREATE TABLE IF NOT EXISTS messages (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  session_id TEXT NOT NULL REFERENCES agent_sessions(id) ON DELETE CASCADE,
  role TEXT NOT NULL CHECK (role IN ('user', 'agent', 'system', 'tool')),
  content TEXT NOT NULL,
  sequence INTEGER NOT NULL,
  redacted INTEGER NOT NULL DEFAULT 0,
  created_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_messages_session ON messages(session_id, sequence);

CREATE TABLE IF NOT EXISTS approvals (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  run_id TEXT NOT NULL REFERENCES agent_runs(id) ON DELETE CASCADE,
  tool_call_id TEXT NOT NULL,
  lease_epoch INTEGER NOT NULL,
  agent_name TEXT NOT NULL,
  device_id TEXT NOT NULL,
  tool_name TEXT NOT NULL,
  command_or_scope TEXT NOT NULL,
  risk_level TEXT NOT NULL CHECK (risk_level IN ('low', 'medium', 'high', 'critical')),
  reason TEXT NOT NULL DEFAULT '',
  status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'approve_once', 'approve_session', 'deny', 'expired')),
  decided_by TEXT,
  decided_at TEXT,
  expires_at TEXT NOT NULL,
  created_at TEXT NOT NULL,
  UNIQUE(run_id, tool_call_id, lease_epoch)
);
CREATE INDEX IF NOT EXISTS idx_approvals_ws_status ON approvals(workspace_id, status);

-- 9. Public Bug Feedback, Triage, Deduplication & Real Verification Evidence (Section 9 - 10)
CREATE TABLE IF NOT EXISTS feedback_endpoints (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  project_id TEXT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  slug TEXT NOT NULL UNIQUE,
  enabled INTEGER NOT NULL DEFAULT 1,
  require_login INTEGER NOT NULL DEFAULT 0,
  auto_verify_enabled INTEGER NOT NULL DEFAULT 0,
  target_runner_id TEXT REFERENCES runners(id) ON DELETE SET NULL,
  max_attachment_bytes INTEGER NOT NULL DEFAULT 524288,
  daily_submission_limit INTEGER NOT NULL DEFAULT 50,
  privacy_notice TEXT NOT NULL DEFAULT 'Submitted screenshots and text are reviewed only by project maintainers.',
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS bug_reports (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  project_id TEXT REFERENCES projects(id) ON DELETE SET NULL,
  source_item_id TEXT REFERENCES items(id) ON DELETE SET NULL,
  endpoint_id TEXT REFERENCES feedback_endpoints(id) ON DELETE SET NULL,
  title TEXT NOT NULL,
  description TEXT NOT NULL,
  app_version TEXT,
  device_info TEXT,
  repro_steps TEXT,
  expected_result TEXT,
  actual_result TEXT,
  contact_hint TEXT,
  status TEXT NOT NULL DEFAULT 'received',
  duplicate_of_bug_id TEXT REFERENCES bug_reports(id) ON DELETE SET NULL,
  reporter_token_hash TEXT UNIQUE,
  analysis_json TEXT,
  public_status_note TEXT,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_bugs_ws_status ON bug_reports(workspace_id, status, created_at);

CREATE TABLE IF NOT EXISTS bug_evidence (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  bug_id TEXT NOT NULL REFERENCES bug_reports(id) ON DELETE CASCADE,
  run_id TEXT REFERENCES agent_runs(id) ON DELETE SET NULL,
  repo_commit TEXT,
  app_version TEXT,
  environment TEXT NOT NULL,
  repro_steps_json TEXT NOT NULL DEFAULT '[]',
  exit_code INTEGER,
  artifact_ref TEXT,
  evidence_summary TEXT NOT NULL,
  verified_outcome TEXT NOT NULL CHECK (verified_outcome IN ('reproduced', 'not_reproduced', 'needs_info', 'verification_failed')),
  created_at TEXT NOT NULL
);

-- 10. Workflows, Automation Rules, Usage, Sync Log, Audit & Notifications (Section 13 - 18)
CREATE TABLE IF NOT EXISTS workflows (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  project_id TEXT REFERENCES projects(id) ON DELETE SET NULL,
  name TEXT NOT NULL,
  version INTEGER NOT NULL DEFAULT 1,
  definition_json TEXT NOT NULL,
  enabled INTEGER NOT NULL DEFAULT 1,
  created_by TEXT NOT NULL,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS workflow_runs (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  workflow_id TEXT NOT NULL REFERENCES workflows(id) ON DELETE CASCADE,
  workflow_version INTEGER NOT NULL,
  trigger_event_json TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'running',
  step_states_json TEXT NOT NULL DEFAULT '{}',
  rounds_used INTEGER NOT NULL DEFAULT 0,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS automation_rules (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  name TEXT NOT NULL,
  trigger_type TEXT NOT NULL,
  condition_json TEXT NOT NULL DEFAULT '{}',
  action_json TEXT NOT NULL DEFAULT '{}',
  enabled INTEGER NOT NULL DEFAULT 1,
  daily_limit INTEGER NOT NULL DEFAULT 20,
  created_by TEXT NOT NULL,
  created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS usage_records (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  provider_id TEXT,
  job_or_run_id TEXT,
  user_id TEXT,
  input_tokens INTEGER,
  output_tokens INTEGER,
  estimated_cost_usd REAL,
  cost_known INTEGER NOT NULL DEFAULT 0,
  is_mock INTEGER NOT NULL DEFAULT 0,
  created_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_usage_ws_date ON usage_records(workspace_id, created_at);

CREATE TABLE IF NOT EXISTS sync_mutations (
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  mutation_id TEXT NOT NULL,
  client_id TEXT NOT NULL,
  entity_type TEXT NOT NULL,
  entity_id TEXT NOT NULL,
  outcome TEXT NOT NULL,
  result_version INTEGER NOT NULL,
  created_at TEXT NOT NULL,
  PRIMARY KEY (workspace_id, mutation_id)
);

CREATE TABLE IF NOT EXISTS change_log (
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  seq INTEGER NOT NULL,
  entity_type TEXT NOT NULL,
  entity_id TEXT NOT NULL,
  operation TEXT NOT NULL,
  changed_fields_json TEXT NOT NULL DEFAULT '[]',
  payload_json TEXT NOT NULL,
  version INTEGER NOT NULL,
  actor_id TEXT NOT NULL,
  created_at TEXT NOT NULL,
  PRIMARY KEY (workspace_id, seq)
);

CREATE TABLE IF NOT EXISTS audit_logs (
  id TEXT PRIMARY KEY,
  workspace_id TEXT,
  actor_type TEXT NOT NULL,
  actor_id TEXT NOT NULL,
  action TEXT NOT NULL,
  resource_type TEXT NOT NULL,
  resource_id TEXT NOT NULL,
  result TEXT NOT NULL,
  metadata_json TEXT NOT NULL DEFAULT '{}',
  request_id TEXT NOT NULL,
  created_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_audit_ws_time ON audit_logs(workspace_id, created_at);

CREATE TABLE IF NOT EXISTS notification_subscriptions (
  id TEXT PRIMARY KEY,
  workspace_id TEXT NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
  user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  device_label TEXT NOT NULL,
  channel TEXT NOT NULL, -- 'local' | 'web_push' | 'fcm' | 'apns'
  encrypted_token TEXT,
  preferences_json TEXT NOT NULL DEFAULT '{"hide_sensitive_on_lockscreen":true}',
  created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS rate_limits (
  bucket_key TEXT PRIMARY KEY,
  window_start TEXT NOT NULL,
  count INTEGER NOT NULL DEFAULT 0
);
