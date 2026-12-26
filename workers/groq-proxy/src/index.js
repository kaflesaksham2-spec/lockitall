// LockItAll photo-check proxy.
// Keeps the Groq API key on Cloudflare and accepts only requests with a valid
// Firebase ID token for the LockItAll project.

const ALLOWED_MODELS = new Set([
  "meta-llama/llama-4-scout-17b-16e-instruct",
  "meta-llama/llama-4-maverick-17b-128e-instruct"
]);

const MAX_BODY_BYTES = 6_000_000;
const MAX_REQUESTS_PER_MINUTE = 20;
const hits = new Map();

function json(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" }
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

async function verifyFirebaseToken(request, env) {
  const header = request.headers.get("Authorization") || "";
  if (!header.startsWith("Bearer ")) return null;
  const token = header.slice(7).trim();
  if (!token) return null;

  const res = await fetch(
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

export default {
  async fetch(request, env) {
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

    if (!ALLOWED_MODELS.has(payload.model)) {
      return json({ error: "Unsupported model" }, 400);
    }
    payload.max_tokens = Math.min(Number(payload.max_tokens) || 80, 120);
    payload.temperature = 0;
    delete payload.stream;

    const res = await fetch("https://api.groq.com/openai/v1/chat/completions", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "Authorization": `Bearer ${env.GROQ_API_KEY}`
      },
      body: JSON.stringify(payload)
    });

    return new Response(res.body, {
      status: res.status,
      headers: { "Content-Type": "application/json" }
    });
  }
};
