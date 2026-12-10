package com.huntersandgates.cityprovider;

/** Read-only extension of the already bound immutable construction mask. No alternate global registration. */
public interface GeographicConstructionPolicy {
    boolean geographic();
    /** Existing immutable admitted country/city identity; unknown is denied, never rectangular fallback. */
    default int siteKey(int chunkX,int chunkZ){return -1;}
}
