// The fixed walk-or-shuttle rule (FR6.2). No AI here: Gemini only words the result.
// Tests: deno test supabase/functions/commute-advice/rule.test.ts

// Tune these two numbers here.
export const RAIN_CHANCE_LIMIT = 60; // % chance of rain
export const RAIN_AMOUNT_LIMIT = 2; // mm of rain in one hour
export const LEAVE_BEFORE_MIN = 30; // the trip happens in the 30 minutes before class

const MINUTE = 60_000;
const HOUR = 60 * MINUTE;
const DAY = 24 * HOUR;
const MALAYSIA_OFFSET = 8 * HOUR; // UTC+8, no daylight saving

/** The "hourly" part of an Open-Meteo answer, with times in Malaysia time. */
export interface HourlyForecast {
  time: string[]; // "2026-12-22T10:00"
  precipitation_probability: (number | null)[]; // % for the hour before "time"
  precipitation: (number | null)[]; // mm in the hour before "time"
  temperature_2m: (number | null)[]; // °C at "time"
}

export interface Decision {
  suggestion: "walk" | "shuttle";
  rainChance: number;
  rainMm: number;
  temperatureC: number | null;
}

/** The next time this class starts ("HH:mm", Malaysia time), or null for a wrong format. */
export function nextClass(classTime: string, now: Date): { at: Date; day: "today" | "tomorrow" } | null {
  const match = /^([01]\d|2[0-3]):([0-5]\d)$/.exec(classTime);
  if (!match) return null;
  const local = now.getTime() + MALAYSIA_OFFSET;
  const midnight = Math.floor(local / DAY) * DAY - MALAYSIA_OFFSET;
  const start = midnight + Number(match[1]) * HOUR + Number(match[2]) * MINUTE;
  return start > now.getTime()
    ? { at: new Date(start), day: "today" }
    : { at: new Date(start + DAY), day: "tomorrow" };
}

/** Shuttle when rain is likely or heavy on the way to class, otherwise walk. */
export function decide(hourly: HourlyForecast, classAt: Date): Decision {
  const leaveAt = classAt.getTime() - LEAVE_BEFORE_MIN * MINUTE;
  const chances: number[] = [];
  const amounts: number[] = [];
  const temperatures: number[] = [];

  hourly.time.forEach((time, i) => {
    const end = Date.parse(`${time}:00Z`) - MALAYSIA_OFFSET;
    const coversTrip = end > leaveAt && end - HOUR < classAt.getTime();
    if (!coversTrip) return;
    const chance = hourly.precipitation_probability[i];
    const amount = hourly.precipitation[i];
    const temperature = hourly.temperature_2m[i];
    if (typeof chance === "number") chances.push(chance);
    if (typeof amount === "number") amounts.push(amount);
    if (typeof temperature === "number") temperatures.push(temperature);
  });
  // Without a rain forecast there is nothing to base a suggestion on
  if (chances.length === 0 || amounts.length === 0) throw new Error("no forecast for the class time");

  const rainChance = Math.max(...chances);
  const rainMm = Math.max(...amounts);
  return {
    suggestion: rainChance >= RAIN_CHANCE_LIMIT || rainMm >= RAIN_AMOUNT_LIMIT ? "shuttle" : "walk",
    rainChance,
    rainMm,
    temperatureC: temperatures.length > 0 ? Math.max(...temperatures) : null,
  };
}

/** Used when Gemini is unavailable, over the limit, or does not follow the rule's result. */
export function plainAdvice(decision: Decision, classTime: string): string {
  const { suggestion, rainChance, rainMm } = decision;
  if (suggestion === "walk") {
    return `Rain is unlikely before your ${classTime} class (${rainChance}% chance). It is a good time to walk.`;
  }
  const rain = rainChance >= RAIN_CHANCE_LIMIT
    ? `Rain is likely before your ${classTime} class (${rainChance}% chance).`
    : `Up to ${rainMm} mm of rain is forecast before your ${classTime} class.`;
  return `${rain} Take the shuttle and stay dry.`;
}

/** The AI text is used only if it is short and says the same as the rule. */
export function followsDecision(text: string, decision: Decision): boolean {
  const saysShuttle = /\b(shuttle|bus)\b/i.test(text);
  const saysWalk = /\bwalk/i.test(text);
  return text.length > 0 && text.length <= 300 &&
    (decision.suggestion === "shuttle" ? saysShuttle && !saysWalk : saysWalk && !saysShuttle);
}
