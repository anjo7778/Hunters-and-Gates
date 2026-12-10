# Municipal utilities: integration reconciliation

## December 9 Windows continuation: current integration metadata

PR #305 is merged at `ee13210d656f82c4aaf4719af3be09ceed06cadc`.
The later required lanes remain open drafts: Regional Economy #322 at
`70161af30b4ebb9625fa8e7a805ed1cf1969750f`, Functional Buildings #326 at
`661da5cbbb685563209382bbb9b4c9e25b45a1e9`, and Autonomous Development #328
at `ba5221a0d0c8d078337af53246e690fe3af16a08`. Functional Buildings reports improved focused and cold-world proofs, but remains
draft pending full rendered and complete combined cohorts. Older draft/integration
descriptions below are historical. No unfinished lane was merged into the
municipal branch. The Windows component and authored restart results in
[municipal status](MUNICIPAL_COMPLETION_STATUS.md) do not close these integration
requirements or qualify a future combined tree.


This is a read-only comparison of the municipal candidate and parallel city work. It records concrete integration requirements; it does not merge, qualify or activate those branches.

## Compared source

| Lane | Observed source | State at inspection |
|---|---|---|
| Municipal #327 | Local `7560fdf42162508b57835a06bfbc86ce2a6a61fc`; published `5152380bbc49dc41bbdbb4c8c6fd729a63aa7d18`; identical complete tree `7ed40b736a9fd03e5f34a8ce204a2b7a4faf2be6` | Draft; current native validation in progress |
| Autonomous development #328 | `5af5c10d128b9bf0bf12d19b197277dcf7113625` | Open draft, unmerged |
| Regional economy #322 | `093da6c80716fc2844e249c7d5b52763ed69a16f` | Open draft, unmerged |
| Functional buildings #326 | `a73d90bd3fac18996d3b76f038113326a97ee439` | Open draft, unmerged |
| System integration #305 | `d804f59a852be243f35d5a6db7cf807593c6c15a` | Open draft, unmerged |

These identities were read from the actual PR metadata. Later heads require a fresh comparison. The detailed source audit below compares #328 to the municipal code; it does not assert that all code in the other three lanes was audited or executed together.

## Development and municipal owners

The overlap is semantic. Choosing one side of a textual merge would lose behavior or reinterpret existing saves.

| Shared area | Observed difference | Required reconciliation |
|---|---|---|
| Facility collections | #328's no-argument `powerFacilities()` and `waterFacilities()` cover all site cohorts. Municipal code preserves the original primary collection and explicitly calls `allPowerFacilities()` / `allWaterFacilities()` for all sites. | Keep named primary and all-site collections. Audit every caller before adding aliases. |
| Local suppliers | #328 uses `repairSupplier(SiteKey)` and a site map. Municipal code uses `repairSupplierAt(SiteKey)`. Both retain a no-argument original supplier accessor. | One site resolver can expose both method names. Preserve the original donor/source semantics of the no-argument accessor. |
| Fresh enrollment | Development enrolls four/five-member cohorts with one endpoint per kind. Municipal v5 admits fourteen endpoints including two houses. Both choose an original workshop reservation. | Define an explicit combined fresh policy and compatible membership checks. Sequential enrollment must not silently skip or overwrite the other's reservation. Do not relabel saved policies. |
| Resource receipts | Development's `additionalMunicipalOre` describes additional 48-cell sources. Municipal `municipalOperatingOre` describes explicitly versioned 63-cell suppliers, including timber and stone. | Preserve both optional fields and their distinct masks. Validate duplicate source/site ownership across both maps and the legacy `municipalOre` record. A common unversioned mask would reinterpret old receipts. |
| Codec extensions | Each current reader accepts its own optional extensions and rejects the other's fields. Development also retains additional projects, housing and construction-work records. | Union the supported optional fields while preserving unused legacy encoding and each record's actual ownership checks. Keep municipal plant cargo validation, including interrupted work and writing-time reservations. |
| Water and power observations | Development's source water bound is six; its admitted consumers are the smaller growth cohort and its house requires a commissioned housing project. Municipal v5 has fifteen clean levels, essential services, additional residences and two original houses. | Dispatch by the exact saved policy. Keep growth-project commissioning checks for growth houses and municipal v5 bounds for original operating reservations. |
| Native mining | Both versions key work by supplier. Development additionally retains state identity, bounded map eviction and demand equality; municipal code adds plant demand, 63-cell dispatch and native callback authorization. | Combine these checks in the original work owner. Do not replace either whole class or add a second mining clock. |
| Worker assignment | Development scans all saved projects. Municipal code excludes plant-assigned engineers from repair and development and lets actionable work precede new plant assignments. | Keep collection-based project lookup, mutual exclusion and same-city priority. Update both plant priority lookup and pure saved-custody validation from the legacy singleton to the appropriate project collection. A writing `HOLD` still reserves its engineer until the native transaction returns. |
| Existing tick and service hooks | The development source lacks the municipal waterworks and plant duty/physical-response hooks and retains old construction utility allocation. | Retain the original server/civilian owners and all new hooks. Dispatch operating construction through current native generation/water observations; older cohorts keep their existing behavior. |

