import { test } from "node:test";
import assert from "node:assert/strict";
import { parseTranscript, rankTranscripts } from "./transcript.js";

test("Transcripciones: VTT, SRT, JSON y texto", () => {
  const vtt = parseTranscript("WEBVTT\n\n00:00:01.000 --> 00:00:03.000\n<v Ana>Hola a todos\n\n00:00:04.500 --> 00:00:06.000\nSegunda\n", "text/vtt");
  assert.equal(vtt.length, 2);
  assert.equal(vtt[0].startMs, 1000);
  assert.equal(vtt[0].speaker, "Ana");
  assert.equal(vtt[0].text, "Hola a todos");
  const srt = parseTranscript("1\n00:00:02,000 --> 00:00:03,000\nUna\n\n2\n00:01:00,500 --> 00:01:02,000\nDos\n", "application/x-subrip");
  assert.equal(srt[1].startMs, 60500);
  const j = parseTranscript('{"segments":[{"startTime":1.5,"speaker":"Ana","body":"Hola"}]}', "application/json");
  assert.deepEqual(j, [{ startMs: 1500, speaker: "Ana", text: "Hola" }]);
  const t = parseTranscript("Primer párrafo\n\nSegundo", "text/plain");
  assert.equal(t.length, 2);
  assert.equal(t[0].startMs, -1);
});

test("Se prefiere JSON, luego VTT y SRT", () => {
  const r = rankTranscripts([{ url: "a", type: "text/html", language: null }, { url: "b", type: "application/x-subrip", language: null }, { url: "c", type: "application/json", language: null }]);
  assert.deepEqual(r.map((x) => x.url), ["c", "b", "a"]);
});
