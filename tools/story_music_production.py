#!/usr/bin/env python3
"""Author reproducible, original ambient synth loops; no samples or borrowed soundtrack.

Requires NumPy and FFmpeg for production. Verification requires FFmpeg only.
The score, synthesis and circular delay are all present here for review/editing.
"""
from __future__ import annotations
import argparse
import array
import hashlib
import json
import math
from pathlib import Path
import subprocess
import tempfile
import wave

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "addon/src/main/resources/assets/huntersgates"
DIRECTORY = ASSETS / "sounds/story/music"
RATE = 24000
SCORES = {
    "exploration": {"title": "An Open Road", "seconds": 24.0, "bpm": 40,
                    "style": "quiet ambient pad and glass-like plucked melody",
                    "chords": [[50, 57, 60, 64], [46, 53, 57, 60], [53, 60, 64, 67], [48, 55, 62, 64]],
                    "melody": [74, 81, 76, 72, 77, 76, 74, 69]},
    "danger": {"title": "At the Boundary", "seconds": 19.2, "bpm": 100,
               "style": "restrained low pulse with suspended, unresolved synth harmony",
               "chords": [[38, 45, 50, 57], [41, 48, 53, 59], [39, 46, 51, 58], [38, 45, 52, 57]],
               "melody": [69, 70, 74, 69, 65, 64, 69, 70]},
    "resolution": {"title": "The Return Path", "seconds": 24.0, "bpm": 80,
                   "style": "warm major suspended pads and an unhurried bell response",
                   "chords": [[50, 57, 61, 64], [47, 54, 57, 62], [43, 50, 57, 59], [50, 57, 61, 66]],
                   "melody": [74, 78, 81, 78, 76, 74, 73, 74]},
}

def run(args, **kwargs): return subprocess.run(args, check=True, timeout=90, **kwargs)
def sha(path): return hashlib.sha256(path.read_bytes()).hexdigest()

def measure(path):
    meta = json.loads(run(["ffprobe", "-v", "error", "-show_entries", "stream=codec_name,channels,sample_rate:format=duration",
                          "-of", "json", str(path)], capture_output=True, text=True).stdout)
    stream = meta["streams"][0]
    if len(meta["streams"]) != 1 or stream["codec_name"] != "vorbis" or stream["channels"] != 2:
        raise ValueError("Music must be stereo Vorbis")
    raw = run(["ffmpeg", "-v", "error", "-i", str(path), "-f", "s16le", "-ac", "2", "-"], capture_output=True).stdout
    samples = array.array("h", raw)
    import sys
    if sys.byteorder != "little": samples.byteswap()
    rms = math.sqrt(sum(float(v) * v for v in samples) / len(samples)) / 32768
    peak = max(abs(v) for v in samples) / 32768
    seam = max(abs(samples[0] - samples[-2]), abs(samples[1] - samples[-1])) / 32768
    if not .01 < rms < .3 or not .05 < peak < .95 or seam > .04:
        raise ValueError(f"Music amplitude or loop boundary failed: rms={rms}, peak={peak}, seam={seam}")
    return {"duration_ms": round(float(meta["format"]["duration"]) * 1000), "channels": 2,
            "sample_rate": int(stream["sample_rate"]), "decoded_samples_per_channel": len(samples) // 2,
            "rms": round(rms, 6), "peak": round(peak, 6), "seam_delta": round(seam, 6)}

