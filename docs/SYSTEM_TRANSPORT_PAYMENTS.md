# Integration transport payment boundary

Vehicle buyback and used-vehicle purchase keep the original payer, recipient,
native Gold wallet and transport registration owner. A successful transfer
still changes the existing vehicle only after the whole price reaches its
recipient. No Credits authority, exchange rate or automatic provider selection
is introduced by this integration change.

The current correction covers a recipient that returns a definite refusal
after a successful payer debit. Before either callback, settlement requires
capacity for the full original-price refund and enough transport revisions to
retain and subsequently claim it. A refusal places every debited unit in the
existing `TransportState.refunds` owner and marks that same Society save dirty
before an ordinary refund is attempted. If the payer cannot currently receive
the money, the original claim remains in the existing transport codec. The
vehicle, parts and ownership have not been transferred. Existing funded claims
are preserved and the exact total can be claimed only once.

## Provider contract and ambiguous outcomes

The synchronous wallet adapters must return `false` only with the authoritative
account unchanged. They cannot re-enter or mutate the transport ledger during
settlement. A future public-currency adapter must keep the world's original
saved authority and prove these semantics before it is connected here.

An exception is an indeterminate outcome, including an external bank reporting
that its rollback failed. Settlement propagates that failure with the operation
stage, original payer and amount. It does not convert the exception to a normal
refusal, retry it or manufacture a refundable claim. A partially applied native
operation requires provider-specific investigation and reconciliation before
any retry; this helper does not offer an automatic recovery protocol for that
case. The separate Food/Credits candidate's bank adapter and native acceptance
remain required before enabling it.

## Verification and limits

The focused tests cover complete successful transfers, recipient refusal,
refused debits, prior claims, full capacity, overflow, revision exhaustion,
exceptions after mutation, and exact refund ownership. The disk test uses the
original Minecraft NBT writer/reader and `TransportCodec`, then writes and
reopens the claimed state to reject a second claim. It is a controlled
codec/disk test; actual native Gold/optional-bank gameplay and separate JVM
acceptance remain the original required gates.

This correction preserves the current transport save schema. Marking the
existing save dirty participates in normal native saving; separate player,
bank and Society files are not a crash-atomic transaction. No durability across
arbitrary interruption between independent native saves is claimed.
