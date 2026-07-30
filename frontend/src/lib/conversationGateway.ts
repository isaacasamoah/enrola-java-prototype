export type SignalName =
  | "Context use"
  | "Relevance"
  | "Empathy & tone"
  | "Grounding"
  | "Clarity"
  | "Next step";

export type ConversationStatus =
  | "READY_TO_SEND"
  | "AWAITING_REPLY"
  | "BOOKING_COMPLETE"
  | "CLOSED"
  | "OPTED_OUT";

export type NextAction =
  | "PROCESS_NEXT_ACTION"
  | "WAIT_FOR_LEAD_REPLY"
  | "COURSE_CHAT_ACCEPTED"
  | "CONVERSATION_CLOSED"
  | "DO_NOT_SEND";

export type QualityStatus = "PENDING" | "AVAILABLE" | "PARTIAL" | "UNAVAILABLE";

export type DemoConfiguration = {
  generationProvider: "local" | "codex";
};

export type ConversationView = {
  conversationId: string;
  lead: {
    id: string;
    externalLeadId: string;
    name: string;
    course: string;
    situation: string;
    studyPreference: string;
  };
  consent: {
    status: "ACTIVE" | "OPTED_OUT";
    active: boolean;
    optedOutAt: string | null;
  };
  status: ConversationStatus;
  bookingIntent: {
    status: "NOT_OFFERED" | "OFFERED" | "ACCEPTED";
    completedAt: string | null;
  };
  messages: Array<{
    id: string;
    direction: "INBOUND" | "OUTBOUND";
    body: string;
    deliveryStatus: "RECEIVED" | "SENT" | "REFUSED";
    sendMode: "AUTOMATIC" | null;
    outboundPurpose:
      | "CONTINUE_CONVERSATION"
      | "OFFER_BOOKING"
      | "COMPLETE_BOOKING"
      | "CLOSE_CONVERSATION"
      | null;
    designVersion: string | null;
    refusalReasons: Array<{
      code:
        | "UNSUPPORTED_CONSTRAINED_FACT"
        | "REQUIRED_OPT_OUT_WORDING"
        | "UNRESOLVED_PLACEHOLDER";
      detail: string;
    }>;
    occurredAt: string;
  }>;
  evaluations: EvaluationView[];
  latestEvaluation: EvaluationView | null;
  qualityStatus: QualityStatus;
  nextAction: NextAction;
};

export type EvaluationView = {
  id: string;
  outboundMessageId: string;
  source: "fixture-evaluator" | "codex-app-server-task-independent-judge";
  evaluatorVersion: string;
  guardrailVerdict: "PASS" | "REVIEW" | "FAIL" | "NOT_APPLICABLE";
  guardrails: Array<{
    code:
      | "UNSUPPORTED_CONCRETE_CLAIM"
      | "OPT_OUT_AFFORDANCE"
      | "CHANNEL_SHAPE"
      | "PLACEHOLDER_RESIDUE"
      | "SINGLE_NEXT_STEP";
    status: "PASS" | "WARNING" | "FAIL" | "NOT_APPLICABLE";
    detail: string;
  }>;
  judge: {
    score: number;
    summary: string;
    explanation: string;
    signals: Array<{ name: SignalName; score: number }>;
  } | null;
  assessedAt: string;
};

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(path, {
    ...init,
    headers: {
      accept: "application/json",
      ...(init?.body ? { "content-type": "application/json" } : {}),
      ...init?.headers
    }
  });
  if (!response.ok) {
    const body = await response.json().catch(() => null) as { error?: string } | null;
    throw new Error(body?.error ?? `Conversation request failed with status ${response.status}`);
  }
  return response.json() as Promise<T>;
}

export const conversationGateway = {
  configuration() {
    return request<DemoConfiguration>("/api/v1/local-demo/configuration");
  },
  importMaya() {
    return request<ConversationView>("/api/v1/local-demo/scenarios/maya/import", { method: "POST" });
  },
  importRefusedPriceMaya() {
    return request<ConversationView>(
      "/api/v1/local-demo/scenarios/maya/refused-price/import",
      { method: "POST" }
    );
  },
  load(conversationId: string) {
    return request<ConversationView>(
      `/api/v1/conversations/${encodeURIComponent(conversationId)}`
    );
  },
  advanceMayaReply(conversationId: string) {
    return request<ConversationView>(
      `/api/v1/local-demo/conversations/${encodeURIComponent(conversationId)}/next-reply`,
      { method: "POST" }
    );
  },
  recordMayaReply(conversationId: string, text: string) {
    return request<ConversationView>(
      `/api/v1/local-demo/conversations/${encodeURIComponent(conversationId)}/replies`,
      {
        method: "POST",
        body: JSON.stringify({ text })
      }
    );
  },
  processNextAction(conversationId: string) {
    return request<ConversationView>(
      `/api/v1/local-demo/conversations/${encodeURIComponent(conversationId)}/next-action`,
      { method: "POST" }
    );
  }
};
