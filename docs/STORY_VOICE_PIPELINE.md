# Story speech, subtitles and original music

For the player route, journal controls, campaign scope and starting-era behavior, see [Story, eras and temples](STORY_ERA_VOICE_PLAN.md). This document covers the delivered audio, local configuration and production evidence.

## Delivered audio

The story now includes **65 original English dialogue recordings across 27 scenes**, totaling **397.642 seconds**. These are actual mono 24 kHz Vorbis files, with streamed sound events, an exported script, and a measured manifest. They cover the four starting-era introductions, the existing progression journal and all approach variants, seven expedition chapter briefings, three endings, and six lines spoken through interactions with the actual Mara, Ivo and Sera actors.

The recordings were produced offline with two released neural voice models, LJSpeech and Norman, with profile-specific pacing and pitch. The packaged delivery needs no Python, model, account, paid service or internet connection. Its 65 OGG files occupy 2,807,747 bytes. The four used role profiles are narrator (58 lines), System (one), association (two), and expedition lead (four). The catalog also reserves an Architect profile, which does not impersonate the dependency's native Architect.

Three original instrumental synth loops accompany the owned expedition presentation:

| Sound event | Title and style | Length |
| --- | --- | --- |
| `huntersgates:story.music.exploration` | An Open Road — quiet pads and glass-like plucked melody | 24.0 seconds |
| `huntersgates:story.music.danger` | At the Boundary — restrained low pulse and unresolved harmony | 19.2 seconds |
| `huntersgates:story.music.resolution` | The Return Path — warm pads and a bell response | 24.0 seconds |

The original score, oscillator synthesis, envelopes, panning and circular delay are in `tools/story_music_production.py`. These stereo 24 kHz Vorbis loops contain no borrowed samples or soundtrack material. Their manifest records notes, tempo, exact length, audio hash, levels and decoded loop-boundary measurements. The owned story director selects and fades these cues; the native dungeon keeps its own music and cinematic lifecycle.

Technical verification decoded every recording and loop, checked exact content/resource/hash coverage, measured duration, and rejected silent or clipped speech. Music checks also measure the decoded loop seam. These are technical acceptance results; they do not constitute a human performance, pronunciation or listening review.

## Playback and client controls

`StoryClient` registers `StoryVoiceClient` at client login. Registration is idempotent. Dedicated-server code must not load the client adapter. New installations enable packaged story audio; a previously stored user preference remains authoritative. Full subtitles are always available, including when audio is muted, missing, unsupported or still preparing.

In **Story > Dialogue**, use **Replay line**, **Earlier line** or **Next line** to hear a line, and **Audio: on/off** to save the speech preference. **Watch scene** adds the available world camera presentation; **Return**, Escape and **Next line / Finish scene** keep it skippable. The **Campaign lines / Journal lines** control selects which conversation is shown. Minecraft's Voice/Speech and Music sliders separately control speech and the original score. The journal's speech toggle does not mute all game music.

Opening Dialogue or changing between **Campaign lines** and **Journal lines** shows text without starting speech. Select **Replay line** to start the displayed recording; **Earlier line** and **Next line** select and play their respective lines. Turning audio back on does not restart an interrupted line. In a watched scene, **Auto: off** stops automatic line advancement, while **Next line / Finish scene** still lets you skip. Interacting with a living nearby campaign companion starts that actor's private spoken conversation and subtitles without requiring the journal to be open. With no menu open, keep the HUD visible to see its subtitle panel.

Explicit line playback uses:

```java
StoryVoiceClient.playPrivate(sceneId, lineId, playbackRevision,
        speakerName, exactSubtitle, "huntersgates:narrator",
        "huntersgates:story." + sceneId + "." + lineId);
```

A replay or next-line action increments the scene's local playback revision. Refreshing a journal, receiving a progress reply or reconnecting does not start speech. The stable event ID lets a resource pack replace a recording without changing server code. Distinct approach texts have distinct `_bold`, `_cautious` and `_undecided` line IDs.

