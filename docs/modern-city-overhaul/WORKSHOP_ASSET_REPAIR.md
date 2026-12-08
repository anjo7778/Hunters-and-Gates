# Original public workshop hardware repair

## Scope and admission

The source adds bounded material-backed replacement of the municipal supplier's
original crafting table and furnace. It uses the existing `RepairJob`, actual
public stock barrel, repair crew, native placement writer, one-gold work fee and
ordinary wage owner. It adds no ledger, cargo type, production recipe, material
source, currency, price or clock.

The explicit template policy is `modern_furnished_v5_workshop_assets`. The real
fresh-authorized branch in `InfrastructureServer` calls
`InfrastructurePlan.create(...existing owner capabilities...)
.withWorkshopAssetRepair()` before the existing coastal and road admission.
Only the already admitted rain-water supplier is enrolled. The new supplier
inherits its existing repair-supply, ore, water and rain capabilities; it is not
another structural-repair, procurement or power-pilot facility. Its native
layout, original access points, rooms, site and stock owner remain unchanged.

Existing planner overloads retain their previous policy choices. Reopening a
world restores its exact saved template identities and fingerprint through
`withSavedTemplatePolicies`; this feature does not migrate an existing finite
or rain-water supplier. The separately owned Phase 6 industrial workshop
machines, providers and scheduler are outside this change.

The only newly admitted hardware cells are:

| Asset | Original position | Finite repair input | Existing intake quote |
| --- | --- | --- | ---: |
| Crafting table | `minX + 9`, `groundY + 1`, `maxZ - 4` | One ordinary crafting-table item | 4 gold |
| Furnace | `minX + 10`, `groundY + 1`, `minZ + 12` | One ordinary furnace item | 16 gold |

Observation requires the actual template block at that cell, a bound original
plan, the exact public country/city/workshop property, no renter and no lock.
The original furnace may be lit when threatened, but its fixed facing must
match the original template. Noncanonical furnaces, foreign blocks in these
cells, private assets and the source barrel are not hardware repair records.

## Material, work and native contents

An ordinary explosion observation retains only the existing original block
record. After the actual cell becomes loaded air, the repair consumes the exact
default-component replacement item from the original source barrel. Modified
items and raw ingredients cannot substitute for finished hardware. An eligible
engineer must actually attend the site for automatic work, and the existing
one-gold fee and wage are paid only after the native writer verifies success.
The existing on-site sponsor path uses the same material and placement checks
with its original player-wallet payment contract.

The source barrel is also the worksite barrel. No material courier is created
from the supplier to itself, and no supplier delivery sale is charged. For a
currently missing recorded asset with no required stock, the existing public
terminal can quote one ordinary finished hardware item held by a player. The
ordinary live demand, distance, wallet, treasury reserve, capacity and custody
checks still govern the actual sale. The crafting table uses the existing
repair-intake quote; the furnace uses the existing development-intake quote.
Once native stock satisfies the requirement, that hardware demand disappears.
The missing bench cannot produce its own replacement from raw planks.

A furnace replacement is a newly placed ordinary native furnace in its original
orientation, unlit and empty. Success also requires zero native `BurnTime` and
`CookTime`, no used-recipe credit, no custom name and no lock. Those native
integer fields are read at their full width. No furnace NBT, stored item, fuel,
cooking progress, output or experience credit is reconstructed from a snapshot
or replayed from the destroyed machine.

Preexisting block entities and occupied cells are never overwritten. A
surviving furnace keeps its actual inventory and process. If a synchronous
native callback changes the newly written furnace's inventory or process, the
attempt receives no restored-work credit, fee or wage. The writer preserves the
block entity and retains the consumed hardware unless rollback can prove that
the attempted cell returned to air without a block entity. It never empties or
resets a native machine to make the check pass. The existing reconstruction
inspection may later advance past an occupied cell, but does so without
promoting it to paid restored work or refunding material that still exists in
the world.

Pending hardware repair does not revoke the source's global infrastructure
readiness. Stock access, intake and the repair employer need that existing
readiness to repair the source. Individual crafting and smelting actions
continue to check their actual original bench or furnace, so a missing machine
still blocks the production that needs it.

## Labor and recovery limits

There is no guaranteed spare supplier engineer. Registering a workshop creates
its existing business and cash, not a new civilian. Ordinary employment may
assign up to eight people to a business; it sets no minimum supplier workforce
and reserves no separate repair position. Health, incidents, attendance and
other retained work can further reduce the eligible crew.

The normal development owner admits HOUSE only after SHOP is commissioned, so
normal fresh admission has at most one active development engineer at a time.
Even one active project can occupy every available supplier engineer when the
workshop has only one. The original crew eligibility still excludes development
assignments; ordinary free repair workers are selected first.

To break that reachable wait, the original development owner may yield its
engineer to a current hardware repair only when ordinary crew reservation found
nobody. The exact new-policy repair must already have its real finished input,
safe loaded missing work cell, original public source account and one-gold
funding. The development project must be uncommissioned, retain its original
admitted lot and blueprint identity, and carry no item, quantity or return duty.
Its original engineer must be healthy and incident-free, WORKING at that same
source with no trip or destination, and physically present at the original
locker, bench or furnace endpoint. A passenger, absent body, different provider,
retained cargo or unavailable material cannot trigger the handover.

Under the existing reconstruction guard, the development owner clears only its
worker assignment and immediately reserves that same identity on the existing
repair job before notifying or touching native navigation. It then clears the
old transient construction intent. Project identity, cursor, repair index,
escrow, native inventory, wage history and body position do not change. Existing
development eligibility excludes that repair reservation, so normal development
cannot immediately reacquire the worker. Repair uses its ordinary actual
approach, material write, settlement and release; subsequent normal development
may reserve an available engineer again. This adds no person, scheduler, cargo
transfer, pose change or recipe dependency model. It is bounded local hardware
priority, not a general interruption mechanism for construction.

Automatic repair still waits if no eligible engineer reaches one of those
source endpoints, if cargo or an active trip must first finish, or if funding,
real stock or native access is unavailable. The existing on-site sponsored
repair remains a player recovery path using actual supplied hardware. The
component controls do not establish an unassisted traveled recovery for every
such condition.

A destroyed original source barrel remains an explicit unresolved bootstrap
case. Its contents are not copied into a replacement, another inventory, a
ledger or courier cargo. Hardware repair remains pending while its actual
material owner is absent. Loss of the original supplier terminal also blocks
the player intake path. No substitute terminal, inventory, raw material source
or unrecorded-machine recovery is supplied here.

## Verification scope

The workshop increment at source
`6a87604c5059f4c1c25f493c2d1f8e290d471c87` compiled with the full pack and
passed all fourteen dedicated native component cases in a fresh process with
normal world saving and exit code zero. The retained run is
`workshop-assets-6a87604-28e83d8c`; its result XML SHA-256 is
`21dc10da0fb7363eb8bb8e747af79e944e5bae702b64aeae32753c5fcbf3040a`.
That source also passed 1,064 JVM tests in 253 suites and the native/client
compilation and runtime-isolation checks. These results qualify that exact
component source. Later movement, sleep, boarding and road-arrival changes
require their own source-specific rerun; no whole-city or combined integration
acceptance follows from the predecessor results.

Nine `NativeSocietyWorkshopAssetRepairGameTests` cases cover finite stock and
modified-item refusal, missing engineer attendance and funding, original save
decoding, empty furnace reconstruction without inventory or process replay,
actual player intake at the existing 4/16 quotes, one-gold fees and same-cycle
wage conservation, no self-delivery sale, surviving and foreign block entities,
exact public/policy/cell admission, preserved legacy behavior, and the explicit
lost-barrel hold. Native neighbor callbacks test both a populated furnace and
an empty furnace with nonzero 65,536-valued integer process counters. Both
changed machines must retain their consumed input and receive no paid work.

`InfrastructureWorkshopAssetPolicyGameTests` checks the new fresh planner chain,
unchanged native cell layout and reservation geometry, no capability escalation
for older or absent suppliers, and exact native SavedData round-trips/reopen
fingerprints for finite, rain-water and new asset policies. The registry and
SavedData checks use the existing native infrastructure-test convention rather
than an artificial plain-JVM substitute.

Separate `NativeSocietyWorkshopAssetDutyGameTests` controls exercise the original
reconstruction entry point and development assignment owner for the sole-worker
handover, retained project/cargo/account boundaries and reacquisition after
repair. They are included in the fourteen-case predecessor result above.

These are bounded component fixtures. They explicitly author finite inputs and
damage, and position an existing native engineer at the tested endpoint. One
furnace setup invokes a single declared native callback to create genuine
pre-damage process data; it does not represent elapsed-time smelting. The tests
do not establish a naturally traveled worker recovery, a generated whole-city
scenario, uninterrupted downstream production, new-JVM machine restart,
arbitrary mod callback transactions or
crash atomicity across native inventory, player-wallet and Society saves.


## Original intake terminal recovery — additional review increment

The existing `modern_furnished_v5_workshop_assets` cohort additionally records its exact original
lectern terminal. A native engineer must attend and consume one plain lectern
from the original surviving stock barrel. The fixed facing is preserved;
book/power state is not replayed. An actual empty native lectern is required
after the write. A changed or occupied cell cannot authorize restored work.

