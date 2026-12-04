# Original native boss-room retention correction

This is a test-only source candidate against final head 7bffa218beb0731a061711d7f33fb78bca28f635 and its actual a4ddbb22b94804cec30a58550c6896834d661e34 test merge. It has not been compiled or run.

## Observed defect and limits

The current Windows preflight original records the held first native boss object removed with UNLOADED_TO_CHUNK, while the selected loaded object has the same UUID, provenance, position and full health but a different reference and loadedFromDisk=true. The unchanged original-object guard correctly refuses that replacement. Original payload89beae326210fd217f56b578a8958dd416f0f228 and complete log24345160e05a3e76a04f154a456ba42daf66d861 retain these facts.

The original source waits for entry and NPC readiness before pinning the authored lair. The earlier native generation callback already has the successful saved room. The failure does not record the exact ticket-removal call stack, and this candidate does not claim to reconstruct it. The adjacent unloaded-admission negative-control log prints the home gate removal reason; it is not a boss-unload instruction. Linux combat/altar and CORE's independently recovered live-target pickup refusal remain separate.

## Change

A five-file GameTest-only delta registers the exact current fresh fixture after its existing setup and passive spawn observer. A property-gated test mixin runs at the TAIL of the existing first-party NativeExpansionOutcrops.generated callback. It matches the identical gate, server, dungeon and single held entrant to the successful native result and existing saved instance, then resolves the same one authored boss room used by stage2.

Only that original room's inclusive chunk footprint passes through the existing force method and tickets map. Its sixteen-ticket refusal and prior-forced-state cleanup are unchanged. The current observed room is nine chunks. No area around the room, alternate room, native actor, boss replacement, timer or movement is added.

Later stage2 performs all original entry, deposit, room, encounter and force operations. One additional assertion compares the captured successful-generation UUID and seed, authored room ID and structure text, and all six room-bound coordinates. The snapshot retains immutable values. Native saved-record reference continuity is not established by the preserved source excerpts and is not assumed. The complete stage3 original-object/provenance/full-health guard and its finally-preserved assertion are byte-identical.

The one-shot registration is consumed before force can run existing chunk work. Any fixture RuntimeException is raised at the original stage2 tick/close boundary. Close clears a still-armed registration and the new retained value snapshot on every normal fixture cleanup path. No fatal Error recovery is promised.

## Why TAIL

Native generation and the original outcrop callback finish their existing work first; the same native result then returns to the original entry task. HEAD would pin before the existing placement callback. TAIL therefore preserves that callback's work and catch behavior while moving fixture custody before the later entry/readiness wait. This source ordering does not establish that no earlier nested native task or spawn has occurred. The original-object guard remains mandatory if a future run exposes another boundary.

## Optional-profile isolation

The new mixin's NativeSociety*GameTests filename matches the existing withoutSociety compile exclusion. The config requires hunter_society and slrdungeons; its plugin reads only the two existing literal genuine-acquisition properties, without importing the fixture. Missing-Society compilation and runtime isolation remain actual qualification gates. No build/provider filter or production file changes.

## Evidence and verification

The native callback emits one bounded HG_GOD_ORIGINAL_LAIR_RETAINED receipt with matched original references, selected chunk prior states, cached fixture times and at most eight already-held original boss rows. It has the existing 8192-character total and 512-character per-line caps. Formatting failure reports unavailable without changing retention. The unchanged collector has a2MiB tail and may scrub UUIDs; no missing record is interpreted as success.

All13 unified hunks reconstruct and reverse the complete files in V8. Complete original observer and stage3 regions, force ownership and later native operations are preserved. The authored delta reverses to the earlier f3bcee draft; that draft remains separate evidence and is superseded only for this added correlation. The complete original-boss reference guard remains mandatory. A conservative sixteen-chunk/eight-body JSON example is4225bytes; actual Java serialization still enforces its own cap. No Java/JVM/Gradle/Mixin execution, new native run, original ZIP request, source ref or launch occurred.

Files in the final handoff bind the exact source manifest, patch, original Windows evidence, existing callback/API declarations, optional-profile proof and independent reviews. Hosted compilation and original native acceptance remain pending.
