# Core fixture-space theorem

This source-only package binds the exact compressed formation_arena NBT, its full static decode and a complete 1,024-placement arithmetic proof. The canonical fixture is unchanged here.

The template contains all 16,384 cells: a 32 by 32 stone layer at y=0, and air at every y=1 through15 cell. Its entity list is empty. Given the explicitly stated common integer quarter-turn/translation placement of template blocks and absolutePos(16,2,16), the proposed direction toward that retained anchor keeps the observed actor body within authored air while preserving the ten-block X move and crossing the actor's original chunk.

Run `python inspect_template.py`, then `python check_geometry.py` from this directory. The first command regenerates template-decoded.json (Git blob3467b0ff36b4d61b65229ef394abaee9c8e31ea2) and the exact saved summary. The second verifies all pinned inputs and reproduces geometry-proof.json. These are pure local source/template computations, not Java, JVM or native fixture executions.

The exact native helper/StructureTemplate transform and XML assertion-coordinate mapping were not located in this scope. Their shared placement is a clearly stated model assumption. The XML prefix is not treated as an origin, and neither the actual failing collider nor runtime success is inferred. Authored air and zero template entities do not imply absence of later world changes or live entities. The original standability guard, support write/restoration, actors, bounds and deadlines must remain authoritative.

The failed UTF-8 source read and the distinct successful supported base64 immutable source response are both retained. No native original endpoint or archive was acquired for this work. The complete decoded JSON is deterministic intermediate output, not a separately asserted saved Git object.
