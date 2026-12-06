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

## 3. Original Pepo V2.0 Mascot & Coral App Icon (`packages/mascot`)

**Pepo** is Kumepo's official 2D flat-vector hibernating cream bear (`packages/mascot/assets/pepo-v2/`, unified `0 0 1536 1536` coordinate system).

- **Design Constraints**: Preserves the exact creamy off-white silhouette (`#FEF6F0`), low left-shifted sleeping eyes & tiny nose (`#311A15`), twin rounded ears, stubby foot, and soft peach blush (`#FAB090`). Always framed inside a tinted container (primary Coral `#DD7554` / dark `#B85C3F`) so the cream silhouette maintains crisp contrast on white and dark canvases.
- **App Icon (`kumepo-app-icon.svg` / `pepo-v2/icons/coral.svg`)**: Vibrant Coral (`#DD7554`) tile with centered sleeping `#FEF6F0` Pepo, mirrored verbatim into Android Adaptive Icon (`ic_launcher_foreground.xml` + `kumepo_icon_bg`) and Web/Feedback `favicon.svg`.
- **8 Truthful Runtime States** (mapped directly from `pepo-v2/manifest.json` + all 20 static & 7 animated SVGs archived under [`packages/mascot/assets/pepo-v2/`](../packages/mascot/assets/pepo-v2/)):
  1. `idle` → `01-sleep` (`breathing.svg`)
  2. `recording` → `04-listen` (`listening.svg`)
  3. `organizing` → `03-idea` (`idea-sparkle.svg`)
  4. `coding` → `05-focus` (laptop + sparkle; `12-keyboard` / `typing.svg` also bundled)
  5. `verifying` → `18-thinking`
  6. `approval` → `17-waiting`
  7. `celebrating` → `06-done` (`success-bounce.svg`)
  8. `offline` → `16-rain` (plus `08-rest` night mode archived in `pepo-v2/static/`)
- **Decoupling**: Agent roles, models, frameworks, and Runner hosts remain decoupled from Pepo variants (`cream`, `lavender`, `mint`, `sky`, `peach`, `monochrome`) and optional accessories (`scarf`, `glasses`, `beret`).
