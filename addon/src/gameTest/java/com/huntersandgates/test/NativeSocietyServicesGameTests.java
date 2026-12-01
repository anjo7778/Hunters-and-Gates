package com.huntersandgates.test;

import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises the real transformed native save, including its existing wallet owner. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyServicesGameTests {
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void nativeWalletAndLargeSocialCheckpointSaveTogether(GameTestHelper helper) throws Exception {
        var nativeData = new HunterSocietySavedData();
        var owner = (SocietyServicesCarrier) (Object) nativeData;
        var services = new SocietyServicesState(); owner.hg$setServices(services);
        UUID id = new UUID(356, 1);
        var hunter = new SocietyHunterProfile(id, null, "Save identity", "C", "Tank");
        hunter.marketGold = 98765; nativeData.putHunterProfile(hunter);
        for (int i = 0; i < 320; i++) services.life().enroll(new UUID(356, i + 1), LifeState.Career.HUNTER,
                LifeState.Specialty.PROTECTION, "Protect nearby people", false, 30, false, 5, 0, 0);
        services.life().settings(false, true); services.advancePolicyRevision();
        var tag = nativeData.save(new CompoundTag(), helper.getLevel().registryAccess());
        helper.assertTrue(tag.getCompound(SocietyServicesStorage.TAG_KEY).getByteArray("life").length > 65_535,
                "A social population larger than NBT UTF limits uses the native owner's byte-array checkpoint");
        var buffer = new ByteArrayOutputStream(); NbtIo.writeCompressed(tag, buffer);
        var decoded = NbtIo.readCompressed(new ByteArrayInputStream(buffer.toByteArray()), NbtAccounter.unlimitedHeap());
        var loaded = load(decoded, helper.getLevel().registryAccess());
        var restored = ((SocietyServicesCarrier) (Object) loaded).hg$getServices();
        helper.assertTrue(restored != null && loaded.getHunterProfile(id).marketGold == 98765
                        && restored.life().people().size() == 320 && !restored.life().autonomousCareers()
                        && restored.policyRevision() == 1 && restored.life().toJson().equals(services.life().toJson()),
                "Real native serialization retains wallets, identities and social settings in the same checkpoint");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void futureAndCorruptServiceExtensionsSurviveNativeSave(GameTestHelper helper) throws Exception {
        var owner = (SocietyServicesCarrier) (Object) new HunterSocietySavedData();
        owner.hg$setServices(new SocietyServicesState());
        var tag = ((HunterSocietySavedData) (Object) owner).save(new CompoundTag(), helper.getLevel().registryAccess());
        CompoundTag future = tag.copy();
        future.getCompound(SocietyServicesStorage.TAG_KEY).putInt("schema", 72);
        future.getCompound(SocietyServicesStorage.TAG_KEY).putString("future_evidence", "must survive");
        assertPreserved(helper, future);
        CompoundTag malformed = tag.copy();
        malformed.getCompound(SocietyServicesStorage.TAG_KEY).putByteArray("life", new byte[]{(byte) 0xff});
        assertPreserved(helper, malformed);
        CompoundTag wrongType = tag.copy(); wrongType.put(SocietyServicesStorage.TAG_KEY, StringTag.valueOf("future format"));
        assertPreserved(helper, wrongType);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void legacyNativeSaveDoesNotInventServicesDuringRead(GameTestHelper helper) throws Exception {
        var legacy = new HunterSocietySavedData();
        var nativeTag = legacy.save(new CompoundTag(), helper.getLevel().registryAccess());
        helper.assertTrue(!nativeTag.contains(SocietyServicesStorage.TAG_KEY), "An untouched native save has no fabricated extension");
        var loaded = load(nativeTag, helper.getLevel().registryAccess());
        var carrier = (SocietyServicesCarrier) (Object) loaded;
        helper.assertTrue(carrier.hg$getServices() == null && carrier.hg$getQuarantinedServices() == null,
                "Legacy enrollment is deferred until the authoritative world actually runs services");
        helper.succeed();
    }

    private static void assertPreserved(GameTestHelper helper, CompoundTag input) throws Exception {
        var loaded = load(input, helper.getLevel().registryAccess());
        var carrier = (SocietyServicesCarrier) (Object) loaded;
        helper.assertTrue(carrier.hg$getServices() == null && carrier.hg$getQuarantinedServices() != null
                        && loaded.save(new CompoundTag(), helper.getLevel().registryAccess()).get(SocietyServicesStorage.TAG_KEY)
                        .equals(input.get(SocietyServicesStorage.TAG_KEY)),
                "Unknown or malformed service data remains byte-for-byte NBT intact without partial module writes");
    }
    private static HunterSocietySavedData load(CompoundTag tag, HolderLookup.Provider registries) throws Exception {
        var method = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        method.setAccessible(true);
        return (HunterSocietySavedData) method.invoke(null, tag, registries);
    }
}
