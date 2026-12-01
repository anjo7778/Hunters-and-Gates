package com.huntersandgates.test.client;

/** Shared by the final native-block scan and executable negative controls; contains no game initialization. */
final class CitySupportColumnProof {
    interface Column {
        boolean bearingFloor(int y);
        boolean dryFullSupport(int y);
        String blockId(int y);
    }
    private CitySupportColumnProof() {}

    static int verify(int minimumY, int maximumY, int floorY, int originalAnchorY, String originalAnchorBlock, Column column) {
        if (floorY <= minimumY || floorY >= maximumY || originalAnchorY < minimumY || originalAnchorY >= floorY)
            throw new IllegalStateException("Captured native foundation bounds are invalid");
        if (!column.bearingFloor(floorY)) throw new IllegalStateException("The actual native bearing floor was removed or flooded");
        int checked = 0;
        for (int y = floorY - 1; y >= originalAnchorY; y--) {
            if (!column.dryFullSupport(y)) throw new IllegalStateException("Actual support has an air, fluid or non-bearing gap at y=" + y);
            checked++;
        }
        if (!originalAnchorBlock.equals(column.blockId(originalAnchorY)))
            throw new IllegalStateException("The original support anchor's block identity changed after native construction");
        return checked;
    }
}