When the original terminal is loaded air and its current recorded repair is
actionable, a player may crouch-right-click the exact surviving public supplier
barrel while holding a plain lectern. The existing municipal intake transaction
purchases at most one missing item for the existing 12-gold development quote,
retaining normal wallet, treasury reserve, ownership, distance, capacity and
stock checks. An intact terminal, nonair replacement, remote player, modified
item or existing replacement stock cannot authorize this emergency purchase.
Ordinary sales still require the original terminal. Native barrel extraction
remains blocked. No new ledger, worker, container, route or resource is created.

This is a narrow bootstrap for a lost terminal with surviving storage; it does
not recover a destroyed stock barrel, automatically acquire a lectern, or
bypass an earlier blocked record in the same ordered repair job. The new native
component case covers declared book-containing original, restricted sale and
empty reconstruction, not a naturally occurring disaster or a new-process
restart. Actual compilation and GameTest execution are still required.


## Native stock-barrel bootstrap — stacked review

The exact original public supplier stock cell in the workshop-asset cohort may
be restored by a survival player deliberately crouch-placing an ordinary
barrel with an empty offhand against an actual supporting block. The server
only admits a single native placement over an air snapshot with no previous
block entity, at the original commissioned, loaded and protected public
supplier location. Native facing is allowed; a new closed, empty barrel with
no loot table, custom name or lock is required. Private/locked/rented property,
modified items, creative players, multi-block placements, training/tournament
protection and occupied cells cannot use this exception.

This is a voluntary contribution, not a purchase or autonomous repair. The
native NeoForge item placement transaction owns consumption, rollback and
publication. The new code does not set blocks, change the player's inventory,
copy a saved barrel, issue a wage/fee or create a stock ledger. Existing
municipal storage and menu protections immediately govern the replacement.
Status text identifies the missing cell. If both terminal and barrel were
lost, restore the barrel first; the separate recorded terminal recovery
requires an actual lectern and its remaining original eligibility.

The prior automatic lost-locker negative remains unchanged. A new component
case invokes the native placement transaction, exercises denied attempts and
a successful contribution, checks empty inventory and unchanged money, and
uses actual new purchased furnace stock for existing engineer repair. It
includes Society save decoding, not a new native JVM. Authored tests require
actual compilation and native execution. No claim of natural disaster,
automated procurement, or current full qualification is made.


## Ordered multi-asset intake recovery — stacked review

When one native damage observation records furnace, bench and terminal in
that order, restricting emergency sales to the lectern deadlocks the
original job. The terminal is still physically missing and recorded, but
the ordinary reconstruction owner correctly refuses to skip its earlier
unpaid records.

The emergency intake now recognizes a retained unpaid canonical terminal
record anywhere in the original uncompleted suffix, provided the actual
terminal cell is loaded air and the original public supplier storage is
usable. The existing actionable-current-record predicate independently
admits only one plain finished furnace, crafting table or lectern at its
existing 16/4/12-gold intake price. Future hardware in the same job,
unrelated raw inputs, unrecorded/foreign terminal cells and speculative
inventory remain denied. The original native wallet, treasury reserve,
stock admission, repair job identity, ordered records, worker, payment
and saved cursor remain unchanged. No new delivery, production, or
funding owner is introduced. Once the terminal is restored, the emergency
interaction closes.

The added native component case records all three assets in one original
job, checks future-material and unrelated-material denials, buys each
current input, checks replay denial, physically restores each block via
the existing engineer owner, decodes the intermediate Society state and
checks complete money conservation. This is a player-assisted recovery,
not autonomous procurement or a traveled journey. A blocked nonhardware
record, missing stock, unavailable engineer or unsafe worksite still
requires its own original recovery condition. Compilation and native
execution are pending.


## Terminal boundary correction and isolated native diagnostics

The published terminal case at f6de61bb failed its original combined
emergency-sale assertion in both ordinary and city-runtime hosted runs.
The original logs do not distinguish denial, wrong stock, or accounting
operands. Source inspection finds two concrete geometry boundaries:
the fixture loads only the footprint although the original terminal
is at its outermost coordinate and the writer checks a two-block native
neighbor halo; the fixture's original generic north-two attendance is
outside the facility usable bounds. Also, the production repair path
search previously starts at distance two, which can select the solid
facade instead of the narrow one-cell forecourt.

The original placement guard and safe-spawn/line-of-sight/native route
checks remain. Only the exact workshop asset terminal adds distance one
to the existing candidate search. Test-only setup loads the original
neighbor halo and authors the existing template floor/forecourt/facade;
the two terminal cases declare actual one-cell inward endpoint attendance.
The failed original sale assertion retains every operand and now prints
the actual result, held stock, inventory, account deltas and repair status
on failure. No proven causal attribution or native pass yet. The new
focused CI is additive and cannot substitute for any full gate. No existing
test or gameplay clock, deadline, owner or payment assertion is removed.


## Bounded autonomous replacement furnace — successor review

The exact PR #270 head `1ac0b54f0a49f696262a0bcd501381255bd3fa4e`
passed all four original focused native cases in push run 47907482753 and
its NeoForge compatibility workflow. The full addon qualification was still
running when this successor was prepared.

A current recorded missing original furnace at the workshop-asset supplier
can now use eight plain cobblestone already held in the surviving original
managed stock barrel, if the original crafting bench survives, the existing
public account can pay the eventual repair fee, and a real eligible local
engineer is reserved. The original registered Minecraft furnace recipe is
matched, assembled and checked for exact plain output and no container
remainders. The existing bounded slot plan requires room for the full batch;
modified cobblestone and unrelated inventory remain untouched. General repair
and development production do not acquire this hardware recipe. No future
record or unrecorded furnace can initiate the operation.

The existing repair assignment directs the same worker to the original bench
using the ordinary native navigation owner. Actual attendance is required for
one recipe batch, and the original barrel retains the output. That operation
never pays a sale, wage or fee, creates cargo, places a block or advances the
repair cursor. Finished stock takes precedence over further production; the
normal attended reconstruction pass consumes the one furnace, checks pristine
native state and settles its existing fee/wage. If the bench, storage, material,
funding, worker or safe loaded repair cell is unavailable, the original job
waits. No change to the existing sole-worker development handover or intake
price. The increment does not mine cobblestone, construct a replacement bench
without a bench, replace the storage autonomously or craft a lectern.

A new native component case exercises insufficient and modified stock, absent
attendance, one real recipe, intermediate Society decoding, no duplicate
crafting, subsequent pristine reconstruction and replay refusal. Endpoint
attendance is declared, not evidence of a naturally walked route or a new-JVM
restart. The fifth focused case is additive; full native/addon acceptance is
still required. Compilation and native execution of this successor are pending.


## Finite mixed-ingredient terminal production — successor review

Stacked on exact PR #272 head `eabbfe7582ea0e0389df84fbb6b08d0fdf97bddb`.
Its focused five-case native run 47914674216 remained queued at inspection;
no new baseline pass is claimed.

The exact current original missing municipal intake lectern may now be made
by the existing assigned engineer at the surviving original crafting bench.
The actual registered Minecraft lectern recipe must accept four ordinary oak
slabs and one ordinary bookshelf and return exactly one plain lectern without
remainders. Both ingredient reservations and full output insertion are planned
on a private native barrel snapshot, with original custody rechecked at commit.
Insufficient second ingredients, modified items, overstacked exact inputs,
invalid recipes and unavailable output space cause no live mutation.
Finished stock wins over new production. This adds no generic recipe, free
resources, market sale, cargo, fee or repair-cursor advancement. The existing
local engineer assignment, loaded original worksite, funding, bench attendance,
physical terminal repair and empty native lectern checks are preserved.
The supply status identifies when a hardware recipe is ready for attendance.
The original restricted emergency sale remains an alternative.

The additional sixth focused regression declares an actual destroyed
book-containing terminal, insufficient slabs, modified bookshelf, absent
attendance, successful two-ingredient native batch, original Society decoding,
no duplicate production, empty terminal restoration and paid-work replay
refusal. Component endpoint setup does not certify a naturally walked route,
a fresh native JVM restart or whole-city reconstruction. Existing five cases
remain required. No autonomous timber, bookshelf, slab or barrel sourcing is
claimed; no existing main, playable version or original city parent is changed.


## Bounded upstream terminal ingredients — successor review

Stacked on exact PR #274 head `075545b2d1bd7742ce1cca63add0e61cc95499ee`.
Its six-case and the #272 five-case focused workflows remained queued at
inspection. No new native pass is claimed.

The existing terminal-only production can now use already held plain oak
logs, planks and books to obtain the immediate slab and bookshelf inputs.
The closed four-recipe graph validates native oak planks, oak slabs, bookshelf
and lectern recipes, their exact ordinary outputs and empty remainders. It
simulates at most six batches on detached original stock before admitting
any intermediate work; missing books, insufficient logs/planks, modified
inputs or insufficient output capacity cannot initiate speculative production.
Only the first planned batch is committed per attended engineer duty. The next
invocation rechecks actual native stock and current original job; there is no
saved plan, new resource owner, recursive arbitrary recipe graph, or synthetic
inventory. Finished lectern stock takes precedence. The deterministic order
makes slabs before the shelf; no search for alternate packing is attempted.
With three ordinary logs and three ordinary books the six batches leave three
planks and two slabs alongside one lectern. The original paid placement then
consumes only the lectern. No autonomous tree harvesting, paper/leather/book
production, procurement from other facilities or destroyed-barrel recovery is
claimed.

