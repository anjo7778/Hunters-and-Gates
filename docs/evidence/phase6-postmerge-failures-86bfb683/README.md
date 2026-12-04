# Phase 6 post-merge native failures

This checkpoint preserves the failed originals after the source PR #190 merged at `86bfb6838065cc5703cf5fb989d1bc70b76e7c15` (tree `6c37101c5bfc0e960ba60a69738298e091f5aa47`). It does not grant release or activation acceptance. The earlier 21-leaf source qualification and its one preserved Linux retry remain historical evidence; these new native failures are separate results.

## Original failed boundaries

| Graph | Job | Original result | What the original establishes |
| --- | --- | --- | --- |
| Main push 47241475108 | Core 144733601727 | NPC post-discovery 4,000-tick deadline | Stage 5 / NPC phase 0, actual boss death and sole NPC discovery had passed; the earlier uninstrumented custody wait branch is unknown. |
| Release push 47241328903 | Core 144733224185 | Registered entrant guard | Native log records keepalive connection timeout and departure immediately before the guard failure. The test client did not answer keepalive challenges. The earlier custody wait is still unknown. |
| Release push 47241328903 | City 144733224535 | Held fuel surplus assertion | Native prerequisite: 1,051 of 1,052 XML records pass. No rendered result was produced. The original omits actual pre-advance phase/count/status; a scheduler timing explanation is source-supported but not established by this run. |
| Release push 47241328903 | Modern native 144733225004 | Diagonal entity readiness and native landmark deadlines | 2 of 1,111 records fail. Landmark's original ticket remains held while all 25 recorded chunks have pending FULL and initialize-light futures. This establishes unfinished generation, not its cause. |

Original ZIPs, member identities, exact XML and available original logs are retained in the following bundles. Missing receipts and failed log retrievals are explicit, never reconstructed as success.

- [Main core originals](../phase6-main-core-86bfb683/README.md)
- [Release core originals](../phase6-release-86bfb683/core-failure/README.md)
- [Release city originals](../phase6-release-city-86bfb683/README.md)
- [Release modern originals](../phase6-release-86bfb683/modern-native-failure/README.md)

## Next source work, not yet accepted

Isolated candidates provide actual native keepalive replies in the synthetic client, avoid a second fuel transition when the ordinary coordinator already settled the receipt, and add bounded failure-only readiness/custody observations. No runtime fix or test-bound change is inferred from the original readiness snapshot. Their hosted execution and any subsequent source/release qualification remain separate from this evidence checkpoint.

The original release graph has failed required leaves and cannot publish. A previously queued same-tree release event at `6dbf81451f1718f97d61b16cbbeba03a386e5f7d` remains a separate graph. No release run has been cancelled through this session. No alpha.2 publication or pack activation is claimed; the active pack is still alpha.1.
