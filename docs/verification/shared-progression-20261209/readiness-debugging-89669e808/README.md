# Retained failures and focused debugging

At clean source 89669e80826c5483d195636ed0805a5b546102d5 the complete
native run discovered all 1,206 cases: 1,205 passed and one failed. The failure
was actualFireDispatchRequiresPresentFundedFirefighterAndPreservesPrivateProperty,
which exhausted 300 unslept GameTest setup ticks before obtaining actual native
entity IO/ticking readiness. Full log/XML and the entire world remain retained.
This is a failed complete profile, never a pass or an accepted skip.

The complete client failed at the original S-rank Orichalcum mining assertion
before reaching the added progression HUD. Its process exited successfully,
but every independent full-client validator rejected its failed result. The
entire world, frames, result and log remain retained. The exact mining payout
assertion remains unchanged; actual count and native chunk diagnostics were
added, with real ore-section readiness required before mining. The focused
runtime still needs to confirm the underlying behavior.

The fire setup now uses the pre-existing NativeFixtureReadiness owner: actual
entity IO/ticking state, a 30-second wall bound and a final tick backstop.
Every original fire gameplay statement is byte-identical (digest retained),
and the full public/private property and conserved-payment assertions remain.

Optional isolated hud/ore/both client diagnosis uses separate directories and
explicit focused_passed receipts. It cannot replace full-client acceptance.
The independent HUD verifier defaults to complete evidence; its explicit
diagnostic option returns only a focused result. Negative controls reject
focused receipts in the complete gate and reject misleading status relabeling.
All 15 focused evidence controls passed. Both runtime test source sets compiled.

The user subsequently authorized publication of the progression development
branch and follow-up fixes for CI. Broad builds/tests move to hosted CI; local
runs are reserved for necessary focused debugging. Main merges, release,
copyrighted audio upload, production saves and managed-pack activation remain
outside this authorization. New Sans gameplay/trials remain unimplemented.
