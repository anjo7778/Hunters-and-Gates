# Facility readiness local preflight

These are the original local compile, verifier, and static review outputs for
candidate `dec80218413affa2ec44d0d77c2bc55fb389bb73`, based on
`c06c855fe504dd147797d0734e96931e8edc6443`. The correction and its limits are
explained in [PHASE7_FACILITY_CAPTURE_READINESS.md](../../PHASE7_FACILITY_CAPTURE_READINESS.md).

- `compile-client-system-jre-failed.log` retains the initial environment failure:
  the system Java installation did not provide a compiler. It is not a native
  test failure and is not counted as passing evidence.
- `compile-client-jdk21.log` retains the full-profile compile using the available
  pinned JDK 21. `compile-client-native-completion.log` is the final successful
  compile after adding observation of the original native rebuild future.
- `modern-verifier-tests.log` retains the original 51 passing modern evidence and
  journey verifier tests, including 37 additional negative readiness controls.
- `native-completion-carrier-javap.txt` is a local class inspection, not proof of
  native runtime mixin application.
- `review-receipt.json` binds the candidate source hashes, unchanged original
  assertion counts, and explicit pending native/rendered gates.
- `files.json` records exact bytes and SHA-256 for all six retained original files.

No original rendered journey was run for this preflight. Native mixin application,
all original facility frames, the complete journey, same-world reopening, and
independent image review remain required on the integrated candidate. These logs
must not be described as rendered facility acceptance.
