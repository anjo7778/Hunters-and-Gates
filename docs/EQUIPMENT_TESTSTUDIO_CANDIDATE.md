# Exact-source Test Studio equipment candidate

The native Alpha.3 source 1bc8c904 passed its ordinary equipment test and
the production archive contract fa5c16bb passed. The final candidate
uses a distinct **0.5.0-alpha.3.visual.1** addon version on a separate
development branch. It cannot be confused with the published alpha.3
version. No release branch, GitHub release, main merge, managed lock
change or installation is created.

One workflow builds all six archives, runs the dedicated baseline and
three renderer-mode equipment clients, the full existing gameplay
client, production build/unit tests, full server GameTests and the
optional-Society-absent GameTests. Each native equipment job records
hashes of the exact six ZIPs loaded into its isolated client directory.
The gated final job requires all those jobs and recomputes the
56-resource inventory, validates exact matching pack bytes and
rendered evidence, and verifies the candidate production addon.
Only then does it emit a single review ZIP. The internal build-only
artifact is not a delivery approval.

A successful artifact is intended only for manual review in a separate
disposable Test Studio profile with the exact locked mod dependencies.
No installer runs. The archive contains one first-party candidate
addon and six optional packs. It does not contain third-party mods,
shader binaries, worlds, settings, managed profile data, or activation
commands. Existing gameplay and pack versions remain untouched.
Native fixture acceptance is not physical-input or local-GPU acceptance.
