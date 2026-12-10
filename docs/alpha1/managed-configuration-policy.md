# Alpha configuration delivery and deferred managed promotion

The current Alpha candidate uses a fresh, separate manual installation. It does
not update or activate a managed Test Studio instance. The shared installer
remains the exact Minecraft Test Studio 0.5.5 source pinned by
`tools/studio-delivery-source.json` and `native_city_definition.MIRRORS`:
revision `6bb0c14c1042334989d1d7e2de4f4ed07fcc4a55`, tree
`1736a8b5dc2db17dc30b601e405deeafd288718d`. Its original `packlib.py` is
65,066 bytes, Git blob `c255725691633be15a0c4c6ff9f5593058f99c09`, SHA-256
`c763a50d68b1a2dd71f1218f5426f3ef626b86ad2504a14fcf5047866598da43`.
The mirror receipt and verifier are unchanged.

At candidate source `35fe6da9ae51bfe92ca1c3fee2e1bd4c6ed9b007`, workflow
`48636224551` retained two original Python errors:
`test_mirrors_bind_the_reviewed_studio_source_and_every_byte` and
`test_staging_is_outside_source_create_new_and_never_an_active_definition`.
Both correctly rejected the changed `tools/packlib.py` against its unchanged
Studio source receipt. Restoring the pinned source is a subsequent correction;
that failed candidate run is not rewritten as a pass.

## Current candidate paths

| Path | Existing treatment of native configuration |
| --- | --- |
| `alpha1_candidate_delivery.py` | Verifies the exact original candidate and source configuration, then writes only a newly claimed empty manual directory. It never calls managed synchronization, rollback or installed-instance verification. |
| `alpha1_installed_compatibility.py` | Reuses that fresh payload, runs two native JVMs against the same world, then independently parses the native-expanded profile and Waystones settings and retains their actual hashes. |
| `alpha1_natural_client.py` | Its isolated development-client resume compares reviewed typed TOML values, permits native expansion, verifies retained input identities, and makes no changes to the resumed directory. |

These paths do not need a change to Studio's shared managed-file policy.
Their own launch, gameplay, persistence and Windows qualification requirements
remain unchanged. No candidate or observer receipt authorizes activation.

## Preserved experiment and future managed requirement

Native startup does expand the compact Alpha profile and Waystones TOML files.
The original retained outputs from source
`35bcdab272079bbc048684c6d9579a4ca6225b53`, run
`54942f68-f370-41ce-802d-6dd7efb20f78`, have these identities; the independent
source-90093053 installed-reopen receipt records the same outputs:

| File | Original override bytes | Expanded bytes | Expanded SHA-256 |
| --- | ---: | ---: | --- |
| `huntersgates-release.toml` | 114 | 247 | `440e242f41be760663074ed9dae94bc73ec552ad533813dc6e58586bf4af63a3` |
| `waystones-common.toml` | 247 | 6,361 | `c32c2a93a25ef81d5b9f5d1b5fe0c88f2fab821e909ee74b93a24307a0b98181` |

Commit `bae841c6e7519790bc9e6d599fe9dc26a062a6c1` preserves the proposed managed
semantic policy, these original text snapshots and its eleven synthetic
installer regression tests. It remains in the existing continuation branch
and Git history. Its local `packlib.py` change was removed from the Alpha
candidate because it breaks the independently pinned, byte-identical Studio
mirror contract. Updating a checksum under that unchanged upstream claim would
misstate provenance; the verifier was not weakened to permit it.

Before any future managed Alpha update or activation, the shared backend needs
a separately reviewed source revision that supports this expansion, retains
every approved typed policy value and authenticates actual rollback/recovery
before-images. That real upstream revision and all mirrored bytes must then be
bound by a truthful source receipt and their required delivery regressions.
The current shared installer must not be presented as supporting managed Alpha
resynchronization after native expansion. This deferred promotion work changes
no published artifact, active manifest, saved world or Studio instance.
