import { serve } from "https://deno.land/std@0.168.0/http/server.ts";

// Temporary placeholder facts — swap to Supabase table later!
const TEMP_CAMPUS_FACTS = `
- UM shuttle buses connect residential colleges (e.g., KK8, KK12) to faculties like FSKTM and FBEc.
- UM shuttle buses are free for UM students and staff.
- UMbloom verifies walking and cycling via GPS and step counter, and shuttle rides via QR check-in.
`;

serve(async (req) => {
  try {
    const { message } = await req.json();
    if (!message) {
      return new Response(JSON.stringify({ error: "Message is required" }), {
        status: 400,
        headers: { "Content-Type": "application/json" },
      });
    }

    const apiKey = Deno.env.get("GEMINI_API_KEY");
    if (!apiKey) {
      return new Response(
        JSON.stringify({ reply: "AI service is temporarily unavailable." }),
        { status: 500, headers: { "Content-Type": "application/json" } }
      );
    }

    const prompt = `
You are the UMbloom Smart Campus Assistant for Universiti Malaya.
Answer ONLY using the campus facts below.
If the answer is not in these facts, say: "Sorry, I don't have that verified UM information yet."
Do NOT guess or invent routes, schedules, or locations.

Campus Facts:
${TEMP_CAMPUS_FACTS}

User question: ${message}
`;

    const geminiRes = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=${apiKey}`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          contents: [{ parts: [{ text: prompt }] }],
        }),
      }
    );

    const data = await geminiRes.json();
    const reply =
      data?.candidates?.[0]?.content?.parts?.[0]?.text ??
      "Sorry, I couldn't generate a reply right now. Please try again later.";

    return new Response(JSON.stringify({ reply }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  } catch (_err) {
    return new Response(
      JSON.stringify({ reply: "Something went wrong. Please try again later." }),
      { status: 500, headers: { "Content-Type": "application/json" } }
    );
  }
});