/**
 * Kumepo Design System Tokens — v4 "Warm Macaron Stationery"
 *
 * Strictly ZERO purple and ZERO blue anywhere in the palette.
 * Crafted to feel like warm Japanese stationery & artisanal macarons rather than a generic
 * indigo/slate AI SaaS template — calm, tactile, high-contrast, and practical for daily use.
 *
 * - Light: Almond Cream (#FBF7F2) canvas, Meringue White (#FFFFFF) surfaces, Espresso Ink (#2C2420)
 * - Dark: Dark Roast Cocoa (#171412) canvas, Mocha (#231F1C) surfaces, Warm Cream (#F5EFEA) ink
 * - Primary Accent: Pistachio Matcha (#367452 light / #7CC498 dark)
 * - Semantic Macarons: Peach Apricot, Lemon Butter, Strawberry Rose, Mint Pistachio, Warm Caramel
 * - Every text/background pair satisfies WCAG AA (verified in tests/design-system-and-mascot.test.ts).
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
  /** Semantic info slot — mapped to Warm Caramel / Milk Tea (strictly zero blue). */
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
  bgBase: "#FBF7F2",
  bgSubtle: "#F3ECE3",
  surfaceCard: "#FFFFFF",
  surfaceElevated: "#FFFDFB",
  surfaceCode: "#1C1714",
  // Primary Brand: Pistachio Matcha Macaron
  brandPrimary: "#E5F2E8",
  brandPrimaryDepth: "#C6E2CD",
  brandStrong: "#367452",
  brandStrongDepth: "#295C40",
  brandOnStrong: "#FFFFFF",
  // Info / Meta: Warm Caramel Milk Tea (zero blue)
  accentBlue: "#F3EAE0",
  accentBlueText: "#7C5836",
  accentBlueDepth: "#DFCEBC",
  // Success: Fresh Pistachio Mint
  accentGreen: "#E4F3E7",
  accentGreenText: "#276B45",
  accentGreenDepth: "#BEE0C6",
  // Highlight / Medium: Apricot Peach Macaron
  accentPeach: "#FCECE4",
  accentPeachText: "#B45032",
  accentPeachDepth: "#F4CFC0",
  // Warning / Idea: Lemon Butter Macaron
  accentYellow: "#FCF4DA",
  accentYellowText: "#8A6012",
  accentYellowDepth: "#EEDB9D",
  // Danger / High: Strawberry Rose Macaron
  dangerSurface: "#FCE9EC",
  dangerStrong: "#C44556",
  dangerDepth: "#9E3241",
  dangerText: "#A62E3E",
  // Espresso & Oat Neutrals
  textPrimary: "#2C2420",
  textSecondary: "#665B54",
  textMuted: "#9A8E86",
  borderDefault: "#E9E0D6",
  borderStrong: "#D8CBBF",
  diffAddBg: "#E6F4E9",
  diffAddText: "#22613E",
  diffDelBg: "#FCEAED",
  diffDelText: "#A62E3E",
};

export const DARK_PALETTE: ColorPalette = {
  bgBase: "#171412",
  bgSubtle: "#1F1B18",
  surfaceCard: "#231F1C",
  surfaceElevated: "#2C2723",
  surfaceCode: "#12100E",
  // Primary Brand: Luminous Pistachio Matcha
  brandPrimary: "#1E3125",
  brandPrimaryDepth: "#2B4635",
  brandStrong: "#7CC498",
  brandStrongDepth: "#5EA87B",
  brandOnStrong: "#121C16",
  // Info / Meta: Toasted Caramel (zero blue)
  accentBlue: "#2E251D",
  accentBlueText: "#DEB996",
  accentBlueDepth: "#43362B",
  // Success: Soft Matcha Mint
  accentGreen: "#1A3022",
  accentGreenText: "#7FD09E",
  accentGreenDepth: "#274733",
  // Highlight / Medium: Warm Peach Coral
  accentPeach: "#33211B",
  accentPeachText: "#F4A488",
  accentPeachDepth: "#4B3128",
  // Warning / Idea: Honey Butter
  accentYellow: "#302817",
  accentYellowText: "#F2CE74",
  accentYellowDepth: "#473B22",
  // Danger / High: Rose Raspberry
  dangerSurface: "#361C20",
  dangerStrong: "#EE7A89",
  dangerDepth: "#C45463",
  dangerText: "#F8A4AE",
  // Dark Roast Cocoa Neutrals
  textPrimary: "#F5EFEA",
  textSecondary: "#B6AAA0",
  textMuted: "#84786F",
  borderDefault: "#342E29",
  borderStrong: "#473F38",
  diffAddBg: "#182D20",
  diffAddText: "#80D4A0",
  diffDelBg: "#341B1F",
  diffDelText: "#F8A4AE",
};

/** Radii (px / dp). Soft stationery feel: controls 12, grouped surfaces 16, sheets 20. */
export const KUMEPO_RADII = {
  card: 16,
  cardCompact: 12,
  button: 12,
  pill: 9999,
  sheet: 20,
  input: 12,
  badge: 8,
  code: 12,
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

export const KUMEPO_MOTION = {
  springSnappy: "cubic-bezier(0.2, 0.9, 0.3, 1.08)",
  easeStandard: "cubic-bezier(0.2, 0, 0, 1)",
  pressDurationMs: 95,
  transitionMs: 180,
  pressScale: 0.97,
  pressOffsetPx: 0,
  buttonLipPx: 0,
} as const;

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
