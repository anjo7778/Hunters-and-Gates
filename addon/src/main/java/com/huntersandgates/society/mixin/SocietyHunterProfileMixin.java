package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerMigration;
import com.huntersandgates.society.NativePowerStorage;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Stores the extension in the native character record, independent of its entity. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.data.SocietyHunterProfile", remap = false)
public abstract class SocietyHunterProfileMixin implements NativeGrowthCarrier, com.huntersandgates.monster.NativeWithdrawalCarrier,
        com.huntersandgates.monster.intelligence.hunter.NativeHunterKnowledgeCarrier {
    @Unique private com.huntersandgates.monster.intelligence.hunter.HunterKnowledge huntersgates$monsterKnowledge;
    @Unique private Tag huntersgates$quarantinedMonsterKnowledge;
    @Override public com.huntersandgates.monster.intelligence.hunter.HunterKnowledge hg$getMonsterKnowledge(){return huntersgates$monsterKnowledge;}
    @Override public void hg$setMonsterKnowledge(com.huntersandgates.monster.intelligence.hunter.HunterKnowledge value){huntersgates$monsterKnowledge=value;}
    @Override public Tag hg$getQuarantinedMonsterKnowledge(){return huntersgates$quarantinedMonsterKnowledge;}
    @Override public void hg$setQuarantinedMonsterKnowledge(Tag value){huntersgates$quarantinedMonsterKnowledge=value;}
    @Unique private Tag huntersgates$withdrawal;
    @Override public Tag hg$getWithdrawal(){return huntersgates$withdrawal;}
    @Override public void hg$setWithdrawal(Tag value){huntersgates$withdrawal=value==null?null:value.copy();}

    @Inject(method={"isAvailable()Z","isOperationallyIdle()Z"},at=@At("HEAD"),cancellable=true)
    private void huntersgates$holdWithdrawn(CallbackInfoReturnable<Boolean> callback){
        if(huntersgates$withdrawal!=null)callback.setReturnValue(false);
    }
    @Unique
    private NativeGrowthState huntersgates$growth;

    @Unique
    private Tag huntersgates$quarantinedGrowth;

    @Unique
    private NativePowerState huntersgates$powers;

    @Unique
    private NativePowerMigration huntersgates$pendingPowers;

    @Unique
    private Tag huntersgates$quarantinedPowers;

    @Unique private com.huntersandgates.society.NativeMonarchState huntersgates$monarch;
    @Unique private Tag huntersgates$quarantinedMonarch;
    @Override public com.huntersandgates.society.NativeMonarchState hg$getMonarch(){return huntersgates$monarch;}
    @Override public void hg$setMonarch(com.huntersandgates.society.NativeMonarchState state){huntersgates$monarch=state;}
    @Override public Tag hg$getQuarantinedMonarch(){return huntersgates$quarantinedMonarch;}
    @Override public void hg$setQuarantinedMonarch(Tag tag){huntersgates$quarantinedMonarch=tag==null?null:tag.copy();}

    @Override
    public NativeGrowthState hg$getGrowth() {
        return huntersgates$growth;
    }

    @Override
    public void hg$setGrowth(NativeGrowthState growth) {
        huntersgates$growth = growth;
    }

    @Override
    public Tag hg$getQuarantinedGrowth() {
        return huntersgates$quarantinedGrowth;
    }

    @Override
    public void hg$setQuarantinedGrowth(Tag tag) {
        huntersgates$quarantinedGrowth = tag;
    }

    @Override
    public NativePowerState hg$getPowers() { return huntersgates$powers; }

    @Override
    public void hg$setPowers(NativePowerState powers) { huntersgates$powers = powers; }

    @Override
    public NativePowerMigration hg$getPendingPowers() { return huntersgates$pendingPowers; }

    @Override
    public void hg$setPendingPowers(NativePowerMigration migration) { huntersgates$pendingPowers = migration; }

    @Override
    public Tag hg$getQuarantinedPowers() { return huntersgates$quarantinedPowers; }

    @Override
    public void hg$setQuarantinedPowers(Tag tag) { huntersgates$quarantinedPowers = tag; }

    @Inject(method = "save()Lnet/minecraft/nbt/CompoundTag;", at = @At("RETURN"))
    private void huntersgates$saveGrowth(CallbackInfoReturnable<CompoundTag> callback) {
        CompoundTag saved = callback.getReturnValue();
        if (saved != null) {
            NativeSocietyGrowthBridge.writeProfile((SocietyHunterProfile) (Object) this, saved);
            NativePowerStorage.writeProfile((SocietyHunterProfile) (Object) this, saved);
            com.huntersandgates.society.NativeSocietyMonarchAccess.writeProfile((SocietyHunterProfile) (Object) this, saved);
            com.huntersandgates.monster.intelligence.hunter.NativeHunterKnowledgeStorage.write((SocietyHunterProfile)(Object)this,saved);
            if(huntersgates$withdrawal!=null)saved.put(com.huntersandgates.monster.NativeWithdrawalService.KEY,huntersgates$withdrawal.copy());
        }
    }

    @Inject(
            method = "load(Lnet/minecraft/nbt/CompoundTag;)Lcom/nexshey/huntersociety/data/SocietyHunterProfile;",
            at = @At("RETURN"))
    private static void huntersgates$loadGrowth(
            CompoundTag saved, CallbackInfoReturnable<SocietyHunterProfile> callback) {
        SocietyHunterProfile profile = callback.getReturnValue();
        if (profile != null && saved != null) {
            NativeSocietyGrowthBridge.readProfile(profile, saved);
            NativePowerStorage.readProfile(profile, saved);
            com.huntersandgates.society.NativeSocietyMonarchAccess.readProfile(profile, saved);
            com.huntersandgates.monster.intelligence.hunter.NativeHunterKnowledgeStorage.read(profile,saved);
            var carrier=(com.huntersandgates.monster.NativeWithdrawalCarrier)(Object)profile;
            carrier.hg$setWithdrawal(saved.get(com.huntersandgates.monster.NativeWithdrawalService.KEY));
        }
    }
}
