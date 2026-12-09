# Rejected focused Food compile

Source `cf3f23da30adab59927102da4a2756aee9f54214` selected the existing Food
profile with pinned Food mods. Production and city-provider compilation completed,
but the new native fixture used an unavailable two-BlockPos AABB constructor in
its cleanup volume. The compiler required Vec3 corners. The native server did
not run and zero cases executed. This is retained as a failed compilation,
not native evidence. The subsequent correction converts the identical lower
block corners to Vec3 without altering the cleanup footprint or scene bounds.

Original command, compressed log, summary and exact launcher inputs are retained.
