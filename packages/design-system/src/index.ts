/**
 * Kumepo Design System Tokens — v3 "Calm Utility"
 *
 * Audience (docs/product-spec.md §1.1): everyday Todo users first, then indie developers
 * and remote dev teams who dispatch work to Agents on their own machines.
 * The interface therefore behaves like a mature productivity tool (dense, legible, neutral)
 * and keeps brand personality to the wordmark, one accent colour and a small Pepo mark
 * in empty states. See docs/design-system.md for rationale and usage rules.
 *
 * - Neutral greys carry 90% of the UI; a single indigo-violet accent marks primary actions
 *   and selection; semantic colours appear only as state (done / warning / danger / info).
 * - Hairline separators instead of floating cards; 8–12px radii; no 3D lips or gradients.
 * - Every text/background pair used for content meets WCAG AA (tests/design-system-and-mascot.test.ts).
 */

export const KUMEPO_BRAND = {
  appName: "Kumepo",
  wordmark: "kumepo.",
  mascotName: "Pepo",
  modules: {
    runner: "Kumepo Runner",
    relay: "Kumepo Relay",
    workspace: "Kumepo Workspace",
    hub: "Kumepo Hub",
    flow: "Kumepo Flow",
    sdk: "Kumepo SDK",
    cli: "kumepo",
  },
  slogans: {
    en: "Little ideas, big adventures.",
    zhCN: "让每一个小小的灵感，都有发生的可能。",
  },
  candidateIdentifiers: {
    repository: "kumepo/kumepo",
    npmScope: "@kumepo",
    androidApplicationId: "app.kumepo.mobile",
    iosBundleId: "app.kumepo.mobile",
    status: "candidate-unverified-for-public-release" as const,
  },
} as const;

export interface ColorPalette {
  bgBase: string;
  bgSubtle: string;
  surfaceCard: string;
  surfaceElevated: string;
  surfaceCode: string;
  brandPrimary: string;
  brandPrimaryDepth: string;
  brandStrong: string;
  brandStrongDepth: string;
  brandOnStrong: string;
  accentBlue: string;
  accentBlueText: string;
  accentBlueDepth: string;
  accentGreen: string;
  accentGreenText: string;
  accentGreenDepth: string;
  accentPeach: string;
  accentPeachText: string;
  accentPeachDepth: string;
  accentYellow: string;
  accentYellowText: string;
  accentYellowDepth: string;
  dangerSurface: string;
  dangerStrong: string;
  dangerDepth: string;
  dangerText: string;
  textPrimary: string;
  textSecondary: string;
  textMuted: string;
  borderDefault: string;
  borderStrong: string;
  diffAddBg: string;
  diffAddText: string;
  diffDelBg: string;
  diffDelText: string;
}

export const LIGHT_PALETTE: ColorPalette = {
  bgBase: "#F6F6F7",
  bgSubtle: "#EFEFF1",
  surfaceCard: "#FFFFFF",
  surfaceElevated: "#FFFFFF",
  surfaceCode: "#111114",
  brandPrimary: "#EEEDFC",
  brandPrimaryDepth: "#DAD7F7",
  brandStrong: "#5546D6",
  brandStrongDepth: "#4436B8",
  brandOnStrong: "#FFFFFF",
  accentBlue: "#EAF2FD",
  accentBlueText: "#1F5FAE",
  accentBlueDepth: "#C9DDF7",
  accentGreen: "#E7F5EC",
  accentGreenText: "#1C7C45",
  accentGreenDepth: "#BFE3CC",
  accentPeach: "#FDF0E7",
  accentPeachText: "#B0501A",
  accentPeachDepth: "#F5D2BA",
  accentYellow: "#FBF4DC",
  accentYellowText: "#8A6200",
  accentYellowDepth: "#F0DD9E",
  dangerSurface: "#FCEBEC",
  dangerStrong: "#D93B48",
  dangerDepth: "#B42C38",
  dangerText: "#B3261E",
  textPrimary: "#18181B",
  textSecondary: "#52525B",
  textMuted: "#8B8B94",
  borderDefault: "#E4E4E7",
  borderStrong: "#D4D4D8",
  diffAddBg: "#E6F6EC",
  diffAddText: "#17663A",
  diffDelBg: "#FCEBEB",
  diffDelText: "#B3261E",
};

export const DARK_PALETTE: ColorPalette = {
  bgBase: "#0E0E10",
  bgSubtle: "#151518",
  surfaceCard: "#18181B",
  surfaceElevated: "#202024",
  surfaceCode: "#0A0A0C",
  brandPrimary: "#24223F",
  brandPrimaryDepth: "#332F5C",
  brandStrong: "#8F85FF",
  brandStrongDepth: "#6E62F0",
  brandOnStrong: "#0E0E10",
  accentBlue: "#13233A",
  accentBlueText: "#7DB4F5",
  accentBlueDepth: "#1D3354",
  accentGreen: "#102A1B",
  accentGreenText: "#5FD38D",
  accentGreenDepth: "#1A3D29",
  accentPeach: "#2E1D12",
  accentPeachText: "#F2A36B",
  accentPeachDepth: "#45291A",
  accentYellow: "#2B2410",
  accentYellowText: "#E8C25A",
  accentYellowDepth: "#40351A",
  dangerSurface: "#2F1517",
  dangerStrong: "#F16570",
  dangerDepth: "#C9434F",
  dangerText: "#FF9EA6",
  textPrimary: "#EDEDEF",
  textSecondary: "#A1A1AA",
  textMuted: "#6B6B74",
  borderDefault: "#27272A",
  borderStrong: "#3A3A3F",
  diffAddBg: "#0F2A1B",
  diffAddText: "#6EDC9A",
  diffDelBg: "#2E1416",
  diffDelText: "#FF9EA6",
};

