import { api } from './apiClient'

export interface AssistantTurn {
  role: 'user' | 'assistant'
  content: string
}

export interface AssistantReply {
  title: string
  answer: string
  highlights: { label: string; detail: string }[]
  suggestions: string[]
  assumptions: string[]
  generatedAt: string
}

export interface AssistantQuestion {
  question: string
  currency: string
  goalId?: string
  budgetId?: string
  history: AssistantTurn[]
}

export function askAssistant(question: AssistantQuestion): Promise<AssistantReply> {
  return api.post<AssistantReply>('/api/assistant/ask', question)
}
