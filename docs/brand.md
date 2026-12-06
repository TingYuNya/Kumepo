# Kumepo Brand System & Pepo Mascot Specification

## 1. Brand Identity (Section 16.0)

| Element | Value | Status |
|---|---|---|
| Product Display Name | **Kumepo** | Confirmed development & brand name |
| Visual Wordmark | `kumepo.` | Lowercase with lavender/strong purple terminal dot |
| Mascot Name | **Pepo** | Original 2D abstract bear (tentative character name) |
| English Slogan | *Little ideas, big adventures.* | Candidate |
| Chinese Slogan | *让每一个小小的灵感，都有发生的可能。* | Candidate |
| Modules | Kumepo Runner, Kumepo Relay, Kumepo Workspace, Kumepo Hub, Kumepo Flow, Kumepo SDK | Confirmed |
| CLI Command | `kumepo` | Confirmed |
| Public Identifiers | `kumepo/kumepo`, `@kumepo`, `app.kumepo.mobile` | **Candidate — must complete trademark/domain/registry clearance prior to public release** |

## 2. Color Tokens & WCAG 2.1 Contrast Verification

> **v3 "Calm Utility" (2026-12-07)** supersedes the macaron palette below after user review asked for a less cartoonish,
> more practical UI. Current tokens, rationale and component rules: [`design-system.md`](design-system.md).
> The v1 values are kept here for history only.

Centralized in [`packages/design-system/src/index.ts`](../packages/design-system/src/index.ts) and mirrored across Web CSS, Android Compose (`KumepoTheme.kt`), and iOS SwiftUI (`KumepoTheme.swift`).

- **Light Mode**: Warm cream canvas (`#FFF9F1`), crisp white cards (`#FFFFFF`), high-contrast ink (`#2E2B39`, >13:1 contrast), readable strong brand purple (`#6B50B0`, >6.5:1 on cream), soft mist lavender (`#B7A5ED`) for decorative badges & tactile fills, macaron accents (`#A8D5EF` blue, `#BDE5C9` mint, `#F5C7B3` peach, `#F7E5A5` yellow) paired with dark accessible ink tones.
- **Dark Mode**: Warm cozy twilight (`#242330`), elevated card (`#2E2C3D`), readable cream-white text (`#F7F4FA`, >13:1), luminous lavender (`#9B82E8`).
- **Tactile Press Feedback**: Duolingo-inspired 4px bottom depth lip depressing 3px with snappy spring curve; automatically disabled under `prefers-reduced-motion: reduce`.
- **Professional Surfaces**: Agent execution logs and unified Git diffs use crisp monospace dark panels (`#1F1D2B`) with high-density toggle and green/red diff bars — never obscured by cartoon clutter.

## 3. Original Pepo Mascot (`packages/mascot`)

**Pepo** is an original 2D flat-vector abstract bear created specifically for Kumepo (no assets copied from Duolingo, Lody, Paseo, or third parties).

- **v3 mark (current)**: single-colour line glyph — round head, two round ears, bean eyes, small nose and mouth — drawn in the accent colour with a light tint fill; a corner dot shows real state (recording / running / approval / verifying / offline). Used at 32–44dp in headers and empty states and as the app icon on an indigo tile. The illustrated v1/v2 bear below remains in history.

- Silhouette: Big squishy rounded head, small pill ears with soft inner dots, plump mochi body, stubby paws, simplified bean eyes, warm snout pad, soft blush cheeks.
- **8 Truthful Runtime States**: `idle`, `recording`, `organizing`, `coding`, `verifying`, `approval`, `celebrating`, `offline`. Animations must ALWAYS be driven by real application/Runner state.
- **Decoupling**: Agent roles, models, frameworks, and Runner hosts are completely decoupled from Pepo variants (`cream`, `lavender`, `mint`, `sky`, `peach`, `monochrome`) and optional accessories (`scarf`, `glasses`, `beret`).
