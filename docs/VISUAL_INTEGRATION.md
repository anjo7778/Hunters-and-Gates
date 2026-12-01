# Unified visual integration candidate

The initial combined shader-free candidate passed 350 native checks and 53
screenshots (46659305951, 95eea7ea). The separately verified renderer and
lighting branches now also passed:

| Exact source | Evidence | Verified scope |
| --- | --- | --- |
| be6e10df | 46657639613 | Iris-off, Complementary original settings, Photon SH Skylight-off |
| 44cad635 | 46659613424 | Both native shader off/on round trips, 375 checks and 57 screenshots each; saved hunter state unchanged |
| 273498d6 | 46659844479 | Veil-only, 94 native checks, surface illumination, crowded budgets, clipped beam, validated Shortcut, moving bone, black non-emission, natural cleanup |
| 9dbeb677 | 46657294565 | All nine optional ZIPs, native reload/restoration and verified release preparation |
| 361affb5 | 46595029668 | HD eye normalized anchor compilation and unit tests |
| Studio 8ca3aadc | 46595054520 | 209 regression tests, Windows UI and frozen executable health checks |

The unified candidate retains the verified source blobs for the updated
shader environment, gate pulse, Veil runtime and probes, HD eye and
schema-3 delivery. The shared client runner joins the previously separate
test routes: ordinary and shader clients first test missing-Veil safe
refusal and saved local eye placement; the opt-in Veil fixture takes its
own early route and emits its distinct native-light receipt. Every
configuration runs against the same source SHA in the integration workflow.
No test-only renderer dependency is added to normal runtime or the
managed pack lock.

The unified verification runs ordinary baseline, Iris-off, Complementary
and Photon off/on, and isolated Veil. Publication and main integration
are separate. Actual game-provider bindings, custom HD mesh alignment,
combined Veil+Iris, and physical GPU performance are not established by
these tests. The software-OpenGL Photon profile disables SH Skylight;
that is not a change to the user's shader options.

No public release, pack activation or main gameplay branch change is
triggered by this branch. The new combined build must pass its own checks
before a full integrated source receipt is claimed.
