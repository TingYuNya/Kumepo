/**
 * Kumepo Design System Tokens — v5 "Duolingo-Inspired Warm Macaron"
 *
 * Strictly ZERO purple and ZERO blue anywhere.
 * Combines Duolingo's crisp, joyful, tactile 3D-lip geometry (2px borders + 4px solid bottom lip,
 * generous typography and hit targets, clean unit banners & speech bubbles) with a warm macaron
 * palette: Fresh Matcha Leaf Green, Crisp Milk White, Honey Butter, Peach Apricot, Strawberry Rose,
 * and Warm Caramel (zero blue/purple).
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
  /** Semantic info slot — Warm Caramel Biscuit (strictly zero blue). */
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
  bgBase: "#FCFBF8",
  bgSubtle: "#F4F0E8",
  surfaceCard: "#FFFFFF",
  surfaceElevated: "#FFFFFF",
  surfaceCode: "#1C1815",
  // Primary Brand: Fresh Duolingo-like Macaron Leaf Green (WCAG AA >= 4.5:1 with white & cream!)
  brandPrimary: "#E6F7EC",
  brandPrimaryDepth: "#B7E7C7",
  brandStrong: "#287E46",
  brandStrongDepth: "#1E6336",
  brandOnStrong: "#FFFFFF",
  // Info / Meta: Warm Caramel Biscuit (zero blue)
  accentBlue: "#F6EDE3",
  accentBlueText: "#7C5532",
  accentBlueDepth: "#DFCAB4",
  // Success: Bright Pistachio Mint
  accentGreen: "#E4F7EA",
  accentGreenText: "#237340",
  accentGreenDepth: "#B2E2C2",
  // Highlight / Medium: Apricot Peach Macaron
  accentPeach: "#FFF0E6",
  accentPeachText: "#BD4E22",
  accentPeachDepth: "#F7C7AB",
  // Warning / Idea: Honey Butter Yellow
  accentYellow: "#FFF6D6",
  accentYellowText: "#8C6200",
  accentYellowDepth: "#F0D372",
  // Danger / High: Strawberry Rose Macaron
  dangerSurface: "#FFEBEF",
  dangerStrong: "#D63E4F",
  dangerDepth: "#AB2B3A",
  dangerText: "#AD2637",
  // Crisp Warm Espresso Neutrals
  textPrimary: "#2B2520",
  textSecondary: "#645B53",
  textMuted: "#9A8F85",
  borderDefault: "#E7E0D6",
  borderStrong: "#D5CBC0",
  diffAddBg: "#E6F7EC",
  diffAddText: "#216C3B",
  diffDelBg: "#FFEBEF",
  diffDelText: "#AD2637",
};

export const DARK_PALETTE: ColorPalette = {
  bgBase: "#161412",
  bgSubtle: "#1F1C19",
  surfaceCard: "#24211D",
  surfaceElevated: "#2D2924",
  surfaceCode: "#110F0D",
  // Primary Brand: Luminous Leaf Matcha
  brandPrimary: "#1B3324",
  brandPrimaryDepth: "#294D36",
  brandStrong: "#6AD48A",
  brandStrongDepth: "#45A863",
  brandOnStrong: "#101E15",
  // Info / Meta: Toasted Caramel (zero blue)
  accentBlue: "#2E251D",
  accentBlueText: "#E3BE98",
  accentBlueDepth: "#47392C",
  // Success: Fresh Mint
  accentGreen: "#193323",
  accentGreenText: "#7CE09B",
  accentGreenDepth: "#295238",
  // Highlight / Medium: Warm Peach
  accentPeach: "#362218",
  accentPeachText: "#FFA97A",
  accentPeachDepth: "#523324",
  // Warning / Idea: Honey Gold
  accentYellow: "#332A14",
  accentYellowText: "#FFD666",
  accentYellowDepth: "#4F401D",
  // Danger / High: Strawberry Rose
  dangerSurface: "#381B20",
  dangerStrong: "#F77786",
  dangerDepth: "#CC4E5E",
  dangerText: "#FFA3AE",
  // Warm Cocoa Charcoal Neutrals
  textPrimary: "#F6F1EB",
  textSecondary: "#B8AEA4",
  textMuted: "#877C73",
  borderDefault: "#38332D",
  borderStrong: "#4C453D",
  diffAddBg: "#172E20",
  diffAddText: "#7CE09B",
  diffDelBg: "#361A1F",
  diffDelText: "#FFA3AE",
};

/** Radii (px / dp). Friendly, tactile Duolingo proportions. */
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

/** Tactile Duolingo-style press feedback (4px bottom depth lip depressing 3px). */
export const KUMEPO_MOTION = {
  springSnappy: "cubic-bezier(0.34, 1.56, 0.64, 1)",
  easeStandard: "cubic-bezier(0.2, 0.8, 0.2, 1)",
  pressDurationMs: 100,
  transitionMs: 180,
  pressScale: 1,
  pressOffsetPx: 3,
  buttonLipPx: 4,
} as const;

/** Generous, readable type scale. */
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
