# SLR addon integration — isolated qualification lane

Status: official archive audit passed; Auras-only native qualification prepared; **not native-tested, not approved for release or pack activation**.

## Baseline and dependency decisions

The managed 0.6.0-alpha.1 lock already selects Minecraft 1.21.1, NeoForge 21.1.259,
SLR 1.3.3, Hunter Society 1.0.11, GeckoLib 4.9.5, SLS 1.2.2 (CF file 9085669),
Dungeon Expansion 3.1 (CF file 9144852, archive slrdungeons-0.34.1-beta.jar),
and Forgeworks 1.0.0 (CF file 9222309). Retain the reviewed exact bytes, all other
dependency pins and existing override hashes. No duplicate installation or automatic
upstream upgrades. The current managed pack pin does not prove the user's local instance.

New official candidates (all rights reserved; download from the author distribution,
do not bundle or republish their binaries or extract assets without permission):

| Role | Project ID | File ID | Exact filename | Official file |
|---|---:|---:|---|---|
| Auras | 1679372 | 8794713 | SLR Aura - 1.0.0.jar | https://www.curseforge.com/minecraft/mc-mods/slr-auras/files/8794713 |
| HunterLife | 1755377 | 10027175 | SLR-HunterLife-1.3.0.jar | https://www.curseforge.com/minecraft/mc-mods/hunter-life-slr/files/10027175 |

These are published 1.21.1 NeoForge releases, not verified against the pinned SLR
or Hunter Society ABIs. No SHA-256 or exact JAR sizes have yet been measured here;
the archive bytes and dependency metadata could not be accessed directly. The branch-only
[metadata audit](../.github/workflows/slr-addon-audit.yml) now runs offline regression
controls and inspects both exact official CDN archives without executing them or
publishing their binaries. Review its JSON hashes, native IDs, dependency ranges and
mixin targets before the first runtime trial. Observed CDN hashes alone are not approval.
The first hosted audit (run 47690330160) passed all six offline controls but rejected
an HTTP 302 redirect before inspecting the first archive. The follow-up aligns its
host allowlist with tools/packlib.py (including mediafilez.forgecdn.net) while still
requiring HTTPS and the exact candidate path. The redirect destination was not
reported in the original log; the cause is not yet confirmed. Diagnostic output now
records host/path-match/query-presence without exposing query values.

## Implemented runtime qualification profile

In addon/build.gradle, `-PslrAddonTrial=auras|hunterlife|both` is explicit and off by
default. Each selected file requires its exact filename, local path, independently
reviewed lower-case SHA-256, a valid bounded JAR with NeoForge metadata, and no
duplicate project/filename in the existing locks. Supply the audited native mod IDs
as comma-separated `-PslrAurasTrialModIds` / `-PslrHunterLifeTrialModIds` values.
The test-only runtime witness checks actual NeoForge-loaded IDs and rehashes the
actual loaded JAR paths on server setup, client title, reconnect and completion.
A missing or different loaded candidate fails the trial rather than silently
passing the baseline. The witness logs `HG_SLR_ADDON_RUNTIME`; client evidence
also retains the actual runtime archive identity. This is load proof, not gameplay proof. Candidates are added only to the
GameTest and rendered-test runtime configurations. No compile-time or packaged
dependency, main lock change or automatic Studio activation. Trial worlds use a
separate directory keyed by profile and content hashes, and unrelated launchers and
other experimental runtime combinations are refused. This first step intentionally
tests the existing full pack without combining optional city, transport or economy
experiments. Combined acceptance remains mandatory later.

## First execution

On a disposable developer checkout of this branch, obtain the two official JARs
from the file pages above outside any actual Minecraft instance. Inspect their
META-INF/neoforge.mods.toml (IDs, version ranges, required dependencies and mixins),
verify source/file identity, hash the downloaded bytes independently and record sizes
and SHA-256. A hash computed from an untrusted local file is not source authentication.
Do not invent missing pins or modify the JARs. For manual read-only inspection,
run `python tools/audit_slr_addons.py --local-dir <candidate-directory> --output <new-report.json>`.
The local result is explicitly marked unverified; the audit never approves runtime.

