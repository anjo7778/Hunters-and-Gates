package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeNpcSystemCarrier;
import com.huntersandgates.society.NativeNpcSystemBridge;
import com.huntersandgates.evolution.system.NpcSystemEnrollment;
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
public abstract class SocietyHunterProfileMixin implements NativeGrowthCarrier, NativeNpcSystemCarrier, com.huntersandgates.monster.NativeWithdrawalCarrier {
    @Unique private boolean huntersgates$knownSystemRegistration;
    @Unique private NpcSystemEnrollment huntersgates$npcSystem;
    @Unique private NpcSystemEnrollment huntersgates$pendingNpcSystem;
    @Unique private Tag huntersgates$quarantinedNpcSystem;
    @Override public boolean hg$knownSystemRegistration(){return huntersgates$knownSystemRegistration;}
    @Override public void hg$markSystemRegistrationKnown(){huntersgates$knownSystemRegistration=true;}
    @Override public NpcSystemEnrollment hg$getPendingNpcSystem(){return huntersgates$pendingNpcSystem;}
    @Override public void hg$setPendingNpcSystem(NpcSystemEnrollment value){huntersgates$pendingNpcSystem=value;}
    @Override public NpcSystemEnrollment hg$getNpcSystem(){return huntersgates$npcSystem;}
    @Override public void hg$setNpcSystem(NpcSystemEnrollment value){huntersgates$npcSystem=value;}
    @Override public Tag hg$getQuarantinedNpcSystem(){return huntersgates$quarantinedNpcSystem;}
    @Override public void hg$setQuarantinedNpcSystem(Tag value){huntersgates$quarantinedNpcSystem=value==null?null:value.copy();}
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
            NativeNpcSystemBridge.writeProfile((SocietyHunterProfile) (Object) this,saved);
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
            NativeNpcSystemBridge.readProfile(profile,saved);
            var carrier=(com.huntersandgates.monster.NativeWithdrawalCarrier)(Object)profile;
            carrier.hg$setWithdrawal(saved.get(com.huntersandgates.monster.NativeWithdrawalService.KEY));
        }
    }
}
