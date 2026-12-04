# Main alpha.1 activation retained in the Phase 6 candidate

Main `c5a29912ba7190cb4eb03986d059df53b72979d3`, tree
`bb162edc02df4445e04131cab0ede4f01f7d3a3c`, merges activation PR #198.
Relative to its previous main parent `afc794a1`, only `manifest.json` and
`pack.lock.json` change. The next Phase 6 source retains both exact definitions:
active alpha.1 JAR 16,887,087 bytes, SHA256
`1064e5b51f9d24802aff22de978d3caead88fbbd330b979e4e3a1012ca19ab02`.
All ten CF records and all six overrides remain unchanged. This preserves the
other completed main work; it does not activate the candidate alpha.2 source.

Offline activation preparation was independently reconciled in diagnostic commit
`800057b123c03a28e0cff820d4c59fc52da4acdc`, tree
`566f4a02879e13060ec515b4386d8f937527d673`, parent `4809ae39`.
Exactly nine preparation paths change, and all other 3,793 non-tree entries remain
unchanged. All five added runtime records still match current dependencies;
reviewed Studio helper hashes remain exact. Its finalizer changes only two
error-message labels. It was not run: an actual published alpha.2 JAR/hash/size
is still required. No incomplete definition was installed or applied.

The independent review binds these exact tree, file and protocol checks.
Publication and released-pack acceptance remain separate future gates.
