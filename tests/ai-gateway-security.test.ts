import crypto from "node:crypto";
import { describe, expect, it } from "vitest";
import {
  AiGatewayError,
  analyzeBugReportToDrafts,
  buildCredentialAad,
  decryptProviderSecret,
  encryptProviderSecret,
  maskApiKey,
  organizeInspirationToDrafts,
  validateCloudGatewayUrl,
} from "@kumepo/ai-gateway";

describe("Cloud AI Gateway Security, AEAD Crypto & SSRF Defense (AI-01, AI-02, SEC-01)", () => {
  const masterKeyB64 = crypto.randomBytes(32).toString("base64");

  it("encrypts provider API keys with AES-256-GCM + AAD and rejects cross-workspace AAD tampering", async () => {
    const rawKey = "sk-live-kumepo-secret-test-987654321";
    const encrypted = await encryptProviderSecret({
      plaintextKey: rawKey,
      masterKeyB64,
      keyVersion: "v1",
      instanceId: "https://kumepo.example.workers.dev",
      workspaceId: "ws_alice",
      providerId: "prv_1",
    });

    expect(encrypted.ciphertext_b64).not.toContain(rawKey);
    expect(encrypted.key_hint).toBe(maskApiKey(rawKey));
    expect(encrypted.key_hint).toBe("sk-••••4321");

    const decrypted = await decryptProviderSecret({
      encrypted,
      masterKeyB64,
      expectedAad: buildCredentialAad({
        instanceId: "https://kumepo.example.workers.dev",
        workspaceId: "ws_alice",
        providerId: "prv_1",
        keyVersion: "v1",
      }),
    });
    expect(decrypted).toBe(rawKey);

    // Cross-workspace AAD tampering MUST throw!
    await expect(
      decryptProviderSecret({
        encrypted,
        masterKeyB64,
        expectedAad: buildCredentialAad({
          instanceId: "https://kumepo.example.workers.dev",
          workspaceId: "ws_mallory",
          providerId: "prv_1",
          keyVersion: "v1",
        }),
      }),
    ).rejects.toThrow("AAD mismatch");
  });

  it("blocks SSRF private/loopback/metadata IPs, HTTP, userinfo, non-443 ports, and unallowlisted hosts", () => {
    const blocked = [
      "http://api.openai.com/v1",
      "https://localhost/v1",
      "https://127.0.0.1/v1",
      "https://169.254.169.254/latest/meta-data",
      "https://10.0.0.5/v1",
      "https://192.168.1.10/v1",
      "https://172.16.0.9/v1",
      "https://[::1]/v1",
      "https://user:pass@api.openai.com/v1",
      "https://api.openai.com:8443/v1",
      "https://evil-unapproved-relay.example.com/v1",
    ];
    for (const url of blocked) {
      const check = validateCloudGatewayUrl(url);
      expect(check.ok, `Expected SSRF guard to block ${url}`).toBe(false);
    }

    expect(validateCloudGatewayUrl("https://api.openai.com/v1").ok).toBe(true);
    expect(validateCloudGatewayUrl("https://api.anthropic.com/v1").ok).toBe(true);
    expect(
      validateCloudGatewayUrl("https://custom.relay.example/v1", {
        extraAllowedHosts: new Set(["custom.relay.example"]),
      }).ok,
    ).toBe(true);
  });

  it("rejects image bug analysis explicitly when provider lacks vision capability instead of faking it", async () => {
    await expect(
      analyzeBugReportToDrafts({
        provider: {
          id: "prv_text_only",
          protocol: "mock_test",
          base_url: "https://mock.kumepo.invalid",
          api_key: "",
          model: "text-only-model",
          timeout_ms: 5000,
          max_output_tokens: 1024,
          temperature: null,
          capabilities: {
            streaming: true,
            vision: false,
            structured_json: true,
            asr: false,
            tools: false,
            reasoning_effort: false,
          },
        },
        bugId: "bug_1",
        userReport: "Button overlaps input box on unfold",
        images: [{ attachment_id: "att_1", mime_type: "image/png", base64_data: "iVBORw0KGgo=" }],
      }),
    ).rejects.toThrow(AiGatewayError);
  });

  it("validates structured Inspiration -> Todo and Multimodal Bug -> Verification-First Todo outputs", async () => {
    const org = await organizeInspirationToDrafts({
      provider: {
        id: "prv_mock",
        protocol: "mock_test",
        base_url: "https://mock.kumepo.invalid",
        api_key: "",
        model: "mock-v1",
        timeout_ms: 5000,
        max_output_tokens: 1024,
        temperature: null,
        capabilities: { streaming: false, vision: true, structured_json: true, asr: false, tools: false, reasoning_effort: false },
      },
      sourceItemId: "itm_1",
      text: "增加模型延迟监控功能",
      capturedAtIso: "2026-12-07T08:00:00.000Z",
      timezone: "Asia/Shanghai",
      authorizedProjects: [{ id: "prj_1", name: "Kumepo" }],
    });
    expect(org.usage.is_mock).toBe(true);
    expect(org.output.suggestions[0]!.project_id).toBe("prj_1");

    const bugRes = await analyzeBugReportToDrafts({
      provider: {
        id: "prv_mock",
        protocol: "mock_test",
        base_url: "https://mock.kumepo.invalid",
        api_key: "",
        model: "mock-vision-v1",
        timeout_ms: 5000,
        max_output_tokens: 1024,
        temperature: null,
        capabilities: { streaming: false, vision: true, structured_json: true, asr: false, tools: false, reasoning_effort: false },
      },
      bugId: "bug_fold",
      userReport: "折叠屏展开以后按钮挡住输入框",
      images: [{ attachment_id: "att_shot1", mime_type: "image/png", base64_data: "iVBORw0KGgo=" }],
    });
    expect(bugRes.output.reproduction.status).toBe("unverified");
    expect(bugRes.output.todo_drafts[0]!.kind).toBe("verification");
    expect(bugRes.output.todo_drafts.some((d) => d.kind === "fix_candidate")).toBe(true);
  });
});
