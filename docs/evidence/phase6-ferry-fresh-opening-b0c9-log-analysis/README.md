# Actual b0c9 Ferry failure: saved log and source

The original failed at its unchanged first-leg native-schedule deadline. This bundle preserves every saved boarding diagnostic row (213), timetable diagnostic row (213), and first-eight preparation log row, with original line/byte bounds and hashes. The frozen timetable and exact terminal lines are retained too.

Two logged preparation sequences reached a real supported goal, actual crouched hold and positive same-vehicle closure, then recorded selected_door_or_context_changed. The sampled full-selector windows alternate vehicle A to B to A. This is evidence of discarded preparation, but the source deliberately logs only the first eight transitions; later state is unknown from this log.

The original controller stores the last eight transitions in the report, with total/omission counters, and publishes native_waits/protocol separately. The independently reviewed fixed reader handoff ff8a3a5d3600cf7978df49441724dba7e622b36c preserves the entire raw report and optional original watchdog. Root owns the single archive acquisition and hosted helper log.

No timer, native gate, platform/floor geometry, route, actor, pickup policy, or source correction is changed by this analysis. Later report interpretation must preserve the original snapshot times, caps and fallback states. This bundle supplies no native acceptance or cause transfer from a prior run.