From repository root run the existing dependency fetch:
```sh
python tools/fetch_addon_dependencies.py --full-pack
```
From addon/ (POSIX example; on Windows use gradlew.bat and quote paths with spaces),
set AURAS_JAR, AURAS_SHA256, AURAS_MOD_IDS, HUNTERLIFE_JAR, HUNTERLIFE_SHA256,
HUNTERLIFE_MOD_IDS to the independently reviewed values. Native IDs must come from
the metadata audit, not the project slugs. Run baseline first:
```sh
./gradlew --no-daemon -PfullPackRuntime=true runGameTestServer
./gradlew --no-daemon -PfullPackRuntime=true runClientSmoke
```
Then test single-addon and combined configurations, both server and rendered:
```sh
./gradlew --no-daemon -PfullPackRuntime=true -PslrAddonTrial=auras \
  "-PslrAurasTrialJar=$AURAS_JAR" "-PslrAurasTrialSha256=$AURAS_SHA256" "-PslrAurasTrialModIds=$AURAS_MOD_IDS" \
  runGameTestServer runClientSmoke
./gradlew --no-daemon -PfullPackRuntime=true -PslrAddonTrial=hunterlife \
  "-PslrHunterLifeTrialJar=$HUNTERLIFE_JAR" "-PslrHunterLifeTrialSha256=$HUNTERLIFE_SHA256" "-PslrHunterLifeTrialModIds=$HUNTERLIFE_MOD_IDS" \
  runGameTestServer runClientSmoke
./gradlew --no-daemon -PfullPackRuntime=true -PslrAddonTrial=both \
  "-PslrAurasTrialJar=$AURAS_JAR" "-PslrAurasTrialSha256=$AURAS_SHA256" "-PslrAurasTrialModIds=$AURAS_MOD_IDS" \
  "-PslrHunterLifeTrialJar=$HUNTERLIFE_JAR" "-PslrHunterLifeTrialSha256=$HUNTERLIFE_SHA256" "-PslrHunterLifeTrialModIds=$HUNTERLIFE_MOD_IDS" \
  runGameTestServer runClientSmoke
```
Use a supported rendered-client host. Keep each run's logs, exact commit/tree,
runtime artifact hashes and native/rendered receipts. Check the resolved mod list
for the actual candidate IDs; a pass without the candidate loaded is not a pass.
Exercise missing path, wrong digest, wrong filename, duplicate dependency, off
profile with unexpected candidate argument, and incompatible profile combinations.
A green baseline, boot, or existing gallery alone is not proof of addon gameplay.

## Integration ownership and required gameplay acceptance

### Auras
Aura display is presentation, not a vessel grant. Upstream advertises vessel-based
selection. Do not issue vessel-select/reset to set an aura for a custom Monarch.
Inspect its supported hooks and only map the authoritative saved Monarch/family
identity to a visual style. If no safe public API exists, keep the native vessel
aura behavior separate and implement original licensed presentation later.
Test activation/deactivation, switching powers without vessel changes, mana/level
and System-access invariants, third-person rendering, Epic Fight, death/rejoin,
and missing-addon fallback. No new skill or resource owner.

### SLS
Already included. Keep its native System eligibility (see SLR_INTEGRATION.md).
Use the existing Hunter tablet/phone/society interface for civil services.
The currently pinned overrides/config/slrdungeons-common.toml has
`replaceTheirSystem = true`: Dungeon Expansion can replace the native panel after
the Architect is defeated. This is a real potential UI conflict; compare
post-Architect SLS and Dungeon Expansion presentation with the existing setting
and an isolated false-setting scenario. The latter now has an explicit disposable
client profile: `./gradlew --no-daemon -PfullPackRuntime=true -PslrSystemPresentation=prefer-sls runClientSmoke`
(from addon/). It copies the hash-verified managed config then changes exactly one
`replaceTheirSystem=true` value to false in a distinct client directory; a missing
or ambiguous setting is rejected. This profile also works without either new JAR,
and does not establish that the real status key routes correctly after the Architect.
Preserve native progression and the
existing quest gates; do not change the managed override until verified and
approved by the owning integration lane. Test ordinary Hunter and eligible System
user, key conflicts, overlay dismissal, input focus and reopen/save.

