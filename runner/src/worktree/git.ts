import { execFileSync } from "node:child_process";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";

/**
 * Git Worktree Isolation & Diff Extraction (Section 12.3 & Vibe Kanban research)
 *
 * - Protects user's active working tree and uncommitted changes
 * - Creates an isolated Git worktree + branch (`kumepo/<runId>`) per run
 * - Extracts real unified Git diffs & changed file lists
 * - Clearly warns when running in a non-Git directory (no Git rollback guarantee)
 */

export interface RepoPreflightInfo {
  is_git_repo: boolean;
  branch: string | null;
  commit_sha: string | null;
  has_uncommitted_changes: boolean;
  warnings: string[];
}

function runGit(cwd: string, args: string[]): string {
  return execFileSync("git", args, {
    cwd,
    encoding: "utf8",
    windowsHide: true,
    stdio: ["ignore", "pipe", "pipe"],
  }).trim();
}

export function inspectRepository(repoRoot: string): RepoPreflightInfo {
  const warnings: string[] = [];
  try {
    const isInside = runGit(repoRoot, ["rev-parse", "--is-inside-work-tree"]);
    if (isInside !== "true") {
      return {
        is_git_repo: false,
        branch: null,
        commit_sha: null,
        has_uncommitted_changes: false,
        warnings: ["Directory is not a Git repository; Git worktree rollback protection is unavailable."],
      };
    }
    let commitSha: string | null = null;
    try {
      commitSha = runGit(repoRoot, ["rev-parse", "HEAD"]);
    } catch {
      warnings.push("Git repository has no commits yet.");
    }
    let branch: string | null = null;
    try {
      branch = runGit(repoRoot, ["rev-parse", "--abbrev-ref", "HEAD"]);
    } catch {
      branch = null;
    }
    const status = runGit(repoRoot, ["status", "--porcelain"]);
    const dirty = status.length > 0;
    if (dirty) {
      warnings.push(
        "Main working tree has uncommitted changes; Kumepo Runner will isolate changes in a dedicated Git worktree so your local edits are untouched.",
      );
    }
    return {
      is_git_repo: true,
      branch,
      commit_sha: commitSha,
      has_uncommitted_changes: dirty,
      warnings,
    };
  } catch {
    return {
      is_git_repo: false,
      branch: null,
      commit_sha: null,
      has_uncommitted_changes: false,
      warnings: ["Directory is not a Git repository; Git worktree isolation unavailable."],
    };
  }
}

export interface PreparedWorktree {
  working_dir: string;
  is_worktree: boolean;
  branch_name: string | null;
  base_commit: string | null;
}

export function prepareIsolatedWorktree(repoRoot: string, runId: string): PreparedWorktree {
  const info = inspectRepository(repoRoot);
  if (!info.is_git_repo || !info.commit_sha) {
    return {
      working_dir: repoRoot,
      is_worktree: false,
      branch_name: null,
      base_commit: null,
    };
  }

  const safeRunId = runId.replace(/[^A-Za-z0-9_-]/g, "");
  const branchName = `kumepo/${safeRunId}`;
  const worktreeBase = path.join(os.tmpdir(), "kumepo-worktrees");
  fs.mkdirSync(worktreeBase, { recursive: true });
  const worktreeDir = path.join(worktreeBase, safeRunId);

  if (fs.existsSync(worktreeDir)) {
    fs.rmSync(worktreeDir, { recursive: true, force: true });
  }

  runGit(repoRoot, ["worktree", "add", "-b", branchName, worktreeDir, info.commit_sha]);
  return {
    working_dir: worktreeDir,
    is_worktree: true,
    branch_name: branchName,
    base_commit: info.commit_sha,
  };
}

export function extractUnifiedDiff(workingDir: string): {
  diff_unified: string;
  changed_files: string[];
} {
  try {
    // Stage untracked files with intent-to-add (`git add -N`) inside the isolated worktree so new files show up in `git diff`!
    const untracked = runGit(workingDir, ["ls-files", "--others", "--exclude-standard"])
      .split(/\r?\n/)
      .filter(Boolean);
    if (untracked.length > 0) {
      runGit(workingDir, ["add", "-N", "--", ...untracked]);
    }
    const diff = runGit(workingDir, ["diff", "--no-color"]);
    const files = runGit(workingDir, ["diff", "--name-only"])
      .split(/\r?\n/)
      .filter(Boolean);
    return { diff_unified: diff, changed_files: files };
  } catch {
    return { diff_unified: "", changed_files: [] };
  }
}

export function cleanupWorktree(repoRoot: string, worktreeDir: string): void {
  try {
    runGit(repoRoot, ["worktree", "remove", "--force", worktreeDir]);
  } catch {
    if (fs.existsSync(worktreeDir)) {
      fs.rmSync(worktreeDir, { recursive: true, force: true });
    }
  }
}
