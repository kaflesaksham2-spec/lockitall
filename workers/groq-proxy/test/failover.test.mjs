// Unit tests for the LockItAll photo-check proxy failover.
// Run: node --test workers/groq-proxy/test/failover.test.mjs
import test from "node:test";
import assert from "node:assert/strict";
import worker, { runFailover, geminiBody, extractGeminiText, promptFromPayload, __test } from "../src/index.js";

const PAYLOAD = {
  model: "meta-llama/llama-4-scout-17b-16e-instruct",
  max_tokens: 120,
  messages: [
    {
      role: "user",
      content: [
        { type: "image_url", image_url: { url: "data:image/jpeg;base64,AAAA", detail: "high" } },
        { type: "text", text: "Reply PASS or FAIL." }
      ]
    }
  ]
};

const OPENAI_OK = (text) => ({
  ok: true,
  status: 200,
  json: async () => ({ choices: [{ message: { role: "assistant", content: text } }] })
});

const GEMINI_OK = (text) => ({
  ok: true,
  status: 200,
  json: async () => ({ candidates: [{ content: { parts: [{ text }] } }] })
});

const HTTP_FAIL = (status) => ({ ok: false, status, json: async () => ({}) });

test("prompt parsing pulls text and image", () => {
  const out = promptFromPayload(PAYLOAD);
  assert.equal(out.text, "Reply PASS or FAIL.");
  assert.match(out.imageDataUrl, /^data:image\/jpeg;base64,/);
});

test("gemini body strips the data URL prefix and sets temperature 0", () => {
  const body = geminiBody(PAYLOAD);
  assert.equal(body.generationConfig.temperature, 0);
  assert.equal(body.contents[0].parts[1].inline_data.mime_type, "image/jpeg");
  assert.equal(body.contents[0].parts[1].inline_data.data, "AAAA");
});

test("extractGeminiText joins parts and tolerates empty replies", () => {
  assert.equal(extractGeminiText({ candidates: [{ content: { parts: [{ text: "PASS" }, { text: " ok" }] } }] }), "PASS ok");
  assert.equal(extractGeminiText({}), "");
});

test("gemini answers first when its key is present", async () => {
  const calls = [];
  const fetchMock = async (url) => {
    calls.push(url);
    return GEMINI_OK("PASS\nGrass is visible.");
  };
  const out = await runFailover(PAYLOAD, { GEMINI_API_KEY: "k", GROQ_API_KEY: "g" }, fetchMock);
  assert.equal(out.ok, true);
  assert.equal(out.provider, "gemini");
  assert.equal(out.body.choices[0].message.content, "PASS\nGrass is visible.");
  assert.equal(calls.length, 1);
  assert.match(calls[0], /generativelanguage\.googleapis\.com/);
});

test("missing keys are skipped and groq answers", async () => {
  const fetchMock = async (url) => {
    assert.match(url, /api\.groq\.com/);
    return OPENAI_OK("FAIL\nNo bed in photo.");
  };
  const out = await runFailover(PAYLOAD, { GROQ_API_KEY: "g" }, fetchMock);
  assert.equal(out.ok, true);
  assert.equal(out.provider, "groq");
  assert.deepEqual(out.tried, ["groq"]);
  assert.equal(out.body.choices[0].message.content, "FAIL\nNo bed in photo.");
});

test("a failing or slow provider falls through to the next one", async () => {
  const fetchMock = async (url) => {
    if (url.includes("googleapis.com")) return HTTP_FAIL(503);
    if (url.includes("groq.com")) return new Promise(() => {}); // hangs until timeout
    if (url.includes("cerebras.ai")) return OPENAI_OK("PASS\nCerebras answer.");
    return HTTP_FAIL(500);
  };
  const out = await runFailover(
    PAYLOAD,
    { GEMINI_API_KEY: "k", GROQ_API_KEY: "g", CEREBRAS_API_KEY: "c" },
    fetchMock,
    { timeoutMs: 40 }
  );
  assert.equal(out.ok, true);
  assert.equal(out.provider, "cerebras");
  assert.deepEqual(out.tried, ["gemini", "groq", "cerebras"]);
  assert.match(out.errors.join(" "), /gemini: gemini http 503/);
  assert.match(out.errors.join(" "), /groq: timeout/);
});

