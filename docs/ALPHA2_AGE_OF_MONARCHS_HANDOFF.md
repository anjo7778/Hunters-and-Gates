# Alpha 2 — Age of Monarchs

## Active scope and immutable base

The owner authorized starting Alpha 2 on the isolated branch
`release/alpha2-age-of-monarchs`. Its base is the Alpha 1 candidate
`a89f47c6b653d4cc88a5a9d4824aea2809e4c234`, tree
`e6e5be32327a59dc804533696e741e8ee6af380d`.

The approved milestone is nine Monarchs, Sans V2, advanced leveling and mastery,
Authority, earned God qualification and deeper endgame. The Alpha 1 settlement,
Waystones, native Hunter classes, combat, equipment, economy and Society
foundation is retained. Full modern cities/Tellus, mandatory physical transport,
municipal utilities, regional freight and autonomous reconstruction remain in
later releases. See [the approved roadmap](ROADMAP.md).

This work does not authorize a main merge, public release, Test Studio
activation, installed-pack replacement or existing-world conversion. Alpha 1
source and downloads remain separate. Starting Alpha 2 does not close Alpha 1's
remaining natural-play, human-control, full-client-restart or Windows gates.

## First increment: explicit development profile

The opt-in profile is `alpha2-age-of-monarchs-v1`. The candidate addon version is
`0.8.0-alpha.1`; this is an unpublished build identity, not a published pack pin.
The retained Alpha 1 Hunter-experience revision uses `0.7.1-alpha.1` separately.
The current integration is tracked in
[Alpha 2 integration status](ALPHA2_INTEGRATION_STATUS.md). Its branch merges the
Alpha 1 revision without changing the Alpha 2 dependency pins or development
candidate identity.

| Boundary | First-increment behavior |
| --- | --- |
| World scope | Same reduced settlement and travel runtime as Alpha 1; no hidden city or physical-transport activation. |
| Exact identity | `Alpha1Profile.enabled()` still means Alpha 1 only. Shared runtime and acquisition decisions have separate methods. |
| Save ownership | The original `huntersgates_release_profile` saved-data owner stores the exact Alpha 2 identifier under schema 1. No parallel world owner is introduced. |
| World admission | New worlds only; exact same-profile reopen is allowed. Alpha 1, legacy and unknown profiles cannot adopt an Alpha 2 save. Alpha 2 cannot adopt Alpha 1 or existing unmarked worlds. |
| Raw configuration | Missing selection retains the legacy default. Present unknown identifiers and wrong types are explicitly refused, never silently corrected to legacy. |
| New advancement | Current development integration admits all nine Monarch identities through their guarded native selection and claim owners. Judgment requires actual native quest eligibility, returned six-chamber ranged proof and the original one-use claim; its full campaign acceptance remains pending. All 22 controlled acquisition cases pass at c4f34a84; synthetic starting prerequisites are not naturally earned campaigns. New NPC ascension remains closed. |
| Earned state | Existing identity reconciliation, native claims, class portfolios and earned state keep their existing owners. Retired family-acquisition entry points remain retired. |
| Dependencies | The same 24 pinned Alpha 1 dependencies and settings, with an explicit Alpha 2 release config. The build contributes its actual inspected addon bytes as the 25th archive. |
| Evidence | Candidates remain `prepared-not-accepted`, new-world-only, with publication and activation disabled. A build or server launch does not qualify advanced gameplay. |

The implementation separates 80 infrastructure/animation guards from eight
new-acquisition guards. Exact Alpha 1 fixture checks are unchanged. Both profiles
keep the native SLR animation resource repair from the immutable base.

## Existing work to reuse

The native roster already contains Shadow, Destruction, Judgment, Frost,
Evolution, Plague, Iron Body, Creation and Void. **Sans is the Judgment Monarch**
within those nine; it is not a tenth identity or a second character system.
The integrated ancestor `4ae967c2d72f0db68938d8d6cb4f699caed622e5` contains the
nine core kits, native ownership, six mastery stages and earlier Society
integration. Reuse these owners instead of rebuilding their definitions.

The following heads were inspected when this branch was started. These are
source candidates, not blanket merge approvals; resolve their current heads
before continuing an integration.

