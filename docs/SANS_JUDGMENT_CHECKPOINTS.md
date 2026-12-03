# Judgment trial checkpoints — development candidate

This isolated branch extends the existing ordered witness rules, not the dungeon
runtime or native job registration. No new player-facing command, admission,
Vessel award, stat modifier, or Authority unlock is exposed.

- Store versioned, owner-bound attempt IDs, completed chambers, and ordered trial
  certificates. Reject unknown/malformed versions without rewriting them.
- Each durable transition requires exactly one newly witnessed chamber from the
  current attempt; a resumed checkpoint alone cannot award a certificate.
  Unfinished chamber evidence stays transient. Abandonment removes only the
  current attempt. The future interruption policy ends Authority attempts;
  earlier attempts retain completed checkpoints.
- Require unique native paid-technique receipts, monotonic witness times, three
  ordered endurance waves, and three ordered phases of the same hostile boss
  before its defeat. Actual encounter callbacks must still prove all witness
  identities, damage, timing, arena containment, and legitimate inputs.
- Register a copy-on-death attachment and package-private first-Job trial
  checkpoint operations. Begin/resume and checkpoint recheck the actual native
  Sans/System/vacant-job/selection/points/level state. Higher trial admission is
  intentionally not exposed: their distinct challenge definitions, six branch
  certifications and native Authority attunement are still missing.
- A completed Job Change trial is a prerequisite, not the actual native job.
  Native selection, save/rejoin, failure/cleanup, reward delivery and real trial
  gameplay still require implementation and acceptance.

Standalone Java 21 compilation/execution passed **11,135 assertions** on the
three dependency-free rule, persistence and check sources. Exact blobs:
`1c9d2fa0f9c6d6c6108085cc7564d448640bf411`,
`13024f47ae659a26414f4ba86181af55a6662023`,
`78a9702cb4063f2556e3d94faaa6f6c9874459ce`.
These are synthetic witness fixtures, not completed Minecraft encounters.
The native attachment and all-family build still require hosted verification.
