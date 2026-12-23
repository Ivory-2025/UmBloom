// UMbloom weather-aware commute suggestion (FR6.2)
// Request : POST { "class_time": "10:00" }  (Malaysia time) with the user's Supabase access token
// Response: { suggestion, advice, day, class_time, class_at, rain_chance, temperature_c }
//           or { error } with a 4xx / 5xx status
//
// - The forecast comes from Open-Meteo (free for non-commercial use, attribution required).
// - rule.ts decides walk or shuttle. Gemini only words the advice; without Gemini a
//   plain sentence is used, so the suggestion still works.
//
// Secrets (shared with ask-assistant): GEMINI_API_KEY
// Optional: GEMINI_MODEL, COMMUTE_AI_LIMIT (default 10)
// Deploy: supabase functions deploy commute-advice

import { createClient } from "npm:@supabase/supabase-js@2";
import { decide, type Decision, followsDecision, nextClass, plainAdvice } from "./rule.ts";

const MODEL = Deno.env.get("GEMINI_MODEL") ?? "gemini-3.5-flash-lite";
const GEMINI_BASE = Deno.env.get("GEMINI_BASE_URL") ?? "https://generativelanguage.googleapis.com"; // override only for local tests
const WEATHER_BASE = Deno.env.get("WEATHER_BASE_URL") ?? "https://api.open-meteo.com"; // override only for local tests
// AI wording stops after this many AI calls a day, so the rest of the user's
// daily limit stays free for questions to the assistant.
const AI_LIMIT = Number(Deno.env.get("COMMUTE_AI_LIMIT") ?? "10");
const TIMEOUT_MS = 8000;

// Universiti Malaya campus
const LATITUDE = 3.1208;
const LONGITUDE = 101.6544;

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

function reply(status: number, body: Record<string, unknown>): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...cors, "Content-Type": "application/json" },
  });
}

async function fetchForecast() {
  const query = new URLSearchParams({
    latitude: String(LATITUDE),
    longitude: String(LONGITUDE),
    hourly: "precipitation_probability,precipitation,temperature_2m",
    timezone: "Asia/Kuala_Lumpur",
    forecast_days: "3",
  });
  const res = await fetch(`${WEATHER_BASE}/v1/forecast?${query}`, { signal: AbortSignal.timeout(TIMEOUT_MS) });
  if (!res.ok) throw new Error(`Open-Meteo ${res.status}: ${await res.text()}`);
  return (await res.json()).hourly;
}

/** One or two friendly sentences, or null when the plain sentence should be used. */
async function wordAdvice(apiKey: string, decision: Decision, classTime: string): Promise<string | null> {
  const other = decision.suggestion === "shuttle" ? "walking" : "the shuttle or bus";
  const rules = `You write one short, friendly tip (at most 2 sentences) for a Universiti Malaya student.
The decision is already made: ${decision.suggestion === "shuttle" ? "take the campus shuttle" : "walk"}.
State that decision and the rain chance. Do not mention ${other}.
Do not add shuttle times, routes, prices or any other fact.`;
  const facts = `Class at ${classTime}. Rain chance ${decision.rainChance}%. Rain ${decision.rainMm} mm per hour.` +
    (decision.temperatureC === null ? "" : ` Temperature ${Math.round(decision.temperatureC)} °C.`);

  const res = await fetch(`${GEMINI_BASE}/v1beta/models/${MODEL}:generateContent`, {
    method: "POST",
    headers: { "Content-Type": "application/json", "x-goog-api-key": apiKey },
    body: JSON.stringify({
      systemInstruction: { parts: [{ text: rules }] },
      contents: [{ role: "user", parts: [{ text: facts }] }],
      generationConfig: { maxOutputTokens: 1000 },
    }),
    signal: AbortSignal.timeout(TIMEOUT_MS),
  });
  if (!res.ok) throw new Error(`Gemini ${res.status}: ${await res.text()}`);
  const candidate = (await res.json())?.candidates?.[0];
  if (candidate?.finishReason !== "STOP") return null;
  const text = (candidate.content?.parts ?? [])
    .map((p: { text?: string }) => p.text ?? "")
    .join("")
    .trim();
  return followsDecision(text, decision) ? text : null;
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return reply(405, { error: "Use POST." });

  // 1. Signed-in users only
  const authHeader = req.headers.get("Authorization") ?? "";
  const supabase = createClient(
    Deno.env.get("SUPABASE_URL")!,
    Deno.env.get("SUPABASE_ANON_KEY")!,
    { global: { headers: { Authorization: authHeader } } },
  );
  const token = authHeader.replace(/^Bearer\s+/i, "");
  const { data: userData, error: userError } = await supabase.auth.getUser(token);
  if (userError || !userData?.user) return reply(401, { error: "Please sign in." });

  // 2. The class time
  let classTime = "";
  try {
    classTime = String((await req.json())?.class_time ?? "").trim();
  } catch {
    // handled below: an empty time is not valid
  }
  const next = nextClass(classTime, new Date());
  if (!next) return reply(400, { error: "Send class_time as HH:mm, for example 10:00." });

  // 3. Weather and the fixed rule
  let decision: Decision;
  try {
    decision = decide(await fetchForecast(), next.at);
  } catch (err) {
    console.error("forecast failed", err);
    return reply(502, { error: "The weather forecast is unavailable. Please try again later." });
  }

  // 4. Wording. Any problem here falls back to the plain sentence.
  let advice = plainAdvice(decision, classTime);
  const apiKey = Deno.env.get("GEMINI_API_KEY");
  if (apiKey) {
    try {
      const { data: allowed, error } = await supabase.rpc("log_ai_question", {
        p_question: `[commute] ${classTime} ${decision.suggestion}`,
        p_daily_limit: AI_LIMIT,
      });
      if (error) throw error;
      if (allowed === true) advice = (await wordAdvice(apiKey, decision, classTime)) ?? advice;
    } catch (err) {
      console.error("advice wording failed", err);
    }
  }

  return reply(200, {
    suggestion: decision.suggestion,
    advice,
    day: next.day,
    class_time: classTime,
    class_at: next.at.toISOString(),
    rain_chance: Math.round(decision.rainChance),
    temperature_c: decision.temperatureC,
  });
});
