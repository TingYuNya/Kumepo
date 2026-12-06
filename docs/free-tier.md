# Cloudflare Free-Tier Capacity Model & Operations (`docs/free-tier.md`)

> Official Cloudflare pricing & limits reference (verify latest figures before deployment):
> - Workers: 100,000 requests/day, 10ms CPU/request
> - D1: 5,000,000 rows read/day, 100,000 rows written/day, 5 GB total storage
> - Durable Objects (SQLite backend): Free tier includes request, duration, and SQLite storage allowances; Hibernation API minimizes active duration
> - Static Assets: served without incurring Worker CPU invocations for non-API routes

## 1. Free-Only Enforcement

`wrangler.jsonc` binds ONLY:
- `DB` (D1)
- `WORKSPACE_HUB` (SQLite Durable Object via `migrations[].new_sqlite_classes`)
- `ASSETS` (Workers Static Assets)

`scripts/deploy.ts --free-only` fails closed if `r2_buckets`, `queues`, `containers`, `vectorize`, `hyperdrive`, or `workflows` are added without explicit `--allow-paid-extensions`.

## 2. Design Estimates vs. Measured Realities

| Workload Scenario | Estimated Workers Req/Day | Estimated D1 Rows Written/Day | Status |
|---|---:|---:|---|
| Solo daily Todo + Capture (50 edits + 10 syncs) | ~120 | ~450 | **Design Estimate** |
| Solo + 10 Agent runs (batched at 10–20 events/flush) | ~400 | ~1,800 | **Design Estimate** |
| Small 5-person team (250 edits + 30 Agent runs/day) | ~2,500 | ~12,000 | **Design Estimate** |
| Local unit/E2E SQLite benchmark (`tests/worker-e2e.test.ts` + `runner-real-acp-e2e.test.ts`) | Verified locally | Real batched writes (1 batch per 10 events) | **Measured Locally** |

*Important*: Cloudflare Dashboard is always the authoritative billing/quota source. When free quotas are exhausted, Kumepo stops cloud writes, preserves local outboxes, and NEVER auto-upgrades to paid plans.
