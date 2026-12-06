# Kumepo Design System — v6 "Warm Apricot-Coral & Honey Macaron"

> Source of truth: [`packages/design-system/src/index.ts`](../packages/design-system/src/index.ts) (TS tokens),
> mirrored in [`styles.css`](../packages/design-system/src/styles.css), Android
> [`KumepoTheme.kt`](../apps/android/app/src/main/java/app/kumepo/mobile/ui/theme/KumepoTheme.kt), iOS
> [`KumepoTheme.swift`](../apps/ios/Sources/KumepoApp/KumepoTheme.swift), and Pepo v6 flat-vector SVG assets in
> [`packages/mascot`](../packages/mascot).

## 1. Who we design for

From `docs/product-spec.md` §1.1, in order of frequency:

| Audience | What they do most | What the UI must optimise |
|---|---|---|
| Everyday users | Add, reschedule and tick off todos; capture an idea in seconds | One-tap capture, inline editing, generous readable sizing, zero jargon |
| Indie developers | Turn a voice note / screenshot into a task, dispatch it to an Agent on their own PC, approve tool calls from the phone | Trustworthy real-time status, readable dark monospace diffs/logs, clear Approve / Deny |
| Remote dev teams | Shared workspace, runners, approvals, bug triage (mostly Web) | Crisp scanability, keyboard shortcuts, stable tables |
| Privacy-sensitive users | Local-only mode | Always say where data lives (本机 / 你的 D1) |

## 2. Visual Direction (v6)

Iterated directly with user design reviews:
- **Strictly Zero Purple, Zero Blue, Zero Green UI**: Warm bakery macaron palette anchored on **Apricot Coral / Terracotta Peach** (`#C24A2B` / `#E46442` light, `#FF9470` dark), **Almond Milk Cream** (`#FFFBF6`), **Meringue White** (`#FFFFFF`), **Espresso Ink** (`#2B221E`), and **Dark Roast Cocoa** (`#171412` / `#26211D`).
- **Duolingo-Inspired Tactile Geometry**: Top vibrant unit banner with 4dp solid lip and right-side quick voice action, Pepo speech bubble card, 2dp bordered tactile cards & buttons with 3–4dp 3D bottom lip that depresses cleanly on press (disabled automatically under Reduce Motion), circular 3D `+` FAB, and chunky bordered active dock item.
- **Enlarged Accessible Scale**: Comfortable 16px+ base body text, 52dp+ primary buttons, 52dp quick-add inputs, and generous touch targets on both Android and Web.
- **Original Flat-Vector Pepo v6 Mascot & App Icon**: Replaces early monochrome wireframe art with a warm flat-vector Honey-Caramel Mochi Bear across all 8 truthful runtime states (`idle`, `recording`, `organizing`, `coding`, `verifying`, `approval`, `celebrating`, `offline`) plus standalone SVG files under `packages/mascot/assets/` and a matching Apricot-Coral App Icon (`kumepo-app-icon.svg` + Android Adaptive Icon).

## 3. Tokens

### Colour (Light / Dark — Zero Purple · Zero Blue · Zero Green)

| Role | Light | Dark | Usage |
|---|---|---|---|
| Canvas `bgBase` | `#FFFBF6` | `#171412` | Almond milk cream / dark roast cocoa canvas |
| Surface `surfaceCard` | `#FFFFFF` | `#26211D` | Meringue white / warm dark mocha surfaces |
| Muted `bgSubtle` | `#F6EFE7` | `#211D19` / `#312B26` | Warm oat inputs, segmented tracks, secondary surfaces |
| Border `borderDefault` | `#E7DDD2` | `#3D352E` | Warm biscuit 2px/1.5px tactile card & control borders |
| Ink `textPrimary` | `#2B221E` | `#F8F1EA` | Espresso / warm cream ink (≥ 14:1) |
| Ink secondary `textSecondary` | `#665850` | `#BEB1A6` | Roasted chestnut / warm oat (≥ 5.5:1) |
| Ink muted `textMuted` | `#918278` | `#8F8277` | Latte placeholders, timestamps |
| Primary `brandStrong` | `#C24A2B` | `#FF9470` | Terracotta apricot primary CTAs & selection (WCAG AA ≥ 4.5:1) |
| Unit Banner `bannerSurface` | `#E46442` (`#BE492B` lip) | `#9C3E24` (`#702A17` lip) | Top Today/Section banner |
| Accent Soft `brandPrimary` | `#FFF0E7` | `#3A231A` | Apricot milk active pills, tonal buttons |
| Semantic Warm Accents | Honey `#FFF6D4`/`#8A5E00` · Peach `#FFECE2`/`#C24A2B` · Rose `#FFEAF0`/`#C93852` · Caramel `#F6ECE2`/`#7C5432` | Dark warm cocoa equivalents | Completion/warning/danger/info states without green/blue/purple |

