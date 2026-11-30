#!/usr/bin/env python3
"""
End-to-end Audio Eval for Er Piotta TTS (`POST /api/tts`).

Flow:
  1. Loads today's real feed items for Alessandro (P3) from `src/data/piota_feed.json`.
  2. Calls `POST http://127.0.0.1:7107/api/tts` to synthesize real 24kHz WAV audio.
  3. Sends the generated WAV bytes to Gemini 2.5 Flash multimodal STT to transcribe
     what a human parent actually hears.
  4. Asserts that the transcribed audio:
     - Mentions today's backpack/piano items (pianoforte / spartiti / zaino)
     - Mentions today's class test in natural Italian (compito in classe / verifica + grammatica/inglese)
     - Uses natural relative date phrasing ("oggi")
     - Does NOT read raw acronyms ("SATS", "LZK", "PTC") or raw date codes ("Thu 2 Dec", "Lun30").
"""

from __future__ import annotations

import base64
import datetime
import json
import os
import re
import unittest
import urllib.request
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[1]
FEED_PATH = REPO_ROOT / "src" / "data" / "piota_feed.json"
TTS_URL = os.environ.get("ER_PIOTTA_TTS_URL", "http://127.0.0.1:7107/api/tts")


def transcribe_wav_with_gemini(wav_bytes: bytes) -> str:
    api_key = os.environ.get("GEMINI_API_KEY") or os.environ.get("GOOGLE_API_KEY")
    if not api_key:
        raise RuntimeError("Missing GEMINI_API_KEY / GOOGLE_API_KEY for STT audio eval")
    url = f"https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-lite:generateContent?key={api_key}"
    payload = {
        "contents": [
            {
                "parts": [
                    {
                        "text": (
                            "Trascrivi letteralmente parola per parola questo audio in italiano. "
                            "Restituisci solo la trascrizione esatta, senza commenti."
                        )
                    },
                    {
                        "inlineData": {
                            "mimeType": "audio/wav",
                            "data": base64.b64encode(wav_bytes).decode("ascii"),
                        }
                    },
                ]
            }
        ],
        "generationConfig": {"temperature": 0.0, "maxOutputTokens": 400},
    }
    req = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=30) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    return data["candidates"][0]["content"]["parts"][0]["text"].strip()


class TestErPiottaTtsAudioEval(unittest.TestCase):
    def test_today_ale_audio_contains_backpack_and_class_test_without_acronyms(self):
        items = json.loads(FEED_PATH.read_text(encoding="utf-8"))
        today_iso = datetime.date.today().isoformat()
        ale_today = [
            it
            for it in items
            if it.get("kid_code") in ("Ale", "A+S")
            and str(it.get("event_date") or it.get("datestart") or "")[:10] == today_iso
        ]
        self.assertGreaterEqual(
            len(ale_today),
            2,
            f"Expected at least 2 feed items for Ale on {today_iso}, got: {ale_today}",
        )

        # Pass raw feed titles directly (no hand-crafted script!)
        raw_input = "Ciao! Ecco il programma di oggi per Alessandro (P3): " + ". ".join(
            f"{today_iso} {it.get('title', '')}" for it in ale_today
        )

        req = urllib.request.Request(
            TTS_URL,
            data=json.dumps({"text": raw_input, "voice": "Puck"}).encode("utf-8"),
            headers={"Content-Type": "application/json"},
            method="POST",
        )
        with urllib.request.urlopen(req, timeout=35) as resp:
            self.assertEqual(resp.status, 200)
            wav_bytes = resp.read()

        self.assertGreater(len(wav_bytes), 10_000, "Generated WAV audio is suspiciously small")
        self.assertEqual(wav_bytes[:4], b"RIFF", "Response must be valid RIFF/WAVE audio")

        transcript = transcribe_wav_with_gemini(wav_bytes)
        print(f"\n[EVAL AUDIO TRANSCRIPT]\n{transcript}\n")
        low = transcript.lower()

        # 1. Must include today's backpack / piano reminder
        self.assertTrue(
            any(k in low for k in ("pianoforte", "piano", "spartit", "zaino")),
            f"Transcript missing today's piano/backpack info: {transcript!r}",
        )

        # 2. Must include today's class test translated naturally into Italian
        self.assertTrue(
            any(k in low for k in ("compito in classe", "verifica")),
            f"Transcript missing natural Italian 'compito in classe' / 'verifica': {transcript!r}",
        )
        self.assertTrue(
            any(k in low for k in ("grammatica", "punteggiatura", "inglese")),
            f"Transcript missing subject (grammatica/punteggiatura/inglese): {transcript!r}",
        )

        # 3. Must use natural relative day phrasing ("oggi") WITHOUT repeating it pleonastically
        oggi_count = len(re.findall(r"\boggi\b", low))
        self.assertEqual(oggi_count, 1, f"Expected 'oggi' once (grouped by day), got {oggi_count}: {transcript!r}")

        # 4. Must NOT mention pleonastic school grades (terza/prima elementare, Primary 3/1, P3/P1)
        self.assertIsNone(
            re.search(r"elementar|primary\s*[13]|\bp3\b|\bp1\b", low),
            f"Transcript mentioned pleonastic school grade: {transcript!r}",
        )

        # 5. Must NOT read raw acronyms or raw English date codes
        self.assertIsNone(
            re.search(r"\bsats\b|\bs\.a\.t\.s\b|\blzk\b|\bptc\b", low),
            f"Transcript leaked raw acronym (SATS/LZK/PTC): {transcript!r}",
        )
        self.assertIsNone(
            re.search(r"\bthu\s+\d|\bmon\s+\d|\blun\d+\b|\b2026-11-30\b", low),
            f"Transcript leaked raw date code: {transcript!r}",
        )


if __name__ == "__main__":
    unittest.main(verbosity=2)