test("openrouter answers when it is the only key and the rest fail", async () => {
  const fetchMock = async (url) => {
    if (url.includes("openrouter.ai")) return OPENAI_OK("PASS\nOpenRouter answer.");
    return HTTP_FAIL(429);
  };
  const out = await runFailover(
    PAYLOAD,
    { GROQ_API_KEY: "g", OPENROUTER_API_KEY: "o" },
    fetchMock
  );
  assert.equal(out.ok, true);
  assert.equal(out.provider, "openrouter");
});

test("empty reply counts as a provider failure", async () => {
  const fetchMock = async (url) => {
    if (url.includes("groq.com")) return OPENAI_OK("   ");
    return OPENAI_OK("PASS\nSecond provider.");
  };
  const out = await runFailover(
    PAYLOAD,
    { GROQ_API_KEY: "g", OPENROUTER_API_KEY: "o" },
    fetchMock
  );
  assert.equal(out.provider, "openrouter");
  assert.match(out.errors.join(" "), /groq: groq empty reply/);
});

test("all providers missing or failing gives ok false", async () => {
  const out = await runFailover(PAYLOAD, {}, async () => HTTP_FAIL(500));
  assert.equal(out.ok, false);
  assert.equal(out.status, 502);
  assert.deepEqual(out.tried, []);
  assert.match(out.errors.join(" "), /gemini: key missing/);
});

test("worker handler: OPTIONS preflight, bad method and missing auth", async () => {
  const opt = await worker.fetch(new Request("https://x.test/", { method: "OPTIONS" }), {});
  assert.equal(opt.status, 204);
  assert.equal(opt.headers.get("Access-Control-Allow-Origin"), "*");

  const get = await worker.fetch(new Request("https://x.test/", { method: "GET" }), {});
  assert.equal(get.status, 405);

  const anon = await worker.fetch(
    new Request("https://x.test/", { method: "POST", body: JSON.stringify(PAYLOAD) }),
    { FIREBASE_PROJECT_ID: "lockitall" }
  );
  assert.equal(anon.status, 401);
});

test("worker handler: signed-in request returns the failover answer", async () => {
  const realFetch = globalThis.fetch;
  globalThis.fetch = async (url) => {
    if (String(url).includes("oauth2.googleapis.com")) {
      return {
        ok: true,
        json: async () => ({ aud: "lockitall", exp: String(Math.floor(Date.now() / 1000) + 3600), sub: "user-1" })
      };
    }
    if (String(url).includes("api.groq.com")) return OPENAI_OK("PASS\nLooks good.");
    return HTTP_FAIL(500);
  };
  try {
    const res = await worker.fetch(
      new Request("https://x.test/", {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: "Bearer fake-token" },
        body: JSON.stringify(PAYLOAD)
      }),
      { FIREBASE_PROJECT_ID: "lockitall", GROQ_API_KEY: "g" }
    );
    assert.equal(res.status, 200);
    assert.equal(res.headers.get("X-LockItAll-Provider"), "groq");
    const data = await res.json();
    assert.equal(data.choices[0].message.content, "PASS\nLooks good.");
  } finally {
    globalThis.fetch = realFetch;
  }
});

test("total budget stops the chain before the Android read timeout", async () => {
  const started = Date.now();
  const out = await runFailover(
    PAYLOAD,
    { GEMINI_API_KEY: "k", GROQ_API_KEY: "g", CEREBRAS_API_KEY: "c" },
    () => new Promise(() => {}),
    { timeoutMs: 100, totalBudgetMs: 150, log: false }
  );
  const elapsed = Date.now() - started;
  assert.equal(out.ok, false);
  assert.ok(elapsed < 500, "expected fast stop, took " + elapsed + " ms");
  assert.deepEqual(out.tried, ["gemini", "groq"]);
  assert.match(out.errors.join(" "), /gemini: timeout/);
  assert.match(out.errors.join(" "), /groq: timeout/);
  assert.match(out.errors.join(" "), /cerebras: total time budget used/);
  assert.equal(__test.TOTAL_BUDGET_MS, 25_000);
});

