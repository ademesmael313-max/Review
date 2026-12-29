import type { AiClient, AiGenerateRequest, AiGenerateResponse } from './types';

export class AiTimeoutError extends Error {
  constructor(message = 'The AI provider timed out.') {
    super(message);
    this.name = 'AiTimeoutError';
  }
}

export interface AiClientConfig {
  provider: 'openai' | 'gemini';
  model: string;
  apiKey: string;
  baseUrl?: string;
  jsonMode?: boolean;
}

async function postJson(url: string, init: RequestInit, timeoutMs: number): Promise<unknown> {
  let response: Response;
  try {
    response = await fetch(url, {
      ...init,
      signal: AbortSignal.timeout(timeoutMs),
    });
  } catch (error) {
    if (error instanceof Error && (error.name === 'TimeoutError' || error.name === 'AbortError')) {
      throw new AiTimeoutError();
    }
    throw error;
  }

  if (!response.ok) {
    const body = await response.text().catch(() => '');
    throw new Error(`AI provider returned ${response.status}: ${body.slice(0, 500)}`);
  }
  return (await response.json()) as unknown;
}

export function createOpenAiClient(config: AiClientConfig): AiClient {
  const baseUrl = (config.baseUrl ?? 'https://api.openai.com/v1').replace(/\/$/, '');
  return {
    async generate(request: AiGenerateRequest): Promise<AiGenerateResponse> {
      const body: Record<string, unknown> = {
        model: request.model,
        messages: [
          { role: 'system', content: request.system },
          { role: 'user', content: request.user },
        ],
        temperature: 0.7,
        max_tokens: 900,
      };
      if (config.jsonMode !== false) {
        body.response_format = { type: 'json_object' };
      }
      const payload = (await postJson(
        `${baseUrl}/chat/completions`,
        {
          method: 'POST',
          headers: {
            'content-type': 'application/json',
            authorization: `Bearer ${config.apiKey}`,
          },
          body: JSON.stringify(body),
        },
        request.timeoutMs,
      )) as {
        choices?: Array<{ message?: { content?: string } }>;
        model?: string;
      };
      const text = payload.choices?.[0]?.message?.content;
      if (!text) throw new Error('AI provider returned an empty response.');
      return { text, model: payload.model ?? request.model };
    },
  };
}

export function createGeminiClient(config: AiClientConfig): AiClient {
  return {
    async generate(request: AiGenerateRequest): Promise<AiGenerateResponse> {
      const baseUrl = config.baseUrl ?? 'https://generativelanguage.googleapis.com/v1beta';
      const payload = (await postJson(
        `${baseUrl}/models/${encodeURIComponent(request.model)}:generateContent?key=${encodeURIComponent(config.apiKey)}`,
        {
          method: 'POST',
          headers: { 'content-type': 'application/json' },
          body: JSON.stringify({
            systemInstruction: { parts: [{ text: request.system }] },
            contents: [{ role: 'user', parts: [{ text: request.user }] }],
            generationConfig: {
              temperature: 0.7,
              maxOutputTokens: 1200,
              responseMimeType: 'application/json',
            },
          }),
        },
        request.timeoutMs,
      )) as {
        candidates?: Array<{ content?: { parts?: Array<{ text?: string }> } }>;
        modelVersion?: string;
      };
      const text = payload.candidates?.[0]?.content?.parts?.map((part) => part.text ?? '').join('');
      if (!text) throw new Error('AI provider returned an empty response.');
      return { text, model: payload.modelVersion ?? request.model };
    },
  };
}

export function createAiClientFromEnv(): AiClient {
  const provider = (process.env.AI_PROVIDER ?? 'openai').toLowerCase();
  const model = process.env.AI_MODEL ?? 'gpt-4o-mini';
  const apiKey =
    process.env.AI_API_KEY ??
    process.env.OPENAI_API_KEY ??
    process.env.GEMINI_API_KEY ??
    '';
  if (!apiKey) {
    throw new Error('AI_API_KEY is not configured.');
  }
  const config: AiClientConfig = {
    provider: provider === 'gemini' ? 'gemini' : 'openai',
    model,
    apiKey,
    baseUrl: process.env.AI_BASE_URL,
    jsonMode: process.env.AI_JSON_MODE !== 'false',
  };
  return config.provider === 'gemini' ? createGeminiClient(config) : createOpenAiClient(config);
}