The new seventh focused native component case verifies full-chain refusal with
insufficient logs, modified books and no output capacity, six exact native
stock transitions, unchanged funds before placement, intermediate Society
decoding, surplus conservation, original empty terminal repair, and replay
refusal. All six predecessor cases remain required. These are declared native
endpoints, not actual walked routes or a fresh native process restart. No
fresh compilation or acceptance of this successor is claimed. Main, existing
city parents, playable installation and player saves remain untouched.


## Exclusive engineer handover for finite hardware production — successor review

Stacked on exact PR #276 head `99df0ba00f60bc48070cdd4cf8799f9d0dcfc486`.
The #272 compatibility check passed, but #272/#274/#276 focused runs
remained queued. No new native acceptance is implied.

A workshop with its sole engineer assigned to an existing funded development
could not begin its own otherwise-ready hardware production. The existing
reconstruction reservation now tries ordinary free local crew first, then
uses the original development handover only if the exact current missing
hardware has an entire feasible finite native production path. The same
handover owner still requires a settled healthy idle-handed engineer at an
original source endpoint with no trip, destination, incident, cargo or return
obligation. The original worksite, recipe, funding, inventory and ownership
checks remain. No handover for missing bench materials, insufficient recipe
inputs or unready production. No new person, job, item movement, payment,
clock, saved field, project cursor or escrow change on handover. The existing
repair assignment excludes development reacquisition while the engineer
produces and installs the hardware; ordinary development may resume after
release. A later missing material or unsafe condition still blocks work.

The eighth focused native component case exercises insufficient cobblestone,
a retained return obligation, exact exclusive assignment with existing save
decoding, real furnace crafting, original pristine placement and one-time
payment, and the same engineer resuming the original iron-bar construction
recipe. The earlier missing-bench and existing duty controls are not weakened.
Declared endpoints do not prove a traveled route or a fresh native restart.
No local compilation or new native pass is claimed. No raw resource acquisition,
automatic barrel replacement or combined-city acceptance follows. Parent
branches, main, installed modpack and existing saves are unchanged.


## Recovery-only last-ingredient intake — successor review

Stacked on exact PR #277 head `d148bd3e71b5449cd3c8f947b7091df38a6921b7`.
The #272 compatibility workflow passed, but all four recent focused native
workflows remain queued. No new baseline native qualification is claimed.

The existing supplier intake may buy the smallest actual offered quantity of
one missing ingredient that makes the current canonical furnace or terminal
repair's complete finite production path feasible. The normal terminal and
restricted crouch-use emergency stock interaction both reuse their existing
owner, real player wallet, treasury reserve, capacity, custody and stale
quote checks. Ordinary and finished-hardware quotes keep priority; this
fallback does not authorize general material intake. Emergency admission
still requires a retained unpaid original terminal record and actual missing
terminal. A ready recipe, finished stock, unrelated ingredient, missing
other prerequisite, modified item, insufficient offered quantity, unavailable
bench, unsafe worksite or insufficient funding denies this exact fallback.
The entire required quantity must fit and be affordable, rather than buying
a speculative partial prefix. A purchase alone never crafts or restores
anything. Existing attended production and paid placement own those effects.

The provisional recovery-only cobblestone and oak slab quotes are one gold
per item, and books two gold. Existing log, plank and bookshelf quotes are
retained. No global market price, currency, autonomous mine, new stock owner
or resource generation is introduced. This is player-assisted procurement
of real missing inputs, not autonomous material acquisition or recovery of a
lost supplier barrel. No fallback can operate without the actual original
native storage. Independent storage recovery needs a separately admitted
real source and preserved custody; the previous contribution path remains.

Two additional focused native components cover denied partial, modified and
unrelated inputs; exact funded emergency book intake and ordinary furnace
cobblestone intake; quote replay refusal; actual subsequent engineer recipe
and pristine restoration; total funds conservation. The eight earlier cases
remain required. No fresh compilation, native pass, naturally walked route or
new process restart is claimed. Main, parents, installation and saves untouched.


## Native fixture inventory isolation — successor review

Stacked on exact PR #278 head `dd87af4d6443aa854b00b7d88fe375922be2f438`.
At inspection the isolated furnace case passed on #272 and #276, as did
the overlapping-damage regression on both. Other recent cases remain
pending; full addon qualification is not established.

The ordinary full-pack #270 run 47907550718, job 146935998836, reports
`originalwaterdemandminesitsmissingironandwaitsfornativecooking` failed
before its first work duty at the original assertion "Declared original
native lockers begin empty." The same-block author operation does not
reset an existing native barrel, and the shared remote coordinates are
derived from the GameTest helper's modulo grid origin. Different cases
may reuse that origin. This is a concrete fixture-isolation vulnerability;
its exact causal relationship to the observed failure remains unconfirmed.

The shared municipal water/workshop endpoint fixture now requests a
unique bounded test-only remote lane per fixture instance. The existing
base city fixture retains its original default address calculation for
all other callers. Earlier native inventories are never cleared to meet
the existing empty-stock assertion. That assertion retains both operands
and now prints the two exact coordinates and their empty states on failure.
An additional native regression creates two sequential fixtures with the
same helper and verifies independent initialized stock and the earlier
actual native inventory NBT unchanged. The original elapsed mining and
native cooking case is also independently selected under its original
ordinary full-pack runtime profile. The ten existing focused cases retain
their full legacy city/transport profile and original assertions. No
production code, native timing, economy, saved schema or deployment is
changed. The new fixture addresses are a test-only design choice, bounded
within the infrastructure coordinate limit. Compilation and fresh native
validation are pending; no claims about other full-suite failures or
citywide acceptance follow from this isolated correction.

## Original bench hand-crafting — successor review

Stacked on exact PR #279 head `251246cd3665a6b390159c0763fd9a56b95316be`.
The prior rule that an original missing bench cannot manufacture itself is
superseded only for the canonical current bench repair. An actual engineer
attends the surviving original managed stock locker and executes the
registered ordinary 2x2 crafting-table recipe from four plain oak planks.
A single ordinary log-to-planks batch is allowed only if detached simulation
proves that the subsequent exact table batch can finish. Each attended duty
commits one real native inventory batch through the existing custody guard.
No intermediate work credit, additional payment, cargo, saved plan, arbitrary
hand crafting, new stock source or station is introduced. Finished replacement
stock wins; the existing reconstruction owner still requires actual worksite
attendance, consumes one table and settles the original fee and wage.
The original furnace and terminal still require the intact original bench.

The earlier insufficient-input test now declares three rather than four
plain planks for its negative control; all original finished-item,
attendance, funding, codec and replay checks remain. A new focused component
tests modified input, incomplete recipe, remote engineer, two actual recipe
batches, original codec decoding, preserved surplus, one paid placement and
replay refusal. It uses declared native endpoints, not a naturally walked
journey or new native process restart. No fresh compilation or native
qualification is claimed. Destroyed storage still requires the existing
real player contribution; NPC upstream sourcing and freight remain separate.
Parent branches, main, active pack and existing saves are unchanged.

## Finite source reservoir production — successor review

Stacked on exact PR #280 head `2d5116a5ba470ecc95783dc5c57c8dcea6e7c728`.
At inspection all fourteen focused cases for that predecessor were still
queued; no new baseline qualification is claimed.

The canonical current missing original source water vessel in the workshop
asset policy can now use the already registered native seven-iron cauldron
recipe at the surviving original bench. Finished stock wins. The same
existing worker reservation, local stock and guarded recipe commit apply.
If the recipe is short of iron, the prospective output and exact input
capacity must be feasible before the original finite ore/furnace owner
can be requested. Native tools, finite ore cells and loot receipts, coal,
furnace storage, real cooking time and attendance remain authoritative.
The transient mining demand includes the exact original job and cursor.
No self-delivery sale, cargo, synthetic water, new currency, worker,
inventory, persisted plan or mining scheduler is added. One native dry
vessel is later consumed by the existing paid placement. Native weather
and existing reservoir behavior own its actual future water contents.
No source repair may inspect future records or assume remote stock exists.

Ordinary free crew is reserved first. A settled idle-handed development
engineer may yield under the existing exact handover only when finished
stock or the complete direct recipe is ready, not for speculative ore
work. Older saved supplier policies retain the original contract.
No intake quote scope or price is changed.

Two additional focused native components cover the seven-ingot recipe,
modified and insufficient stock, absence of physical attendance,
intermediate Society decoding, dry reconstruction and replay refusal; and
the actual raw iron/coal transfer into the native furnace with one declared
native cooking-start callback and no immediate ingot, repair or payment.
The latter is a component check of the new local admission, not proof of
elapsed cooking, extraction, or a naturally traveled recovery. The prior
elapsed-water native mining/cooking test and all fourteen focused cases
remain required. Fresh compilation and native qualification are pending.
Destroyed storage still requires the existing real player contribution.
Regional procurement and complete autonomous disaster recovery remain
unimplemented; no parent, main, installed pack or player save is changed.

