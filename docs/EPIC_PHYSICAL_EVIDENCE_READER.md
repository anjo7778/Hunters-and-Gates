# Independent Epic Fight native evidence

`tools/verify_epic_physical.py` reads the original compressed schema-2 NBT
written by `NativeEpicPhysicalGameTests`, the actual native result XML, and the
retained source manifest. It does not call the Java implementation or use its
expected component or damage values as calculation inputs.

## What the reader proves

The reader reconstructs the actual attack and health attributes from their
original base, installed `RangedAttribute` range and ordered modifier maps. It
uses the original double operations for additive, base-multiplied and
total-multiplied modifiers, then checks the native sanitized cache. Transient
modifiers are included; an ordinary permanent-attribute save alone would omit
the underflow fixture's actual prerequisite.

For each real hit, original critical/readiness and native event observations
bind the attack component to the exact original input. The reader recomputes
both native float calculators, known extra definitions and parameters, their
original accumulation order, and the transported additional component. Its
component computation uses exact Python `Fraction` arithmetic rather than the
production logarithmic implementation. It allows at most eight float ULPs for
finite positive log/exp roundoff. Zero, setter erasure and retained native
results must match exact float bits. Diagnostic `fixture_expected_*` values are
only checked after that independent computation.

Original target NBT binds UUID, Health and AbsorptionAmount to the observed
owner scalars. Both Pre snapshots must agree. The reader then recomputes the
original absorption reduction and actual float health subtraction, and requires
the Post snapshot to match. It does not infer health loss by subtracting two
Python doubles. No nonzero absorption was present in the current native runs;
the report states that explicitly. The separate absorption arithmetic control
does not claim a native nonzero-absorption acceptance case.

Native skill owner, identity, stack and resource observations are checked at
all three real request boundaries. A combo may earn charge synchronously before
`requestCasting` returns. Fresh charge is therefore measured against the
original pre-request balance, after the actual hit and health settlement. Both
paid innates must consume exactly one freshly earned stack. Original animation
END records are required for completed chains; the first three native offhand
combos instead use their explicitly recorded original cancel windows.

The verifier also requires the actual later write and session observations for
refusal controls, the actual positive underflow and offhand observations, and
the original result of an unscoped reused-source hit. Missing hits and unrun
tails cannot pass. It rejects wrong NBT primitive types, UUID list/array
substitutions, duplicate keys, trailing data, concatenated gzip members,
unbounded data and linked raw evidence files.

## Source and execution boundaries

Relevant original sources must match the retained run's SHA-256 map, including
the optional hook registration, core attribute observer, policy, shared damage
normalizer and native test holder. An optional retained source snapshot can
supply older files after a later fixture correction, but every such file must
still match that run's exact recorded hash. The report names those files.

The two existing runner manifest formats are supported explicitly: `files` with
the retained base revision, or `source_files` for a working-tree diagnostic.
The latter may omit a base revision; the reader reports it as absent. A
published-commit claim still requires an exact revision. The original pinned
Epic Fight provider must have SHA-256
`8b882554cf10086398340fbdc741819ee72a801a3adce516c7f4768326a39526`.

Source binding alone is not proof that a transformed class executed. The
matching actual native XML and original hit/payment/health observations are
separate required inputs. The root runner additionally retained its full
compiled-class manifests and no-drift observations; this reader does not claim
to reconstruct compiled class bytes from Java source.

SkillContainer snapshots are ephemeral original runtime getter observations,
not SavedData or restart persistence proof. Extra order is the unchanged native
source set's iteration after its actual calculation, not an invented callback
trace. The native known callbacks are pinned and pure for these inputs. Only
the relevant original entity/item fields are validated; the reader does not
claim every unconsumed NBT field stayed unchanged.

## Execution

The default command requires all five original proof files and all five passing
native cases from the selected source freeze:

```bash
python tools/verify_epic_physical.py \
  --proof-dir /absolute/retained/native-epic-physical-proof \
  --source-manifest /absolute/retained/source.json \
  --expected-source-sha256 THE_RETAINED_MANIFEST_SHA256 \
  --repository /absolute/repository \
  --xml /absolute/retained/gametest-results.xml \
  --output /absolute/retained/verification.json
```

An explicit `--journeys PAYMENT` or other named subset verifies a separately
retained run. Its proof directory must contain exactly those requested files.
Every subset report sets `complete_five_case_acceptance` to false. A collection
of separately qualified source freezes must not be relabeled as a single fresh
combined run. `--source-snapshot /absolute/retained/sources` supplies exact
earlier source files when needed; it cannot bypass a source hash mismatch.

## Complete local five-journey acceptance

| Native journey | Actual hits | Independent original-file result |
| --- | ---: | --- |
| Original calculators and known extras | 5 | Pass, fresh combined source freeze |
| Writes, unknown extras, nested and invalid sessions | 6, plus one later unscoped native hit | Pass, fresh combined source freeze |
| Baseline underflow, same-zero refusal, fresh recovery | 3 | Pass, fresh combined source freeze |
| Original dual-weapon offhand swap and restoration | 4 | Pass, fresh combined source freeze |
| Native combo charge and one-stack innate payments | 4 | Pass, fresh combined source freeze |

The initial payment attempt remains retained as a failed, incomplete negative
control. It records stack zero before the combo, stack one after its synchronous
hit inside the request, and the actual original 2048-damage Post in connected
tick 73. The corrected attempt records `(before, after request, after hits)` as
`(0, 1, 1)`, `(1, 0, 0)`, `(0, 1, 1)`, `(1, 0, 0)` for the legacy and adopted
combo/innate pairs. This is the original owner earning and spending the charges.

All five cases now pass together from one unchanged local source/class freeze.
The default reader accepted all five untouched original NBT files against the
same actual XML and source manifest, with `complete_five_case_acceptance=true`.
Exact source, compiled-input counts, XML, archive, reader/report and individual
proof hashes are retained in `docs/EPIC_PHYSICAL_NATIVE_ACCEPTANCE.json`. The
source manifest is `bc0da38e8a81cb1c0fa1d0a275e8fbbb6965aae2897c06f1a522220a11ece5e4`;
the complete original-reader report is
`2b062416187c4872864729ac5ebea3bc534df04c9e50b0aa6f43cb69f1938fc6`.

This was a working-tree diagnostic on the retained published base, not hosted
acceptance of a new commit. The surrounding six-case process exited 1 because
the separate scouting prerequisite failed; the five Epic cases and their
independent reader passed. No complete-checkpoint success is inferred from that
process. The reader passed 79 corruption, type, source-binding and original-byte
controls.
Their golden inputs are exact small copies of the retained original native
outputs, with archive/source/compiled-manifest hashes in
`tests/fixtures/epic_physical/provenance.json`. Mutation tests change decoded
copies only. The first control run's cap-saturated coefficient mutation is
preserved in the work record; the dedicated missing-health control now also
checks its source-authored `0.1F` parameter rather than relying on a cap-insensitive
damage difference.

A subsequent reused-source check binds the actual base input to its independently
observed original `hurt` input before evaluating the calculator. Its new coherent
corruption control raises the total to **80 passing controls**. The stronger
reader also accepted all five unchanged original NBT files and original XML
from the same archive/source manifest. The supplemental receipt in
`EPIC_PHYSICAL_NATIVE_ACCEPTANCE.json` records the exact new reader and readback
hashes. This is an independent reread, with no new native execution or edited
proof bytes.
