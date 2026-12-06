/**
 * Pepo — Original 2D Abstract Bear Mascot for Kumepo
 *
 * Original flat geometric vector artwork designed specifically for Kumepo.
 * Features: big squishy rounded head, tiny pill ears, mochi body, stubby limbs,
 * bean eyes, soft snout, and 8 truthful runtime-driven operational states.
 *
 * Notice: State animations MUST reflect real system/agent state only.
 */

export type PepoState =
  | "idle"
  | "recording"
  | "organizing"
  | "coding"
  | "verifying"
  | "approval"
  | "celebrating"
  | "offline";

export type PepoVariant = "cream" | "lavender" | "mint" | "sky" | "peach" | "monochrome";

export interface PepoRenderOptions {
  state?: PepoState;
  variant?: PepoVariant;
  size?: number;
  reducedMotion?: boolean;
  darkMode?: boolean;
  accessory?: "none" | "scarf" | "glasses" | "beret";
  title?: string;
}

const VARIANT_COLORS: Record<
  PepoVariant,
  { fur: string; innerEar: string; snout: string; blush: string; stroke: string }
> = {
  cream: {
    fur: "#F5E6D3",
    innerEar: "#F5C7B3",
    snout: "#FFFDF9",
    blush: "#F5C7B3",
    stroke: "#2E2B39",
  },
  lavender: {
    fur: "#DFD5FA",
    innerEar: "#B7A5ED",
    snout: "#FFF9F1",
    blush: "#F5C7B3",
    stroke: "#2E2B39",
  },
  mint: {
    fur: "#D6F1DF",
    innerEar: "#9ED9B2",
    snout: "#FFFDF9",
    blush: "#F5C7B3",
    stroke: "#2E2B39",
  },
  sky: {
    fur: "#CFE9F7",
    innerEar: "#95CBEB",
    snout: "#FFFDF9",
    blush: "#F5C7B3",
    stroke: "#2E2B39",
  },
  peach: {
    fur: "#FCE0D2",
    innerEar: "#F0B196",
    snout: "#FFFDF9",
    blush: "#F2A591",
    stroke: "#2E2B39",
  },
  monochrome: {
    fur: "none",
    innerEar: "none",
    snout: "none",
    blush: "none",
    stroke: "currentColor",
  },
};

export const PEPO_STATE_LABELS: Record<PepoState, { en: string; zhCN: string }> = {
  idle: { en: "Ready", zhCN: "待机中" },
  recording: { en: "Recording voice", zhCN: "正在录音" },
  organizing: { en: "Organizing ideas", zhCN: "整理灵感中" },
  coding: { en: "Agent coding", zhCN: "Agent 开发中" },
  verifying: { en: "Verifying bug", zhCN: "复现验证中" },
  approval: { en: "Awaiting approval", zhCN: "等待人工审批" },
  celebrating: { en: "Completed!", zhCN: "已完成" },
  offline: { en: "Offline / Resting", zhCN: "离线休眠" },
};

