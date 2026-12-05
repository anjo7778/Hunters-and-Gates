# Original dungeon position loading

The pinned Solo Leveling: Reawakening 1.3.3 `DungeonInstanceSavedData`
writer stores positions through Minecraft's `NbtUtils.writeBlockPos`, which
produces an NBT integer array (type 11). Its private `readPosition` checks
for a compound (type 10) before calling `NbtUtils.readBlockPos`. Consequently,
the original loader silently drops positions written by its own writer.
This affects starts, exits, rooms, occupied volumes and encounter markers.

The Adaptive practice native journey exposed the defect when its strict
whole-instance comparison quarantined a freshly saved original instance.
A separate read-only probe of the pinned original JAR reproduced the loss
without any addon loader, test stub or rewritten source data. The original
compressed file had SHA-256
`02992581aab757172f92396e0600a236c2de12d8e5ba15c7985ab0df80c80aea`.
Its legal arena coordinates were around `(24000, 80, 24000)`.

`NativeDungeonPositionLoadMixin` changes exactly the expected tag-type
argument at that original method's single `CompoundTag.contains` call.
It requires the pinned compound guard and exactly one injection target.
The original parser, three-integer length requirement, coordinate bounds,
schema, ownership and sanitization remain authoritative. No saved data is
rebased or rewritten to make a comparison pass. Adaptive admission keeps
its strict whole-instance check and malformed/future-record quarantine.

`originalDungeonPositionReaderRetainsWrittenArraysAndRejectsMalformedCoordinates`
executes the actual loaded original method, checking its own writer's
values, the original boundary coordinates, malformed lengths, out-of-range
coordinates, absent fields and foreign types. The practice journey also
reopens an actual original instance file and must retain its full original
rooms, encounters, identity and frozen admission before combat continues.
Runtime acceptance is reported separately from the source correction.
