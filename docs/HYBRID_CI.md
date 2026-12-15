# Hybrid CI for Hunters & Gates

## Trust boundary

The public development repository uses GitHub-hosted machines for fast feedback. The separate private testing repository holds the Windows workflows and their reports. There is no public dispatch token, workflow-run bridge, PR checkout or download of public build artifacts. Do not give untrusted users write access to the private repository. A persistent runner can access its Windows account. A reviewed commit and trusted dependencies are essential even with a separate game directory.

## Reviewing a candidate

1. Finish the public lightweight checks. The owner reviews the exact source tree, changes since the last reviewed version, parentage, workflow inputs, dependency pins, Gradle scripts, executable assets and test commands. An author name or a green check alone is insufficient. Do not select unreviewed contributor work or a fork.
2. In the private CI branch, run the Windows qualification. It needs an online runner, an unlocked interactive desktop, working graphics and the B: drive. A successful qualification tests the host, not the game.
3. The owner records the exact trusted branch and full reviewed commit ID in the private approval file. That private approval change triggers regression testing automatically, including the preflight. New public commits never inherit approval. A branch that moved since review requires a fresh review.
4. Review the private summary, then the failed stage and its evidence. Record the public SHA, private controller SHA, run and attempt, profile, failures, skips and evidence location in the development handoff. Preserve original failures. Treat missing or expired evidence as unverified.

## Verification matrix

| Work | Execution |
| --- | --- |
| Public changes | Hosted static checks, Java compilation, unit smoke tests and policy documentation validation |
| Approved regression | Dependency integrity, build and tests, native gameplay, city runtime and compatibility boot, save and reopen |
| Approved full run | Regression plus optional dependency absence, progression, transport, rendered clients, terrain controls, repeated performance and memory measurements |
| Legacy construction | Separate pinned city provider, absence compile, fresh generation, reopen and evidence checks |

Use full testing for any release candidate and for changes spanning systems. Preserve all existing specialist checks and applicable seed, mode and provider matrices. Keep unported workflow variants on the acceptance checklist until equivalent private evidence exists. A successful job cannot automatically qualify a release. Alpha 3 still requires its city-specific traversal, actual services, independent raids, progression, save safety, performance and earned Survival playthrough. A synthetic import or a legacy generator run cannot certify a real imported city.

## Rollout

The CI changes live on review branches. Existing default-branch workflows and historical evidence remain intact. The new hosted check applies where the workflow exists. Existing branches do not acquire it automatically. During migration, retain legacy evidence and avoid launching legacy heavy workflows on hosted runners. Never silently remove checks to save time or disk space. Adoption on default branches requires separate approval.
