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
  | "OPTED_OUT";

export type NextAction =
  | "PROCESS_NEXT_ACTION"
  | "WAIT_FOR_LEAD_REPLY"
  | "COURSE_CHAT_ACCEPTED"
  | "DO_NOT_SEND";

export type QualityStatus = "PENDING" | "AVAILABLE" | "UNAVAILABLE";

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
  source: "independent-evaluator";
  evaluatorVersion: string;
  score: number;
  summary: string;
  explanation: string;
  signals: Array<{ name: SignalName; score: number }>;
  assessedAt: string;
};

async function request(path: string, init?: RequestInit): Promise<ConversationView> {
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
  return response.json() as Promise<ConversationView>;
}

export const conversationGateway = {
  importMaya() {
    return request("/api/v1/local-demo/scenarios/maya/import", { method: "POST" });
  },
  importRefusedPriceMaya() {
    return request(
      "/api/v1/local-demo/scenarios/maya/refused-price/import",
      { method: "POST" }
    );
  },
  load(conversationId: string) {
    return request(`/api/v1/conversations/${encodeURIComponent(conversationId)}`);
  },
  advanceMayaReply(conversationId: string) {
    return request(
      `/api/v1/local-demo/conversations/${encodeURIComponent(conversationId)}/next-reply`,
      { method: "POST" }
    );
  }
};
