# Credits and private System Gold

This is isolated development on `feature/phase419-food-economy-isolated` in
[draft PR #192](https://github.com/anjo7778/Hunters-and-Gates/pull/192). It does not
update the managed pack, its overrides or pins, publish a release, activate Test
Studio, or merge the feature. Food districts remain explicitly commissioned.

## Public money

Ordinary commerce uses **Credits**, abbreviated **Cr**. Civilians, ordinary
Hunters and the System player all participate in this public economy. Private
System Gold remains the existing private progression balance. There is no
exchange, automatic conversion, balance copying, or dependency on System access
for holding Credits or buying food.

| Owner or operation | Authority and currency |
| --- | --- |
| Player shopping, wages, auction bids/proceeds, guild deposits/withdrawals, gate fees and public contracts | `WorldCredits`; one configured and persisted authority per world. |
| Built-in player Credits | UUID-keyed overworld `huntersgates_world_credits` SavedData. |
| Optional Lightman player Credits | The player's actual Lightman personal bank account in the verified `main` coin chain. No independently spendable mirror. |
| Society NPC operating cash | Existing `SocietyHunterProfile.marketGold`, denominated in Credits. Its native field name is preserved. |
| Food workers, businesses and autonomous customer cash | Existing food-owned citizen/business accounts, denominated in Credits. |
| Guild treasuries, shipments and pending public payments | Existing owning native or addon ledger. No new duplicate account is initialized from these balances. |
| System shop, private rewards and private crystal redemption | Existing native System Gold. These payment paths are not redirected. |

`PlayerGuildFunds.balance/spend/add` is the verified Hunter Society payment
boundary. Three exact required mixin injections redirect it to `WorldCredits`.
Owned public services call the same Credits API explicitly. The adapter never
falls back to private Gold if an account is full, missing, corrupt or unavailable.
World-facing shop, phone, Society, guild and tournament labels show Credits; native
NBT and compatibility field names remain unchanged.

New player accounts start at **zero Credits**. The existing System Gold balance
is left unchanged, including any fractional component. This implements separation
without inventing an exchange rate or duplicating a mixed old balance. Finite
district commissioning cash stays owned by its businesses and NPCs. Ordinary
player earnings come through the already funded public payment routes and sales.

## Optional Lightman's Currency

The pinned candidate is **Lightman's Currency 1.21-2.3.0.6**, published for
Minecraft 1.21.1 / NeoForge. Its separate development lock is
`addon/currency-test.lock.json`; no active pack dependency was added. The JAR is
external and byte-verified, and is never bundled in the first-party addon.

The connection uses the actual personal **bank** account. Physical coins must be
deposited through the mod's ATM before they fund an addon Credits purchase. The
adapter does not scan wallets or inventory, impersonate NPCs as players, create a
second spendable player balance, or call an administrative free-money command.
NPC and business payment ownership stays with the existing economy controllers.

One raw base unit in the pinned `main` chain is one Credit. The isolated display
template shows a numeric Credits value. It retains the published denomination
ratios and validates the exact item identities and values before allowing payment.
An edited chain fails closed. The shared integer safety ceiling is 10^15, but the
pinned coin representation can express only 214,748,364,799,999 base units exactly;
the adapter rejects unrepresentable amounts and resulting balances unchanged.

LC insertion/extraction APIs can return a partial result. The adapter simulates
the full operation, checks the exact resulting amount, and restores an in-memory
native account checkpoint when an operation is short or rejected. Normal native
account mutations still mark LC's own data dirty. A failed rollback is an error,
never a successful receipt.

The fixture controls minting/melting, configured coin drops, starting rewards and
interest to prevent a second uncontrolled ordinary-income rule. It uses the
version's real `.txt` config syntax. Custom datapacks or further currency addons
would require their own supply audit. Details, metadata, source references and
the control inventory are in
[`PHASE419_CURRENCY_COMPATIBILITY.md`](PHASE419_CURRENCY_COMPATIBILITY.md).

## Backend selection and persistence

The isolated addon registers a server config, `huntersgates-currency-server.toml`:

```toml
[worldCurrency]
backend = "builtin"
```

The optional value is `"lightmanscurrency"`. Select it **before the first use in a
new disposable development world**. The world saves that choice and never changes
it automatically when a mod is installed or removed. A config/backend mismatch,
unreadable ledger, missing selected mod, wrong mod version, or incompatible coin
chain pauses payments while preserving saved data. There is no fallback grant.

The built-in account is keyed by UUID in overworld data, so recreating a player
entity, changing dimension or reconnecting does not create another balance.
SavedData decoding validates schema, types, amount ranges, owners and duplicate
records. Invalid or future data is retained read-only rather than replaced with
a fresh account. Lightman mode persists the backend identity and any pending
native payout receipts, not a duplicate numeric bank balance.

## Failure handling and existing saves

This branch supports fresh isolated test worlds. **It does not perform a migration
of a live world's historically mixed Gold balance.** There is no reliable history
from which to infer how much old player Gold came from public work versus private
System rewards. Food player balances are projections and are never a migration
source. Existing NPC/business/guild values stay with their current owners.

New paid gate permits carry an explicit Credits marker. An unmarked legacy
pending permit refund is retained rather than guessed into Credits. Other old
unmarked public escrow and liabilities require an explicit inventory and unit
policy before a live-world migration; this work does not authorize or claim that
migration. Do not use an old live save as an activation test.

Native disbanding and signing-bonus paths now check whether the Credits account
can receive the complete payment before consuming the treasury or offer. A bounded
receipt retains a payout if the backend unexpectedly rejects the final insertion.
Investigation refunds settle only after a successful credit. Food player
transactions invoke external debit/credit only after their stock, price and work
checks; a rejected payment preserves the transaction's goods and cash.

These are server-thread transactions and normal saved-world persistence checks.
Separate Minecraft SavedData files, player inventory and an external mod's bank
file do not provide one atomic filesystem transaction. Abrupt process/power-loss
recovery across those owners is not claimed by this adapter. Integration must
retain that distinction and review a live migration/recovery policy separately.

## Reproducing the isolated profiles

All addon compilation reads the exact external LC API JAR as `compileOnly`.
Runtime loading and config staging occur only with `currencyRuntime=true`.

```bash
python tools/fetch_addon_dependencies.py --full-pack
python tools/prepare_food_test.py
python tools/prepare_currency_test.py
cd addon

# Built-in Credits; the Lightman runtime is absent.
./gradlew --no-daemon -PfullPackRuntime=true build
./gradlew --no-daemon -PfullPackRuntime=true runGameTestServer

# Real optional bank plus all food mods in a disposable focused world.
./gradlew --no-daemon -PfullPackRuntime=true -PfoodRuntime=true \
  -PcurrencyRuntime=true -PcurrencyTestsOnly=true runGameTestServer

# The same public bank and food purchase without Hunter Society.
./gradlew --no-daemon -PfullPackRuntime=true -PfoodRuntime=true \
  -PcurrencyRuntime=true -PcurrencyTestsOnly=true -PwithoutSociety=true runGameTestServer

# Actual rendered purchase, save, disconnect and rejoin; use Xvfb if headless.
./gradlew --no-daemon -PfullPackRuntime=true -PfoodRuntime=true \
  -PcurrencyRuntime=true runFoodClientSmoke
```

The preparer writes only ignored `addon/.currency-test-libs`: the verified JAR,
metadata report and isolated config templates. It never installs into a launcher,
managed pack, user world or active overrides. The Gradle opt-in profile copies
those templates only into its disposable test directories. Use independent fresh
directories when comparing backend choices; changing a world config is not a
currency migration.

## Required acceptance evidence

Pure tests cover checked accounting, corrupt/future persistence, immutable backend
selection and exact external transaction rollback. Native fixtures exercise
ordinary spending, two-wallet separation, no-Society shopping, preserved claims,
the published Lightman bank API, and native/private payment boundaries. Strict
verifiers discover the current annotated tests, reject missing/duplicate/skipped
or failed cases, and bind records to the source and dependency lock.

The rendered food fixture identifies the actual backend and installed mod version,
records both balances, buys one real item through the UI, and checks the same
Credits and private Gold after a real disconnect/rejoin. Original screenshot
hashes and all scheduled checks remain mandatory. The existing baseline and
city/private-System suites remain separate gates. A passing compile is not a
native compatibility result; current observed outcomes are on the exact commit's
checks in PR #192.
