# Current delivery: Sans 0.6.0-alpha.1

The active managed release is **0.6.0-alpha.1**. Sans implementation is delivered
through [source PR #165](https://github.com/anjo7778/Hunters-and-Gates/pull/165)
and [native preparation PR #197](https://github.com/anjo7778/Hunters-and-Gates/pull/197),
the [immutable release](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.6.0-alpha.1),
and the separately verified pack activation. The
[release and activation receipt](docs/verification/sans-0.6.0-alpha.1.json)
records the exact source commits, source tree, public JAR size and hash,
component identities, native/rendered acceptance, published-pack compatibility,
and Windows installation/update/rollback/resync/repair evidence.

Start with the [Sans playable guide](docs/SANS_PLAYABLE_GUIDE.md),
[final design](docs/SANS_FINAL_DESIGN.md), and
[native staff scope](docs/WUKONG_STAFF_PORT.md). Sans retains 69 catalogue roots,
including four unavailable Authority/God roots. The included original JinGuBang
provider preserves four stances, 21 combos, native Focus and dodge; it grants no
independent Wukong spells. Agony and Moonless retain their original providers.

For use, close Minecraft and Prism, open Test Studio **0.5.1 or newer**, choose
**Hunters & Gates → Get latest build**, and confirm **Pack 0.6.0-alpha.1** and
**Powers 0.6.0-alpha.1** before launching. Publication and activation do not by
themselves update a user's local installation.

For maintenance, inspect current remote `main` and the receipt before editing.
Runtime changes require a new immutable version and the
[release procedure](docs/RELEASING.md). Keep the four unsupported qualification
roots unavailable until their actual native hooks are verified. Broader family
movesets, future Authority/God stages and empirical balance remain separate
work in the [roadmap](docs/ROADMAP.md).

The previous Phase 5 delivery record below is retained as historical release
evidence. It is not the acceptance record for the current Sans release.

# Phase 5 — historical release handoff and delivery guide

## Completed implementation and publication

[Source PR #46](https://github.com/anjo7778/Hunters-and-Gates/pull/46) is merged.
The release branch `release/huntersgates-v0.5.0-alpha.5` points to
`e5af6e83639a168f9cc7299a0aeb35e7fe5e845d`, with tree
`ee564a7654bd63ab2bfe09fdf94d4898c2318265`. This is exactly the verified
candidate tree at `2281b764cdd2798c8d3dc84de77c1b27dc648867`.

The [alpha.5 release](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.5.0-alpha.5)
is published. [Release workflow 46819386983](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46819386983)
passed all six prerequisite jobs and the publisher. The public JAR was
downloaded and independently verified; the manifest and lock now select it.

- Local verification passed **309 Java, 433 native, 281 optional-Society-absence,
  467 city-native and 249 Python tests**, plus **76 required methods and
  38 licensed assets**.
- [Exact-head workflow 46817863029](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46817863029)
  and [PR workflow 46817869670](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46817869670)
  are fully green, including ordinary rendered, city native/rendered, both
  generation-order seeds and the city-disabled control. Hosted core/client
  counts match the local results.
- Complete client8 and its strict verifier passed **2,462 checks, 309 originals
  and real save/rejoin**, retaining the integrated Monster Society gallery and
  persistence checks. Its actual local source is
  `eabcbbdf81de5f33e2d95524a1d6d78cbd6429b8`, with the same verified tree.
- Four unaltered tournament PNGs and their
  [capture checkpoint](docs/evidence/phase5/capture-checkpoint.json) are retained
  under `docs/evidence/phase5/`. The full local report/originals remain at
  `/workspace/scratch/e04837175e06/phase5-client-8-evidence`.

The [verification record](docs/PHASE5_VERIFICATION.md) contains exact source
identities, client measurements, durable captures and the full publication
receipt. The published JAR is `huntersgates-0.5.0-alpha.5.jar`, **2,676,633 bytes**,
SHA-256 `922dac72af6c16052c4a89a270d743e6b9c4168fb019317d1550f3ae3768d419`.
Release ID: `465874781`; JAR asset: `820840147`; checksum asset: `820840188`.

## Activation and use

[Activation PR #50](https://github.com/anjo7778/Hunters-and-Gates/pull/50) records
the selected published pin. Its [live checks](https://github.com/anjo7778/Hunters-and-Gates/pull/50/checks)
must pass actual-pack compatibility and Windows installation, update, rollback,
resynchronization and repair before merge. The merged review and successful
checks form the activation receipt; no self-referential commit field is needed.

Once that accepted definition reaches `main`, Studio's **Hunters & Gates →
Get latest build** synchronizes it. The synchronized details should show
**Pack 0.5.0-alpha.5** and **Powers 0.5.0-alpha.5** before **Launch test instance**.
Open **Hunter Tablet → Tournaments** or **Hunter Society → Tournaments** to use
the new system. The release and pin do not establish a user's local installation.

For later maintenance, use the recorded release bytes and
[release procedure](docs/RELEASING.md). A production change needs a new version;
never republish different bytes under alpha.5. The [roadmap](docs/ROADMAP.md)
continues to govern other phases, and historical Phase 3 evidence is preserved.

## Scope and evidence boundaries

The owner explicitly builds and registers arenas on suitable loaded 27 × 27
fields; city generation does not place them automatically. Guild championships
use one representative per native guild in individual bouts. Phase 3's existing
seven-day raid challenges remain separate.

Client8 observes native/HUD mana maxima **11,000 → 1,000 → 11,000**, effective
intelligence **100 → 5 → 100**, movement **0.6 → 0.12 → 0.6**, and spent mana
**275 unchanged during lease apply/clear**. Native/civic S rank, the 10,000-gold
wallet and country 5 remain unchanged through real E-ceiling entry/withdrawal.
Regeneration was paused for that isolated comparison and restored; later
reconnect fixture preparation refilled resources after the proof. Physical
combat results have separate native evidence.
