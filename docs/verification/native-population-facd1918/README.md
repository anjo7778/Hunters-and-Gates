# Incomplete native population process — facd1918

The actual fresh process on exact clean source
`facd191825f7b52972d5620cc0cd6bb8ac41b19c` did **not** complete qualification.
The original native Java child exited with code 137 while loading the declared
scene. Gradle reported exit one. There is no final `population-fresh.json`, no
`population-fresh-stopped.json`, no normal native shutdown and no eligible
reopen. The partial world remains preserved under run label
`native-population-03` in the original runtime worktree.

The original source and compiled/runtime hashes, command, complete native log
and last progress record are retained here. The metadata query succeeded in
5.084 seconds and selected original home chunk `(76, -51)`, civic chunk
`(74, -50)` and store chunk `(80, -47)`. Their unchanged declared rectangle
`(71, -54)` through `(83, -44)` contains 143 chunks, under the 196-chunk cap.
The report retains exact original lot lower bounds and the unchanged actual
96-block doorway limit.

The last progress record was written before asynchronous scene loading and
retains a cursor of zero. Native logs subsequently show original generated
furniture/road metadata during loading, and the preserved world contains
partial scene region files. This does not establish that all 143 chunks loaded
or that any door, complete furniture, property, household, job, worker walk or
wage qualified. None is claimed.

Exit 137 alone does not establish why the process was killed. The original log
contains no Java OutOfMemoryError or crash stack. The post-exit diagnostic tool
namespace exposes no cgroup memory limit/events/current/peak files; its later
host memory snapshot is neither a baseline nor the killed process's peak.
Those limits are recorded explicitly in `post-exit-memory.json`. A subsequent
runtime attempt should preserve resource observations during loading rather
than infer an OOM from this exit code. No source, physical gate, deadline or
heap policy was changed in this run.