/** Radii (px / dp). Restrained: controls 8–10, grouped surfaces 12, sheets 16. */
export const KUMEPO_RADII = {
  card: 12,
  cardCompact: 10,
  button: 10,
  pill: 9999,
  sheet: 16,
  input: 10,
  badge: 6,
  code: 10,
} as const;

export const KUMEPO_SPACING = {
  xs: 4,
  sm: 8,
  md: 12,
  lg: 16,
  xl: 24,
  xxl: 32,
} as const;

export const KUMEPO_TOUCH = {
  androidMinDp: 48,
  iosMinPt: 44,
  webMinPx: 40,
} as const;

/**
 * Motion: short, standard-eased transitions. Press feedback is a quick 0.97 scale + tint
 * (tactile but not cartoonish). All motion collapses under reduce-motion preferences.
 */
export const KUMEPO_MOTION = {
  springSnappy: "cubic-bezier(0.2, 0.9, 0.3, 1.1)",
  easeStandard: "cubic-bezier(0.2, 0, 0, 1)",
  pressDurationMs: 90,
  transitionMs: 180,
  pressScale: 0.97,
  pressOffsetPx: 0,
  buttonLipPx: 0,
} as const;

/** Type scale (px / sp). Weights: 400 body, 500 labels, 600 titles. */
export const KUMEPO_TYPE_SCALE = {
  caption: 12,
  meta: 13,
  body: 15,
  bodyLarge: 16,
  title: 17,
  headline: 22,
  display: 28,
} as const;

export const KUMEPO_TYPOGRAPHY = {
  fontSans:
    '"Inter", "PingFang SC", "HarmonyOS Sans SC", "MiSans", "Hiragino Sans GB", "Microsoft YaHei UI", system-ui, -apple-system, "Segoe UI", sans-serif',
  fontDisplay:
    '"Inter", "PingFang SC", "HarmonyOS Sans SC", "MiSans", "Microsoft YaHei UI", system-ui, -apple-system, sans-serif',
  fontMono:
    '"JetBrains Mono", "Cascadia Code", "Fira Code", ui-monospace, SFMono-Regular, Menlo, Consolas, monospace',
} as const;

export function hexToRelativeLuminance(hex: string): number {
  const cleaned = hex.replace("#", "");
  const r = parseInt(cleaned.slice(0, 2), 16) / 255;
  const g = parseInt(cleaned.slice(2, 4), 16) / 255;
  const b = parseInt(cleaned.slice(4, 6), 16) / 255;
  const toLinear = (c: number) => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4);
  return 0.2126 * toLinear(r) + 0.7152 * toLinear(g) + 0.0722 * toLinear(b);
}

export function contrastRatio(foregroundHex: string, backgroundHex: string): number {
  const l1 = hexToRelativeLuminance(foregroundHex);
  const l2 = hexToRelativeLuminance(backgroundHex);
  const lighter = Math.max(l1, l2);
  const darker = Math.min(l1, l2);
  return Number(((lighter + 0.05) / (darker + 0.05)).toFixed(2));
}

export function generateCssVariables(theme: "light" | "dark"): string {
  const p = theme === "light" ? LIGHT_PALETTE : DARK_PALETTE;
  const entries: Record<string, string> = {
    "--km-bg-base": p.bgBase,
    "--km-bg-subtle": p.bgSubtle,
    "--km-surface-card": p.surfaceCard,
    "--km-surface-elevated": p.surfaceElevated,
    "--km-surface-code": p.surfaceCode,
    "--km-brand-primary": p.brandPrimary,
    "--km-brand-primary-depth": p.brandPrimaryDepth,
    "--km-brand-strong": p.brandStrong,
    "--km-brand-strong-depth": p.brandStrongDepth,
    "--km-brand-on-strong": p.brandOnStrong,
    "--km-accent-blue": p.accentBlue,
    "--km-accent-blue-text": p.accentBlueText,
    "--km-accent-blue-depth": p.accentBlueDepth,
    "--km-accent-green": p.accentGreen,
    "--km-accent-green-text": p.accentGreenText,
    "--km-accent-green-depth": p.accentGreenDepth,
    "--km-accent-peach": p.accentPeach,
    "--km-accent-peach-text": p.accentPeachText,
    "--km-accent-peach-depth": p.accentPeachDepth,
    "--km-accent-yellow": p.accentYellow,
    "--km-accent-yellow-text": p.accentYellowText,
    "--km-accent-yellow-depth": p.accentYellowDepth,
    "--km-danger-surface": p.dangerSurface,
    "--km-danger-strong": p.dangerStrong,
    "--km-danger-depth": p.dangerDepth,
    "--km-danger-text": p.dangerText,
    "--km-text-primary": p.textPrimary,
    "--km-text-secondary": p.textSecondary,
    "--km-text-muted": p.textMuted,
    "--km-border-default": p.borderDefault,
    "--km-border-strong": p.borderStrong,
    "--km-diff-add-bg": p.diffAddBg,
    "--km-diff-add-text": p.diffAddText,
    "--km-diff-del-bg": p.diffDelBg,
    "--km-diff-del-text": p.diffDelText,
  };
  return Object.entries(entries)
    .map(([k, v]) => `  ${k}: ${v};`)
    .join("\n");
}