Audited files at the exact development head:

- [InfrastructurePlan.java](https://github.com/anjo7778/Hunters-and-Gates/blob/5af5c10d128b9bf0bf12d19b197277dcf7113625/addon/src/main/java/com/huntersandgates/city/infrastructure/InfrastructurePlan.java)
- [CityLifeState.java](https://github.com/anjo7778/Hunters-and-Gates/blob/5af5c10d128b9bf0bf12d19b197277dcf7113625/addon/src/main/java/com/huntersandgates/citylife/CityLifeState.java) and [CityLifeCodec.java](https://github.com/anjo7778/Hunters-and-Gates/blob/5af5c10d128b9bf0bf12d19b197277dcf7113625/addon/src/main/java/com/huntersandgates/citylife/CityLifeCodec.java)
- [MunicipalRawSupply.java](https://github.com/anjo7778/Hunters-and-Gates/blob/5af5c10d128b9bf0bf12d19b197277dcf7113625/addon/src/main/java/com/huntersandgates/citylife/MunicipalRawSupply.java)
- [CityDevelopment.java](https://github.com/anjo7778/Hunters-and-Gates/blob/5af5c10d128b9bf0bf12d19b197277dcf7113625/addon/src/main/java/com/huntersandgates/citylife/CityDevelopment.java), [CityRepairCrew.java](https://github.com/anjo7778/Hunters-and-Gates/blob/5af5c10d128b9bf0bf12d19b197277dcf7113625/addon/src/main/java/com/huntersandgates/citylife/CityRepairCrew.java) and [CityLifeService.java](https://github.com/anjo7778/Hunters-and-Gates/blob/5af5c10d128b9bf0bf12d19b197277dcf7113625/addon/src/main/java/com/huntersandgates/citylife/CityLifeService.java)

The subsequent municipal continuation at local `48fd9d4f2ef655a0cae8f322e9528ca66ea6c8d2` separates `MunicipalPlantCustody` from native execution. Its saved model, codec and property-reservation checks must remain usable without Minecraft runtime classes. Reconciliation must preserve that boundary: use the saved project-worker relationships for structural validation, while native admission and actual work remain in the existing execution owners. The serialized plant-job fields and enum values did not change in this separation.

## Other acceptance boundaries

The municipal workshop owns finite native utility inputs. The regional economy's current PR describes real food, paper and book handoffs and ongoing construction-supply work. That does not establish a renewable municipal coal/timber/stone supply or authorize abstract inventory deductions. Any future delivery adapter must transfer real items through the already accepted cargo, employee, receipt and payment owners.

Functional-building changes preserve municipal v5 geometry in their stated scope. A combined candidate still needs to verify residential beds/lighting, public hotel repairs, terminal service routing and native worker access together.

The integration PR remains a separate draft with its own required qualification and publication gates. Municipal component results cannot replace those gates, and earlier rendered screenshots cannot qualify a later combined source tree.

Before promotion, reconcile accepted heads in an isolated integration candidate, retain the exact dependency inventory, then run the existing combined native, restart, generated-world and rendered acceptance. The coding handoff continues to prohibit a main merge, release or installed-pack activation based on this municipal lane alone.