## Original supplier storage: finite civic reserve transfer — successor review

Stacked on exact PR #282 head `747f9b568633fd12e72df7a9101aa151f2b9cdfc`.
All sixteen predecessor focused jobs were queued at inspection; this is
not a qualified baseline.

An observed canonical original public workshop barrel can now have one
independent original reconstruction record. Hardware records retain their
order and identities; storage is separated so an earlier damaged furnace
cannot deadlock the missing inventory owner. The record contains native
block properties, never old container contents. No repair is authorized
for a foreign storage location or newly private property.

An eligible existing workshop engineer may collect one real plain spare
barrel from the original public government facility's managed native
locker in the same country and city, with actual physical attendance.
No private inventory, modified item, new donor container, stock seed,
purchase quote, extra salary or free material is introduced. The ordinary
civilian travel owner controls travel and retry timing. The existing repair
cargo and Society codec retain one exact barrel, donor identity and carrier;
the codec admits that special item only for the single original barrel
record and government-to-workshop transfer. Runtime checks still require
the exact original loaded native cells, public property and template policy.
No new saved field or material price is needed, but this adds a new
restricted cargo meaning which an older binary will not recognize.

The existing reconstruction pass consumes that retained item only at
actual workshop attendance and uses the guarded native writer to install
an empty barrel. One original work fee and wage settle only after verified
completion. No lost inventory or money is replayed. If a player restores
storage first, the job receives no restored-work credit and the unused
barrel returns through the original carrier to the original donor. Locked,
absent or full donor storage holds the item rather than recreating it.
The existing player contribution remains available. Unrecorded losses
and cases without a real civic spare still require independent recovery.
No autonomous crafting or stocking of the donor reserve is added.

Two new native components cover independent damage claims, modified and
locked reserve rejection, actual attendance, finite stock, saved cargo
decoding, dry empty storage installation, one payment, external restoration,
and original-donor return. The older hardware-only negative now checks a
foreign storage cell and private original storage; the existing no-spare
and player-donation controls remain. Tests declare endpoints, not naturally
traveled journeys, and do not certify crash atomicity or a new JVM restart.
Fresh compilation, actual native results and combined acceptance remain
pending. Parent branches, main, the active pack and player saves are untouched.

## Finite emergency reserve production — successor review

Stacked on exact PR #283 head `7fda4f00a5d97b2c59c5e15e48e5b5b35ed20f47`.
All twenty predecessor focused jobs were queued at inspection; no new
baseline qualification is implied.

The original government template has no crafting table. Rather than add
a free station or change saved geometry, the existing storage recovery
claim can now fall back to the same city's already enrolled public shop,
supermarket or restaurant municipal repair locker and its intact original
crafting table. These are the original managed repair inventories, not
arbitrary retail or private containers. Finished government reserves win,
then other finished public reserves, then a complete feasible native recipe.
Selection is bounded to the saved municipal cohort. The donor and workpoint
must remain loaded, public, ready and outside active protections.

The existing engineer uses the registered native barrel recipe (six oak
planks and two oak slabs). A closed recipe path can first make planks
from at most three ordinary logs and one native slab batch. A detached
inventory simulation must prove a complete feasible path, including output
capacity, before any intermediate batch is admitted. Only one batch
commits per existing attended duty, re-planning from actual stock.
Modified items and unrelated stock remain untouched. Production itself
creates no cargo, payment, material seed, new stock owner or saved plan.
The existing exact native pickup, cargo, travel, installation and return
owners remain authoritative. Saved cargo admits only the same restricted
single original workshop barrel claim and eligible public donor kinds;
no field or price is added. Older binaries do not understand the new
donor meaning.

Two native components check the full finite log-to-barrel chain, insufficient
stock, missing station, locked property, absent attendance, exact surplus,
original Society decoding, dry installation, one payment, replay refusal
and government finished-stock priority. The original twenty cases remain
required. These are declared native endpoints, not naturally traveled
journeys or crash-atomic persistence. No local compilation or native
execution was available. No autonomous lumber harvesting, continual
reserve stocking, cross-city freight or full-city recovery is claimed.
Main, active pack, predecessor branches and existing saves are untouched.

## Demand-driven native timber courtyard — successor review

Stacked on exact PR #285 head `23cb31d13e64dd9de14df82f57e4541b37d8e8e0`.
All twenty-two predecessor focused jobs were queued at inspection. No
new baseline qualification is implied.

The existing fresh-authorized asset cohort may select one original
supermarket for a dedicated versioned native oak courtyard. Its reserved
footprint, road, rooms, utility endpoints and managed repair locker remain
the same. Only the selected new supermarket template changes: an eleven
by eleven light-transmitting courtyard with a height-eight glass cap
limits oversized native tree features, and an actual dirt root and planted
oak sapling provide the initial growth input. An ordinary iron axe and one
spare ordinary oak sapling are issued once in its original native locker
during fresh chunk generation, under the original chunk proof. No old
saved template is retrofitted or reseeded. The three new explicit template
identities preserve their prior structural, development or housing lineage.
The existing saved-plan owner retains the actual identity and fingerprint.

Finished government and other public reserves and already-feasible barrel
recipes retain priority. Only the current original recorded missing workshop
locker may request timber from that same enrolled public supermarket,
with its actual intact crafting station and managed public stock. A bounded
detached recipe check must show that at most three additional actual oak
logs could complete one current reserve barrel; no speculative unrelated
harvest is admitted. Native block-work rules, loaded protected site checks,
real engineer attendance, exact stock axe and the existing elapsed work
cadence apply. The bounded native plot, actual block and registered block
loot own the harvested material. An ordinary tool loses durability per
harvest; no log is regenerated on a timer or by disaster reconstruction.
If seed stock is empty, actual nonpersistent native oak leaves can supply
native loot; a seed is not guaranteed. Replanting uses one actual ordinary
sapling from the original stock and the existing guarded native placement.
Normal native growth and leaf decay remain authoritative. No fake
random-tick invocation, forced growth, replacement cargo owner or new
saved labor receipt is introduced.

This is reactive production for the current storage recovery only. A
missing axe, lost seed supply, damaged cap, absent native growth, high or
inaccessible branches, occupied site, exhausted resources or unavailable
engineer can still hold work. Replanting is demand-driven, not continuous
forestry maintenance. No tool replenishment, arbitrary landscape cutting,
unbounded timber collection, full-city harvesting, regional freight or
guaranteed self-sustaining production is claimed.

Three additive focused cases cover exact fresh/old saved policy round-trip,
actual one-seed native placement without invented timber, modified tool and
missing-cap refusal, eighty same-tick duties without progress, and exclusion
of native plant damage from original building repairs. They use declared
native endpoints and declared plant inputs. They do not prove the generated
tree's successful natural growth, elapsed positive extraction, full traveled
repair, repeated natural harvest/replant cycles, commissioning inventory
execution, crash atomicity or new-process restart. All twenty-two
predecessor cases remain required. No local build or native execution was
available; compilation and actual qualification remain pending. Main,
predecessor branches, the active pack and existing player saves are untouched.

## Finite replacement timber tools — successor review

Stacked on exact PR #287 head `30f885c48285a70211d7839606c15ab3a166360f`.
Its 25 focused native jobs remained queued at inspection. On the earlier
#280 candidate run 47931977076, terminal mixed-stock crafting and the
original elapsed iron mining/cooking case passed; those receipts do not
qualify this source or the later reserve/timber changes.

The original current missing-workshop-locker job may now manufacture one
ordinary replacement iron axe if no usable ordinary axe (including a
partly worn tool) remains in the actual municipal timber repair locker.
The existing original retail crafting station, native material ownership,
real assigned engineer, safe loaded timber plot and actionable plant work
are still required. Finished reserve stock and already-feasible barrel
production retain priority. No tool manufacture is admitted merely to
stockpile tools or while a planted sapling has no actionable plant work.

A closed native recipe path consumes three ordinary iron ingots and two
sticks. Actual planks can become four sticks and one actual oak log can
first become four planks, if needed. Detached simulation must prove the
entire path fits and still admits the existing bounded missing-wood recipe
predicate before committing one batch at the original work cadence and
station. Modified tools and ingredients are preserved. The entity-tick
attendance path observes only log/leaf work; it cannot accelerate crafting
or planting. The existing guard and actual native inventory own the work;
no added tool, seed, wage, money, cargo, saved field, or independent timer
is introduced.

One focused regression covers growing-sapling refusal, insufficient plain
iron, modified stock, remote attendance, exact intermediate and final
recipe outputs, and same-tick harvest refusal. All 25 predecessor native
cases remain required. No local build or native execution was available.
Actual natural growth, positive elapsed extraction, real travel, sustained
forestry, replenishment of donor iron/seed stock and combined acceptance
remain unverified or incomplete. This is finite local tool manufacturing,
not an autonomous iron delivery or tool-purchasing economy. Main, older
branches, active Test Studio and existing saves remain untouched.

## Finite local timber-tool iron delivery — successor review

