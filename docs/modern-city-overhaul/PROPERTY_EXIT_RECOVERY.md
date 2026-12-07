# Safe public exit after property access revocation

## Gameplay defect

The original deed enforcement remembered any collision-free authorized position, including an occupied private interior. A guest entering a purchased home replaced their own earlier public exit with a position that became invalid when access was revoked. If the small existing entrance search was obstructed, enforcement could leave the guest inside even when the same already visited public exit remained loaded and usable.

## Scope of correction

Keep the last actual safe exterior or designated public passage rather than overwriting it with any facility interior. Both recall and the original entrance search recheck the active plan's existing deed geometry and current native collision/support/fluid conditions. Do not register another property to evaluate an exit. The body's adjacent block-query chunk halo and world-border/build-height bounds are checked before the original collision checks. If neither valid destination exists, the original stationary fail-closed behavior remains; no block is changed, ticket requested, route invented or distance bound expanded. Recall remains same-level and within the original 128 blocks. The original owner/guest/rental admission, public-passage geometry, purchase and ejection authority are retained. Excluding even presently public facility interiors from the remembered exit is deliberate: their access can change later.

## Required verification

Two new native cases purchase the original deed, grant access, record a physical exterior, enter the authorized interior, obstruct all existing entrance alternatives, and revoke access. They require either return to the retained public point or denial of the obstructed recalled point until an actual entrance is cleared. Both preserve the deed/version, wallet balances, revoked permission, original forced-chunk set and collision-free final body. The fixtures use explicitly prepared disposable cells, genuine server-player deed operations and the existing native teleport owner; they are not normal commuting, natural construction, full restart, or rendered acceptance. They restore their own edited blocks. The existing property and island public-passage tests remain untouched. The Society evidence inventory now requires both new exact annotated methods; its negative control requires rejection if either is missing even with unrelated passes.

Native compilation and execution remain pending; no claim of passing the new cases. Combined acceptance, separate gameplay/construction and integration branches, original clocks and user saves remain unchanged.
