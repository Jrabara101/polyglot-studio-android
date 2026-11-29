"""Generate bundled Kokoro pronunciation clips for the Speech Guide, Echo Voice Arena,
Ink & Stroke Studio and Syntax Sprint Quiz.

Reads the game content from:
    app/src/main/assets/curated/voice/<language>.json        (phrase)
    app/src/main/assets/curated/calligraphy/<language>.json  (what the sound button says)
    app/src/main/assets/curated/quiz/<language>.json         (the completed answer sentence)

Writes clips to:
    app/src/main/assets/audio/curated/<language>/<id>.m4a
and writes the lookup manifest to:
    app/src/main/assets/curated_audio.json

A text that already has a Lexicon clip (word or example sentence) is skipped, because the app
finds that clip first. Japanese items are spoken from their kana "reading" so Kokoro never
misreads kanji; the manifest still indexes the text exactly as the app shows it.

Needs the Kokoro environment in tools/.venv-kokoro and ffmpeg on PATH.

Usage (from project root):
    tools/.venv-kokoro/Scripts/python.exe tools/generate_curated_audio_kokoro.py
    tools/.venv-kokoro/Scripts/python.exe tools/generate_curated_audio_kokoro.py --overwrite
    tools/.venv-kokoro/Scripts/python.exe tools/generate_curated_audio_kokoro.py --dry-run
"""

import argparse
import json
import re
import subprocess
import sys
import tempfile
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app" / "src" / "main" / "assets"
AUDIO_DIR = ASSETS / "audio" / "curated"
MANIFEST_PATH = ASSETS / "curated_audio.json"
SAMPLE_RATE = 24000
BITRATE = "28k"

VOICES = {
    "japanese": ("j", "jf_alpha"),
    "spanish": ("e", "ef_dora"),
    "french": ("f", "ff_siwis"),
}

# Speech Guide example words: (id, spoken_text_for_kokoro, [indexed_texts_in_app]).
SPEECH_GUIDE_CLIPS = {
    "japanese": [
        ("jp_p2", "つき", ["つき"]),
        ("jp_p3", "ふじさん", ["ふじさん"]),
        ("jp_p4", "にほん", ["にほん"]),
        ("jp_p5", "きって", ["きって"]),
    ],
    "spanish": [
        ("es_p2", "perro", ["perro"]),
        ("es_p3", "jardín", ["jardín"]),
        ("es_p4", "amigo", ["amigo"]),
        ("es_p5", "llamar", ["llamar"]),
    ],
    "french": [
        ("fr_p2", "tu, rue", ["tu, rue", "tu / rue"]),
        ("fr_p3", "pain, vin", ["pain, vin", "pain / vin"]),
        ("fr_p4", "fleur", ["fleur"]),
        ("fr_p5", "les amis", ["les amis"]),
    ],
}

# Mirrors Lexicon.indexKey: Java's \p{Punct} is ASCII punctuation only.
_INDEX_PUNCT = re.compile(r"[!-/:-@\[-`{-~¡¿「」。、！？・…\s]+")
_PARENS = re.compile(r"\s*[(（][^)）]*[)）]")


def index_key(text: str) -> str:
    return _INDEX_PUNCT.sub(" ", unicodedata.normalize("NFC", text).lower()).strip()


def load(kind: str, lang: str) -> list[dict]:
    path = ASSETS / "curated" / kind / f"{lang}.json"
    return json.loads(path.read_text(encoding="utf-8")) if path.exists() else []


def calligraphy_speech_text(item: dict, lang: str) -> str:
    """Same rule as CalligraphyPromptItem.speechText in the app."""
    char = item["character"]
    if lang != "japanese" and sum(c.isalpha() for c in char) < 2:
        return item["phonetic"]
    return char


def game_clips(lang: str) -> list[tuple[str, str, list[str]]]:
    """(id, spoken, [indexed texts]) for every voice phrase, writing prompt and quiz answer."""
    jp = lang == "japanese"
    clips = []
    for v in load("voice", lang):
        spoken = v.get("reading") or v["phrase"] if jp else v["phrase"]
        texts = [v["phrase"]] + ([v["reading"]] if jp and v.get("reading") else [])
        clips.append((v["id"], spoken, texts))
    for c in load("calligraphy", lang):
        text = calligraphy_speech_text(c, lang)
        spoken = (c.get("reading") or text) if jp else text
        clips.append((c["id"], spoken, [text]))
    for q in load("quiz", lang):
        answer = q["options"][q["correctIndex"]]
        completed = q["snippet"].replace("___", answer)
        spoken = (q.get("reading") or completed) if jp else _PARENS.sub("", completed).strip()
        clips.append((q["id"], spoken, [completed]))
    return clips


