# Generated CityWorld storefront registration

This increment admits an existing, generated CityWorld `StoreBuildingLot` into the original Citylife property and business services. It is an explicit owner operation, independent of food supplier enrollment. The food pilot remains disabled by default.

## Owner commands

```text
/nativestorefront inspect <chunk_x> <chunk_z>
/nativestorefront register <chunk_x> <chunk_z>
```

Both commands require the integrated world owner or a dedicated permission-4 operator. Registration requires Society and the admitted CityWorld provider in the Overworld. Coordinates are chunk coordinates. Inspection observes loaded, complete chunks only; it never plans or loads a lot. An unavailable result can mean missing loaded neighbors, an unsupported entrance, or incomplete physical access. Register only after inspecting the intended loaded shop.

Admission requires typed native shop metadata, a hand-openable two-block ground-floor door, its solid facade and roofed interior, standing space inside and outside, and a bounded pedestrian connector into an adjacent native road lot. A search examines at most 2,048 potential door cells and 16 searches of at most 256 columns; the saved connector is at most 33 columns. Standing surfaces allow native single-layer floors over basements and steps of at most one block. Road surfaces must also match the original provider material policy. Mall slices, arbitrary houses and schematic lots are excluded. Many generated shops can fail these conservative checks; finding shop metadata alone does not grant readiness.

The saved service point is immediately outside the observed door. The facility claims its chunk's ground floor only, without claiming upper floors or basements. The original CityWorld source defines each `StoreBuildingLot` chunk as a separate shop even when buildings connect. Its native trade and scale remain in the receipt and address.

Registration currently uses the existing Citylife `SHOP` catalogue, including its ordinary food stock, prices and abstract restocking until explicitly enrolled with a finite supplier. Native trade metadata does **not** yet select a trade-specific Citylife catalogue. Native containers, their contents and native shopkeepers remain independent. A weaponsmith registered here therefore still uses the generic Citylife shop catalogue; the native weaponsmith's trades are not imported.

## Ownership and saves

The stable `native-storefront/<sha256>` identity derives from the bound provider and original lot identity. Changing the doorway, facade or classification cannot create a second business for that lot. Repeating the command verifies the same receipt and reuses its property, stock, cash and existing finite-supplier binding.

`huntersgates_native_storefronts.dat` contains a bounded append-only list of physical receipts and commissioners. It contains no economic accounts or stock. The original Society-owned Citylife state remains the sole economic owner. A prepared receipt is written and read back before creating a business; the original Citylife owner is then saved and read back before the receipt becomes committed. Startup reconciles prepared authorized entries idempotently. A committed receipt with missing or inconsistent economic ownership is held for recovery rather than rebuilding a business. Unknown or malformed saved records are preserved and unavailable.

An existing native parking infrastructure primary, its fingerprint and original parking endpoints stay frozen. A read-only catalogue view adds the committed shops, with each extra endpoint bound by the separate storefront receipt manifest. A world without infrastructure can instead create a schema-4 empty storefront root. This does not invent parking or seed capital until the first original Citylife property is registered. The frozen-root policy does not support adding parking later to that storefront-only root; parking expansion remains separate work.

Readiness rechecks the published original property/business and the exact saved doorway, facade and pedestrian columns. Opening a door does not alter its identity. Physical damage holds operation while retaining ownership. Restoring the exact physical state can restore readiness; the command does not move a damaged shop to an alternative entrance. It does not construct, repair or replace generated blocks.

## Qualification boundary

Executed Windows local checks are retained in the
[validation record](native-storefront-validation.json). These retain
`source_sha: local` and their original input hashes; committed-source CI is a
separate gate.

The final optional-Society check found that FML reflected a private persistence
lambda's optional native type on the automatic subscriber. The final source
moves lifecycle hooks into an isolated nested subscriber. The generated-world
reports retain the preceding source/class hashes and their original bytes;
the final JVM and Society-absent cases cover this lifecycle isolation. The new
CI matrix is responsible for exact combined committed-source fresh/reopen
qualification, rather than relabeling those earlier local processes.

