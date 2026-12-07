# Combined Phase 4, food and Credits candidate: 0.6.0-alpha.4

This directory is **inactive**. It prepares the complete installed-pack artifact
set for the authorized food and currency integration. The active root manifest,
pack lock and overrides remain unchanged. This is a proposed release definition;
it does not record a publication, Test Studio activation or completed installed
acceptance.

The base is the latest `0.6.0-alpha.2` Phase 4 template, corresponding to Phase 4
source `a24d3c655d9e85413fde96da434e3113888b6bec`. Source integration also includes
Phase 4 follow-up `0eaeff5456563bf853feda9d4f492ae1a74ffce8`, whose alpha.2 template
and active artifact/override pins are byte-identical to that definition base.
Its twelve exact CurseForge pins and both reviewed external transport runtimes
are retained. Accepted Phase 6 main `86bfb6838065cc5703cf5fb989d1bc70b76e7c15`
adds the exact Curios API production pin described below. The separate public
Sans release `0.6.0-alpha.1` must not be replaced. The separate Phase 6 source
targets `0.6.0-alpha.2`, while the independent Phase 4 draft in PR #52 plans
`0.6.0-alpha.3`. The combined food/Credits addon uses `0.6.0-alpha.4` to avoid
that planned version overlap. The earlier alpha.3 candidate directory and all
historical diagnostic identities remain unchanged; no prior result qualifies
this new complete source.

## Complete artifact set

The template contains **26 artifacts**: thirteen CurseForge archives, twelve
reviewed external runtimes and one first-party addon. The external runtimes are
Automobility, Simple Planes, Lightman's Currency and the nine food artifacts below.
The native staff provider remains bundled in the addon with its source companion
and license; there is no second staff-provider archive.

