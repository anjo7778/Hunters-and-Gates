# Phase 6.9 ecology save compatibility — isolated checkpoint

This source-only checkpoint is based on Phase 6 candidate `d9f63ea8931cc8e4d7614caf3db3be11f8bd1c36`. It imports the exact three pure-Java group knowledge codec/model blobs from reviewed monster intelligence PR #191 (`83562e17fb9e3d9db0e40a70f3bdaa21220bad2d`). It is **not** the full intelligence merge, a published release or acceptance of PR #190.

## Problem and decision

Both original drafts used ecology schema 10: Phase 6 appended exceptional individual objectives, while monster intelligence appended bounded colony knowledge. Simply appending both to schema 10 would make existing draft-world bytes incompatible or ambiguous. Schema 11 explicitly stores knowledge followed by objectives, keeping the existing schema 1–9 core decoder. Schema 10 migration tries each original strict owner decoder in fresh temporary owners; the whole tail must be consumed. Unique valid layouts migrate, identical four-byte empty tails create neither record, and nonempty ambiguous or invalid tails fail closed. The unchanged outer 4,000,000-byte limit and native ownership/chronology checks remain in force. No change to ecology population, combat, gate, reward, spawn or tick ownership is included. No runtime intelligence hooks are enabled by this checkpoint.

## Tests and remaining work

The new JUnit cases exercise released schema 9, both actual original schema 10 extension writers, empty legacy bytes, combined schema 11 round-trip, original objective hits/owners, knowledge replay protection, foreign colony data, truncation, trailing bytes, negative counts and unknown schema. Existing objective tests retain their corruption and native custody assertions with the new two-section layout. Actual CI is required; merely authoring these tests is not a passing result.

Later full integration must retain this codec decision and reconcile native damage attribution (including actual Sans corridor paths), paid summon leases and renderer movement, mixin registration, client evidence and isolated GameTest output. Both source histories and all existing acceptance gates must be preserved. Do not merge this checkpoint into main or change pack pins in isolation. Old draft worlds should be backed up before migration; no downgrade to the two incompatible schema-10 layouts is promised.
