#!/usr/bin/env python3
"""Produce or verify original story recordings from the actual exported Java catalogue.

Build-time only: no synthesizer/model is copied into the mod. Explicit model paths
must contain the reviewed bytes. Existing non-story sounds are retained.
"""
from __future__ import annotations
import argparse
import array
import hashlib
import importlib.metadata
import json
import math
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import wave

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "addon/src/main/resources/assets/huntersgates"
SCRIPT_PATH = ASSETS / "sounds/story/script.json"
MANIFEST_PATH = ASSETS / "sounds/story/manifest.json"
MODELS = {
    "ljspeech": {"file": "ljspeech.onnx", "sha256": "5d4f08ba6a2a48c44592eed3ce56bf85e9de3dd4e20df90541ae68a8310c029a",
                 "config_sha256": "c277566ff3eb715a97fb99b56d9b7de53d9b3b0dab6420f87a32cc214253811f",
                 "url": "https://sfo3.digitaloceanspaces.com/bkmdls/ljspeech.onnx", "license": "public domain"},
    "norman": {"file": "norman.onnx", "sha256": "b9739443232a80a59c7d18810dd856899bf16a7964725f5ab81ea49b1351cb71",
               "config_sha256": "cbb2cac181ae3a1fd09f7a8835b57c545f79df06a3db6212bd643202085afe5c",
               "url": "https://sfo3.digitaloceanspaces.com/bkmdls/norman.onnx", "license": "public domain"},
}
# Separate character direction, without claiming five separate human actors.
PROFILES = {
    "huntersgates:narrator": ("ljspeech", 1.02, 1.0),
    "huntersgates:system": ("ljspeech", 0.93, 0.97),
    "huntersgates:expedition_lead": ("norman", 0.95, 1.0),
    "huntersgates:association": ("ljspeech", 0.98, 1.02),
    "huntersgates:architect": ("norman", 1.06, 0.94),
}
RECIPE = "piper-1.3-directed-loudnorm-limiter-v1"

