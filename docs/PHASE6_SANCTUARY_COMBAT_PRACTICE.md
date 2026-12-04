# Phase 6.6 bounded native sanctuary combat practice

The private sanctuary now offers two explicit activities through
`/huntersystem sanctuary facilities combat target` and
`/huntersystem sanctuary facilities combat spar`. Target practice admits one
passive native Husk with 100 health. Sparring admits one native Husk using its
normal melee/navigation goals and native combat attributes, with its exact
owner as the only target. Practice does not create a gate, native dungeon
instance, summon lease or separate player progression system.

## Physical and combat boundary

The existing east training strip is the entire activity area: seven by three
floor blocks, with a bounded clear body volume. Starting requires the current
authenticated owner, native System and level eligibility, the actual saved
plot and loaded owner signature, intact training blocks, a grounded player
with more than four health, and no harmful effect, fire, water, vehicle or
concurrent movement/combat session. At most 32 sessions exist at once. Each
expires after 600 native world ticks, normally 30 seconds.

The sanctuary entity admission hook allows only the exact object being
created by the synchronous command. An identity-indexed live session owns
the player and opponent; persistent metadata and UUIDs cannot reconstruct it.
Copied entity NBT and stale crash/reload entities are denied admission even
outside the sanctuary. No background observation requests or forces chunks.
Owner position, opponent position, loaded floor, owner signature and deadline
are checked before damage and before/after native entity ticks. Leaving the
floor, losing access, expiry, logout, dimension departure, death, entity
departure, level unload or server shutdown retires the opponent.

Only native direct player melee against the exact opponent, and native direct
opponent melee against the owner in sparring mode, passes the sanctuary damage
guard. Other players, projectiles, spells, power constructs and summons retain
the normal sanctuary restriction. Existing family ability restrictions are
unchanged. Native armor, attack calculation, equipment durability and damage
hooks still run; practice does not refund health, items, food, mana or gear use.

The final native damage event stops a potentially lethal hit before health
loss/death and retires the opponent. Low player health ends practice. Regular
hits are reported from the immutable post-mitigation damage event. A stopped
finisher is not counted as health damage. Reports are private, transient
session summaries rather than achievements or native dungeon clears.

Husk Hunger is denied by its exact effect source. Burning opponents are
extinguished before native melee can transfer fire. Reinforcement spawning,
loot pickup and block grief are disabled for the temporary body. Normal
completion discards it before a death event exists; death, item-drop and
experience-drop guards are additional defenses. Practice provides no kill,
gate, XP, gold or item reward.

## Acceptance added

The existing real sanctuary dimension journey fixture now also exercises:

- A physically admitted target, duplicate-session denial and exclusion of
  simultaneous movement practice.
- Serialized-copy admission denial and foreign/environmental damage denial.
- Actual native `Player.attack`, observed health loss, lethal target retirement
  and unchanged native XP/gold/level, vanilla kill/XP counters, drops and orbs.
- Explicit sparring, native Husk melee damage, exact owner retargeting,
  Hunger denial and a nonlethal safety stop without refunding prior damage.
  This synchronous fixture explicitly expires its newly constructed native
  player's initial 60-tick spawn shield; it does not alter the incoming damage,
  armor calculation or required actual health loss.
  The embedded transport also delivers the matching native teleport
  acknowledgement to the real server connection handler after each dimension
  move. This completes Minecraft's ordinary transition-immunity handshake;
  production immunity is unchanged.
- Real body-boundary enforcement, native-clock deadline expiry and logout
  cleanup. The synchronous expiry control advances then restores the native
  world clock; it does not claim a naturally elapsed client session.
- A blocked original return position, refusal when every bounded nearby return
  candidate is obstructed, native shared-spawn emergency recovery, and corrupt
  checkpoint byte preservation and reentry denial. Temporary blocks, shared
  spawn, native clock and travel cooldown are restored after these controls.
- Actual native lethal damage outside the nonlethal practice lease, followed
  by the real `PlayerList.respawn` path. The replacement owner must retain the
  exact original vault attachment and owner return checkpoint, retire old
  gallery bodies, and withdraw one unchanged worn/named/serialized stack
  through a newly opened native menu.

The combined v5 native run passed the complete actual sanctuary journey,
including native sparring damage, copied-target denial, blocked/corrupt return,
actual death/respawn and unchanged vault custody. That completed run retained
its XML and exited normally; earlier OS-killed partial runs are not substituted
for this result. Final candidate acceptance still requires its source-bound
record. Rendered combat animation,
ordinary player navigation, sustained native AI motion and save/rejoin require
their corresponding runtime evidence; this document does not claim those
checks passed. Persistent summon storage remains unsupported by the current
temporary cast-lease contracts.

The ordinary rendered-client harness also includes a dedicated sanctuary
sequence. It sends entry and melee through the actual connected client,
observes native owner/checkpoint/layout, gallery, laboratory and real Husk AI
movement and damage, then verifies the real return. Eight original framebuffer
captures record the residence, trophy gallery, target, sparring, a second
visit, a saved inside-sanctuary login and two native vault menus. Their metadata binds
the current dimension, owner, plot and exact native body IDs; the existing
image hashes, size/color gates and watchdogs remain unchanged. Unlock level,
empty gear and health setup are explicitly test fixtures restored after
return, not evidence of natural progression.

