/**
 * Pepo V2.0 — Official Kumepo Hibernating Cream Bear Mascot & Coral App Icon
 *
 * Uses the exact original vector paths and 1536x1536 coordinate system designed in
 * `packages/mascot/assets/pepo-v2/` (brand palette: Cream #FEF6F0, Coral #DD7554,
 * Ink #311A15, Blush #FAB090). Rendered inside a tinted squircle container by default
 * so the creamy off-white silhouette maintains crisp contrast on both light and dark surfaces.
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
  idle: { en: "Sleep / Ready", zhCN: "待机中" },
  recording: { en: "Listening", zhCN: "正在录音" },
  organizing: { en: "Idea Sparkle", zhCN: "整理灵感中" },
  coding: { en: "Focus / Coding", zhCN: "Agent 开发中" },
  verifying: { en: "Thinking / Verifying", zhCN: "复现验证中" },
  approval: { en: "Waiting Approval", zhCN: "等待人工审批" },
  celebrating: { en: "Done!", zhCN: "已完成" },
  offline: { en: "Offline / Rainy", zhCN: "离线休眠" },
};

/** Exact original Pepo V2.0 hibernating bear paths on 0 0 1536 1536 canvas. */
export const PEPO_V2_SILHOUETTE_PATH =
  "M303 821 C323 721 365 639 433 573 C414 550 411 527 420 505 C431 474 457 450 489 450 C520 450 543 466 559 489 C621 460 692 443 768 443 C844 443 916 460 978 489 C996 463 1018 450 1045 450 C1086 450 1119 481 1120 522 C1120 542 1113 558 1102 572 C1188 658 1240 763 1238 895 C1268 907 1288 936 1289 969 C1289 1014 1254 1048 1209 1048 L1122 1048 C1107 1075 1085 1090 1053 1090 L657 1091 C541 1092 437 1088 381 1077 C297 1063 247 1008 247 936 C247 886 270 847 303 821 Z";

export const PEPO_V2_NOSE_PATH =
  "M582 873 C597 873 608 878 608 888 C608 897 595 906 583 906 C571 906 558 897 558 888 C558 878 569 873 582 873 Z";

const CONTAINER_BG: Record<Exclude<PepoVariant, "monochrome">, { light: string; dark: string }> = {
  // Primary Coral colorway from user's Pepo V2 design (#DD7554)
  cream: { light: "#DD7554", dark: "#B85C3F" },
  peach: { light: "#DD7554", dark: "#B85C3F" },
  // Alternate official V2 container colorways (warm cocoa / honey / coral)
  sky: { light: "#B58D78", dark: "#7D5E4E" },
  lavender: { light: "#C78E54", dark: "#8C6136" },
  mint: { light: "#C97A63", dark: "#8E5241" },
};

const BASE_CHEEKS = `<g id="cheeks" fill="#FAB090"><ellipse cx="375.5" cy="927" rx="58" ry="31"/><ellipse cx="818" cy="927" rx="58.5" ry="31"/></g>`;
const BASE_NOSE = `<path id="nose" fill="#2F1C14" d="${PEPO_V2_NOSE_PATH}"/>`;
const SLEEP_EYES = `<g id="eyes" fill="none" stroke="#311A15" stroke-width="23" stroke-linecap="round"><path d="M417 872 L488 866"/><path d="M703 866 L775 872"/></g>`;

