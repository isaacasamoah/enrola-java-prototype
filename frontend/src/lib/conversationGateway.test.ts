import { afterEach, describe, expect, it, vi } from "vitest";
import { conversationGateway, type ConversationView } from "./conversationGateway";

const view = {
  conversationId: "conversation-test",
  status: "AWAITING_REPLY",
  qualityStatus: "AVAILABLE",
  nextAction: "WAIT_FOR_LEAD_REPLY"
} as ConversationView;

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("conversation gateway", () => {
  it("reads the backend-owned generation mode", async () => {
    const configuration = { generationProvider: "codex" };
    const fetch = vi.fn().mockResolvedValue(
      new Response(JSON.stringify(configuration), {
        status: 200,
        headers: { "content-type": "application/json" }
      })
    );
    vi.stubGlobal("fetch", fetch);

    await expect(conversationGateway.configuration()).resolves.toEqual(configuration);
    expect(fetch).toHaveBeenCalledWith(
      "/api/v1/local-demo/configuration",
      expect.any(Object)
    );
  });

  it("imports through the backend-owned local demo boundary", async () => {
    const fetch = vi.fn().mockResolvedValue(
      new Response(JSON.stringify(view), {
        status: 201,
        headers: { "content-type": "application/json" }
      })
    );
    vi.stubGlobal("fetch", fetch);

    await expect(conversationGateway.importMaya()).resolves.toEqual(view);
    expect(fetch).toHaveBeenCalledWith(
      "/api/v1/local-demo/scenarios/maya/import",
      expect.objectContaining({ method: "POST" })
    );
  });

  it("loads and advances only by conversation identifier", async () => {
    const fetch = vi.fn().mockImplementation(() => Promise.resolve(
      new Response(JSON.stringify(view), {
        status: 200,
        headers: { "content-type": "application/json" }
      })
    ));
    vi.stubGlobal("fetch", fetch);

    await conversationGateway.load("conversation/a");
    await conversationGateway.advanceMayaReply("conversation/a");

    expect(fetch.mock.calls[0][0]).toBe("/api/v1/conversations/conversation%2Fa");
    expect(fetch.mock.calls[1][0]).toBe(
      "/api/v1/local-demo/conversations/conversation%2Fa/next-reply"
    );
  });

  it("starts the visible refusal fixture through its local-demo boundary", async () => {
    const fetch = vi.fn().mockResolvedValue(
      new Response(JSON.stringify(view), {
        status: 201,
        headers: { "content-type": "application/json" }
      })
    );
    vi.stubGlobal("fetch", fetch);

    await expect(conversationGateway.importRefusedPriceMaya()).resolves.toEqual(view);
    expect(fetch).toHaveBeenCalledWith(
      "/api/v1/local-demo/scenarios/maya/refused-price/import",
      expect.objectContaining({ method: "POST" })
    );
  });

  it("records Maya before asking Java to process the next action", async () => {
    const fetch = vi.fn().mockImplementation(() => Promise.resolve(
      new Response(JSON.stringify(view), {
        status: 200,
        headers: { "content-type": "application/json" }
      })
    ));
    vi.stubGlobal("fetch", fetch);

    await conversationGateway.recordMayaReply("conversation/a", "Evenings work best");
    await conversationGateway.processNextAction("conversation/a");

    expect(fetch.mock.calls[0][0]).toBe(
      "/api/v1/local-demo/conversations/conversation%2Fa/replies"
    );
    expect(fetch.mock.calls[0][1]).toEqual(expect.objectContaining({
      method: "POST",
      body: JSON.stringify({ text: "Evenings work best" })
    }));
    expect(fetch.mock.calls[1][0]).toBe(
      "/api/v1/local-demo/conversations/conversation%2Fa/next-action"
    );
  });

  it("surfaces the backend error without inventing progress", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ error: "conversation is terminal" }), {
        status: 409,
        headers: { "content-type": "application/json" }
      })
    ));

    await expect(conversationGateway.advanceMayaReply("conversation-test"))
      .rejects.toThrow("conversation is terminal");
  });
});
