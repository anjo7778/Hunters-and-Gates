# Personal Monarch trials

All nine Monarch identities are private by default for players and authenticated native NPCs. Awakening does not notify the Association. Use Power Settings → NPC mastery → Your Monarch identity, or `/huntermonarch identity status|conceal|reveal`. Revealing informs nearby visible witnesses; concealing prevents new formal disclosure, while earlier witnesses remember. Visible combat effects remain visible. [Identity controls and NPC choices](MONARCH_PRIVACY.md) describe the saved knowledge rules.

## Entering and leaving

The seven generic player routes and all nine native NPC adapters use a dedicated, single-owner native instance in `huntersgates:monarch_trials`. Native player Shadow retains its job-change and Shadow-system progression. Player Judgment retains its separate Hall progression. Native job-change participants, enemy targets and damage are restricted to the original candidate and genuine owned summons.

1. Earn the original native Monarch identity and claim, effective Transcendent mastery, and the technique prerequisites shown by status. Players must also finish their native System and Job Change.
2. Consume one authentic matching fragment using `/huntermonarch authority attune` from the Overworld.
3. From clear, supported Overworld ground, use `/huntermonarch authority begin partial`. Leave the ordinary NPC raid party first and finish any current dungeon journey.
4. Complete the status-listed ordered actions through genuinely paid powers, defeat the four original vanguard elites, then defeat the original guardian. Costs, cooldowns, owned materials, summon lifetimes and normal combat damage apply.
5. Return and prepare before entering `/huntermonarch authority begin complete`. This opens a different instance. The original attunement fragment is consumed only once.

Use `/huntermonarch authority status` for the next action and `/huntermonarch authority abandon` to return without an award. An unrelated player, NPC or copied summon tag cannot provide trial assistance. An existing runtime ownership lease authenticates genuine earned summons. Ordinary raids keep their existing party rules.

The current personal encounter has four native Vindicator elites and one native Ravager guardian. The guardian opens only after all four original elites are confirmed dead. Partial uses native level 75 and Complete level 100 for both players and NPCs. These are authored solo encounter levels; the pinned native mob adapter supplies their actual combat statistics. Older level-100/150 diagnostic victories remain source-specific historical evidence.

## Personal proof and recovery

New journals use `solo_expedition_v6`, with `solo_expedition_v7` for Complete Evolution. Stored v3–v6 journals retain their original action meanings. Historical group-assisted awards are never relabeled as solo victories. Creation rebuilds its expired guardian with a fresh paid cast and additional owned iron. Evolution proves its personal Carapace and manifested strike before deploying its pack, then requires that same paid, finite pack to assist against another original enemy. Judgment proves incoming harm, a personal Verdict response and real defensive actions; its later self-heal must come from the same paid Verdict source.

During Complete Iron Body, an actual paid Rebuke impact reserves a native weapon opportunity before unrelated custom offense can spend its short counter window. The impact retains its original target, payment, finite allowance and expiry; movement, attacks and combat rolls remain native.

A failed attempt preserves earned earlier stages and the original fragment history. Returning preserves the existing character, equipment wear, resources and cooldowns. Removed dimension-transfer bodies cannot detach the registered body's owned equipment. If the exact return point has become unsafe, recovery searches supported clear Overworld ground and updates the native NPC's physical home checkpoint.

Native NPCs prepare through their existing idle, party, fatigue and 90% health readiness checks. An authenticated, attuned NPC may spend its own finite regeneration gear while resting for a permitted next stage. The normal artifact owner applies its charges, shared cooldown and native effect; preparation does not admit a trial, grant Authority or disclose the identity. NPC Partial and Complete remain governed by the saved Authority permissions.

An interrupted continuous trial cannot resume or grant a new award after restarting the server. The saved return journal reserves the same native NPC presence, returns the original body and permits a fresh trial. If the optional Society owner is unavailable, the NPC recovery remains pending until that owner is available again.

## Development verification

All nine prepared native NPC campaigns pass both Partial and Complete in distinct personal instances at `9fdca728e409fde6de86d91356f54c61d7526f61`. The independent auditor reads actual saved NBT, original fragment custody, paid resource debits, the original enemy roster and the native guardian gate. All eight tampered-evidence controls reject. All 1,277 JVM tests pass at that runtime source.

The final native integration, Society-absent suite, real separate-process recovery and rendered client checks are recorded with their exact source boundaries in the [completion evidence](verification/monarch-authority-20261208/monarch-completion/README.md). The actual restart check preserves the saved voluntary identity choice and returns without an award. Rendered controls are in Power Settings → NPC mastery → Your Monarch identity.

Current campaign prerequisites and equipment are explicit: S-rank Tankers for Creation/Iron Body, Fighters for the other seven, initial AGGRESSIVE disposition, native ANCHOR/PRESSURE preference, one S weapon and four S armor pieces. Before the first admission, each two-stage candidate owns four regeneration rings (24 total charges), four mana hearts (20 total uses, restoring the NPC's existing native fatigue capacity) and one lifeweaver pendant. Creation starts with worn gear and 63 owned iron. Original ownership and decreasing recovery charges are checked through returns; no supply is added after entry. Bounded retries use production readiness and actual home recovery. No in-trial resource resets or later Authority facts are supplied. This verifies prepared solo progression; it does not establish a full acquisition playthrough, guaranteed NPC victory or statistically measured endgame balance. Production NPCs keep their individual personalities.

The required PR campaign runs the exact nine cases in a fresh world and independently audits the actual saved state and native payments. It also requires eight tamper controls and three original-player controls. Run it locally with `python tools/run_monarch_solo_matrix.py test-results/monarch-solo-campaigns`, followed by `python tools/check_monarch_solo_matrix_controls.py test-results/monarch-solo-campaigns`. The wrapper explicitly enables `-PmonarchSoloCampaigns=true`. Direct journey diagnostics require that flag as well as their test filter. The ordinary native suite retains the shorter ownership, privacy and lifecycle controls without repeating the long campaigns.

The journey harness bounds actual combat at 17,000 world ticks and recovery separately at 48,000 ticks for the two-stage campaign, with at most twelve attempts. Each live Authority session retains its production fifteen-minute limit and authored action deadlines. A separate native control verifies that disabled progression spends no recovery charges and that permitted preparation reaches readiness using the original charged ring, while retaining concealment and attunement.
