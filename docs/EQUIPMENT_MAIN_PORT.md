# Equipment port onto current gameplay source

Base main a0625af3167a63fcda095591b7171730f6727e6a, addon 0.5.0-alpha.2.
Reviewed visual candidate 88cddb2ad3e48ef23df3d9c3e39f10e40bc91b97.
This is a separate integration branch, not a replacement JAR or a main
branch merge. Only the required armor bridge, shared client visual
quality preferences, six original pack generators and their dependencies,
test fixtures and additive mixin registrations were ported.

The existing main settings, Society, world policy, power gameplay,
mod version, native SLR dependencies and locked pack remain unchanged.
No asset replaces another main file. WoM and Epic Fight dependency hashes
match the reviewed visual branch. Normal all-family client testing remains
the default, and runs separately from the equipment fixture.

-PequipmentPortSmoke=true -PfullPackRuntime=true selects the disposable
client-equipment-port-world directory and generates six optional packs
for that fixture only. It runs the real combined native gear plan:
three equipped stands, native baked swords, separate glow opt-outs,
actual animated armor and native sword trail, four real WoM attacks with
all six packs selected, and exact resource/stack restoration. The
dedicated verifier requires all 19 screenshot hashes and strict native
receipts, with a distinct main-equipment-port-only scope. The existing
main all-family test is neither removed nor replaced. This source port
still requires native and gameplay regression results; it does not claim
shader compatibility for the newer gameplay tree, main integration,
managed installation or a release. The optional armor mask bridge
retains the earlier two-pack and quality checks.

The main addon stays at 0.5.0-alpha.2. Do not install an older visual
branch JAR. Any future delivery must use the then-current gameplay
source and be reviewed against other active feature branches.
