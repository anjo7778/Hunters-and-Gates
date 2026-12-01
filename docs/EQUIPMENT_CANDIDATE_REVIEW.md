# Disposable equipment candidate local review

This helper never modifies a launcher instance. The candidate still
requires successful workflow 46717124618 on c747b56a and the final
gated artifact. Use the separately obtained exact ZIP SHA-256 and
source commit, not a value supplied by an untrusted archive itself.

From the reviewed source checkout (Python 3.12):

    python tools/review_equipment_candidate.py <candidate.zip> --sha256 <verified ZIP SHA-256> --source <verified commit>

Optional review-only extraction:

    python tools/review_equipment_candidate.py <candidate.zip> --sha256 <verified ZIP SHA-256> --source <verified commit> --stage E:\HG-Equipment-Review-test1

The helper rechecks the entire archive, strict production addon
allowlist, nested six-pack resources and exact 56-resource index.
It accepts only a new review folder outside live game/launcher
directories, and refuses to overwrite any existing folder. This is
not a profile creator or installer; it never enables packs, changes
a managed lock, or touches save files. Tests use synthetic fixtures
on Windows and Linux; they do not establish candidate authenticity.

After a verified final candidate is available, use a separate
disposable full-pack instance with the same locked dependencies.
Do not mix two Hunters & Gates addon JARs. Keep the original gameplay
instance untouched. Select the base equipment pack, its armor glow,
sword glow, Epic Fight trails and the two WoM trail packs manually.
Inspect actual player armor and attacks, first-person and third-person
views, shader settings and opt-out. If the matching candidate has not
passed the gated workflow, do not stage it for play.
