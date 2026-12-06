/**
 * Pepo v6 — Original Duolingo-Grade Flat-Vector Bear Mascot & App Icon for Kumepo
 *
 * Clean geometric color-blocking (no muddy wireframe strokes), warm honey-biscuit fur,
 * expressive double-catchlight espresso eyes, cozy cream snout, soft peach cheeks,
 * signature pistachio-matcha scarf, and 8 genuinely expressive runtime states with custom props.
 * Strictly ZERO purple and ZERO blue in the default warm macaron palette.
 *
 * Notice: State visuals MUST reflect real system/agent runtime state only.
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
 * Color variants kept backward-compatible with stored settings.
 * All non-mono palettes stay strictly within warm macaron hues (zero purple/blue).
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

interface BearPalette {
  fur: string;
  furLight: string;
  furDark: string;
  earInner: string;
  snout: string;
  cheek: string;
  ink: string;
  scarf: string;
  scarfDark: string;
  bgHalo: string;
}

const PALETTES: Record<Exclude<PepoVariant, "monochrome">, BearPalette> = {
  // Default: Honey-Caramel Mochi Bear + Warm Apricot-Coral Scarf (zero purple/blue/green!)
  cream: {
    fur: "#F2C799",
    furLight: "#F9DDBB",
    furDark: "#DFA873",
    earInner: "#FFA494",
    snout: "#FFF8EF",
    cheek: "#FF9282",
    ink: "#2B1E17",
    scarf: "#E86A4A",
    scarfDark: "#C24A2B",
    bgHalo: "#FFF0E6",
  },
  // Lemon Butter Bear
  lavender: {
    fur: "#F7DC94",
    furLight: "#FDECB8",
    furDark: "#E4BF64",
    earInner: "#FFA68A",
    snout: "#FFFBF2",
    cheek: "#FF9478",
    ink: "#2B1E17",
    scarf: "#E86A4A",
    scarfDark: "#C24A2B",
    bgHalo: "#FFF5D6",
  },
  // Strawberry Milk Bear (API key "mint" kept for compatibility)
  mint: {
    fur: "#FAD0D6",
    furLight: "#FDE3E7",
    furDark: "#E8ABB4",
    earInner: "#FFE0A3",
    snout: "#FFF9FA",
    cheek: "#F47E8C",
    ink: "#2E1C20",
    scarf: "#F2A84B",
    scarfDark: "#D1862B",
    bgHalo: "#FFEBF0",
  },
  // Milk-Tea Caramel Bear
  sky: {
    fur: "#E3B891",
    furLight: "#F0CEAE",
    furDark: "#C9986E",
    earInner: "#F5A38C",
    snout: "#FFF7EE",
    cheek: "#F58D7A",
    ink: "#2B1E17",
    scarf: "#F2A84B",
    scarfDark: "#CF842A",
    bgHalo: "#F5ECE2",
  },
  // Peach Mochi Bear
  peach: {
    fur: "#F7C3AD",
    furLight: "#FCD9C9",
    furDark: "#E3A288",
    earInner: "#FFE09E",
    snout: "#FFF8F4",
    cheek: "#F47E87",
    ink: "#2E1D18",
    scarf: "#D95638",
    scarfDark: "#B33E24",
    bgHalo: "#FFF0E8",
  },
};

function renderMonochrome(state: PepoState, size: number, title: string): string {
  const eyes =
    state === "offline"
      ? `<path d="M16.5 25.5 Q18.75 27.5 21 25.5 M27 25.5 Q29.25 27.5 31.5 25.5" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>`
      : state === "celebrating"
        ? `<path d="M16.5 26 Q18.75 23 21 26 M27 26 Q29.25 23 31.5 26" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>`
        : `<circle cx="18.8" cy="25" r="2.2" fill="currentColor"/><circle cx="29.2" cy="25" r="2.2" fill="currentColor"/>`;
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 48 48" role="img" aria-label="${title}">
  <title>${title}</title>
  <path d="M10.5 18.2 A5.8 5.8 0 1 1 19 11.4 M29 11.4 A5.8 5.8 0 1 1 37.5 18.2" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"/>
  <path d="M24 10.5 C35 10.5, 40 16.5, 39.6 24.8 C39.2 33, 33.5 37.5, 24 37.5 C14.5 37.5, 8.8 33, 8.4 24.8 C8 16.5, 13 10.5, 24 10.5 Z" fill="none" stroke="currentColor" stroke-width="2.4"/>
  ${eyes}
  <ellipse cx="24" cy="29.4" rx="2.3" ry="1.6" fill="currentColor"/>
  <path d="M20.8 32.2 Q22.4 34 24 32.3 Q25.6 34 27.2 32.2" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"/>
</svg>`;
}

function renderEyesAndMouth(state: PepoState, p: BearPalette): string {
  // Snout + nose always anchor the expression
  const snout = `
    <ellipse cx="60" cy="63.5" rx="15" ry="11.5" fill="${p.snout}"/>
    <path d="M55.2 57.6 C55.2 55.6, 64.8 55.6, 64.8 57.6 C64.8 60.4, 62 62.5, 60 62.5 C58 62.5, 55.2 60.4, 55.2 57.6 Z" fill="${p.ink}"/>
    <ellipse cx="58.4" cy="57.4" rx="1.7" ry="0.95" fill="#FFFFFF" opacity="0.45"/>
  `;

  if (state === "offline") {
    return `${snout}
    <path d="M38 52 Q43.5 56.5 49 52" fill="none" stroke="${p.ink}" stroke-width="3.2" stroke-linecap="round"/>
    <path d="M71 52 Q76.5 56.5 82 52" fill="none" stroke="${p.ink}" stroke-width="3.2" stroke-linecap="round"/>
    <path d="M56 66.8 Q60 69.2 64 66.8" fill="none" stroke="${p.ink}" stroke-width="2.2" stroke-linecap="round"/>`;
  }

  if (state === "celebrating") {
    return `${snout}
    <path d="M38 53 Q43.5 46.5 49 53" fill="none" stroke="${p.ink}" stroke-width="3.4" stroke-linecap="round"/>
    <path d="M71 53 Q76.5 46.5 82 53" fill="none" stroke="${p.ink}" stroke-width="3.4" stroke-linecap="round"/>
    <path d="M53.5 65 Q60 73.5 66.5 65 Z" fill="#E86272"/>
    <path d="M53.5 65 Q60 73.5 66.5 65" fill="none" stroke="${p.ink}" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>`;
  }

  if (state === "recording") {
    return `${snout}
    <ellipse cx="43.5" cy="51" rx="5.5" ry="6.2" fill="${p.ink}"/>
    <circle cx="41.7" cy="48.8" r="2.2" fill="#FFFFFF"/>
    <circle cx="45.3" cy="53.1" r="1.0" fill="#FFFFFF" opacity="0.85"/>
    <ellipse cx="76.5" cy="51" rx="5.5" ry="6.2" fill="${p.ink}"/>
    <circle cx="74.7" cy="48.8" r="2.2" fill="#FFFFFF"/>
    <circle cx="78.3" cy="53.1" r="1.0" fill="#FFFFFF" opacity="0.85"/>
    <ellipse cx="60" cy="68" rx="4.2" ry="3.8" fill="#E86272"/>
    <ellipse cx="60" cy="68" rx="4.2" ry="3.8" fill="none" stroke="${p.ink}" stroke-width="2"/>`;
  }

  if (state === "verifying") {
    // Curious focused glance + slight raised brow
    return `${snout}
    <path d="M37 42.5 Q43 40 48 43" fill="none" stroke="${p.ink}" stroke-width="2.2" stroke-linecap="round"/>
    <ellipse cx="44" cy="51.5" rx="5.2" ry="5.6" fill="${p.ink}"/>
    <circle cx="42.5" cy="49.5" r="2.0" fill="#FFFFFF"/>
    <ellipse cx="77" cy="51.5" rx="5.6" ry="6.0" fill="${p.ink}"/>
    <circle cx="75.3" cy="49.4" r="2.1" fill="#FFFFFF"/>
    <path d="M54.5 66.8 Q60 69.2 65.5 66" fill="none" stroke="${p.ink}" stroke-width="2.4" stroke-linecap="round"/>`;
  }

  if (state === "organizing") {
    // Glancing upward toward the glowing idea bulb
    return `${snout}
    <ellipse cx="44.5" cy="50.5" rx="5.2" ry="5.8" fill="${p.ink}"/>
    <circle cx="45.8" cy="48.5" r="2.1" fill="#FFFFFF"/>
    <ellipse cx="77.5" cy="50.5" rx="5.2" ry="5.8" fill="${p.ink}"/>
    <circle cx="78.8" cy="48.5" r="2.1" fill="#FFFFFF"/>
    <path d="M54 66 Q57 69.5 60 66.4 Q63 69.5 66 66" fill="none" stroke="${p.ink}" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>`;
  }

  // Default warm glossy eyes (idle, coding, approval)
  return `${snout}
    <ellipse cx="43.5" cy="51.5" rx="5.2" ry="5.8" fill="${p.ink}"/>
    <circle cx="41.8" cy="49.4" r="2.0" fill="#FFFFFF"/>
    <circle cx="45.2" cy="53.4" r="0.95" fill="#FFFFFF" opacity="0.85"/>
    <ellipse cx="76.5" cy="51.5" rx="5.2" ry="5.8" fill="${p.ink}"/>
    <circle cx="74.8" cy="49.4" r="2.0" fill="#FFFFFF"/>
    <circle cx="78.2" cy="53.4" r="0.95" fill="#FFFFFF" opacity="0.85"/>
    <path d="M53.5 65.8 Q56.8 69.5 60 66 Q63.2 69.5 66.5 65.8" fill="none" stroke="${p.ink}" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>`;
}

function renderStateProps(state: PepoState, p: BearPalette, animated: boolean): string {
  const pulse = animated ? ' class="pepo-pulse"' : "";

  switch (state) {
    case "recording":
      return `
      <!-- Coral studio microphone held in right paw + acoustic pulse arcs -->
      <g>
        <rect x="82" y="75" width="12" height="19" rx="6" fill="#FF6F59"/>
        <rect x="85" y="79" width="6" height="2" rx="1" fill="#FFF3EE" opacity="0.85"/>
        <rect x="85" y="83" width="6" height="2" rx="1" fill="#FFF3EE" opacity="0.85"/>
        <path d="M80 87 C80 95, 96 95, 96 87" fill="none" stroke="#2B1E17" stroke-width="2.4" stroke-linecap="round"/>
        <line x1="88" y1="95" x2="88" y2="103" stroke="#2B1E17" stroke-width="2.6" stroke-linecap="round"/>
        <line x1="83" y1="103" x2="93" y2="103" stroke="#2B1E17" stroke-width="2.6" stroke-linecap="round"/>
        <g${pulse}>
          <path d="M100 77 Q105 83 100 89" fill="none" stroke="#FF6F59" stroke-width="2.5" stroke-linecap="round"/>
          <path d="M105 73 Q112 83 105 93" fill="none" stroke="#FF9B85" stroke-width="2.2" stroke-linecap="round"/>
        </g>
      </g>`;

    case "organizing":
      return `
      <!-- Honey-gold idea bulb glowing above right ear -->
      <g${pulse}>
        <circle cx="99" cy="24" r="10.5" fill="#FFD447"/>
        <circle cx="96.5" cy="21" r="3" fill="#FFF7CC" opacity="0.85"/>
        <rect x="95.2" y="33.5" width="7.6" height="4.2" rx="1.6" fill="#C9986E"/>
        <line x1="99" y1="8" x2="99" y2="11" stroke="#F0B913" stroke-width="2.4" stroke-linecap="round"/>
        <line x1="112" y1="24" x2="115" y2="24" stroke="#F0B913" stroke-width="2.4" stroke-linecap="round"/>
        <line x1="109" y1="13" x2="111.5" y2="10.5" stroke="#F0B913" stroke-width="2.4" stroke-linecap="round"/>
      </g>
      <!-- Cozy memo card held in paws -->
      <g>
        <rect x="44" y="88" width="32" height="20" rx="5" fill="#FFF8EE" stroke="#E0D3C3" stroke-width="1.8"/>
        <line x1="50" y1="95" x2="70" y2="95" stroke="#E86A4A" stroke-width="2.4" stroke-linecap="round"/>
        <line x1="50" y1="101" x2="64" y2="101" stroke="#F0B913" stroke-width="2.2" stroke-linecap="round"/>
      </g>`;

    case "coding":
      return `
      <!-- Sleek round espresso glasses -->
      <g fill="none" stroke="${p.ink}" stroke-width="2.4">
        <circle cx="43.5" cy="51.5" r="9.2" fill="#FFF8EE" fill-opacity="0.16"/>
        <circle cx="76.5" cy="51.5" r="9.2" fill="#FFF8EE" fill-opacity="0.16"/>
        <path d="M52.7 51.5 Q60 49.5 67.3 51.5"/>
      </g>
      <!-- Compact dark-cocoa developer laptop with warm amber prompt -->
      <g>
        <rect x="33" y="86" width="54" height="24" rx="6" fill="#2B231E"/>
        <rect x="36.5" y="89.5" width="47" height="17" rx="3.5" fill="#1C1714"/>
        <path d="M43 95 L47.5 98 L43 101" fill="none" stroke="#FFD466" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>
        <line x1="51" y1="101" x2="59" y2="101" stroke="#FF9470" stroke-width="2.4" stroke-linecap="round"${pulse}/>
        <rect x="27" y="108" width="66" height="4.5" rx="2.2" fill="#463C35"/>
      </g>`;

    case "verifying":
      return `
      <!-- Honey-gold detective magnifying glass with warm cream sheen -->
      <g>
        <circle cx="84" cy="56" r="13.5" fill="#FFF5D6" fill-opacity="0.6" stroke="#E8A938" stroke-width="3.8"/>
        <path d="M77 50 Q80 46.5 85 47.5" fill="none" stroke="#FFFFFF" stroke-width="2.4" stroke-linecap="round"/>
        <line x1="93.5" y1="66" x2="104" y2="77" stroke="#C98A22" stroke-width="5.2" stroke-linecap="round"/>
      </g>`;

    case "approval":
      return `
      <!-- Warm apricot approval clipboard with coral check & honey alert dot -->
      <g>
        <rect x="74" y="68" width="31" height="38" rx="7" fill="#FFF7EE" stroke="#E0A56B" stroke-width="2.4"/>
        <rect x="83" y="64" width="13" height="6.5" rx="3" fill="#E0864F"/>
        <path d="M82 83 L86.5 87.5 L96.5 78" fill="none" stroke="#E86A4A" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>
        <line x1="82" y1="95" x2="97" y2="95" stroke="#DFCBB5" stroke-width="2.4" stroke-linecap="round"/>
        <circle cx="102" cy="70" r="7.5" fill="#F5A623"/>
        <line x1="102" y1="66.2" x2="102" y2="70.8" stroke="#FFFFFF" stroke-width="2.2" stroke-linecap="round"/>
        <circle cx="102" cy="73.8" r="1.2" fill="#FFFFFF"/>
      </g>`;

    case "celebrating":
      return `
      <!-- Warm Macaron confetti stars (Honey Gold, Peach, Strawberry, Caramel — zero purple/blue/green!) -->
      <g${pulse}>
        <path d="M18 22 L20 27 L25 29 L20 31 L18 36 L16 31 L11 29 L16 27 Z" fill="#FFD039"/>
        <path d="M101 18 L103 23 L108 25 L103 27 L101 32 L99 27 L94 25 L99 23 Z" fill="#FF758F"/>
        <circle cx="105" cy="46" r="4" fill="#FF9470"/>
        <circle cx="14" cy="48" r="3.6" fill="#F5B841"/>
        <circle cx="24" cy="14" r="2.8" fill="#E86A4A"/>
      </g>`;

    case "offline":
      return `
      <!-- Cozy warm caramel Zzz -->
      <g fill="none" stroke="#C9986E" stroke-linecap="round" stroke-linejoin="round">
        <path d="M90 34 H99 L90 42 H99" stroke-width="2.6"/>
        <path d="M101 20 H112 L101 30 H112" stroke-width="3"/>
      </g>`;

    default:
      return "";
  }
}

function renderAccessory(accessory: PepoRenderOptions["accessory"], state: PepoState, p: BearPalette): string {
  if (accessory === "glasses" && state !== "coding") {
    return `<g fill="none" stroke="${p.ink}" stroke-width="2.2">
      <circle cx="43.5" cy="51.5" r="8.8"/>
      <circle cx="76.5" cy="51.5" r="8.8"/>
      <path d="M52.3 51.5 Q60 49.8 67.7 51.5"/>
    </g>`;
  }
  if (accessory === "beret") {
    return `<g>
      <path d="M38 25 C42 12, 74 11, 82 24 C74 28, 46 28, 38 25 Z" fill="#E87A5D"/>
      <path d="M59 13 L61 8" stroke="#C45A3E" stroke-width="2.6" stroke-linecap="round"/>
    </g>`;
  }
  return "";
}

/**
 * Generates a self-contained flat-vector SVG string for Pepo v6 in any of the 8 runtime states.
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

  if (variant === "monochrome") {
    return renderMonochrome(state, size, title);
  }

  const p = PALETTES[variant];
  const animated = !reducedMotion && state !== "offline";
  const bodyAnimClass = animated && (state === "idle" || state === "celebrating") ? ' class="pepo-animated"' : "";
  const showHalo = !darkMode;
  const paws =
    state === "celebrating"
      ? `<ellipse cx="28" cy="78" rx="9" ry="7" transform="rotate(-38 28 78)" fill="${p.furDark}"/>
         <ellipse cx="92" cy="78" rx="9" ry="7" transform="rotate(38 92 78)" fill="${p.furDark}"/>`
      : state === "coding"
        ? ""
        : `<ellipse cx="36" cy="92" rx="8.5" ry="6.5" transform="rotate(-18 36 92)" fill="${p.furDark}"/>
           <ellipse cx="84" cy="92" rx="8.5" ry="6.5" transform="rotate(18 84 92)" fill="${p.furDark}"/>`;

  return `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 120 120" role="img" aria-label="${title}">
  <title>${title}</title>
  ${showHalo ? `<circle cx="60" cy="62" r="52" fill="${p.bgHalo}" opacity="0.65"/>` : `<circle cx="60" cy="62" r="52" fill="#2A2520" opacity="0.7"/>`}
  <ellipse cx="60" cy="111" rx="28" ry="4.5" fill="#2B1E17" opacity="${darkMode ? "0.35" : "0.10"}"/>
  <g${bodyAnimClass}>
    <!-- Rounded Teddy Ears -->
    <circle cx="32" cy="30" r="13.5" fill="${p.furDark}"/>
    <circle cx="32.5" cy="30.5" r="7.2" fill="${p.earInner}"/>
    <circle cx="88" cy="30" r="13.5" fill="${p.furDark}"/>
    <circle cx="87.5" cy="30.5" r="7.2" fill="${p.earInner}"/>

    <!-- Cozy Dumpling Body -->
    <path d="M35 76 C31 95, 39 109, 60 109 C81 109, 89 95, 85 76 Z" fill="${p.fur}"/>
    <ellipse cx="60" cy="96" rx="15" ry="10.5" fill="${p.snout}" opacity="0.88"/>

    <!-- Signature Pistachio Matcha Scarf -->
    <path d="M71 80 L81 96 C82 98, 79.5 100.5, 76.5 99.5 L70 96 L66 82 Z" fill="${p.scarfDark}"/>
    <path d="M35 74 Q60 85 85 74 L83 84 Q60 94 37 84 Z" fill="${p.scarf}"/>

    <!-- Chubby Bear Head (flat geometric shading, zero harsh outline) -->
    <path d="M55 22 Q59 15 64 21 Q67 17 69 22 Z" fill="${p.fur}"/>
    <path d="M60 22 C87 22, 99 36, 98 55 C97 73, 83 82, 60 82 C37 82, 23 73, 22 55 C21 36, 33 22, 60 22 Z" fill="${p.fur}"/>
    <ellipse cx="55" cy="33" rx="21" ry="7.5" fill="${p.furLight}" opacity="0.65"/>

    <!-- Soft Peach Cheeks -->
    <ellipse cx="33.5" cy="61" rx="7.6" ry="4.8" fill="${p.cheek}" opacity="0.58"/>
    <ellipse cx="86.5" cy="61" rx="7.6" ry="4.8" fill="${p.cheek}" opacity="0.58"/>

    <!-- Expressive Eyes, Snout & Mouth -->
    ${renderEyesAndMouth(state, p)}

    <!-- Paws -->
    ${paws}

    <!-- Optional Accessory & State Props -->
    ${renderAccessory(accessory, state, p)}
    ${renderStateProps(state, p, animated)}
  </g>
</svg>`;
}

/**
 * Generates the Kumepo v6 App Icon SVG:
 * Vibrant Warm Apricot-Coral rounded tile (#E86A4A) with an iconic close-up of Pepo's
 * warm almond-cream mochi bear face (strictly zero purple/blue/green).
 */
