// LockItAll photo-check proxy.
//
// - Keeps every provider key on Cloudflare. Keys are Worker secrets, never in code.
// - Accepts only requests with a valid Firebase ID token for the LockItAll project.
// - Failover chain: Gemini -> Groq -> Cerebras -> OpenRouter.
//   A provider is skipped when its API key (or model) is not set.
//   Each provider gets 12 seconds, then the next one is tried.
// - Always answers in OpenAI chat.completions shape:
//     { "choices": [ { "message": { "role": "assistant", "content": "..." } } ] }
//   so the Android app does not care which provider answered.

const ALLOWED_MODELS = new Set([
  "meta-llama/llama-4-scout-17b-16e-instruct",
  "meta-llama/llama-4-maverick-17b-128e-instruct"
]);

const PROVIDER_TIMEOUT_MS = 12_000;
// Whole-request budget: stays under the Android app's 35 s read timeout.
const TOTAL_BUDGET_MS = 25_000;
const MAX_BODY_BYTES = 6_000_000;
const MAX_REQUESTS_PER_MINUTE = 20;
const hits = new Map();

// In-memory health stats for this Worker isolate only (reset on redeploy/cold start).
// No tokens, prompts, image data or user ids are stored here.
const health = {
  startedAt: Date.now(),
  requests: 0,
  success: 0,
  failed: 0,
  totalLatencyMs: 0,
  lastProvider: "",
  lastSuccessAt: 0,
  lastErrors: []
};

function recordOutcome(result, latencyMs) {
  health.requests++;
  health.totalLatencyMs += latencyMs;
  if (result.ok) {
    health.success++;
    health.lastProvider = result.provider;
    health.lastSuccessAt = Date.now();
  } else {
    health.failed++;
    health.lastErrors = result.errors.slice(-4);
  }
}

/** Public health summary: no secrets, no user data. */
function healthBody() {
  return {
    ok: true,
    service: "lockitall-photo",
    uptimeSec: Math.floor((Date.now() - health.startedAt) / 1000),
    requests: health.requests,
    success: health.success,
    failed: health.failed,
    lastProvider: health.lastProvider || null,
    lastSuccessAt: health.lastSuccessAt || null,
    avgLatencyMs: health.requests > 0 ? Math.round(health.totalLatencyMs / health.requests) : 0
  };
}

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization"
};

function json(body, status = 200, extra = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json", ...CORS_HEADERS, ...extra }
  });
}

function rateLimited(uid) {
  const now = Date.now();
  const recent = (hits.get(uid) || []).filter((time) => now - time < 60_000);
  if (recent.length >= MAX_REQUESTS_PER_MINUTE) return true;
  recent.push(now);
  hits.set(uid, recent);
  if (hits.size > 5_000) {
    for (const [key, times] of hits) {
      if (now - times[times.length - 1] > 60_000) hits.delete(key);
    }
  }
  return false;
}

async function verifyFirebaseToken(request, env, fetchImpl = fetch) {
  const header = request.headers.get("Authorization") || "";
  if (!header.startsWith("Bearer ")) return null;
  const token = header.slice(7).trim();
  if (!token) return null;

  const res = await fetchImpl(
    "https://oauth2.googleapis.com/tokeninfo?id_token=" + encodeURIComponent(token)
  );
  if (!res.ok) return null;
  const info = await res.json();
  const projectOk =
    info.aud === env.FIREBASE_PROJECT_ID || info.aud === env.FIREBASE_PROJECT_NUMBER;
  const notExpired = Number(info.exp) * 1000 > Date.now();
  if (!projectOk || !notExpired || !info.sub) return null;
  return info.sub;
}

// ---------- Request helpers ----------

/** Pulls the text prompt and the first image data URL out of OpenAI messages. */
export function promptFromPayload(payload) {
  let text = "";
  let imageDataUrl = "";
  const messages = Array.isArray(payload && payload.messages) ? payload.messages : [];
  for (const message of messages) {
    const content = message && message.content;
    if (typeof content === "string") {
      text += (text ? "\n" : "") + content;
    } else if (Array.isArray(content)) {
      for (const part of content) {
        if (!part) continue;
        if (part.type === "text" && typeof part.text === "string") {
          text += (text ? "\n" : "") + part.text;
        } else if (part.type === "image_url" && !imageDataUrl) {
          const url = part.image_url && (part.image_url.url || part.image_url);
          if (typeof url === "string" && url.startsWith("data:")) imageDataUrl = url;
        }
      }
    }
  }
  return { text, imageDataUrl };
}

