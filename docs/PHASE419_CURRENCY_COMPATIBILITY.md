# Phase 4.19: optional Lightman's Currency backend

This adapter is now part of the combined Phase 4 / food candidate. Production
configuration defaults to `preserve`: unmarked existing worlds keep native Gold,
and marked worlds keep their saved authority. New native world creation offers
Credits by default, selecting the actual bank when installed and built-in Credits
otherwise. Classic Gold remains selectable. Installing the mod alone never
switches an existing world. The inactive alpha.4 delivery candidate includes the
reviewed artifact; active delivery requires its own exact-source release and
installed-pack gates. See [the integration record](PHASE419_PHASE4_INTEGRATION.md).

## Exact supported release

The lock is `addon/currency-test.lock.json`. The original publisher artifact was
downloaded and its size and publisher SHA-512 verified; SHA-256 was independently
computed. Its native NeoForge metadata and published bytecode signatures were
inspected. Metadata verification is separate from the combined gameplay gates.

| Field | Pin |
| --- | --- |
| Minecraft | 1.21.1 |
| NeoForge fixture | 21.1.259 |
| Java | 21 |
| Mod ID | `lightmanscurrency` |
| Published version | `1.21-2.3.0.6` |
| Modrinth project / version | `wvMc8AJt` / `XMHRtEIk` |
| Filename | `lightmanscurrency-1.21-2.3.0.6.jar` |
| Bytes | 8,073,221 |
| SHA-256 | `eab499cef7a837020e16ce61493ff07d15fd5b43e54e18a77bfa6c4ffcea05f4` |
| Required native dependencies | Minecraft `[1.21.1,1.21.2)`, NeoForge `[21.1.197,)` |
| Additional required mod JARs | None in this release's native metadata |
| Optional integrations | Curios, Patchouli; neither is required by this adapter |
| License | Apache License 2.0, as declared by the publisher and native artifact |
| Inspected upstream source | `4d9579a572d2238004f6be621b68845e730c3c11` on `LC-1.21.1` |