Rules: colour never carries meaning alone (badges always include text, priority rings pair with "高/中/低优先级", overdue dates say "已逾期").

### Type, Spacing, Radii, Motion

- **Type**: Bundled **ChillRoundF (寒蝉全圆体, Regular + Bold, SIL OFL 1.1)** on Android & Web paired with **Nunito** (SIL OFL 1.1) for Latin/digits on Web. Web base `16px`; Android Display `30sp`, Title `20–24sp`, Body `17sp`, Label `15–16sp`.
- **Radii**: Cards `18–20dp/px`, buttons & chips `14–16dp/px`, unit banner `22dp`, pills `999px`.
- **Motion**: GPU-composited `graphicsLayer` transforms with smooth quintic easing (`CubicBezierEasing(0.22f, 1f, 0.36f, 1f)`), staggered icon-only semi-arc reveal, silky rounded shimmer loading bar, and 110ms tactile press depression; collapses cleanly when Reduce Motion is enabled.
- **Professional Surfaces**: Agent diffs and execution logs always render in high-contrast dark espresso-charcoal monospace blocks (`#1A1614`), never obscured by decoration.

## 4. Exported SVG Mascot, Icon & Navigation Assets

All standalone SVG files live in [`packages/mascot/assets/`](../packages/mascot/assets/):
- `kumepo-app-icon.svg` — Apricot-Coral squircle tile + Almond-Cream Pepo close-up face (mirrored in Android `ic_launcher_foreground.xml` and Web/Feedback `public/favicon.svg`)
- `pepo-idle.svg`, `pepo-recording.svg`, `pepo-organizing.svg`, `pepo-coding.svg`, `pepo-verifying.svg`, `pepo-approval.svg`, `pepo-celebrating.svg`, `pepo-offline.svg`, `pepo-dark.svg`, `pepo-monochrome.svg`
- `icons/nav-plan.svg`, `icons/nav-agent.svg`, `icons/nav-me.svg`, `icons/action-plus.svg`, `icons/arc-text.svg`, `icons/arc-voice.svg`, `icons/arc-screenshot.svg` — 7 independently hand-crafted flat-vector duotone icons mirrored 1:1 in Android Compose (`KumepoNavIcons.kt`).

## 5. Information Architecture (Android & Web)

Android bottom navigation uses a **Floating Pill Dock + Detached Rightmost Circular `+` Button** (no floating FAB covering content):
- **计划** (top Coral Banner embeds frameless Pepo V2 directly inside + `今天` / `全部` / `灵感` switcher)
- **Agent** (Workspace switcher + expandable/collapsible Project conversation cards; when unpaired, centered Pepo card with one-tap `去配对电脑` CTA)
- **我的** (Pepo personal status card + self-hosted Relay connection + PC Runner pairing/devices + top-right Gear icon opening dedicated **设置** screen for theme, Whisper ASR, standard Android quick entry points, sample data, and about; non-iOS OEM voice assistants removed)
- **最右独立圆形 `+`**：点击平滑旋转为 `×` 并展开**纯图标同心半弧形扇面**（`新建文本` / `快捷录音` / `截图`，无中文标签，保留无障碍语义）。Expanded widths (≥ 600dp, foldables unfolded) switch to a 3-tab `NavigationRail` + two-pane list/detail workspace.
Web desktop sidebar: **今天 · 收件箱 · 任务 · 项目 · Agent Hub · Bug 中心 · 工作空间 · 设置**, anchored by the `kumepo.` wordmark with the new App Icon and `+ 快速记录` CTA.