function splitDataUrl(dataUrl) {
  const match = /^data:([^;,]+);base64,(.*)$/s.exec(dataUrl || "");
  if (!match) return null;
  return { mimeType: match[1], data: match[2] };
}

/** Gemini generateContent request body (image in inline_data, base64 only). */
export function geminiBody(payload) {
  const { text, imageDataUrl } = promptFromPayload(payload);
  const image = splitDataUrl(imageDataUrl);
  if (!image) throw new Error("No image in request");
  const parts = [{ text }];
  parts.push({ inline_data: { mime_type: image.mimeType, data: image.data } });
  const maxTokens = Math.min(Number(payload && payload.max_tokens) || 80, 120);
  return {
    contents: [{ role: "user", parts }],
    generationConfig: { temperature: 0, maxOutputTokens: maxTokens }
  };
}

/** Reads the text out of a Gemini generateContent response. */
export function extractGeminiText(data) {
  const parts =
    data && data.candidates && data.candidates[0] && data.candidates[0].content &&
    data.candidates[0].content.parts;
  if (!Array.isArray(parts)) return "";
  return parts.map((p) => (p && typeof p.text === "string" ? p.text : "")).join("").trim();
}

// ---------- Providers ----------

function openAiPayload(payload, model) {
  return {
    model,
    messages: payload.messages,
    temperature: 0,
    max_tokens: Math.min(Number(payload.max_tokens) || 80, 120)
  };
}

async function postJson(fetchImpl, url, key, body, headers = {}, signal) {
  return fetchImpl(url, {
    method: "POST",
    headers: { "Content-Type": "application/json", ...headers, ...key },
    body: JSON.stringify(body),
    signal
  });
}

async function callGemini(payload, env, fetchImpl, signal) {
  const model = (env.GEMINI_MODEL || "gemini-2.5-flash").trim();
  if (!model) throw new Error("no Gemini model set");
  const url =
    "https://generativelanguage.googleapis.com/v1beta/models/" +
    encodeURIComponent(model) + ":generateContent";
  const res = await postJson(fetchImpl, url, { "x-goog-api-key": env.GEMINI_API_KEY }, geminiBody(payload), {}, signal);
  if (!res.ok) throw new Error("gemini http " + res.status);
  const text = extractGeminiText(await res.json());
  if (!text) throw new Error("gemini empty reply");
  return { choices: [{ message: { role: "assistant", content: text } }] };
}

async function callOpenAiCompatible(url, env, fetchImpl, signal, opts) {
  const model = (env[opts.modelEnv] || "").trim() || opts.defaultModel || "";
  if (!model) throw new Error(opts.id + " no model set");
  const res = await postJson(
    fetchImpl,
    url,
    { Authorization: `Bearer ${env[opts.keyEnv]}` },
    openAiPayload(opts.payload, model),
    opts.headers ? opts.headers(env) : {},
    signal
  );
  if (!res.ok) throw new Error(opts.id + " http " + res.status);
  const data = await res.json();
  const content = data && data.choices && data.choices[0] && data.choices[0].message &&
    data.choices[0].message.content;
  if (!content || typeof content !== "string" || !content.trim()) {
    throw new Error(opts.id + " empty reply");
  }
  return data;
}

/** Provider chain in priority order. Each one is skipped when its key is missing. */
export const PROVIDERS = [
  {
    id: "gemini",
    keyEnv: "GEMINI_API_KEY",
    call: (payload, env, fetchImpl, signal) => callGemini(payload, env, fetchImpl, signal)
  },
  {
    id: "groq",
    keyEnv: "GROQ_API_KEY",
    call: (payload, env, fetchImpl, signal) => {
      const asked = ALLOWED_MODELS.has(payload.model) ? payload.model : "meta-llama/llama-4-scout-17b-16e-instruct";
      return callOpenAiCompatible(
        "https://api.groq.com/openai/v1/chat/completions",
        env,
        fetchImpl,
        signal,
        { id: "groq", keyEnv: "GROQ_API_KEY", modelEnv: "GROQ_MODEL", defaultModel: asked, payload }
      );
    }
  },
  {
    id: "cerebras",
    keyEnv: "CEREBRAS_API_KEY",
    call: (payload, env, fetchImpl, signal) =>
      callOpenAiCompatible(
        "https://api.cerebras.ai/v1/chat/completions",
        env,
        fetchImpl,
        signal,
        { id: "cerebras", keyEnv: "CEREBRAS_API_KEY", modelEnv: "CEREBRAS_MODEL", defaultModel: "qwen-3.8-27b", payload }
      )
  },
  {
    id: "openrouter",
    keyEnv: "OPENROUTER_API_KEY",
    call: (payload, env, fetchImpl, signal) =>
      callOpenAiCompatible(
        "https://openrouter.ai/api/v1/chat/completions",
        env,
        fetchImpl,
        signal,
        {
          id: "openrouter",
          keyEnv: "OPENROUTER_API_KEY",
          modelEnv: "OPENROUTER_MODEL",
          defaultModel: "google/gemma-4-26b-a4b-it:free",
          payload,
          headers: () => ({ "X-Title": "LockItAll photo check" })
        }
      )
  }
];