Stacked on exact PR #289 head `a65d99cdc90abacbf171dcb1c1e6b48d52e12a8f`.
All 26 predecessor focused jobs were queued at inspection. Earlier
#280 run 47931977076 had three passing exact cases (mixed-stock
terminal manufacturing, original elapsed iron mining/cooking, and
overlapping-damage deduplication). Those source-specific receipts do
not qualify the later storage, timber, tool, or delivery changes.

The existing emergency workshop storage claim may request ordinary
iron ingots from a surviving same-city public government, shop or
restaurant managed municipal repair locker. The exact designated
timber supermarket, its original functioning crafting station and
managed inventory are required. Finished replacement barrels, directly
feasible barrel recipes and actionable local timber work keep priority.
Only when the exact missing iron quantity (one to three) would unlock
the complete finite native axe recipe and actual timber work may the
engineer collect from a donor holding the entire current shortfall.
Modified materials, private, locked, unloaded and protected lockers
are excluded. The donor and demand are re-evaluated before each pickup.
No source creates or smelts iron here.

The existing original repair cargo now also recognizes one ordinary
iron ingot for that exact single original barrel claim. No separate
cargo ledger, added saved fields, new price, payment or timer. The
frozen plan identifies the sole timber destination. The existing NPC
travel owner carries one exact ingot per journey. Actual loaded
attendance is required both for extraction and for deposit; only
verified native inventory changes discharge custody. If a finished
reserve or a usable local tool appears, the timber site cannot accept
the ingredient, or the workshop is externally restored, the carried
unused ingot returns to its original public owner. Previously delivered
ingredients remain genuine public stock. The existing confirmed-death
cargo owner remains authoritative. Delivery never counts as a paid
building placement. Older binaries cannot understand this additional
restricted cargo meaning.

Two focused regressions cover insufficient and locked source stock,
modified ingots, remote pickup/deposit denial, three finite individual
transfers, saved donor/carrier identity, exact replacement axe
manufacturing, external restoration, unavailable return stock and
one-time return. These are declared native endpoints, not actual
journey execution, sustained mining/forestry or crash-atomic proof.
All previous 26 focused cases and full native gates remain required.
No local Minecraft build or actual execution was available. The
finite iron transfer is local, not regional freight, independent iron
production, continuous stock replenishment or full autonomous
reconstruction. Main, predecessor branches, Test Studio and existing
player saves remain untouched.

## Reserve cargo settlement under native inventory callbacks — diagnostic successor

Stacked on exact PR #291 head `bbfa78bb44085e115f2fe9ef39d49d5fcf20c469`.
Its 28 focused native jobs were queued at the start of this review.
Earlier exact-source runs show all eight #277 focused cases passing,
nine of ten #278 cases passing (one running), five of fourteen #280
cases passing (one running), and one of sixteen #282 cases passing.
These receipts are evidence for their own source revisions, not
qualification of the latest combined recovery candidate.

Source review found an exact custody defect: the original one-item
reserve deposit writes its receiving slot, but previously required
the entire inventory to equal its planned post-deposit snapshot to
release cargo. A synchronous inventory notification changing an
unrelated slot can make that comparison false after a real accepted
deposit, leaving the same original ingot or barrel available for a
second delivery.

The original guarded native deposit now identifies the single exact
receiving slot before writing and settles the original cargo if that
slot has the planned item and quantity after the native setter,
including after a throwing notification. Unrelated inventory changes
cannot invalidate that accepted receipt. All pre-write snapshot,
destination, actual attendance, capacity and original cargo checks
remain. No new material, fee, saved field, worker, route or timer.
Arbitrary callbacks that replace the receiving slot itself, cross-file
crash atomicity and unrelated multi-slot crafting transaction behavior
are outside this correction's proven scope.

One additive fault-injection case declares a native barrel callback
which changes unrelated gold stock and throws after accepting a real
ingot. It asserts actual accepted custody, no replay, no payment, the
released shared guard, and original Society codec behavior. A separate
branch-only diagnostic workflow runs that case and the three existing
iron-transfer/return and civic-return controls with the same pinned
native runtime and exact passing XML assertions. The original 28-case
workflow and its in-flight evidence are preserved unchanged; this
limited diagnostic is not a substitute for all original mandatory
tests on the final combined source. No further gameplay expansion
during this review. Local native execution is unavailable and new
results remain pending. Main, prior branches, active Test Studio and
existing player saves remain untouched.

## Native reserve-container metadata admission — validation successor

Stacked on exact PR #293 head `50f571e3da5099c642c4a9d04c856634ca40ceb5`.
At review, #278 passed all ten focused cases and #280 passed seven of
fourteen, including the missing-bench and independent-fixture cases.
The #291 twenty-eight-case run is still queued. The #293 settlement
diagnostic is pending without published jobs. These are source-specific
receipts, not combined acceptance.

Source audit found a remaining reserve-admission gap. A block entity
can occupy the canonical public barrel position and still carry foreign
native inventory metadata. Slot access to a randomizable barrel can
realize its pending loot. Public facility ownership and block identity
alone therefore do not establish an ordinary finite reserve container.

The reserve path now checks exact native barrel type, 27-slot capacity,
and serialized metadata before any slot inspection. Loot-table data,
loot-table seed data, custom names, and nonempty native locks reject
the donor or destination. The same ordinary-container predicate is
shared with the existing pristine replacement check, which separately
requires an empty inventory. Normal unnamed unlocked genuine stock
continues through the existing finite pickup, recipe, deposit and
return logic. This is a narrow reserve-path correction; unrelated
municipal inventory admission and arbitrary callback/crash behavior
are not requalified.

One additive native regression uses separate actual barrel block
entities with declared lock, name and unrealized loot-table metadata.
It verifies the loot table remains unrealized without reading its
slots, then exercises the existing plain-stock collection and paid
empty replacement control. All previous cases and mandatory gates
remain unchanged. The new test is registered in the original
GameTest class; to qualify it on this exact successor, use the
existing pinned dependency preparation and native profile:

```sh
python tools/fetch_addon_dependencies.py --full-pack
cd addon
./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true -PwithoutSociety=false -PcityProviderPreview=false '-PgameTestFilter=reserverecoveryrejectsforeignnativecontainermetadata$' :verifyGameTestRuntimeIsolation :runGameTestServer
```

Require exactly that one passing testcase in
`addon/build/gametest-world/gametest-results.xml`. No additional
automatic workflow was started on this successor; the existing
branch-specific workflows and in-flight jobs are preserved to avoid
adding to the substantial queue. Include this regression with every
original required gate on the eventual combined source. The local
environment has Java but no checked-out Minecraft runtime or build
dependencies. No local native test or combined acceptance is claimed.
Main, predecessor branches, Test Studio and existing player saves
remain untouched.

## Batched native recovery validation — opt-in successor

Stacked on exact PR #294 head `4292645a5ac6cb3a16627e0d3de97a9524c7ce67`.
At review, #278 remained 10/10, #279 reached 6/12, #280 remained 7/14,
and #282 reached 2/16. No later recovery run had reported a failure.
The latest 28-case delivery matrix remained queued and the settlement
diagnostic had no published jobs. Earlier passing results are not
qualification of this combined source.

The new standard-library runner reads the preserved 28-case matrix
and four-case settlement matrix, removes only duplicate case names,
and adds the original metadata-admission regression, for exactly
30 distinct required recovery cases. It partitions them into eight
shards of at most four cases. The new manual-only workflow prepares
pinned dependencies once per worker and retains the original native
runtime profiles and exact test-name filters. Each case launches a
separate native server process with a 35-minute process deadline.
The outer 150-minute shard envelope accommodates four bounded
launches plus setup; no original per-case workflow deadline or
mandatory test is changed. A timed-out process ends the shard rather
than allowing an uncertain worker to be reused.

Execution requires a clean, exact-SHA Linux GitHub Actions checkout.
The runner refuses existing or redirected disposable world and
evidence paths. After each completed launch it preserves the generated
world under a separate case path in the ephemeral build directory,
so the next native server starts in a new GameTest directory. No
preexisting world is deleted. The native console log, XML, native logs,
case identity, source SHA, exit status and per-shard summary remain
individually available. Only an exit-code-zero process and exactly
one passing expected XML testcase qualify; malformed, absent, failed,
skipped, unexpected, duplicate or timeout evidence cannot pass. All
eight shards must complete with every required case passing. World
archives are not uploaded, but may increase ephemeral runner disk
usage; actual runtime and disk cost still need qualification.

The following standard-library contract checks passed locally (7/7)
on the exact committed Python blobs: complete partitioning, malformed
or duplicate matrix refusal, preserved profiles and filters, distinct
native-output directories, refusal to overwrite an existing world,
invalid XML/nonzero-exit rejection, and process timeout rejection.
These use small declared subprocess fixtures, not Minecraft. Exact
repository matrix extraction separately confirmed all 30 distinct
cases and eight groups.

```sh
python -m unittest discover -s tools -p test_run_city_recovery_batched.py -v
python tools/run_city_recovery_batched.py --list
```

The new `.github/workflows/city-recovery-batched-validation.yml`
has only a manual trigger. GitHub Actions must register a manual
workflow on the default branch before it can be dispatched normally;
this draft does not claim the workflow is already dispatchable.
No additional native CI has been requested, no existing workflow
or in-flight job is modified or cancelled, and no gameplay source
changes are included. This is a proposed 30-case focused-validation
runner, not a replacement for the remaining mandatory full-pack,
integration, save/restart or actual gameplay acceptance gates.
Main, Test Studio, previous branches and all existing saves remain
untouched.

