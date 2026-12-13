package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.power.PowerCombat;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/** A cosmetic disclosure preference. It never changes collision, targeting,
 * ability eligibility, actual visible attacks or another player's records. */
public final class RangedPresence {
    private static final String ROOT="PlayerPersisted",KEY="huntersgates_sans_presence_v1";
    enum Mode { NATURAL,CONCEALED,UNRESTRICTED }
    private RangedPresence(){}
    private static Mode read(ServerPlayer owner){
        var data=owner.getPersistentData();
        if(data.contains(ROOT)&&!data.contains(ROOT,Tag.TAG_COMPOUND))return null;
        var saved=data.getCompound(ROOT);
        if(!saved.contains(KEY))return Mode.NATURAL;
        if(!saved.contains(KEY,Tag.TAG_STRING))return null;
        return switch(saved.getString(KEY)){
            case "NATURAL"->Mode.NATURAL;
            case "CONCEALED"->Mode.CONCEALED;
            case "UNRESTRICTED"->Mode.UNRESTRICTED;
            default->null;
        };
    }
    static String cycle(ServerPlayer owner){
        if(!RangedSovereignResistance.active(owner))return "Presence unlocks after Soul Warden Job Change.";
        var previous=read(owner);
        if(previous==null)return "Presence is concealed. The saved setting is unreadable and was left untouched.";
        var next=switch(previous){
            case NATURAL->Mode.CONCEALED;
            case CONCEALED->Mode.UNRESTRICTED;
            case UNRESTRICTED->Mode.NATURAL;
        };
        var saved=owner.getPersistentData().getCompound(ROOT).copy();
        saved.putString(KEY,next.name());owner.getPersistentData().put(ROOT,saved);
        return switch(next){
            case NATURAL->"Natural presence. Visible eye effects appear to witnesses during combat.";
            case CONCEALED->"Presence concealed. Eye effects are private. Your attacks remain visible.";
            case UNRESTRICTED->"Unrestricted presence. Nearby witnesses can see enabled eye effects outside combat.";
        };
    }
    public static boolean visible(ServerPlayer owner,ServerPlayer viewer){
        if(owner==viewer)return true;
        if(JudgmentControl.concealed(owner))return false;
        if(viewer==null||viewer.level()!=owner.level()||!viewer.isAlive()||viewer.isRemoved()||viewer.isSpectator()
                ||viewer.isSleeping()||owner.isInvisibleTo(viewer)||owner.isInvisible()||owner.isSleeping()
                ||!owner.broadcastToPlayer(viewer)||!RangedSovereignResistance.active(owner))return false;
        var mode=read(owner);
        if(mode==null||mode==Mode.CONCEALED||mode==Mode.NATURAL&&!RangedCombatRuntime.recentCombat(owner))return false;
        var toward=owner.getEyePosition().subtract(viewer.getEyePosition());
        double squared=toward.lengthSqr();
        if(!Double.isFinite(squared)||squared>32*32||squared<1e-6||viewer.getLookAngle().dot(toward.normalize())<.5)return false;
        return RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().minmax(viewer.getBoundingBox()),128)
                &&PowerCombat.hasLoadedLineOfSight(viewer,owner);
    }
}
