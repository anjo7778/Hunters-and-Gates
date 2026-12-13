package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.immersion.ManaPerceptionPolicy;
import java.util.Optional;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/** Character-owned emission preference, not an identity, invisibility effect,
 * AI target reset or permission to forget an actual earlier witness. The
 * existing perception owner still requires the real visible nearby body. */
public final class RangedPresence {
    public enum Mode { CONCEALED,NATURAL,UNRESTRICTED }
    private static final String KEY="huntersgates:ranged_presence";
    private RangedPresence(){}
    public static ManaPerceptionPolicy.Signal signal(Mode mode,boolean actualCombat){
        if(mode==null||mode==Mode.CONCEALED||mode==Mode.NATURAL&&!actualCombat)return ManaPerceptionPolicy.Signal.NONE;
        return mode==Mode.UNRESTRICTED?ManaPerceptionPolicy.Signal.STRONG:ManaPerceptionPolicy.Signal.INDETERMINATE;
    }
    private static boolean eligible(ServerPlayer owner){return owner!=null&&owner.server.isSameThread()&&owner.isAlive()&&!owner.isRemoved()
            &&!owner.isCreative()&&!owner.isSpectator()&&RangedJobTrial.adopted(owner)&&RangedJobTrial.completedNativeJob(owner);}
    public static Optional<Mode> read(ServerPlayer owner){
        if(JudgmentAwakening.awakened(owner))return Optional.of(JudgmentControl.presence(JudgmentControl.mode(owner)));
        if(!eligible(owner))return Optional.empty();var root=owner.getPersistentData();
        if(root.contains("PlayerPersisted")&&!root.contains("PlayerPersisted",Tag.TAG_COMPOUND))return Optional.empty();
        var persisted=root.getCompound("PlayerPersisted");if(!persisted.contains(KEY))return Optional.of(Mode.NATURAL);
        if(!persisted.contains(KEY,Tag.TAG_COMPOUND))return Optional.empty();var saved=persisted.getCompound(KEY);
        if(saved.size()!=2||!saved.contains("schema",Tag.TAG_INT)||saved.getInt("schema")!=1||!saved.contains("mode",Tag.TAG_STRING))return Optional.empty();
        try{return Optional.of(Mode.valueOf(saved.getString("mode")));}catch(IllegalArgumentException invalid){return Optional.empty();}
    }
    public static Optional<Mode> cycle(ServerPlayer owner){
        if(JudgmentAwakening.awakened(owner)){
            var next=JudgmentControl.nextMode(JudgmentControl.mode(owner));
            return JudgmentControl.select(owner,next)==1?Optional.of(JudgmentControl.presence(next)):Optional.empty();
        }
        var old=read(owner).orElse(null);if(old==null)return Optional.empty();var next=Mode.values()[(old.ordinal()+1)%Mode.values().length];
        var data=new CompoundTag();data.putInt("schema",1);data.putString("mode",next.name());
        var persisted=owner.getPersistentData().getCompound("PlayerPersisted");persisted.put(KEY,data);owner.getPersistentData().put("PlayerPersisted",persisted);
        return Optional.of(next);
    }
    private static boolean actualCombat(ServerPlayer owner){
        int now=owner.tickCount;
        var attacker=owner.getLastHurtByMob();int hit=owner.getLastHurtByMobTimestamp();
        if(attacker!=null&&attacker.isAlive()&&attacker.level()==owner.level()&&now>=hit&&now-hit<100)return true;
        var target=owner.getLastHurtMob();int attack=owner.getLastHurtMobTimestamp();
        if(target!=null&&target.isAlive()&&target.level()==owner.level()&&now>=attack&&now-attack<100)return true;
        return RangedManifestationController.observedIntensity(owner).isPresent();
    }
    /** Empty means this observer should use the existing non-ranged policy.
     * Malformed ranged settings preserve privacy without rewriting the save. */
    public static Optional<ManaPerceptionPolicy.Signal> forVisibleWitness(ServerPlayer owner){
        var mode=read(owner);
        if(mode.isEmpty()&&!eligible(owner))return Optional.empty();
        return Optional.of(signal(mode.orElse(null),actualCombat(owner)));
    }
    /** Cosmetic pose witnesses share the same Association or legacy Job presence policy. */
    public static boolean visible(ServerPlayer owner,ServerPlayer viewer){
        if(owner==null||!owner.server.isSameThread())return false;
        if(owner==viewer)return true;
        if(viewer==null||viewer.level()!=owner.level()||!viewer.isAlive()||viewer.isRemoved()||viewer.isSpectator()
                ||viewer.isSleeping()||owner.isInvisibleTo(viewer)||owner.isInvisible()||owner.isSleeping()
                ||!owner.broadcastToPlayer(viewer)||com.huntersandgates.platform.PowerOperations.suppressed(owner)
                ||com.huntersandgates.tournament.TournamentSuppression.limited(owner))return false;
        var mode=read(owner).orElse(null);
        if(mode==null||mode==Mode.CONCEALED||mode==Mode.NATURAL&&!actualCombat(owner))return false;
        var toward=owner.getEyePosition().subtract(viewer.getEyePosition());
        double squared=toward.lengthSqr();
        if(!Double.isFinite(squared)||squared>32*32||squared<1e-6||viewer.getLookAngle().dot(toward.normalize())<.5)return false;
        return RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().minmax(viewer.getBoundingBox()),128)
                &&PowerCombat.hasLoadedLineOfSight(viewer,owner);
    }
}
