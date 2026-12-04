# Original diagnostic archive recovery

The [original diagnostic run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47253572949) tested `27bbf4d5`. Its CORE NPC acquisition failed the original native deadline; CITY and MODERN passed. The later [read-only inspector](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47258802359) preserves those outcomes.

[The root recovery review](root-recovery-review.json) records the exact byte checks, CRC checks, XML counts and receipt-replay limits. [The complete original report](inspection.json), original inspector log, unchanged inspection source and all three original ZIPs are retained here.

The complete report was 269,824 bytes, above the helper's 256 KiB portable-log limit. The helper explicitly omitted it from the log. Root recovered the report from the actual output artifact after the local execution environment returned, then independently checked its size and SHA256. No missing bytes were reconstructed or assumed.

The genuine God receipt replay passes after hashing 2,925 original source files. The genuine NPC receipt replay rejects the failed original after hashing 2,926 files. Compiled classes are absent from the canonical archive, so this replay does not independently verify compiled bytes. These are historical diagnostic results; final source, release and activation qualification remain separate.