### Dungeon Expansion
Already included. Existing config enables custom dungeons, dungeon breaks, Jeju,
shadow extraction, crystal/material drops and native scaling. Keep these content
features but route any overlapping future scheduling/claims/payments through the
existing world and Hunter Society owners. Inspect actual API/registry and use
real gate IDs, not a second gate population. Test normal and red-gate entry,
party and guild raids, encounter completion, reward exactly-once, finite crystals,
Shadow Monarch extraction, gate breaks and cleanup/save/rejoin. Compare existing
and city/advanced-raid integration branches before changing defaults.

### HunterLife
Inspect stable NPC identities, relationship persistence, gift/item transaction
paths, companion control, NPC targeting and phone interactions. Native Hunter
Society must remain the NPC identity, profession, rank and combat owner. Existing
Hunters & Gates relationship/family and phone state cannot silently diverge or be
overwritten. Prefer an adapter using supported interfaces; if upstream cannot
read/write the same relationship safely, keep one owner for overlapping gameplay
and leave the conflicting feature disabled/unaccepted. Never create substitute
NPCs, mutate rank/XP, duplicate gifts or force companions to abandon paid raids.
Test same UUID across unload/rejoin, existing relationships and gifts, rejection,
companion join/dismiss, guild/job continuity, NPC death, phone routing, and no
second ownership or payout. Test absence of the optional addon with existing
worlds still playable.

### Forgeworks
Already included. No change to Phase 7 recipes, material provenance or workshop
owners in this lane. Coordinate subsequent combined qualification with the
equipment owner; avoid duplicate rewards, processing or payments.

## Promotion boundary

After independent trials, inspect the latest integration branches and coordinate
with active city, story, power, equipment and economy owners. Add only demonstrated
compatibility fixes and explicit native/rendered tests; repeat against the final
combined source. Keep original worlds, Dev006 and existing controls safe.
Only promote confirmed file pins with independently verified download hashes,
source provenance and exact archive sizes after all required acceptance. Preserve
existing publication and separate pack-activation process. No main merge, release,
Studio synchronization or save migration is authorized by this trial.

## Pending exact-runtime evidence verification

`tools/verify_slr_addon_trial.py` compares the same-source baseline native XML
against the isolated trial, requires all family gameplay evidence through the
existing verifier, checks actual candidate identities at server setup and client
title/reconnect/completion, then invokes the existing full rendered verifier.
Use `--audit <official-metadata.json> --profile auras|hunterlife|both --source <exact-commit>`;
optionally `--presentation prefer-sls` selects the isolated alternative client.
Set GITHUB_SHA to that exact commit for local test execution and retain clean logs.
A successful result qualifies baseline regression and candidate loading only, not
Monarch aura selection, HunterLife relationship gameplay, or deployment.

## Successful official archive audit and dependency decisions (December 6, 2026)

The successful run [47690817702](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47690817702)
recorded both exact archives. `addon/slr-addon-trial.audit.json` retains the original metadata,
byte sizes, SHA-256/SHA-512 and CI provenance. These are trial-only pins. The audit identifies
Auras native ID `slr_aura` version `1.2.3` (file advertised 1.0.0), 56,503 bytes; HunterLife
native ID `hunterbond` version `4.17.0-beta1` (file advertised 1.3.0), 1,545,940 bytes.
Auras declares MIT internally and no mixins; this is not by itself permission to extract
assets or redistribute the archive if the publication license differs. HunterLife is ARR.

