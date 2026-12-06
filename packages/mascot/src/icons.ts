/**
 * Kumepo v7 — Independently Hand-Crafted Flat-Vector Navigation & Capture SVG Icons.
 *
 * Strictly zero purple, zero blue, zero green. Designed to harmonize with Pepo v6's
 * warm honey-caramel / apricot-coral / almond-cream macaron language on a 32x32 grid.
 */

export type KumepoIconName =
  | "nav-plan"
  | "nav-agent"
  | "nav-me"
  | "action-plus"
  | "arc-text"
  | "arc-voice"
  | "arc-screenshot";

export interface KumepoIconOptions {
  size?: number;
  active?: boolean;
  darkMode?: boolean;
  title?: string;
}

export const KUMEPO_ICON_NAMES: readonly KumepoIconName[] = [
  "nav-plan",
  "nav-agent",
  "nav-me",
  "action-plus",
  "arc-text",
  "arc-voice",
  "arc-screenshot",
] as const;

export function renderKumepoIconSvg(name: KumepoIconName, options: KumepoIconOptions = {}): string {
  const size = options.size ?? 32;
  const active = options.active ?? true;
  const dark = options.darkMode ?? false;

  const primary = active
    ? dark ? "#FF9470" : "#E46442"
    : dark ? "#9C8E84" : "#8B7D73";
  const primaryStrong = active
    ? dark ? "#FFB296" : "#C24A2B"
    : dark ? "#7A6E65" : "#6D6057";
  const softFill = active
    ? dark ? "#3F261D" : "#FFF2EA"
    : dark ? "#332C27" : "#EFE6DD";
  const honey = active
    ? dark ? "#FFD66B" : "#F5B832"
    : dark ? "#8A7D73" : "#B9AAA0";
  const honeySoft = active
    ? dark ? "#4A3A1A" : "#FFF3CD"
    : dark ? "#3A332D" : "#F3ECE4";
  const ink = dark ? "#241914" : "#2B1E17";
  const cream = dark ? "#FFF6EE" : "#FFFFFF";
  const fur = active
    ? dark ? "#F4C99C" : "#F0BE8A"
    : dark ? "#9C8E84" : "#8B7D73";
  const furShade = active
    ? dark ? "#DDA56F" : "#DC9F66"
    : dark ? "#7F736A" : "#75685F";
  const cheek = active ? "#FF8B7B" : softFill;
  const earInner = active ? "#FFA392" : softFill;

  let body = "";
  switch (name) {
    case "nav-plan":
      body = `
  <!-- Twin top binder rings -->
  <rect x="9.2" y="2.8" width="3.4" height="6.8" rx="1.7" fill="${primaryStrong}" />
  <rect x="19.4" y="2.8" width="3.4" height="6.8" rx="1.7" fill="${primaryStrong}" />
  <!-- Rounded planner card -->
  <rect x="4" y="6.2" width="24" height="22.3" rx="6.2" fill="${primary}" />
  <!-- Cream inner page -->
  <rect x="6.3" y="12.2" width="19.4" height="14" rx="4" fill="${softFill}" />
  <!-- Bold rounded checkmark -->
  <path d="M9.6 19.2 L12.2 21.8 L16.8 16.4" fill="none" stroke="${primaryStrong}" stroke-width="2.7" stroke-linecap="round" stroke-linejoin="round" />
  <!-- Neat checklist bar -->
  <rect x="18.6" y="16.5" width="4.8" height="2.4" rx="1.2" fill="${primary}" opacity="0.85" />
  <rect x="18.6" y="20.3" width="3.6" height="2.4" rx="1.2" fill="${primary}" opacity="0.55" />
  <!-- Honey inspiration sparkle -->
  <path d="M26.5 2.5 L27.3 4.7 L29.5 5.5 L27.3 6.3 L26.5 8.5 L25.7 6.3 L23.5 5.5 L25.7 4.7 Z" fill="${honey}" />`;
      break;

    case "nav-agent":
      body = `
  <!-- Top honey antenna spark -->
  <rect x="14.7" y="5.6" width="2.6" height="3.6" rx="1.3" fill="${primaryStrong}" />
  <circle cx="16" cy="4.4" r="2.6" fill="${honey}" />
  <!-- Side ear pods -->
  <rect x="2" y="14.2" width="3.2" height="7.4" rx="1.6" fill="${primaryStrong}" />
  <rect x="26.8" y="14.2" width="3.2" height="7.4" rx="1.6" fill="${primaryStrong}" />
  <!-- Plump rounded companion head -->
  <rect x="4.5" y="8.6" width="23" height="19.2" rx="8" fill="${primary}" />
  <!-- Cozy dark visor screen -->
  <rect x="7.6" y="12.8" width="16.8" height="10.4" rx="4.6" fill="${active ? ink : softFill}" />
  <!-- Glowing terminal >_ companion eyes -->
  <path d="M11.2 15.8 L14.1 18 L11.2 20.2" fill="none" stroke="${active ? honey : primaryStrong}" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round" />
  <rect x="16.4" y="18.8" width="4.6" height="2.2" rx="1.1" fill="${active ? cream : primaryStrong}" />`;
      break;

    case "nav-me":
      body = `
  <!-- Round bear ears -->
  <circle cx="9.2" cy="9.4" r="4.8" fill="${furShade}" />
  <circle cx="9.2" cy="9.4" r="4.1" fill="${fur}" />
  <circle cx="9.4" cy="9.6" r="2.2" fill="${earInner}" />
  <circle cx="22.8" cy="9.4" r="4.8" fill="${furShade}" />
  <circle cx="22.8" cy="9.4" r="4.1" fill="${fur}" />
  <circle cx="22.6" cy="9.6" r="2.2" fill="${earInner}" />
  <!-- Squishy bear head -->
  <rect x="5" y="8.4" width="22" height="19.6" rx="9.8" fill="${fur}" />
  <!-- Warm snout pad -->
  <ellipse cx="16" cy="21.4" rx="5.5" ry="4" fill="${active ? cream : softFill}" />
  <!-- Soft cheeks -->
  <ellipse cx="9.2" cy="20.2" rx="2.3" ry="1.4" fill="${cheek}" opacity="${active ? "0.7" : "0"}" />
  <ellipse cx="22.8" cy="20.2" rx="2.3" ry="1.4" fill="${cheek}" opacity="${active ? "0.7" : "0"}" />
  <!-- Expressive eyes -->
  <circle cx="11.6" cy="16.6" r="1.8" fill="${active ? ink : softFill}" />
  <circle cx="20.4" cy="16.6" r="1.8" fill="${active ? ink : softFill}" />
  ${active ? `<circle cx="11" cy="15.9" r="0.6" fill="#FFFFFF" /><circle cx="19.8" cy="15.9" r="0.6" fill="#FFFFFF" />` : ""}
  <!-- Cute nose + bear smile -->
  <ellipse cx="16" cy="20.1" rx="1.8" ry="1.25" fill="${active ? ink : primaryStrong}" />
  <path d="M13.9 22.3 Q16 23.8 18.1 22.3" fill="none" stroke="${active ? ink : primaryStrong}" stroke-width="1.5" stroke-linecap="round" />`;
      break;

    case "action-plus":
      body = `
  <path d="M16 7.5 V24.5 M7.5 16 H24.5" fill="none" stroke="${dark ? ink : "#FFFFFF"}" stroke-width="3.8" stroke-linecap="round" />`;
      break;

    case "arc-text":
      body = `
  <!-- Memo paper card -->
  <rect x="4.5" y="4" width="18.5" height="23.5" rx="5" fill="${softFill}" stroke="${primary}" stroke-width="2" />
  <!-- Honey corner tab -->
  <path d="M17 4 H18.5 A4.5 4.5 0 0 1 23 8.5 V10 H19 A2 2 0 0 1 17 8 Z" fill="${honey}" />
  <!-- Text lines -->
  <rect x="8.5" y="11" width="9.5" height="2.4" rx="1.2" fill="${primary}" />
  <rect x="8.5" y="15.8" width="7.5" height="2.4" rx="1.2" fill="${primary}" opacity="0.65" />
  <rect x="8.5" y="20.6" width="5.5" height="2.4" rx="1.2" fill="${primary}" opacity="0.45" />
  <!-- Chunky warm pen badge -->
  <g transform="translate(21.5 21.5) rotate(-42)">
    <rect x="-3" y="-6.5" width="6" height="11.5" rx="2.5" fill="${primaryStrong}" />
    <path d="M-2.2 5 L0 8.5 L2.2 5 Z" fill="${honey}" />
  </g>`;
      break;

    case "arc-voice":
      body = `
  <!-- Studio microphone capsule -->
  <rect x="9.8" y="4" width="9.8" height="14.6" rx="4.9" fill="${primary}" />
  <rect x="12.2" y="6.6" width="2.4" height="5.5" rx="1.2" fill="${cream}" opacity="0.45" />
  <!-- U-cradle + stand -->
  <path d="M7.2 13.8 C7.2 19.2 10.5 22.4 14.7 22.4 C18.9 22.4 22.2 19.2 22.2 13.8" fill="none" stroke="${primaryStrong}" stroke-width="2.6" stroke-linecap="round" />
  <path d="M14.7 22.4 V27.2 M10.6 27.2 H18.8" fill="none" stroke="${primaryStrong}" stroke-width="2.6" stroke-linecap="round" />
  <!-- Live warm sound wave arcs -->
  <path d="M24.2 9.2 C25.9 11 25.9 14.2 24.2 16" fill="none" stroke="${honey}" stroke-width="2.4" stroke-linecap="round" />
  <path d="M27.3 6.8 C30 9.8 30 15.4 27.3 18.4" fill="none" stroke="${honey}" stroke-width="2.4" stroke-linecap="round" opacity="0.78" />`;
      break;

    case "arc-screenshot":
      body = `
  <!-- Symmetrical viewfinder corners -->
  <path d="M2.6 8.4 V5.6 A3 3 0 0 1 5.6 2.6 H8.4" fill="none" stroke="${primaryStrong}" stroke-width="2.1" stroke-linecap="round" />
  <path d="M23.6 2.6 H26.4 A3 3 0 0 1 29.4 5.6 V8.4" fill="none" stroke="${primaryStrong}" stroke-width="2.1" stroke-linecap="round" />
  <path d="M2.6 23.6 V26.4 A3 3 0 0 0 5.6 29.4 H8.4" fill="none" stroke="${primaryStrong}" stroke-width="2.1" stroke-linecap="round" />
  <path d="M29.4 23.6 V26.4 A3 3 0 0 1 26.4 29.4 H23.6" fill="none" stroke="${primaryStrong}" stroke-width="2.1" stroke-linecap="round" />
  <!-- Rounded photo frame -->
  <rect x="6" y="7" width="20" height="18" rx="4.2" fill="${honeySoft}" stroke="${primary}" stroke-width="1.9" />
  <!-- Honey sun -->
  <circle cx="11.6" cy="12.4" r="2.3" fill="${honey}" />
  <!-- Layered warm mountains -->
  <path d="M7.3 23.8 L12.9 17.2 Q14.1 15.8 15.3 17.2 L19.6 22.2 L20.6 23.8 Z" fill="${furShade}" />
  <path d="M14.2 23.8 L19.2 15.9 Q20.4 14.3 21.7 15.9 L24.8 21.2 V23.8 Z" fill="${primary}" />`;
      break;
  }

  const labelAttr = options.title ? `role="img" aria-label="${options.title}"` : `aria-hidden="true"`;
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 32 32" width="${size}" height="${size}" ${labelAttr}>${body}\n</svg>`;
}
