# Exact9e original rail-stall evidence inspection

This is preserved failure evidence. It does not qualify Phase6 or publish alpha.2.

Original source: `9e12006541ef97a888b330ed24735e2aef48b819`; run `47351621447`, attempt1, job `145105267837`: **FAILURE**. The native-schedule watchdog expired at the first Metro open-door approach, before AIR. Strict hosted verification was skipped after runtime failure; collection and artifact upload succeeded.

One reviewed read-only reader at `a2b89e423588c1d901721e4e96583058c2978ddd` inspected original artifact `15856377223` (11,529,122 bytes; SHA256 `c695adbfe4af017b1343d1ad00d2e47765b955797af7b217b956b9838a35d0e8`). Its run `47365699395` / job `145154767211` succeeded. The unchanged strict replay remained **FAILED**. All39 original members were read to EOF with CRC and byte identities, and checked unchanged after replay. This includes36 PNG files, whose manual visual acceptance is not claimed.

Root recovered five complete portable payloads with no omissions. Original report992,870 bytes (786 checks,36 capture keys), watchdog, collector gzip and exact excerpts are retained here. The collector was independently decoded and all6 excerpt ranges matched. The complete original ZIP also remains unchanged under `original.zip` in reader custody artifact `15856882245`, expiring2027-03-04; its API digest is retained in the artifact receipt. The original ZIP was requested once by that reader, and the original native log once by the assigned CI owner. Root requested the completed reader log once; saved bytes preserve its leading BOM.

The actual protocol snapshot is periodic/nonterminal. Metro context3 contains the original server guard's first rejection term: door multiplier−1 at the original `<=0` check, after the preceding availability, clock, origin-readiness, distance and origin-platform comparisons passed. Later destination/next-platform/route-ID terms were short-circuited and remain unknown. See the exact predicate mapping and original report; this finding is not retroactively attributed to earlier runs.

The helper tree preserves all6,050 original leaves and adds only its isolated reader workflow. Both root and an independent peer reencoded all6,051 candidate leaves and695 directory objects before atomic branch creation. No JVM, Gradle, Minecraft rerun, native recollection, source-branch update, merge or publication was performed by the reader. This directory records the inspection and its limits; actual correction and final qualification remain subsequent work.
