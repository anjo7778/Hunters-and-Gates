# Optional parking-provider release contract

`tools/publish_city_provider_release.py` prepares and publishes the separate
`huntersgates-city-provider-0.1.0-parking-pilot.1.jar`. The core publisher, existing
legacy profile, active manifests and locks remain separate owners.

## Required original evidence

The package command re-executes the independent verifier on a completed
`pack-cities-transport-society-city-provider-packaged-no-tacz` four-process run.
Both abrupt commissioning cuts, the recovered paid journey, ordinary stopped
reopen, actual loaded package identities, native custody and Living Time checks
must pass on the exact clean source. The separately recorded
`city-parking-independent-verification.json` must equal that new verification
result. Loose preview receipts are rejected.

The original CI first-build `city-package-repeat-checksums.txt` must contain
exactly the two original paths and hashes, and both final JARs must still match
those bytes and the actual packaged proof. The qualification workflow performs
the second build with `--rerun-tasks`; the checksum file alone does not establish
that a compiler ran twice. Preserve its original workflow transcript with the
proof. The publisher reconstructs provider provenance from the clean committed
source, actual compiled classes and exact original dependency files, and calls
the unchanged strict provider inspector. The core remains bounded to 20 MiB and
the provider to 256 KiB.

Example preparation, after the actual native proof and independent checker:

```sh
python tools/publish_city_provider_release.py package \
  --source-sha "$GITHUB_SHA" \
  --proof-directory addon/build/city-parking-packaged-native-qualification \
  --repeat-checksums addon/build/city-package-repeat-checksums.txt \
  --artifact-dir addon/build/city-provider-release
```

Preparation creates only a new empty destination containing the provider JAR,
`SHA256SUMS` and canonical `release.json`. It makes no GitHub requests. The receipt
records the paired core hash and size, independently reconstructed full provider
provenance, exact source commit/tree and original qualification-file hashes.

## Publication transaction

Publication accepts only an actual `push` in `anjo7778/Hunters-and-Gates` on
`release/huntersgates-city-provider-v0.1.0-parking-pilot.1`, with the exact event
source SHA. The downloaded bundle must match the build job's separate provider
SHA/size, core SHA/size and receipt SHA outputs. Every provider source input is
also checked against that Git commit before publication.

The current main tree must equal the tested source tree. The original
`huntersgates-v0.6.0-alpha.5` core release must already be published, point directly
to the same source commit/tree, and contain its original two assets with the
tested SHA, size and immutable URL. A missing, draft, annotated, differently
targeted or differently packaged core blocks provider publication.

The provider transaction creates a direct tag and matching prerelease draft,
or resumes only that exact draft. Published versions and tags are never moved
or overwritten. Its only assets are the provider JAR, checksum and canonical
release receipt. Existing unexpected or changed assets cause refusal. Upload
state, SHA and size are checked before the draft becomes public; main, paired
core and provider tag are rechecked immediately beforehand. A read-only final
verification checks the published release and all three immutable asset URLs.

The publish command requires `--expected-sha256`, `--expected-size`,
`--expected-core-sha256`, `--expected-core-size` and
`--expected-receipt-sha256` from the independent build job. It uses the existing
fixed-repository GitHub client and accepts `GH_TOKEN` only in this guarded CI
context. No command creates a release branch, changes main or installs a pack.

## Delivery interface

`verify_published_pair(client, record, receipt_bytes)` is read-only. It returns
the exact Studio fields:

- `first_party`: the one core pin, including `sourceCommit`, `sourceTree` and
  independent `releaseProvenance`.
- `city_provider`: the separate provider pin with the same source identity and
  its full independently reconstructed `provenance`.

The delivery checker separately downloads and hashes the actual published
receipt, both JARs and both checksum files, and applies the original inspectors.
It then calls the read-only pair verifier to bind those downloaded bytes to the
actual direct tags, releases and GitHub asset digests. Formatting a pin with
`pin()` supplies no publication or installation authority.

The returned pair is input to a separately staged managed definition. Native
release qualification, managed definition review, published-byte Windows first
installation, and activation are distinct evidence. This module does not create
an active profile, install dependencies, migrate a save, or claim a native pass
from its synthetic policy tests.
