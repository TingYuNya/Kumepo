/**
 * Pepo — Kumepo's mascot mark (v3 "Calm Utility").
 *
 * A minimal single-colour line mark: two ears, a round head, dot eyes, a small
 * nose and mouth, plus an optional status dot that reflects REAL runtime state
 * (recording / coding / approval / verifying / organizing / offline).
 * Geometry mirrors the Android implementation (viewBox 0 0 48 48).
 *
 * Notice: State visuals MUST reflect real system/agent state only.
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

/**
 * Kept for API compatibility. All colour variants render the same line mark;
 * the variant only selects the stroke hue. `monochrome` uses `currentColor`.
 */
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

interface MarkColors {
  stroke: string;
  /** Solid tint behind the head (opaque so it hides ear strokes). `none` for mono. */
  tint: string;
}

const LIGHT: Record<Exclude<PepoVariant, "monochrome">, MarkColors> = {
  cream: { stroke: "#367452", tint: "#E5F2E8" },
  lavender: { stroke: "#8A6012", tint: "#FCF4DA" },
  mint: { stroke: "#276B45", tint: "#E4F3E7" },
  sky: { stroke: "#7C5836", tint: "#F3EAE0" },
  peach: { stroke: "#B45032", tint: "#FCECE4" },
};

const DARK: Record<Exclude<PepoVariant, "monochrome">, MarkColors> = {
  cream: { stroke: "#7CC498", tint: "#1E3125" },
  lavender: { stroke: "#F2CE74", tint: "#302817" },
  mint: { stroke: "#7FD09E", tint: "#1A3022" },
  sky: { stroke: "#DEB996", tint: "#2E251D" },
  peach: { stroke: "#F4A488", tint: "#33211B" },
};

const STATE_DOT: Partial<Record<PepoState, { light: string; dark: string }>> = {
  recording: { light: "#C44556", dark: "#EE7A89" },
  coding: { light: "#276B45", dark: "#7FD09E" },
  approval: { light: "#B45032", dark: "#F4A488" },
  verifying: { light: "#8A6012", dark: "#F2CE74" },
  organizing: { light: "#367452", dark: "#7CC498" },
  offline: { light: "#9A8E86", dark: "#84786F" },
};

function renderEyes(state: PepoState, stroke: string): string {
  if (state === "offline") {
    return `<path d="M17 25 H20.5 M27.5 25 H31" fill="none" stroke="${stroke}" stroke-width="1.8" stroke-linecap="round"/>`;
  }
  if (state === "celebrating") {
    return `<path d="M17 25.8 Q18.75 23.6 20.5 25.8 M27.5 25.8 Q29.25 23.6 31 25.8" fill="none" stroke="${stroke}" stroke-width="1.8" stroke-linecap="round"/>`;
  }
  return `<circle cx="18.75" cy="25" r="1.9" fill="${stroke}"/><circle cx="29.25" cy="25" r="1.9" fill="${stroke}"/>`;
}

function renderAccessory(accessory: PepoRenderOptions["accessory"], stroke: string): string {
  // Accessories are drawn as thin lines in the same colour — never decorative fills.
  if (accessory === "glasses") {
    return `<g fill="none" stroke="${stroke}" stroke-width="1.2"><circle cx="18.75" cy="25" r="3.6"/><circle cx="29.25" cy="25" r="3.6"/><path d="M22.35 25 H25.65"/></g>`;
  }
  if (accessory === "scarf") {
    return `<path d="M15.5 37.5 Q24 42.5 32.5 37.5" fill="none" stroke="${stroke}" stroke-width="1.6" stroke-linecap="round"/>`;
  }
  if (accessory === "beret") {
    return `<path d="M17 12.6 Q24 8.2 31 12.6" fill="none" stroke="${stroke}" stroke-width="1.6" stroke-linecap="round"/>`;
  }
  return "";
}

