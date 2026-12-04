# Native funds diagnostic runtime isolation

Run [47174183746](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47174183746),
job `144495415027`, passed at source `598193634fbe7c1ba06d3a10f0530d094d333bd5`.
This is compilation and reflective runtime isolation; it does not launch Minecraft
or repeat the separately recorded 846-case native result at `36cd0064`.

The actual sequence linked 161 full-profile GameTest holders, compiled and linked
102 holders with Hunter Society absent, explicitly checked the absent output for
the new funds helper and every excluded Society holder, then linked the restored
161-holder full profile. The original linker also requires exact equality between
the selected sources and compiled class output. The bounded funds helper is
excluded only when its native Society fixture is excluded.

The explicit missing-helper check occurred at 18:30:45 UTC, after the absence
linker succeeded and before the restored full profile. The final `source.json`
snapshot reports that the old absence output directory is no longer present
after restoration. That final directory snapshot is not the absence-compile proof.
The original compiler logs and the actual job-log event sequence establish it.

`original-artifact.zip` and its four members are exact original bytes. The separate
`actual-compiler-excerpt.log` retains four relevant lines from the decoded original
job log; the complete decoded log is also retained. `review-receipt.json` is a
derived independent review. The original gold failure remains unproved; this
change retains bounded observations and preserves all existing native assertions.
The later integrated source must pass its full native and optional-absence gates.
