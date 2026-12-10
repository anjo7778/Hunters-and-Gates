# Original coastal ferry failure and focused diagnosis

Source `8e484afde605f77270f5cdfa8c541942a9f55fa2` failed the original rendered coastal ferry gate in [run 48493510961, job 148969999786](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48493510961/job/148969999786).

The native process completed, but its result correctly reports failure: the disposable passenger died while attempting the first paid outbound boarding. The actual native death message is `HG_Modern_Test drowned`. It bought one original ticket for 2 Gold. There is no successful boarding or completed ride evidence.

The earliest client diagnostic already reports void air below the setup position at x2944.5/z-1674.5, followed by a long fall while client health remains20. Later observations show the passenger in water, then at gravel y50 with declining health before drowning. Zero mob damage events were cancelled. This does not establish why the position was unsupported or whether native chunk delivery, actual construction, or another cause is responsible.

Original artifact16387092311 was retained unchanged (174122bytes, SHA256 `e23ac4b5c915a1276afe2c16ff5f5c0b570ed6d42cbd5ba59adef7bd8b72b5b5`), together with the original job log, result and two captures. Failure evidence remains authoritative.

The additive clientTest diagnostics read the original server setup through getChunkNow only, then reuse the existing bounded read-only native observer for ferry client/server support, posture, applied damage and push history. They do not force chunks, change input, heal, cancel damage, move the actor, invent geometry, alter native admission, extend the timetable, or change any original verifier. Existing setup teleport remains unchanged.

The separate push/manual diagnostic workflow is restricted to the authorized progression development branch. Its coastal ferry job steps and native/verifier bodies are identical to the original modern-world workflow; only its branch condition and independent concurrency group differ. It is focused diagnosis, not full foundation, merge or release qualification. All original combined acceptance requirements remain mandatory.


## Native local diagnosis and stricter setup follow-up

The exact clean5a157fcd1 local rendered fixture completed both real paid ferry legs, the required24-second native pause, normal shutdown and same-world reopen (process0,632.547seconds). This was one focused diagnosis of the retained real CI drowning, not a broad local replacement for CI. The native result was retained unchanged, SHA256 `08ad528a1ca19b22a85d7cc25e820aacb192bf6cc517cc43a18ccaf00ca6bd06`.

Its new original-setup observation proves that the first boarding position had no loaded FULL server chunk before the original survival/teleport setup. The client initially reported void air, then received a real original MTR platform and stayed supported. The return setup already had the loaded original platform. This identifies an inadequate position-only setup predicate; it does not establish every cause in the earlier CI death.

The unchanged independent ferry verifier correctly rejected my5a diagnostic producer: setup observations had been inserted into `journeys`, which must contain exactly the two completed real trips and their reload. That failed verification and original report remain retained. Correct the producer to use the existing separate `native_journey_observations` owner; do not alter the strict journey-inventory check or rewrite the original failed report.

The ferry-only setup correction waits for the actual native client platform receipt while the disposable observer remains in its pre-journey spectator positioning state. It then checks the real loaded server platform and native survival state before any original boarding input. No support is constructed, chunk explicitly requested, route preloaded, damage cancelled, actor healed, door changed, timer extended, or travel skipped. The original setup teleport occurs once, before the journey. Ordinary survival flags must be restored and synchronized before original paid boarding starts.

These are stronger fixture preconditions and a diagnostic producer correction. Required current-source native and original independent rendered qualification remain outstanding until actually executed and passed. No shared gameplay source or original verifier changes are involved.


### Native Survival policy correction

The firstf6c955d2d focused native attempt correctly failed the newly mandatory no-flight assertion (native result failed, process0). Its original failed runtime/report are retained. Pinned Minecraft bytecode explains why: ServerPlayerGameMode.setGameModeForPlayer saves the old flying bit, calls GameType.updatePlayerAbilities, then ORs the old flying bit back into the result. The plain native Survival policy itself clears flying, mayfly, instabuild and invulnerable. Final saved NBT subsequently shows ordinary Survival and false invulnerability/flight; it cannot replace the earlier failed assertion.

At the end of this disposable ferry positioning boundary, explicitly call that native Survival policy and synchronize abilities before the existing no-flight/no-invulnerability checks. This removes flight introduced by the fixture's own positioning mode; it grants no resource, permission, movement, invulnerability or paid boarding. All original native travel and strict independent verification requirements remain.

The separate optional-provider CI offline contract also needs to enumerate the newly added progression-slr-acceptance metadata job and exact explicit development dispatch alternative. Preserve all eleven original execution leaves, their profiles, same-repository PR guards, original main-PR collector and77critical steps. The retained802native(hunterlife) job failed this offline contract before any native candidate execution; it is not evidence of a HunterLife gameplay failure.
