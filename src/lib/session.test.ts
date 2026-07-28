import { describe, expect, it } from "vitest";
import { canGenerate, initialSession, transition } from "./session";

describe("conversation session", () => {
  it("requires a lead import and advances in send/reply pairs", () => {
    expect(canGenerate(initialSession)).toBe(false);
    const imported = transition(initialSession, "imported");
    expect(canGenerate(imported)).toBe(true);
    const sent = transition(imported, "outboundGenerated");
    expect(sent.isWaitingForReply).toBe(true);
    expect(canGenerate(sent)).toBe(false);
    const replied = transition(sent, "leadReplied");
    expect(replied.completedStages).toBe(1);
    expect(canGenerate(replied)).toBe(true);
  });

  it("does not create progress from invalid events", () => {
    expect(transition(initialSession, "outboundGenerated")).toEqual(initialSession);
    expect(transition(initialSession, "leadReplied")).toEqual(initialSession);
  });
});
