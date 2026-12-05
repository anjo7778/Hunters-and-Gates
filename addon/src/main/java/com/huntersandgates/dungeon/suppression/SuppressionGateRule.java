package com.huntersandgates.dungeon.suppression;

/** Versioned, finite rule. No stat, equipment, damage, payment or reward owner. */
public final class SuppressionGateRule {
    public static final String ID = "huntersgates:ashglass_vault_v1";
    public static final String DIMENSION = "sololeveling:dungeon_dimension_d";
    public static final String STRUCTURE = "huntersgates:gates/ashglass_vault_v1";
    public static final int SIZE_X = 21, SIZE_Y = 8, SIZE_Z = 23;
    public static final int LEVEL = 22;
    public static final String DESCRIPTION = "Ashglass Vault v1: Fire and Storm suppression. New Fire/Lightning addon powers and original Fire/Storm mage spells are unavailable inside the native room. Weapons, other disciplines, original combat rewards and emergency escape remain available. Skills become available after actual exit; spent resources are not refunded.";
    private SuppressionGateRule() {}

    public static boolean blockedFamily(String family) { return "fire".equals(family) || "lightning".equals(family); }

    /** Integer native room bounds are inclusive; physical occupancy is half-open at the outer block edge. */
    public record Room(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        public boolean valid() {
            return Math.abs((long) minX) <= 30_000_000 && Math.abs((long) maxX) <= 30_000_000
                    && Math.abs((long) minZ) <= 30_000_000 && Math.abs((long) maxZ) <= 30_000_000
                    && minY >= -2048 && maxY <= 2047
                    && (long) maxX - minX + 1 == SIZE_X && (long) maxY - minY + 1 == SIZE_Y
                    && (long) maxZ - minZ + 1 == SIZE_Z;
        }
        public boolean contains(double x, double y, double z) {
            return valid() && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                    && x >= minX && x < (double) maxX + 1 && y >= minY && y < (double) maxY + 1
                    && z >= minZ && z < (double) maxZ + 1;
        }
    }

    /** Ephemeral shared source lifetime. Narrowed leases share this same one-way observation. */
    public static final class ObservedDenial {
        private boolean denied;
        public boolean observe(boolean currentlyAllowed) {
            if (!currentlyAllowed) denied = true;
            return !denied;
        }
        public boolean denied() { return denied; }
    }
}
