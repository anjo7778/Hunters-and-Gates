# Post-merge diagnostic review and separate passing release components

The reviewed diagnostic candidate is `558a3998d492c184bb54294fd359381613b45ebf` (tree `247dd3da6f42d54901723038f2c44564151690e6`, parent `86bfb6838065cc5703cf5fb989d1bc70b76e7c15`). [Its hosted diagnostic run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47250239310) registered on December 4, 2026 at 02:16:03 UTC. It uses the original full core, city native and modern native profiles; it cannot publish or activate a release.

The attached Python result, original execution log and harness preserve 13 actual bounded-collector controls against the explicitly recorded initial collector revision. The final metadata-only delta was separately checked with the capacity case; [the final independent review](https://github.com/anjo7778/Hunters-and-Gates/blob/558a3998d492c184bb54294fd359381613b45ebf/diagnostics/phase6-postmerge/reviews/workflow_and_collector.json) and [capacity result](https://github.com/anjo7778/Hunters-and-Gates/blob/558a3998d492c184bb54294fd359381613b45ebf/diagnostics/phase6-postmerge/reviews/collector_final_capacity.json) are already attached to that candidate. These are Python tooling and source-review results, not native execution.

## Original passing components of the failed release graph

The original release run `47241328903` at source `86bfb6838065cc5703cf5fb989d1bc70b76e7c15` has passing client, ferry and staff components. Their compact, source-bound original evidence is retained separately:

- [Ordinary client](../phase6-release-client-86bfb683/README.md): all three unchanged strict verifiers pass; exact report, member identities, logs, replay receipt and two inspected original frames.
- [Coastal ferry](../phase6-release-ferry-86bfb683/README.md): unchanged strict verifier passes both original paid journeys, clock pause and save/reopen; exact report, member identities, replay and two inspected original frames.
- [Native staff](../phase6-release-86bfb683/staff/README.md): five native cases and unchanged rendered verifier pass, with 29 captures, four stances and 21 combos. The original diagnostic archive is retained.

The complete 113,029,215-byte client ZIP and complete ferry ZIP are not duplicated in this compact evidence tree. Their exact original artifact identity, size, digest and every member's identity remain in the component records; the selected frames are original bytes. Scope limits in those records remain authoritative.

The [three failed release leaves and separate main NPC failure](../phase6-postmerge-failures-86bfb683/README.md) remain failed and preserved. Passing components do not override those gates. Alpha.2 publication and activation are still pending.
