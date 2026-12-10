# MCA automatic conversion and HG civilian ownership

This optional integration protects an existing HG city or food-economy
biography's physical villager body while preserving MCA's normal conversion of ordinary villagers.
It is an isolated compatibility candidate until the same-source native and
rendered routes pass. The historical failed raw HunterLife trial and the old
two-field `preserve-hg-owners` policy remain separate evidence.

On qualification source `8e30328b2ccbe29530409148aaac80bf4f4e8ab0`, both native
population cases pass within the complete HunterLife targeted-policy run. The
full baseline and HunterLife gates each pass 1,029 root cases plus Wukong's five
original cases. Combined native and all full rendered qualification are still
pending; see the [source-bound status matrix](SLR_GAMEPLAY_COMPATIBILITY_STATUS.md).

## Reviewed boundary

The inspected provider is `mca-neoforge-7.7.36-beta.3+1.21.1.jar`, version
`7.7.36-beta.3+1.21.1`, 12,141,510 bytes, SHA-256
`de4763d34a41cb84ffa392b87cdb23191beddda2323b56552a1a2fcd7c436fc3`.
The existing HG city service uses the pinned Hunter Society API version
`0.17.0.14`. The optional mixin plugin checks those versions and the exact MCA
archive filename, length and digest before permitting required injection
matching. An absent provider or changed MCA archive leaves this mixin inactive.

In the reviewed MCA bytecode, `MixinServerWorld.onAddEntity` calls
`SpawnQueue.addVillager(Entity):boolean`. A true result cancels normal native
entity admission; MCA later discards the original and creates a
`VillagerEntityMCA`. That replacement has a different UUID and does not carry
the original persistent HG ownership data. HG city civilians and employees
already have saved biographies, wallets and business membership keyed by the
original UUID, so automatic replacement breaks that ownership.

`McaOwnedPopulationMixin` intercepts only this exact descriptor:

```text
net.conczin.mca.server.SpawnQueue
addVillager(Lnet/minecraft/world/entity/Entity;)Z
```

It returns false at the start only when `McaPopulationBridge.preserves` finds an
alive, nonremoved, exact vanilla `Villager` on the actual server thread, the
exact reviewed MCA archive and required transformation, and one of these two
existing owner contracts:

| Owner | Required evidence |
| --- | --- |
| City civilian or employee | Overworld body, `CityLifeService.CIVILIAN_TAG`, and an existing living civilian with that UUID in the usable, nonquarantined native Hunter Society services carrier. |
| Food civilian or employee | `FoodWorldActors.OWNER_KEY`, a healthy existing food ledger, and an available non-player citizen with that UUID in the same dimension. The marked business must exist in the same dimension. An employee's saved employer and business worker row must match the marked role exactly; an unemployed citizen must have the `CUSTOMER` role. Identities already owned by native Hunter bodies are excluded. |

Employees are existing civilians whose saved workplace and business employee
set point to the same identity. They require no new exemption tag or duplicate
record. A marker alone cannot reserve a villager. MCA's own villager subclasses,
ordinary villagers, zombies and zombie villagers continue through their
original provider branches. The food ledger supplies its own distinct
authoritative checks; a food tag without the matching saved owner is rejected.
Disabled-but-still-owned food ledgers retain their bodies.

Returning false from the queue does not force the server to admit the entity.
Vanilla duplicate-UUID checks, native entity sections and ordinary NeoForge/HG
join validation still run. The bridge does not write UUIDs, civilian records,
player progression, body data, wallets, health, inventory or configuration. It
reads the existing service carrier rather than calling the service-state
initializer. Native city saved-data lookup itself follows the existing Hunter
Society loading API. `FoodRuntime.existingData` reads the current controller's
ledger, or performs native `DimensionDataStorage.get` before controller startup.
That read can load an existing save but does not call the constructor for
missing data or activate the controller. `FoodSavedData.hasNativeHunter` exposes
only the existing body-ownership distinction.

This boundary covers automatic world admission. MCA's explicit administrative
`SpawnQueue.convert(Villager)` path remains unchanged. It is not proof that an
administrator can explicitly replace an HG owner body without affecting that
body's separate city ownership.

## Explicit policy and installed proof

The new `preserve-owned-population` trial keeps
`overwriteOriginalVillagers=true`. Its only gameplay opt-out is
`launchIntoDestiny=false`, because initial player customization conflicts with
the existing player identity owner. Preparing that policy does not modify a
managed pack or an old runtime directory. See [the MCA policy evidence
contract](HUNTERLIFE_MCA_POLICY.md) for the isolated directory, immutable
snapshots and exact-source proof requirements.

`McaPopulationBridge.isReady()` is a read-only public readiness check for the
policy observer. It requires the exact loaded archive and the plugin's
`postApply` witness for the exact target and mixin. If the target has not yet
loaded, it requests class loading without target initialization so the required
injection is checked. A configuration value alone cannot claim installation.
The readiness witness is necessary; the native behavior assertions below are
still needed to qualify the integration.

## Native qualification

`NativeSocietyMcaPopulationGameTests` adds two tests without changing existing
native assertions:

1. The archive control requires actual installed readiness when MCA is
   present, reports absence truthfully in the baseline, and rejects a wrong
   version or a same-name, same-size copy with one changed byte. The original
   provider archive is never edited.
2. A bounded fixture creates funded biographies through the existing city
   state service and employs one of them through the real business operation.
   The production `CityLifeService.createView` factory supplies both bodies,
   including canonical UUID, marker and native admission. Repeated bridge
   reads must preserve the city serialization, dirty flag, body data, health
   and possessions; a native villager carrying only the marker must fail the
   ownership check. A separate ordinary vanilla villager enters the real
   native server queue and must become an actual `VillagerEntityMCA` on normal
   server ticks, with its old body removed. Both HG bodies must remain the
   same exact native objects. The real Hunter Society save/load codec must
   retain the owner records, wallets and employment, and the bridge must then
   recognize those restored records. The same fixture creates a food employee
   and customer through the actual food ledger and `FoodWorldActors.ensureOnce`
   factory. It verifies both bodies survive with conversion enabled, rejects
   forged UUID/business/role tags and unavailable, native-Hunter-owned or
   quarantined records, and checks the real food save/load codec. Missing
   ledgers must remain absent; disabled ledgers and existing native storage
   before controller startup must remain readable without activation.

The fixture waits for native entity-section readiness in its own nearby
chunks. It neither bypasses that readiness nor manually ticks MCA's queue.
Success, failure and timeout cleanup restore the previous native carrier,
remove only fixture-owned entities and any still-pending fixture queue
references, and release only the chunk tickets acquired by the test. The
saved-data check is a codec component test, not a process restart or player
save/rejoin claim. Full native coverage and the independent rendered
save/rejoin route remain required.
