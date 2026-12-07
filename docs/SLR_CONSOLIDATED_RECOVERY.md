# Consolidated SLR gameplay recovery — draft only

This new isolated integration candidate has both frozen reconstruction parents:
- PR #256 head b0cd444646852a18d1f9221ec65df1a980d03a45 (MCA canonical NPC population).
- PR #258 head 019435abec65a0969b31fbf27ed03e41f6903d8d (guarded native SLS screen routing).
- Original common checkpoint PR #248 f8fa32931d3abd50d0ea8ae10e3c504e1e73a71c.

The source is newly composed, not the lost locally tested implementation. Original
test passes are retained on their original commits. No activation or main merge.

## Reconstructed revive query

The historical original-root runtime log from 8e30328b records MCA Crime's
PlayerRevive 2.1.3 probe failing with ClassNotFoundException. The public upstream
1.21.1 Crime compatibility class is visible at
https://github.com/otectus/MCACrime/blob/023566aa6cc602497acfe106a10d8fd0ce4b3906/src/main/java/dev/otectus/mcacrime/compat/ReviveCompat.java .
The PlayerRevive 1.21 source shows its actual bleeding attachment owner and
the helper that can allocate that attachment:
https://github.com/CreativeMD/PlayerRevive/blob/94c790133e9193389a9f14bc901995dc7de789f2/src/main/java/team/creative/playerrevive/server/PlayerReviveServer.java .
These are source references, not proof of the exact locked archive ABI. Hosted
qualification obtains the exact original binaries and requires actual native
query behavior. The new bridge checks the pinned 0.7.9 and 2.1.3 archive hashes,
reflective attachment and boolean method, and the native optional-adapter
config. It reads existing attachment state only, without calling the creating
getter or altering death, restraint, timers, rescue, or law state. The test
calls the actual native crime query on an untouched player, creates native
bleeding through the upstream component fixture, checks immutable NBT and health,
temporarily tests disabled adapters, and observes native recovery. It is
component-level evidence, not an actual damage/rescue/custody journey.

## Combined qualification mechanics

The two shared Gradle/metadata files are explicitly reconciled; no production
pack lock, dependency pins, override hashes, source of payment/progression,
or user save is changed. The reviewed full provider set is ordered Auras,
HunterLife, then nine dependencies. Exact HunterLife archive identity and
provider presence must agree with both retained audit locks. The combined
trial requires explicit both, slrCombinedTrial and mcaPopulationTrial flags,
uses only isolated test launchers, and has its own hash- and policy-keyed
runtime directories. MCA keeps ordinary conversion enabled in the isolated
configuration. Existing candidate version/size/SHA guards remain mandatory.

The matrix preserves original native test identities and family evidence,
full rendered verifier, native input/visibility proofs and separate original
Wukong workflow. Combined runs require all independent profiles, both System
presentation configurations and original staff workflow. A failure blocks
combined acceptance; the per-profile verifier cannot promote a pack or claim
complete HunterLife gameplay.

## Unresolved gameplay (do not claim complete)

The exact proprietary HunterLife JAR is not available in this local container.
A bounded hosted signature inventory authenticates the official archive and
records candidate classes and JVM declarations for the missing companion,
phone, relationship and rescue adapters; no donor binaries or method bodies
are published. Actual gift/paid-duty ownership, native phone contact routing,
presence recreation, downed-state persistence, actual damage/rescue/custody,
ordinary physical MCA conversion and actual save/reopen/restart require source
changes and named gameplay acceptance. The reconstructed System route still
needs native ABI and actual key acceptance, including post-Architect eligibility.
Custom Monarch aura mapping is not implemented; original Auras vessel identity
must stay authoritative. Dungeon Expansion and Forgeworks require their
approved owner boundaries and complete combined gameplay qualification.
All previous PR heads and their ongoing CI remain intact.
