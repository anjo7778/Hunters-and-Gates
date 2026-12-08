# Explicit finite-food supplier enrollment

The local pilot previously had a trusted enrollment method but no production
caller. An owner can now inspect and enroll an existing registered retail
facility using its original CityLife property and Food supplier. This is an
increment on draft PR #301, with the pilot still disabled by default.

## Owner commands

```text
/cityfoodsupply inspect "f/0/0/shop/0" "district:warehouse"
/cityfoodsupply enroll "f/0/0/shop/0" "district:warehouse"
```

The identifiers above are illustrative. Tab completion lists the world's
existing retail properties and warehouse/agricultural businesses. Completion
does not promise that a candidate is commissioned or nearby. Both identifiers
are quoted because native IDs contain slashes or colons. The integrated-world
owner or a dedicated permission-4 operator may use these commands, including
the dedicated console. The operations recheck permission in the service.

`inspect` reports the exact dock and retail doorway, current binding, pilot
mode, food-controller mode and physical endpoint readiness. It does not create
an owner, alter a binding, request chunks, move a doorway or reserve cargo.
Inspection of a valid mapping is possible while the pilot is off.

Fresh `enroll` requires the explicitly enabled JVM development pilot
(`-Dhuntersgates.cityFoodLocalPilot=true`), the enabled world food controller,
and both original endpoints currently ready. The existing infrastructure
fingerprint, facility/property kind, country, city, source premises, native
counter, dimension and unique commissioned source site must match. Only
`SHOP`, `SUPERMARKET` and `RESTAURANT` destinations qualify. The distance remains
more than three and at most 24 blocks. A locked, listed, rented or repair-held
shop cannot freshly enroll.

The operation reads the actual existing Food and Society primary checkpoints
through their unique native storage-cache identities before binding. It writes
only the original Society owner, waits for native IO, forces the existing
primary and independently verifies the exact complete CityLife encoding.
Missing, malformed, foreign or recovery-only primary evidence cannot authorize
a fresh binding. No alternate wallet, receipt owner or enrollment file is added.

Enrollment retains stock, cash, wages and prior history. It permanently replaces
abstract food replenishment with finite delivery for that shop. There is no
unbind or supplier-switch command. The scheduler still requires demand, stock,
funding, an available paid native driver and physical navigation before it can
deliver. Enrollment alone creates no shipment and does not prove a traversable
path between ready endpoints.

The same binding may retry its original owner save when food is disabled or an
endpoint is closed. If its save is unverified, the live owner remains dirty and
finite-only; the command reports failure and requests the same retry. It never
restores abstract generation or substitutes a new supplier to hide a save
failure. A later explicit migration would be separate implementation work.

## Verification scope

The native command scenario reuses the established declared warehouse/SHOP
fixture while retaining its original owner, file and scene cleanup. It starts
without a supplier binding and exercises the actual registered commands. It
checks read-only inspection, denied permission, an unmapped supplier, missing
original primary, blocked doorway and pilot-off refusal. With the pilot enabled
it checks native primary readback, exact repeated enrollment during an outage,
supplier-switch refusal, unchanged food stock and money, and no command-created
shipment. Ordinary registered events then perform two deliveries, two payments
and both physical returns under the existing automatic-cycle assertions.

The existing automatic-cycle and restart fixtures keep their original default
setup. A separate CI matrix runs the new command scenario with the pilot off
and on, requires exactly the named passing native case, checks the exact source
and observed mode, and uploads its original XML and log. Local execution
results and their source hashes are recorded in
[enrollment-validation.json](enrollment-validation.json).

## Executed local results

| Check | Result |
| --- | --- |
| Production and native test compilation | Passed |
| Focused CityLife, Food and native-parking owner unit cases | 110 passed |
| Actual owner commands, pilot off | 1 passed; fresh enrollment refused without changing the live city or its primary |
| Actual owner commands, pilot on | 1 passed; native primary readback, two automatic deliveries and both physical returns |
| Native food profile, Society absent, pilot requested | 47 passed |
| Workflow YAML and whitespace checks | Passed |

All three native processes exited zero, with no failed, errored or skipped
cases. The two enrollment runs and the compatibility run retained the same
3,748 recorded source inputs. The unit execution used the same production
sources; subsequent fixture-only changes corrected its native owner setup and
added command refusal/conservation assertions. The original
[pilot-off XML](enrollment-pilot-off-native.xml),
[pilot-on XML](enrollment-pilot-on-native.xml), and
[Society-absent XML](enrollment-society-absent-native.xml) are retained unmodified.

The [command-enrolled cycle report](enrollment-automatic-cycle.json) records
source/shop bread 16/16 → 0/32, two eight-loaf deliveries at 32 Credits each, and
total money 1,001,100 unchanged. Both returns used the original courier. The
ordinary 200-tick scheduler cadence remained intact. The scenario took 2,049
world ticks, retained 83.304 blocks of observed movement, and verified original
owner/file/scene cleanup before reporting success. Checkpoint ticks are first
observations, not filesystem write timestamps.

These are Windows local component results and retain `source_sha: local`.
The test uses real fixture players and the GameTest server's native temporary
owner-profile setter only within one synchronous command phase, restoring the
original profile before yielding. It also verifies that a visitor with level-4
permission and the non-dedicated console are refused. This is not a positive
dedicated-console execution test.

Two failed attempts remain in the validation record. The first compile found a
fixture JSON snapshot assigned to the wrong variable type. The first native
attempt incorrectly treated GameTestServer as dedicated; its console was
correctly denied. The corrected test exercises the actual owner path without
relaxing production authorization. Local Gradle outputs were relocated to a
disposable E: directory after Java could not create the project cache under
Documents; the exact initialization script and commands are recorded.

The new committed-source CI jobs are separate from these local results.

This scenario is a declared local fixture. It does not establish natural city
placement, a normally constructed full food district, replacement CityWorld
storefront admission, regional freight, or complete release acceptance.
Replacement CityWorld continues to commission parking only; this command
cannot convert lot metadata into a shop. The separate implementation and
placement constraints in [generated supply scope](generated-supply-scope.md)
remain open.
