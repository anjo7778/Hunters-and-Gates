# Acquisition test repair

Workflow 46740704554 (job 142976949556) passed production compilation and the compatibility workflow but failed compileGameTestJava because the new species fixture passed BlockPos arguments to the Minecraft 1.21.1 AABB Vec3 constructor. Convert both corners explicitly with Vec3.atLowerCornerOf.

The corrected fixture now independently exercises slime, orc and young dragon through the exact native spawn adapter. It asserts survival participant authorization, rejection of an outsider and an enrolled actor outside the instance rooms, rejection of untracked mobs even if native tags are copied, a real attributed death item drop, and no repeated payout. Production authorization now also checks the killer's physical room membership. The previous test failure was not evidence of a successful drop or physical deposit. These corrected tests, including the previously added physical deposit fixture, must execute successfully in the next CI run before any acquisition claim.

No natural spawning, automatic dungeon generation, NPC payout, release or installed pack pin changes.
