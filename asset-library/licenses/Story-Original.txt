# Original Hunters & Gates story audio: sources and production notice

The dialogue text and procedural music score were authored for Hunters & Gates. The committed OGG files are newly generated renditions of that original text/score. No installed mod, game soundtrack or actor recording was extracted or copied. No user voice was uploaded, trained or fine-tuned. This notice records production dependencies and provenance; it does not replace the project's applicable distribution terms.

## Speech model sources

Model author: **Bryce Beattie**. Original releases: https://brycebeattie.com/files/tts/

The author's release page identifies both selected models as trained from scratch and declares them public domain. LJSpeech high was trained from the LJ Speech dataset; its dataset page identifies the source material, text and alignment as public domain: https://keithito.com/LJ-Speech-Dataset/ . Norman was trained from the author's collection of LibriVox recordings, also declared public domain on his release page. These exact models were selected after checking the training lineage, rather than relying on a generic license for the Piper engine.

| Model artifact | Exact SHA-256 |
| --- | --- |
| `ljspeech.onnx` | `5d4f08ba6a2a48c44592eed3ce56bf85e9de3dd4e20df90541ae68a8310c029a` |
| `ljspeech.onnx.json` | `c277566ff3eb715a97fb99b56d9b7de53d9b3b0dab6420f87a32cc214253811f` |
| `norman.onnx` | `b9739443232a80a59c7d18810dd856899bf16a7964725f5ab81ea49b1351cb71` |
| `norman.onnx.json` | `cbb2cac181ae3a1fd09f7a8835b57c545f79df06a3db6212bd643202085afe5c` |

Original artifact URLs:

- https://sfo3.digitaloceanspaces.com/bkmdls/ljspeech.onnx
- https://sfo3.digitaloceanspaces.com/bkmdls/ljspeech.onnx.json
- https://sfo3.digitaloceanspaces.com/bkmdls/norman.onnx
- https://sfo3.digitaloceanspaces.com/bkmdls/norman.onnx.json

## Tools and shipped material

Offline speech production used Piper 1.3.0, ONNX Runtime 1.32.0, and FFmpeg 7.1.5 Vorbis encoding. Piper's engine code is GPL-3.0-or-later; model rights are separately documented by each model author. See https://github.com/OHF-Voice/piper1-gpl/blob/main/docs/LICENSING.md . The engine, ONNX runtime, phonemizer data and model files are not embedded in this mod. The mod includes the resulting recordings, the original scripts/production metadata, and an optional original Python wrapper that uses a separately installed Piper environment only after local configuration.

ONNX telemetry is disabled before import using its documented early `ORT_DISABLE_TELEMETRY=1` environment setting; the API disable call is also applied. Source: https://github.com/microsoft/onnxruntime/blob/main/docs/Privacy.md . The generation script and optional local wrapper contain no download/cloud-speech code.

Speech direction currently uses two released model voices across the authored roles. The manifest identifies the model and pace/pitch values of every clip. The set is synthesized speech with automated technical checks; no human voice-actor session or human listening sign-off is claimed.

## Original instrumental music

`music/exploration.ogg`, `music/danger.ogg` and `music/resolution.ogg` are original procedural synth compositions authored for this project. Their note sequences, oscillators, envelopes, pan and circular delay are fully specified in `tools/story_music_production.py`. They use no external samples or trained music model. `music/manifest.json` records each score, duration, audio hash and measured decoded levels/loop seam.

## Verification and source of truth

- `script.json`: exact exported dialogue text, speaker role and stable event IDs.
- `manifest.json`: speech production recipe, model identity, text/audio hashes and measured duration/levels.
- `music/manifest.json`: original score and instrumental asset metadata.
- `docs/STORY_VOICE_PIPELINE.md`: integration, native NPC binding, optional local renderer and acceptance boundaries.
- `tools/story_voice_production.py --verify` and `tools/story_music_production.py --verify`: decode/hash/coverage/level checks for the committed assets.

Provenance checked 2026-12-03. Alternate resource packs or local models carry their own provenance; this notice applies to the exact committed assets and pinned production dependencies above.
