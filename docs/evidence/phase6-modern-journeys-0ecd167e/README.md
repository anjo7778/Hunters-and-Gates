# Full modern journey: runtime complete, original strict gate FAILED

Executed source **0ecd167e156963dcc1243e7fac1c369b27d8baa6** / tree **2c8e1003b5e841fc1f5bc4dff749a7c0280d696a** equals candidate 0ca29a8f. Powers run **47210930214**, job **144627804838**, completed on 2026-12-03 at 22:56:26 UTC.

The runtime step completed successfully in **65m23s** and the original result records **1,376 checks / 58 captures**, including actual charter, private aircraft and same-world reopen. The following strict step **FAILED**. An independent replay of the unchanged verifier against every original archive member reproduced exit 1 at line 347:

> The passenger native vehicle is absent from the original saved fleet.

## Exact failure and retained proof

The public passenger-flight A320 **-5771424180040760284**, ticket **3b3179d7-756e-4205-890f-8a4568c2c03c**, is absent from both final saved and reopened fleet lists. All other required train/metro/charter leg IDs are present. Saved and reopened fleets are themselves identical, and all five arrived native tickets remain with zero duplicates.

The public flight's 33 travel samples retain the original ID through arrival at tick 45720. The existing forced terminal observation independently sees that live body at the paid destination, stopped with doors open and the ticket ARRIVED. It remains present in charter-wait observation 23 at tick 48694, then is absent in observation 24 at 48795, before the save checkpoint. The original receipt does not record its removal callback. Native depot retirement is a source-supported consistent mechanism; this bundle does not relabel the original strict failure as a pass.

The actual 500-gold reverse charter uses A320 **-3957995326085963608**, boards at 54415 and arrives at 57061. Original private-aircraft records include three paid native aircraft, actual powered plane/helicopter controls and fuel, and retained ownership/components after reopen. The unchanged private-aircraft component validator plus its six required captures passes separately. That component result does not replace the failed whole-journey gate.

Actual reopen records **61 ticks / 3,050 native ms**, wallet 769208, preserved deed, no city-terrain resampling and zero duplicate arrived tickets.

## Contents and limits

Original artifact **15781143975** is **19,187,631 bytes**, SHA256 **41970a0e8494b11b5102d22cf7a620297c2e8d4d2ef8343b0484ee5eb90a4b87**. Its hash, size, all ZIP CRCs, unique safe paths and all 60 member bytes were checked. The full original archive remains outside this repository and in Actions; all 58 PNGs are listed in archive-members.json. This bundle retains eight inspected, unchanged representative PNGs and clearly omits the other 50.

Reports/logs use lossless deterministic gzip with original byte hashes in bundle-manifest.json. The hosted log is the original decoded job-log response, separately identified from ZIP members; its strict-failure excerpt preserves exact original lines. The derived AIR selection preserves complete original JSON values for both AIR wait histories, movement-observation series, samples and alighting fields; the untouched full result is retained too. Source bindings and local stdout/stderr are separate from originals.

Arrival-time native identity and the later save-time fleet are distinct observations. Any revised acceptance contract must retain the actual boarding/arrival body, original fares/routes/platforms/models, finite timetable and motion guards, exact alighting, checkpoint fleet equality, all arrived tickets and private ownership/reopen checks. Cached sample IDs alone do not establish a live arrival body. No same-tick native_riding=false requirement is inferred while exit propagation settles.

Selected hangar imagery is dark; stills do not establish identity, payment, motion continuity or save persistence without the accompanying original records. Human visual acceptance, universal performance and final acceptance are not claimed. This bundle changes no runtime source, ref, fixture deadline, clock, movement or authority rule.