HunterLife requires `mcacrime [0.7.9,1)`, `restaurantsandtaverns [1.0.0-beta1,)`,
`playerrevive [2.1.2,3)`, and native Hunter Society `[0.17.0.14,)` (compare the actual
native metadata rather than CurseForge filename). Its required mixin configurations
cover crime responders, NPC friendly fire, downed-state, encounters, rescue, gate contacts,
and gender rendering. Do not guess at transitive dependencies or disable required mixins.
The HunterLife and both profiles are deliberately blocked pending closure review. Public
candidate listings for metadata review only: [MCA Crime 0.7.9](https://www.curseforge.com/minecraft/mc-mods/mca-crime/files/9131751)
and [PlayerRevive 2.1.3](https://www.curseforge.com/minecraft/mc-mods/playerrevive/files/9790494).
Neither is a selected runtime pin. Inspect their actual dependency metadata and identify
the Restaurants & Taverns provider before making any integration decision.

The checkpoint branch now contains a branch-only Auras native trial workflow. It repeats
independent CDN retrieval with both observed hashes, collects public Java signatures using
javap without executing the mod, runs the baseline and Auras native GameTests on the same
commit, and requires the original native coverage plus the exact loaded artifact. It
publishes only API metadata and a native regression receipt; no external JAR is uploaded.
A successful native trial still needs full rendered acceptance and actual aura behavior
integration. Run `--native-only` for the native stage, not a replacement for the final verifier.


## Auras public API and rendered native-input fixture

The exact [public API artifact](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47693488849/artifacts/16006018036)
shows `HunterAuraClient.isAuraVisible(Player)`, `palette(Player)`,
`AuraPalette.fromVesselIdentity(String)`, and native server tracker/payload
classes. The new rendered fixture invokes the actual native SLR aura key
while combat mode is active, observes the upstream visibility and palette
in third person, captures on/off, restores the camera, and compares vessel,
level, System access, native job and learned skills. It does not assign a
vessel, spoof a packet, set upstream aura state or change native resources.
The exact supported key mapping must resolve uniquely or the test fails.
The original full rendered verifier is still required, along with exact
candidate runtime proof. This is native-key/visibility evidence, not proof
that every aura mesh/particle draws or that custom Monarch palettes are
implemented. Upstream documents a vessel-based palette and warns of current
multiplayer limitations; keep all production hooks and deployment off until
the relevant evidence passes. The sibling HunterLife checkpoint remains intact.


## Native result and verifier correction

Run [47693488849](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47693488849)
on d7312fd4c30944d36a7da25c44bb05642a39a67d completed 1016/1016 required
GameTests both without and with Auras. The log confirms `slr_aura 1.2.3` loaded
with the exact reviewed SHA-256. Both family evidence checks ran before the
strict XML comparison failed with "Duplicate or unidentified native case".
This is a failed acceptance workflow, not a failed Minecraft GameTest.
An independently retained baseline XML (artifact 16006152128 on source
353a2a4ef477e479736c21aec60edad01625fd8e) contains 1007 distinct reported
identities and 1016 case occurrences: the native reporter omits holder class
names, and two family test names repeat exactly 8 and 3 times. The correction
permits only those known multiplicities, compares all passing/skipped counts,
rejects new duplicate names or changed counts and retains the original family
coverage and exact runtime proof. The 1016/1016 logs are historical component
evidence; the corrected workflow must run again on its exact source.
The workflow now retains both original native XML/family reports even on
failure. No test is removed or counted once when it runs multiple times.


## Rendered native-input failure and narrow correction

Run [47695665922](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47695665922)
on 827d14911c433b8ade933ab505834c82692ab0d9 loaded the exact Auras archive but
failed the native-input fixture: no native mapping name contained "aura".
The retained original result (artifact 16007057013) contains the complete
phase2_controls.original_snapshot.bindings inventory: the native ID is
`key.sololeveling.ability_4`, label "Quick Skill: Aura", default
`key.keyboard.b`, modifier NONE. The same identity is present in the
restored controls. Use that exact registered mapping rather than a guessed
field name, keep both on/off captures in the same third-person camera,
and restore input/camera on success or failure.

The previous progress reporter also called the completion hash witness
on every running/failure receipt. Move it to a single explicit action
after all original rendered checks and before shutdown; retain its result
in the evidence map. This preserves strict once-per-stage verification
rather than relaxing the verifier to ignore repeated or premature logs.
The rendered workflow now retains the failure framebuffer too. The prior
Gradle process exited successfully, but its client evidence was FAILED;
do not treat it as a successful rendered qualification.