async function attempt(provider, payload, env, fetchImpl, timeoutMs) {
  const controller = new AbortController();
  let timer = null;
  const timeout = new Promise((_, reject) => {
    timer = setTimeout(() => {
      try { controller.abort(); } catch (_) { /* ignore */ }
      reject(new Error("timeout"));
    }, timeoutMs);
  });
  try {
    return await Promise.race([provider.call(payload, env, fetchImpl, controller.signal), timeout]);
  } finally {
    clearTimeout(timer);
  }
}

/**
 * Tries each provider in order. Returns { ok: true, provider, body } or
 * { ok: false, status, errors } when every provider failed or was skipped.
 */
export async function runFailover(payload, env, fetchImpl = fetch, opts = {}) {
  const timeoutMs = opts.timeoutMs || PROVIDER_TIMEOUT_MS;
  const totalBudgetMs = opts.totalBudgetMs || TOTAL_BUDGET_MS;
  const log = opts.log === false ? () => {} : (opts.log || ((line) => console.log(line)));
  const deadline = Date.now() + totalBudgetMs;
  const errors = [];
  const tried = [];
  for (const provider of PROVIDERS) {
    const key = (env[provider.keyEnv] || "").trim();
    if (!key) {
      errors.push(provider.id + ": key missing");
      continue;
    }
    const remaining = deadline - Date.now();
    if (remaining <= 0) {
      // Whole-request budget is used up: do not start another slow provider.
      errors.push(provider.id + ": total time budget used");
      log(`[photo-proxy] provider=${provider.id} ok=false ms=0 reason=total-budget-used`);
      continue;
    }
    tried.push(provider.id);
    const startedAt = Date.now();
    try {
      const body = await attempt(provider, payload, env, fetchImpl, Math.min(timeoutMs, remaining));
      log(`[photo-proxy] provider=${provider.id} ok=true ms=${Date.now() - startedAt}`);
      return { ok: true, provider: provider.id, body, tried, errors };
    } catch (error) {
      const reason = error && error.message ? error.message : "failed";
      errors.push(provider.id + ": " + reason);
      // One log line per failure reason: provider, latency, reason. Never the key or the prompt.
      log(`[photo-proxy] provider=${provider.id} ok=false ms=${Date.now() - startedAt} reason=${reason}`);
    }
  }
  return { ok: false, status: 502, errors, tried };
}

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }
    // Read-only health page (no auth needed; contains no secrets or user data).
    if (request.method === "GET" && new URL(request.url).pathname === "/health") {
      return json(healthBody(), 200);
    }
    if (request.method !== "POST") {
      return json({ error: "Method not allowed" }, 405);
    }

    const uid = await verifyFirebaseToken(request, env);
    if (!uid) return json({ error: "Sign in required" }, 401);
    if (rateLimited(uid)) return json({ error: "Too many photo checks" }, 429);

    const text = await request.text();
    if (text.length > MAX_BODY_BYTES) {
      return json({ error: "Payload too large" }, 413);
    }

    let payload;
    try {
      payload = JSON.parse(text);
    } catch {
      return json({ error: "Invalid JSON" }, 400);
    }

    if (!payload || !ALLOWED_MODELS.has(payload.model)) {
      return json({ error: "Unsupported model" }, 400);
    }

    const startedAt = Date.now();
    const result = await runFailover(payload, env);
    const ms = Date.now() - startedAt;
    recordOutcome(result, ms);
    const colo = (request.cf && request.cf.colo) || "?";
    if (!result.ok) {
      console.log(`[photo-proxy] request ok=false provider=none ms=${ms} colo=${colo} tried=${result.tried.join(",")}`);
      return json({ error: "Photo check is busy. Try again.", providers: result.errors }, 502);
    }
    console.log(`[photo-proxy] request ok=true provider=${result.provider} ms=${ms} colo=${colo} tried=${result.tried.join(",")}`);
    return json(result.body, 200, { "X-LockItAll-Provider": result.provider });
  }
};

// Small surface for unit tests (not used by the Worker itself).
export const __test = { attempt, callGemini, callOpenAiCompatible, splitDataUrl, openAiPayload, healthBody, health, TOTAL_BUDGET_MS };
