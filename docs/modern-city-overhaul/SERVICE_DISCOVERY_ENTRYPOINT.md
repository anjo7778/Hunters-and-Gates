# Entering the existing city service directory

`/huntercity services`, also offered by **Find local services** in `/huntercity status`, opens the existing **Directory** page when the player is at an eligible physical city terminal. **Properties** retains its property-management meaning; ordinary unlisted shops and hospitals no longer depend on that filtered list for discovery.

The entrypoint uses the active plan for the player's current world, its existing completion ledger and an already-bound, identity-matching property registration. Opening requires the actual loaded exterior lectern within the original terminal range, or the exact authored interior lectern under the existing interior permission rules. A private deed does not close its public-facing exterior terminal. Missing blocks, locked interior access, incomplete construction and stale saved identities do not grant admission.

Away from an eligible terminal, the command reports at most three nearest recorded public terminal addresses and coordinates. These are saved locations with straight-line distance: current counter and service availability is explicitly unverified. The lookup reads the already-cached native save owner through the existing storage accessor; a missing owner or extension is unavailable. It does not request or generate chunks, load or create a save owner, initialize extension service state, bind city records, register facilities, seed capital, quote a route or open a remote purchase screen. Players reach a terminal to use the original directory filters and road directions; the original service owners still validate and settle every purchase or treatment.

No persistent schema, new catalog, clock, currency or route owner is added. `CityTerminalPortal`, `CityServiceDirectory`, `CityNavigationService`, terminal networking and transaction implementations retain authority.

## Acceptance scope

`NativeSocietyCityServiceDiscoveryGameTests` adds three component regressions using the real registered command, native players and outgoing directory packets: entry at unlisted shop/hospital counters; bounded fallback from unloaded saved terminal locations; and physical, private-interior, registration, completion and missing-state denial boundaries. Fixture construction, saved completion records and player positioning are explicit test setup, not proof of native generation, an ordinary AI journey or a rendered client visit.

The new native tests and full addon compilation still require a native CI run at the final source identity. Local Java syntax checks and the existing isolated directory unit tests cannot establish that acceptance.

## Native fixture preparation correction

The first native CI attempts at source `8e725c198062ed7e8ba4561def5ee70b70018436` stopped during test lectern placement: normal neighbor updates requested an unprepared chunk after the fixture had enabled local city access. The hospital's north-facing terminal crosses an X chunk boundary relative to its entrance, so the shared fixture's entrance updates do not prepare that terminal's north neighbor. This geometry explains the preparation gap; the retained stacks identify lectern placement, without recording which loop iteration failed.

The two tests that edit physical counters now exercise the exact counter cells' air/lectern/air transitions, with normal update flags, before enabling that access flag. The test setup rejects existing block entities, captures original block states and restores them after the previous activation state is restored, including cleanup after partial preparation failure. The unloaded-coordinate case, all original assertions and each 100-tick limit remain unchanged. Production discovery, generation guards and mandatory coverage are unchanged. This is a component-fixture correction; Java syntax and inventory controls do not replace a fresh native run of the corrected source.
