import React from "react";
import { renderPepoSvg, type PepoState, type PepoVariant } from "@kumepo/mascot";

interface PepoAvatarProps {
  state?: PepoState;
  variant?: PepoVariant;
  size?: number;
  darkMode?: boolean;
  reducedMotion?: boolean;
  accessory?: "none" | "scarf" | "glasses" | "beret";
  /**
   * Monochrome line-art mark (uses `currentColor`). Intended for the logo mark
   * and other small, low-emphasis usages inside the "Calm Utility" UI.
   */
  mono?: boolean;
  /** Accessible label. When omitted the illustration is decorative (aria-hidden). */
  title?: string;
  className?: string;
}

/**
 * Pepo is intentionally small in the product UI: logo mark and empty states only
 * (≤ 48px). Larger sizes remain supported for previews but should be rare.
 */
export const PepoAvatar: React.FC<PepoAvatarProps> = ({
  state = "idle",
  variant = "cream",
  size = 40,
  darkMode = false,
  reducedMotion = false,
  accessory = "none",
  mono = false,
  title,
  className,
}) => {
  const svg = renderPepoSvg({
    state,
    variant: mono ? "monochrome" : variant,
    size,
    darkMode,
    // Mono marks never animate — they sit next to text and should stay still.
    reducedMotion: mono ? true : reducedMotion,
    accessory: mono ? "none" : accessory,
    ...(title ? { title } : {}),
  });
  return (
    <span
      className={["pepo-mark", className].filter(Boolean).join(" ")}
      role={title ? "img" : undefined}
      aria-label={title}
      aria-hidden={title ? undefined : true}
      style={{ display: "inline-flex", lineHeight: 0, flexShrink: 0, width: size, height: size }}
      dangerouslySetInnerHTML={{ __html: svg }}
    />
  );
};
