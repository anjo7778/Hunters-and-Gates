# Public Credits and preserved Phase 4 payments

The integrated candidate builds on the current Phase 4 implementation and the
separate food economy developed in [PR #192](https://github.com/anjo7778/Hunters-and-Gates/pull/192).
It introduces Credits without silently changing an existing world's payment
system. See [the integration record](PHASE419_PHASE4_INTEGRATION.md) for the exact
source parents, verification status and delivery boundary.

## World currency policy

| World or choice | Public payment authority |
| --- | --- |
| Existing world without a currency marker, default configuration | Original native Gold wallet; fractional balances and existing obligations remain in their original unit. |
| Existing world with a valid saved authority, default configuration | That same saved authority. Installing or removing a currency mod does not select another one. |
| New world created with **Money: Credits (bank)** | The player's actual Lightman's personal bank, when the exact supported mod is installed. |
| New world created with **Money: Credits** | The built-in UUID-keyed Credits ledger when Lightman is absent. |
| New world created with **Money: Classic Gold** | Original native Gold payments. |
| Dedicated server with default configuration | Preserve an existing authority; an unmarked world retains native Gold. An administrator can explicitly select a Credits backend before first use in a fresh world. |

The native world-creation screen defaults to Credits for a genuinely new world.
Its one-shot handoff is bound to the exact storage path and singleplayer owner.
The server applies it before the new overworld is initialized. It cannot overwrite
a different, unreadable or existing saved selection. Cancelling creation, opening
an existing world or reconnecting cannot reuse the handoff.

In a Credits world, civilians, ordinary Hunters and System users share the public
Credits economy, abbreviated **Cr**. The System player's private Gold remains in
its original Solo Leveling state. There is no exchange rate, automatic conversion,
balance copying or requirement to possess System access to use Credits.

Preserving an old Gold world deliberately preserves its historical wallet policy.
It does not retroactively split old public income from private System rewards.
There is no reliable transaction history from which to infer that split.

## One authority for each payment

`PlayerGuildFunds.balance/spend/add` is the pinned Hunter Society payment boundary.
Its mixins delegate unchanged in valid legacy mode and use `WorldCredits` in a
Credits world. Owned public services use the same world-aware facade. A failed or
misconfigured Credits operation never falls back to spending System Gold.

| Owner or operation | Storage and ownership |
| --- | --- |
| Built-in player Credits | Overworld `huntersgates_world_credits` SavedData, keyed by player UUID. |
| Lightman player Credits | The actual personal bank in the verified native `main` chain. No independently spendable mirror. |
| Legacy player payments | Original `PlayerGuildFunds` implementation, including its native fractional balance and affordability tolerance. |
| Society NPC operating cash | Existing `SocietyHunterProfile.marketGold`; the native compatibility field name is retained. |
| Food workers, businesses and autonomous customers | Existing finite food-economy accounts. |
| Guild treasuries, shipments and pending service payments | Their existing owning native or addon ledgers. No duplicated starting balance. |
| System shop, private rewards and private crystal redemption | Original private System Gold paths. |

New Credits accounts start at **zero**. District commissioning capital remains
finite and belongs to businesses and NPCs. Paid work, funded contracts and sales
supply ordinary player income. Reconnecting does not create another account.

Public shop, city, phone, guild and Society displays use the world's saved unit.
The server synchronizes that display unit on login, respawn and dimension change;
the client resets it on disconnect. Display state has no payment authority. A
paused or mismatched configuration does not rename the saved wallet. Native NBT
keys, item names and private System screens are preserved.

## Lightman's Currency

The reviewed release is **Lightman's Currency 1.21-2.3.0.6** for Minecraft 1.21.1 /
NeoForge. The external JAR is pinned by exact size, SHA-256, native mod ID and
version. It is not bundled inside the first-party addon. The API and supply
controls are documented in [currency compatibility](PHASE419_CURRENCY_COMPATIBILITY.md).

This connection uses the personal **bank**. Physical coins or wallets must be
deposited through native banking controls before they fund an addon purchase.
The adapter does not scan inventory, impersonate NPCs as player accounts or
invoke an administrative money grant. One raw base unit in the pinned `main`
coin chain is one Credit. Its existing denomination ratios are verified at
runtime; an edited chain cannot reinterpret saved balances.

The application cap is 10^15, but the pinned native representation can express at
most 214,748,364,799,999 base units exactly. The adapter applies the smaller native
limit and verifies round trips. It preflights full insertions/withdrawals and
checks both the return value and actual balance change. A partial operation or
exception restores the native storage checkpoint; failed restoration is an error.

Production templates under `addon/currency-config/` disable minting, melting,
configured drops, starting gifts, interest and automatic conversions. They do not
force a backend or migrate a save. Their use and the reviewed food dependencies
are staged in the inactive alpha.4 delivery candidate until release acceptance.

## Configuration and persistence

The server config is `huntersgates-currency-server.toml`:

```toml
[worldCurrency]
backend = "preserve"
```

Supported values are `preserve`, `legacy`, `builtin` and `lightmanscurrency`.
`preserve` is the production default. An explicit setting that conflicts with a
persisted authority pauses payments; it does not replace the marker. Restore the
original setting to resume. Selecting Lightman requires its exact supported
runtime. Missing or unsupported native banking, a changed coin chain and
unreadable/future ledger data fail closed without creating a substitute account.

Legacy and Lightman modes contain no independently spendable built-in numeric
account. Lightman mode retains only its authority marker and durable public payout
receipts. Invalid records are kept read-only rather than replaced with empty data.

## Phase 4 settlements and recovery

The combined candidate retains original Phase 4 shops, property, leases, tickets,
private aircraft and vehicle ownership paths. Their prices and normal success
conditions remain unchanged. New safeguards cover the failure boundaries where a
bank can reject a complete payment:

- A recipient's capacity is checked before a vehicle transfer debits its buyer.
  A later insertion failure retains a bounded refund claim and leaves ownership
  unchanged.
- Refund settlement checks available state revisions before paying and removing
  the claim, preventing an exhaustion failure after a payment has already landed.
- Private-air charter booking reserves the required state revisions before fare
  debit and route/vehicle/ticket mutations.
- Guild disband/signing payouts, public refunds and food transactions retain
  their owning treasury or claim until the complete recipient payment succeeds.
- A legacy pending gate refund is not guessed into Credits. In a legacy world the
  original refund path remains active; conversion of old liabilities is not
  performed.

These are server-thread and normal save/reload guarantees. Minecraft SavedData,
player inventory and an external bank file do not form one atomic filesystem
transaction. Abrupt process/power-loss recovery across all owners is not claimed.

## Reproducing acceptance profiles

```sh
python tools/fetch_addon_dependencies.py --full-pack
python tools/prepare_food_test.py
cd addon

# Original Phase 4 Gold tests, with the real bank installed.
./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true \
  -PtransportRuntime=true -PcurrencyRuntime=true -PcurrencyBackend=preserve \
  runGameTestServer

# Bank, food and actual Phase 4 payment services together.
./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true \
  -PtransportRuntime=true -PfoodRuntime=true -PcurrencyRuntime=true \
  -PcurrencyTestsOnly=true -PcurrencyBackend=lightmanscurrency runGameTestServer

# Real native creation choice, purchase, save, disconnect and rejoin.
./gradlew --no-daemon -PfullPackRuntime=true -PfoodRuntime=true \
  -PcurrencyRuntime=true -PcurrencyBackend=preserve runFoodClientSmoke
```

Use independent disposable directories for different monetary authorities. The
baseline full native suites retain their original Gold assertions. Their rendered
new-world fixtures explicitly choose legacy configuration, so the new Credits
default does not change what those original tests measure. Focused bank profiles
run both with and without Society, and the combined city/transport profile adds
the actual Phase 4 service tests.

The rendered currency gate must click Credits to Classic Gold and back in the
native creation screen. Before any fixture grant, it reads the already installed
saved marker, verifies the exact world/owner and zero account/claim state, then
performs a real food purchase and same-world save/rejoin. Strict verifiers bind
all scheduled checks, seven captures, creation sources and native dependency
hashes to the exact tested source. Compilation and older isolated green checks
do not certify this combined candidate.