Primary sources: [published version](https://modrinth.com/mod/lightmans-currency/version/XMHRtEIk),
[published artifact](https://cdn.modrinth.com/data/wvMc8AJt/versions/XMHRtEIk/lightmanscurrency-1.21-2.3.0.6.jar),
and [pinned upstream tree](https://github.com/Lightman314/LightmansCurrency/tree/4d9579a572d2238004f6be621b68845e730c3c11).
Upstream `main` targets a different development line and is not the API pin.

## Player money ownership

`WorldCredits` selects one player authority. For `lightmanscurrency`,
`currency.compat.LightmanCredits` resolves the player's actual
`PlayerBankReference.of(player.getUUID()).get()` account. It never scans an
inventory or wallet to create a balance, and it never maintains a second
spendable player balance. Changes made through native Lightman's banking are
visible on the next Credits balance query.

The integration is **personal bank only**. Players deposit physical coins or
wallet contents through native Lightman's banking/ATM controls before purchasing
through Hunters & Gates services. Holding a coin in an inventory does not add its
value to the bank. Native Lightman's cash transactions remain under that mod's
own rules. Resolving a missing personal account can create an **empty account
record** in Lightman's save data; it does not give starting funds.

The world uses `Credits` as its public unit. Private System Gold stays in its
existing Solo Leveling state and is neither read for spending nor converted by
the adapter. Changing the configured backend after a world has selected an
authority pauses Credits operations until the original selection is restored.
Missing or unsupported Lightman's Currency similarly fails closed. There is no
automatic fallback to a fresh built-in balance.

Native source references:
[personal bank reference](https://github.com/Lightman314/LightmansCurrency/blob/4d9579a572d2238004f6be621b68845e730c3c11/src/main/java/io/github/lightman314/lightmanscurrency/api/money/bank/reference/builtin/PlayerBankReference.java),
[native bank save cache](https://github.com/Lightman314/LightmansCurrency/blob/4d9579a572d2238004f6be621b68845e730c3c11/src/main/java/io/github/lightman314/lightmanscurrency/common/data/types/BankDataCache.java),
and [official bank/ATM guide](https://github.com/Lightman314/LightmansCurrency/wiki/Bank-Accounts-%26-ATM).

## Exact payment contract

The public optional adapter exposes `available`, `balance`, `canAdd`, `canSpend`,
`add` and `spend`, all taking the actual `ServerPlayer`. Money operations require
the owning server thread and the exact pinned mod version. Negative amounts and
amounts above the common Credits cap are rejected; zero succeeds only when the
selected bank service is available.

The native APIs have different return conventions:

| Native call | Return meaning | Adapter use |
| --- | --- | --- |
| `IBankAccount.insertMoney(value, simulate)` | Uninserted remainder; empty means full success | Deposit preflight and actual deposit |
| `IBankAccount.extractMoney(value, true)` | Unwithdrawn remainder; empty means full simulated success | Withdrawal preflight |
| `IBankAccount.withdrawMoney(value)` | Actual amount taken; it may be less than requested | Actual withdrawal, checked for exact type and amount |
| `BankAPI.BankDepositFromServer` | Administrative creation of money | Never used |
| `BankAPI.BankWithdrawFromServer` | Administrative destruction of money | Never used |

Before a mutation, the adapter checks the entire price, resulting balance and
native representability. It snapshots the actual bank's complete `MoneyStorage`.
The operation succeeds only if the native return value and observed bank delta
both match. An insertion failure, short withdrawal or exception restores the
storage snapshot and marks the native account dirty. A failure to restore is an
error, not a reported successful payment. Other currencies in that storage are
preserved by the snapshot. Native withdrawal still retains Lightman's ordinary
dirty-state and low-balance notification behavior; the adapter does not fabricate
ATM interaction logs.

`add` is a bank deposit primitive for an already funded service payout. Its caller
must debit the corresponding business, treasury or service claim. This adapter
does not invent a counterparty or infer ownership from a number. Business
accounts continue to use their existing finite economy ledgers and the same
Credits unit; they are not silently converted into Lightman's team banks.
Native API extension points for custom bank references/accounts exist, but a
custom Lightman's NPC account provider is outside this player-bank adapter.

Sources: [bank interface](https://github.com/Lightman314/LightmansCurrency/blob/4d9579a572d2238004f6be621b68845e730c3c11/src/main/java/io/github/lightman314/lightmanscurrency/api/money/bank/IBankAccount.java),
[native account implementation](https://github.com/Lightman314/LightmansCurrency/blob/4d9579a572d2238004f6be621b68845e730c3c11/src/main/java/io/github/lightman314/lightmanscurrency/common/bank/BankAccount.java),
[money storage](https://github.com/Lightman314/LightmansCurrency/blob/4d9579a572d2238004f6be621b68845e730c3c11/src/main/java/io/github/lightman314/lightmanscurrency/api/money/value/MoneyStorage.java),
and [BankAPI](https://github.com/Lightman314/LightmansCurrency/blob/4d9579a572d2238004f6be621b68845e730c3c11/src/main/java/io/github/lightman314/lightmanscurrency/api/money/bank/BankAPI.java).

### Fixed chain and exact native limit

One Credit is one raw base unit in the existing `main` coin chain, whose base coin
is `lightmanscurrency:coin_copper`. The six ordinary denominations are copper,
iron, gold, emerald, diamond and netherite, worth 1, 10, 100, 1,000, 10,000 and
100,000 Credits. Their native piles and blocks remain worth 9 and 36 times the
matching coin. The adapter verifies all 18 actual item identities and values plus
the six core denomination positions. A changed ratio, missing entry, extra entry
in this chain, or event chain cannot silently reinterpret saved Credits.

The common application balance cap is 1,000,000,000,000,000, but this native
release's denomination count uses a Java `int`. `CoinValue.fromNumber` clamps an
individual denomination count rather than reporting overflow. With the fixed
default chain, the largest exactly representable amount is therefore:

`Integer.MAX_VALUE × 100,000 + 99,999 = 214,748,364,799,999 Credits`.

The adapter applies this smaller native limit and independently round-trips both
the requested amount and the resulting balance through `CoinValue.fromNumber`.
An unrepresentable credit fails unchanged. `canAdd` uses this same rule so a
service can keep its treasury or durable payment claim instead of losing value.
No denomination ratios are changed to evade the native limit.

Sources: [native CoinValue conversion](https://github.com/Lightman314/LightmansCurrency/blob/4d9579a572d2238004f6be621b68845e730c3c11/src/main/java/io/github/lightman314/lightmanscurrency/api/money/value/builtin/CoinValue.java)
and [coin chain structure](https://github.com/Lightman314/LightmansCurrency/blob/4d9579a572d2238004f6be621b68845e730c3c11/src/main/java/io/github/lightman314/lightmanscurrency/api/money/coins/data/ChainData.java).

## Disposable fixture configuration

Run `python tools/prepare_currency_test.py` to download/verify the compile fixture,
or add `--offline` to require its existing verified cache. The preparer writes
only `addon/.currency-test-libs`. It rejects symlinked outputs, unexpected JARs,
untrusted URLs, changed bytes, wrong native identity, missing API classes and
unsatisfied native dependency ranges. It emits these **templates inside that
fixture directory**:

| Template | Purpose |
| --- | --- |
| `config/lightmanscurrency-common.txt` | Disable native mint recipes, loot issuance, event gifts and currency villager/bartering integrations |
| `config/lightmanscurrency-server.txt` | Set interest to zero and forced interest off |
| `config/lightmanscurrency/MasterCoinList.json` | Preserve the existing coin values while displaying numeric `Credits` |
| `defaultconfigs/huntersgates-currency-server.toml` | Explicitly select the native bank for the newly created disposable test world |

The fixture preparer writes only its disposable directory. The independent
production templates in `addon/currency-config/` contain the same no-issuance
settings without a forced backend file. The Gradle `currencyRuntime` flag loads
the bank independently of `currencyBackend`, which selects a disposable world's
policy. In particular, the rendered creation gate uses `preserve` so it must
exercise the real UI handoff rather than a forced bank fixture.

Lightman's uses its own `.txt` parser for both common and server files. These are
global `config` files, not NeoForge world `serverconfig` TOML. The parser does not
trim trailing whitespace from the key before `=`, so the templates deliberately
use `canMint=false`, without a space before the equals sign. Hunters & Gates'
separate backend file is ordinary NeoForge TOML.

| LC section | Exact disabled keys |
| --- | --- |
| `[crafting.coin_mint]` | `canCraftCoinMint`, `canMint`, `canMelt` |
| `[loot.entities]` | `enabled`, `allowSpawnedDrops`, `allowFakePlayerDrops` |
| `[loot.chests]` | `enabled` |
| `[events]` | `chocolate`, `startingRewards`, `lootReplacements` |
| `[villagers]` | `piglinsBarterCoins`, `addCustomWanderingTrades`, `addBanker`, `addCashier` |
| `[villagers.modification]` | `changeVanillaTrades`, `changeModdedTrades`, `changeWanderingTrades` |
| `[compat]` | `impactorModule` |
| `[bank_accounts]` in the server file | `interest=0.0`, `forceInterest=false` |

The native test reads the actual loaded options and actual formatted coin text,
so a misspelled section, ignored option or unloaded coin configuration cannot
pass on the strength of the template text alone. No new-player bank grant is
configured. Salaries require a funded account under normal native rules.
Administrative commands, explicitly created creative traders/salaries, and
additional datapacks that introduce money recipes remain administrative issuance
paths; this fixture does not create or enable them. The built-in mint switches
are not a general ban on arbitrary recipes from future datapacks.

Sources: [pinned LCConfig definitions](https://github.com/Lightman314/LightmansCurrency/blob/4d9579a572d2238004f6be621b68845e730c3c11/src/main/java/io/github/lightman314/lightmanscurrency/LCConfig.java),
[custom config parser](https://github.com/Lightman314/LightmansCurrency/blob/4d9579a572d2238004f6be621b68845e730c3c11/src/main/java/io/github/lightman314/lightmanscurrency/api/config/ConfigFile.java),
[master coin configuration guide](https://github.com/Lightman314/LightmansCurrency/wiki/Master-Coin-List-Config),
and [administrator features](https://github.com/Lightman314/LightmansCurrency/wiki/Administrator-Features).

## Verification and evidence boundaries

Five pure Java regression tests cover whole-price checks, simulated operations,
partial native insertion/withdrawal rollback, an exception after mutation,
overflow/representation rejection and zero/invalid-amount behavior. The Python
fixture and evidence suites have 25 tests, including negative cases for path
escape, altered artifact identity, absent backends, stale source attribution,
missing or duplicate native cases, skipped/failed tests, a shadow balance,
unconserved receipts and changed private System Gold.

`CreditsLightmanGameTests` adds four actual native cases:

1. The runtime flag must match actual mod presence. The LC profile must have the
   exact artifact, configured and persisted native backend, native configuration
   controls and numeric Credits display. A finite test treasury funds an actual
   personal bank; spending 37 of 100 Credits leaves 63 in that bank and raises the
   counterparty from 100 to 137. Their total stays 200 and System Gold stays at
   its independent sentinel. The built-in player account map must remain empty.
2. Physical inventory coins are not spendable bank balance. Direct changes to
   the native bank are immediately reflected; failed and simulated payments do
   not debit it, and bank purchases leave the physical coin in place.
3. Negative, unaffordable, application-overflow and native-unrepresentable
   amounts fail unchanged, while valid exact payments at the native boundary
   continue to work.
4. Native insertion simulation is read-only; actual insertions and withdrawals
   trigger dirty callbacks. The actual native account NBT format round-trips its
   balance and account data.

The LC profile writes `currency-runtime.json` with actual loaded JAR SHA-256,
source commit, backend, bank authority, unit, config checks, bank/counterparty
deltas, and separate System Gold values. The absent-mod profile can pass its safe
absence assertions but cannot emit or satisfy an LC compatibility claim.

Verify an actual run using:

```sh
python tools/verify_currency_results.py --root . \
  --xml addon/build/gametest-currency-world/gametest-results.xml \
  --runtime addon/build/gametest-currency-world/currency-runtime.json \
  --source-sha "$GITHUB_SHA" \
  --output test-results/currency/PROFILE.json
```

The verifier discovers every current annotated `Credits*GameTests` method from
source for the requested profile and requires one successful native testcase for
each. `--phase4` additionally requires all five actual city/transport payment
methods and observed native dependency presence. `--legacy` verifies the full
legacy report plus its preserved fractional wallet and independent bank witness. It rejects any
failure, error, skip or disabled case in the report and binds the witness to the
requested source commit and the exact locked artifact. Coverage grows when a new
annotated currency regression is added; no fixed historical test count can hide
that new requirement.

At initial authoring, artifact verification and the 25 Python tests were run
locally. Main/client/native compilation, Java tests, combined LC/Society profiles
and rendered client save/rejoin evidence are separate CI outputs; their actual
reports determine whether those gates passed. The native account NBT test alone
does not claim a full process restart or human acceptance of the client UI.

## Combined integration additions

The separate `LegacyCurrencyGameTests` fixture loads the real pinned bank while
retaining the original wallet: native Gold 1000.25 becomes 963.25 then 974.25,
while the independent bank remains 50. The saved authority must stay LEGACY and
the built-in account map must remain empty.

`CreditsPhase4GameTests` exercises finite grocery stock and physical items, deeds
and hotel leases, paid transport with an offline cancellation and native
save/reload refund, vehicle purchase/rental and recipient rejection, refund
revision exhaustion, and charter preflight exhaustion. Tests present in source
are not passing evidence until the corresponding combined run completes.

The rendered gate requires a genuinely fresh target directory, both native Money
selector clicks, the saved authority installed before any commissioning or grant,
zero initial public balance/accounts/claims, and unchanged authority after rejoin.
It binds the creation sources, world owner, configured `preserve` policy, observed
backend, private Gold sentinel and original seven screenshots. The original
Phase 4 native and rendered suites remain independent required gates.