## Shared native municipal stock admission — continuation

Stacked on PR #296 head `4185801c4efba1c5e64fdc9442f97dc781d2167a`. The original reserve-only
metadata guard did not protect ordinary repair supply: the shared
`MunicipalRepairSupply.storage` admitted any nonremoved native barrel
at an otherwise eligible original locker, and `prepare` immediately
read its slots. The exact existing metadata rule now applies at that
shared admission boundary before callers read stock. The separate empty
replacement requirement remains. This does not cover unrelated inventories
or arbitrary callback mutations. No stock is destroyed, created, renamed,
unlocked or automatically moved. Plain public stock, real native recipes,
labor and payment remain unchanged.

An additive endpoint regression declares actual locked, named and unrealized
loot-backed original workshop containers, requires unchanged serialized
stock and no material, repair or payment, then verifies the original paid
plain-stock path and replay refusal. The optional batched plan retains all
30 previous cases and adds this one for 31 cases in the same eight shards.
The original automatic matrices and in-flight jobs are unchanged.

At inspection earlier focused runs reported #278 10/10, #279 10/12,
#280 8/14, #282 4/16, and #291 0/28 (queued); the #293 diagnostic
was pending without published jobs. These are not qualification of this
source. Native Java compilation, execution, physical travel, restart and
full-pack acceptance remain required. Serialization cost under sustained
city workloads is not measured. No new manual native run was dispatched.
Main, predecessor branches, active pack and player saves are unchanged.

## Finite public seed delivery for a depleted timber plot

Stacked on exact PR #297 head `cc86dbc4aba8bf297462df55f45fd1fc5a830a2b`. One existing plain oak sapling
from a surviving same-city public government, shop or restaurant locker
can now be carried by the original engineer when it unlocks the exact
native planting task. Requires usable ordinary axe, intact original bench,
safe loaded plot and feasible bounded reserve recipe. Finished stock, native
crafting, actionable timber work and existing iron offers retain priority.
No new worker, stock generator, wage, purchase, timer or accelerated growth.
The original one-item repair cargo, physical pickup, deposit and return
remain authoritative. Planting consumes the real delivered seed. The strict
saved cargo policy admits this restricted new item; older binaries do not
understand it. No automatic save migration or activation.

Two added native endpoint tests cover modified and locked stock, unsafe
plots, remote attendance, exact custody and codec round trip, planting,
no repeated seed request during growth, external restoration and one-time
return. All 31 previous cases remain, plus two in the optional 33-case,
nine-shard plan. No existing automatic matrix or in-flight job is changed.
The Java build, actual Minecraft execution and updated Python contract tests
remain unverified here. This only supplies existing seeds, not ongoing seed
production, combined seed-and-tool shortages, native travel or district-wide
reconstruction. Earlier native passes are not acceptance of this successor.

## Combined finite seed and tool dependency

Stacked on exact PR #299 head `4319b52e63f5da6b5537b249710cf29cb2bef1a9`. A missing seed could block
iron acquisition while a missing axe blocked seed delivery. The original
seed request now proves either a complete local native tool recipe or a
complete bounded seed-then-iron path on detached stock. In the latter case
one eligible same-city public locker must actually hold all 1–3 missing
ordinary ingots before seed pickup and again before deposit. Missing sticks,
modified stock, insufficient space, absent native recipes, unsafe plot and
unavailable complete upstream iron still block speculative requests. Direct
finished stock, crafting, current timber and single-resource iron paths
retain priority. Delivered seeds become actual public stock; subsequent iron
trips and native tool fabrication use existing owners. If the upstream offer
vanishes in transit, the carried seed is returned using existing custody.
This is a live feasibility proof, not a reservation across multiple trips.
There is no new saved field, worker, timer, synthetic stock, payment or forced
growth. No downgrade of the original reserve metadata admission.

Two additive native endpoint regressions cover missing combined stock,
upstream offer withdrawal and exact seed return, reacquisition, three finite
iron trips, native axe manufacture and actual planting; and the local axe
recipe path without external iron. All 33 predecessor cases remain in the
optional 35-case nine-shard plan. Earlier focused receipts at inspection:
#278 10/10, #279 12/12, #280 13/14, #282 6/16, #291 0/28 queued.
No reported focused failure in those runs. These are distinct sources, not
combined acceptance. No original workflow or existing in-flight job is
modified. Java compilation, native execution and updated Python contract
tests are pending; regional freight, actual native journeys, save/restart
and sustained renewable resource production remain unqualified. Main,
Test Studio and existing player saves are unchanged.

## Voluntary regional freight intake — first bridge

Stacked on exact #300 head `3a8674a0cc22fbcd4f8b3d913ec9851cf1acfcb5`. The frozen municipal plan admits
only one recovery cohort and one repair supplier; existing freight books
player or guild shipments. Do not reinterpret generic depots as municipal
stock or invent a public freight actor. The new explicit command
`/huntercity freight donate <origin> <destination> <fare>` allows a
survival player to voluntarily dispatch a whole ordinary stack (1–16)
from an existing commissioned departure to the original same-country
workshop. The original native player fare, freight trip, serialized parcel,
arrival, cancellation and recovery remain authoritative. The command checks
current eligible demand and a single native receiving-slot plan before
booking; after a matching arrived terminal trip the same demand and space
must still hold. The exact parcel is then unloaded automatically without a
purchase or added compensation, retired once, and normal reconstruction
can consume real stock. Otherwise the original parcel stays READY and the
sender may claim it normally; returned shipments remain ordinary returns.
The optional explicit saved marker cannot coexist with guild cargo, a
different recipient, or a foreign-country destination. Older binaries do
not understand this new marker. The native slot receipt does not certify
arbitrary related-slot callbacks or cross-file crash atomicity.

One additive native endpoint case uses a declared same-city existing
freight service, original paid booking, offscreen scheduler arrival,
locked destination, later actual native deposit, codec and repair after
reload. It is not a physical freight journey or intercity route test.
All 35 original cases remain; optional batched plan has 36 in nine shards.
Native compile, execution and updated Python contract tests remain pending.
Autonomous municipal sourcing, a public freight budget and a multi-city
recovery cohort are not implemented. No main merge, release, activation,
existing save or existing automatic matrix change.

## Government-funded original workshop freight pilot

Stacked on exact #302 head `9b0a1ea5444e4030f2abec5957063cad98187ede`. The existing country treasury's
PUBLIC transport actor books one READY direct road freight route, maximum
fare 100 and treasury reserve 100, for a real missing current workshop
bench, furnace or lectern. Local feasible native manufacture has priority.
Only surviving ordinary public stock within the frozen original cohort can
supply the one exact plain item. One public shipment per workshop; pending
player donations take priority. Source debit and existing parcel custody
precede native notification. No new economy, stock generator, municipal
cohort, worker or currency. The original transport fare/refund ledger and
road freight physical interruption path remain owners. Saved public parcel
marker is disjoint from player donations and guild shipments and bound to
the same country and city. Older binaries cannot decode the new marker.

After actual matching terminal arrival, already public material remains
public even if the original demand disappeared. Safe native receiving
space is mandatory. Cancelled cargo waits for the actual original or
recorded tow terminal's eligible public native locker; a foreign terminal
without such stock space retains custody, not remote return. No player
claim/cancel of public cargo. Two additive endpoint regressions declare
same-city native service, source denial, public fare, one material debit,
codec, scheduled arrival, locked receiving stock, original paid repair,
and undispatched cancellation, refund and one-time return. No actual
vehicle travel, arbitrary native callbacks or cross-file crash atomicity
is certified. The optional batch plan retains all 36 prior cases and adds
two (38 in ten shards); no previous automatic matrix or job is changed.
Native compile, execution and updated Python contract tests are pending.
Multi-city cohorts, regional donor enrollment, cross-city journeys and
stranded recovery at nonmunicipal tow terminals remain incomplete. Main,
previous branches, Test Studio, active pack and existing saves unchanged.

## Fresh-only regional public reserve enrollment

Stacked on exact #303 head `cfba35a55d58faedddd8e47156e4b3bfa8bd6afc`. The original utility and workshop
cohort stays single-city; a new independent government reserve template
may enroll at most three existing government buildings in distinct other
cities of the same country. Deterministic selection, exact saved template,
geometry and fingerprint own enrollment. No new land, utility cohort,
repair supplier, worker or inventory retrofit. Earlier plans retain their
original template policies on reopen. Each enrolled native locker receives
one ordinary crafting table, furnace and lectern only in the original
guarded fresh chunk writer; the finite commissioning stock is a new design
choice, not autonomous material manufacture or a recurring refill. The
locker is managed with the original public property and metadata checks.

