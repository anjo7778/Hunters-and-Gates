# Regional economy: automatic replenishment

This work continues draft PR [#322](https://github.com/anjo7778/Hunters-and-Gates/pull/322)
on `feature/complete-regional-economy-20261208`, starting from
`6e054fa9dfae102183d324e1cd6654c2df6be973`. Its immediate base remains the
generated-storefront and finite-food handoff in PR #301. This increment changes
the original FoodEconomy planner; it does not constitute complete regional or
generated-city gameplay acceptance.

## Shared storage commitments

New automatic production and internal freight use the same capacity budget:

```
capacity - stocked goods - reserved production outputs - outstanding incoming cargo
```

Production may also use the space freed by its own consumed inputs. This matters
when a shipment has already booked the destination and a worker subsequently
becomes available: an expanding recipe must wait if its outputs would use that
same space. A recipe that releases enough occupied space can still proceed.

The budget is calculated from existing owners. There is no new saved reservation
ledger, new inventory, or save-schema change. Manual stock imports and settlement
of existing shipments retain their original physical-space rules, including
waiting for room and later recovery. Older cargo is not rejected or cancelled by
the new planning rule.

## Supplier admission

For each existing replenishment need, eligible suppliers are considered by
horizontal distance, followed by stable business ID for equal distances. A new
order requires actual owned stock, the buyer's original funds, space in the
seller's account, an operational source, and its own paid, available driver
passing the existing work gate. Unavailable suppliers are skipped before stock,
money, or a shipment ID is reserved.

The native work gate can move a driver toward the original loading dock. It is
not a proof that a complete route to the destination exists. Original pickup,
travel-clock, arrival, cargo, escrow and settlement owners still govern the
issued shipment. A later source outage does not reselect a supplier or erase
already-owned cargo.

## Supply direction and surplus

For each commodity, the current available recipe catalog establishes a business's
role. Staffing and temporary ingredient shortages do not change that role.

| Role | Definition |
| --- | --- |
| Producer | An available registered recipe for this kind of business outputs more of the commodity than it consumes. |
| Distributor | A warehouse or agricultural center that is not a producer of this commodity. |
| Other buyer | A remaining business, including a shop or restaurant purchasing this commodity. |

Producer-to-distributor, producer-to-buyer and distributor-to-buyer orders retain
the existing minimum operating stock. Peer and upstream orders can use only
stock above the greater of that minimum and the source's own current
replenishment target. This prevents two understocked warehouses or shops from
repeatedly buying the same goods back from each other, while a warehouse can
still distribute its ordinary stock to retail. Actual surplus can move between
peers or upstream. Returned containers with no competing target can still reach
their next user.

This is a conservative procurement policy. A depleted producer may wait for
another producer to accumulate genuine surplus; a temporarily unstaffed bakery
does not automatically become a wholesale buyer of its own usual output. Daily
target rotation still exists, so this rule is not a proof that every possible
long-term economic cycle is absent. Explicit CityLife food offers and their
persisted supplier bindings retain their original rules.

Producer capability is calculated once per planning visit, source targets are
cached within that visit, and the production capacity budget is calculated once
per production visit. Existing business, recipe, shipment and work limits remain
in force. No new performance acceptance is implied by those bounds.

## Verification scope

The new domain tests exercise shipment-before-production capacity, operational
and distance-based supplier selection, equal-distance determinism, peer scarcity,
surplus transfers, forward distribution, returned containers, and a repeated
harvest/baking/warehouse/retail purchase chain across a JSON codec reload. The
chain begins with finite seeds and does not add founding stock after it starts.
Stock custody and total money are checked throughout.

The tests use the original Java domain, real Gson and real JUnit. Their work and
arrival gates are explicitly controlled fixtures. A codec reload is not a
Minecraft process restart; granted domain harvest/arrival gates are not evidence
of crop growth, worker navigation or intercity travel in a native world.

The final committed candidate passed 71 domain tests with no failures, errors,
skips or aborts. Exact source hashes, original test reports and baseline failures
are preserved in the [verification record](verification/regional-economy-20261208/README.md).
The ordinary Gradle and native acceptance gates remain required.

## Native continuation and qualification

The continuation also implements [original-business freight booking](REGIONAL_FOOD_FREIGHT.md)
and the [finite nonfood intake contract](REGIONAL_FINITE_GOODS_INTAKE.md).
The combined source passed [198 domain and original NBT codec tests](verification/regional-economy-integration-20261208/README.md).
These contracts retain original stock and cash owners. The [native continuation](REGIONAL_ECONOMY_NATIVE.md)
now registers explicit regional mappings, original employee and vehicle handoffs,
ordered primary checkpoints, safe returns and ticket retirement, plus original
paper/book production adapters, renewable native bamboo and factory sticks,
and equipped native workshops. The remaining qualification is tracked against
that integrated implementation rather than treating the earlier contracts as
finished native gameplay.

- Qualify generated producers, distribution sites and storefronts together,
  including normal district placement and actual repeated deliveries.
- Verify the connected Food, CityLife, infrastructure and recovery integrations
  at their retained cross-save custody boundaries.
- Qualify recurring paper, book and construction-stick production and receipt;
  the common iron and other printing-good contracts do not create producers.
- Execute native production, interruption, disaster, process-restart, optional
  mod, rendered and combined acceptance on the final integrated source.

This branch remains draft. The local city-food pilot retains its existing
disabled-by-default setting and 24-block route limit. Main, release definitions,
managed-pack activation and player saves are outside this change.
