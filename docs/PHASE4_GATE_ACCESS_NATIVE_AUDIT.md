# Phase 4.2 native gate contract audit

The adapter is based on disassembly of the exact locked production binaries,
not an assumed public API. These contracts must be rechecked when either pin
changes. The source locks remain authoritative:
[pack.lock.json](../pack.lock.json) and
[addon/dependencies.lock.json](../addon/dependencies.lock.json).

| Binary | SHA-256 |
| --- | --- |
| SLR 1.3.3 | `06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb` |
| Hunter Society 1.0.11 | `f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd` |

## Entry and ownership

SLHS injects into `GuildGateHelper.prepareGateEntry(LevelAccessor, Entity,
Entity)` and delegates to `GateEntryManager.beforeGateEntry`. The nullable
Boolean result has three meanings:

| Result | Native behavior |
| --- | --- |
| `null` | Continue original SLR preparation. |
| `true` | Handle or block the interaction, including displaying the prompt. |
| `false` | Proceed with the native entry procedure. |

Authorized native transactions issue a short-lived, one-use bypass token and
invoke entry again. The token is consumed inside `beforeGateEntry`. A successful
civic decision must not manufacture `false` at method entry or clear SLR's
reservation tags: that would skip the native transaction.

`beforeGateEntry` contains exactly one call to
`GateOperationsManager.isOwnedBy(Entity, GuildData)`. The addon redirects that
call only. It accepts the native answer or a current entry grant for the actual
player and gate. Other calls to `isOwnedBy`, including mining, release,
collection and `buildSnapshot`'s `ownedByGuild`, are unchanged. A visitor remains
guildless and the snapshot continues reporting that they do not own the gate.

The persistent `GateMiningOperation` is the current ownership authority; its
`guildId` and `claimedAtTick`, together with `GuildData.ownerUUID`, identify the
issuer captured in a grant. Native legacy reconciliation uses
`hs_gate_owned`, `hs_gate_owner_id` (a UUID string), and `hs_gate_claimed_at`.
SLR's `slr_guild_gate_reserved*` tags describe a separate deployment reservation.
They are neither a substitute owner nor an individual entry permission.

In this pin, `GuildData.canOperate(UUID)` is owner-UUID equality. Ordinary guild
membership is sufficient for the native owning-guild entry path, but does not
authorize issuing grants. The addon uses the native management rule for grant
issuance and revocation.

## Direct actions and transaction boundaries

`handleAction(ServerPlayer, String gateId, String action)` can be called without
opening the prompt. Its own reserved-gate exception tests whether the gate is
owned, without repeating the actor's ownership check. Consequently the addon
authorizes both direct action requests and these private native starts:

```java
beginRaid(ServerPlayer, Entity, GuildData, List<GuildHunter>,
          String partyType, GuildSavedData, long permitCost)
beginIndependentRaid(ServerPlayer, Entity, List<SocietyHunterProfile>,
                     GuildSavedData)
beginJoinOccupiedRaid(ServerPlayer, Entity, GuildSavedData)
```

Checks occur before those methods prepare the dungeon, debit a solo fee,
allocate native helpers or write the new active session. The public-team
matchmaking path and party lobby/finder paths also check permissions before
reserving a new request. `startRemoteMatchmaking` resolves an Overworld gate
without a native dimension guard before its reservation writes; the addon
rejects a fresh request from another dimension. Physical dungeon exits and
matching committed sessions retain the return exemption.

`GateRaidPartyManager.validateStart` checks leadership, member availability,
distance and readiness. It does not itself require two players.
`handleAction("start_player_party")` allows a one-person lobby when its leader
passes native solo assessment, while still labeling the transaction
`PLAYER_PARTY`. The addon therefore derives the required permission from actual
player-plus-helper composition at validation and start: one human and no helpers
requires `SOLO`; a real group requires `PARTY`. Every human member must hold
their own applicable right. Native readiness failures are never changed into
successes.

## Solo access, payment and completion

Native `solo` supports a null guild and starts with no helpers. A new guild
membership requirement is unnecessary. The original assessment considers native
rank, level, estimated power and national recognition; the addon leaves those
conditions unchanged. The planned Phase 3.16.10 risk assessment retains its
separate acceptance work.

Native `solo_permit` is a paid power override, not ownership permission. When
ordinary solo assessment fails, its rank-dependent cost is passed to
`beginRaid`. The adapter checks gate rights before allowing that native path.
It neither adds a second price nor converts an entry grant into free clearance.

Native payment uses `PlayerGuildFunds` and SLR's player Gold capability. The
transaction stores `hs_active_gate_permit_cost` and
`hs_active_gate_permit_refund_pending`. Failure cleanup refunds an unconfirmed
attempt. `confirmActiveEntry` marks the actual committed session and finalizes
that fee. The addon adds no payment or refund ledger.

Native completion checks the gate's entry in `MapVariables.GatesCleared` and
the native session composition before recording a solo. The authoritative
player fields are `soloGateClears` and `highestSoloGateRank`; they work for
guildless careers. The status command reads those records, without awarding a
clear or replacing the native eligibility policy.

The native tests distinguish real action/preparation/payment calls from their
explicitly instrumented confirmation and recorded-clear boundaries. The latter
are contract tests and do not claim a generated dungeon or simulated combat
clear.

## Ownership changes and autonomous selection

The native `clearOwnership` mutation removes old guild entry grants. The
`transferRights` hook runs immediately before its successful
`GateMiningOperation.guildId` write, after native transfer validation. This also
handles unloaded gates. A transfer away and back does not revive an earlier
grant; a failed native transfer does not revoke it.

Additional Association/government restrictions apply to unowned gates. Native
player and NPC claims are denied before cost while such a restriction remains.
Removing a civic restriction does not clear native ownership.

The two native autonomous selection predicates are:

```java
GateWorldRuntime.isAvailableForNpcRaid(Entity, GuildSavedData)
IndependentHunterWorldRuntime.canClaimForIndependentRaid(Entity, GuildSavedData)
```

Their native failures remain failures. A native success is rejected for a
civic-restricted site because these selectors have no candidate-specific permit
context. Public selection remains native. This is a bounded restriction guard,
not a new NPC permit issuer or competing raid simulator.

## Save owner and limits

Supplemental permissions live under `CivicState` in the existing
`HunterSocietySavedData` service extension. Civic schema 2 requires the complete
`gateRights` structure. An exact valid schema-1 checkpoint migrates to empty
supplemental permissions. Invalid and future checkpoints continue through the
existing whole-extension quarantine, preserving their original bytes.

Records are bounded to 2,048 civic restrictions and 8,192 grants. Durations are
1–30 native cycles, with exclusive expiry. Queries do not consume or prune
records. Capacity reclamation during an authorized issuance removes only expired
grants. No grant owns a dungeon, native guild, mining operation, balance, rank,
party, reservation or reward.

See [the access guide and validation record](PHASE4_GATE_ACCESS.md) for current
user controls and observed acceptance evidence.
