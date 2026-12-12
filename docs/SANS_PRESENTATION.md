# Judgment supplementary HUD and local audio

The supplementary panel is available for the original player running the adopted Sans ranged profile. Open Monarch controls, choose **General**, then **HUD and local audio**. HUD placement, scale, opacity, visibility and soundtrack choices are saved on that computer. They do not alter the server's combat settings.

The default panel sits at the middle right. **Drag HUD** uses the current GUI scale and saves a normalized position when the mouse is released. Scale ranges from 60% to 150%; opacity ranges from 20% to 100%. The panel adds text and keeps native HP, mana, level, stamina and skill slots with their existing HUD owners.

## What the values mean

- **Blasters/Bones** show the coordinator's occupied weighted points, including reservations, against current earned and actually funded capacity. They are not entity counts.
- **Selected** reports server-acknowledged formation, firing and type choices. **Active formation** reports choices from existing original funded Gaster groups. An automatic setting alone is never presented as an observed deployment.
- **Observed MP change** is the original native bank's change over a complete native second. **Actual regen** separately reports gains observed at the original native regeneration callback, split into base and existing stage recovery. Neither value forecasts cash or pays a cast. Incomplete observations are labelled unavailable or warming.
- **Dodge recovery ready** describes the observed native recovery/action state. A future dodge still needs a legal perceived threat, safe route, payment and native admission.
- **Focus/Karma** appears only for the player's selected, presently visible, loaded lawful target. The packet contains no target name, UUID, coordinates, species or hidden identity.
- **Manifestation**, **Hall**, **Gate** and **Final Verdict** show existing paid-source state or the original earned/learned gate and cooldown. The panel cannot activate a source or unlock a stage.

Snapshots are sent only to the original owner, four times per native second. They expire after two real seconds and are cleared on body, world or connection replacement. Death and disconnect stop local audio immediately. Reading the panel never starts migration, creates a coordinator, changes resources, loads chunks or admits work.

## Use a local soundtrack

1. Put an OGG Vorbis file you provide in the instance's `config/huntersgates-local-audio/` directory.
2. Enter its filename, such as `sans.ogg`, in **Local soundtrack** and enable playback. Playback defaults to off.
3. Choose volume, loop, fade and resume. Minecraft's master and music volume still apply.

Only a simple local `.ogg` filename is accepted. The native streaming sound engine opens that file directly; the mod does not copy it into a resource pack, send it to a server, download a track or include audio in the repository/distribution. A track may be up to 64 MiB, mono or stereo, at 8–192 kHz. Missing/invalid files leave gameplay unchanged and show a local settings message.

One sound instance remains through Manifestation intensity changes and ordinary casts. Deactivation fades it out; death/logout stop it. Optional resume uses the local playback clock, within the current client session, for a later Manifestation activation. Looping reopens the file without retaining the entire track in a marked input buffer. The actual Last Judgment combat attempt plays the local track once, regardless of the normal loop setting; a bounded local attempt history prevents replay on rejoin. No copyrighted audio is supplied.

## Validation scope

Pure tests cover source/attempt lifecycle, no restart on repeated observations, trial anti-replay, local-path bounds, finite settings, independent net/regeneration values and hidden-focus rejection. Native API signatures were checked against the pinned Minecraft/NeoForge sources. Compilation and original native/rendered acceptance remain required before claiming the feature qualified. Rendered checks must include GUI scale 2 with the native SLR/SLS HUD, Epic Fight and the minimap; dragging/resizing/hiding; real funded source transitions; stale/death/rejoin cleanup; and a user-supplied local OGG. No test receipt substitutes for those observations.