`VoiceAssetIndex` matches the exact subtitle SHA-256 and profile against the bundled manifest before selecting an indexed recording. A changed script does not play an older mismatched line. It supplies measured clip lengths with a short presentation margin. The previous 6–40 second text-only cutoff is removed for recorded speech: the adapter also observes its own native `SoundManager` instance and retains a cue while that instance plays. This supports longer replacement clips and remains bounded by a three-minute watchdog. A silent/text-only line retains its finite reading duration.

`cancelScene(sceneId)` and `clear()` stop owned speech and pending local synthesis immediately. World changes, disconnects and a changed local player identity clear the state. The native handoff cancels this presentation before the installed dungeon cinematic takes ownership. The adapter never calls a global stop-all, broadcasts dialogue, awards progress or controls a camera.

The sound is client-local, relative and nonpositional. Minecraft's `VOICE` category and the selected application-channel multiplier both apply. The available channels are `DIALOGUE`, `SYSTEM`, `BROADCAST` and `COMBAT`; this adapter currently dispatches private speech only. System cues require exactly one private recipient. Story screens draw their own speaker and text; the voice adapter draws a paged subtitle panel only when no screen is open and the HUD is visible.

The following public probes let a cinematic director and client acceptance fixture observe actual ownership:

- `durationTicks(soundId, subtitle)` returns the reading/measured recording duration.
- `isPlayingAudio()` observes the owned native sound instance.
- `isPreparingAudio()` covers a bounded optional local synthesis request, including completion awaiting consumption by the client thread.
- `playback()` exposes scene, line, revision, resolution status, selected sound identity, recording duration, elapsed audio ticks, current native activity and whether native activity has been observed.
- `currentSubtitle()` exposes the exact speaker/text and resolution state.

The director waits for both preparation and actual owned playback when necessary. Audio settings use `isAudioEnabled()`, `setAudioEnabled`, `volume(channel)` and `setVolume`. Preferences are in the normal config directory at `huntersgates-story-voice.properties`, with finite gains from zero to one. Writes use a temporary file and atomic replacement when supported. These preferences contain no player or world identity. Muting stops audio while retaining text; a nonzero gain change applies to the next line.

## Persistent native NPC voices

`NativeNpcVoices.bind(Entity, Collection<String>)` explicitly binds a real server-side living entity, including native SLR `HunterEntity` and ordinary `Villager`, to one approved profile. Players are excluded. The selected ID, schema and actual native UUID are stored in the entity's own persistent NBT and survive normal entity serialization. An existing record is retained even if candidates or catalog order change. A mismatched UUID, malformed record or future schema is left intact and does not produce speech. An unknown but well-formed old profile remains saved and falls back to text.

`CampaignQuestService` calls this adapter after successfully adding actual expedition actors and when resuming those actors. Interaction dialogue is formed only from the real living actor in the player's owned room; the display speaker name comes from that entity and the profile comes from `NativeNpcVoices.profile`. Fixed role candidates match the packaged recordings. This wires the three original expedition actors; it does not claim that every pre-existing city NPC conversation has acquired a recorded performance.

`VoiceAssignments` retains the pure deterministic selection/save contract. `VoiceCacheKey` includes profile, provider, model identity, engine/recipe version, locale and normalized spoken text in length-prefixed SHA-256 input. Punctuation changes affect the key; equivalent Unicode and language-tag forms normalize consistently.

## Optional local dynamic speech — implemented, default off

A line without a matching recording can now be synthesized locally after the client owner explicitly configures a compatible Python/Piper installation and licensed model. This is an executable adapter, not a placeholder provider declaration. `LocalPiperSpeech` runs a bounded subprocess, validates its actual WAV output, publishes completed cache entries, and `LocalSpeechSound` supplies PCM through NeoForge's `SoundInstance.getStream` hook. Native `SoundManager` playback, voice gain, interruption and subtitle fallback remain the same as packaged clips. No resource-pack reload or separate audio mixer is needed.