The existing public freight owner searches original local stock first,
then the bounded regional sites. Only enrolled same-country origins and
actual ordinary loaded stock can dispatch a current workshop hardware need
on a READY direct route. The original treasury, fare cap and reserve,
parcel custody, native unloading and cancellation remain in charge. Returned
regional cargo can settle at its actual eligible enrolled terminal, not a
remote arbitrary locker. The codec permits cross-city public cargo only
from government properties; exact regional enrollment is validated live
against the frozen plan. Older binaries do not recognize the new template
or cross-city cargo policy. Nonmunicipal tow terminals still hold cargo.

One new native endpoint fixture declares a distinct regional city and
actual ordinary stock, checks independent utility policy, locked-source
refusal, real fare and exact item custody, codec, scheduler arrival and
original paid reconstruction after reload. It does not verify the actual
fresh-chunk commissioning writer, actual intercity drive, natural sourcing,
restart, or full-pack integration. All 38 prior cases retained, now 39 in
ten shards. Java compile, native execution and updated Python tests remain
pending. No existing automatic workflow, main, active pack, Test Studio or
existing player save changes.

## Regional finite bench production and voluntary raw intake

Stacked on exact #304 head `6fc3844e9191875121a29c8fd8813382a4608a7d`. For one current original missing
crafting table when local manufacture and a pending shipment cannot
supply it, an enrolled regional government clerk may hand-craft the
replacement at the exact surviving ordinary public locker. The existing
2x2 native recipe path is shared with the workshop: one actual log yields
four planks, or existing planks supply the exact table. A detached proof
must show the complete path before an intermediate batch. Only the
existing working local clerk, actual body attendance and original native
navigation can authorize work. At most one batch in the original freight
advance pass; dispatch of finished stock has priority. No new employee,
station, payment, recipe, generation seed or persistent timer.

Crouch-use the enrolled regional locker to voluntarily contribute only the
minimum ordinary log/plank quantity completing the exact path. No wallet
payment, withdrawal or general stock intake. Already feasible stock or
modified/insufficient material is refused. Actual receiving-slot receipt
settles the contribution; arbitrary callback replacement and cross-file
crash atomicity are not certified. This is finite player-assisted raw intake
and autonomous native crafting, not autonomous forestry or regional mining.
The original government-funded freight moves the actual crafted output.
No new template or geometry, so existing v7 plans retain their own identity.

One additive endpoint regression declares an empty native regional locker,
existing clerk, actual held inputs and attendance, two native recipe batches,
original fare, scheduled shipment arrival and reconstruction after reload.
All 39 predecessor cases retained; 40 in ten shards. Native build and test,
actual navigation, fresh-world commissioning, physical intercity driving,
updated Python runner contract and integration remain pending. Furnace and
lectern manufacture, recurring raw supply and multi-city repair cohorts
remain incomplete. No main, active pack, existing saves, previous branches
or original automatic workflow changes.

## Fresh regional furnace and lectern manufacturing

Stacked on exact #306 head `2b17c215c996a0e12d0cd00155f6c944dbf4375c`. Fresh-world regional enrollment
may select v8 native manufacturing, authoring one original 3x3 workbench
inside the existing regional government reservation. No footprint change,
additional regional cohort, worker, recurring seed or new wallet. The v7
policy remains valid with hand-crafting only. Saved template and fingerprint
are preserved; the fresh enrollment method does not upgrade an already
enrolled plan. The shared native catalogue supports a replacement furnace
from eight cobblestone and a lectern from four slabs and one bookshelf,
including the bounded existing slab/bookshelf intermediate recipes. Actual
plain stock, complete detached recipe path, live original need and actual
working local clerk attendance at the intact versioned station are required.
At most one batch in the existing freight pass. Hand-crafting tables keeps
its original locker path. Voluntary player raw input is the minimum final
missing amount completing one path; no payment or general warehouse intake.
Finished stock uses the original public freight owner. Missing station,
modified inputs or insufficient mixed ingredients leave stock unconsumed.

Two additive endpoint tests declare v8 original station, denied intake and
production when damaged, actual finite cobblestone contribution, attendance,
real furnace recipe, scheduled public shipment and original repair; and
three mixed lectern batches with exact finite ingredient and surplus counts.
These are not physical journeys or actual fresh-world generation evidence.
The 40 earlier cases are retained; 42 in eleven shards. Native compilation,
execution and updated Python contract tests remain unverified. Autonomous
raw extraction and sustained supply remain incomplete. No main merge,
activation, prior branch, existing save or original automatic workflow change.

## Finite regional stone extraction pilot

Stacked on exact #307 head `c0eb0effa9a9887788a794f119cbced10589c1d9`. Fresh v9 regional enrollment adds
sixteen ordinary stone blocks in a bounded original reserve stockpile and
one plain iron pickaxe at fresh locker commissioning. This is a finite
material stockpile, not geological mining or replenishment. v7/v8 layouts
remain unchanged. Original chunk proof prevents re-commissioning on reload;
stockpile cells are explicitly excluded from damage reconstruction. Real
player-placed replacement stone is a material input, not a saved ore claim.
No new worker, wallet or persistent production timer. Current missing
furnace demand, intact station, safe loaded original cells, usable tool and
a detached complete shortage proof are required. Actual employee attendance
is tracked using the existing sixty-tick cadence and twenty-tick gap rule;
same-tick repeats cannot mine. One ordinary native cobblestone loot result
and actual pickaxe wear settle only after removal of the original block.
Finished stock and feasible native crafting remain ahead of extraction.
Native navigation remains responsible for movement. Lost tool, incomplete
remaining stock, disabled mob griefing, unsafe cells or missing station hold
work. No forced chunks, terrain-wide search, auto-respawn or free payment.
The added endpoint case checks finite recipe feasibility, modified-tool
rejection, stockpile damage exclusion and same-tick denial. It is not a
positive elapsed extraction test, fresh generation proof or physical
freight journey. Updated optional case plan retains all 42 previous cases,
43 in eleven shards. Compilation, actual positive mining, restart, updated
Python tests and combined runtime remain pending; renewable forestry,
books, sustained raw production and multi-city recovery remain incomplete.
Main, earlier branches, active pack, Studio and existing saves unchanged.

## Regional renewable timber pilot

Stacked on exact #308 head `24d9ce48d9ca235d0fa7b8b8e5f367f193efd5fd`.
Fresh v10 regional government reserves reuse the bounded native oak
courtyard with an open daylight shaft above its transparent cap. Earlier
v7–v9 layouts are unchanged. One plain iron axe and one spare oak sapling
are commissioned once, alongside the existing initial stock. No logs are
authored, no forced growth or recurring free stock is introduced.
The existing timber work owner now shares native seed planting, leaf loot,
log drops, axe wear, complete replacement-axe recipes and sixty-tick
attendance with regional staff. Regional transient progress is separate
from the local engineer and tied to the current original repair record,
cursor, product, donor, worker, block and actual tool. Only a pending
crafting-table or lectern shortage for which up to three native logs can
complete a recipe admits timber work. Other lectern ingredients must
already be present. Finished stock and feasible crafting take precedence.
Resource cells are excluded by the existing timber reconstruction guard.
A damaged cap, lost seed supply, unavailable tool recipe or unsafe/unloaded
site holds work. Tools require existing real recipe ingredients; no
upstream regional iron or book producer is added. The new endpoint test
covers v10 geometry, cap denial, actual axe recipe, seed placement, resource
exclusion and no same-tick harvesting. It declares a log for the negative
attendance check, not actual elapsed native tree growth or positive harvest.
All previous 43 cases are retained; 44 in eleven optional shards. Java build,
native execution, natural growth, positive elapsed harvesting, regional
source replenishment, and full gameplay/physical transport remain unverified.
The active pack, earlier branches and existing saves are unchanged.

## Finite regional replacement pickaxe

Stacked on exact #309 head `e2c5b08f8ed611e528b97b467679f46afa7238cd`. No new template or saved
field: v9/v10 regional extraction already owns the original native station,
finite stone cells and actual stock. Existing sufficient ordinary pickaxes
win, including a suitable later slot after an insufficiently worn earlier
one. Only when a complete replacement tool recipe plus all remaining safe
stone, durability, inventory space and the final native furnace recipe are
feasible may the regional clerk craft a replacement. Three iron ingots and
two sticks are consumed; native planks and sticks may be manufactured one
batch at a time from existing wood. Earlier worn tools remain untouched.
The same voluntary intake now accepts the minimum missing ordinary tool
ingredient only when it unlocks the complete path; no automatic iron
supply, new wage, currency, timer or synthetic stock. The original worker
must physically attend the existing intact station. Subsequent mining
selects the exact sufficient tool and binds observed attendance to the
current repair ID/cursor as well as donor, worker, cell and tool.
The additive endpoint test checks incomplete stone, existing tool priority,
missing station, exact contributed iron, actual log/plank/stick/tool
recipes, preservation of a worn tool and same-tick extraction denial.
It does not prove positive elapsed mining or native movement. The optional
batch plan retains 44 earlier cases and adds one, 45 across 12 shards.
Native compilation, execution, positive elapsed work and actual intercity
freight remain pending. Regional iron production and sustained raw supply
remain incomplete. Main, old branches, active pack, existing saves, Studio
and previous automatic jobs remain unchanged.

## Regional finite native iron smelting

