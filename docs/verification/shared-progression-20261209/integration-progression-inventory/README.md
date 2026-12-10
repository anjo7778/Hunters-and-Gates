# Stronger combined-integration inventory

The new shared-progression dependency exposed an actual contract mismatch:
integration_acceptance still required the old exact 12-parent/35-leaf matrix.
The initial focused source controls correctly failed against that mismatch.

The current gate preserves every original required leaf and its critical steps,
and adds both Linux and Windows native progression journeys: 13 parents,
37 leaves and 151 critical steps. A successful parent cannot hide a skipped,
missing, stale, failed or unfinished native journey step. Existing historical
19/23/32/33-leaf negative fixtures retain their exact old inventories; a new
35-leaf historical control rejects omission of the progression provider pair.
Both the workflow source and all critical new step names are checked.

All 30 focused integration/journey evidence controls pass. The baseline and
intermediate failed controls remain retained. This strengthens future combined
integration qualification; it does not claim that any native/rendered CI job,
combined-integration PR, Sans redesign or release has passed.
