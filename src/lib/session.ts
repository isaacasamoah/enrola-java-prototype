import { stages, type Stage } from "../data/scenario";

export type SessionState = {
  imported: boolean;
  completedStages: number;
  isWaitingForReply: boolean;
};

export type SessionEvent = "imported" | "outboundGenerated" | "leadReplied";

export const initialSession: SessionState = {
  imported: false,
  completedStages: 0,
  isWaitingForReply: false
};

export function transition(state: SessionState, event: SessionEvent): SessionState {
  if (event === "imported" && !state.imported) return { ...initialSession, imported: true };
  if (event === "outboundGenerated" && state.imported && !state.isWaitingForReply && state.completedStages < stages.length) {
    return { ...state, isWaitingForReply: true };
  }
  if (event === "leadReplied" && state.isWaitingForReply) {
    return { ...state, isWaitingForReply: false, completedStages: state.completedStages + 1 };
  }
  return state;
}

export function currentStage(state: SessionState): Stage | undefined {
  return state.isWaitingForReply ? stages[state.completedStages] : stages[state.completedStages - 1];
}

export function canGenerate(state: SessionState) {
  return state.imported && !state.isWaitingForReply && state.completedStages < stages.length;
}
