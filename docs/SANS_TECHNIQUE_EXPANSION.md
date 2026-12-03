# Sans additional techniques — implementation checkpoint

Six player-only techniques extend the verified Colossus source without renaming any legacy skill. They require native level and the authored earned mastery band (not level alone): Bone Lance 15/B, Soul Impact 35/I, Soul Restoration 38/I, Soul Grip 41/A, Bone Vortex 55/A, Soul Crush 55/A.

The local Sans catalogue now contains **43 registered abilities: 42 ordinary
techniques plus Sans Authority**, up from 37 before these six additions. Gaster
Colossus was already included in the previous 37; its earned roster slots do
not add separate abilities to this count.

The implementation uses the existing native skill registry, projectile collision, temporary bone field, damage and control leases. Restoration is a self-only 15% max-health heal after the exact successful native commit. It cannot heal at zero mana, revive, overheal, or run by direct engine invocation. Other families and existing skills are unchanged. Bone Vortex combines a finite rotating bone allocation with a pulsed pull field; Soul Impact applies native damage and knockback, not a fabricated Epic Fight stun. Damage, pulse duration, and radius are provisional tuning. Native mana bands remain LOW/MEDIUM/HIGH/APEX as appropriate until the full family percentage-cost integration is verified; these are not promises of exact percentage costs. Level compression, remaining techniques, Osteoforge, and Job/Authority trials are separate pending requirements.

Generated catalogue ordering, exact kit evidence, and player/client fixture
admission include the six additions. Dependency-free catalogue tests check the
exact level/mastery rules; Minecraft-linked PowerEvolution admission assertions
run in GameTest so the plain JVM test suite does not load native entity classes.
The native tests cover unearned mastery, level-minus-one rejection, exact
threshold admission, player-only scope and paid self-restoration.

At combined integration source `6b37c95728996733e5cfc771d4da6bed1aec2ff7`, the
Java 21 full-pack build and all four source sets compiled. Verification passed
**241 JVM tests**, **499 full-pack Minecraft GameTests**, **295 GameTests with
Hunter Society absent**, and **239 Python tests**. The native executable sources
are unchanged from the fully tested `e634d4c2` tree; this latest integration adds
the client-only Eye scenarios and evidence contract. Generated-content and
licensed-asset checks passed as well. The older published `686157f` client run
passed its 296-ability contract; the newly added menu/Eye acceptance is tracked
in development PR 69 and must pass before promotion. See the
[Colossus integration receipt](SANS_COLOSSUS_COMBAT_CORE.md#current-integration-status--2026-12-02).
