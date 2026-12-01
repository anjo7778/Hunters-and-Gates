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

## Promotion of verified provider features

The full earlier unified source at f42318a5 passed the shader-free,
Iris-off, Complementary and Photon round-trip, and isolated Veil workflows
(run 46661192888). The provider branch descended directly from that source:

| Source | Native evidence | Scope |
| --- | --- | --- |
| cbfa006b | 46662834413 | Native advanced equipment rarity tooltip; exact gate-provider ABI audit |
| 8dac0f5a | 46664810681 | Actual optional native entry screen and disclosed-rank badge; 366 checks |
| 9488524b | 46666452992 | First actual native portal callback; 382 checks |
| 4c5a2836 | 46670959904 | Actual animated native portal geometry and texture-matched rim; 382 checks, 57 screenshots |

The last verified provider source is now promoted into the unified branch.
It includes only the already-passed native RedGateEntity renderer pair,
not the unverified ordinary/datapack expansion. The standalone fit unit
test's Minecraft Vec3 dependency was corrected by reusing the existing
pure geometry Point type; native coordinate conversion remains at the
client adapter boundary. The measured fit scale 1.06, tint, geometry
limits and quality budgets are retained. Run all five separate rendering
environments again on this combined revision before accepting it.
The new 1.22 rim/variant/occlusion candidate stays on visual-providers.
This source does not install a pack or publish a release. No main gameplay
files or player profile settings are changed by the promotion.

## Expanded provider promotion and shader-pass correction

The expanded ordinary/datapack/RedGate provider source 06d69874 passed
414 native checks and 61 screenshots in 46683005654. The previous
promotion of the smaller native gate rim passed the ordinary baseline,
Iris-off and native Veil on run 46683210652; Complementary timed out at
the native gate callback. The newest unified candidate takes the exact
verified expanded provider tree, retains the other verified systems and
removes its dependence on AFTER_SKY for native callback collection.
The optional public Iris shadow-pass API is used to reject shadow
rendering; active shader pipeline evidence is required at each native
portal frame. No test color/visibility/geometry checks are removed.
The entire combined matrix is rerun, not presumed passed. Photon and
Complementary portal compatibility on this combined revision remain
pending until the native receipts pass. Main and the managed lock remain
untouched.

## Shader fixture occlusion isolation

The combined run 46685620306 at c345b9d5 passed unit/contract, native
shader-free, Iris-off and isolated Veil checks but failed both active
shader jobs at the native Red Gate Low receipt. The downloaded
Complementary failure receipt records one visible-world callback accepted,
one shadow callback rejected, one entity stage and one occlusion rejection
with collection complete. This demonstrates that the renderer is called;
the active-shader gallery's concrete backdrop at z=7 obstructs the native
portal fixture at z=14.5. The test now temporarily removes the near wall,
requires the synchronized native gate's actual line of sight before
checking the Low receipt, and restores the backdrop after the three
native portal variants so later gallery captures retain their environment.
The deliberate invisible, opaque-wall, restored-visibility and removal
checks are unchanged. Production render/visibility code is unchanged.
The complete new combined CI run is required before claiming active-shader
portal compatibility or publishing the integrated candidate.
