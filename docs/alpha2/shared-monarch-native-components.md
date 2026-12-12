# Shared Monarch Authority and protected God combat components

The seven shared player identities now have a candidate production path from an ordinary solo S expedition to a matching physical Fragment, attunement, Partial Authority, Complete Authority and a separate Divine trial. Shadow and Judgment keep their existing progression owners. This document describes the implementation and its verification contract; it does not report a completed native campaign.

## Player path

The normal `/huntermonarch authority` commands expose the sequence. `status` reports the current original encounter, the next personal mechanic and confirmed paid defeats. `return` abandons a combat attempt and settles its safe return without awarding the attempted stage. An already reserved physical Fragment consumption must finish through its original transaction.

| Command | Required original work |
| --- | --- |
| `expedition` | Enter an ordinary solo S Gate, perform the personal mechanic sequence, defeat the actual native boss with an original paid source, clear the native instance and use its own exit. The first matching Fragment is delivered only after the durable physical return. |
| `attune` | Carry one authentic matching physical Fragment. Its existing custody and consumption owners remove it once, then save the returned attunement. |
| `partial` | Retain returned attunement. Defeat three original level 75 native chamber opponents with paid sources and complete the personal sequence. |
| `complete` | Retain returned Partial Authority. Defeat five original level 100 opponents and complete the extended personal sequence. |
| `divine` | Retain returned Complete Authority. Defeat six original level 150 opponents, complete the extended personal sequence and renew its first paid source for a further useful outcome. |

Admission also requires the authentic current native Job and claim, level 100, earned and effective Transcendent family mastery, the original learned techniques, and any research necessary for the authored mechanic. Frost requires its earned Guardians; Destruction and Evolution require a learned cohort when the lesson uses it; Iron requires Tempered Counter for the extended lesson. A high level, native Job or copied ledger tag alone does not satisfy these requirements.

The private chambers use the native dungeon spawn and death owners. Opponent health, level scaling, AI, damage, player resources and cooldowns retain their normal behavior. Each original roster is inserted once. Its bounded join phase shares the existing custody deadline and verifies the same actor session and actual world entity identities before combat becomes eligible.

Every completed stage requires a separately saved native player return receipt and the corresponding original world record. A restored pending record cannot recreate a paid source, original enemy or victory. Interrupted combat enters failure/return recovery; an already confirmed original defeat still requires its own safe physical return and native checkpoints before any award.

## Native verification inputs

The CI matrix runs a fresh configured Alpha 2 world for each of `destruction`, `frost`, `evolution`, `plague`, `iron_body`, `creation` and `void`. Each process must execute the exact listed original GameTests: the negative admission case and that identity's positive journey. The Plague process additionally exercises the original shared damage sequence's reentrant unpaid fatal rejection controls.

The positive component declares a historical native Job, S licence, Transcendent family mastery and the minimum prior kit research. Its finite starting character is level 150 with Intelligence and Vitality 180, the other four recorded native stats 150, 390 remaining skill points, 19,000 mana, zero credits and ordinary unenchanted diamond equipment. Creation starts with 32 owned iron ingots. One initial full-health setup occurs before the first admission. The component supplies no earned S encounter, Fragment, Authority history, trial victory or God qualification.

The same original vulnerable Survival body then performs normal learned casts, native attacks, supported movement and original portal interaction. The component never supplies native payment/death events, replaces an enemy, disables its AI, refills the actor, sets a later stage or bypasses the original return. Research and licence acquisition are declared earlier inputs, so this component cannot certify a natural first-Job campaign.

Before the first S entry, the driver spends from that same 390-point bank through the original loaded-position stat panel action: Strength button 0, ten points per input, at most 39 inputs. It reads the original Gate snapshot after every input and stops at the first `soloAllowed` result. It verifies the exact point debit and Strength increase, unchanged other native capability fields, inventory, resources, actor session, claims and Authority ledger. The original starting record is unchanged. The journey evidence and console retain the same actor and Gate, input order, before/after points and native power, and actual Gate ownership after native entry. These observations cannot qualify the separate later God admission.