| Work | Inspected source | Integration consequence |
| --- | --- | --- |
| Authority and God qualification | [PR #196](https://github.com/anjo7778/Hunters-and-Gates/pull/196), `e0115e0efe2bd53c6899655f4cf84148a2888292` | Adapt physical fragment provenance, paid-combat evidence, owner-bound journal and separate earned qualification into the current native owners. |
| Sans V2 gameplay | [PR #205](https://github.com/anjo7778/Hunters-and-Gates/pull/205), `74dc3791872db3564f1394d2f32d61771326c15b` | Depends on the Authority branch. Preserve stable native technique IDs and reconcile newer Judgment domain, manifestation and lineage registrations. |
| Later Monarch progression | [PR #318](https://github.com/anjo7778/Hunters-and-Gates/pull/318), `ab30223574cd3e65a75ed85fa056beb618b764ce` | Review Authority custody/discovery, attunement, solo trials, NPC succession and army controls selectively. Its diagnostic base and large divergence prevent a wholesale merge. |

The exact Sans V2 run
[47286731550](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47286731550)
failed overall; its successful build/native jobs do not qualify its failed
rendered work. The Monarch head's powers run
[48558945097](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48558945097)
also failed overall, despite separate compatibility and boundary successes.
The later contact-guard candidate's run
[48591008128](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48591008128)
failed. Read actual original job output before assigning causes or accepting a
repair. PR descriptions can be stale.

The separate Sans `0.5.1-alpha.2` player guide describes its own character, XP,
mana, stats and qualification storage and no Hunters & Gates character import.
Do not install that standalone JAR in this candidate. Reuse suitable design or
implementation only after adapting it to native progression and ownership.

## Integration order and invariants

**Design update, 2026-12-11:** the approved
[consolidated ranged specification](SANS_RANGED_REDESIGN_SPEC.md), from
`af2f6ca6f898b97c5daee42a0d31050cc422ebbf`, supersedes the older Sans grouping and
trial order below where they conflict. The four major trials are Job Change,
The Last Judgment (initial/Partial Authority), Beyond the Sovereign (after earned
Complete Authority achievements), and earned God qualification. The older
Colossus/melee requirements and a separate attunement fifth trial must not become
new redesigned requirements. Shared progression, current native class ownership
and honest native qualification remain prerequisites. Read the integration
status before using the historical source review below as an implementation plan.

1. Qualify the explicit Alpha 2 profile, isolated candidate and genuine save/reopen
   foundation. Retain all original Alpha 1 regressions after shared-source changes.
2. Reconcile Authority fragment provenance, custody, ledgers, attunement and trials
   from the reviewed candidates. Existing SLR XP, mana, rank, class and ownership
   remain authoritative; no second wallet or progression store is permitted.
3. Qualify earned God progression through the integrated returned histories.
   The initial source had stubbed Authority and God observations; the continued
   candidate now implements Judgment and seven shared Monarch routes. Read the
   current integration status and original source-bound native results before
   treating any route as verified.
4. Integrate the Sans V2 projection over retained native technique IDs: Bone
   Manipulation, Bone Construction, Osteoforge, Gaster Blaster Manipulation, Blue
   Soul Manipulation, Shortcut, Soul Restoration, Last Corridor, Final Judgment
   and Gaster Armageddon. Reconcile newer Judgment registrations. Retire executable
   Colossus, Soul Drain and Causality Lock without erasing historical IDs or earned
   achievements.
5. Open each campaign only after its combined native acquisition, claims, costs,
   controls, target restrictions, death/recovery, save/reopen and rendered evidence
   passes on the actual assembled source. Then qualify ordinary progression,
   balance, physical input and Windows performance separately.

Keep `HunterAdvancements`' native job/claim/class authentication and its separate
class-advancement portfolio. Native Shadow's first genuine Job Change must not
gain an artificial level-100 requirement. The current Judgment definition uses
System level 40; other advanced definitions and native Vessel readiness use their
existing level-100/Job Change/claim requirements. Older branch mastery-only
admission must not overwrite these current rules. No admin grants, seeded earned
state or fixture-only activity may be relabeled as natural progression.

## Build and evidence entry points

The Alpha 2 workflow builds with:

```bash
python tools/fetch_addon_dependencies.py --full-pack
cd addon
./gradlew --no-daemon -PfullPackRuntime=true -Pmod_version=0.8.0-alpha.1 :build
```

From the repository root, prepare the candidate from clean, committed source:

```bash
python tools/alpha2_profile.py --candidate addon/build/alpha2-candidate --addon addon/build/libs/huntersgates-0.8.0-alpha.1.jar
```

`tools/alpha2_candidate_delivery.py` verifies the exact source/tree, actual addon
and dependency hashes and original settings, then uses the existing installed
server launcher. It observes two separate native processes on the same new
world and inspects the real Alpha 2 marker after each. Disposable copies then
exercise Alpha 1, legacy and unknown-profile refusal. A passing refusal needs
the exact production exception, no native startup or commands, a completed
process and unchanged marker/witness storage; a timeout or generic crash fails.
These controls qualify installed dedicated-server profile behavior, not a human
client restart or every direction of native migration refusal. Unit policy tests
cover both profile directions; report installed evidence at its actual scope.

`.github/workflows/alpha2-age-of-monarchs.yml` retains original build XML, source
identity, candidate bytes and installed process receipts. The existing six-job
Alpha 1 workflow also runs on this branch with its original inventories, timing
bounds and evidence readers. Consult the actual source-bound workflow results;
this handoff is not a test-pass certificate or full Alpha 2 acceptance.