def sha(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            h.update(block)
    return h.hexdigest()

def text_sha(text: str) -> str:
    return hashlib.sha256(text.encode("utf-8")).hexdigest()

def run(args: list[str], **kwargs):
    return subprocess.run(args, check=True, timeout=180, **kwargs)

def read_script(path: Path) -> list[dict]:
    values = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(values, list) or not 1 <= len(values) <= 4096:
        raise ValueError("Invalid voice script size")
    ids = set()
    for line in values:
        for name in ("scene", "line"):
            if not re.fullmatch(r"[a-z0-9_]{1,96}", line[name]):
                raise ValueError("Unsafe script identifier")
        if line["sound"] != "huntersgates:story." + line["scene"] + "." + line["line"]:
            raise ValueError("Unstable voice event identity")
        if line["profile"] not in PROFILES or not 1 <= len(line["text"]) <= 2048:
            raise ValueError("Unknown profile or oversized script")
        if line["sound"] in ids: raise ValueError("Duplicate voice event")
        ids.add(line["sound"])
    return sorted(values, key=lambda line: line["sound"])

def measurements(path: Path) -> dict:
    result = run(["ffprobe", "-v", "error", "-show_entries", "stream=codec_name,channels,sample_rate:format=duration",
                  "-of", "json", str(path)], capture_output=True, text=True)
    metadata = json.loads(result.stdout)
    streams = metadata["streams"]
    if len(streams) != 1 or streams[0]["codec_name"] != "vorbis" or streams[0]["channels"] != 1:
        raise ValueError("Story speech must be a mono Vorbis recording")
    duration = float(metadata["format"]["duration"])
    if not math.isfinite(duration) or not 0.1 <= duration <= 180:
        raise ValueError("Invalid recording duration")
    raw = run(["ffmpeg", "-v", "error", "-i", str(path), "-f", "s16le", "-ac", "1", "-"], capture_output=True).stdout
    samples = array.array("h", raw)
    if sys.byteorder != "little": samples.byteswap()
    if not samples: raise ValueError("Empty decoded recording")
    rms = math.sqrt(sum(float(v) * v for v in samples) / len(samples)) / 32768
    peak = max(abs(v) for v in samples) / 32768
    active = sum(abs(v) > 160 for v in samples) / len(samples)
    if rms < 0.005 or peak > 0.9999 or active < 0.08:
        raise ValueError("Silent, clipped or empty recording")
    return {"duration_ms": round(duration * 1000), "sample_rate": int(streams[0]["sample_rate"]),
            "channels": 1, "decoded_samples": len(samples), "rms": round(rms, 6),
            "peak": round(peak, 6), "active_sample_ratio": round(active, 6)}

def verify(script: list[dict]) -> dict:
    manifest = json.loads(MANIFEST_PATH.read_text())
    if manifest["schema"] != 1: raise ValueError("Unsupported recording manifest")
    clips = {row["sound"]: row for row in manifest["clips"]}
    if len(clips) != len(manifest["clips"]) or set(clips) != {line["sound"] for line in script}:
        raise ValueError("The recordings do not cover the exact authored script")
    sounds = json.loads((ASSETS / "sounds.json").read_text())
    seconds = 0.0
    for line in script:
        clip = clips[line["sound"]]
        if clip["text_sha256"] != text_sha(line["text"]) or clip["profile"] != line["profile"]:
            raise ValueError("A recording does not match the authored dialogue")
        path = ASSETS / "sounds" / (clip["resource"].split(":", 1)[1] + ".ogg")
        if not path.is_file() or sha(path) != clip["sha256"]: raise ValueError("Recording hash mismatch")
        expected = {"name": clip["resource"], "stream": True}
        if sounds.get(line["sound"].split(":", 1)[1], {}).get("sounds") != [expected]:
            raise ValueError("Recording event does not reference the reviewed asset")
        observed = measurements(path)
        if abs(observed["duration_ms"] - clip["duration_ms"]) > 1: raise ValueError("Recording duration mismatch")
        seconds += observed["duration_ms"] / 1000
    return {"schema": 1, "clips": len(clips), "duration_seconds": round(seconds, 3),
            "script_sha256": sha(SCRIPT_PATH), "manifest_sha256": sha(MANIFEST_PATH),
            "scope": "Actual Vorbis decode, exact text/resource/hash coverage, duration, non-silence and clipping checks; not a human listening review"}

def produce(script: list[dict], model_dir: Path, runtime: Path | None):
    if runtime: sys.path.insert(0, str(runtime))
    # Official ONNX Runtime privacy switch must precede library initialization:
    # https://github.com/microsoft/onnxruntime/blob/main/docs/Privacy.md
    # It prevents the 1DS uploader, events and persistent device identifier entirely.
    os.environ["ORT_DISABLE_TELEMETRY"] = "1"
    import onnxruntime
    onnxruntime.disable_telemetry_events()
    from piper import PiperVoice, SynthesisConfig
    from piper.config import PiperConfig
    from piper.voice import ESPEAK_DATA_DIR
    voices = {}
    for name, spec in MODELS.items():
        path = model_dir / spec["file"]
        config = Path(str(path) + ".json")
        if sha(path) != spec["sha256"] or sha(config) != spec["config_sha256"]:
            raise ValueError("Unreviewed model bytes: " + name)
        options = onnxruntime.SessionOptions()
        options.intra_op_num_threads = 2
        options.inter_op_num_threads = 1
        voices[name] = PiperVoice(session=onnxruntime.InferenceSession(str(path), sess_options=options,
                                 providers=["CPUExecutionProvider"]), config=PiperConfig.from_dict(json.loads(config.read_text())),
                                 espeak_data_dir=ESPEAK_DATA_DIR)
    sounds_path = ASSETS / "sounds.json"
    sounds = json.loads(sounds_path.read_text())
    existing_nonstory = {k: v for k, v in sounds.items() if not k.startswith("story.")}
    previous = {}
    if MANIFEST_PATH.exists(): previous = {row["sound"]: row for row in json.loads(MANIFEST_PATH.read_text())["clips"]}
    clips = []
    for line in script:
        model, length, pitch = PROFILES[line["profile"]]
        resource = "huntersgates:story/en_us/" + line["scene"] + "/" + line["line"]
        path = ASSETS / "sounds" / (resource.split(":", 1)[1] + ".ogg")
        path.parent.mkdir(parents=True, exist_ok=True)
        old = previous.get(line["sound"])
        reusable = old and old["text_sha256"] == text_sha(line["text"]) and old["profile"] == line["profile"] \
            and old.get("model_sha256") == MODELS[model]["sha256"] and old.get("production_recipe") == RECIPE \
            and old.get("direction") == {"length_scale": length, "pitch": pitch} \
            and path.is_file() and sha(path) == old["sha256"]
        if reusable:
            clips.append(old)
        else:
            with tempfile.TemporaryDirectory(prefix="hg-story-voice-") as temporary:
                wav = Path(temporary) / "speech.wav"
                with wave.open(str(wav), "wb") as out:
                    voices[model].synthesize_wav(line["text"], out, SynthesisConfig(length_scale=length,
                                                noise_scale=0.55, noise_w_scale=0.65))
                rate = voices[model].config.sample_rate
                filters = (f"asetrate={rate * pitch},aresample=24000,highpass=f=60,loudnorm=I=-18:LRA=7:TP=-3,"
                           "aresample=24000,alimiter=limit=0.7:level=false:latency=true")
                run(["ffmpeg", "-v", "error", "-y", "-i", str(wav), "-af", filters, "-ac", "1", "-ar", "24000",
                     "-c:a", "libvorbis", "-q:a", "4", "-map_metadata", "-1", str(path)])
            clip = {"sound": line["sound"], "resource": resource, "profile": line["profile"], "locale": "en-US",
                    "text_sha256": text_sha(line["text"]), "sha256": sha(path), "bytes": path.stat().st_size,
                    "model": model, "model_sha256": MODELS[model]["sha256"], "production_recipe": RECIPE,
                    "direction": {"length_scale": length, "pitch": pitch},
                    **measurements(path)}
            clips.append(clip)
            print("Recorded " + line["sound"], flush=True)
        sounds[line["sound"].split(":", 1)[1]] = {"sounds": [{"name": resource, "stream": True}]}
    if any(sounds.get(key) != value for key, value in existing_nonstory.items()):
        raise AssertionError("An existing non-story sound was changed")
    MANIFEST_PATH.parent.mkdir(parents=True, exist_ok=True)
    SCRIPT_PATH.write_text(json.dumps(script, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    manifest = {"schema": 1, "language": "en-US", "production": "Original script; offline neural synthesis; decoded and measured mono OGG recordings",
                "engine": "piper-tts " + importlib.metadata.version("piper-tts"),
                "onnxruntime": onnxruntime.__version__, "telemetry_disabled_before_import": True, "model_author": "Bryce Beattie",
                "provenance_url": "https://brycebeattie.com/files/tts/", "models": MODELS, "clips": clips}
    MANIFEST_PATH.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    sounds_path.write_text(json.dumps(sounds, indent=2) + "\n", encoding="utf-8")

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--script", type=Path, default=SCRIPT_PATH)
    parser.add_argument("--model-dir", type=Path)
    parser.add_argument("--runtime", type=Path)
    parser.add_argument("--verify", action="store_true")
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    script = read_script(args.script)
    if not args.verify:
        if args.model_dir is None: parser.error("--model-dir is required for production; downloads are never automatic")
        produce(script, args.model_dir, args.runtime)
    report = verify(script)
    if args.report:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(json.dumps(report, indent=2) + "\n")
    print(json.dumps(report, indent=2))

if __name__ == "__main__": main()
