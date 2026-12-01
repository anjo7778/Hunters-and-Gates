# Asset-first visual handoff to current main

Main snapshot: `e115afbd828bc4453c1608c635f6610a1014b07f`
Visual snapshot: `c345b9d5e3c30a6454885e77fcbfd23e4eb6806d`
Common ancestor: `f884da05303ab79cb5c8c975134e4aa15d5f5794`

A three-way tree comparison found 205 visual paths without overlapping
main edits and 22 shared-file conflicts. This first stage deliberately
imports only the original resource-pack sources, generators, original
bundled resources and the five read-only palette/icon catalogs needed
for deterministic source validation. It preserves the 35 licensed
external asset records and adds the 27 original visual records through
the already reviewed first-party verifier. No combat, awakening, NPC,
society, country, renderer hooks, entry permissions, live dependency
locks or gameplay source files are overwritten. The catalogs are not
registered as new gameplay systems in this stage.

The dedicated handoff workflow verifies all pack/preview generator tests,
reproduces all nine ZIPs using the main snapshot's hash-pinned dependencies,
compares two independent builds, verifies provenance and packages the
exact candidate inventory. The ordinary main client regression, addon
build/unit tests and packaged-JAR provenance remain mandatory. This stage
is not publication or a managed resource-pack pin update. CI artifacts
are temporary and must not be written into the player's managed lock.

The separate read-only merge audit runs a real three-way Git merge of the
exact main and visual snapshots in a disposable checkout. It emits only
an inventory, conflict-marked source files for human/Codex reconciliation,
and merge diagnostics. It never pushes or updates branches. The remaining
shared files include the production PowerConstruct/PowerEffect entity
and renderer paths, PowerEngine/PowerCombat, registration metadata,
Gradle/test routes and release/evidence validators. All new main family
operators, native Society/commerce/country services, without-Society
validation, asset notices and release safeguards must survive their
reconciliation. Do not adopt the older visual tree as a replacement for
current main. Full integrated runtime and shader verification, a current
main reconciliation and coordinated Studio release remain required.
