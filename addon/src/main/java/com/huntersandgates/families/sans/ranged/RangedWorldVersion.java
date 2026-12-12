package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.progression.SharedProgressionAdoption;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Version metadata in the existing world power-policy owner. No actor stage,
 * permission, migration, native stat or resource is granted by this decoder.
 * Schema2 is written by guarded offline ranged adoption or authenticated
 * fresh Alpha2 creation. Older schema1 builds quarantine the complete original
 * world policy on downgrade; reopening an existing world never adopts it.
 * Shared progression keeps its own version1 and original network codec. */
public final class RangedWorldVersion {
    public static final int LEGACY_POLICY_SCHEMA=1,RANGED_POLICY_SCHEMA=2,VERSION=1;
    public static final String KEY="sans_ranged_version";
    private RangedWorldVersion() {}
    public static int read(CompoundTag data){
        if(data==null||!data.contains("schema",Tag.TAG_INT))
            throw new IllegalArgumentException("Missing original world policy schema");
        int schema=data.getInt("schema");
        if(schema!=LEGACY_POLICY_SCHEMA&&schema!=RANGED_POLICY_SCHEMA)
            throw new IllegalArgumentException("Unknown world policy schema; preserve original data");
        if(data.contains(KEY)&&!data.contains(KEY,Tag.TAG_INT))
            throw new IllegalArgumentException("Malformed ranged adoption version");
        int version=data.contains(KEY)?data.getInt(KEY):0;
        if(version<0||version>VERSION)
            throw new IllegalArgumentException("Unknown ranged adoption version; preserve original data");
        if(schema==LEGACY_POLICY_SCHEMA){
            if(version!=0)throw new IllegalArgumentException("Ranged adoption requires its complete schema2 record");
            SharedProgressionAdoption.version(data);
            return 0;
        }
        if(version!=VERSION||SharedProgressionAdoption.version(data)!=1)
            throw new IllegalArgumentException("Ranged adoption requires persisted shared progression1");
        return VERSION;
    }
}
