package com.huntersandgates.worldgen.provider;

import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Exact persisted generation identity. A missing/changed provider must never become a random fallback. */
public record CityProviderBinding(String provider, String version, long seed, String dimension, String configurationHash) {
    public CityProviderBinding {
        if(!key(provider)||version==null||version.isBlank()||version.length()>80||!key(dimension)
                ||configurationHash==null||!configurationHash.matches("[0-9a-f]{64}"))
            throw new IllegalArgumentException("Invalid saved city provider binding");
    }
    private static boolean key(String value){return value!=null&&value.length()<=128&&value.matches("[a-z0-9_.-]+:[a-z0-9/._-]+");}
    public CompoundTag save(){
        var nbt=new CompoundTag();nbt.putInt("schema",1);nbt.putString("provider",provider);nbt.putString("version",version);
        nbt.putLong("seed",seed);nbt.putString("dimension",dimension);nbt.putString("configuration",configurationHash);return nbt;
    }
    public static CityProviderBinding load(CompoundTag nbt){
        if(!nbt.getAllKeys().equals(Set.of("schema","provider","version","seed","dimension","configuration"))
                ||!nbt.contains("schema",Tag.TAG_INT)||nbt.getInt("schema")!=1||!nbt.contains("seed",Tag.TAG_LONG)
                ||!nbt.contains("provider",Tag.TAG_STRING)||!nbt.contains("version",Tag.TAG_STRING)
                ||!nbt.contains("dimension",Tag.TAG_STRING)||!nbt.contains("configuration",Tag.TAG_STRING))
            throw new IllegalArgumentException("Unsupported/corrupt city provider binding");
        return new CityProviderBinding(nbt.getString("provider"),nbt.getString("version"),nbt.getLong("seed"),nbt.getString("dimension"),nbt.getString("configuration"));
    }
    public void requireSame(CityProviderBinding actual){
        if(!equals(actual))throw new IllegalStateException("Saved city generation provider/settings changed. Restore the recorded provider and world settings; this save cannot silently switch generators.");
    }
}
