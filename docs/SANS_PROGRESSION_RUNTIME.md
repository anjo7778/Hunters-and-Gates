# Sans progression runtime

> **V2 branch:** Colossus requirements are replaced by earned personal combat, with completed legacy certificates preserved. Post-God evolution is separately earned. See [Sans V2 gameplay](SANS_V2_GAMEPLAY.md). Existing Authority/God claims and native job/resource owners remain authoritative.

This is the current runtime guide for the implemented progression and route adapters. `SANS_NATIVE_PROGRESSION_FOUNDATION.md`, `SANS_NATIVE_SOUL_WARDEN.md`, and `SANS_BRANCH_CERTIFICATES.md` record earlier implementation checkpoints; their statements that selection, the sixth certificate, or stage modifiers were unavailable are superseded here. The complete intended design remains `SANS_FINAL_DESIGN.md`.

## Native jobs and earned progression

Ordinary Sans techniques retain their native learned-skill identities and existing earned mastery. The new Transcendent qualification requires the effective level-100 threshold, existing earned Transcendent mastery, all six post-Master branch certificates, and the independent Transcendence trial. It can be earned while keeping an existing native job. Existing Colossus capacity challenges still use existing earned Transcendent mastery alone.

The first Trial of Judgment is available at the effective level-40 threshold when the existing native Job Change quest has reached its real selection state and advancement-point requirement. Complete its six chambers, return safely, and use `/hunterjudgment claim` to reopen the actual native selection screen. Selecting Soul Warden consumes the native claim and completes the native quest. It never replaces another native job, grants Shadow Monarch abilities, or permits a direct assign command to bypass the trial.

The supported native level-cap rule scales thresholds from 1 through 100 to a positive cap below 100. It reads the real `SystemAuthorityManager.levelCap` policy; it does not infer a cap from the player's current level.

| Native stage | Health maximum | Mana maximum | Stamina maximum | Regeneration | Sans magic |
|---|---:|---:|---:|---:|---:|
| Soul Warden | +10% | +10% | +10% | +10% | +8% |
| Sovereign of Judgment | +20% | +20% | +15% | +20% | +15% |
| Absolute Judgment / earned God stage | +30% | +25% | +20% | +25% | +20% |

These are stage totals. A later stage replaces the earlier modifier. Updating maxima does not refill current health, mana, or stamina. Ordinary learned regeneration modifiers remain separate. Sovereign requires the actual finished Soul Warden native job plus the new Transcendent qualification.

This development branch supplies earned fragment attunement, the continuous Authority trial, a separate user-approved God-qualification quest, and the continuous Ascension trial through the existing world-power owner. SLR 1.3.3 has no built-in God-ascension API, so the addon quest supplies that explicit prerequisite without rewriting native rank or job. A display rank, old learned skill, native System flag, certificate copy or profile preference cannot manufacture a claim. See [earned Authority and God progression](SANS_AUTHORITY_RUNTIME.md) for the commands, gates, persistence and recovery rules.

## Certificates and Hall

`/hunterjudgment status` shows the saved branch goals, native job readiness, and completed chamber checkpoints. All six certificates use the existing bounded anti-replay mastery ledger after ordinary Master is earned.

Osteoforge now has actual native evidence: three useful hostile hits in each of Agony, Staff, and Moonless; three successful native defenses; two safely restored transitions in separate encounters; and four eligible encounters overall. The source must match the owner, paid source, native equipment, form, and current generation. A pre-damage opaque witness preserves valid lethal hits without granting arbitrary dead-target credit.

`/hunterjudgment enter job` enters the six-chamber trial. `/hunterjudgment enter transcendent` enters the independent seven-chamber trial. The earned higher gates admit `enter authority` and `enter ascension`. `practice <trial>` replays a completed trial without a new reward. `/hunterjudgment leave` preserves completed Job/Transcendence checkpoints; `abandon` also clears those unfinished checkpoints. Authority and Ascension require a continuous attempt and restart after interruption. The return journal records the real origin before transfer and supports recovery after interruption.

Rooms count useful effects from the exact completed native cast receipt, not a button press or an ability name. Misses can spend their ordinary native cost but cannot satisfy a useful-action objective. Hall enemies and the authored boss are excluded from native reward, daily-kill and shadow-XP farming. A room does not begin its combat clock until the owner and every expected guardian are actually entity-ticking. The dedicated dimension is also present in the native GameTest flat preset, with a test requiring equality to the production dimension definition.

## Dimensional Shortcut

Dimensional Shortcut is effective level 95 / Master, costs 18% of actual maximum native mana once, has a 60-second native root cooldown, and channels for 60 stationary ticks after ten seconds without hostile pressure.

The only discovered native waypoint owner in pinned SLR 1.3.3 is `ShadowExchangeManager`. It requires an actual Shadow Monarch native vessel and its actual Shadow Exchange permission. Soul Warden does not grant that permission. A Sans owner with that compatible existing native job may use their own already-discovered route; other owners receive a clear unavailable-prerequisite response.

1. Discover an anchor through the native Shadow Exchange system.
2. Use `/huntersans waypoint list` and `/huntersans waypoint select <1-7>` to select your own existing slot.
3. Leave hostile pressure for ten seconds and cast the normally learned Dimensional Shortcut skill.
4. Stay still for three seconds. Movement, an intervening cast, pressure, a changed anchor, a newly blocked destination, native action denial, or an expired source cancels the channel.

Only a loaded, safe native landing is accepted. The adapter rechecks the exact owner, anchor identity and unchanged native anchor data throughout the channel. It preserves native dungeon/castle restrictions, forbids Judgment Hall routing, and invokes the native completion owner. Success consumes the native one-use anchor and starts the native Shadow Exchange recovery clock. An interrupted paid channel keeps its normal root cooldown and does not consume the uncompleted anchor. There is no coordinate-entry, waypoint-creation, job-grant or entitlement-grant command in this adapter.

## Acceptance evidence and limits

Actual pinned native tests have exercised the paid 18% route, no early travel, sixty-tick completion, native anchor consumption, native recovery, movement interruption, and preservation of the existing compatible job. The actual native Soul Warden selection test now also verifies all three +10% maxima, the combined native regeneration amount, and no refill or duplicate modifier on refresh. The first level-40 Hall test has exercised actual dedicated-dimension admission, an uncredited paid miss, eight ticking guardians, a useful paid Lance witness, native reward exclusion, partial-checkpoint behavior, resource spending, and journaled return.

These focused receipts do not establish a complete six- or seven-chamber human playthrough, cross-dimension route presentation, or final crowded-combat balance. The unavailable-gate client gallery records a real native dispatch with zero committed receipts and unchanged native state, then captures its denial screen. It does not count those gates as a successful attack or a rendered combat effect.