The native vault probe provisions one explicitly identified original sword in
an empty inventory slot. Actual connected-client inventory clicks move it into
the native six-row menu and later withdraw it after two full world reopens.
Actual server inventory debits, persisted storage, exact stack components,
wear and serial identity must agree at every stage; capture metadata includes
the actual synchronized menu and stack hash. Only the verified disposable
original is removed after the custody proof.

The existing active-construct save/reconnect stays intact. A separate second
save/reopen runs after its existing reconnect/history assertions and before
the ore-trial fixtures. The second disconnect occurs inside the owned
sanctuary with a live passive practice body. Actual transport/server shutdown
must retire that exact body. A new native player object must log in at the
same owned location with the same return checkpoint and no resumed body or
report, then use the production return command. This is normal save/relogin
coverage, not process-crash recovery proof. No permanent summon storage or
invitation support is claimed.

Added verifier regressions reject missing AI damage, mismatched owners or
opponents, missing inside cleanup/rejoin, copied display identities and any
changed or duplicated vault original. Authored client checks still require
execution and inspection of their original images on the final combined source.

## First hosted rendered observation and capture repair

The first hosted full client run for PR #183 reached the sanctuary after
2,666 recorded checks and 301 original captures. Its result identifies the
tested PR merge commit `280e6a6cf4e02ccf4e4781347c8f43ba9a8efaf6`, whose PR
head was `05738461fe233bff07ff08f79282ada89981d8f3`. Actual client entry,
owner/foreign checkpoint checks, loaded native residence geometry, and the
native vault deposit completed. The inventory lost the original item exactly
once and the vault retained one unchanged worn/named/serialized stack with
the original hash.

The run then **failed**, so it does not qualify the full sanctuary journey.
The `sanctuary_vault_deposit` capture timed out at the unchanged 120-second
step deadline. Its diagnostics recorded 3,587 attempted frames, all rejected
as `GUI_SCREEN`. The shared GUI capture allowlist accepted the existing
settings/phone/hub screens but omitted Minecraft's native `ContainerScreen`.
The exact menu and original-stack synchronization checks had already passed;
the missing capture category prevented any vault framebuffer from being saved.

The repair admits only `sanctuary_vault_deposit` and
`sanctuary_vault_rejoined`, with the current matching probe scene, owned
sanctuary, physical layout, at least three observed frames, and the original
stack in the actual native six-row menu. The screen must reference the same
`ChestMenu` object as the client player. Other container screens gain no
general capture admission. Native vault captures retain the greater-than-32
color framebuffer requirement, original PNG hashes, and all existing
deadlines. The independent verifier also binds each vault capture to the
actual native screen class, menu class and shared screen/menu identity.
All 66 client-evidence verifier cases pass, including added negatives for
substituted screens/menus, wrong frame classification and unsynchronized
owner/frame evidence. This is protocol regression coverage; the repaired
sequence still needs an actual full rendered rerun.

The original SHA-verified hosted artifact is `15700831320` from run
`47067459752`, job `144118015358`. The complete failed result, bounded native
diagnostic log, receipt and original `sanctuary_residence.png` are retained
under [`evidence/phase6-sanctuary-client-05738461/`](evidence/phase6-sanctuary-client-05738461/receipt.json).
The residence image was visually reviewed: the real glazed roof, walls,
lighting, floor and owner avatar are visible; native HUD and a new-skill
announcement cover part of the left side. It proves this observed scene,
not the uncompleted combat, vault image, return or reconnect sequence.

### Subsequent hosted vault capture and trophy bounds repair

The next hosted run, PR head `d2f3155f` and tested merge
`c4e9c7fef21cc29093d070aad712fb7b1afc6efa`, passed the exact native vault
capture. Its original PNG shows the six-row System Vault with one worn sword
in slot zero. The synchronized screen/menu identity, original serial/hash,
inventory debit and storage count all passed. The original capture was
visually reviewed and is preserved without alteration.

That run then failed at the trophy readiness step. Its original failure
frame visibly contains all three native trophy captions, overlapping above
the pedestals. The pinned native `Display` implementation explains why the
strict probe still waited: default zero width and height set `noCulling` but
leave `getBoundingBoxForCulling()` at its initial origin. The native renderer
honors `noCulling` and draws the text; the probe's explicit frustum test sees
the stale world-origin box instead of the placed body.

The authored native gallery now supplies finite two-block-wide, one-block-high
culling bounds and a half-scale native `Transformation`. This both places the
computed bounds at each actual pedestal and fits the caption width within the
two-block spacing. Exact transient admission, owner identity, label contents,
gallery lifetime, and the existing exact-ID/frustum/three-frame probe remain
unchanged. The native sanctuary journey additionally checks that the actual
computed boxes are positive, contain their placed bodies, remain local to
those bodies, do not overlap adjacent pedestal bounds, and contain the native
caption width after decoding the serialized transformation.

The actual vault image, residence image, later failure image, complete failed
result, diagnostic log and runtime-source hashes are preserved in
[`evidence/phase6-sanctuary-client-d2f3155f/`](evidence/phase6-sanctuary-client-d2f3155f/receipt.json).
This is artifact `15702347899`, run `47072327477`, job `144134808422`.
The display repair still requires the next native and full rendered runs.
The blocked run did not reach combat, return, either reconnect, or withdrawal;
there is no withdrawal screenshot to count as evidence.