function renderStateInner(state: PepoState): { preBody?: string; faceAndProps: string; postMascot?: string; transform?: string } {
  switch (state) {
    case "recording":
      // 04-listen
      return {
        faceAndProps: `${BASE_CHEEKS}<circle cx="451" cy="861" r="21" fill="#311A15"/><circle cx="739" cy="861" r="21" fill="#311A15"/>${BASE_NOSE}<path class="pepo-listen-wave" d="M1176 645 Q1230 690 1230 747 M1228 592 Q1314 663 1314 747" fill="none" stroke="#FEF6F0" stroke-width="21" stroke-linecap="round" stroke-linejoin="round"/>`,
      };
    case "organizing":
      // 03-idea
      return {
        faceAndProps: `${BASE_CHEEKS}<path d="M418 879 Q453 839 487 879 M703 879 Q739 839 774 879" fill="none" stroke="#311A15" stroke-width="23" stroke-linecap="round" stroke-linejoin="round"/>${BASE_NOSE}<path class="pepo-spark" d="M1095 304 Q1103 373 1172 381 Q1103 389 1095 458 Q1087 389 1018 381 Q1087 373 1095 304Z" fill="#FEF6F0"/><path class="pepo-spark" d="M1212 454 Q1220 477 1243 485 Q1220 493 1212 516 Q1204 493 1181 485 Q1204 477 1212 454Z" fill="#FEF6F0"/><path class="pepo-spark" d="M988 287 Q996 301 1010 309 Q996 317 988 331 Q980 317 966 309 Q980 301 988 287Z" fill="#FEF6F0"/>`,
      };
    case "coding":
      // 05-focus (tiny laptop + sparkle + paw)
      return {
        faceAndProps: `${BASE_CHEEKS}<path d="M420 862 L485 874 M705 874 L770 862" fill="none" stroke="#311A15" stroke-width="23" stroke-linecap="round" stroke-linejoin="round"/>${BASE_NOSE}<path d="M909 846 Q911 827 931 827 L1221 827 Q1244 827 1239 850 L1201 1028 L872 1028Z" fill="#927A70"/><path d="M931 847 L1216 847 L1182 1008 L895 1008Z" fill="#B5A095"/><rect x="839" y="1016" width="389" height="35" rx="17" fill="#765E53"/><path d="M1066 899 Q1074 919 1094 927 Q1074 935 1066 955 Q1058 935 1038 927 Q1058 919 1066 899Z" fill="#FEF6F0"/><g transform="translate(902 1045) rotate(-20)"><path d="M-71 18 C-71 -30 -39 -54 1 -54 C43 -54 72 -30 72 14 C72 54 43 78 2 78 C-39 78 -71 54 -71 18Z" fill="#FEF6F0"/><path d="M-13 40 Q0 50 13 40" fill="none" stroke="#E8D2C5" stroke-width="10" stroke-linecap="round" stroke-linejoin="round"/></g>`,
      };
    case "verifying":
      // 18-thinking
      return {
        faceAndProps: `${BASE_CHEEKS}<ellipse cx="451" cy="866" rx="20" ry="20" fill="#311A15"/><ellipse cx="739" cy="866" rx="20" ry="20" fill="#311A15"/>${BASE_NOSE}<g transform="translate(659 967) rotate(-20)"><ellipse cx="0" cy="0" rx="58" ry="45" fill="#FEF6F0"/><path d="M-15 23.85 Q0 31.5 15 23.85" fill="none" stroke="#E8D2C5" stroke-width="8" stroke-linecap="round" stroke-linejoin="round"/></g>`,
        postMascot: `<ellipse cx="1063" cy="570" rx="21" ry="21" fill="#C7ADD9"/><ellipse cx="1127" cy="508" rx="34" ry="34" fill="#C7ADD9"/><ellipse cx="1196" cy="415" rx="83" ry="64" fill="#C7ADD9"/><path d="M1196 377 Q1202.08 408.92 1234 415 Q1202.08 421.08 1196 453 Q1189.92 421.08 1158 415 Q1189.92 408.92 1196 377Z" fill="#FEF6F0"/>`,
      };
    case "approval":
      // 17-waiting
      return {
        faceAndProps: `${BASE_CHEEKS}<path d="M425 861 Q451 881 483 862 M708 862 Q739 881 769 861" fill="none" stroke="#311A15" stroke-width="22" stroke-linecap="round" stroke-linejoin="round"/>${BASE_NOSE}`,
        postMascot: `<g transform="translate(1042 365)"><ellipse cx="0" cy="0" rx="17" ry="17" fill="#E9B75D"/><ellipse cx="61" cy="0" rx="17" ry="17" fill="#E9B75D"/><ellipse cx="122" cy="0" rx="17" ry="17" fill="#E9B75D"/></g>`,
      };
    case "celebrating":
      // 06-done
      return {
        preBody: `<path d="M1162 875 C1190 828 1218 779 1239 738 C1257 703 1299 703 1317 735 C1345 784 1303 857 1260 909 C1233 943 1194 950 1163 927Z" fill="#FEF6F0"/>`,
        faceAndProps: `${BASE_CHEEKS}<path d="M418 879 Q453 839 487 879 M703 879 Q739 839 774 879" fill="none" stroke="#311A15" stroke-width="23" stroke-linecap="round" stroke-linejoin="round"/>${BASE_NOSE}<circle cx="1145" cy="443" r="83" fill="#FEF6F0"/><path d="M1106 445 L1135 474 L1184 416" fill="none" stroke="#78947D" stroke-width="21" stroke-linecap="round" stroke-linejoin="round"/>`,
      };
    case "offline":
      // 16-rain (official README mapping: offline=16-rain)
      return {
        preBody: `<g id="rain-umbrella"><path d="M330 330 l-26 46 M260 480 l-26 46 M352 610 l-26 46 M1190 335 l-26 46 M1300 490 l-26 46 M1240 625 l-26 46" fill="none" stroke="#7495AF" stroke-width="13" stroke-linecap="round" stroke-linejoin="round"/><path d="M437 554 C454 378 597 255 775 255 C953 255 1096 378 1113 554 Q1056 498 1000 554 Q944 498 888 554 Q832 498 776 554 Q720 498 664 554 Q608 498 552 554 Q494 498 437 554Z" fill="#7495AF"/><path d="M775 244 L775 214 M775 553 L775 710 Q775 756 817 756" fill="none" stroke="#927A70" stroke-width="19" stroke-linecap="round" stroke-linejoin="round"/><path d="M775 267 Q665 352 664 546 M775 267 Q885 352 888 546" fill="none" stroke="#A7C0D0" stroke-width="12" stroke-linecap="round" stroke-linejoin="round"/></g>`,
        faceAndProps: `${BASE_CHEEKS}${SLEEP_EYES}${BASE_NOSE}`,
        transform: `translate(0 110)`,
      };
    case "idle":
    default:
      // 01-sleep
      return {
        faceAndProps: `${BASE_CHEEKS}${SLEEP_EYES}${BASE_NOSE}`,
      };
  }
}

