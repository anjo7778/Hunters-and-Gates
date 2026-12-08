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

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void primaryCityCheckpointReadsOnlyCompleteSavedSocietyEnvelope(GameTestHelper helper)throws Exception{
        var directory=java.nio.file.Files.createTempDirectory("hg-city-society-checkpoint-");
        try{
            var registries=helper.getLevel().registryAccess();var nativeData=new HunterSocietySavedData();
            var owner=(SocietyServicesCarrier)(Object)nativeData;var state=new SocietyServicesState();
            owner.hg$setServices(state);
            var city=state.cityLife();city.bind("a".repeat(64));
            city.registerFacility("f/0/0/shop/0","SHOP",0,0,"Original store");
            var storage=new net.minecraft.world.level.storage.DimensionDataStorage(directory.toFile(),
                    net.minecraft.util.datafix.DataFixers.getDataFixer(),registries);
            storage.set("isolated_society_fixture",nativeData);
            var primary=directory.resolve("isolated_society_fixture.dat");
            helper.assertTrue(SocietyServicesStorage.readPrimaryCity(primary).isEmpty(),
                    "No native primary is not an empty city checkpoint");
            nativeData.setDirty();storage.save();net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            String original=com.huntersandgates.citylife.CityLifeCodec.encode(city);
            var loaded=SocietyServicesStorage.readPrimaryCity(primary).orElseThrow();
            helper.assertTrue(loaded!=city&&original.equals(com.huntersandgates.citylife.CityLifeCodec.encode(loaded)),
                    "Exact city evidence is decoded independently from the original native owner");
            city.registerFacility("f/0/0/restaurant/0","RESTAURANT",0,0,"Unsaved restaurant");
            helper.assertTrue(SocietyServicesStorage.readPrimaryCity(primary).orElseThrow().business("f/0/0/restaurant/0")==null,
                    "Unsaved live business data cannot alter the primary observation");
            nativeData.setDirty();storage.save();net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            helper.assertTrue(SocietyServicesStorage.readPrimaryCity(primary).orElseThrow().business("f/0/0/restaurant/0")!=null,
                    "The subsequent native save establishes the new business");
            var root=NbtIo.readCompressed(primary,NbtAccounter.create(64L*1024*1024));
            var corrupt=root.copy();
            corrupt.getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY).putByteArray("life",new byte[]{(byte)0xff});
            NbtIo.writeCompressed(corrupt,primary);
            byte[] bad=java.nio.file.Files.readAllBytes(primary);
            helper.assertTrue(SocietyServicesStorage.readPrimaryCity(primary).isEmpty()
                            &&java.util.Arrays.equals(bad,java.nio.file.Files.readAllBytes(primary)),
                    "A malformed sibling domain blocks otherwise intact city evidence without replacing bytes");
            var legacy=root.copy();var envelope=legacy.getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY);
            envelope.putInt("schema",1);envelope.remove("citylife");envelope.remove("transport");
            NbtIo.writeCompressed(legacy,primary);
            helper.assertTrue(SocietyServicesStorage.readPrimaryCity(primary).isEmpty(),
                    "A legacy Society envelope with no actual city domain is unavailable, never an empty city");
            NbtIo.writeCompressed(root,primary);
            var recovery=directory.resolve("isolated_society_fixture.dat_old");
            java.nio.file.Files.move(primary,recovery,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            helper.assertTrue(SocietyServicesStorage.readPrimaryCity(primary).isEmpty()
                            &&SocietyServicesStorage.readPrimaryCity(recovery).isEmpty()
                            &&java.nio.file.Files.isRegularFile(recovery),
                    "The primary reader never substitutes the retained recovery copy");
        }finally{
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            try(var files=java.nio.file.Files.walk(directory)){
                for(var path:files.sorted(java.util.Comparator.reverseOrder()).toList())java.nio.file.Files.deleteIfExists(path);
            }
        }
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

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void combinedSocietyEnvelopeRetainsBothLegacyDomainsAndRejectsAmbiguity(GameTestHelper helper) throws Exception {
        var data = new HunterSocietySavedData();
        var owner = (SocietyServicesCarrier)(Object)data;
        var state = new SocietyServicesState();
        owner.hg$setServices(state);
        UUID hunter = new UUID(317,710), guild = new UUID(317,711);
        state.autonomousSummits(true);
        state.autonomousTactics(true);
        var ledger=state.raidDebriefs();
        helper.assertTrue(ledger.record(hunter,guild,5,4,
                com.huntersandgates.society.raid.RaidDebriefLedger.Outcome.SUCCESS,
                new com.huntersandgates.society.raid.RaidDebriefLedger.Counters(3,2,1),
                new com.huntersandgates.society.raid.RaidDebriefLedger.Counters(4,3,1),
                com.huntersandgates.society.raid.RaidDebriefLedger.Condition.INJURED,60,2),
                "Explicit committed debrief fixture");
        var city=state.cityLife();
        city.bind("a".repeat(64));
        city.registerFacility("f/0/0/house/0","HOUSE",0,0,"1 Oak Way");
        city.registerFacility("f/0/0/hospital/0","HOSPITAL",0,0,"2 Oak Way");
        var transport=state.transport();
        var route=new com.huntersandgates.transport.service.TransportState.Route(
                "fixture/combined","f/0/0/house/0","f/0/0/hospital/0",
                com.huntersandgates.transport.service.TransportState.Mode.WALK,0,32,0,2,1,
                com.huntersandgates.transport.service.TransportState.ServiceStatus.READY,
                "explicit_combined_save_fixture",java.util.List.of());
        transport.register(route);
        var registries=helper.getLevel().registryAccess();
        var saved=data.save(new CompoundTag(),registries);
        var envelope=saved.getCompound(SocietyServicesStorage.TAG_KEY);
        helper.assertTrue(envelope.getInt("schema")==SocietyServicesStorage.SCHEMA&&
                envelope.contains("raid_debriefs")&&envelope.contains("citylife")&&envelope.contains("transport"),
                "Unified envelope retains every native owner");
        var restored=((SocietyServicesCarrier)(Object)load(saved,registries)).hg$getServices();
        helper.assertTrue(restored!=null&&restored.autonomousSummits()&&restored.autonomousTactics()&&
                restored.policyRevision()==state.policyRevision()&&
                java.util.Arrays.equals(restored.raidDebriefs().encode(),ledger.encode())&&
                com.huntersandgates.citylife.CityLifeCodec.encode(restored.cityLife()).equals(
                        com.huntersandgates.citylife.CityLifeCodec.encode(city))&&
                com.huntersandgates.transport.service.TransportCodec.encode(restored.transport()).equals(
                        com.huntersandgates.transport.service.TransportCodec.encode(transport)),
                "Both native domains and their actual records survive one save/reload");

        var founding=saved.copy();var a=founding.getCompound(SocietyServicesStorage.TAG_KEY);
        a.putInt("schema",1);a.remove("citylife");a.remove("transport");
        var oldFounding=((SocietyServicesCarrier)(Object)load(founding,registries)).hg$getServices();
        helper.assertTrue(oldFounding!=null&&oldFounding.autonomousSummits()&&oldFounding.autonomousTactics()&&
                java.util.Arrays.equals(oldFounding.raidDebriefs().encode(),ledger.encode())&&
                oldFounding.cityLife().properties().isEmpty()&&oldFounding.transport().trips().isEmpty(),
                "Original founding envelope migrates known settings and debriefs without inventing city data");

        var cityOnly=saved.copy();var b=cityOnly.getCompound(SocietyServicesStorage.TAG_KEY);
        b.putInt("schema",2);b.remove("autonomous_summits");b.remove("autonomous_tactics");b.remove("raid_debriefs");
        var oldCity=((SocietyServicesCarrier)(Object)load(cityOnly,registries)).hg$getServices();
        helper.assertTrue(oldCity!=null&&!oldCity.autonomousSummits()&&!oldCity.autonomousTactics()&&
                oldCity.raidDebriefs().size()==0&&
                com.huntersandgates.citylife.CityLifeCodec.encode(oldCity.cityLife()).equals(
                        com.huntersandgates.citylife.CityLifeCodec.encode(city))&&
                com.huntersandgates.transport.service.TransportCodec.encode(oldCity.transport()).equals(
                        com.huntersandgates.transport.service.TransportCodec.encode(transport)),
                "City schema migrates exact city and transport state without inventing debriefs");

        var ambiguous=cityOnly.copy();ambiguous.getCompound(SocietyServicesStorage.TAG_KEY).putBoolean("autonomous_tactics",true);
        assertPreserved(helper,ambiguous);
        var malformed=saved.copy();malformed.getCompound(SocietyServicesStorage.TAG_KEY).putByte("autonomous_summits",(byte)2);
        assertPreserved(helper,malformed);
        var badDebrief=saved.copy();badDebrief.getCompound(SocietyServicesStorage.TAG_KEY).putByteArray("raid_debriefs",new byte[]{0});
        assertPreserved(helper,badDebrief);
        var missing=saved.copy();missing.getCompound(SocietyServicesStorage.TAG_KEY).remove("transport");
        assertPreserved(helper,missing);
        var unknown=saved.copy();unknown.getCompound(SocietyServicesStorage.TAG_KEY).putString("future_domain","retain");
        assertPreserved(helper,unknown);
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
