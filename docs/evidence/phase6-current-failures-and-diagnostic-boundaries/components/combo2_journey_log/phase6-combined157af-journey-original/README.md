# Current combined-source Journey: preserved original and log-only finding

The actual `157af` PR Journey job failed at **10:18:12.2078502 UTC** on the unchanged **overall fixture deadline**, while waiting for a real empty charter aircraft with open doors. Its native Java process exited 124; the strict verifier was skipped. Collector and artifact upload succeeded.

The complete original log is 5,163,158 UTF-8 bytes, including its leading BOM. Its one original request succeeded. A direct whole saved-blob readback did not return the exact full string. Forty separately saved and fully read-back chunks reconstruct the untouched original exactly; that completed before analysis. The direct whole readback is not claimed, and neither original nor whole saved-copy endpoint was retried.

The exact literal bundle preserves **all 994 logged step starts**, all six first-read timetable lines, exact terminal/upload slices and selected original source spans. Passenger flight reached its completion check at 10:17:14.210791 UTC. The charter wait started at 10:17:37.0107494 UTC, **35.1971008 seconds** before the recorded total failure. The longest logged step interval was metro-transfer leg 1 boarding, about 24 minutes 7 seconds; this is elapsed log time, not causal or CPU attribution.

The charter timetable line is its first completed native read, with one progress row. Its `final_fleet` label does not make it terminal evidence. The watchdog rewrites outer failure fields in the last completed report and writes a separate thread dump; nested values can be older. The 2,700,000 ms AIR boarding value in the timetable is distinct from the complete fixture's 4,500,000 ms total guard.

A fixed read-only archive reader is justified to preserve the full report and any retained watchdog. It will use current PR head/merge roles and unchanged bounds. No gameplay, timer, pacing, actor, ticket, geometry or authority correction is supported by the log alone. The actual canonical job does not enable the existing movement observer opt-in; any absent section must remain explicit.

Artifact metadata and upload log agree on **15927887128**, 13,365,829 bytes, SHA256 `2bf374b41e61cce1356efd6d58558699ccf52864c9bdbc1b24bcbd294d004d3a`. The original ZIP remains unrequested here; root owns any future allocation and launch.

The evidence map records exact Git identities, full UTF-8 sizes and SHA256 values. The full original's verification is explicitly via its complete chunk readbacks and reconstruction. This package does not replace skipped strict acceptance or the failed Journey result.
