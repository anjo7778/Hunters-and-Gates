# Bounded endpoint polling proposal

This isolated source proposal removes a forced extra poll between already-completed original native FULL endpoint proofs. It composes only that method change with the independently reviewed ordinary rail-input source, preserving every other source byte. It is not a claim that the original charter was eligible or that the global journey budget will now pass.

The exact parent is `30de8150133501ccf37099611e6959dc0f5514a8`, tree `4353fbcf8ae7556c2738dd527bd769b3b775611a`, original source blob `1803b3eab60035926d7ac1efe4fe60d1ec471ff9`. The complete nontruncated remote tree independently confirms that leaf and mode. Combined source is `65cacb985a37d502887307c7e602285544ca6899`; incremental patch is `474d2d1b8ecb5eec7247e9752fe0ebcae443618e`. The source outside `explore()` remains exactly 1803, including all rail input/identity/acknowledgement behavior, AIR and ferry behavior, payment, custody, geometry, clocks and deadlines.

## Retained proof and ownership

Each server poll can validate at most four completed original endpoint proofs, and can create at most four new requests. Each request still consumes the same global `MAX_REQUESTS` budget and exact ordered queue position, uses the same native FULL invoker, and must pass the unchanged native chunk identity and FULL status checks. The fixture holds at most one of its own endpoint tickets: a completed request is released in the existing `finally` before the next request can start. An incomplete future immediately yields without calling `join`; the original pending request and its ticket remain for the next poll. Original exception cleanup and failures are preserved.

No endpoint proof is skipped, route chunk preloaded, world position changed, native clock advanced, deadline widened, or production code modified. The existing synchronous ferry endpoint method is byte-identical. At the four-completion limit, the fixture yields if work remains.

## Original observation and limits

The failed current 2be/cb7 original contains 144 consecutive charter endpoint completions over a 30-second logged step, revisiting the same 144 public-flight airport chunks in reverse endpoint order. The per-request observation median is 100 ms and sum 15,153 ms; these values include polling, not isolated generation-worker cost or exact future completion. The original method always returned after requesting even an already-completed future, then observed it in a later poll and waited again before the next request. This proposal removes that demonstrated source delay while retaining each exact request and proof.

The original failure remains global 75-minute budget expiry before a charter purchase. Its exact original hosted log is immutable blob `011e1945c1ed5b39c0fbda6a955655d4930328c3`; complete failed-original handoff is `74058f6f0d8d22d1483e6a5e653a97da763b1414`; exact 144-row enclosing excerpt is `6c08ff86298107551ad1b081bbe7054be8d4d2b9`. Those immutable identities are used because this proposed parent does not itself contain the later failed-original bundle.

Actual generation work and new runtime duration remain unmeasured. The prior open public-flight arrival also retained its native rider; it does not prove an empty, unreserved eligible charter or a remaining departure window. The separate rail-input diagnostic remains untouched. A new combined source requires the complete original runtime/strict journey gate; no compile, native run, source ref or workflow launch is performed by this proposal.

## Static verification

The portable patch was applied to an isolated exact 1803 file and reproduced combined 65cac byte-for-byte. Reverse application reproduced all 111,735 original 1803 bytes. Independently replacing the method back also reproduces the entire original source. The four-iteration cap, unchanged call arguments/assertions and exact release-before-next-request semantics received peer review. Hosted qualification remains pending.

The detailed independent method review is immutable `4b6607d9856e84fb7dff9375b661b25ecf885d13`. The final combined source and original-job wrapper review is `ecea29ab9d87729b997509dc8eed716f6606183c`; both exact reviews are included. The separately prepared workflow is root-owned; this handoff does not create a branch or launch it.
