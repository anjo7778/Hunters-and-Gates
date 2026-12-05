# Independent default-output source-recovery concrete tree peer

CLEAR within static complete-tree and fill scope.

Candidate 0c3c9fbfda6dc5fcab85e0b90fe7054996b18a5b has tree f670de1f88f900518b0d65a13be515740d223340 and exactly one parent, d285f20293a1d60d08a8604749ab5467f4c59d6c. The parent tree is 86a2c743b6e956c8dd612bd84610eecc2d14b7ae and its ordered merge parents remain [86bfb6838065cc5703cf5fb989d1bc70b76e7c15, 0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b].

Fresh complete recursive Git reads match all 7,504 parent and 7,505 candidate leaf tuples in plan e583160800682b0c825005cb80ba6804b5ce7717. Independently re-encoding each complete actual tree reproduces all 941 directory hashes in each tree, including both roots. All parent leaves, including all 19 canonical workflow leaves, are unchanged. The sole addition is .github/workflows/phase6-pinned-io-default-source.yml at 56e1f0e9087a50cc095be2a2b60fb6933491bf0c. No replacement or deletion exists.

The ready spec de32fa668a5a8634c1fb3923739495ce21cb4f8a and ready workflow reverse byte-for-byte to the independently reviewed bb587102b39908d6a51b48300af45eddf918a360 / d7f0aa955cff83111ecb2ef7a138545c7de0cfe2 by changing only the one ready boolean in each. The entire embedded Python remains b1e482ec5c6bded9c36d428b1fb5d021356fe64b. The complete embedded ready spec equals the standalone ready spec; all eight source-pin path/hash/byte tuples match fresh parent-tree API entries. Frozen decoder f8f34e73b462ae0c22df5e5101201f2d377f444a is unchanged.

Source/default-path and narrow paired-decoder semantics are independently covered by peer 8baf54992b260ff95ea1ec4da6aa03c94352845c. This tree review does not establish that the future materialization emits the historical archive. The exact archive hash gate, all member checks, bounds, failure semantics and custody remain mandatory.

No source/materialization runtime, original log or artifact request, ref action, or launch occurred. Intended branch is diagnostic/phase6-pinned-io-default-source-20261205; root retains launch and original custody ownership.
