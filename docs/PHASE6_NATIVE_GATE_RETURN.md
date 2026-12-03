# Actual native gate completion and return

The combined city/transport runtime now observes the full original native
return lifecycle. A generated surprise-red dungeon must retain its actual
lockout, reject early escape, release only after native boss death, and return
the same participant through its original scoped `Portal12Entity`.

The first hosted city/modern suites and the retained
[v14 diagnostic](evidence/phase6-air-red-gate-v14/receipt.json) failed the old
final assertion. The diagnostic showed correct original return coordinates,
cleared player flags, removed participation and instance, and released Society
occupancy. The failed condition was the missing original gate UUID in
`MapVariables.GatesCleared`.

The pinned SLR 1.3.3 bytecode explains that result. Its actual return procedure
emits a completion token, then `IsGateClearedProcedure` consumes that token
when it discards the original gate on a normal entity tick. `GatesCleared` is a
transient native work queue at this boundary. Requiring the token to remain
after the entity tick rejected a successful native cleanup.

The fixture now requires both native transitions, in order:

1. Before the actual return interaction, this fresh gate has no token. The
   original synchronous `Portal12Entity.mobInteract` must emit its UUID exactly
   once. The fixture only reads that native state.
2. Normal server/entity ticking must discard the original gate and consume
   that token. The same player must have no dungeon flag, instance tag or
   active Society raid; the original instance must have no participant and be
   removed; the original gate must be unoccupied. The original return-position
   assertion remains unchanged.

No completion token, gate removal, participant removal or return is performed
by the fixture. Native production code and both existing time bounds are
unchanged. The hidden-annex fixture shares this same native return observation.

The corrected surprise-red journey passed in the fresh v15 city/transport
runtime, within a complete **58/58** native report with exit zero. Its original
XML, compressed log, launch source/compiled manifest and exact relevant source
hash are retained in the
[v15 receipt](evidence/phase6-red-gate-return-v15/receipt.json). The log requires
both `nativeClearOnce=true` and `nativeClearConsumed=true`. This receipt covers
that source snapshot; it is not complete rendered-client or release acceptance.
