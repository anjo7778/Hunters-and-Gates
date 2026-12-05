# Prospective local porter learning

This optional source lets an existing, publicly registered NPC porter learn from
new local collection of genuinely produced guild mining cargo. It uses the
porter's existing native growth owner and the original Life work checkpoint.
It does not create another inventory, XP balance, shipment ledger, profession
counter, talent discipline or level curve.

## Owner controls

The option starts off and is independent of autonomous mining and NPC growth.
The existing world owner or server administrator may use:

```text
/hunterevolution npc_logistics enable
/hunterevolution npc_logistics disable
/hunterevolution status
```

An award also requires the existing NPC growth option, the original native
dynamic progression settings and a healthy, already adopted continuation for
that exact NPC. Enabling this option neither enrolls an actor nor scans old
work, cargo, XP or profession totals. Autonomous mining's original policy and
paid admission remain separate; installing or enabling mining does not enable
local learning.

Status distinguishes never adopted, enabled for new local deliveries, and
paused after adoption. A paused new delivery still completes its original
resource transfer and professional work. When the porter already has a healthy
continuation, its new learning receipt is consumed without XP. Enabling later
cannot turn that completed work into an award. Missing, legacy, unreadable or
foreign growth profiles are left alone, and the native work may still finish.

## What qualifies

The existing bounded Life cursor must visit the same original active, idle,
uninjured, living NPC with a current public PORTER duty, lawful country and
residence, current native guild membership and a real current Hunter body. The
original gate must be physically nearby, visible, lawful, owned by that guild,
and available under the existing security, raid and journey rules.

The original freight service must select its direct local fallback. A blocked
freight request, parcel dispatch or parcel in transit does not qualify. The
local path then requires all of the following in the same server-thread call:

1. The original `GateMiningOperation` contains actual native crystal cargo.
2. `GuildStorageManager.insert` inserts a measured positive quantity into the
   original guild storage or its original linked containers.
3. The exact same quantity is debited from that original operation.
4. The original `LifeState.recordProfessionalWork` successfully commits this
   porter's new work cycle.
5. The same current profile, body, services, Life person, native guild and
   member, financial owner, operation and gate still authorize the completion.

Each check uses the existing gate scanner again for that exact bound gate,
including its actual distance, line of sight and native rank. A different nearby
gate cannot substitute after a native container callback changes the scene.

An observed replacement invalidates that transient authority permanently;
restoring its UUID or object later in the call cannot revive it. The public
generic transfer helper, player-operated collection, extraction itself, idle
inspection and historical counters cannot publish a learning completion.

Only the exact original E-through-S crystal mappings are supported. Exceptional
gate ranks are not silently clamped to S crystals for learning. Original native
operation completion may clear its session cycle to `-1`; that terminal native
value is preserved rather than treated as a new session.

## Amount and persistence

The provisional raw amount is `min(7, delivered crystals)`, at most once per
eligible original work cycle. This is authored conservative tuning, not measured
population balance. Seven is one quarter of the pinned minimum 28-XP lesson.
The actor's frozen original base learning rate scales that one amount through
the existing exact native quadratic curve. Fractions remain in the same growth
owner. For example, one crystal at 854 permille contributes 0 whole XP and 854
fractional units; it does not round up or lose the fraction.

The completion changes neither training/raid/win counters nor public rank,
discipline talents, medical receipts, System progress or a player's state. A
level transition occurs only if the ordinary cumulative XP threshold is met.
Native primitive level and XP remain compatibility projections of the same
canonical progress.

The existing policy adopts strict schema 7 only after an explicit first enable;
older canonical schemas 1–6 keep their previous behavior and optional fields.
Existing growth data keeps its previous canonical encoding until a real local
completion is consumed. That completion adopts continuation schema 4 and stores
one bounded last-source receipt with the original actor/body/guild/gate IDs,
native clock and work checkpoints, rank and item, quantity offered and delivered,
both custody deltas, reserve/session observations and original treasury balance.
Unknown fields, versions, primitive types, conflicting identities or impossible
conservation preserve the original raw growth record through existing quarantine.

The growth receipt, Life checkpoint and operation debit share the original
Society save owner. Guild inventory and linked containers retain their original
separate save owners. The change prevents replay during ordinary calls and
completed native saves/factory reloads. It does not add a multi-file crash-atomic
transaction or promise recovery from arbitrary partial-world rollback.

