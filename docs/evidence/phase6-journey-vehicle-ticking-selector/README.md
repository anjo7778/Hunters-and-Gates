# Journey vehicle-ticking hook: exact pinned selector and capture review

Result: CLEAR for the descriptor-pattern API route, with named-development-runtime and actual-application limits. This is static source/API analysis. No Java, Mixin factory, Minecraft, original log endpoint, archive acquisition, or repository ref was executed or changed.

## Evidence binding

The already-preserved original Journey log 865326ece447969faee1ac0250bf1d2be59363a2 announces Sponge Mixin 0.8.7 from Fabric artifact 0.16.4+mixin.0.8.7 at line 1128, and MixinExtras 0.5.5 at line 1166. Fresh primary Git tag metadata resolves those exact release names to FabricMC/Mixin commit 5c563d94c8612b8cdaa876dc6c7b47d51cd59b97 and LlamaLad7/MixinExtras commit b78912113b5b037dfd27d4b651231fd6895243bb.

All 15 relevant primary Java files were fetched by those immutable commit refs and individually rehashed. Their complete original contents, URLs and identities are retained in ed009c50d3e9fbbe15db74d20eba498d7eea330d. This links announced versions to released primary source; it is not a byte-for-byte extraction or disassembly of the installed runtime JARs.

Exact regenerated ServerLevel source 8ea26a88f5885242ee58dd0bfa5c877827b977b0 is 77,451 bytes. Map49d5bd04447bb45ca6b6dc24b0b3b4acf32f2513 independently binds this complete member to its historical size and SHA256 (8d1086b8e63b11d340853e7595a63f2f27edc0d690311c9a0d46d5098eb21925). This is an individual historical member match from the regenerated archive, not recovery of the required whole historical archive; it is not a member of the later12-source map73639ab3ecc2c337bfc7eb56a8cd8be19422b40d. Literal source/log selections, with complete-source identities and UTF-8 byte/line offsets, are a978c2239c5b439a87da86af673b19810dd9e6c9. Reproducible static checker 7c9c1e755d29e1dc268630b485e23c524fa066bd and proof 6531aee478a78af1403c320a344a193eac09e513 pass 216 text/hash/bound checks. They do not compile or apply an injection.

## Why method=tick or a guessed lambda name is inappropriate

The original eligibility call is inside the Consumer passed to entityTickList.forEach at ServerLevel400–426. A Java lambda is compiled into a separate method body; its synthetic name and captured-parameter order are not present in the retained source. Merely selecting tick cannot assert that the nested invocation is selected. Pinned TargetSelectors.find() invokes findRootTargets(), while findNestedTargets() is commented out. A chained nested selector must not be presented as supported by this path.

The retained source explicitly declares ProfilerFiller profilerfiller and TickRateManager tickratemanager at334/336; imports identify net.minecraft.util.profiling.ProfilerFiller and net.minecraft.world.TickRateManager. Both are used inside the same Consumer, whose supplied element is Entity. Those type facts support a descriptor-shape selector without inventing a captured-argument order, local slot, or synthetic method name.

## Supported selector route and required narrowing

Pinned TargetSelector393–402 routes a selector ending in '/' to MemberMatcher. MemberMatcher accepts a desc=/.../ component, compiles it with java.util.regex.Pattern, returns unlimited maximum matches, and performs a regex find against the method descriptor. Anchors are therefore intentional. Its configure method keeps this same matcher, including during the permissive pass.

A descriptor-only MemberInfo without a quantifier is different: SELECT_MEMBER changes its default quantifier to SINGLE. It can stop at the first matching method, so it is not the recommended route when the complete captured descriptor/order is unknown.

The initially considered broad void-plus-Entity descriptor is sufficient to identify the source's range invocation among its two source callsites, but is insufficient as the shared selector for isRemoved. ServerLevel.tickPassenger(Entity, Entity) at784 is also a void method with Entity parameters and has another isRemoved invocation at785. Broad selection would add a fourth site or fail the implicit Local capture on two Entity parameters. This concrete conflict was sent to the source author before freeze.

The proposed stricter descriptor pattern requires the two declared captured types in any order, one Entity descriptor occurrence, a non-array Entity at the selected occurrence, and void return. Runtime selector text:

```text
desc=/^(?=\([^)]*Lnet\/minecraft\/world\/TickRateManager;)(?=\([^)]*Lnet\/minecraft\/util\/profiling\/ProfilerFiller;)(?!\([^)]*Lnet\/minecraft\/world\/entity\/Entity;[^)]*Lnet\/minecraft\/world\/entity\/Entity;)\([^)]*(?<!\[)Lnet\/minecraft\/world\/entity\/Entity;[^)]*\)V$/
```

The equivalent Java annotation string literal (all backslashes doubled; embedded slash delimiters escaped) is:

```java
"desc=/^(?=\\([^)]*Lnet\\/minecraft\\/world\\/TickRateManager;)(?=\\([^)]*Lnet\\/minecraft\\/util\\/profiling\\/ProfilerFiller;)(?!\\([^)]*Lnet\\/minecraft\\/world\\/entity\\/Entity;[^)]*Lnet\\/minecraft\\/world\\/entity\\/Entity;)\\([^)]*(?<!\\[)Lnet\\/minecraft\\/world\\/entity\\/Entity;[^)]*\\)V$/"
```

This is a source-derived shape, not a claim that the installed lambda descriptor has already been inspected. It intentionally rejects the two-Entity tickPassenger shape and the Boolean BlockPos isPositionEntityTicking method. Exact release-source MemberMatcher passes these lookaheads/lookbehind to Java Pattern. The Java21 primary API documents those constructs and Java string escaping: https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/regex/Pattern.html . No Java regex or Mixin runtime was executed here.

Use this as a descriptor-only pattern; no guessed name selector is needed. Pinned MemberMatcher explicitly says pattern selectors are not remappable and are unsuitable for obfuscated environments. The proposed diagnostic is limited to the named development runtime and must preserve the appropriate remap=false boundary. It is not a general production-obfuscation solution.

## Original site count and argument capture

Use exact native invocation owner/name/descriptor for each operation. The range call is Lnet/minecraft/server/level/DistanceManager;inEntityTickingRange(J)Z. The narrow source body contains one range, one shouldDiscardEntity and one isEntityFrozen instruction site, plus three isRemoved instruction sites (initial subject, optional carrier, final subject). For isRemoved, source-author intent is to preserve all three calls and record only calls whose actual receiver equals the original Entity argument; this is not an ordinal-selected first call. Each operation's original receiver, arguments, return and exception must be forwarded unchanged exactly once.

require=1/allow=1 for each single instruction target, and require=3/allow=3 for the three-site isRemoved target, are aggregate injection-application constraints across the methods selected by that injector. They do not mean an operation executes once or three times per tick. Original guards can skip later instructions, and a selected method can run many times. No @At ordinal truncation should hide unexpected duplicate sites.

Pinned InjectionInfo computes maximum from allow and required counts and refuses both under- and over-injection. MixinExtrasLateInjectionInfo pre-counts all selected target nodes, queues late injection, and delegates latePostInject to the same aggregate check. LateInjectionApplicatorExtension invokes both queued stages. Preparation or later injection failures still fail application. These checks provide a fail-closed application gate; no successful installed application is claimed.

Use a static WrapOperation handler. TargetSelectors permits a static handler to consider both static and instance methods, whereas a nonstatic multi-target handler filters static methods. WrapOperationInjector calls checkTargetModifiers(target,false), which permits static handlers in either target kind. This avoids asserting lambda staticness and avoids capturing a compiler-specific this. An outer original ServerLevel.tick owner scope, forwarded once with finally cleanup, can provide world/thread identity independently; its actual implementation still needs peer review.

Plain @Local(argsOnly=true) Entity is an immutable local value capture, not LocalRef. LocalVariableDiscriminator constructs its args-only context from target.arguments, excludes method-body locals, and requires exactly one exact-type Entity parameter. Zero or multiple matches throw. LocalSugarApplicator loads that argument slot without writing back. No argument ordinal, index, debug name, or order is assumed. The optional carrier Entity local inside the lambda is excluded from this argument-only lookup.

## Remaining limits

EntityTickList.java is absent from the retained set, so this review does not authorize replacing/wrapping an unknown Consumer implementation. The supported hook observes the source-grounded native operation inside the matched original method.

Actual compiler capture layout, transformed class selection, mapping namespace and successful Mixin application remain hosted validation gates. The pattern is designed to refuse a different layout, not to fabricate an observation. No claim is made that a missing diagnostic means a native predicate was false. All actual callback observations must retain exact actor/world/thread and original receiver identity, source caps, omitted/error states, and original control flow.
