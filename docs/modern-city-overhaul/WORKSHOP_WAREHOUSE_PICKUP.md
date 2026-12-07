# Staffed workshop warehouse pickup

## Gameplay gap and resulting flow

The existing workshop equipment counter sells a real local Hunter consignment through `CommerceService.buyFixedPrice`. Payment transfers the original saved lot to the buyer, but the counter previously directed the buyer to the separate Market warehouse. The existing native checkout case completed pickup by calling `CommerceService.claimLot` directly. The item was retained and could be collected through other Market interfaces; the local counter flow was incomplete.

The existing workshop property action still opens `/huntercity equipment <facility>`. Its native sale rows and one-use purchase quotes remain intact. A successful `/huntercity equipmentbuy <token> <row>` now displays a **Collect purchased item** action for the actual quoted facility and returned original lot ID.

`/huntercity equipmentclaim <facility> <lot>` rechecks the live staffed counter, then invokes the original claim operation. The counter also displays up to 16 of the player's existing claimable warehouse lots, in stable ID order, with a refresh action. Pickup remains available when there are no items for sale and no purchase quote. After collecting visible items, refreshing exposes remaining stored items within the same bound.

These are the player's shared native Market warehouse items. The change does not assign a new storage location or imply that every displayed item was purchased at this workshop.

## Existing owners and checks

Only `CityEquipmentCounter` and `CityLifeCommands` change in production. The counter uses the original `CommerceService.snapshot` projection's `mayClaim` field for display and delegates pickup to the unchanged `CommerceService.claimLot`. No new listing eligibility filter is imposed on already-owned items.

The original counter still requires a live, non-spectator player in the loaded overworld, a matching active infrastructure plan and city registration, an eligible workshop property and business, permitted entry, the existing service proximity check, and a physically present on-duty employee. Pickup repeats those current checks independently of any previous purchase quote.

The original claim owner checks lot ownership and `STORED` status, decodes the original saved item, requires an empty inventory slot, preserves applicable unique-custody checks, and only then transfers the complete item and marks the sole stored lot `CLAIMED`. Failed pickup does not buy the item again or create a replacement. A full inventory can be corrected and retried through the same command or reopened counter. Existing saved custody supplies the pickup list after reload; no transient purchase lease is required.

`quotedFacility` only reads the current player's existing purchase lease so the command can display the correct collection link after a successful checkout. It does not authorize checkout or extend the quote. The original `counter`, `offer` and `purchase` methods retain their checks and one-use behavior.

No persistent schema, secondary inventory, wallet, staff identity, restocking source or facility-specific custody owner is introduced. The existing Society portal, institutional scope, commerce implementation and terminal services screen remain unchanged. The terminal screen is shared with PR241's separate utilities and repair work.

## Focused native acceptance

`NativeSocietyWorkshopPickupGameTests` adds three required component cases:

- `workshopPickupCommandCollectsOnePaidNativeConsignment`: an actual Hunter-owned consignment is bought through the registered command and collected through its surfaced action, preserving the original components and sole seller payment.
- `fullInventoryPreservesPickupThroughNativeOwnerReloadAndRetry`: failed collection retains the original stored item; native owner serialization/reload and a later empty slot allow a retry without a purchase lease or second charge.
- `workshopPickupRejectsForeignAndUnavailableCounterWithoutMutation`: foreign ownership and unavailable current-counter conditions reject pickup while retaining saved custody and funds.

The cases use disposable native players, explicit funded fixture state and an explicitly positioned on-duty civilian body. They establish the counter's component behavior; they do not certify normal commuting, an unfunded survival economy, naturally generated workshop operation or a rendered player journey.

The existing Society evidence inventory requires the new class's exact annotated methods. Its focused control removes each actual method in turn and requires rejection despite 100 unrelated passing cases, then accepts complete exact coverage. The discovery inventory and all previous required domains remain in place.

Local Java syntax parsing and inventory controls cannot establish Minecraft type resolution or execution. Actual compilation and all three native cases must qualify the final successor source in CI. Prior-source results retain their original identities, including the discovery-fixture failure at `8e725c1` and the separate preparation correction at `84591e7`. Combined acceptance is still required before merge, release, activation or save migration.