test("each provider failure writes one log line with provider, time and reason", async () => {
  const lines = [];
  const out = await runFailover(
    PAYLOAD,
    { GROQ_API_KEY: "g", OPENROUTER_API_KEY: "o" },
    async (url) => {
      if (url.includes("groq.com")) return HTTP_FAIL(503);
      return OPENAI_OK("PASS\nBackup worked.");
    },
    { log: (line) => lines.push(line) }
  );
  assert.equal(out.provider, "openrouter");
  assert.equal(lines.length, 2);
  assert.match(lines[0], /provider=groq ok=false ms=\d+ reason=groq http 503/);
  assert.match(lines[1], /provider=openrouter ok=true ms=\d+/);
  assert.ok(!lines.join(" ").includes("data:image"), "logs must not include image data");
});

test("health endpoint is read-only, public and has no secrets", async () => {
  const res = await worker.fetch(new Request("https://x.test/health"), { GROQ_API_KEY: "secret-key" });
  assert.equal(res.status, 200);
  const body = await res.json();
  assert.equal(body.ok, true);
  assert.equal(body.service, "lockitall-photo");
  assert.equal(typeof body.requests, "number");
  assert.equal(typeof body.avgLatencyMs, "number");
  assert.ok(!JSON.stringify(body).includes("secret-key"), "health must not leak keys");
  const post = await worker.fetch(new Request("https://x.test/health", { method: "POST" }), {});
  assert.equal(post.status, 401);
});

test("health stats update after a successful photo check", async () => {
  const realFetch = globalThis.fetch;
  globalThis.fetch = async (url) => {
    if (String(url).includes("oauth2.googleapis.com")) {
      return {
        ok: true,
        json: async () => ({ aud: "lockitall", exp: String(Math.floor(Date.now() / 1000) + 3600), sub: "user-health" })
      };
    }
    if (String(url).includes("api.groq.com")) return OPENAI_OK("PASS\nLooks good.");
    return HTTP_FAIL(500);
  };
  try {
    const before = (await (await worker.fetch(new Request("https://x.test/health"), {})).json()).requests;
    const res = await worker.fetch(
      new Request("https://x.test/", {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: "Bearer fake-token" },
        body: JSON.stringify(PAYLOAD)
      }),
      { FIREBASE_PROJECT_ID: "lockitall", GROQ_API_KEY: "g" }
    );
    assert.equal(res.status, 200);
    const health = await (await worker.fetch(new Request("https://x.test/health"), {})).json();
    assert.equal(health.requests, before + 1);
    assert.equal(health.lastProvider, "groq");
    assert.ok(health.success >= 1);
    assert.ok(health.lastSuccessAt > 0);
  } finally {
    globalThis.fetch = realFetch;
  }
});

test("worker handler rejects a model outside the allow list", async () => {
  const realFetch = globalThis.fetch;
  globalThis.fetch = async (url) => {
    if (String(url).includes("oauth2.googleapis.com")) {
      return {
        ok: true,
        json: async () => ({ aud: "lockitall", exp: String(Math.floor(Date.now() / 1000) + 3600), sub: "user-2" })
      };
    }
    return HTTP_FAIL(500);
  };
  try {
    const bad = { ...PAYLOAD, model: "some/other-model" };
    const res = await worker.fetch(
      new Request("https://x.test/", {
        method: "POST",
        headers: { "Content-Type": "application/json", Authorization: "Bearer fake-token" },
        body: JSON.stringify(bad)
      }),
      { FIREBASE_PROJECT_ID: "lockitall", GROQ_API_KEY: "g" }
    );
    assert.equal(res.status, 400);
  } finally {
    globalThis.fetch = realFetch;
  }
});
