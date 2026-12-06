import { spawnSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";

/**
 * Kumepo Runner Local Security Boundary (Section 12.3 & Section 18)
 *
 * - Realpath containment: blocks .., symlinks, and Windows NTFS junctions escaping project root
 * - Environment variable scrubbing: never leaks host secrets unintentionally
 * - Tool risk classifier: enforces human approval for high/critical actions
 * - Real OS process-tree termination on cancel
 */

export function assertPathWithinAllowedRoot(allowedRoot: string, candidatePath: string): string {
  const realRoot = fs.realpathSync(allowedRoot);
  const resolvedCandidate = path.isAbsolute(candidatePath)
    ? path.resolve(candidatePath)
    : path.resolve(realRoot, candidatePath);

  // If the target file already exists, resolve its realpath (follows symlinks & NTFS junctions).
  // If it does not exist yet (e.g., new file write), resolve the nearest existing ancestor directory.
  let targetToCheck = resolvedCandidate;
  let suffix = "";
  while (!fs.existsSync(targetToCheck)) {
    const parent = path.dirname(targetToCheck);
    if (parent === targetToCheck) break;
    suffix = path.join(path.basename(targetToCheck), suffix);
    targetToCheck = parent;
  }

  const realExisting = fs.existsSync(targetToCheck)
    ? fs.realpathSync(targetToCheck)
    : path.resolve(targetToCheck);
  const canonicalTarget = suffix ? path.join(realExisting, suffix) : realExisting;

  const normalizedRoot = process.platform === "win32" ? realRoot.toLowerCase() : realRoot;
  const normalizedTarget = process.platform === "win32" ? canonicalTarget.toLowerCase() : canonicalTarget;

  const isSame = normalizedTarget === normalizedRoot;
  const isInside = normalizedTarget.startsWith(normalizedRoot + path.sep);

  if (!isSame && !isInside) {
    throw new Error(
      `PATH_TRAVERSAL_BLOCKED: Path '${candidatePath}' resolves outside authorized project root '${realRoot}'`,
    );
  }

  return canonicalTarget;
}

const SENSITIVE_ENV_PATTERNS = [
  /^KUMEPO_MASTER_KEY/i,
  /^KUMEPO_SESSION_SECRET/i,
  /^KUMEPO_BOOTSTRAP_TOKEN/i,
  /^AWS_SECRET_ACCESS_KEY$/i,
  /^AWS_SESSION_TOKEN$/i,
  /^CLOUDFLARE_API_TOKEN$/i,
  /^SSH_AUTH_SOCK$/i,
  /^NPM_TOKEN$/i,
];

export function buildSafeChildEnv(extraEnv: Record<string, string> = {}): NodeJS.ProcessEnv {
  const safe: NodeJS.ProcessEnv = {};
  for (const [k, v] of Object.entries(process.env)) {
    if (v === undefined) continue;
    if (SENSITIVE_ENV_PATTERNS.some((re) => re.test(k))) continue;
    safe[k] = v;
  }
  return { ...safe, ...extraEnv };
}

export type RiskLevel = "low" | "medium" | "high" | "critical";

export function classifyToolRisk(toolName: string, commandOrScope: string): {
  risk_level: RiskLevel;
  requires_approval: boolean;
  reason: string;
} {
  const lowerTool = toolName.toLowerCase();
  const lowerCmd = commandOrScope.toLowerCase();

  if (
    /\b(rm\s+-rf|del\s+\/s|format\s+|mkfs|dd\s+if=|git\s+push\s+--force|wrangler\s+deploy|kubectl\s+apply|terraform\s+apply|drop\s+table)\b/.test(
      lowerCmd,
    ) ||
    /(\.env|id_rsa|id_ed25519|\.ssh|credentials|secrets)/.test(lowerCmd)
  ) {
    return {
      risk_level: "critical",
      requires_approval: true,
      reason: "Destructive, deployment, or secret-access operation requires explicit human approval.",
    };
  }

  if (
    /\b(git\s+push|npm\s+publish|curl\s+|wget\s+|invoke-webrequest|chmod\s+|chown\s+)\b/.test(lowerCmd) ||
    lowerTool.includes("terminal") ||
    lowerTool.includes("bash") ||
    lowerTool.includes("shell") ||
    lowerTool.includes("exec")
  ) {
    return {
      risk_level: "high",
      requires_approval: true,
      reason: "Shell execution or external network/repository write requires approval.",
    };
  }

  if (lowerTool.includes("write") || lowerTool.includes("edit") || lowerTool.includes("delete")) {
    return {
      risk_level: "medium",
      requires_approval: true,
      reason: "File modification inside project worktree.",
    };
  }

  return {
    risk_level: "low",
    requires_approval: false,
    reason: "Read-only inspection inside authorized project root.",
  };
}

export function terminateProcessTree(pid: number): { terminated: boolean; method: string; detail: string } {
  if (!Number.isInteger(pid) || pid <= 0) {
    return { terminated: false, method: "none", detail: "Invalid PID" };
  }
  if (process.platform === "win32") {
    const res = spawnSync("taskkill", ["/PID", String(pid), "/T", "/F"], {
      encoding: "utf8",
      windowsHide: true,
    });
    return {
      terminated: res.status === 0 || (res.stderr ?? "").includes("not found"),
      method: "taskkill /T /F",
      detail: (res.stdout || res.stderr || "").trim(),
    };
  }
  try {
    process.kill(-pid, "SIGTERM");
    return { terminated: true, method: "SIGTERM process-group", detail: `Sent SIGTERM to -${pid}` };
  } catch {
    try {
      process.kill(pid, "SIGKILL");
      return { terminated: true, method: "SIGKILL pid", detail: `Sent SIGKILL to ${pid}` };
    } catch (err) {
      return {
        terminated: false,
        method: "kill",
        detail: err instanceof Error ? err.message : "Failed to signal process",
      };
    }
  }
}
