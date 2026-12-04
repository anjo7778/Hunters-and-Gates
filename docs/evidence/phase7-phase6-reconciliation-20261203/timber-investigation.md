# PR204 timber conservation failure

## Outcome

A concrete competing native wallet writer is identified, and a small passive
diagnostic proposal is ready. The historical failure does not record either
operand of the failed conjunction, so the evidence does **not** establish that
the native daily writer caused that run's failure. No production behavior or
test acceptance criterion has been changed.

The full proposed test is in
`proposal/addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyTimberGameTests.java`.
Its SHA-256 is
`acf6a70acec7236f8c6181cce74b33608964b99e637419d3f3a68873836733d3`.
`proposal.patch` and `proposal-manifest.json` describe the same bytes.

## Exact hosted evidence

- [Run 47236773293](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47236773293),
  attempt 1, PR204, head `35af009d01944e8cf35a177cbaf34eb6776fdd16`.
  The workflow's PR merge ref is
  `a32461c7fbc97ca372583bf95fbb62a7c3db4ba4`.
- Build-and-test job: `144717828921`.
- [Test artifact 15790558382](https://api.github.com/repos/anjo7778/Hunters-and-Gates/actions/artifacts/15790558382),
  225,519 compressed bytes, verified SHA-256
  `81f602ffbd4a24b3081c20645b1e57b47cbce0ab6b1216193f11dc8d1201ca70`.
  Only the native XML and a compact provenance record were retained locally.
- `pr204-native-gametest.xml` contains 942 cases and one failure:
  `originalcollectorwalkschopsandlistsfiniteoriginaloak`, reported case time
  2.389 seconds, with the conservation assertion's message. The XML contains no
  wallet, payment count, simulation-cycle or custody operands.
- The independently preserved
  `/workspace/scratch/a74b51486894/timber-baseline-native.xml` describes an older
  post-harvest callback grant failure. It is not evidence of the PR204 wallet or
  payment values and was not substituted for the hosted result.

The exact [timber test](https://github.com/anjo7778/Hunters-and-Gates/blob/a32461c7fbc97ca372583bf95fbb62a7c3db4ba4/addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyTimberGameTests.java),
[TimberService](https://github.com/anjo7778/Hunters-and-Gates/blob/a32461c7fbc97ca372583bf95fbb62a7c3db4ba4/addon/src/main/java/com/huntersandgates/society/commerce/TimberService.java)
and [CommerceService](https://github.com/anjo7778/Hunters-and-Gates/blob/a32461c7fbc97ca372583bf95fbb62a7c3db4ba4/addon/src/main/java/com/huntersandgates/society/commerce/CommerceService.java)
were fetched at both the head and actual PR merge ref; each pair is identical.
Their Git blob identities are recorded in `merge-source-comparisons.json`.
The current combined checkout's timber test also matches the hosted test blob
`64942fe81b1bc124ee0d18755327065d69dc259c` exactly.

## What the sources prove

The test's elapsed loop asserts exactly
`p.marketGold==999&&state.payments().isEmpty()` after a funded one-gold axe
purchase. The native city-life fixture replaces the addon services state while
retaining the existing native Hunter profiles. Its `life.settings(false,true)`
setting disables autonomous career choices, not all native or addon commerce.
[SocietyServices.tick](https://github.com/anjo7778/Hunters-and-Gates/blob/35af009d01944e8cf35a177cbaf34eb6776fdd16/addon/src/main/java/com/huntersandgates/society/SocietyServices.java)
continues to advance CommerceService, which queues native Hunter identities and
can deliver funded non-player payments. This establishes a possible competing
owner of the observed global state; it does not identify a historical buyer.

TimberService's settlement path verifies the actual native log drop, retires
the original cell, destroys the block without a duplicate ground drop, inserts
the original item, wears the original axe, lists the output, and records
professional work. That path contains no direct wallet or payment write.

The pinned **SLHS-1.0.11.jar** supplies a more direct competing wallet writer:
`HunterSocietySimulation.runCycle` calls `HunterMarketManager.runDaily`.
The daily method iterates all non-dead native Hunter profiles. For a positive
wallet it performs this assignment before later native market activity:

```java
marketGold = Math.min(
    Math.max(2000, marketValue * 2 + dailySalary * 30),
    marketGold + Math.max(20, dailySalary));
```

It initializes nonpositive wallets first, and its later native market routines
may also buy or sell. The top-up is independent of addon CommerceState payments.
Therefore, if this ordinary native daily path runs during the elapsed fixture,
the collector's fixed wallet assertion can fail even with an empty addon
payment list. This is a concrete source-level timing hazard, not a claim about
the unrecorded historical operand values.

The inspected jar SHA-256 is
`f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd`.
It matches the [35af pack lock](https://github.com/anjo7778/Hunters-and-Gates/blob/35af009d01944e8cf35a177cbaf34eb6776fdd16/pack.lock.json)
and the combined checkout's lock. `native-market-runDaily.javap.txt` preserves
the exact method disassembly; `native-wallet-bytecode-evidence.json` preserves
the jar identity and the caller/other wallet-write excerpts. Only bounded
read-only javap inspection was used; no game or native simulation was run.

## Proposed observation

The proposal changes only the shared timber fixture's failure evidence:

- Record the simulation cycle, wallet, daily salary and market value immediately
  after commissioning, and retain the previous observed cycle.
- If the existing conjunction is false, append its actual current operands,
  baseline/current/previous cycles, world/entity/elapsed ticks, native market
  counters, global payment emptiness and total count.
- Include at most 64 naturally occurring payment identities, owners, amounts and
  reasons, with `samplesTruncated` explicitly identifying omitted records.
- Include the exact purchased axe and three original output lot identities,
  owners and statuses, even if an original output changed owners.

The existing predicate remains byte-for-byte
`p.marketGold==999&&state.payments().isEmpty()`. No payment is filtered from
acceptance; no payment, profile, clock, market, navigation or harvesting state
is changed. No hook, synthetic buyer, new success path or replacement assertion
is introduced. Both existing test entry points and their timeouts remain.

If the next failure shows a cycle transition without an ownership/payment
change, that supports investigating the native daily wallet path. An original
lot's new owner or a funded sale record points to actual market activity.
Unrelated payment owners would identify the other side of the global
assertion. These distinctions should be established before choosing any
fixture-isolation or production change.

## Validation boundary

The proposal's baseline bytes match the known Git blob and source SHA-256
`2bf3652983d8063df19fc024e78f649a83f88bffa7e8eced66161f91adaf445f`.
The exact global assertion and both test entry points were retained. The three
observational edits reverse to the original bytes; the payment sample is
bounded to 64 with an explicit truncation flag. Root reviewed the passive
proposal and is responsible for compiling and including it in the next
acceptance run. This investigation does not claim the race is fixed or that
native acceptance has passed.
