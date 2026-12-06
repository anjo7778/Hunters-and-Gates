# Conditional public-flight between-tick observation

The four-file source proposal is frozen, read back and statically checked. It adds a flight-scoped returned-tick sampler to the existing observer, a pure step-label bridge, one default-false JVM property forward, and a contained timeout copy of existing retained rows. It does not change gameplay or native timing.

Source map: 288746e8d40c65d7fd0faabb79566dc1616f12c6. Full sequential derivation: fdb1e76cb7729f9bc891d1fae29e93648ffdddf2. Unified patch: 26989efa829eb65db28b9447525cd795976673b1. The author checker passes 962 source/identity gates, including all 25 indexed spans and 15 hunks in both directions. Java compilation and runtime application remain untested.

The phase opens and closes on the accepted step-entry labels for the existing public passenger flight. Original active sampling predicates remain. Active and gap samples share 64 requests and the same first-four/latest-twelve retention; coverage can be exhausted or evicted. The 1-second cadence, 2-second minimum age, 8-second second-sample spacing, two requests per interval, 64 frames, 192 characters per frame and 4,096 total frame characters remain unchanged.

A retained stack must carry a current exact-thread token. Confirmed between-tick records require runServer and no tickServer or RETURN observer frame. Unproven or depth-limited records remain labeled. A stack is an instant observation, not proof of a whole pause's cause.

Client reports still carry runtime_cost at their own completed-publication time. On timeout, the separately named modern_slow_tick_terminal_observation stops only the observer and copies its bounded existing rows. Its copied_at is report assembly, not a fresh stack, completed file write or atomic native sample. The earlier runtime_cost is preserved. Backup termination and atomic report writing remain exact.

The conservative complete-component width model includes both possible serialized appearances (1,013,085 bytes), not the rest of the report. It creates no new byte cap or guarantee of full report retention. All source-level corrections, including the explicit java.util.Map qualification and shared-budget scope wording, are recorded in the review.

Ready and selected remain false in the preparation contract. Independent peers, root source selection and concrete composition gates remain required. No original endpoint, native run, ref or launch was invoked.

## Completed source peers

Both independent source peers are CLEAR and their exact mapped bodies were freshly fetched and rehashed: Native thread/token/classification review 48ac553069ad0eddc43641bcc9e68ee5ff2f934a; Client World/build/timeout/output review 9365f138d85259c51df1229c9fcdf07df52ee210. Final source contract 0c9652f5a15469269cba98b371d1f3c5cd9b40e4 remains ready=false and selected=false. Root alone owns concrete source composition and any later operational selection. All four source bodies and the author checker/proof are unchanged.
