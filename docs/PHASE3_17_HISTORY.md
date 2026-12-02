# Phase 3.17 — history development checkpoint

Status: **initial source component; not activated, not gameplay accepted.**
Base: main at 0ee7d04ae382e763f98d4ac86c9cdd319c1bb141.
The managed 0.5.0-alpha.5 pack pin remains unchanged.

## Implemented candidate

`WorldChronicle` is a dependency-free, server-thread, regional archive model.
It stores the frozen generation version, seed, initial native cycle, selected
era, existing-world migration flag, canonical region UUIDs, and bounded records.
A new-world initializer writes deterministic pre-start archive topics (zero
for First Awakening, one per region for Developing, two for Established, three
for Veteran). They have historical provenance, no live actor identities, no
native outcome or reward and no gameplay effect. The date offsets use provisional
365-cycle historical years; the native date presentation/calendar is still to
be calibrated. Legacy initialization requires an explicit confirmed era and
does not invent pre-start records.

A committed or rumor observation uses a stable UUID, native cycle, regional
scope, typed event, visibility, bounded subjects and causal references.
Observations with the same identity and payload are idempotent; changed payloads
are conflicts, not overwrites. Missing causal dependencies defer; future or
rumor-to-committed causal evidence is invalid. The caller must not treat a
returned failure as acknowledgement. No client endpoint accepts observations.

First regional public milestones project the earliest disclosed committed event
by cycle/UUID. Recognition can advance on a provisional event-based ladder:
awakening + guild + Association; academy + market; succession + recognized
legend + recovery. The initial era supplies the previous baseline. These are
historical recognition thresholds, not an authority to create organizations,
award a rank, grant assets or trigger physical world generation. Private events
and rumors cannot advance public recognition. A public archive page excludes
private events and strips their causal IDs; authenticated producers are
responsible for disclosing only already-public subject identities.

`ChronicleCodec` serializes the model into a bounded, versioned byte payload.
Restore reconstructs deduplication and milestones in causal insertion order;
unknown versions, truncation, malformed fields, duplicate IDs and trailing bytes
fail closed. The forthcoming native storage adapter must preserve the original
tag on any failed decode, never replace it with new history. The codec itself is independent of Minecraft; the native storage checkpoint below
adds the save/load hook.

Limits: 64 regions, 8,192 retained records, eight subject and eight causal IDs
per event, 128 records per public page, four MiB save payload. Capacity exhaustion
returns FULL without evicting evidence. Before live event ingestion is enabled,
implement a persisted producer outbox/retry and bounded archival compaction with
retained replay identities, milestone/causal evidence and explicit diagnostic
capacity handling. Do not silently drop events or run unbounded offscreen work.

## Phase 3.16 handoff (blocking live activation)

1. Reuse exactly one owner-authorized starting-era setting (First Awakening,
   Developing, Established, Veteran); do not add a second world-creation picker.
2. Freeze the selected era with the original roster's world seed, generation
   version, approved stable country/region identities and native committed cycle.
   Supply the chronology only after native initialization and country admission
   are complete. Never recreate existing native people, buildings or possessions.
3. Integrate with the authoritative Society service storage. On absent history
   in an existing save, require an explicit migration policy; preserve native
   history and progress. Quarantine malformed/future history payloads; do not
   reset the Society domains or select a new era. Dirty marking and source
   acknowledgement must be reconciled with native persistence.
4. Publish observations from committed native owners only. Use source-domain
   qualified stable IDs derived from an immutable operation or transaction ID,
   rather than a tick, entity-presence UUID, mutable rank, or display name.
   Retries must retain identical canonical payloads; corrections/disclosures
   need separate attributable records and appropriate public projections.
   No direct client submission, artificial NPC XP, money, items or raid outcomes.
5. Establish an approved region lifecycle (including admission/renaming) and
   server-thread budget before supporting new regions or widespread ingestion.

## Remaining work and acceptance

- 3.17.1–2: actual shared world setting, original initial state, verified native
  storage, original actor-linked seeded historical context, and
  existing-world migration. Current contextual topics are a limited foundation.
- 3.17.3: authenticated source adapters, source acknowledgements, milestone
  balancing, independently developing regions and rendered public views.
- 3.17.4–7: actual legacy, succession, diplomacy, story arcs and optional
  native objectives, with no mandatory player role or invented rewards.
- 3.17.8–10: authorized archive/news presentation, protected monuments and
  memorials, native crises/recovery and optional Monster Society outcome
  ingestion after those owners expose verified stable results.

`WorldChronicleTest` covers seeded presets, different seeds, public/private
and rumor separation, causal validation, independent recognition, round-trip
replay, capacity and malformed/future codec data. These are rule/codec tests,
not native GameTests or rendered gameplay. Require the existing hosted build
and regression jobs, plus new actual native save/rejoin, world-creation and
rendered archive tests before integration acceptance. Preserve the native
SLR System, Society progression, economy, roster and raid owners; leave
manifest, release version and pack pins untouched on this partial branch.

## Native save and public-report checkpoint

The independently registered `ChronicleSavedDataMixin` attaches the bounded
chronicle payload to the exact same Hunter Society native save as the existing
services. It uses its own tag (`huntersgates_world_chronicle`) and carrier, not
the Phase 3.16 founding metadata mixin. Missing metadata stays absent; unknown,
malformed or future metadata is quarantined in its original tag and re-saved
unchanged without disabling existing civic/commerce/life domains.

Phase 3.16 PR #55 now exposes a candidate frozen SocietyGenerationSettings
contract (original/legacy mode, four eras, seed, version and population). When
both branches are ready, the authoritative world-creation and original-roster
bootstrap must initialize the chronology exactly once from that confirmed
contract. Do not derive a starting era from an old world's absent history tag,
current age, or country revision. The history storage hook alone does not
initialize gameplay history.

The new `CivicChronicleSource` derives stable regional UUIDs from the persisted
country seed and native integer country ID, and qualifies report UUIDs with a
civic-source namespace. Its supported kinds describe actual **publications**:
registration/reassessment, operation success/failure reports, rescue/discovery,
retirement, memorial, migration, leadership and competition reports. A report
is not an additional clear, awakening, invention, tournament result or award.
Unverified reports cannot advance milestones. All imported subject IDs, names
and free-form details are intentionally omitted at this initial privacy boundary;
legal topics are excluded. Actor-linked historical recognition needs a later
explicit disclosure and correction design.

`NativeChronicleAccess.importPublicReport` reads one known report from the
existing native civic ledger on the server thread, validates the region and
native cycle, and marks the same native save dirty only on a new event. It
returns explicit absence, conflict, capacity and health outcomes. There is no
network handler or automatic ingestion loop. This is a bounded import primitive,
not a durable publisher: the source news window can evict reports, so enable
continuous collection only after the retained producer-outbox/replay contract
and archival-capacity policy are in place. Both source and chronicle must remain
consistent when a world saves, reloads or encounters capacity exhaustion.

Four authored `NativeSocietyChronicleGameTests` exercise the actual native
save/load path with a civic achievement fixture and preserved identity/wallet,
duplicate report replay, unchanged bytes, absent metadata, independent
quarantine, and conservative report provenance. The fixture does not perform an
actual raid. These cases require hosted GameTest results, and actual world
creation/save/rejoin and rendered presentation remain pending. The initial
compatibility workflow result applies only to the earlier source, not this
checkpoint.