export function renderPepoSvg(options: PepoRenderOptions = {}): string {
  const state: PepoState = options.state ?? "idle";
  const variant: PepoVariant = options.variant ?? "cream";
  const size = options.size ?? 120;
  const reducedMotion = options.reducedMotion ?? false;
  const darkMode = options.darkMode ?? false;
  const label = options.title ?? `Pepo — ${PEPO_STATE_LABELS[state].zhCN}`;

  if (variant === "monochrome") {
    return `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 1536 1536" role="img" aria-label="${label}"><title>${label}</title><defs><mask id="pepo-mono-cut"><rect width="1536" height="1536" fill="white"/><g fill="none" stroke="black" stroke-width="26" stroke-linecap="round"><path d="M417 872 L488 866"/><path d="M703 866 L775 872"/></g><path fill="black" d="${PEPO_V2_NOSE_PATH}"/></mask></defs><g mask="url(#pepo-mono-cut)"><path fill="currentColor" d="${PEPO_V2_SILHOUETTE_PATH}"/></g></svg>`;
  }

  const bgPalette = CONTAINER_BG[variant];
  const bgColor = darkMode ? bgPalette.dark : bgPalette.light;
  const parts = renderStateInner(state);
  const animCss = reducedMotion
    ? ""
    : `<style>.pepo-animated{transform-origin:768px 1090px;animation:pepo-breathe 4.8s ease-in-out infinite}.pepo-pulse{animation:pepo-listen 1.6s ease-in-out infinite}.pepo-spark{transform-box:fill-box;transform-origin:center;animation:pepo-sparkle 2s ease-in-out infinite}@keyframes pepo-breathe{0%,100%{transform:scale(1,1)}50%{transform:scale(1.012,.975)}}@keyframes pepo-listen{0%,100%{opacity:.4}50%{opacity:1}}@keyframes pepo-sparkle{0%,100%{opacity:.65;transform:scale(.88)}50%{opacity:1;transform:scale(1.12)}}@media (prefers-reduced-motion:reduce){*{animation:none!important}}</style>`;
  const groupClass = reducedMotion
    ? ""
    : state === "recording"
      ? ` class="pepo-pulse"`
      : ` class="pepo-animated"`;

  // Offline renders rain/umbrella outside translated mascot group; all others scale 1.06 cleanly inside squircle container
  const innerSvg = state === "offline"
    ? `${parts.preBody ?? ""}<g id="mascot" transform="${parts.transform ?? ""}"${groupClass}><path id="silhouette" fill="#FEF6F0" d="${PEPO_V2_SILHOUETTE_PATH}"/>${parts.faceAndProps}</g>`
    : `<g id="mascot"${groupClass}>${parts.preBody ?? ""}<path id="silhouette" fill="#FEF6F0" d="${PEPO_V2_SILHOUETTE_PATH}"/>${parts.faceAndProps}</g>${parts.postMascot ?? ""}`;

  return `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 1536 1536" role="img" aria-label="${label}"><title>${label}</title>${animCss}<rect x="0" y="0" width="1536" height="1536" rx="384" fill="${bgColor}"/><g transform="translate(-46 -30) scale(1.06)">${innerSvg}</g></svg>`;
}

/**
 * Official Kumepo Pepo V2 Coral App Icon (verbatim from user's `icons/coral.svg`, rounded squircle for Web/docs).
 */
export function renderKumepoAppIconSvg(size = 128): string {
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 1536 1536" role="img" aria-label="Kumepo App Icon"><title>Kumepo App Icon</title><rect x="0" y="0" width="1536" height="1536" rx="340" fill="#DD7554"/><g transform="translate(-76 -76) scale(1.1)"><g id="mascot"><path id="silhouette" fill="#FEF6F0" d="${PEPO_V2_SILHOUETTE_PATH}"/>${BASE_CHEEKS}${SLEEP_EYES}${BASE_NOSE}</g></g></svg>`;
}

export {
  KUMEPO_ICON_NAMES,
  renderKumepoIconSvg,
  type KumepoIconName,
  type KumepoIconOptions,
} from "./icons.js";
