import assert from "node:assert/strict";
import { test } from "node:test";
import { decide, followsDecision, type HourlyForecast, nextClass, plainAdvice } from "./rule.ts";

const classAt = new Date("2026-12-22T10:00:00+08:00");

function forecast(chance: number | null, mm: number | null): HourlyForecast {
  return {
    time: ["2026-12-22T09:00", "2026-12-22T10:00", "2026-12-22T11:00"],
    precipitation_probability: [0, chance, 0],
    precipitation: [0, mm, 0],
    temperature_2m: [27, 28, 29],
  };
}

test("heavy rain suggests the shuttle", () => {
  assert.equal(decide(forecast(95, 12), classAt).suggestion, "shuttle");
});

test("dry weather suggests walking", () => {
  assert.equal(decide(forecast(10, 0), classAt).suggestion, "walk");
});

test("the limits themselves count as rain", () => {
  assert.equal(decide(forecast(60, 0), classAt).suggestion, "shuttle");
  assert.equal(decide(forecast(59, 1.9), classAt).suggestion, "walk");
  assert.equal(decide(forecast(20, 2), classAt).suggestion, "shuttle");
});

test("the plain sentence names what triggered the shuttle", () => {
  assert.match(plainAdvice(decide(forecast(95, 12), classAt), "10:00"), /95% chance/);
  assert.match(plainAdvice(decide(forecast(20, 5), classAt), "10:00"), /5 mm of rain/);
});

test("only the hours of the trip count", () => {
  const rainAfterClass = forecast(0, 0);
  rainAfterClass.precipitation_probability[2] = 100;
  assert.equal(decide(rainAfterClass, classAt).suggestion, "walk");
  // A 10:15 class: the trip runs from 09:45 to 10:15, so both hours count
  assert.equal(decide(rainAfterClass, new Date("2026-12-22T10:15:00+08:00")).suggestion, "shuttle");
});

test("a missing forecast is an error, not dry weather", () => {
  assert.throws(() => decide(forecast(null, null), classAt));
  assert.throws(() => decide(forecast(10, 0), new Date("2026-12-25T10:00:00+08:00")));
});

test("next class is today or tomorrow in Malaysia time", () => {
  const now = new Date("2026-12-22T09:00:00+08:00");
  assert.deepEqual(nextClass("10:00", now), { at: classAt, day: "today" });
  assert.deepEqual(nextClass("08:00", now), { at: new Date("2026-12-23T08:00:00+08:00"), day: "tomorrow" });
  // 01:00 in Malaysia is still the day before in UTC
  assert.equal(nextClass("10:00", new Date("2026-12-22T01:00:00+08:00"))?.day, "today");
  assert.equal(nextClass("25:00", now), null);
  assert.equal(nextClass("9:00", now), null);
});

test("AI text that disagrees with the rule is not used", () => {
  const shuttle = decide(forecast(95, 12), classAt);
  assert.equal(followsDecision("Heavy rain is coming, so hop on the shuttle.", shuttle), true);
  assert.equal(followsDecision("Enjoy a walk to class!", shuttle), false);
  assert.equal(followsDecision("", shuttle), false);
  assert.equal(followsDecision(plainAdvice(shuttle, "10:00"), shuttle), true);
  const walk = decide(forecast(5, 0), classAt);
  assert.equal(followsDecision(plainAdvice(walk, "10:00"), walk), true);
});