def lexicon_keys(lang: str) -> set[str]:
    """Index keys that already resolve to a Lexicon clip, which the app plays first."""
    keys = set()
    clip_dir = ASSETS / "audio" / lang
    for e in load_lexicon(lang):
        if (clip_dir / f"{e['id']}.m4a").exists():
            keys.update(index_key(t) for t in (e.get("text"), e.get("reading")) if t)
        if (clip_dir / f"{e['id']}_ex.m4a").exists():
            keys.update(index_key(t) for t in (e.get("exampleSentence"), e.get("exampleReading")) if t)
    return keys


def load_lexicon(lang: str) -> list[dict]:
    path = ASSETS / "lexicon" / f"{lang}.json"
    return json.loads(path.read_text(encoding="utf-8")) if path.exists() else []


def plan(lang: str) -> list[tuple[str, str, list[str]]]:
    """Clips to keep for [lang], minus texts the Lexicon or an earlier clip already covers."""
    covered = lexicon_keys(lang)
    result = []
    for clip_id, spoken, texts in SPEECH_GUIDE_CLIPS[lang] + game_clips(lang):
        fresh = [t for t in dict.fromkeys(texts) if t.strip() and index_key(t) not in covered]
        if not fresh:
            continue
        covered.update(index_key(t) for t in fresh)
        result.append((clip_id, spoken, fresh))
    return result


def synthesize(pipeline, text: str, voice: str, speed: float):
    import numpy as np

    chunks = [np.asarray(audio) for _, _, audio in pipeline(text, voice=voice, speed=speed) if audio is not None]
    if not chunks:
        raise RuntimeError(f"Kokoro returned no audio for {text!r}.")
    return np.concatenate(chunks)


def save_m4a(audio, out_path: Path) -> None:
    import soundfile as sf

    out_path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        wav_path = Path(tmp) / "clip.wav"
        sf.write(str(wav_path), audio, SAMPLE_RATE)
        subprocess.run(
            [
                "ffmpeg", "-y", "-loglevel", "error", "-i", str(wav_path),
                "-c:a", "aac", "-b:a", BITRATE, "-ac", "1", str(out_path),
            ],
            check=True,
        )


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--overwrite", action="store_true", help="replace clips that already exist")
    parser.add_argument("--dry-run", action="store_true", help="list what would be generated, write nothing")
    parser.add_argument("--speed", type=float, default=0.9, help="speaking speed (1.0 = normal)")
    args = parser.parse_args()

    manifest: dict[str, list[dict[str, object]]] = {}
    made = skipped = failed = 0

    for lang in VOICES:
        items = plan(lang)
        todo = [it for it in items if args.overwrite or not (AUDIO_DIR / lang / f"{it[0]}.m4a").exists()]
        print(f"{lang}: {len(items)} clips in manifest, {len(todo)} to generate", flush=True)
        if args.dry_run:
            for clip_id, spoken, _ in todo:
                print(f"  {clip_id}: {spoken}")
            continue

        manifest[lang] = [
            {"id": clip_id, "asset": f"audio/curated/{lang}/{clip_id}.m4a", "texts": texts}
            for clip_id, _, texts in items
        ]
        skipped += len(items) - len(todo)
        if not todo:
            continue

        from kokoro import KPipeline

        code, voice = VOICES[lang]
        pipeline = KPipeline(lang_code=code, repo_id="hexgrad/Kokoro-82M")
        for clip_id, spoken, _ in todo:
            out_path = AUDIO_DIR / lang / f"{clip_id}.m4a"
            try:
                save_m4a(synthesize(pipeline, spoken, voice, args.speed), out_path)
                made += 1
                print(f"[{made}] {out_path.relative_to(ASSETS)} <- {spoken}", flush=True)
            except Exception as exc:
                failed += 1
                print(f"FAILED {clip_id}: {exc}", file=sys.stderr, flush=True)

    if args.dry_run:
        return

    # Only list clips whose file exists, so a failed clip falls back to Gemini TTS in the app.
    for lang, entries in manifest.items():
        manifest[lang] = [e for e in entries if (ASSETS / str(e["asset"])).exists()]
    MANIFEST_PATH.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"\nWrote manifest: {MANIFEST_PATH.relative_to(ROOT)}")
    print(f"Done: {made} created, {skipped} already existed, {failed} failed.")
    if failed:
        sys.exit(1)


if __name__ == "__main__":
    main()