## Qualification scope

The three new native selectors are:

```text
realPaidLocalPorterWorkUsesOneNativeXpOwnerAndFileReceipt
pausedLocalPorterWorkStaysConsumedBeforeAFreshPaidBatch
localPorterEvidenceRejectsReplacedOwnersAndPublicTransfer
```

They use an explicitly configured finite original NPC guild and its existing
four-member team, real paid claims, original portal and Hunter factories, public
professions, ordinary stone occupying native storage, and a disclosed stone
enclosure. No crystal stock, extraction timestamp, delivery receipt, work award
or XP is assigned. Each positive batch waits its genuine 6,000 native ticks for
the unchanged paid producer. Original presence dematerializes the headless
porter; a genuinely connected unrelated observer joins only after production
and original presence rematerializes the current body. Moving the same ordinary
stone into a real chest creates local capacity without creating cargo.

After production, one disclosed original `nextSimulationCycle` call lets the
ordinary Life cursor reach the actual porter. This tests the real consumer and
its original work gate; it does not qualify a natural 24,000-tick Society
scheduling interval. The paused case consumes a real first paid batch, enables
learning without replaying it, and waits another real paid interval at a fresh
gate before a later completion may earn. The guard case stages read-only lease
contexts by reflection solely for replacement/absence/quarantine negatives; it
constructs no positive completion or work receipt.
Its physical negative controls move the same actual body outside the original
range and place a bounded, restored block obstruction, observe the real scanner
denial, then restore the scene and require the old scope to remain invalid.

The positive and paused cases use actual native saves, drain the original IO
worker, reopen the original Society factory, restore the same-ID actor and
original service snapshot after stopping the old mining session, and observe
later ordinary ticks plus duplicate work observation. This is a file-reopen
test, not a second JVM. The separately qualified four-JVM mining no-XP harness
and reader remain unchanged.

`tools/verify_local_logistics_growth.py` independently decodes each captured
original `level.dat`, Society/Guild/policy SavedData, chest chunk, entity region
and connected observer file. It checks original payment, finite output, physical
identity, Life receipt, inventory/chest conservation, canonical XP/fraction and
replay denial. It rejects success logs without those original files and rejects
unobserved restart or natural-cycle claims. Reader unit controls use synthetic
values only to test rejection and arithmetic; they are not gameplay evidence.

Run the reader with the exact two completed native case directories:

```text
python tools/verify_local_logistics_growth.py --earned <earned-case> --paused <paused-case> --output <verified.json>
```

## First integrated file-reader diagnosis

The first integrated diagnostic completed all three native cases successfully.
The independent reader then rejected the retained region files before qualifying
their custody or XP contents. This was a reader-format failure, and the original
failed observation and all native files remain retained separately.

The fixture captures original files after `saveEverything` and the native IO
worker drain, while the server still has its region files open. The pinned
`RegionFile.write` writes the complete compressed chunk buffer and location
header; `flush` calls `FileChannel.force(true)`. Only `RegionFile.close` pads the
file to a full 4096-byte final sector. The original snapshot length can therefore
end partway through its final allocated sector. Unallocated trailing bytes can
also retain an older released allocation. For example, the actual first terrain
snapshot is 209,527 bytes, and its last current chunk payload ends exactly at
that byte. Requiring a multiple of 4096 rejected that valid flushed shape.

The local logistics reader now handles this specific original live-file format.
It supplies no missing bytes: every nonempty location slot must have a complete
header and payload, the exact native sector count, a nonoverlapping allocation
within the file's final sector, a supported compression mode and bounded complete
decompression, an exact NBT root, and coordinates matching its region slot. It
parses every allocated chunk, including those outside the requested chest, and
retains entity UUID uniqueness. Coordinates must retain their native TAG_INT
types; entity positions and UUIDs must retain TAG_INT_ARRAY, and entity rows
must remain compound tags. Identical decoded values with another NBT type do
not qualify. A genuinely cut payload, truncated compression
stream, conflicting allocation, external chunk stub or invalid NBT still fails.
The separate stopped-JVM mining reader and its requirements remain unchanged.

The retained failed-run archive is
`logistics-physical-integrated-first-local-logistics-native-world.tar.gz`, SHA-256
`a9019bb1c0758ca6d15cd086a3e1b56f0464ec45bcd2500a1f7e279006afc328`.
The pinned `RegionFile.java` source used for this diagnosis has SHA-256
`8a1af126966c80d6270bcc74dc229bd6083f68d513d67c883ba639208f5c7024`.
The correction is reader-only; no native gameplay producer, fixture, source
receipt, original file or XP assertion is changed.

