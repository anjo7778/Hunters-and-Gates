package com.huntersandgates.equipment;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/** Small per-player, world-tick cooldown for finite charge artifacts. */
public final class ArtifactCooldowns {
    // NeoForge's persisted player compound is carried through player cloning.
    // Other mods' persisted data and unrelated artifact keys are retained.
    private static final String PERSISTED="PlayerPersisted";
    private static final String COOLDOWNS="huntersgates_artifact_cooldowns";
    private static final long INVALID=Long.MAX_VALUE;
    public static final String REGENERATION_RING="regeneration_ring";
    public static final String GUARDIAN_PENDANT="guardian_pendant";
    public static final String PHANTOM_CLOAK="phantom_cloak";
    public static final String MANA_HEART="mana_heart";
    private static boolean supported(String key){return REGENERATION_RING.equals(key)||GUARDIAN_PENDANT.equals(key)||PHANTOM_CLOAK.equals(key)||MANA_HEART.equals(key)||CatalogArtifactContent.supportsCooldown(key);}
    private static CompoundTag get(CompoundTag root){
        if(root.contains(PERSISTED)&&!root.contains(PERSISTED,Tag.TAG_COMPOUND))return null;
        var p=root.getCompound(PERSISTED);
        if(p.contains(COOLDOWNS)&&!p.contains(COOLDOWNS,Tag.TAG_COMPOUND))return null;
        return p.getCompound(COOLDOWNS);
    }
    public static long remaining(CompoundTag root,String key,long now){
        if(root==null||!supported(key)||now<0)return INVALID;
        var data=get(root);if(data==null)return INVALID;
        if(!data.contains(key))return 0;
        if(!data.contains(key,Tag.TAG_LONG))return INVALID;
        long expires=data.getLong(key);
        if(expires<0)return INVALID;
        return expires<=now?0:expires-now;
    }
    private static boolean serverThread(ServerPlayer player){
        return player!=null&&player.getServer()!=null&&player.getServer().isSameThread();
    }
    private static long now(ServerPlayer player){return player.getServer().overworld().getGameTime();}
    public static long remaining(ServerPlayer player,String key){
        return serverThread(player)?remaining(player.getPersistentData(),key,now(player)):INVALID;
    }
    /** Reserve before applying the native effect; an unsuccessful effect rolls back the same reservation. */
    public static long tryStart(ServerPlayer player,String key,int duration){
        if(!serverThread(player)||duration<1||duration>3600)return -1;
        var root=player.getPersistentData();long now=now(player);
        if(remaining(root,key,now)!=0||now>Long.MAX_VALUE-duration)return -1;
        long expires=now+duration;
        var persisted=root.getCompound(PERSISTED);var cooldowns=persisted.getCompound(COOLDOWNS);
        cooldowns.putLong(key,expires);persisted.put(COOLDOWNS,cooldowns);root.put(PERSISTED,persisted);
        return expires;
    }
    public static void rollback(ServerPlayer player,String key,long token){
        if(!serverThread(player)||!supported(key)||token<0)return;
        var data=get(player.getPersistentData());
        if(data!=null&&data.contains(key,Tag.TAG_LONG)&&data.getLong(key)==token)data.remove(key);
    }
    private ArtifactCooldowns(){}
}
