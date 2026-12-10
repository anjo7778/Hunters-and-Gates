# Original partial bus and taxi diagnostic, exact source and reader correction

Hosted run48542836179 at exact source
`f3e646760933c7028fe9302ac40b0e569bd02ded` completed its original native
paid bus and cross-border taxi journeys and normal shutdown. The overall
job remains **failed**: its independent reader mistakenly expected the full
fixture's `passed` label and4,500,000ms deadline. The original partial fixture
actually emits `diagnostic_passed` and a stricter1,800,000ms deadline. Current
reader requires those exact partial values; full-run labels and budgets are
explicitly rejected. The complete modern acceptance reader is unchanged.

Re-reading the untouched original result and decoded original screenshots
now yields `diagnostic_verified`, exactly two paid legs and normal shutdown.
This is partial diagnosis only: **NO MODERN OR REGIONAL ACCEPTANCE**. It does
not reproduce the earlier taxi stall in this attempt or establish its cause.
No traffic priority, stopped car, custody, path, vehicle or deadline was
changed to produce this result.

Original bus: same native identity,210road units,183.11463899645443observed
distance,1gold,1,836native ticks,7endpoint requests. Original taxi: same native
identity,1,743road units,1,704.904177460596observed distance,14gold,5,732native
ticks,6endpoint requests. Wallet continuity929936â†’929935â†’929921. Both have
zero corridor preload requests; actual country observations0â†’1for the taxi.
The checker verified both real paid/boarded/moving frame sets. These facts
belong to the exactf3source only, not later construction/quarry source.

Complete original artifact16406659606 is7,132,874bytes, SHA256
`cfec598ba2703e35e274f25d10781738fe57996c36a3f36854bde1a177013c0e`,
retained onE with all frames, original result/logs and per-file hashes.
Original job log732,352bytes, SHA256
`ca5bf1e91267f91b5e46e129700524c42213a8b2571c3d28ea3028059351133b`.
This directory pins the untouched original report, all archive member hashes,
complete job output and new independent reader output. All original failed
and successful evidence remains retained; no old job is relabeled a pass.

Focused reader controls passed37tests/0.502s, including rejection of a full
`passed` label or full4,500,000ms budget. Current construction candidate
`8b038ce6ba32529dbadca6b85f3debaabb81318d` remains subject to native compilation and execution.
