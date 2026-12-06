/**
 * Kumepo Unified Design System Tokens (v2 — Refined Editorial Macaron & Obsidian)
 *
 * Follows a strict 60-30-10 color hierarchy:
 * - 60% calm alabaster cream (#FAF7F2) / deep obsidian indigo (#14131B)
 * - 30% pure white (#FFFFFF) / clean twilight card (#1E1D28) with 1px hairline borders
 * - 10% signature Kumepo Periwinkle Violet (#6D4CE8 light / #987EFF dark)
 * - Semantic colors used sparingly as crisp indicators (never muddy browns or full-card floods)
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
  bgBase: "#FAF7F2",
  bgSubtle: "#F3EFE8",
  surfaceCard: "#FFFFFF",
  surfaceElevated: "#FFFFFF",
  surfaceCode: "#14131B",
  brandPrimary: "#EFEAFF",
  brandPrimaryDepth: "#D6C9FF",
  brandStrong: "#6D4CE8",
  brandStrongDepth: "#5133C4",
  brandOnStrong: "#FFFFFF",
  accentBlue: "#EAF3FC",
  accentBlueText: "#235B8C",
  accentBlueDepth: "#C4DFF7",
  accentGreen: "#E8F6EE",
  accentGreenText: "#1E6B43",
  accentGreenDepth: "#BEE5CE",
  accentPeach: "#FFF0EC",
  accentPeachText: "#B54128",
  accentPeachDepth: "#FAD3C8",
  accentYellow: "#FDF5DF",
  accentYellowText: "#8A5E0A",
  accentYellowDepth: "#F5DF9F",
  dangerSurface: "#FDECEC",
  dangerStrong: "#D6404D",
  dangerDepth: "#AB2A35",
  dangerText: "#A82430",
  textPrimary: "#1E1B2E",
  textSecondary: "#615D73",
  textMuted: "#8F8A9E",
  borderDefault: "#ECE8DF",
  borderStrong: "#DDD7CB",
  diffAddBg: "#E8F7EE",
  diffAddText: "#1B663E",
  diffDelBg: "#FCEBEC",
  diffDelText: "#A82430",
};

export const DARK_PALETTE: ColorPalette = {
  bgBase: "#14131B",
  bgSubtle: "#1A1924",
  surfaceCard: "#1E1D29",
  surfaceElevated: "#272536",
  surfaceCode: "#0F0E15",
  brandPrimary: "#2A2444",
  brandPrimaryDepth: "#3D3366",
  brandStrong: "#9B82FF",
  brandStrongDepth: "#7053E3",
  brandOnStrong: "#141024",
  accentBlue: "#1C293B",
  accentBlueText: "#8BC5FA",
  accentBlueDepth: "#273A54",
  accentGreen: "#172E23",
  accentGreenText: "#6EE0A1",
  accentGreenDepth: "#214232",
  accentPeach: "#321E22",
  accentPeachText: "#FF9985",
  accentPeachDepth: "#4A2C32",
  accentYellow: "#302819",
  accentYellowText: "#F8CE70",
  accentYellowDepth: "#473B24",
  dangerSurface: "#361D22",
  dangerStrong: "#F26D7A",
  dangerDepth: "#C44552",
  dangerText: "#FFA8B1",
  textPrimary: "#F4F2FA",
  textSecondary: "#A5A0B8",
  textMuted: "#736E87",
  borderDefault: "#2B293B",
  borderStrong: "#3C3952",
  diffAddBg: "#152B21",
  diffAddText: "#7CE6AB",
  diffDelBg: "#331B20",
  diffDelText: "#FF9CA6",
};

export const KUMEPO_RADII = {
  card: 22,
  cardCompact: 16,
  button: 16,
  pill: 9999,
  sheet: 28,
  input: 16,
  badge: 10,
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
    '"Inter", "Nunito", "PingFang SC", "HarmonyOS Sans SC", "Hiragino Sans GB", "Microsoft YaHei UI", system-ui, -apple-system, sans-serif',
  fontDisplay:
    '"Plus Jakarta Sans", "Nunito", "PingFang SC", ui-rounded, system-ui, sans-serif',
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