The corrected reader passed all twelve phase snapshots from that same immutable
archive, including all twenty-four original terrain/entity region files. The
earned case retained one real C crystal, a 65-gold operating debit and canonical
level 1 / XP 1 / fractional XP 50. The paused case retained its first paid
crystal with XP 0 / fraction 0, then a distinct fresh paid gate produced the
later level 1 / XP 1 / fraction 50 result. All 38 independent reader controls
passed. This is a corrected independent inspection of the already completed
native run, not a new gameplay run or a second-JVM continuation claim.

This local source does not close freight delivery, scouting, discovery,
shielding, control or shared combat contribution, and does not claim complete
IE-02 support.

## Original post-stop lifecycle correction

The `35e4165` checkpoint completed the earned case but failed the paused case
after its second genuine delivery. A separate local diagnostic failed after
the paused case's first genuine delivery. Both retained the same original
operation object, its inactive `POLICY_CHANGED` admission, an empty current
crew, `startCycle = -1`, zero current session crystals/accidents and stored
cargo, and the native stop tick. The operation's billing identity had become
the original guild owner's UUID. It was not the unrelated connected observer.
The fixture's unconditional null-billing assertion therefore rejected a stopped
native state after the original services/profile factory reopen.

The local failed-world archive is
`logistics-failure-observations-first-native-world.tar.gz`, SHA-256
`1c677385e40673bfaef0b5e7b15c498e7d47aa7c872fe21a8f0864d28b72084d`.
The hosted checkpoint archive is `checkpoint-35e4165.zip`, SHA-256
`c471eb3f1278d7d74e724096c49600c95acc63f7597285f3a499f6f5bf67211b`.
These remain failed observations. Their recorded state does not establish a
callback attribution for the billing-field transition.

The corrected fixture continues requiring no billing player throughout actual
production and delivery. Only after genuine delivery and the explicit original
stop does it accept either no billing identity or that exact guild owner. It
also requires the exact current operation and the captured admission closed
with `POLICY_CHANGED`, disabled autonomous mining, cleared original work fields,
unchanged native stop tick, and the existing money, reserve, cargo, growth and
professional-work replay checks. It neither clears billing nor restarts a
session, changes money, restores resources or writes a mining timestamp.

The independent reader now checks the actual active and terminal admission
records and their native field types in every phase. It binds the same session,
crew, original owner, paid claim and policy revision across all four snapshots;
only the explicit stop reason may change. A foreign or observer biller, billed
active phase, replaced admission, revived crew/session, changed stop tick or
changed cargo/reserve is rejected. Fourteen additional corruption controls
bring the local reader suite to 55 controls. These are reader controls, not
gameplay observations. The fresh corrected native run described below was
performed after that initial source freeze.

That run compiled successfully and passed both actual native journeys and the
independent twelve-phase reader. Its three genuine batches each produced one
C crystal for the original 65-gold operating debit. Earned delivery reached
level 1 / XP 1 / fraction 50. Paused delivery retained XP 0 / fraction 0 after
reenabling, and a distinct freshly paid gate then reached level 1 / XP 1 /
fraction 50. Both paused replay snapshots actually retained the original guild
owner billing default; the earned replay retained null. No observer became a
payer. All captured source, compiled class, processed resource and pinned JAR
inputs remained unchanged throughout the run.

The corrected world archive is
`logistics-terminal-lifecycle-second-native-world.tar.gz`, SHA-256
`8496d58501819795a51b7df3cbbcbcd0b4836995bf0d61c0ca36b7ca7f8553c1`.
Its source manifest is
`3aa8c9e3c3d88429d306888f20542935721c28064c164db65b4eb7d20bf4ffda`.
After independent source review, the reader additionally requires original
`reserve` and `gateRank` TAG_INT fields, rejecting numerically equal TAG_DOUBLE
substitutions. All 56 reader controls passed, and that stricter reader passed
the same immutable twelve-phase archive with all 78 phase files. This later
field-type check required no gameplay rerun or rewritten evidence. The scope
remains a native save/factory reopen and disclosed consumer cycle, with no
second-JVM or natural Society-day claim.
