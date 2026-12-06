import { describe, expect, it } from "vitest";
import {
  contrastRatio,
  DARK_PALETTE,
  KUMEPO_BRAND,
  LIGHT_PALETTE,
} from "@kumepo/design-system";
import {
  parseIntentDeepLink,
  requiresDeviceUnlockAndConfirm,
  serializeIntentDeepLink,
} from "@kumepo/intent-protocol";
import {
  KUMEPO_ICON_NAMES,
  PEPO_STATE_LABELS,
  renderKumepoAppIconSvg,
  renderKumepoIconSvg,
  renderPepoSvg,
  type PepoState,
} from "@kumepo/mascot";

describe("Kumepo Brand, Design System WCAG Contrast & Pepo Mascot (UI-01)", () => {
  it("uses Kumepo confirmed brand identity and marks public identifiers as candidates", () => {
    expect(KUMEPO_BRAND.appName).toBe("Kumepo");
    expect(KUMEPO_BRAND.wordmark).toBe("kumepo.");
    expect(KUMEPO_BRAND.mascotName).toBe("Pepo");
    expect(KUMEPO_BRAND.candidateIdentifiers.status).toBe("candidate-unverified-for-public-release");
  });

  it("satisfies WCAG AA (>= 4.5:1) contrast for primary/secondary text & strong brand controls in Light & Dark modes", () => {
    expect(contrastRatio(LIGHT_PALETTE.textPrimary, LIGHT_PALETTE.bgBase)).toBeGreaterThanOrEqual(7);
    expect(contrastRatio(LIGHT_PALETTE.textSecondary, LIGHT_PALETTE.bgBase)).toBeGreaterThanOrEqual(4.5);
    expect(contrastRatio(LIGHT_PALETTE.brandStrong, LIGHT_PALETTE.bgBase)).toBeGreaterThanOrEqual(4.5);
    expect(contrastRatio(LIGHT_PALETTE.brandOnStrong, LIGHT_PALETTE.brandStrong)).toBeGreaterThanOrEqual(4.5);

    expect(contrastRatio(DARK_PALETTE.textPrimary, DARK_PALETTE.bgBase)).toBeGreaterThanOrEqual(7);
    expect(contrastRatio(DARK_PALETTE.textSecondary, DARK_PALETTE.bgBase)).toBeGreaterThanOrEqual(4.5);
    expect(contrastRatio(DARK_PALETTE.brandStrong, DARK_PALETTE.bgBase)).toBeGreaterThanOrEqual(4.5);
  });

  it("renders valid original SVG for all 8 Pepo operational states and honors reducedMotion", () => {
    const states = Object.keys(PEPO_STATE_LABELS) as PepoState[];
    expect(states).toHaveLength(8);
    for (const st of states) {
      const svg = renderPepoSvg({ state: st, reducedMotion: false });
      expect(svg).toContain("<svg");
      expect(svg).toContain("</svg>");
      const reduced = renderPepoSvg({ state: st, reducedMotion: true });
      expect(reduced).not.toContain("pepo-animated");
      expect(reduced).not.toContain("pepo-pulse");
    }
    expect(renderKumepoAppIconSvg()).toContain("Kumepo App Icon");
    expect(KUMEPO_ICON_NAMES).toHaveLength(7);
    for (const icon of KUMEPO_ICON_NAMES) {
      const activeSvg = renderKumepoIconSvg(icon, { active: true, darkMode: false });
      const darkSvg = renderKumepoIconSvg(icon, { active: true, darkMode: true });
      expect(activeSvg).toContain("<svg");
      expect(activeSvg).toContain("</svg>");
      expect(darkSvg).toContain("<svg");
    }
  });

  it("round-trips Intent Gateway deep links and enforces unlock confirmation for sensitive actions", () => {
    const uri = serializeIntentDeepLink({
      intent: "dispatch_agent",
      source: "siri",
      project_name_or_id: "Kumepo",
      text: "Fix foldable insets",
      auto_start_recording: false,
    });
    const parsed = parseIntentDeepLink(uri);
    expect(parsed?.intent).toBe("dispatch_agent");
    expect(parsed?.project_name_or_id).toBe("Kumepo");
    expect(requiresDeviceUnlockAndConfirm("dispatch_agent")).toBe(true);
    expect(requiresDeviceUnlockAndConfirm("approve_task")).toBe(true);
    expect(requiresDeviceUnlockAndConfirm("capture_idea")).toBe(false);
  });
});