def synthesize(name, score):
    import numpy as np
    length = round(score["seconds"] * RATE)
    mix = np.zeros((length, 2), dtype=np.float64)
    def hz(midi): return 440 * 2 ** ((midi - 69) / 12)
    def place(values, start, pan):
        indices = (np.arange(len(values)) + round(start * RATE)) % length
        # Constant-power panning. np.add.at preserves tails that wrap around the loop.
        np.add.at(mix[:, 0], indices, values * math.cos((pan + 1) * math.pi / 4))
        np.add.at(mix[:, 1], indices, values * math.sin((pan + 1) * math.pi / 4))
    step = score["seconds"] / 4
    for chord_index, notes in enumerate(score["chords"]):
        seconds = step + 2
        t = np.arange(round(seconds * RATE)) / RATE
        attack = np.minimum(1, t / 1.6)
        release = np.minimum(1, (seconds - t) / 1.6)
        envelope = np.sin(np.minimum(attack, release) * math.pi / 2) ** 2
        for voice, note in enumerate(notes):
            f = hz(note)
            wave_value = (np.sin(2 * np.pi * f * t) + .16 * np.sin(2 * np.pi * f * 2 * t + .3)
                          + .05 * np.sin(2 * np.pi * f * 3 * t + .8))
            # A subtle, deterministic shimmer; no external sample or trained model.
            wave_value *= .94 + .06 * np.sin(2 * np.pi * .13 * t + voice)
            place(.046 * wave_value * envelope, chord_index * step - 1, -.65 + voice * .43)
    for index, note in enumerate(score["melody"]):
        seconds = 4.5 if name != "danger" else 2.2
        t = np.arange(round(seconds * RATE)) / RATE
        envelope = (1 - np.exp(-t / .018)) * np.exp(-t / (1.35 if name != "danger" else .65))
        envelope *= np.minimum(1, (seconds - t) / .3)
        bell = np.sin(2 * np.pi * hz(note) * t) + .22 * np.sin(2 * np.pi * hz(note) * 2 * t) * np.exp(-t * 2)
        place(.055 * bell * envelope, index * score["seconds"] / 8 + .3, math.sin(index * 1.8) * .65)
    if name == "danger":
        beat = 60 / score["bpm"]
        for index in range(round(score["seconds"] / beat)):
            t = np.arange(round(.35 * RATE)) / RATE
            phase = 2 * np.pi * (47 * t + 30 * .06 * (1 - np.exp(-t / .06)))
            envelope = (1 - np.exp(-t / .006)) * np.exp(-t / .08) * np.minimum(1, (.35 - t) / .03)
            place((.12 if index % 4 == 0 else .065) * np.sin(phase) * envelope, index * beat, 0)
    # Circular, cross-channel delays carry every decay across the loop boundary.
    dry = mix.copy()
    for delay, gain in ((.29, .15), (.53, .09), (.89, .055)):
        mix += np.roll(dry[:, ::-1], round(delay * RATE), axis=0) * gain
    mix -= np.mean(mix, axis=0)
    mix *= .56 / np.max(np.abs(mix))
    return (mix.clip(-1, 1) * 32767).astype("<i2").tobytes()

def produce():
    DIRECTORY.mkdir(parents=True, exist_ok=True)
    sounds_path = ASSETS / "sounds.json"
    sounds = json.loads(sounds_path.read_text())
    before = dict(sounds)
    tracks = []
    for name, score in SCORES.items():
        target = DIRECTORY / (name + ".ogg")
        with tempfile.TemporaryDirectory(prefix="hg-story-music-") as temporary:
            source = Path(temporary) / "original.wav"
            with wave.open(str(source), "wb") as wav:
                wav.setnchannels(2); wav.setsampwidth(2); wav.setframerate(RATE)
                wav.writeframes(synthesize(name, score))
            run(["ffmpeg", "-v", "error", "-y", "-i", str(source), "-c:a", "libvorbis", "-q:a", "5",
                 "-map_metadata", "-1", str(target)])
        resource = "huntersgates:story/music/" + name
        event = "story.music." + name
        sounds[event] = {"sounds": [{"name": resource, "stream": True}]}
        tracks.append({"sound": "huntersgates:" + event, "resource": resource, **score,
                       "sha256": sha(target), "bytes": target.stat().st_size, **measure(target)})
    if any(sounds[k] != v for k, v in before.items() if not k.startswith("story.music.")):
        raise AssertionError("Music production changed an unrelated sound")
    manifest = {"schema": 1, "authorship": "Original score and procedural PCM synthesis authored for Hunters & Gates",
                "source": "tools/story_music_production.py", "source_sha256": sha(Path(__file__).resolve()),
                "borrowed_samples": False, "trained_music_model": False, "tracks": tracks}
    (DIRECTORY / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n")
    sounds_path.write_text(json.dumps(sounds, indent=2) + "\n")

def verify():
    manifest = json.loads((DIRECTORY / "manifest.json").read_text())
    sounds = json.loads((ASSETS / "sounds.json").read_text())
    if {r["sound"] for r in manifest["tracks"]} != {"huntersgates:story.music." + k for k in SCORES}:
        raise ValueError("Incomplete original soundtrack")
    for track in manifest["tracks"]:
        name = track["sound"].rsplit(".", 1)[1]
        path = DIRECTORY / (name + ".ogg")
        if sha(path) != track["sha256"]: raise ValueError("Music bytes changed")
        observed = measure(path)
        if observed["duration_ms"] != round(SCORES[name]["seconds"] * 1000): raise ValueError("Music loop length changed")
        if sounds[track["sound"].split(":", 1)[1]]["sounds"] != [{"name": track["resource"], "stream": True}]:
            raise ValueError("Music registration mismatch")
    return {"schema": 1, "tracks": len(manifest["tracks"]), "duration_seconds": sum(s["seconds"] for s in SCORES.values()),
            "manifest_sha256": sha(DIRECTORY / "manifest.json"),
            "scope": "Decoded stereo Vorbis, exact durations/hashes, non-silence, clipping and loop-boundary checks; not a human listening review"}

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--verify", action="store_true")
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    if not args.verify: produce()
    result = verify()
    if args.report:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(json.dumps(result, indent=2) + "\n")
    print(json.dumps(result, indent=2))

if __name__ == "__main__": main()