Stacked on exact #310 head `4c63e74ab345b18f2f05a6133f33b041c678eddd`. Fresh v11 regional government
reserves add one original native furnace in the existing footprint. Older
v7–v10 plans are not upgraded. The original fresh locker writer commissions
three raw iron and one coal once, enough for the initial native tool recipe
under ordinary Minecraft fuel rules. This is finite initial raw stock, not
an ore mine, recurring replenishment, or a generated iron ingot.
Only current missing supported hardware with a complete downstream mining
pickaxe or forestry axe path may request the exact missing ingots. Existing
finished hardware, complete recipes and feasible tools/work win. The
shared native recipe admission checks the actual smelting result; a bound
of 400 native cook ticks per raw iron keeps the single ordinary coal charge
scoped. The runtime furnace, not the planner, owns burn and cook progression.
Actual eligible regional clerk attendance transfers real raw iron/fuel into
the original intact plain furnace one item at a time and collects actual
output only after it exists. No injected cook progress, new worker, wallet,
fee, forced chunk or hidden inventory. Foreign furnace metadata/contents
are refused, and ordinary public UI access is blocked at its exact cell.
Voluntary raw iron/coal contributions are only accepted as the minimum
last input completing the finite downstream path. A vanished demand leaves
already loaded material/output in native custody for later eligible work.
The receiving-slot transaction can refund only an unchanged original owner
and destination; arbitrary callbacks and cross-file crashes remain
unqualified. Hoppers and external automation are not a new security proof.
One additive endpoint case checks incomplete downstream stock, destroyed
station, exact fuel contribution, remote worker, foreign recipe refusal,
real furnace custody and same-tick no-ingot control. It does not assert
positive elapsed smelting or physical intercity travel. The 45 prior cases
are retained; 46 cases in twelve optional shards. Java compile, native
execution and updated Python tests remain pending. Ore extraction, tool
bootstrap after all initial materials are exhausted, positive elapsed
smelting, sustained iron/fuel production and full integration are incomplete.
No main, earlier branch, active pack, Test Studio, existing world or original
automatic workflow change.

## Finite regional iron and coal extraction

Stacked on exact #311 head `bb4efdbd4413076d5b5537265f9cee634ed0d7c2`. Fresh v12 regional reserves add
8 native iron ore and 4 native coal ore cells at distinct positions inside
the existing footprint. Existing v7–v11 plans remain unchanged; initial
v11 furnace charge is preserved. The same finite stone extraction owner
now supports actual ordinary raw iron and coal loot for the exact current
replacement-tool dependency. A detached proof must establish the whole
remaining shortage, original pickaxe durability, actual safe loaded ore
and fuel cells, native smelting, downstream tool and hardware recipe and
stock space. Existing adequate tools, ready hardware, complete recipes and
already feasible smelting win; coal precedes iron when both are missing.
The original tool cannot assume its own replacement is already available.
Existing observed 60-tick work / 20-tick gap rules, exact demand ID/cursor,
product, donor, worker, cell, selected tool slot and actual block state
bind attendance. Only native loot and real tool wear follow actual removal.
Resource cells are not reconstruction assets; no ore regeneration, new
worker, currency, persistent timer, arbitrary terrain mining or synthetic
fuel. Player-placed real replacement blocks are physical contributed inputs,
not a hidden claim or automatic replenishment. The new endpoint case checks
v12 bounded cells, missing fuel, insufficient original tool durability,
adequate later-tool priority, exact coal-first planning, resource exclusion
and same-tick denial. No positive elapsed extraction or smelting is claimed.
All 46 earlier cases retained; 47 in twelve optional shards. Earlier distinct
reservoir checkpoint passed 16/16 at inspection. The new Java candidate,
actual native extraction, elapsed smelting, real travel, sustained fuel and
ore replenishment, runner contract tests and full integration remain pending.
Main, predecessor branches, active pack, Studio, existing saves and original
automatic workflow jobs remain unchanged.

## Regional finite native paper and book production

Stacked on exact #312 head `46ddc56fc237a2fdba63a1f3ee3ab7c31112da99`. Existing v8+ regional manufacturing
stations can extend the closed lectern recipe path to registered native
paper (three sugar cane to three paper) and book (three paper plus one
leather) recipes. The original local workshop lectern path is unchanged.
The regional planner proves the entire bounded path from actual stock
before any recipe batch, up to twelve batches including wood, slabs,
bookshelf and lectern. Finished stock and existing books remain ahead of
raw ingredients. Actual eligible regional staff attendance and the
original intact station remain required; no new worker, fee, template,
saved fields, stock generation or economy.
To avoid empty-locker bootstrap deadlock, voluntary cane/paper/leather
intake has a narrowly scoped staged exception: the exact deficit of one
book ingredient for one current missing lectern may be accepted before
other materials arrive, at most nine cane/paper or three leather. A
read-only detached proof may simulate the other missing book inputs and
up to three logs, but no hypothetical item is committed and actual
manufacturing waits until every required ingredient exists. Other intake
rules, including wood-only refusal without sufficient book ingredients,
remain unchanged. No extra payment or speculative manufacturing. The
new endpoint test starts with an empty v8 reserve and checks modified and
partial cane refusal, exact staged cane and leather, no production until
wood exists, real per-batch paper and book consumption, actual bookshelf
and one lectern, surplus slabs and no payment/replay. No actual farming,
leather production, native movement, freight, or positive elapsed mining
or smelting is proved. All 47 predecessor cases retained, 48 in twelve
optional shards. Java compilation, native execution and updated runner
contract tests remain pending. No main, previous branch, active pack,
Studio, existing save or original automatic workflow change.

## Renewable native regional sugar cane pilot

Stacked on exact #313 head `85825f3039cb1e5d218cc20054c96066314fc9aa`. Fresh v13 reserves add three
native irrigated interior cane plots without changing the footprint,
regional cohort, or existing v7–v12 layouts. Only base stems, dirt and
water are authored; upper stalks use ordinary native random growth.
Current exact missing lectern demand may harvest only actual uppermost
native cane, preserving the base, with real eligible local clerk attendance,
loaded protected-site checks, native loot and stock capacity. The entire
remaining cane recipe deficit must be feasible using actual other inputs,
or the existing actionable native timber path. Missing leather still holds
production. A lost set of stems may consume one real held cane to replant
an intact irrigated cell; an existing ready stem waits for native growth.
No accelerated growth, arbitrary terrain work, timer, worker, currency,
free material or extra work payment. Cane resource cells are excluded from
reconstruction receipts. Original guarded fresh generation owns planting;
older saved layouts are not retrofitted. A new endpoint case checks dry plot
denial, actual seed consumption, same-tick no growth, off-duty refusal,
actual top-stalk loot, base preservation and exact downstream native lectern
recipes. Grown stalks are explicitly declared in the test; positive elapsed
random growth, fresh commissioning, physical travel and full integration
are not proved. Arbitrary callbacks and cross-file atomicity remain
unqualified. All 48 prior cases retained, 49 in thirteen optional shards.
Java compilation, native execution and updated runner contracts pending.
Leather supply and sustainable depleted-resource procurement remain incomplete.
Main, previous branches, existing saves, active pack, Studio and original
automatic CI unchanged.

## Finite public leather freight for regional book manufacturing

Stacked on exact #314 head `0e724720e6b778c27178185f0f55a52c3eac472c`. Existing municipal native reserve
lockers can supply an exact one-to-three leather shortage from one ordinary
source slot to a regional manufacturing reserve, on the existing direct
READY paid public road route. The original country treasury fare cap and
reserve, parcel escrow, actor, route interruption and refund remain the only
owners. Actual downstream lectern production or currently actionable cane,
timber or tool work must be feasible with the received leather. Existing
finished or feasible regional lectern paths win; at most one pending raw
leather parcel. The new optional marker belongs only to an existing public
parcel and permits same-country enrolled government destinations; live
plan validation, ordinary native source/destination ownership and exact
one-slot receipt still apply. Older codecs do not recognize the marker.
Already public arrived material remains public if demand is superseded;
returned cargo uses its actual eligible terminal or retains custody. No
new stock generator, leather price, economy, worker, world template or
new inventory/transport owner. The native source must already possess
actual leather; this does NOT turn livestock ledger counts into items.

The separately developed FoodEconomy (inspected #301 head
`741f009bcb2a847f30e535c80a0c784b8b45f04d`) has leather byproduct in its
herd-harvest recipe and existing shipment/durable receiver protocol, but
is absent on this recovery stack. Its receiver maps only supported food
goods into CityLife business stock. Do not copy the food ledger or mint
leather out of it. A shared integration candidate needs a qualified
ledger-to-native-inventory settlement, exact source/destination mapping,
real freight evidence and interruption/reopen handling before automated
livestock acquisition is enabled. This increment prepares the native
redistribution path only; cattle raising and food-source transfer are
not implemented here.

One additive endpoint case declares actual public leather and regional
recipe inputs, rejects incomplete downstream/source, modified/locked stock,
checks exact treasury fare, codec, matching scheduled arrival, locked
receiver, one receiving receipt and actual native lectern recipe. All 49
prior cases retained; 50 in thirteen optional shards. Java compilation,
native tests, cancellation/physical intercity route and cross-file crash
atomicity remain unqualified, updated Python runner tests pending. Main,
previous branches, active pack, Studio, existing saves and original
automatic CI remain unchanged.