The expedition rank comes from the actual generated native Gate linked to the original entry and instance. A definition may permit several ranks; this particular Gate must be S. Expansion's authoritative rank owner must also report ordinary S, so its SS, National and GOD instances cannot qualify through their native S carrier. Every paid fatal uses the complete original Incoming/Pre/Post damage sequence, its exact damage container and source, and the original lethal amount. A later or nested unpaid hit cannot borrow an earlier positive paid cast, even if it reuses the same actor, tick or damage source object.

## Protected donor God scope

After the returned Divine stage, the same actor must satisfy native solo admission and enter the actual donor GOD Gate. Earned Divine does not automatically satisfy that gate's ordinary strength requirement; the current declared start is below it and the driver lacks an earned readiness continuation. See the [source-linked God readiness assessment](shared-monarch-god-readiness-development.md). The native dungeon factory must then produce the original protected boss. The observer requires the donor protection gamerule, unchanged boss maximum health, no native Shadow identity, no Divine Blade, no open altar exception and a live original boss throughout the observations.

| Identity | Required independently observed original routes |
| --- | --- |
| Destruction, Evolution, Plague, Creation, Void | Native melee and a canonical paid Monarch source through the original shared hit method |
| Frost | Native melee, its paid domain and its original paid guardian source |
| Iron Body | Native melee, followed by native melee while the exact original positive paid Iron manifestation lease remains current through the damage callback |

The observer verifies actual positive damage within the original post-armour ward amount. It also attempts and rejects external raw scope use and replay of an actual retained paid lease. The compatibility owner adds no percentage-of-health floor or invulnerability. Iron's manifested native attack is recorded separately from `PowerTargets.hit`; ordinary raw reflection is not relabelled as a paid route.

This component qualifies protected donor combat routes only. It does not claim that the God was defeated, that God loot was acquired, or that the player returned from a completed God encounter.

## Running and retaining evidence

Use a clean committed checkout with the pinned complete runtime prepared:

```sh
python -m unittest discover -s tests -p 'test_alpha2_shared_monarch.py' -v
python tools/fetch_addon_dependencies.py --full-pack
python tools/run_alpha2_shared_monarch.py --source COMMIT_SHA --identity frost
```

Replace `COMMIT_SHA` with the full current committed SHA. The runner refuses dirty or changed source, missing or substituted cases, skipped/failed native cases, a nonzero process exit, the wrong configured profile, changed declared starting resources, missing original payments, copied return identifiers, missing or changed native checkpoint files, an unrelated Divine parent or insufficient protected donor route observations. Its four-GiB free-space guard remains active while the native process runs.

Each result directory under `addon/build/alpha2-shared-monarch/IDENTITY/` retains the exact source hashes, command, original console, native XML, actual runtime world, five original player/world return snapshots and protected donor observations. The separate workflow matrix uploads these records even when a component fails. The host rejection tests use synthetic examples only to prove rejection behavior; those examples are never passing native evidence.

On an observed GameTest failure, `journey.failure.original.json` retains only the return checkpoint references and hashes already collected by `verifyReturn`, observed S-investment inputs, a bounded failure message and progress counters. It performs no new game-state save or return award. This diagnostic has status `failed`; it cannot replace the required passing journey, God observations or XML result. A process killed before a failure callback may leave only the original checkpoints and console. The original `011c998` Plague replay exercised this writer with zero returned checkpoints when ordinary S admission rejected the actor; that failure is not a completed expedition.

## Current verification limits

The current shared production implementation, positive driver, donor input corrections and both reentrant native rejection cases compiled. The full development JVM suite passed 1,868 tests in 392 classes without failures, errors or skips. All 51 Alpha 2 host verification tests passed, including the three new shared evidence rejection tests. The development record and source/report hashes are retained in `docs/verification/alpha2-shared-endgame-development-20261211.json`.

No positive seven-identity native campaign or protected donor combat result is claimed by this source commit. CI must establish those results from its exact committed source. The persistence tests cover strict decoding and pending/failed/returned state distinctions, but they do not substitute for an actual interrupted-process restart and rejoin qualification. Natural first-Job progression, a God victory/loot/return and rendered Survival acceptance also remain separate verification scopes.