The wrapper is loaded from the mod's trusted classpath at `huntersgates/local_piper.py`, never from a server-supplied resource pack. Interpreter and model paths come only from the client's local configuration; scene packets supply bounded text and profile IDs. Commands use separate process arguments and stdin, with no shell. No code downloads an engine or model, contacts a speech service, or falls back to a paid provider.

Create `config/huntersgates-local-voice.properties` with local absolute paths, then reconnect:

```properties
enabled=true
python=/absolute/path/to/python
pythonPath=/absolute/path/to/optional/isolated/site-packages
model=/absolute/path/to/reviewed-voice.onnx
locale=en-US
# Optional role overrides; each model needs its adjacent .onnx.json file.
# model.expedition_lead=/absolute/path/to/another-reviewed-voice.onnx
# model.association=/absolute/path/to/another-reviewed-voice.onnx
```

Omit `pythonPath` when Piper is already installed in that interpreter's environment. The tested compatibility target is **piper-tts 1.3.0**. The wrapper checks that version and otherwise keeps the line as subtitles. The renderer and its model are user-provided dependencies and are not bundled into the game mod. Review the exact model's provenance and license when selecting an alternative. The configured language must match the line's requested locale; packaged English coverage is unchanged by this option.

The subprocess has one worker, at most three outstanding jobs, two ONNX inference threads and a 30-second deadline. WAV acceptance requires nonsilent mono PCM16, a sample rate from 8–48 kHz, no more than 90 seconds, and a bounded file size. Completed output is streamed through native Minecraft audio; malformed, missing, failed or expired output stays readable as text. Closing or skipping cancels outstanding work, kills an active owned process, and prevents its later result from restarting the line.

The cache is confined to `huntersgates-voice-cache` in the client game directory, at most 32 completed WAV entries and 64 MiB. A content key incorporates hashes of the exact model bytes, model config and renderer script in addition to profile/locale/text/version. Completed entries are committed atomically when supported; invalid cached PCM is regenerated. There is no saved player/world assignment in this audio cache.

Both offline production and the optional runtime wrapper set Microsoft's documented `ORT_DISABLE_TELEMETRY=1` **before importing ONNX Runtime**, and also disable telemetry through its API. This prevents creation of the 1DS uploader, telemetry events and persistent device identifier in the reviewed ONNX build. The subprocess receives a minimal environment with these settings and bounded numerical-library thread counts.

## Audio source and reproduction records

The script in `assets/huntersgates/sounds/story/script.json` is exported from the actual Java catalogs by `tools/StoryVoiceExport.java`, including finite branch variants and `CampaignQuestCatalog.scenes()`. It does not duplicate a manually maintained screenplay. `VoiceAssetsTest` independently checks the packaged recordings against the actual catalog states, making an unrecorded text edit fail the coverage test.

`tools/story_voice_production.py` verifies the exact approved model/config hashes before producing mono OGG. It records model identity, role direction, engine version, text hash, file hash, duration and decoded level measurements. Production uses a post-resample limiter to leave Vorbis decoding headroom. Incremental reuse requires the same script, profile, model, direction and production recipe. Existing unrelated sound events remain unchanged.

To verify the committed assets without a model or Piper installation:

```sh
python tools/story_voice_production.py --verify
python tools/story_music_production.py --verify
```

Verification requires FFmpeg/ffprobe. Reproduction additionally requires the reviewed local model bytes and isolated Piper environment:

```sh
python tools/story_voice_production.py --script exported-script.json \
  --model-dir /absolute/model-directory --runtime /absolute/python-packages
python tools/story_music_production.py
```

Speech was produced with Piper 1.3.0 / ONNX Runtime 1.32.0 and FFmpeg 7.1.5. Music uses original NumPy oscillator synthesis and FFmpeg Vorbis encoding. The exact model sources/hashes and attribution are in the bundled `sounds/story/NOTICE.md` and machine-readable manifest. Only generated recordings and original production code are included; the engine and ONNX model files are external production dependencies.

