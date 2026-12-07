# Native municipal furnace custody

This is a bounded correction to the existing workshop furnace handoff. The
ordinary native furnace still owns fuel consumption, cooking time, recipe
execution and stored output. No raw resource, recipe, wallet, worker, route,
saved owner or elapsed-time allowance is added.

## Why the transfer changes

The previous output branch wrote the barrel before clearing furnace output.
A synchronous barrel callback could enter the same transfer again or throw
after retaining its new contents. The output could then exist in both places
or be collected twice. The previous input branch also removed several source
slots before writing both machine slots without checking the intervening
native outcomes.

The existing reconstruction guard now covers the complete furnace operation,
including callback-capable reads and native recipe checks. Each individual
slot transfer records the original source and destination, reserves the
source first, verifies both actual inventories and their original block
entity owners, and only then publishes the destination. Full output capacity
must still exist before collection begins. Several native transfers can fill
partial stacks in the same ordinary work call. If interrupted, any
uncollected result remains in the real furnace.

Raw inputs still load at most eight items, including ordinary stock split
across multiple barrel slots. Coal remains a separate one-item transfer.
The original native output-first priority, recipe identity, custom-component
denials and same-tick cooking behavior remain intact.

## Verified outcomes and limits

Only a source reservation that this operation actually attempted may be
refunded. Refund also requires the complete native inventories to match the
reserved-source and unpublished-destination state. A preflight callback that
removes stock into another inventory does not authorize a compensating item.
Completed destinations are never refunded. Foreign inventory changes or
replacement block entities are preserved and deny compensation; ambiguous
native custody is not treated as permission to recreate stock.

Both native block entities are marked dirty even if a callback interrupts a
transfer. The shared guard is released on every exit. This is synchronous
inventory custody, not crash atomicity across independently saved chunks and
Society data. Mining and depletion behavior are outside this correction.

Five new native components exercise before/after output callbacks and nested
work, partial-stack output and a later retry, input/fuel callbacks, foreign
preflight removal, and the original capacity/component/clock denials. They
declare finite native inputs and directly invoke the furnace handoff. They
do not prove native smelting time, live job authorization, worker travel or
process restart. The existing real ore/furnace and water-production cases
remain required. The evidence inventory requires all five new case names;
unrelated passing cases cannot replace them.

Source review is complete. Compilation and actual native execution remain
pending for this source; no pass is inferred from this document.
