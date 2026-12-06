# Kumepo Troubleshooting Guide

## 1. Cloudflare Free Plan & `workers.dev` Connectivity
- **Symptom**: Mobile or Runner cannot reach `*.workers.dev` on certain regional networks.
- **Fix**: Attach a custom domain in Cloudflare Workers Routes (free on Cloudflare DNS) and update your Backend URL in Kumepo Settings.
- **Symptom**: Free-tier daily quota reached (`429` or Cloudflare dashboard alert).
- **Behavior**: Kumepo preserves all local tasks and pending outbox edits offline and NEVER auto-upgrades to paid plans. Retry after the daily UTC reset or optimize batch sizes.

## 2. Runner & Agent Execution
- **Symptom**: Task remains `queued` indefinitely.
- **Check**: Run `npm run runner -- doctor` on your workstation. Verify the computer is awake, `kumepo start` is running, and the target project directory is added via `kumepo projects list`.
- **Symptom**: `403 RUNNER_PROJECT_NOT_AUTHORIZED`.
- **Fix**: Cloud admins cannot grant arbitrary filesystem access; explicitly authorize the local directory on the Runner machine with `kumepo projects add --project-id <ID> --path <LOCAL_DIR>`.
- **Symptom**: Run marked `recovery_required` after crash or reboot.
- **Why**: Kumepo refuses to blindly re-run side-effectful code changes. Inspect local logs in `~/.kumepo/runner.sqlite` and any lingering Git worktree before retrying.

## 3. Cloud AI Gateway & Multimodal Bug Analysis
- **Symptom**: `SSRF_BLOCKED` when saving a custom AI Base URL.
- **Fix**: Cloud Gateway requires HTTPS and admin-approved hosts (`KUMEPO_ALLOWED_AI_HOSTS`). For `localhost` / LAN models (Ollama, LM Studio), select **Runner Only** mode instead.
- **Symptom**: `UNSUPPORTED_CAPABILITY` on screenshot bug analysis.
- **Fix**: The selected provider/model does not declare vision support. Switch to a vision-capable provider or dispatch to a vision-enabled Runner.

## 4. Android Offline ASR & Predictive Back
- **Symptom**: Whisper model fails SHA-256 check.
- **Fix**: Delete the partial file in Settings -> ASR Models and re-download over Wi-Fi; your original WAV audio remains safely preserved.