/**
 * Generates a self-contained SVG string for Pepo in any of the 8 runtime states.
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

  const mono = variant === "monochrome";
  const colors: MarkColors = mono
    ? { stroke: "currentColor", tint: "none" }
    : (darkMode ? DARK : LIGHT)[variant];
  const stroke = colors.stroke;
  const animated = !reducedMotion && state !== "offline";
  const bodyAnimClass = animated && (state === "idle" || state === "celebrating") ? ' class="pepo-animated"' : "";
  const dot = STATE_DOT[state];
  const dotColor = dot ? (mono ? "currentColor" : darkMode ? dot.dark : dot.light) : null;
  const dotPulse = animated && (state === "recording" || state === "coding") ? ' class="pepo-pulse"' : "";

  // Masks: hide ear strokes under the head (works even for the transparent mono
  // mark) and cut a ring around the status dot so it reads on any surface.
  const id = `pepo-m-${dot ? "d" : "n"}`;
  const ringCut = dot ? `<circle cx="38.5" cy="38.5" r="6.6" fill="#000"/>` : "";

  return `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 48 48" role="img" aria-label="${title}">
  <title>${title}</title>
  <defs>
    <mask id="${id}-ears" maskUnits="userSpaceOnUse" x="0" y="0" width="48" height="48">
      <rect width="48" height="48" fill="#fff"/>
      <circle cx="24" cy="26" r="15" fill="#000"/>
      ${ringCut}
    </mask>
    <mask id="${id}-face" maskUnits="userSpaceOnUse" x="0" y="0" width="48" height="48">
      <rect width="48" height="48" fill="#fff"/>
      ${ringCut}
    </mask>
  </defs>
  <g${bodyAnimClass}>
    <g mask="url(#${id}-ears)" fill="${colors.tint}" stroke="${stroke}" stroke-width="2.2">
      <circle cx="13.5" cy="13.5" r="5.5"/>
      <circle cx="34.5" cy="13.5" r="5.5"/>
    </g>
    <g mask="url(#${id}-face)">
      <circle cx="24" cy="26" r="15" fill="${colors.tint}" stroke="${stroke}" stroke-width="2.2"/>
      ${renderEyes(state, stroke)}
      <ellipse cx="24" cy="30.6" rx="2" ry="1.4" fill="${stroke}"/>
      <path d="M21.6 33.6 Q24 35.4 26.4 33.6" fill="none" stroke="${stroke}" stroke-width="1.6" stroke-linecap="round"/>
      ${renderAccessory(accessory, stroke)}
    </g>
  </g>
  ${dotColor ? `<circle cx="38.5" cy="38.5" r="4.2" fill="${dotColor}"${dotPulse}/>` : ""}
</svg>`;
}

/**
 * Generates the Kumepo app icon SVG: accent rounded tile with the white line mark.
 */
export function renderKumepoAppIconSvg(size = 512): string {
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 48 48" role="img" aria-label="Kumepo App Icon">
  <title>Kumepo App Icon</title>
  <rect width="48" height="48" rx="11" fill="#367452"/>
  <g transform="translate(24 24) scale(0.72) translate(-24 -25)" fill="none" stroke="#FFFFFF" stroke-width="2.2" stroke-linecap="round">
    <path d="M11.05 18.43 A5.5 5.5 0 1 1 18.78 11.94"/>
    <path d="M29.22 11.94 A5.5 5.5 0 1 1 36.95 18.43"/>
    <circle cx="24" cy="26" r="15"/>
    <circle cx="18.75" cy="25" r="1.9" fill="#FFFFFF" stroke="none"/>
    <circle cx="29.25" cy="25" r="1.9" fill="#FFFFFF" stroke="none"/>
    <ellipse cx="24" cy="30.6" rx="2" ry="1.4" fill="#FFFFFF" stroke="none"/>
    <path d="M21.6 33.6 Q24 35.4 26.4 33.6" stroke-width="1.6"/>
  </g>
</svg>`;
}