function renderStateProp(state: PepoState, stroke: string, animated: boolean): string {
  const pulseCls = animated ? ' class="pepo-pulse"' : "";
  switch (state) {
    case "recording":
      return `
        <g aria-label="microphone">
          <circle cx="96" cy="76" r="14" fill="#F5C7B3" opacity="0.45"${pulseCls}/>
          <rect x="90" y="66" width="12" height="18" rx="6" fill="#6B50B0" stroke="${stroke}" stroke-width="2.5"/>
          <path d="M87 79 C87 86 105 86 105 79" fill="none" stroke="${stroke}" stroke-width="2.5" stroke-linecap="round"/>
          <line x1="96" y1="86" x2="96" y2="93" stroke="${stroke}" stroke-width="2.5" stroke-linecap="round"/>
        </g>`;
    case "organizing":
      return `
        <g aria-label="sticky-notes">
          <rect x="82" y="70" width="24" height="22" rx="5" fill="#F7E5A5" stroke="${stroke}" stroke-width="2.5" transform="rotate(-7 94 81)"/>
          <line x1="87" y1="78" x2="101" y2="76" stroke="${stroke}" stroke-width="2" stroke-linecap="round"/>
          <line x1="88" y1="84" x2="99" y2="82" stroke="${stroke}" stroke-width="2" stroke-linecap="round"/>
        </g>`;
    case "coding":
      return `
        <g aria-label="mini-keyboard">
          <rect x="34" y="92" width="52" height="16" rx="6" fill="#A8D5EF" stroke="${stroke}" stroke-width="2.5"/>
          <line x1="42" y1="98" x2="48" y2="98" stroke="${stroke}" stroke-width="2.5" stroke-linecap="round"/>
          <line x1="53" y1="98" x2="62" y2="98" stroke="${stroke}" stroke-width="2.5" stroke-linecap="round"/>
          <line x1="67" y1="98" x2="77" y2="98" stroke="${stroke}" stroke-width="2.5" stroke-linecap="round"/>
          <line x1="46" y1="103" x2="72" y2="103" stroke="${stroke}" stroke-width="2.5" stroke-linecap="round"/>
        </g>`;
    case "verifying":
      return `
        <g aria-label="magnifying-glass">
          <circle cx="93" cy="76" r="11" fill="#A8D5EF" fill-opacity="0.65" stroke="${stroke}" stroke-width="2.5"/>
          <line x1="101" y1="84" x2="109" y2="93" stroke="${stroke}" stroke-width="3.5" stroke-linecap="round"/>
          <path d="M89 72 A5 5 0 0 1 95 70" fill="none" stroke="#FFFFFF" stroke-width="2" stroke-linecap="round"/>
        </g>`;
    case "approval":
      return `
        <g aria-label="approval-document">
          <rect x="83" y="67" width="23" height="27" rx="5" fill="#FFFFFF" stroke="${stroke}" stroke-width="2.5"/>
          <rect x="90" y="64" width="9" height="5" rx="2" fill="#B7A5ED" stroke="${stroke}" stroke-width="2"/>
          <path d="M89 80 L93 84 L101 75" fill="none" stroke="#6B50B0" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>
        </g>`;
    case "celebrating":
      return `
        <g aria-label="celebration-star"${pulseCls}>
          <path d="M95 57 L98.2 64.2 L106 65 L100 70.2 L101.8 77.8 L95 73.8 L88.2 77.8 L90 70.2 L84 65 L91.8 64.2 Z"
            fill="#F7E5A5" stroke="${stroke}" stroke-width="2.2" stroke-linejoin="round"/>
        </g>`;
    case "offline":
      return `
        <g aria-label="sleep-zzz" opacity="0.78">
          <text x="86" y="42" font-family="ui-rounded, sans-serif" font-weight="800" font-size="11" fill="${stroke}">z</text>
          <text x="95" y="34" font-family="ui-rounded, sans-serif" font-weight="800" font-size="14" fill="${stroke}">Z</text>
        </g>`;
    case "idle":
    default:
      return "";
  }
}

function renderEyes(state: PepoState, stroke: string): string {
  if (state === "offline") {
    return `
      <path d="M43 56 Q47 60 51 56" fill="none" stroke="${stroke}" stroke-width="2.6" stroke-linecap="round"/>
      <path d="M69 56 Q73 60 77 56" fill="none" stroke="${stroke}" stroke-width="2.6" stroke-linecap="round"/>`;
  }
  if (state === "celebrating") {
    return `
      <path d="M43 57 Q47 51 51 57" fill="none" stroke="${stroke}" stroke-width="2.6" stroke-linecap="round"/>
      <path d="M69 57 Q73 51 77 57" fill="none" stroke="${stroke}" stroke-width="2.6" stroke-linecap="round"/>`;
  }
  return `
    <circle cx="47" cy="56" r="3.4" fill="${stroke}"/>
    <circle cx="73" cy="56" r="3.4" fill="${stroke}"/>`;
}

function renderAccessory(accessory: PepoRenderOptions["accessory"], stroke: string): string {
  if (accessory === "scarf") {
    return `<path d="M40 77 Q60 85 80 77 L78 85 Q60 92 42 85 Z" fill="#B7A5ED" stroke="${stroke}" stroke-width="2.2"/>`;
  }
  if (accessory === "glasses") {
    return `
      <g fill="none" stroke="${stroke}" stroke-width="2.2">
        <circle cx="47" cy="56" r="7.5"/>
        <circle cx="73" cy="56" r="7.5"/>
        <line x1="54.5" y1="56" x2="65.5" y2="56"/>
      </g>`;
  }
  if (accessory === "beret") {
    return `<ellipse cx="60" cy="24" rx="20" ry="7" fill="#B7A5ED" stroke="${stroke}" stroke-width="2.2"/>`;
  }
  return "";
}

/**
 * Generates an original, self-contained SVG string for Pepo in any of the 8 runtime states.
 */
