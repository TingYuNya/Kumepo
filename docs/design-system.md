# Kumepo Design System — v4 "Warm Macaron Stationery" (Zero Purple / Zero Blue)

> Source of truth: [`packages/design-system/src/index.ts`](../packages/design-system/src/index.ts) (TS tokens),
> mirrored in [`styles.css`](../packages/design-system/src/styles.css), Android
> [`KumepoTheme.kt`](../apps/android/app/src/main/java/app/kumepo/mobile/ui/theme/KumepoTheme.kt) and the Pepo mark in
> [`PepoMascot.kt`](../apps/android/app/src/main/java/app/kumepo/mobile/ui/mascot/PepoMascot.kt) / `packages/mascot`.

## 1. Who we design for

From `docs/product-spec.md` §1.1, in order of frequency:

| Audience | What they do most | What the UI must optimise |
|---|---|---|
| Everyday users | Add, reschedule and tick off todos; capture an idea in seconds | One-tap capture, inline editing, no jargon, fast scanning |
| Indie developers | Turn a voice note / screenshot into a task, dispatch it to an Agent on their own PC, approve tool calls from the phone | Trustworthy status, readable diffs/logs, clear Approve / Deny |
| Remote dev teams | Shared workspace, runners, approvals, bug triage (mostly Web) | Density, keyboard use, stable tables |
| Privacy-sensitive users | Local-only mode | Always say where data lives (本机 / 你的 D1) |

The app is a **tool people open many times a day**, so the visual language must stay calm and get out of the way.
Personality is limited to the `kumepo.` wordmark, one accent colour and a small Pepo mark.

## 2. Why v3 replaces the macaron / Duolingo look

User feedback (2026-12-07): "不要那么卡通化，一定要实际可用". Earlier versions used five pastel accents on one screen,
2px borders, 20–28px radii, a 3D button lip on many controls and a large illustrated bear, which competed with content
and made states hard to read. v3 keeps every requirement of spec §16 but changes how they are expressed:

| Spec §16 item | v3 implementation | Note |
|---|---|---|
| Rounded, light, restrained | 12px grouped surfaces, 10px controls, 6px badges | radii reduced from 24/20 |
| Duolingo-style press feedback | 0.97 scale + darker fill on press (90ms), disabled with Reduce Motion | tactile but no 3D lip |
| Original abstract bear | Pepo v3 single-colour line mark; corner dot reflects real state only | used in header, empty states, app icon |
| Macaron palette | Neutral greys + one indigo-violet accent; semantic tints only for state | old values preserved in git history |
| Pro Diff / log surfaces | Always-dark monospace code block, fixed diff colours | readable in both themes |
| No glassmorphism / gradients | None used | — |

## 3. Tokens

### Colour (light / dark — strictly zero purple and zero blue)

| Role | Light | Dark | Usage |
|---|---|---|---|
| canvas `bgBase` | `#FBF7F2` | `#171412` | Almond cream / dark roast cocoa canvas |
| surface `surfaceCard` | `#FFFFFF` | `#231F1C` | Meringue white / warm mocha surfaces |
| muted `bgSubtle` | `#F3ECE3` | `#1F1B18` / `#2C2723` | Warm oat inputs, segmented track |
| hairline `borderDefault` | `#E9E0D6` | `#342E29` | Biscuit 1px separators & borders |
| ink `textPrimary` | `#2C2420` | `#F5EFEA` | Espresso / warm cream ink (≥ 13:1) |
| ink secondary | `#665B54` | `#B6AAA0` | Roasted chestnut / warm oat (≥ 5.5:1) |
| ink tertiary | `#9A8E86` | `#84786F` | Latte placeholders, timestamps |
| accent `brandStrong` | `#367452` | `#7CC498` | Pistachio matcha primary buttons & selection (≥ 4.5:1) |
| accent soft `brandPrimary` | `#E5F2E8` | `#1E3125` | Pistachio nav pill, tonal buttons |
| success / warning / danger / info | `#276B45` / `#B45032` / `#C44556` / `#7C5836` | `#7FD09E` / `#F4A488` / `#EE7A89` / `#DEB996` | Mint / Peach / Strawberry / Caramel macaron states |

Rules: never use more than one accent hue for decoration on a screen; colour never carries meaning alone (badges always
have text, priority rings are paired with "高/中/低优先级" labels, overdue dates say "已逾期").

### Type

System sans (PingFang / HarmonyOS Sans / MiSans / Microsoft YaHei UI / Inter). Scale 12 / 13 / 15 / 16 / 17 / 22 / 28;
weights 400 body, 500 labels, 600 titles. No 800 weights, no display fonts.

### Spacing, radii, motion

Spacing 4 / 8 / 12 / 16 / 24 / 32. Radii 6 / 8 / 10 / 12 / 16. Motion 90ms press, 160–220ms fades/slides, standard
easing; everything collapses under Reduce Motion (Android setting + `prefers-reduced-motion`). Touch targets ≥ 48dp
Android (task checkbox hit area 44dp inside a 48dp row), ≥ 40px Web.

## 4. Components (Android names; Web equivalents in `apps/web/src/components`)

- `ListGroup` + `GroupDivider` — the default container; rows separated by hairlines instead of floating cards.
- `TaskRow` — priority-ring checkbox, title, one-line note, meta (date / overdue / priority / 进行中).
- `QuickAddRow` — inline add, Enter to save.
- `KumepoButton` — Primary / Secondary / Tonal / Ghost / Danger, compact size.
- `KumepoChip`, `SegmentedControl`, `StatusBadge(Tone)`, `SectionHeader`, `PageHeader`, `ListRow`, `CodeBlock`.
- `EmptyState` — 44dp Pepo mark + one title + one sentence + optional action.
- `TaskEditorSheet` / `TaskDetailPane` — same editor body as a Material3 bottom sheet (phones, predictive back) or inline
  pane (≥ 600dp widths, foldables unfolded).

## 5. Information architecture (Android)

Bottom bar: **今天 · 任务 · 收件箱 · Agent · 设置**, plus a 记录 FAB on the first three tabs (spec §4 allows customising the
bar for Agent users; the FAB keeps capture one tap away). Expanded widths use a NavigationRail and list + detail panes.

- 今天: date · workspace, progress line, live Agent strip (only when real runs/approvals exist), quick add,
  已逾期 (with "全部移到今天"), 今天, 已完成 (collapsible). Undo snackbar for complete / delete.
- 任务: search, smart filters (全部 / 7 天内 / 无日期 / 已逾期 / 已完成) with counts, date-bucketed groups.
- 收件箱: raw captures (text / voice / screenshot) with kind badge, ASR status, thumbnail, 转为待办, delete + undo.
- 记录: one surface for text, real 16 kHz voice recording (permission, level meter, timer, confirm-on-back), screenshot
  (EXIF stripped, ≤ 512 KB WebP), clipboard; draft auto-persisted.
- Agent: real client of the user's relay — runners, runs, pending approvals (允许一次 / 本会话允许 / 拒绝), run detail
  with diff summary and event log, dispatch sheet. Not connected → honest setup guide. Polls every 15s.
- 设置: theme (system / light / dark, persisted), compact list, reduce motion, self-hosted connection (URL + tokens
  encrypted with Android Keystore, workspace picker, import local tasks), sync status, ASR model status, OEM assistant
  status, sample data (clearly titled "示例 ·"), about.
