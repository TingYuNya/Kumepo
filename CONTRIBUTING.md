# Contributing to Kumepo

Thank you for your interest in contributing to **Kumepo**!

## Core Principles

1. Follow `AGENTS.md` and `docs/product-spec.md`.
2. Preserve Cloudflare Free Plan compatibility (`wrangler.jsonc` must not introduce mandatory paid services).
3. Respect licensing boundaries: Kumepo uses `PolyForm-Noncommercial-1.0.0`. Do **not** copy code from AGPL, GPL, or proprietary projects into this repository.
4. Keep design consistency via `packages/design-system` and `packages/mascot` (Pepo).
5. Add unit and integration tests for every feature, security boundary, and bug fix.

## Development Workflow

```bash
npm install
npm run typecheck
npm run test
npm run build
```

## Pull Request Checklist

- [ ] Updated `docs/requirements-traceability.md` if implementing or changing requirements
- [ ] Added/updated tests and verified `npm run typecheck && npm run test && npm run build`
- [ ] Checked for secret leaks, SSRF/path-traversal regressions, and Free-tier D1/DO impact
- [ ] Recorded architectural changes in `docs/adr/` if applicable
