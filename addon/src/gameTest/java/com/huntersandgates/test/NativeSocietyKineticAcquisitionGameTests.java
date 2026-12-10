package com.huntersandgates.test;

import com.huntersandgates.platform.NpcPowerProfiles;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativePowerMigration;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NpcGrowthProfile;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** World-policy scopes run synchronously in their own batch, apart from timed combat fixtures. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyKineticAcquisitionGameTests {
    private static final String BATCH = "huntersgates_kinetic_acquisition";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=40)
    public static void kineticOnlyPoolRequiresAVerifiedManagedNativeBlockClass(GameTestHelper h){
        try(var policy=PowerAcquisitionGameTests.policyScope(h)){
            policy.only("kinetic");
            for(String name:new String[]{"Tanker","Fighter","Assassin",null," \t","Mage","Ranger","Healer","fighter","Tanker "}){
                try(var f=fresh(h,name)){
                    var role=com.huntersandgates.classes.HunterRole.fromSocietyClass(name);
                    long revision=PowerPolicyServer.revision(h.getLevel().getServer());
                    NativePowerStorage.ensure(f.hunter());var state=NativePowerStorage.state(f.hunter());
                    h.assertTrue(role.isPresent()?state.isPresent()&&state.get().familyId().equals(
                                    com.huntersandgates.classes.HunterClassAccess.primaryFamily(role.get()).orElseThrow())
                                    &&state.get().portfolio().families().isEmpty():state.isEmpty(),
                            "Only the actual normalized native class supplies a compatibility key; retired pools cannot assign Kinetic: "+name);
                    h.assertTrue(PowerPolicyServer.acquireInitial(h.getLevel().getServer(),PowerHolder.nativeHunter(f.profile().hunterId),ignored->false).isEmpty()
                                    &&PowerPolicyServer.ownedFamilies(h.getLevel().getServer(),PowerHolder.nativeHunter(f.profile().hunterId)).isEmpty()
                                    &&PowerPolicyServer.revision(h.getLevel().getServer())==revision,
                            "No native class, including a blocking Tank, draws an independent family or creates its ownership claim");
                    h.assertTrue(carrier(f.profile()).hg$getGrowth()!=null,"Native innate growth survives retired-pool refusal");
                }
            }
            var unmanaged=newHunter(h);
            try{
                unmanaged.getEntityData().set(HunterEntity.DATA_HunterClass,"Tanker");NpcPowerProfiles.ensure(unmanaged);
                h.assertTrue(NpcPowerProfiles.family(unmanaged).filter(f->f.id().equals("barriers")).isPresent()
                                &&!unmanaged.getPersistentData().contains("huntersgates_family_v1")&&NpcPowerProfiles.potential(unmanaged).isPresent()
                                &&PowerPolicyServer.acquireInitial(h.getLevel().getServer(),PowerHolder.entityHunter(unmanaged.getUUID()),ignored->false).isEmpty(),
                        "An unmanaged actual Tank retains its native barrier kit and hidden ceiling without an independent retired acquisition");
            }finally{unmanaged.discard();}
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=40)
    public static void pendingUnassignedMigrationUsesClassFilterWithoutLosingMetadata(GameTestHelper h){
        try(var policy=PowerAcquisitionGameTests.policyScope(h)){
            policy.only("kinetic");
            try(var f=fresh(h,"Mage")){
                var owner=carrier(f.profile());long deadline=h.getLevel().getGameTime()+160;
                owner.hg$setPendingPowers(NativePowerMigration.unassigned(f.profile().hunterId,
                        Map.of("kinetic_release",deadline),NpcGrowthProfile.HumanRank.A));
                NativePowerStorage.bindPending(f.profile());var bound=owner.hg$getPowers();
                h.assertTrue(bound!=null&&bound.familyId().equals("fire")&&owner.hg$getPendingPowers()==null
                                &&bound.readyAt().get("kinetic_release")==deadline&&bound.portfolio().families().isEmpty()
                                &&owner.hg$getGrowth().growth().potentialCeiling()==NpcGrowthProfile.HumanRank.A,
                        "Actual Mage binding consumes inherited potential and preserves the exact old deadline without acquiring retired Kinetic");
                NativePowerStorage.ensure(f.hunter());h.assertTrue(bound.equals(owner.hg$getPowers()),"Repeated physical reconciliation does not rewrite migrated metadata");
                f.profile().hunterClass="Fighter";NativePowerStorage.ensure(f.hunter());
                h.assertTrue(bound.equals(owner.hg$getPowers())&&owner.hg$getGrowth().growth().potentialCeiling()==NpcGrowthProfile.HumanRank.A
                                &&!com.huntersandgates.power.PowerCombat.canUseAbility(f.hunter(),"kinetic_release")
                                &&PowerPolicyServer.acquireInitial(h.getLevel().getServer(),PowerHolder.nativeHunter(f.profile().hunterId),ignored->false).isEmpty(),
                        "Changing the real native class preserves migrated cooldown/cache history without reviving an independent retired draw");
            }
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=40)
    public static void unsupportedClassesKeepLegacyPendingAndRecoveredLedgerHoldings(GameTestHelper h){
        try(var policy=PowerAcquisitionGameTests.policyScope(h)){
            policy.only(null);
            try(var f=fresh(h,"Mage")){
                f.hunter().getPersistentData().putString("huntersgates_family_v1","kinetic");NativePowerStorage.ensure(f.hunter());
                h.assertTrue(NativePowerStorage.state(f.hunter()).orElseThrow().familyId().equals("kinetic")
                                &&f.hunter().getPersistentData().getString("huntersgates_family_v1").equals("kinetic")
                                &&!com.huntersandgates.power.PowerCombat.canUseAbility(f.hunter(),"kinetic_release"),
                        "An actual old assigned identity is preserved as history and cannot authorize the retired ability");
            }
            try(var f=fresh(h,"Ranger")){
                var saved=new NativePowerState(f.profile().hunterId,"kinetic",120,Map.of("kinetic_release",180L));
                carrier(f.profile()).hg$setPendingPowers(new NativePowerMigration(saved,null));NativePowerStorage.bindPending(f.profile());
                h.assertTrue(saved.equals(carrier(f.profile()).hg$getPowers())&&carrier(f.profile()).hg$getPendingPowers()==null,
                        "An already assigned migration retains its exact identity and both native deadlines");
            }
            for(String role:new String[]{"Healer","Mage"})try(var f=fresh(h,role)){
                long deadline=h.getLevel().getGameTime()+160;var holder=PowerHolder.nativeHunter(f.profile().hunterId);
                if(role.equals("Mage"))carrier(f.profile()).hg$setPendingPowers(NativePowerMigration.unassigned(f.profile().hunterId,Map.of("kinetic_release",deadline),null));
                PowerPolicyServer.observeExisting(h.getLevel().getServer(),holder,"kinetic");NativePowerStorage.ensure(f.hunter());
                var state=NativePowerStorage.state(f.hunter()).orElseThrow();
                h.assertTrue(state.familyId().equals(role.equals("Mage")?"fire":"healing")
                                &&PowerPolicyServer.ownedFamilies(h.getLevel().getServer(),holder).contains("kinetic")
                                &&(!role.equals("Mage")||state.readyAt().get("kinetic_release")==deadline)
                                &&!com.huntersandgates.power.PowerCombat.canUseAbility(f.hunter(),"kinetic_release"),
                        "Ledger-only history and staged deadlines remain intact while the actual native class supplies its active kit");
            }
            var legacy=newHunter(h);var recovered=newHunter(h);
            try{
                for(var hunter:new HunterEntity[]{legacy,recovered})hunter.getEntityData().set(HunterEntity.DATA_HunterClass,"Tanker");
                legacy.getPersistentData().putString("huntersgates_family_v1","kinetic");
                var holder=PowerHolder.entityHunter(recovered.getUUID());PowerPolicyServer.observeExisting(h.getLevel().getServer(),holder,"kinetic");
                NpcPowerProfiles.ensure(legacy);NpcPowerProfiles.ensure(recovered);
                h.assertTrue(legacy.getPersistentData().getString("huntersgates_family_v1").equals("kinetic")
                                &&PowerPolicyServer.ownedFamilies(h.getLevel().getServer(),holder).contains("kinetic")
                                &&NpcPowerProfiles.family(legacy).filter(f->f.id().equals("barriers")).isPresent()
                                &&NpcPowerProfiles.family(recovered).filter(f->f.id().equals("barriers")).isPresent()
                                &&!recovered.getPersistentData().contains("huntersgates_family_v1"),
                        "Unmanaged native Tanks preserve original archival tags/ledger history without converting them into active power selection");
            }finally{legacy.discard();recovered.discard();}
        }h.succeed();
    }

    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) {
        return (NativeGrowthCarrier) (Object) profile;
    }

    private static HunterEntity newHunter(GameTestHelper helper) {
        var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
        helper.assertTrue(hunter != null, "The actual SLR hunter type exists");
        return hunter;
    }

    private static Fixture fresh(GameTestHelper helper, String nativeClass) {
        var server = helper.getLevel().getServer();
        NpcGuildBootstrap.ensureNpcGuildsNow(server);
        var data = HunterSocietySavedData.get(server.overworld());
        for (int i = 0; i < 366 && !data.isWorldAgeInitialized(); i++) HunterSocietySimulation.tick(server);
        helper.assertTrue(NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized(),
                "Native initialization precedes acquisition fixtures");
        NativeSocietyGrowthBridge.start(server);
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "HG Kinetic acquisition fixture", "E", "Fighter");
        profile.level = 1;
        profile.potential = 50;
        profile.awakeningPower = 100;
        profile.powerCeiling = 200;
        HunterProgressionRules.recalculatePower(profile);
        data.putHunterProfile(profile);
        NativeSocietyGrowthBridge.tick(server);
        helper.assertTrue(carrier(profile).hg$getGrowth() != null && carrier(profile).hg$getPowers() == null
                        && carrier(profile).hg$getPendingPowers() == null,
                "Fresh native growth has no assigned or staged family before the explicit acquisition route");
        profile.hunterClass = nativeClass;
        var hunter = newHunter(helper);
        hunter.getPersistentData().putBoolean(HunterPresenceManager.TAG_MANAGED, true);
        hunter.getPersistentData().putString(HunterPresenceManager.TAG_PROFILE_ID, profile.hunterId.toString());
        return new Fixture(data, profile, hunter);
    }

    private record Fixture(HunterSocietySavedData data, SocietyHunterProfile profile,
                           HunterEntity hunter) implements AutoCloseable {
        @Override public void close() {
            hunter.discard();
            var current = data.getHunterProfile(profile.hunterId);
            if (current != null) data.allHunterProfiles().remove(current);
            data.setDirty();
        }
    }
}
