/**
 * Kumepo Unified Design System Tokens
 *
 * Single source of truth for brand identity, light/dark color palettes,
 * typography, radii, spacing, motion curves, and tactile press feedback.
 * Shared across Web, Feedback, Desktop, Android (mirrored in ThemeTokens.kt),
 * and iOS (mirrored in KumepoTheme.swift).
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
  bgBase: "#FFF9F1",
  bgSubtle: "#F6EFE4",
  surfaceCard: "#FFFFFF",
  surfaceElevated: "#FFFDF9",
  surfaceCode: "#1F1D2B",
  brandPrimary: "#B7A5ED",
  brandPrimaryDepth: "#927CD8",
  brandStrong: "#6B50B0",
  brandStrongDepth: "#4D358C",
  brandOnStrong: "#FFFFFF",
  accentBlue: "#A8D5EF",
  accentBlueText: "#1C4F6E",
  accentBlueDepth: "#76B4D8",
  accentGreen: "#BDE5C9",
  accentGreenText: "#1C5A34",
  accentGreenDepth: "#85C49A",
  accentPeach: "#F5C7B3",
  accentPeachText: "#79351D",
  accentPeachDepth: "#DC9B7F",
  accentYellow: "#F7E5A5",
  accentYellowText: "#664E09",
  accentYellowDepth: "#D9BF66",
  dangerSurface: "#FAD6D8",
  dangerStrong: "#C63643",
  dangerDepth: "#97232E",
  dangerText: "#8C1F2A",
  textPrimary: "#2E2B39",
  textSecondary: "#625E70",
  textMuted: "#7E788F",
  borderDefault: "#E9E2EE",
  borderStrong: "#D6CAE0",
  diffAddBg: "#E6F6EC",
  diffAddText: "#1A5D36",
  diffDelBg: "#FCE8EA",
  diffDelText: "#9E222E",
};

export const DARK_PALETTE: ColorPalette = {
  bgBase: "#242330",
  bgSubtle: "#1C1B26",
  surfaceCard: "#2E2C3D",
  surfaceElevated: "#37354A",
  surfaceCode: "#171620",
  brandPrimary: "#B7A5ED",
  brandPrimaryDepth: "#8771CE",
  brandStrong: "#9B82E8",
  brandStrongDepth: "#6F55BF",
  brandOnStrong: "#1B1726",
  accentBlue: "#2A4354",
  accentBlueText: "#B4DEF7",
  accentBlueDepth: "#1E3240",
  accentGreen: "#264735",
  accentGreenText: "#C5EDD2",
  accentGreenDepth: "#1B3326",
  accentPeach: "#4E342D",
  accentPeachText: "#FAD1BE",
  accentPeachDepth: "#39241F",
  accentYellow: "#4B4022",
  accentYellowText: "#FAEAAD",
  accentYellowDepth: "#362E18",
  dangerSurface: "#4D282E",
  dangerStrong: "#F0717C",
  dangerDepth: "#BA4853",
  dangerText: "#FFB3B9",
  textPrimary: "#F7F4FA",
  textSecondary: "#C4BED3",
  textMuted: "#9891AA",
  borderDefault: "#423F56",
  borderStrong: "#565270",
  diffAddBg: "#1F3B2C",
  diffAddText: "#A9E8BF",
  diffDelBg: "#452329",
  diffDelText: "#FFB0B8",
};

export const KUMEPO_RADII = {
  card: 24,
  cardCompact: 18,
  button: 20,
  pill: 9999,
  sheet: 28,
  input: 16,
  badge: 12,
  code: 16,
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
  webMinPx: 44,
} as const;

export const KUMEPO_MOTION = {
  springSnappy: "cubic-bezier(0.34, 1.56, 0.64, 1)",
  easeStandard: "cubic-bezier(0.2, 0.8, 0.2, 1)",
  pressDurationMs: 110,
  transitionMs: 220,
  pressOffsetPx: 3,
  buttonLipPx: 4,
} as const;

export const KUMEPO_TYPOGRAPHY = {
  fontSans:
    '"Nunito", "Quicksand", "PingFang SC", "HarmonyOS Sans SC", "Hiragino Sans GB", "Microsoft YaHei UI", ui-rounded, system-ui, -apple-system, sans-serif',
  fontDisplay:
    '"Fredoka", "Nunito", "PingFang SC", "HarmonyOS Sans SC", ui-rounded, system-ui, sans-serif',
  fontMono:
    '"JetBrains Mono", "Cascadia Code", "Fira Code", ui-monospace, SFMono-Regular, Menlo, Consolas, monospace',
} as const;

/**
 * Relative luminance & WCAG 2.1 contrast calculation helper
 * used in automated design-system accessibility tests.
 */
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
