/**
 * Kumepo Design System Tokens — v6 "Duolingo-Inspired Warm Peach & Honey Macaron"
 *
 * Strictly ZERO purple, ZERO blue, and ZERO green in the UI chrome.
 * Warm Almond Milk canvas (#FFFBF6), Crisp Meringue White cards (#FFFFFF), Espresso ink (#2B221E),
 * Apricot Coral primary accent (#C24A2B light / #FF9470 dark), paired with Honey Butter,
 * Strawberry Rose, and Caramel Biscuit macaron accents, with Duolingo-style tactile 3D lips.
 *
 * Every text/background pair satisfies WCAG AA (tests/design-system-and-mascot.test.ts).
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
  /** Info slot — Warm Caramel Biscuit (zero blue). */
  accentBlue: string;
  accentBlueText: string;
  accentBlueDepth: string;
  /** Success slot — Warm Honey Gold / Amber (zero green). */
  accentGreen: string;
  accentGreenText: string;
  accentGreenDepth: string;
  /** Highlight slot — Soft Apricot Peach. */
  accentPeach: string;
  accentPeachText: string;
  accentPeachDepth: string;
  /** Idea / Warning slot — Lemon Butter. */
  accentYellow: string;
  accentYellowText: string;
  accentYellowDepth: string;
  /** Danger / High slot — Strawberry Rose. */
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
  bgBase: "#FFFBF6",
  bgSubtle: "#F6EFE6",
  surfaceCard: "#FFFFFF",
  surfaceElevated: "#FFFFFF",
  surfaceCode: "#1D1714",
  // Primary Brand: Warm Apricot Coral Macaron (WCAG AA >= 4.5:1 on cream & with white)
  brandPrimary: "#FFF0E7",
  brandPrimaryDepth: "#F5CBB5",
  brandStrong: "#C24A2B",
  brandStrongDepth: "#99361C",
  brandOnStrong: "#FFFFFF",
  // Info / Meta: Warm Caramel Milk Tea (zero blue)
  accentBlue: "#F6ECE2",
  accentBlueText: "#7C5432",
  accentBlueDepth: "#E0C9B2",
  // Success / Completed: Warm Honey Amber (zero green)
  accentGreen: "#FFF4D9",
  accentGreenText: "#8F5F00",
  accentGreenDepth: "#EED082",
  // Peach Highlight
  accentPeach: "#FFEDE3",
  accentPeachText: "#B54526",
  accentPeachDepth: "#F5C3A8",
  // Lemon Butter
  accentYellow: "#FFF6D4",
  accentYellowText: "#8A5E00",
  accentYellowDepth: "#F0D375",
  // Strawberry Rose
  dangerSurface: "#FFEAF0",
  dangerStrong: "#C93852",
  dangerDepth: "#9E263C",
  dangerText: "#A8243D",
  // Espresso & Almond Neutrals
  textPrimary: "#2B221E",
  textSecondary: "#665952",
  textMuted: "#9C8E85",
  borderDefault: "#EAE0D5",
  borderStrong: "#D9CBBF",
  // Crisp Diff (Amber-gold additions + Rose deletions — zero blue/purple/green)
  diffAddBg: "#FFF5D6",
  diffAddText: "#855800",
  diffDelBg: "#FFEAF0",
  diffDelText: "#A8243D",
};

export const DARK_PALETTE: ColorPalette = {
  bgBase: "#171412",
  bgSubtle: "#211C19",
  surfaceCard: "#26211D",
  surfaceElevated: "#302A25",
  surfaceCode: "#120F0D",
  // Primary Brand: Luminous Apricot Peach
  brandPrimary: "#3B231A",
  brandPrimaryDepth: "#573427",
  brandStrong: "#FF9470",
  brandStrongDepth: "#D96F4C",
  brandOnStrong: "#21110B",
  // Info / Meta: Toasted Caramel
  accentBlue: "#30261D",
  accentBlueText: "#E6C09A",
  accentBlueDepth: "#4A3B2D",
  // Success / Completed: Warm Honey Gold
  accentGreen: "#332914",
  accentGreenText: "#FFD466",
  accentGreenDepth: "#4F3F1E",
  // Peach
  accentPeach: "#3A231A",
  accentPeachText: "#FFA88A",
  accentPeachDepth: "#543326",
  // Lemon Butter
  accentYellow: "#362C15",
  accentYellowText: "#FFE082",
  accentYellowDepth: "#52421F",
  // Strawberry Rose
  dangerSurface: "#3B1B24",
  dangerStrong: "#FF7D96",
  dangerDepth: "#CC526A",
  dangerText: "#FFA6B8",
  // Dark Roast Cocoa Neutrals
  textPrimary: "#F8F2EC",
  textSecondary: "#BCAFA6",
  textMuted: "#8A7D74",
  borderDefault: "#3A332D",
  borderStrong: "#4F453D",
  diffAddBg: "#332814",
  diffAddText: "#FFD666",
  diffDelBg: "#3A1A22",
  diffDelText: "#FFA6B8",
};

export const KUMEPO_RADII = {
  card: 18,
  cardCompact: 14,
  button: 16,
  pill: 9999,
  sheet: 24,
  input: 14,
  badge: 10,
  code: 14,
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
  androidMinDp: 52,
  iosMinPt: 48,
  webMinPx: 44,
} as const;

export const KUMEPO_MOTION = {
  springSnappy: "cubic-bezier(0.34, 1.56, 0.64, 1)",
  easeStandard: "cubic-bezier(0.2, 0.8, 0.2, 1)",
  pressDurationMs: 100,
  transitionMs: 180,
  pressScale: 1,
  pressOffsetPx: 3,
  buttonLipPx: 4,
} as const;

export const KUMEPO_TYPE_SCALE = {
  caption: 13,
  meta: 14.5,
  body: 17,
  bodyLarge: 18.5,
  title: 20,
  headline: 24,
  display: 30,
} as const;

export const KUMEPO_TYPOGRAPHY = {
  fontSans:
    '"Nunito", "Inter", "PingFang SC", "HarmonyOS Sans SC", "MiSans", "Hiragino Sans GB", "Microsoft YaHei UI", ui-rounded, system-ui, -apple-system, sans-serif',
  fontDisplay:
    '"Nunito", "PingFang SC", "HarmonyOS Sans SC", "MiSans", ui-rounded, system-ui, sans-serif',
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
