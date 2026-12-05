# Fixed current journey original reader — unlaunched

This helper is bound to the failed current PR run 47420134157, job 145346176085, attempt 1. The original event head is `0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b`; its executed checkout is PR merge `d285f20293a1d60d08a8604749ab5467f4c59d6c`, with ordered parents `86bfb6838065cc5703cf5fb989d1bc70b76e7c15` then the event head and tree `86a2c743b6e956c8dd612bd84610eecc2d14b7ae`. The helper must be a sole-parent child of that executed merge. It adds only `.github/workflows/phase6-0dba-journey-originals.yml` on `diagnostic/phase6-0dba-journey-originals-20261204`.

The frozen specification is deliberately `ready=false`. Actual helper commit/tree/run/job and saved helper-log identities are pending, not fabricated. Root owns the eventual ref, one ZIP acquisition and one helper-log acquisition.

## Exact input and custody

Original archive 15899196582 is `huntersgates-modern-journeys-d285f20293a1d60d08a8604749ab5467f4c59d6c`, 14,491,003 bytes, SHA-256 `cfc8dca572a75198ccde6ed9d355654f10b94691123c272b6a0a5788c6823bdc`. These fields agree with the already saved metadata `bb69b1d69e26d1d6f6a5f99c89b434b5743b03f3`; terminal job metadata is `aa1e0a2b10f688db4a753154025246e03e5f22ae`. The full native job log was already requested once and preserved as `fe3c538c70a87e575458c80cf81c68170f8d63b0`, with receipt `7a881c7cf0f0689a9ba8bd89c741368d4630af9e` and exact lossless reconstruction manifest `6512ce12dba10a9bd4cb3d30f835a1f80104a7c3`. This helper never requests that log.

The producer reuses the reviewed c790 custody protocol. Sixteen complete shared Python functions remain byte-identical, including API access, credential-free redirected storage download, one-attempt acquisition, ZIP path/CRC/hash checks, source before/after checks and base64 framing. The original ZIP, selected outputs and receipts are retained for 90 days even on helper failure. Archive limits remain 128 MiB ZIP, 16 MiB per member, 512 MiB expanded and 512 members.

## Bounded portable evidence

The original watchdog remains raw and bounded at 128 KiB. The complete result is now lossless gzip, with its original bound equal to the existing 16 MiB member ceiling. The original collector remains lossless gzip with an 8 MiB original bound; bounded excerpts are made only from that collector. Complete runtime_cost, memory and native_waits values remain an explicitly derived, at-most-1-MiB JSON file. The full original report remains the byte authority.

Every portable payload shares the unchanged aggregate 4 MiB budget. A compressed payload over 4 MiB is retained in the 90-day artifact and described as an individual compressed omission; it is not printed as an oversized frame. Missing, individual-bound and aggregate-bound omissions are separately accounted for. PNGs stay unchanged in the original ZIP and are neither displayed nor accepted by this reader.

The output sequence is reconstructed from the first verified receipt. Report sections use the original `min(2, len(items))` insertion, so a missing or individually omitted watchdog can change its relation to collector excerpts. The decoder enforces this exact conditional sequence rather than assuming all six outputs always exist.

## Readback contract

The decoder is derived by exact reversible edits from b57d. The strict base64, UTF-8, JSON, digest and line-framing primitives remain unchanged. Optional U+FEFF is accepted only immediately before an anchored Actions timestamp; payload bytes are untouched. The caller supplies the actual saved helper-log identity and independently verified helper commit/run/job metadata.

Evaluate the decoder to obtain a factory, then pass the already reviewed bounded gzip decoder from `f4d735e47f3e25dec637b6d16be7045d6c1aac3a` with pinned inflate source `1a98d5055b5c8a0c21914c063dfada51e235115f`. Call `parseHostedLog(log, {originalSpec, inspectionCommit, inspectionRun, inspectionJob, readerLog})` with the fixed specification changed only to `ready=true` after launch. Full original report bytes are available through `originalReportBytes(parsed)`; collector decoding and exact excerpt-slice verification use the existing separate methods.

Gzip hash/length verification occurs before report parsing. If the unchanged strict parser refuses an unsafe integer, malformed Unicode or its structural bound, the report remains exact raw bytes with semantic comparison explicitly unavailable; no permissive number conversion is substituted. Only a successful complete original parse can verify report summaries and complete derived values.

This is custody and observation only. It executes no native task, JVM, Gradle, verifier replay, collector or original job-log call, and grants no runtime or source acceptance. Current root-cause analysis awaits these actual originals.
