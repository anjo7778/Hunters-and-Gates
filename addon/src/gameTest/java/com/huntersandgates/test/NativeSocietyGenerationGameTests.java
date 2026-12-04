package com.huntersandgates.test;

import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.generation.SocietyGenerationCarrier;
import com.huntersandgates.society.generation.SocietyGenerationPlan;
import com.huntersandgates.society.generation.SocietyGenerationSettings;
import com.huntersandgates.society.generation.SocietyGenerationStorage;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.huntersandgates.society.generation.SocietyGenerationStorage.*;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyGenerationGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void foundingSettingsSaveWithNativeIdentity(GameTestHelper helper) throws Exception {
        var data = new HunterSocietySavedData();
        UUID id = new UUID(316, 1);
        var hunter = new SocietyHunterProfile(id, null, "Preserved identity", "C", "Tank");
        hunter.marketGold = 2468;
        var settings = new SocietyGenerationSettings(SocietyGenerationPlan.original(21L, 0L,
                SocietyGenerationPlan.Era.DEVELOPING, SocietyGenerationPlan.Population.SMALL),
                true, true, false, SocietyGenerationSettings.EventIntensity.LOW, false);
        helper.assertTrue(generation(data).hg$initializeGeneration(settings), "Fresh native owner accepts founding settings once");
        helper.assertTrue(!generation(data).hg$initializeGeneration(settings), "Founding settings cannot be overwritten");
        data.putHunterProfile(hunter);
        var saved = data.save(new CompoundTag(), helper.getLevel().registryAccess());
        var loaded = load(saved, helper.getLevel().registryAccess());
        helper.assertTrue(settings.equals(generation(loaded).hg$getGenerationSnapshot().settings())
                        && loaded.getHunterProfile(id) != null && loaded.getHunterProfile(id).marketGold == 2468,
                "Native save preserves founding metadata and existing wallet/identity");
        var resaved = loaded.save(new CompoundTag(), helper.getLevel().registryAccess());
        helper.assertTrue(saved.get(TAG_KEY).equals(resaved.get(TAG_KEY)), "Founding settings cannot reroll on save/reload");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void unconfiguredSaveNeverBecomesOriginalByLoading(GameTestHelper helper) throws Exception {
        var data = new HunterSocietySavedData();
        var saved = data.save(new CompoundTag(), helper.getLevel().registryAccess());
        var loaded = load(saved, helper.getLevel().registryAccess());
        helper.assertTrue(!generation(loaded).hg$initializeGeneration(sampleSettings()), "Even an empty loaded native save is not new");
        helper.assertTrue(generation(loaded).hg$getGenerationSnapshot().status() == Status.ABSENT
                        && !loaded.save(new CompoundTag(), helper.getLevel().registryAccess()).contains(TAG_KEY),
                "Missing founding metadata remains absent, not an implicit new-world request");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void invalidFoundingMetadataDoesNotQuarantineExistingServices(GameTestHelper helper) throws Exception {
        var data = new HunterSocietySavedData();
        ((SocietyServicesCarrier) (Object) data).hg$setServices(new SocietyServicesState());
        var saved = data.save(new CompoundTag(), helper.getLevel().registryAccess());
        saved.put(TAG_KEY, StringTag.valueOf("unrecognized future schema"));
        var loaded = load(saved, helper.getLevel().registryAccess());
        assertQuarantined(helper, saved, loaded);
        var settings = new SocietyGenerationSettings(SocietyGenerationPlan.legacy(0L),
                false, false, false, SocietyGenerationSettings.EventIntensity.OFF, false);
        byte[] future = settings.encode(); future[7] = 2;
        saved.putByteArray(TAG_KEY, future);
        assertQuarantined(helper, saved, load(saved, helper.getLevel().registryAccess()));
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void populatedNativeOwnerCannotBeReinitialized(GameTestHelper helper) {
        var data = new HunterSocietySavedData();
        data.putHunterProfile(new SocietyHunterProfile(new UUID(316, 2), null, "Prior identity", "D", "Tank"));
        helper.assertTrue(!generation(data).hg$initializeGeneration(sampleSettings())
                        && generation(data).hg$getGenerationSnapshot().status() == Status.ABSENT,
                "Existing population blocks generation setup");
        helper.succeed();
    }

    private static SocietyGenerationSettings sampleSettings() {
        return new SocietyGenerationSettings(SocietyGenerationPlan.original(21L, null,
                SocietyGenerationPlan.Era.DEVELOPING, SocietyGenerationPlan.Population.SMALL),
                true, true, true, SocietyGenerationSettings.EventIntensity.LOW, true);
    }

    private static void assertQuarantined(GameTestHelper helper, CompoundTag saved, HunterSocietySavedData loaded) {
        var snapshot = generation(loaded).hg$getGenerationSnapshot();
        var services = (SocietyServicesCarrier) (Object) loaded;
        helper.assertTrue(snapshot.status() == Status.QUARANTINED && snapshot.settings() == null
                        && services.hg$getServices() != null && services.hg$getQuarantinedServices() == null,
                "Invalid founding data is isolated from existing native service domains");
        helper.assertTrue(saved.get(TAG_KEY).equals(loaded.save(new CompoundTag(), helper.getLevel().registryAccess()).get(TAG_KEY)),
                "Unknown founding data survives native save intact");
    }
    private static SocietyGenerationCarrier generation(HunterSocietySavedData data) {
        return (SocietyGenerationCarrier) (Object) data;
    }
    private static HunterSocietySavedData load(CompoundTag tag, HolderLookup.Provider registries) throws Exception {
        var method = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        method.setAccessible(true);
        return (HunterSocietySavedData) method.invoke(null, tag, registries);
    }
}