The canonical provenance catalog in `powers/shared/assets.json` records all 72 story asset files: 65 speech clips, three music loops and four script/manifest/notice files. The aggregate `asset-library/manifest.json` is generated from that catalog. The bundled original-audio notice is also copied verbatim to `asset-library/licenses/Story-Original.txt` and `META-INF/licenses/Story-Original.txt`.

`tools/story_asset_paths.py` fixes the reviewed inventory independently of the audio manifests. Asset verification checks the exact files, sound-event targets, script text/profile hashes, audio hashes and notice copies. Release validation admits only those reviewed story paths and the exact hash-pinned local renderer wrapper. Additional recordings, model files, arbitrary metadata or executable helpers require an explicit reviewed change; the package does not gain permission to bundle an entire new directory.

## Verification boundaries

Initial component verification recorded **31 passing Java tests with no skips**: cue audience/queue rules, stable identities/cache keys, full authored-script/audio coverage, asset hash/event integrity, measured durations, preservation past the former cutoff, skip/watchdog behavior, validated PCM parsing and default-off local configuration. That historical component count is not a statement that the current combined hosted acceptance gates have completed.

The native voice/client classes compile against Minecraft 1.21.1 / NeoForge 21.1.259. `StoryVoiceGameTests` adds actual HunterEntity and Villager save/reload, wrong-UUID rejection and future/unknown-record preservation checks for the combined native test run.

A real Java-to-Piper integration invocation generated a new 5.828-second, 22,050 Hz PCM phrase, decoded it with the production validator, hit the completed cache on the next request, and verified pending cancellation. `tools/VerifyLocalSpeech.java` reproduces that check with explicitly supplied local settings/cache paths. This proves actual local synthesis and cache/cancellation. Native sound activity in the rendered client, PCM streaming, skip/mute, journal layout and cinematic coexistence still require the separate rendered acceptance result. Source compilation and standalone synthesis are not that result.

The recovered asset/provenance and release-contract changes passed the three focused Python suites (`test_assets.py`, `test_asset_library.py`, and `test_power_release.py`): 62 tests with no failures, errors or skips. The derived asset-library generator check also passed. These checks establish packaging and provenance integrity; full native, fresh-world and rendered acceptance remain separate release requirements.

## Primary references

Verified 2026-12-03:

- [NeoForge 1.21.1 sounds](https://docs.neoforged.net/docs/1.21.1/resources/client/sounds/) — resource sound definitions, OGG, streaming, positional and local playback.
- [NeoForge 1.21.1 SoundInstance patch](https://github.com/neoforged/NeoForge/blob/1.21.1/patches/net/minecraft/client/resources/sounds/SoundInstance.java.patch) — native custom audio-stream hook; the exact mapped dependency was also inspected and compiled.
- [Bryce Beattie's original Piper model releases](https://brycebeattie.com/files/tts/) — LJSpeech high and Norman release descriptions, trained-from-scratch provenance and the author's public-domain declaration.
- [LJ Speech dataset](https://keithito.com/LJ-Speech-Dataset/) — source recording/text/alignment provenance and public-domain declaration.
- [Piper licensing](https://github.com/OHF-Voice/piper1-gpl/blob/main/docs/LICENSING.md) — GPL-3.0-or-later engine and separate model/training-lineage review.
- [Piper 1.3.0 release](https://github.com/OHF-Voice/piper1-gpl/releases/tag/v1.3.0) — the compatibility version used here.
- [ONNX Runtime privacy and disabling telemetry](https://github.com/microsoft/onnxruntime/blob/main/docs/Privacy.md) — early environment switch and uploader/device-identity behavior.
- [ONNX Runtime Python API](https://onnxruntime.ai/docs/api/python/api_summary.html) — session/thread settings and `disable_telemetry_events()`.
