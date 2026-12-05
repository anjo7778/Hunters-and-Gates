# Independent concrete Windows outboard candidate full-tree review

Status: CLEAR for the exact unreferenced candidate.

Candidate commit 67576bde56cdad99d6653fc2a381e1e422b69bcf has root tree 78aa3dc38d8ac1043460e18a2d6c6c772b31ecc9 and exactly one ordered parent, fdd40ab7f0aa90de1e4deb5d190e5e27c6b88263. The parent root is 033e9a191c22eaa45ee6f5fd6e9b49e72cdd81be; its exact sole parent db6aaabee1934fc55d98aac49adb1dd622af7ea8 also agrees with the plan.

Fresh complete Git commit and recursive tree API responses were independently read for both commits. Neither recursive tree is truncated. The complete 3,282,582-byte expected plan 47e556518a7331467f69f9e58920905b26ad276f was retrieved and rehashed (SHA256 408184c0cfad9524e978f70618d1291b45d9df2038a454c0a652f01ac39fd2dc); no reconstruction fallback was needed.

Every actual path/mode/type/blob tuple equals the full plan: 7,514 parent leaves and 7,515 candidate leaves. Independently reencoding the Git tree objects from those leaves reproduces every one of the 941 directories, including the root, on each side; every planned directory hash also equals the fresh actual API tree.

The exact delta is 7,513 preserved leaves, one fixture replacement and one workflow addition, with no removal:

- addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java: 986d661a0b758f5a9c7f1a160f7838e8338827db -> 64d51c6247e8d9c8aa1d693a2ba38b1505bb3107.
- .github/workflows/phase6-windows-npc-outboard.yml: new 100644 blob 4fc41d41e4d6e9a37a86378788fdc54f50dc3aba.

The actual leaf sizes/hashes match the complete independently reviewed source and workflow bytes. All 24 previous workflow leaves and all other production, test, documentation, resource and source leaves are unchanged. Exact branch trigger is diagnostic/phase6-windows-npc-outboard-20261205. Source behavior review 7b34b8db4e8dfde6ecc64778dcc46fb67f8202e8 and complete original-job wrapper review 51e49eafeb129ae35dae07dba7be071f14cb54ae remain separate from this tree proof.

Independent proof: ca34bb0d41e6adb7f7a71dd515a0742e98397169. Reproducible checker: 7faa53cd6c588b4134611610d417138b3c54d0a1. Thirty-one aggregate checks cover all complete tuples, both full directory sets, ordered parents and reviewed delta. No ref/branch action, original Actions-log/ZIP endpoint, local JVM or native execution occurred. This verifies source composition, not runtime efficacy or qualification.
