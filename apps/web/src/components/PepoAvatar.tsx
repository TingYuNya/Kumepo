import React from "react";
import { renderPepoSvg, type PepoState, type PepoVariant } from "@kumepo/mascot";

interface PepoAvatarProps {
  state?: PepoState;
  variant?: PepoVariant;
  size?: number;
  darkMode?: boolean;
  reducedMotion?: boolean;
  accessory?: "none" | "scarf" | "glasses" | "beret";
}

export const PepoAvatar: React.FC<PepoAvatarProps> = ({
  state = "idle",
  variant = "cream",
  size = 72,
  darkMode = false,
  reducedMotion = false,
  accessory = "none",
}) => {
  const svg = renderPepoSvg({ state, variant, size, darkMode, reducedMotion, accessory });
  return (
    <span
      style={{ display: "inline-flex", lineHeight: 0, flexShrink: 0 }}
      dangerouslySetInnerHTML={{ __html: svg }}
    />
  );
};
