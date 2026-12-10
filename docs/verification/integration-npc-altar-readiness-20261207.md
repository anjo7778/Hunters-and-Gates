# Original NPC altar chunk readiness

This fixture correction follows unified integration head
`226649b7c32c974fc907a8d2af55724cd9cff8bd`. It is not an accepted integration
or a claim that the corrected original native acquisition has passed.

## Observed refusal

The original [NPC acquisition job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47935795910/job/147036194325)
failed the unchanged 10,000-tick combat bound. The source was
`39850be109ae2184122bc6d3fb6b3c107b7392f3`, the hosted merge of the earlier routing
candidate. Artifact `16122691227` is 729,024 bytes; its downloaded SHA-256 matches
GitHub's digest `6898858d2d01c9ddc898aca0b55097fa45ebd88f4a5f72921621387cf91aae23`.

Its original `npc-altar-ground-route-observation.json` records these facts:

- The lair spans `[4048,96,3939]` through `[4078,109,3969]`.
- One actual remaining original altar is at `[4080.5,97,3952.5]`, in the neighboring
  chunk beyond the room's maximum X chunk.
- At combat ticks 2,722 and 9,984, its native identity and loaded-entity predicates
  return true, but entity ticking returns false and its chunk has no fixture ticket.
- The last route plan reports `no_ready_altars`; all 54 started ground transitions
  completed, with zero invalidations. The fixture retains seven chunks.
- The failed boss still has 738.8434 of 5683.44 health after 99 submitted NPC
  attacks and 75 recorded hits. The native boss death and custody steps did not pass.

The ground-route receipt is 31,771 bytes, SHA-256
`6dd9a6189523d4bc86194216b0ced77829a673f0bb79b01f8ace9e97dfb2e3ca`.
These observations establish a missing fixture ticket for a loaded original
altar. They do not establish that this was the only delay in the failed fight.

## Scoped correction

During the original live boss's combat stage, derive at most four chunks from
its actual native altar references. Both boss and altar must still be the exact
loaded bodies in the original dungeon; removed, foreign, stale and unloaded
references cannot request a chunk. Add those chunks to the existing retained
navigation footprint and acquire them through its unchanged ticket owner and
sixteen-chunk limit. An actual request emits the bounded
`HG_NPC_ORIGINAL_ALTAR_CHUNK_PREPARATION` diagnostic.

Recompute the retained set from current original references. Removed or replaced
altars therefore do not keep fixture-owned tickets unless the ordinary entry,
room, actor or navigation footprint still needs them. After combat, ordinary
navigation no longer retains altar-only chunks; original cleanup releases any
remaining fixture-owned tickets and leaves previously forced chunks untouched.

The original readiness method still requires the native entity-ticking result;
requesting a ticket is never treated as readiness. No clock, native ticking state,
boss, altar, player geometry, collision/ray/reach predicate, damage, ownership,
reward, sixteen-ticket cap, 10,000-tick combat limit or 400-attack bound is replaced.
No extra native test case or synthetic authority is inserted into the original
single-case acquisition contract.

## Verification and remaining gate

The existing 83 focused Python controls for altar ground routes, defense,
acquisition evidence, entrant approaches, cadence and detours pass. `git diff
--check` passes. Those are unchanged strict-reader controls, not execution of
this Java correction. Java compilation and the original complete native
acquisition on this source are still required. The earlier failed artifact
remains failed; the current unified source requires its complete original
Linux/Windows, native and rendered qualification before integration acceptance.
