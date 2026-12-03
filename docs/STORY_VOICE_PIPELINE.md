# Story voice and subtitles

## Scope and honest status

This source adds private story-line playback, readable subtitles, persistent client volume preferences, and a bounded presentation queue. It supplies a stable NPC voice-assignment save contract and deterministic content keys for a future speech cache. It does not install Piper, download voice models, create a synthetic voice cast, or claim all city NPC conversations are voiced.

The first playback implementation uses optional sound events already present in a player's loaded resource packs. An authored line without a matching recording is presented as text. Muting, unavailable clips, skipping a scene, and closing the journal do not grant, remove, or block server-side story progression.

The eight production voice classes, including the native client adapter, compiled with JDK 21 against the cached mapped Minecraft 1.21.1 / NeoForge 21.1.259 classes. All 22 focused VoiceRulesTest JUnit tests passed with no skips. The combined story sources and actual journal screen/theme sources also compile against the cached native classes and baseline addon classes. These focused checks are not the full addon build or a native Minecraft launch. The exact combined branch must still demonstrate correct private audio, UI layout, cancellation, volume persistence, and coexistence with the installed cinematic engine in Minecraft.

## Existing dependency ownership

The pinned slrdungeons-0.34.1-beta.jar was inspected during this work. It already contains Architect/Statue dialogue, English/French System acquisition and activation clips, narrative playback, music, and Architect cinematics. Examples of existing resource IDs are slrdungeons:system_voice_acquired_en and slrdungeons:system_voice_activated_en, with corresponding _fr variants.

Those installed resources and native cinematic owners remain in their own mod. This change does not copy audio out of that dependency, infer redistribution permission, replace a cinematic camera, or replay acquisition audio merely because someone opens a journal. A dependency's later Architect return trial must not be mistaken for the player's initial acquisition scene.

## Integration API

StoryClient calls StoryVoiceClient.register() during client login. Registration is idempotent, and logout clears playback without adding duplicate listeners on the next connection. This class must remain client-only and must not be loaded on a dedicated server.

Explicit journal playback calls:

    StoryVoiceClient.playPrivate(
        "huntersgates:opening", "line_1", playbackRevision,
        "Expedition leader", localizedLine,
        "huntersgates:expedition_lead", optionalSoundId);

Use an empty optionalSoundId for an unrecorded line. A new explicit replay or next-line selection should increase playbackRevision for that scene. A duplicate scene/line/revision is intentionally suppressed. Refreshing the journal or receiving a status update must not trigger playback.

Optional recordings currently share the line's text-derived playback window, clamped to 120–800 client ticks (normally 6–40 seconds). The adapter stops its audio instance when that window ends, so longer clips can be cut short. Production voice acceptance must check each recording against that timing; this implementation does not read explicit recording-duration metadata.

Call cancelScene(sceneId) when the story screen closes or a scene is skipped. clear() cancels all of this adapter's speech. Disconnects, world changes, and a changed local player identity also clear playback. Only this adapter's own SoundInstance is stopped; native music, other dialogue, and sound effects remain under their existing owners.

currentSubtitle() exposes the speaker, exact subtitle text, selected sound ID if present, and resolution status. Story screens render their own text. The adapter renders a paged in-world subtitle panel only when no screen is open and the HUD is visible.

Private audio uses a client-local SoundInstance with no attenuation and relative coordinates. It is not emitted through Level.playSound or broadcast to surrounding players. The native VOICE sound category and this adapter's per-channel multiplier both apply. Full dialogue text is independent of the player's Minecraft sound-subtitle toggle.

## Cue and queue rules

VoiceCue is an immutable, bounded presentation record. It includes scene/line/revision identity, speaker and subtitle, locale, voice profile, optional resource ID, explicit recipients, channel, priority, expiration, reading duration, and interruption permission.

The four channels are DIALOGUE, SYSTEM, BROADCAST, and COMBAT. These are application-level multipliers, not newly registered vanilla SoundSource enum members. SYSTEM requires a PRIVATE audience with exactly one recipient. PARTY and NEARBY are contracts for future dispatchers; their recipient sets must already have been resolved by the server. This native adapter currently exposes private playback only.

VoicePlaybackQueue limits pending work to 16 lines by default, remembered line identities to 256, and remembered scene revisions to 64. Admission checks the recipient before changing state. Repeated identities, old scene revisions, and expired lines are rejected. Capacity rejection does not consume a line identity, so a later retry can succeed. A newer revision replaces the old version of the same scene; higher-priority speech can interrupt an interruptible active line.

Cancelled identities remain remembered until their bounded history expires, preventing delayed packets from restarting the same line. Nothing in the queue changes gameplay or reports a successful objective.

## Stable voice identities and cache contract

VoiceCatalog describes identities and provider/model/version references. The five initial profile IDs are:

- huntersgates:narrator
- huntersgates:system
- huntersgates:architect
- huntersgates:expedition_lead
- huntersgates:association

These are routing identities; they are not five newly generated recordings. Resource existence is checked separately. The journal projects stable sound IDs of the form huntersgates:story.SCENE.LINE, so a matching resource pack can supply recordings without changing server code. The narrator/system labels in the authored catalog are mapped to namespaced profile IDs during projection.

VoiceAssignments assigns a profile from a sorted candidate set using the world seed and NPC UUID, then retains the chosen ID. Its immutable snapshot/restore contract is ready for the owning NPC save domain to persist. Adding a profile, changing a name, changing candidate order, or removing an old profile must not reroll an existing assignment. Unknown restored IDs remain intact and resolve to subtitles if unavailable. The assignment ledger is not yet connected to native NPC save data; current journal dialogue uses explicit voice-role profiles.

VoiceCacheKey includes provider, model, version, profile identity and locale, requested locale, and normalized spoken text in length-prefixed SHA-256 input. Unicode normalization and equivalent language-tag spellings are canonicalized; punctuation and meaningful whitespace remain significant. This is a content key contract, not an implemented runtime TTS cache. A future cache must also bound storage, commit completed files atomically, cancel expired requests, and version any speaking parameters or pronunciation dictionaries.

## Client controls

StoryVoiceClient exposes isAudioEnabled() (also audioEnabled()), setAudioEnabled(boolean), volume(channel), and setVolume(channel, value). Audio defaults to disabled, with subtitles available. No world or player identity is persisted in these client preferences. Settings are stored in the user's normal config directory as huntersgates-story-voice.properties. Values must be finite and between 0 and 1. Loading a missing or malformed setting retains a usable default.

Muting stops the currently playing owned clip while keeping subtitle text. Nonzero gain changes apply to the next line. Settings writes use a temporary file and atomic replacement when supported. A settings I/O failure leaves gameplay operational.

## Optional future local synthesis

The maintained Piper engine is OHF-Voice/piper1-gpl; the earlier rhasspy/piper repository is archived and redirects development. Current Piper documentation identifies its engine as GPL-3.0-or-later and distinguishes engine licensing from voice-model provenance. A selected voice needs its exact MODEL_CARD and training lineage reviewed; engine availability alone grants no blanket redistribution rights.

Piper's documented CLI/Python API emits WAV/PCM. Minecraft's documented resource sound path expects OGG. A future local adapter therefore needs an implemented PCM audio stream or conversion/cache path, asynchronous bounded work, and actual playback/performance acceptance. Declaring a provider named piper currently returns UNSUPPORTED_PROVIDER. No external process, network call, model download, or cloud fallback is launched.

A production voice pass can use original recordings, properly licensed generated recordings, or an approved local model. There is no paid runtime dependency. Current ElevenLabs billing documentation distinguishes paid commercial output rights from free noncommercial use with attribution; this change neither acquires a plan nor assumes rights to a particular voice.

Lip synchronization and adaptive music are separate presentation work. Accurate lip synchronization needs compatible facial rigs and timing data. Native dungeon cinematics/music already present in dependencies should retain their own lifecycle.

## Primary references

Checked 2026-12-03:

- [NeoForge 1.21.1 sound registration and playback](https://docs.neoforged.net/docs/1.21.1/resources/client/sounds/) — OGG resources, mono positional attenuation, sound-event definitions, long-clip streaming, and local versus broadcast playback.
- [Archived Piper repository README](https://github.com/rhasspy/piper/blob/master/README.md) — development moved to OHF-Voice.
- [Piper voice licensing](https://github.com/OHF-Voice/piper1-gpl/blob/main/docs/LICENSING.md) — engine license and distinct voice-model provenance/redistribution considerations.
- [Piper Python API](https://github.com/OHF-Voice/piper1-gpl/blob/main/docs/API_PYTHON.md) — WAV synthesis and current piper_tts module naming.
- [Piper CLI](https://github.com/OHF-Voice/piper1-gpl/blob/main/docs/CLI.md) — WAV output and repeated model-loading cost.
- [ElevenLabs billing and output license distinctions](https://elevenlabs.io/docs/overview/administration/billing) — paid/free output usage distinctions.
- [ElevenLabs terms](https://elevenlabs.io/terms-of-use) — service and output terms.

## Required acceptance before claiming a full voice feature

The focused tests cover audience rejection, immutable recipients, duplicate suppression, scene cancellation and revision replacement, priority, capacity, expiration, clock changes, overflow, stable save/restore identities, content keys, mute/missing-clip fallback, and unsupported providers. The native adapter must additionally be checked in Minecraft with an actual matching clip, a missing clip, volume changes and reload, explicit scene skip/close, disconnect/rejoin, and the existing native cinematic running. No helper test substitutes for those client checks.
