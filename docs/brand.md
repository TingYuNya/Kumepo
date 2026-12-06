# Kumepo Brand System & Pepo Mascot Specification

## 1. Brand Identity (Section 16.0)

| Element | Value | Status |
|---|---|---|
| Product Display Name | **Kumepo** | Confirmed development & brand name |
| Visual Wordmark | `kumepo.` | Lowercase with warm apricot-coral terminal dot (`#C24A2B` / `#FF9470`) |
| Mascot Name | **Pepo** | Original flat-vector Honey-Caramel Mochi Bear |
| English Slogan | *Little ideas, big adventures.* | Candidate |
| Chinese Slogan | *让每一个小小的灵感，都有发生的可能。* | Candidate |
| Modules | Kumepo Runner, Kumepo Relay, Kumepo Workspace, Kumepo Hub, Kumepo Flow, Kumepo SDK | Confirmed |
| CLI Command | `kumepo` | Confirmed |
| Public Identifiers | `kumepo/kumepo`, `@kumepo`, `app.kumepo.mobile` | **Candidate — must complete trademark/domain/registry clearance prior to public release** |

## 2. Color Tokens & WCAG 2.1 Contrast Verification (v6)

> Current full design specification: [`design-system.md`](design-system.md).
> Source of truth: [`packages/design-system/src/index.ts`](../packages/design-system/src/index.ts), mirrored across Web CSS, Android Compose (`KumepoTheme.kt`), and iOS SwiftUI (`KumepoTheme.swift`).

- **Warm Apricot-Coral & Honey Macaron (Zero Purple · Zero Blue · Zero Green)**:
  - **Light Mode**: Almond Milk Cream canvas (`#FFFBF6`), Meringue White cards (`#FFFFFF`), Espresso Ink (`#2B221E`, > 14:1 contrast), Terracotta Apricot primary (`#C24A2B`, ≥ 4.5:1 on cream and with `#FFFFFF` text), Apricot Coral unit banners (`#E46442`), paired with Honey Butter (`#FFF6D4` / `#8A5E00`), Strawberry Rose (`#FFEAF0` / `#C93852`), and Caramel Biscuit (`#F6ECE2` / `#7C5432`).
  - **Dark Mode**: Dark Roast Cocoa canvas (`#171412`), Dark Mocha cards (`#26211D`), Warm Cream ink (`#F8F1EA`, > 14:1 contrast), Soft Apricot Peach primary (`#FF9470`, ≥ 4.5:1).
- **Tactile Press Feedback**: Duolingo-inspired 3–4px bottom depth lip depressing cleanly on press; automatically disabled under `prefers-reduced-motion: reduce` / Android Reduce Motion.
- **Professional Surfaces**: Agent execution logs and Git diffs use crisp monospace dark panels (`#1A1614`) with high-contrast typography.

## 3. Original Pepo v6 Mascot & App Icon (`packages/mascot`)

**Pepo** is an original 2D flat-vector Honey-Caramel Mochi Bear created specifically for Kumepo (no assets copied from Duolingo, Lody, Paseo, or third parties).

- **Visual Style**: Clean flat vector shapes with layered fur highlights/shading (`#F2C799` / `#E0A873`), almond-cream snout (`#FFF8EF`), rosy peach cheeks (`#FF9282`), double-catchlight espresso eyes (`#2B1E17`), and signature apricot-coral scarf (`#E86A4A`). Zero harsh wireframe outlines.
- **App Icon (`kumepo-app-icon.svg`)**: Vibrant Apricot-Coral (`#E86A4A`) rounded squircle tile with 3D lower depth lip and close-up Almond-Cream (`#FFF3E4`) Pepo face, mirrored as Android Adaptive Icon (`ic_launcher_foreground.xml` + `kumepo_icon_bg`) and Web/Feedback `favicon.svg`.
- **8 Truthful Runtime States** (exported under [`packages/mascot/assets/`](../packages/mascot/assets/)):
  1. `idle` (`pepo-idle.svg`) — Friendly resting mochi bear
  2. `recording` (`pepo-recording.svg`) — Open singing mouth + coral studio mic & sound waves
  3. `organizing` (`pepo-organizing.svg`) — Glowing honey lightbulb + cream memo card
  4. `coding` (`pepo-coding.svg`) — Espresso round glasses + dark cocoa laptop with warm amber `>_` prompt
  5. `verifying` (`pepo-verifying.svg`) — Curious raised brow + golden honey magnifying glass
  6. `approval` (`pepo-approval.svg`) — Warm approval clipboard with coral checkmark & honey `!` alert badge
  7. `celebrating` (`pepo-celebrating.svg`) — Happy crescent eyes, raised paws, warm macaron sparkles
  8. `offline` (`pepo-offline.svg`) — Peaceful closed sleeping eyes + caramel `Z z`
- **Decoupling**: Agent roles, models, frameworks, and Runner hosts remain decoupled from Pepo variants (`cream`, `lavender`, `mint`, `sky`, `peach`, `monochrome`) and optional accessories (`scarf`, `glasses`, `beret`).
