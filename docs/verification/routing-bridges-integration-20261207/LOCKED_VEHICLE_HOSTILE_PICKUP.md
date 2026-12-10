# Locked native vehicles reject unkeyed hostile pickup

The rendered journey at candidate `d654d9104dec9d8916345778f0d7a9c42b06df2f`,
checkout `2dc9ac8215487b6e5dea2bea21447c2ce368130e`, failed after 578 checks
and 26 captures in Powers run 48135166341, job 147722318817. The original
independent verifier correctly rejected the client's failed result even though
the Gradle client process returned zero.

The bounded same-call garage observation identifies one actual
`slrdungeons:kobold_shaman` aboard the locked, player-owned city bus.
The exact original owner/registration/body and authorized garage all matched.
Player distance squared was 50 (limit 144); garage distance squared was 25.25
(limit 1024); garage access succeeded. The sole failed storage predicate was
one passenger. Artifact 16208923500 retains the original result, framebuffer
and observations with archive SHA-256
`0dfbb65681c035895422d73a87c9f39bbeefa78fb0d6312d0a21dc85037d67e8`.

The server's actual native mount event now checks hostile `Enemy` pickup into
an exactly registered Automobility body against the existing locked-vehicle
key ledger and native Society clock. This closes automatic pickup's bypass
of the player interaction guard. Explicit keys authorize the exact body;
unlocked vehicles retain their existing public-use policy. Ordinary unmanaged
Automobility vehicles and the existing friendly NPC boarding paths retain
their native behavior. Storage continues to require every occupant to leave
before capturing and retiring the original components and inventory.

The existing original paid-vehicle ownership test adds actual native controls
using the same pinned Kobold type. It fails before this guard at the locked
unkeyed mount assertion, then passes afterward. The same original case also
checks actual owner mounting, named-key grant/revocation, unlocked and
unmanaged native mounting, and storage refusal for actual occupants. Its
original funded purchase, cargo, wear, odometer, guild transfer, gold
conservation, native body identity and 320-tick bound remain mandatory.
There is no synthetic mount-event post or fabricated success callback.

On the tested patch, all 1,487 fresh JVM tests and the strengthened original
native ownership case pass, with production/client/native compilation.
This is component evidence; the complete original native profiles, rendered
journey and same-world save/reopen still must pass on the final hosted source.
The original acceptance collectors and readers are unchanged.