| Food content | Native version | Exact Modrinth project / version |
| --- | --- | --- |
| Farmer's Delight | 1.3.4 | [`R2OftAxM` / `XTVZDOol`](https://modrinth.com/mod/farmers-delight/version/XTVZDOol) |
| Korean Delight | 2.0.0-b1 | [`7RX5NJsV` / `9L2bKSjm`](https://modrinth.com/mod/korean-delight/version/9L2bKSjm) |
| Cultural Delights | 0.19.8 | [`YttyNOFA` / `LYCtSz7r`](https://modrinth.com/mod/cultural-delights/version/LYCtSz7r) |
| Gensokyo Delight / Youkais' Feasts | 1.1.3 | [`Ohy0TgO2` / `wO1Dq6PM`](https://modrinth.com/mod/gensokyo-delight-youkais-feasts/version/wO1Dq6PM) |
| Roll Delight | 1.3.0 | [`LBa22RMa` / `DvPAwojw`](https://modrinth.com/mod/roll-delight/version/DvPAwojw) |
| Let's Do Bakery, Farm & Charm compatibility edition | 2.1.12 | [`oNB5jhlA` / `DCBD28KS`](https://modrinth.com/mod/lets-do-bakery-farmcharm-compat/version/DCBD28KS) |
| Architectury API dependency | 13.0.12 | [`lhGA9TYQ` / `xGfBrBzj`](https://modrinth.com/mod/architectury-api/version/xGfBrBzj) |
| Let's Do Farm & Charm dependency | 1.1.30 | [`HJetCzWo` / `MHwqmUI6`](https://modrinth.com/mod/lets-do-farm-charm/version/MHwqmUI6) |
| Let's Do Foundation dependency | 1.1.0 | [`fUmGbGfK` / `eJNr3phb`](https://modrinth.com/mod/lets-do-foundation/version/eJNr3phb) |

The currency artifact is **Lightman's Currency `1.21-2.3.0.6`**, Modrinth
[`wvMc8AJt` / `XMHRtEIk`](https://modrinth.com/mod/lightmans-currency/version/XMHRtEIk),
with SHA-256
`eab499cef7a837020e16ce61493ff07d15fd5b43e54e18a77bfa6c4ffcea05f4`.

The original filenames, HTTPS download URLs, sizes and SHA-256 values come from
the inspected [food artifact lock](../../../addon/food-test.lock.json) and
[currency artifact lock](../../../addon/currency-test.lock.json). The candidate
also retains the food records' native identities and distinct project/artifact
license metadata. These are original external JARs; the addon does not republish
their recipes, models or textures.

All nine food entries use `runtimeGroup: "food"`, and Lightman uses
`runtimeGroup: "currency"`. Food records retain their real Modrinth project and
version IDs; no CurseForge project or file ID is fabricated. The
CurseForge manifest lists the twelve preserved Phase 4 pairs plus the exact
Curios pair, while the
managed installer resolves the reviewed `external_runtime` records separately.
The development fixture locks retain their isolated-test contracts; this
candidate supplies the separate production packaging definition.

## Accepted Phase 6 dependency

Curios API **9.5.1+1.21.1**, CurseForge project **309927**, file **6529130**,
is retained from accepted main's full native/client runtime. Its original JAR
is `curios-neoforge-9.5.1+1.21.1.jar`, **410,690 bytes**, SHA-256
`a45df2125c26219974aba7507ffc9afe7b83acc941a386af3faacb1cc0056fde`.
The candidate copies the exact original record from `addon/dependencies.lock.json`;
[the existing Curios audit](../../PHASE6_CURIOS.md) records its compatibility.
This additional reviewed CurseForge record brings the full candidate to thirteen
CurseForge archives, twelve external runtimes and one addon.

The separate alpha.2 source merged through PR #190. Its recorded release attempts
ended failed with publisher jobs skipped. Successful alpha.2 publication is not
a prerequisite for this candidate. Before advancing main or publishing, re-read
the live source, release refs, tags and publisher state; preserve any actually
live publisher's current-main equality guard and every existing public version.

## Currency defaults and candidate overrides

The three new templates are included under this candidate's `overrides/` tree,
and their exact SHA-256 values appear in `pack.lock.template.json` and
`activation.json`:

- `config/lightmanscurrency-common.txt` disables minting, melting, automatic
  coin loot, starting rewards, event replacements and native trade injection.
- `config/lightmanscurrency-server.txt` sets bank interest to zero and disables
  forced interest.
- `config/lightmanscurrency/MasterCoinList.json` preserves the exact reviewed
  main coin chain required by the Credits adapter.

These are byte-for-byte copies of the reviewed
[currency configuration templates](../../../addon/currency-config/manifest.json).
The candidate carries only these three override additions; the six existing
Phase 4 override hashes are inherited from the alpha.2 template and continue to
refer to the unchanged root override files.

None of these templates forces a currency backend. The addon defaults to
`preserve`: an existing unmarked world retains the original public Gold wallet,
and an existing marker retains its recorded authority. The native creation
screen offers Classic Gold or Credits for a genuinely new world. With this
candidate's Lightman artifact installed, an explicit Credits selection uses the
personal bank. Private System Gold, existing balances and old pending payments
are not converted automatically.

## Publication and activation boundary

Managed delivery requires the already released Test Studio **0.5.3 or later**,
whose reviewed pack library supports these external identities and native
configuration files. This candidate does not establish synchronization on a
user's PC.

The first-party `size` and `sha256` fields remain **null**. The template therefore
fails normal usable-pack validation until the versioned
`huntersgates-v0.6.0-alpha.4` release has actually been published and its public
JAR independently downloaded and authenticated. Local build bytes and test
fixtures do not fill these fields.

`activation.json` records the source and pin provenance, all expected artifact
counts, the unchanged active-definition hashes and the remaining gates. Source
and structural validation do not substitute for combined native/rendered
acceptance, actual installed-server execution, Windows transaction and repair
checks, or preservation of the user's worlds and settings. After those gates and
public-byte verification, the accepted definition and these three override
additions can be promoted through the existing managed-pack activation process.
