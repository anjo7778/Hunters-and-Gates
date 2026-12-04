# Native weapon payment and daily income component

This opt-in fixture executes the complete pinned Hunter Society daily market
handler between a funded worn-katana purchase and collection of the original
seller payment. It preserves the original native income, purchases, item,
payment identity, save codec and claim path. It checks exact money conservation
at both transaction boundaries and rejects payment replay.

The fixture is outside the ordinary GameTest source set. Run it alone in a
fresh disposable game process, preserving any earlier test-world evidence
before preparing that process. The native daily handler affects every native
profile in that process; this component must not run alongside other fixtures.

From `addon`, after preparing the pinned dependencies:

```sh
./gradlew --no-daemon \
  --init-script ../tools/fixtures/native_weapon_income/diagnostic.init.gradle \
  -PfullPackRuntime=true \
  '-PgameTestFilter=^paidwornhighkatanaescrowsurvivesactualnativedailyincome$' \
  :runGameTestServer
```

The init script rejects an absent or different test filter. The native XML and
`HG_NATIVE_WEAPON_INCOME_DAILY` / `HG_NATIVE_WEAPON_INCOME_RECEIPT` observations
are the evidence. A passing component does not establish an autonomous clock
crossing, a cause for an earlier unobserved failure, native melee acceptance,
or completion of the full Phase 7 matrix. The ordinary paid-weapon matrix and
all combined acceptance gates remain required.
