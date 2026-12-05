# Native acquisition: two fresh standalone routes

Two separate fresh native worlds completed the original NPC Authority-fragment and Eternal Aegis acquisition routes. The original strict Authority reader passed; the original Aegis reader and the additional artifact-history reader both passed. These are local working-tree qualifications on the integrated source after `769e2816abcefd108dc9537444a6a5aa592491cc`, not results attributed to that earlier published commit.

The complete machine receipt is [standalone-acceptance.json](evidence/native-acquisition/standalone-acceptance.json). It binds the original source manifests, launch inputs, XML, reader reports, native files and retained failures. The related implementation contracts remain [PHASE6_NPC_UNIQUE_ACQUISITION.md](PHASE6_NPC_UNIQUE_ACQUISITION.md) and [ARTIFACT_CUSTODY_HISTORY.md](ARTIFACT_CUSTODY_HISTORY.md).

## Exact input and original-file checks

| Run | Native process | Original strict readers | Complete retained archive |
| --- | --- | --- | --- |
| `authority-standalone-first` | Exit 0; 66.26 seconds | Authority: pass | 84 files; 17,394,100 original bytes |
| `artifact-history-standalone-second` | Exit 0; 79.08 seconds | Aegis and artifact history: pass | 131 files; 27,313,803 original bytes |

After both runs, a separate read-only inspection rehashed 5,168 source files, 3,915 compiled classes, 1,569 processed resources, all 15 local native provider JARs, 107 classpath files, both argument files for each run, and each launch/classpath argument record. Every input matched its own prelaunch manifest. Every member of both complete archives was independently read in memory and matched its recorded size and SHA-256. No Java process or gameplay replay was used for that inspection.

The broader supporting compilation gate recorded 1,825 passing tests across 336 suites, with no failures, errors, skips or source drift. Its separate source manifest and results are bound in the machine receipt; the two native runs retain their own input manifests and execution results.

## Authority: authentic fragment custody and attunement

The original native route recorded 115 NPC attacks, 93 actual melee hits, 5,285.599216461182 native damage, one death and one fragment drop. The original selected Hunter collected that fragment, returned and consumed it for attunement. Copied-drop, missing-roster and replay controls remained required.

The new companion observation provides direct provenance for this run's fragment removal. At native tick 2918, the exact original drop object was empty, its ledger custody was `STORED`, and the actual removal stack included `NpcAuthorityEscrow.collect` followed by the ordinary NPC escrow tick. At tick 3033 the original saved world-power ledger contained the same fragment identity and native Hunter holder, custody `CONSUMED`, and attunement tick 3033. Its certification value was still `-1`, and there was no complete grant.

**Earned Authority remains `NONE`; post-attunement trials remain pending.** This run does not qualify Partial Authority, Complete Authority, Divine Energy or Ascension. The original test exercises a production codec round trip. Reading its normally saved ledger independently does not turn that into a production disk-reopen or fresh-JVM-resume test.

The controlled player was already outside original pickup overlap when the drop was first observed. The new separation movement/support branch did not execute. The extended 147-point altar fallback also did not execute. Neither unused branch is claimed as runtime-proven or as the cause of success.

## Aegis: one original lineage, use, resale and private history

The Aegis run recorded 112 native NPC attacks, 92 actual damaging hits, 5,218.9757080078125 native damage, one death and one core drop. The same canonical NPC was the first owner. Original escrow consumed the real core and the funded frame; the frame price was 20. The route exercised original NPC ward use, retained its cooldown, then sold and delivered the one original lineage to the connected player. Its final original claim had revision 4, and the final physical inventory and ledger agreed.

The route reopened the original funded/restored escrow, ledger and inventory files through their existing factories in the same JVM, and retained the original replay denials. It does not claim a cold restart or cross-file crash atomicity.

Seven original-save phases retain four private receipts: `CORE_RECOVERED`, `RESTORED`, `AUCTION_SETTLED` and `ESCROW_WITHDRAWN`. Independent decoding confirmed the same unique identity through every claim, the actual native source drop and frame, the real auction payment, and all four exact committed private events in the original Chronicle after its scheduled importer ran. Adoption occurred before discovery; no earlier history was invented.

The bounded movement prerequisite was exercised: 22 readiness waits, a peak of 11 fixture-held chunks, a four-block body-footprint margin and a maximum four-block controlled player movement step. Retained movement rows keep the original live body and require each next footprint chunk to be entity-ready. The observed final helper removal at native tick 2754 came from the original `GateEntryManager.cleanupRaidHelpers` during return. This is distinct from the earlier loss of tracking during approach.

These are controlled route prerequisites. The selected NPC's survival observer cancelled 489 incoming `inWall` or `mob` events; nonwinning helpers were held out of the winning route. The resale threshold was advanced with original Society cycle and commerce owners, explicitly without claiming seven elapsed gameplay days. The run grants neither NPC System access nor God access, and its altar fallback count was zero.

## Retained failures and remaining attribution limits

All earlier originals remain retained and separately hashed. The published `769e281` Authority spawn-observer failure lacks telemetry that could prove an unload; the later residency correction addresses a source-demonstrated risk. The published artifact route's client timeout and late altar geometry observations remain separate facts. The first corrected Authority process ended with exit 137 before final XML, without a gameplay verdict or a proven process-kill cause.

The subsequent failed Authority route removed a nonempty fragment while custody remained `GROUND`, then exhausted the unchanged pickup/return bound. Its receiver and removal cause remain unknown. The successful run's new `NpcAuthorityEscrow.collect` stack applies only to its own exact drop and does not retrospectively identify the failed receiver. The earlier Aegis approach failure did retain a native movement-to-nontracking callback and saved body, which support the narrow footprint/readiness correction.

### Primary retained hashes

| Artifact | SHA-256 |
| --- | --- |
| Authority prelaunch source | `3473b4c5c48367f3a734627cc53884ac7892318093a0da3505dd4565c746e407` |
| Authority reader report | `eb527e828379d53f22e826ab6383af93a54bf9d33399e1db6d979ee6b449ed59` |
| Authority complete archive | `4209dd713c53872607d31d9094911dab39e5b3403c83200c7857359450e78d22` |
| Aegis/history prelaunch source | `0a1172593f46c5f1aa7b723910c170559dba7ffdd3ba7c7e7afe072c53b776aa` |
| Aegis/history reader report | `89a35348667622811a873485772e351ad857335f06dcdb9a207b6c0cdda9f920` |
| Aegis/history complete archive | `1707177bc72659e08ddbd6c1cb710e42d973e403d32c25d71894d23a270280d5` |
| Independent current-input/archive readback | `7afe6c2df69b7f9463edf860e00816f0be8b6dd5ec4e3c8707eff0775f206318` |