export function renderKumepoAppIconSvg(size = 512): string {
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 120 120" role="img" aria-label="Kumepo App Icon">
  <title>Kumepo App Icon</title>
  <defs>
    <clipPath id="km-icon-clip">
      <rect width="120" height="120" rx="28"/>
    </clipPath>
  </defs>
  <g clip-path="url(#km-icon-clip)">
    <!-- Warm Apricot Coral Tile + subtle terracotta base depth -->
    <rect width="120" height="120" fill="#E86A4A"/>
    <ellipse cx="60" cy="122" rx="64" ry="26" fill="#C94F30" opacity="0.55"/>

    <!-- Close-up Almond-Cream Pepo Bear Face -->
    <circle cx="29" cy="34" r="17" fill="#F7DCBE"/>
    <circle cx="29.8" cy="34.8" r="9.2" fill="#FFAD9C"/>
    <circle cx="91" cy="34" r="17" fill="#F7DCBE"/>
    <circle cx="90.2" cy="34.8" r="9.2" fill="#FFAD9C"/>

    <!-- Crown Tuft & Big Chubby Bear Head -->
    <path d="M54 24 Q59 15 65 23 Q69 18 71 24 Z" fill="#FFF3E4"/>
    <path d="M60 23 C93 23, 108 40, 107 65 C106 89, 89 101, 60 101 C31 101, 14 89, 13 65 C12 40, 27 23, 60 23 Z" fill="#FFF3E4"/>
    <ellipse cx="55" cy="37" rx="25" ry="9" fill="#FFFFFF" opacity="0.65"/>

    <!-- Rosy Peach Cheeks -->
    <ellipse cx="28" cy="72" rx="9.5" ry="6" fill="#FF9888" opacity="0.65"/>
    <ellipse cx="92" cy="72" rx="9.5" ry="6" fill="#FF9888" opacity="0.65"/>

    <!-- Meringue Snout & Expressive Bear Smile -->
    <ellipse cx="60" cy="76" rx="19" ry="14.5" fill="#FFFFFF"/>
    <path d="M53.8 68.5 C53.8 65.8, 66.2 65.8, 66.2 68.5 C66.2 72.1, 62.6 74.8, 60 74.8 C57.4 74.8, 53.8 72.1, 53.8 68.5 Z" fill="#2B1E17"/>
    <ellipse cx="57.8" cy="68.3" rx="2.1" ry="1.1" fill="#FFFFFF" opacity="0.45"/>
    <path d="M51.8 79 Q55.9 83.8 60 79.4 Q64.1 83.8 68.2 79" fill="none" stroke="#2B1E17" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>

    <!-- Big Glossy Double-Catchlight Espresso Eyes -->
    <ellipse cx="40" cy="60.5" rx="6.6" ry="7.4" fill="#2B1E17"/>
    <circle cx="37.8" cy="57.8" r="2.6" fill="#FFFFFF"/>
    <circle cx="42.2" cy="63" r="1.2" fill="#FFFFFF" opacity="0.88"/>
    <ellipse cx="80" cy="60.5" rx="6.6" ry="7.4" fill="#2B1E17"/>
    <circle cx="77.8" cy="57.8" r="2.6" fill="#FFFFFF"/>
    <circle cx="82.2" cy="63" r="1.2" fill="#FFFFFF" opacity="0.88"/>
  </g>
</svg>`;
}

export {
  KUMEPO_ICON_NAMES,
  renderKumepoIconSvg,
  type KumepoIconName,
  type KumepoIconOptions,
} from "./icons.js";
