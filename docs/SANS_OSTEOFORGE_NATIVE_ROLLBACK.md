# Osteoforge — immediate native rollback candidate

The read-only native capture at 98f0dae1 passed the pinned hosted server
build, including 242 JVM, 500 full-pack Minecraft and 296 without-Society
tests. The hosted merge checkout ffdbfd229d0d0aea8242ff9bd8e66258e2f62047
has no file differences from 98f0dae1. Its graphical run is separate.

This follow-up implements a bounded decoder for the exact captured wire
format and a one-use native rollback token bound to the original server
player object, world, cast session, tick, selected slot, item components,
form, and captured state. Only idle native slots are accepted. It does
not accept network-supplied bytes, grant an item, charge mana, or resume a
previous session. It is intentionally an immediate recovery primitive, not
the longer-lived dormant-form store.

Both target containers and all registered native key codecs are preflighted
before mutation. Native consumption and stack synchronization, native
replacement cooldown packets, and independently decoded data-key values
are used; the result must exactly match the original captured bytes.
A partial failure reports RETIRE_REQUIRED to the future custody owner,
never a successful restore. The original weapon must already be back in
the same selected slot with the same item components.

Java 21 compilation and execution of the dependency-free decoder and
checks passed 1,122 assertions locally. Exact source blob IDs:
18a191bbe077057c2cfa7a1d65e466644e2e9593 and
872692761280583500dfb3a5395c5ea74dc40143.

The native Agony fixture seeds nondefault native container state, changes
the held original weapon to Staff and back using the ordinary player update,
then requires an exact restore and single-use rejection without changing
mana or equipment. This is not proof of earned combat charges. Native
compilation and execution of the new restore code and rendered client
synchronization have not yet been verified. Upstream Epic Fight 1.21.1 API
signatures were reviewed; the exact pinned binaries are available through CI,
not in the local container.

Still required: exact WoM elapsed timer policy for returning dormant forms,
real Moonless Recto/Verso transitions, Staff-native resource behavior, the
paid custody/manifestation owner and controls, cleanup, animations and
complete gameplay/client acceptance. No playable Osteoforge skill is enabled.