| Check | Result |
| --- | --- |
| Infrastructure, Citylife and food JVM tests | 129 passed, including 11 storefront tests |
| Actual generated shops with original parking | Fresh process and separate-process reopen passed |
| Actual generated shops before any parking | Fresh process and separate-process reopen passed |
| Original NBT/source/class/runtime verification | Both profiles independently verified |
| Society absent, food pilot requested | 47 native GameTests passed |
| New storefront checker controls | 10 passed |

Each generated profile registered two original seed-9 shops. A native survival
player bought one bread: wallet 100 → 96, shop bread 16 → 15, and total Citylife
money 1,000,000 → 1,000,004. Ordinary Citylife simulation can restock an
unenrolled shop before the final save; the reopen assertion compares the exact
original saved state, rather than assuming stock remains at the immediate
post-purchase amount. The complete original fresh, stopped and reopened reports
for both profiles are linked by their hashes in the validation record. Original
owner NBT and generated saves remain retained locally, and CI uploads them for
its own source-qualified runs.

The first physical attempt refused native basement shops because the detector
required two solid floor layers. Inspection of the retained original region
files showed valid single-layer native floors. The final runs use the corrected
support and one-block-step admission with the original road-material policy.
The failed world and logs remain retained; no generated shops were rebuilt to
make the test pass.

The dedicated fixture uses the pinned CityWorld 7.3.1 provider, the unchanged managed pack overrides and a declared stock-generator test preset with shops enabled. Only the disposable test plans and loads its bounded 49-chunk scene. Production commands never do that setup. The test uses actual generated shops, the published original owners and the real owner commands, rather than constructing a test `SHOP` or replacing the infrastructure owner.

The fixture checks read-only inspection, denied permission-2 access, two registered shops, repeated registration, original blocks/container NBT, one-time capital, physical damage and restoration, and a paid purchase through a native survival player's original wallet. It then stops normally and reopens the same world in a separate JVM with identical source, compiled classes and native dependencies. The original saved Citylife state must restore before fixture planning. The reopen checks exact endpoints, physical readiness and idempotent commands.

The [CI workflow](../../../.github/workflows/native-city-storefront.yml) runs
both existing-parking and storefront-only profiles. It retains the original
fresh and reopened owner NBT, reports, source/class/runtime hashes and final
generated scene. The [independent reader](../../../tools/verify_native_storefronts.py)
recomputes the provider, root and storefront manifest identities from those
original saved owners, verifies the original property/business associations
and saved total money, and binds the reports to a distinct later process.
It explicitly decodes the pinned Tellus 0.8.4 coordinate profile, which applies
even to this stock-terrain CityWorld preset. Vanilla BlockPos bit decoding
would misread these original saved doorway coordinates. Ten checker controls
exercise rejection of missing cases, substituted sources/worlds, incomplete
receipts, invalid connectors, reseeded startup state and nonconserved purchases.

To reproduce the two normal processes after fetching the existing pinned
pack and provider dependencies:

```bash
cd addon
./gradlew --no-daemon --max-workers=2 -PfullPackRuntime=true \
  -PcurrencyBackend=builtin -PcityProviderPreview=true -PtransportRuntime=true \
  -PcityPreviewRun=storefront-review :runCityStorefrontNative
./gradlew --no-daemon --max-workers=2 -PfullPackRuntime=true \
  -PcurrencyBackend=builtin -PcityProviderPreview=true -PtransportRuntime=true \
  -PcityPreviewRun=storefront-review :runCityStorefrontNativeReopen
cd ..
python tools/verify_native_storefronts.py \
  --directory addon/build/city-storefront-native-storefront-review \
  --expected-source local
```

For storefront-first admission, use a fresh run label and add
`-PstorefrontOnly=true` to both Gradle invocations and `--storefront-only` to
the reader. A run label never removes a prior world; fresh preparation refuses
an existing scene. CI uses the actual `GITHUB_SHA` instead of `local`.

This is storefront registration and generic retail qualification. It does not demonstrate a generated-shop food delivery, ordinary whole-food-district placement, native trade catalogue adoption, player-wallet restart, crash-cut recovery, injected storefront write failures, rendered client usability, other seeds or a packaged release. Those require their own evidence. Existing local food route limits, permissions and explicit supplier enrollment still apply.