export function renderPepoSvg(options: PepoRenderOptions = {}): string {
  const {
    state = "idle",
    variant = "cream",
    size = 96,
    reducedMotion = false,
    darkMode = false,
    accessory = "none",
    title = `Pepo (${PEPO_STATE_LABELS[state].en})`,
  } = options;

  const palette = VARIANT_COLORS[variant];
  const stroke = variant === "monochrome" ? palette.stroke : darkMode ? "#1A1826" : palette.stroke;
  const animated = !reducedMotion && state !== "offline";
  const bodyAnimClass = animated && (state === "idle" || state === "celebrating") ? ' class="pepo-animated"' : "";
  const blushMarkup =
    variant === "monochrome"
      ? ""
      : `<ellipse cx="38" cy="63" rx="5.5" ry="3.2" fill="${palette.blush}" opacity="0.8"/>
         <ellipse cx="82" cy="63" rx="5.5" ry="3.2" fill="${palette.blush}" opacity="0.8"/>`;

  return `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 120 120" role="img" aria-label="${title}">
  <title>${title}</title>
  <g${bodyAnimClass}>
    <!-- Ears -->
    <circle cx="34" cy="33" r="12" fill="${palette.fur}" stroke="${stroke}" stroke-width="3"/>
    <circle cx="86" cy="33" r="12" fill="${palette.fur}" stroke="${stroke}" stroke-width="3"/>
    ${
      variant === "monochrome"
        ? ""
        : `<circle cx="34" cy="33" r="6" fill="${palette.innerEar}"/>
           <circle cx="86" cy="33" r="6" fill="${palette.innerEar}"/>`
    }
    <!-- Plump mochi body -->
    <path d="M35 79 C32 95 38 106 60 106 C82 106 88 95 85 79 C81 70 39 70 35 79 Z"
      fill="${palette.fur}" stroke="${stroke}" stroke-width="3" stroke-linejoin="round"/>
    <!-- Stubby paws -->
    <ellipse cx="37" cy="86" rx="7.5" ry="6" fill="${palette.fur}" stroke="${stroke}" stroke-width="2.8"/>
    <ellipse cx="83" cy="86" rx="7.5" ry="6" fill="${palette.fur}" stroke="${stroke}" stroke-width="2.8"/>
    <!-- Big squishy abstract bear head -->
    <rect x="26" y="29" width="68" height="54" rx="27" fill="${palette.fur}" stroke="${stroke}" stroke-width="3"/>
    <!-- Snout -->
    <ellipse cx="60" cy="64" rx="13" ry="9.5" fill="${palette.snout}" stroke="${stroke}" stroke-width="2.2"/>
    <ellipse cx="60" cy="60.5" rx="4.2" ry="2.8" fill="${stroke}"/>
    <path d="M56.5 66.5 Q60 69.5 63.5 66.5" fill="none" stroke="${stroke}" stroke-width="2.2" stroke-linecap="round"/>
    ${blushMarkup}
    ${renderEyes(state, stroke)}
    ${renderAccessory(accessory, stroke)}
    ${renderStateProp(state, stroke, animated)}
  </g>
</svg>`;
}

/**
 * Generates the Kumepo app icon SVG (rounded cream squircle + Pepo face + lavender dot).
 */
export function renderKumepoAppIconSvg(size = 512): string {
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 120 120" role="img" aria-label="Kumepo App Icon">
  <rect x="6" y="6" width="108" height="108" rx="28" fill="#FFF9F1" stroke="#B7A5ED" stroke-width="5"/>
  <circle cx="38" cy="37" r="11" fill="#F5E6D3" stroke="#2E2B39" stroke-width="3.2"/>
  <circle cx="82" cy="37" r="11" fill="#F5E6D3" stroke="#2E2B39" stroke-width="3.2"/>
  <circle cx="38" cy="37" r="5.5" fill="#F5C7B3"/>
  <circle cx="82" cy="37" r="5.5" fill="#F5C7B3"/>
  <rect x="26" y="34" width="68" height="56" rx="28" fill="#F5E6D3" stroke="#2E2B39" stroke-width="3.2"/>
  <ellipse cx="60" cy="69" rx="13.5" ry="9.5" fill="#FFFDF9" stroke="#2E2B39" stroke-width="2.4"/>
  <ellipse cx="60" cy="65.5" rx="4.4" ry="3" fill="#2E2B39"/>
  <path d="M56 71.5 Q60 75 64 71.5" fill="none" stroke="#2E2B39" stroke-width="2.4" stroke-linecap="round"/>
  <circle cx="46" cy="60" r="3.8" fill="#2E2B39"/>
  <circle cx="74" cy="60" r="3.8" fill="#2E2B39"/>
  <ellipse cx="37" cy="67" rx="5.5" ry="3.2" fill="#F5C7B3"/>
  <ellipse cx="83" cy="67" rx="5.5" ry="3.2" fill="#F5C7B3"/>
  <circle cx="95" cy="94" r="7" fill="#6B50B0"/>
</svg>`;
}
