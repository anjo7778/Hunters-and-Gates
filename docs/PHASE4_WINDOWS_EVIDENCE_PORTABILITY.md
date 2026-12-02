# Recorded save paths across evidence-verifier hosts

The Codex continuation reproduced a host-dependent diagnostic validator failure
on Windows at checkpoint `eaff6f1a4ed73986406cbca2831db970746da6dd`.
`compare_city_order_control.py` interpreted a recorded absolute Linux save path
with the verifier host's `Path`, so all five original negative controls stopped
at the path check rather than reaching their intended assertions. The recorded
path is descriptive evidence; it is never opened on the verifier machine.

The validator now recognizes an absolute POSIX or Windows path independently
of its current host. It still requires the exact direction-specific disposable
world basename, finite path length and a valid string. Relative, drive-relative,
root-relative Windows, wrong-world and NUL-containing paths are rejected. Both
protocols retain every original lifecycle, full-height block, source, runtime,
order, feature and fingerprint check. Diagnostic comparison still explicitly
does not grant city-generation acceptance.

New synthetic regressions cover Linux, Windows drive and UNC paths, plus the
invalid forms. The original five negative controls all reach and pass their
required rejection paths. The missing-capture/path traversal test is now
separate from symlink creation, so Windows lacking symlink privilege can report
that single environmental omission honestly. Only WinError1314 skips that
test; its actual symlink-rejection assertion remains unchanged on capable hosts.

The focused local run executed ten cases with zero failures/errors and one
explicit Windows symlink-privilege skip. The full initial320-case failed run is
retained. The later Git failure was subsequently reproduced with exactly two
tests: the source-mismatch test passed, then the unmodified source-set check
failed because `patch.dict(os.environ)` deleted an empty native Git configuration
value while restoring Windows' process environment. The source-mismatch test now
temporarily replaces only the mapping consulted by the verifier. It preserves
the original mismatch assertion without clearing/restoring unrelated process
variables. The strict Git check still requires exit zero and now retains stderr
on failure. Whole-suite combined-source and Linux hosted acceptance remain
required. No Minecraft generation, transport,
boarding, timetable, fare, vehicle, deadline or gameplay assertion changed.

The final local whole suite at `9366637` executed323 cases:321 passed, no
failures/errors, and two explicit Windows symlink-privilege skips. This includes
the unchanged strict Git source-set check after the source-mismatch test. Linux
hosted execution of the symlink assertions and final combined gameplay gates
remain separate requirements.
