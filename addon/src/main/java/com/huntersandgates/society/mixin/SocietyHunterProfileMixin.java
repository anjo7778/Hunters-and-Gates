package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.raid.NativeRaidPresence;
import com.huntersandgates.society.raid.RaidPresenceCarrier;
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
public abstract class SocietyHunterProfileMixin implements NativeGrowthCarrier, RaidPresenceCarrier {
    @Unique private Tag huntersgates$raidPresenceEvidence;

    @Override public Tag hg$getRaidPresenceEvidence(){return huntersgates$raidPresenceEvidence;}
    @Override public void hg$setRaidPresenceEvidence(Tag value){huntersgates$raidPresenceEvidence=value;}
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
            NativeRaidPresence.write((SocietyHunterProfile) (Object) this, saved);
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
            NativeRaidPresence.read(profile, saved);
        }
    }
}
