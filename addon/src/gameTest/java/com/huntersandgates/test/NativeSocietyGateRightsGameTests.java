package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicRaidObservation;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.gate.NativeGateClearance;
import com.huntersandgates.society.civic.GateRightsState;
import com.huntersandgates.society.civic.GateRightsState.Authority;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import com.huntersandgates.society.civic.GateRightsState.Mode;
import com.huntersandgates.society.civic.GateRightsState.Ownership;
import com.huntersandgates.society.civic.GateRightsState.Restriction;
import com.huntersandgates.society.gate.GateAccessService;
import com.huntersandgates.society.gate.GateAssessmentService;
import com.huntersandgates.society.life.HunterMortality;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.society.raid.NativeTacticalReadiness;
import com.huntersandgates.phone.DeviceSociety;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.data.GateMiningOperation;
import com.nexshey.huntersociety.data.GuildMemberGrade;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.PlayerGuildRole;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.nexshey.huntersociety.gate.GateRaidPartyManager;
import com.nexshey.huntersociety.gameplay.HunterSocietyGameRules;
import com.nexshey.huntersociety.hunter.HunterLifeSimulation;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.network.SololevelingModVariables;

/**
 * Pinned native authorization, ownership, payment, readiness and persistence contracts.
 * The entry/clear test explicitly instruments the native confirmation and recorded-clear
 * boundaries; it does not stand in for generated-dungeon, combat or rendered acceptance.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyGateRightsGameTests {
    private static final String BATCH = "huntersgates_gate_rights";
    // GameTestServer can advance hundreds of ticks while asynchronous entity
    // chunk loading catches up. Only fixture preparation receives this budget.
    private static final int PREPARATION_TIMEOUT_TICKS = 9_000;
    private static final Map<Long, Boolean> ORIGINAL_FORCED_CHUNKS = new LinkedHashMap<>();

    @BeforeBatch(batch = BATCH)
    public static void loadTheActualCivicFixtureRegion(ServerLevel level) {
        var city = new CountryState(56, new CountryConfig(1, 65_536, 0)).country(0).cities().getFirst();
        ChunkPos center = new ChunkPos(new BlockPos(city.x(), 80, city.z()));
        for (int x = center.x - 1; x <= center.x + 1; x++) {
            for (int z = center.z - 1; z <= center.z + 1; z++) {
                long key = ChunkPos.asLong(x, z);
                ORIGINAL_FORCED_CHUNKS.put(key, level.getForcedChunks().contains(key));
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
            }
        }
    }

    @AfterBatch(batch = BATCH)
    public static void restoreTheFixtureRegionTickets(ServerLevel level) {
        for (var entry : ORIGINAL_FORCED_CHUNKS.entrySet()) {
            if (!entry.getValue()) {
                ChunkPos position = new ChunkPos(entry.getKey());
                level.setChunkForced(position.x, position.z, false);
            }
        }
        ORIGINAL_FORCED_CHUNKS.clear();
    }

    @FunctionalInterface
    private interface PreparedTest {
        void run(Fixture fixture) throws Exception;
    }

    private static int readyFixtureChunks(ServerLevel level) {
        int ready = 0;
        for (long chunk : ORIGINAL_FORCED_CHUNKS.keySet()) {
            BlockPos center = new ChunkPos(chunk).getMiddleBlockPosition(80);
            if (level.areEntitiesLoaded(chunk) && level.isPositionEntityTicking(center)) ready++;
        }
        return ready;
    }

    private static void withReadyFixture(GameTestHelper helper, PreparedTest test) {
        awaitReadyFixture(helper, helper.getTick(), test);
    }

    private static void awaitReadyFixture(GameTestHelper helper, long preparationTick, PreparedTest test) {
        helper.assertTrue(!ORIGINAL_FORCED_CHUNKS.isEmpty(), "The batch must prepare its actual capital region");
        int ready = readyFixtureChunks(helper.getLevel());
        if (ready != ORIGINAL_FORCED_CHUNKS.size()) {
            // FULL block chunks do not guarantee that native entity UUID lookup
            // and ticking are ready. Do not create actors or swap saved state yet.
            helper.assertTrue(helper.getTick() - preparationTick < PREPARATION_TIMEOUT_TICKS,
                    "The capital fixture chunks become loaded and entity-ticking before actors are created: ready="
                            + ready + "/" + ORIGINAL_FORCED_CHUNKS.size());
            helper.runAfterDelay(1, () -> awaitReadyFixture(helper, preparationTick, test));
            return;
        }
        try (Fixture fixture = new Fixture(helper)) {
            test.run(fixture);
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("Native gate-rights fixture failed: " + failure, failure);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void phoneDetectorUsesOnlyTheRecordedPublicGateAssessment(GameTestHelper helper) {
        withReadyFixture(helper,f->{
            var visitor=f.player(true);
            Entity gate=f.gate();
            int actual=DungeonExpansionCompatibility.gateRank(gate);
            int reported=actual>1?actual-1:2;
            var assessment=new CompoundTag();
            assessment.putInt("schema",1);assessment.putInt("initial",reported);assessment.putInt("reported",reported);
            assessment.putBoolean("verified",false);assessment.putLong("observed_at",-1);
            assessment.putString("observer","");
            gate.getPersistentData().put(GateAssessmentService.KEY,assessment);
            helper.assertTrue(visitor.player.hasLineOfSight(gate),"The native detector fixture observes an actual nearby unobstructed portal");
            String observed=DeviceSociety.publicGateEstimate(visitor.player,gate);
            helper.assertTrue(observed.equals("Provisional "+DungeonExpansionCompatibility.rankLabel(reported)+"-rank")
                            &&assessment.equals(gate.getPersistentData().getCompound(GateAssessmentService.KEY)),
                    "A real gate's provisional public record is shown without revealing true rank or changing the assessment");
            visitor.player.setPos(gate.getX()+33,gate.getY(),gate.getZ());
            helper.assertTrue(DeviceSociety.publicGateEstimate(visitor.player,gate).equals("rank unmeasured"),
                    "An existing public record cannot be queried beyond the physical detector range");
            f.near(visitor.player,gate);
            assessment.putInt("schema",2);
            helper.assertTrue(DeviceSociety.publicGateEstimate(visitor.player,gate).equals("rank unmeasured")
                            &&gate.getPersistentData().getCompound(GateAssessmentService.KEY).equals(assessment),
                    "Unknown persisted assessment schema is not overwritten or replaced with true rank");
            assessment.putInt("schema",1);assessment.putInt("reported",actual);
            assessment.putBoolean("verified",true);assessment.putLong("observed_at",Math.max(0,helper.getLevel().getGameTime()));
            assessment.putString("observer",visitor.player.getUUID().toString());
            helper.assertTrue(DeviceSociety.publicGateEstimate(visitor.player,gate)
                            .equals("Field-verified "+DungeonExpansionCompatibility.rankLabel(actual)+"-rank"),
                    "A previously field-confirmed assessment is labeled as verified without exposing its observer");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void medicalWorkerTreatsActualWoundsOnlyOncePerNativeDay(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var patient = f.player(true);
            var viewer = patient.player;
            var p = new SocietyHunterProfile(UUID.randomUUID(),null,"Test medic","E","Healer");
            p.markIndependent();
            f.data.putHunterProfile(p);
            var life = SocietyServices.state(f.server).life();
            life.enroll(p.hunterId,com.huntersandgates.society.life.LifeState.Career.MEDICAL_WORKER,
                    com.huntersandgates.society.life.LifeState.Specialty.MEDIC,"Care",false,25,false,f.cycle(),0,0);
            f.countries.enroll(p.hunterId,false,"",f.fixtureOrigin.getX(),f.fixtureOrigin.getZ(),true,null,f.cycle());
            f.state.observe(p.hunterId,false,p.name,0,"E",CivicState.LicenseStatus.ACTIVE,f.cycle());
            var body = (net.solocraft.entity.HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            try {
                body.setPos(viewer.getX()+1,viewer.getY(),viewer.getZ());
                body.setNoGravity(true);body.setNoAi(true);
                com.nexshey.huntersociety.presence.HunterPresenceManager.syncIdentity(p,body,helper.getLevel().getGameTime());
                helper.assertTrue(helper.getLevel().addFreshEntity(body),"Actual medical worker body");
                p.presenceEntityId=body.getUUID();
                var services = SocietyServices.state(f.server);
                float maximum = viewer.getMaxHealth();
                viewer.setHealth(maximum);
                helper.assertTrue(!com.huntersandgates.immersion.ProfessionDutyService.interact(viewer,p.hunterId).ok()
                        && life.person(p.hunterId).workDays()==0,"A healthy patient cannot manufacture work");
                viewer.setHealth(maximum-4);
                float before=viewer.getHealth();
                viewer.getPersistentData().putUUID("hs_active_gate",UUID.randomUUID());
                try {
                    helper.assertTrue(!com.huntersandgates.immersion.ProfessionDutyService.interact(viewer,p.hunterId).ok()
                            && viewer.getHealth()==before,"First aid cannot bypass a committed Gate session");
                } finally {viewer.getPersistentData().remove("hs_active_gate");}
                long wallet=PlayerGuildFunds.balance(viewer), gold=p.marketGold, xp=p.xp;
                helper.assertTrue(com.huntersandgates.immersion.ProfessionDutyService.interact(viewer,p.hunterId).ok()
                        && viewer.getHealth()==before+2 && life.person(p.hunterId).workDays()==1,
                        "Native physical health gains exactly the basic first-aid amount");
                helper.assertTrue(!com.huntersandgates.immersion.ProfessionDutyService.interact(viewer,p.hunterId).ok()
                        && viewer.getHealth()==before+2 && life.person(p.hunterId).workDays()==1,
                        "Same-day repeated requests cannot add healing");
                helper.assertTrue(wallet==PlayerGuildFunds.balance(viewer)&&gold==p.marketGold&&xp==p.xp,
                        "Basic care does not create money or combat experience");
                f.cycle(f.cycle()+1);
                viewer.setPos(body.getX()+9,body.getY(),body.getZ());
                helper.assertTrue(!com.huntersandgates.immersion.ProfessionDutyService.interact(viewer,p.hunterId).ok(),
                        "Remote treatment is not available");
                viewer.setPos(body.getX()-1,body.getY(),body.getZ());
                f.state.conceal(p.hunterId,true);
                helper.assertTrue(!com.huntersandgates.immersion.ProfessionDutyService.interact(viewer,p.hunterId).ok(),
                        "The public service rechecks the worker's current identity");
            } finally {
                if(body!=null)body.discard();
                f.data.allHunterProfiles().remove(p);
            }
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void autonomousPorterTransfersOnlyExistingNativeNpcGuildCrystalStock(GameTestHelper helper) throws Exception {
        withReadyFixture(helper,f->{
            var guild=f.guilds.createGuild("Native mining fixture "+UUID.randomUUID().toString().substring(0,8),
                    UUID.randomUUID(),"Autonomous fixture master");
            helper.assertTrue(guild!=null,"Native NPC guild");
            f.createdGuilds.add(guild);guild.level=10;
            var nativeGuild=new SocietyGuildProfile(guild.id,"hg_mining_fixture_"+guild.id,GuildStrategy.ECONOMIC,1_000_000,90);
            nativeGuild.targetRosterSize=50;f.data.putProfile(nativeGuild);f.countries.registerGuild(guild.id,0);
            f.data.getOrCreateGuildEconomyAccount(guild.id).treasury=1_000_000;
            Entity gate=f.gate();
            helper.assertTrue(GateOperationsManager.claimForNpc(f.server,guild,nativeGuild,gate)
                            &&GateOperationsManager.isOwnedBy(gate,guild),"Real native NPC guild claim, not an alternative ownership record");
            var op=f.operation(gate);int rank=op.gateRank;
            // Controlled stored-output fixture, not a claim that extraction took place.
            op.stored=9;op.sessionCrystals=9;
            int reserve=op.reserve;
            int before=com.nexshey.huntersociety.guild.GuildStorageManager.countCrystals(f.server,guild,rank);
            f.state.gateRights().configure(f.key(gate),0,Restriction.GOVERNMENT,f.cycle());
            helper.assertTrue(com.huntersandgates.immersion.NativeMiningWork.transferStored(f.server,f.data,guild,op)==0
                            &&op.stored==9,"Restricted Gate cannot autonomously transfer output");
            f.state.gateRights().makePublic(f.key(gate));
            long treasury=f.data.getOrCreateGuildEconomyAccount(guild.id).treasury;
            helper.assertTrue(com.huntersandgates.citylife.CityFreightService.tryDispatchNearby(f.server,guild,op,null,0)==0
                            &&op.stored==9&&f.data.getOrCreateGuildEconomyAccount(guild.id).treasury==treasury,
                    "A missing native porter cannot create a freight booking or debit stock or treasury");
            int delivered=com.huntersandgates.immersion.NativeMiningWork.transferStored(f.server,f.data,guild,op);
            int after=com.nexshey.huntersociety.guild.GuildStorageManager.countCrystals(f.server,guild,rank);
            helper.assertTrue(delivered==9&&after-before==9&&op.stored==0&&op.reserve==reserve,
                    "Actual guild inventory receives exactly the existing native stored crystals without extra extraction");
            helper.assertTrue(com.huntersandgates.immersion.NativeMiningWork.transferStored(f.server,f.data,guild,op)==0
                            &&com.nexshey.huntersociety.guild.GuildStorageManager.countCrystals(f.server,guild,rank)==after,
                    "Repeated work cannot duplicate depleted stored output");
            var player=f.player(true);var humanGuild=f.guild(player);var second=f.gate();
            f.claim(player,humanGuild,second);var human=f.operation(second);human.stored=5;
            helper.assertTrue(com.huntersandgates.immersion.NativeMiningWork.transferStored(f.server,f.data,humanGuild,human)==0
                            &&human.stored==5,"Player-owned stock stays under its native management authority");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void recoveredGuildMaterialEscrowListsAndSettlesExactlyOnce(GameTestHelper helper) throws Exception {
        withReadyFixture(helper,f->{
            var guild=f.guilds.createGuild("Material sale fixture "+UUID.randomUUID().toString().substring(0,8),
                    UUID.randomUUID(),"Autonomous material fixture");
            helper.assertTrue(guild!=null,"Actual native guild exists");
            f.createdGuilds.add(guild);guild.level=10;
            f.data.putProfile(new SocietyGuildProfile(guild.id,"hg_material_fixture_"+guild.id,GuildStrategy.ECONOMIC,1_000_000,90));
            f.countries.registerGuild(guild.id,0);
            f.data.getOrCreateGuildEconomyAccount(guild.id).treasury=1_000_000;
            var buyer=f.player(true);
            var services=SocietyServices.state(f.server);
            var tag=services.commerce().toTag();
            var source=UUID.randomUUID();
            var id=com.huntersandgates.society.commerce.CommerceState.materialLotId(source);
            var item=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE,7);
            item.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Recovered original bone stack"));
            // Controlled exact post-collection saved lot; not a claim that the NPC dungeon was played.
            var lotTag=new CompoundTag();lotTag.putUUID("id",id);lotTag.putUUID("dungeon_material_source",source);
            var owner=new CompoundTag();owner.putString("kind","GUILD");owner.putUUID("id",guild.id);lotTag.put("owner",owner);
            lotTag.put("stack",item.save(f.server.registryAccess()));lotTag.putString("title","Recovered original bone stack");
            lotTag.putString("status","STORED");lotTag.putLong("created",f.cycle());lotTag.putLong("opened",0);
            lotTag.putLong("ends",0);lotTag.putLong("reserve",0);lotTag.putLong("bid",0);lotTag.putInt("bids",0);
            lotTag.putBoolean("equipped",false);lotTag.putString("previous_weapon","");lotTag.putLong("last_action",-1);
            ((net.minecraft.nbt.ListTag)tag.get("lots")).add(lotTag);
            var state=com.huntersandgates.society.commerce.CommerceState.fromTag(tag);
            f.carrier.hg$setServices(new SocietyServicesState(services.life(),state,services.civic(),services.policyRevision(),services.cityLife(),services.transport()));
            var lot=state.lot(id);
            helper.assertTrue(lot!=null&&lot.dungeonMaterialSource.equals(source)
                            &&lot.owner.equals(com.huntersandgates.society.commerce.CommerceState.Owner.guild(guild.id)),
                    "The exact recovered guild lot survives the production decoder");
            helper.assertTrue(!com.nexshey.huntersociety.economy.GuildTreasuryManager.isPlayerOwned(guild.id,f.data),
                    "The original fixture is an NPC guild; its Society profile owns the treasury");
            long gold=PlayerGuildFunds.balance(buyer.player),
                    treasury=com.nexshey.huntersociety.economy.GuildTreasuryManager.balance(guild,f.data),
                    unrelatedPlayerAccount=f.data.getOrCreateGuildEconomyAccount(guild.id).treasury;
            f.cycle(f.cycle()+1);
            com.huntersandgates.society.commerce.CommerceService.advance(f.server,f.data,state,f.cycle(),8);
            helper.assertTrue(lot.status==com.huntersandgates.society.commerce.CommerceState.LotStatus.AUCTION&&lot.reserve>0,
                    "Existing native commerce cursor lists the original collected stack");
            long price=lot.reserve;
            helper.assertTrue(com.huntersandgates.society.commerce.CommerceService.bid(buyer.player,f.data,state,id,price).ok()
                            &&PlayerGuildFunds.balance(buyer.player)==gold-price,
                    "The buyer actually funds the original material auction");
            f.cycle(lot.endsCycle);
            com.huntersandgates.society.commerce.CommerceService.advance(f.server,f.data,state,f.cycle(),8);
            helper.assertTrue(lot.owner.equals(com.huntersandgates.society.commerce.CommerceState.Owner.player(buyer.player.getUUID()))
                            &&com.nexshey.huntersociety.economy.GuildTreasuryManager.balance(guild,f.data)==treasury+price
                            &&f.data.getOrCreateGuildEconomyAccount(guild.id).treasury==unrelatedPlayerAccount,
                    "One settlement transfers material ownership and pays the native guild treasury");
            var restored=com.huntersandgates.society.commerce.CommerceState.fromTag(state.toTag()).lot(id);
            helper.assertTrue(restored.dungeonMaterialSource.equals(source)
                            &&net.minecraft.world.item.ItemStack.matches(item,net.minecraft.world.item.ItemStack.parseOptional(f.server.registryAccess(),restored.stack)),
                    "Sale preserves the exact count and custom component across save/load");
            helper.assertTrue(com.huntersandgates.society.commerce.CommerceService.claimLot(buyer.player,f.data,state,id).ok()
                            &&!com.huntersandgates.society.commerce.CommerceService.claimLot(buyer.player,f.data,state,id).ok(),
                    "A purchased material lot can be claimed only once");
            com.huntersandgates.society.commerce.CommerceService.advance(f.server,f.data,state,f.cycle(),8);
            helper.assertTrue(com.nexshey.huntersociety.economy.GuildTreasuryManager.balance(guild,f.data)==treasury+price
                            &&f.data.getOrCreateGuildEconomyAccount(guild.id).treasury==unrelatedPlayerAccount,
                    "Repeated scheduler work cannot pay the guild a second time");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void resourceWorkersNeverConferMiningAuthorityOrInventMaterial(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(true);
            var visitor = f.player(true);
            var guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner,guild,gate);
            // A nearer unclaimed Gate must not hide the worker's own native claim.
            Entity unrelated = f.gate();
            f.near(owner.player,gate);
            f.near(visitor.player,gate);
            var p = new SocietyHunterProfile(UUID.randomUUID(),null,"Resource worker","E","Fighter");
            p.joinGuild(guild.id,0);
            guild.hunters.add(new net.solocraft.guild.GuildHunter(p.hunterId,p.name,p.rank,p.hunterClass));
            f.data.putHunterProfile(p);
            var life = SocietyServices.state(f.server).life();
            life.enroll(p.hunterId,com.huntersandgates.society.life.LifeState.Career.GATE_MINER,
                    com.huntersandgates.society.life.LifeState.Specialty.GENERAL,"Work",false,25,false,f.cycle(),0,0);
            f.countries.enroll(p.hunterId,false,"",f.fixtureOrigin.getX(),f.fixtureOrigin.getZ(),true,null,f.cycle());
            f.state.observe(p.hunterId,false,p.name,0,"E",CivicState.LicenseStatus.ACTIVE,f.cycle());
            var body = (net.solocraft.entity.HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            try {
                body.setPos(gate.getX()+1.75,gate.getY(),gate.getZ()+1);
                helper.assertTrue(body.distanceToSqr(unrelated)<body.distanceToSqr(gate)
                                && !GateOperationsManager.isOwnedGate(unrelated),
                        "A nearer real deployable Gate has no guild mining claim");
                body.setNoGravity(true); body.setNoAi(true);
                com.nexshey.huntersociety.presence.HunterPresenceManager.syncIdentity(p,body,helper.getLevel().getGameTime());
                helper.assertTrue(helper.getLevel().addFreshEntity(body),"Real resource worker is present");
                p.presenceEntityId=body.getUUID();
                // A specialist may participate only inside the native mining selector.
                helper.assertTrue(!com.huntersandgates.immersion.NativeMiningWork.miningCandidate(p),
                        "Ordinary availability cannot inherit the mining-only exception");
                var outer = com.huntersandgates.immersion.NativeMiningWork.enter(f.server,guild);
                try {
                    helper.assertTrue(com.huntersandgates.immersion.NativeMiningWork.miningCandidate(p),
                            "The actual licensed guild specialist is eligible inside its native mining scope");
                    var inner = com.huntersandgates.immersion.NativeMiningWork.enter(f.server,null);
                    try {
                        helper.assertTrue(!com.huntersandgates.immersion.NativeMiningWork.miningCandidate(p),
                                "An invalid nested selection cannot inherit another guild's mining authority");
                    } finally {
                        com.huntersandgates.immersion.NativeMiningWork.exit(inner);
                    }
                    helper.assertTrue(com.huntersandgates.immersion.NativeMiningWork.miningCandidate(p),
                            "Unwinding the nested selection restores the correct outer scope");
                } finally {
                    com.huntersandgates.immersion.NativeMiningWork.exit(outer);
                }
                helper.assertTrue(!com.huntersandgates.immersion.NativeMiningWork.miningCandidate(p),
                        "Leaving the native selector clears the profession exception");
                var before = f.operation(gate).save().copy();
                var result = com.huntersandgates.immersion.ProfessionDutyService.interact(owner.player,p.hunterId);
                helper.assertTrue(result.ok() && result.message().contains("native guild claim verified")
                        && result.message().contains("not remaining stock"),"Owner sees actual native claim despite a closer unrelated Gate");
                helper.assertTrue(before.equals(f.operation(gate).save()) && life.person(p.hunterId).workDays()==0,
                        "A status read does not extract, pay, or credit an imaginary work day");
                f.grant(owner,visitor,gate,Mode.BOTH,3);
                helper.assertTrue(!com.huntersandgates.immersion.ProfessionDutyService.interact(visitor.player,p.hunterId).ok()
                        && !com.huntersandgates.immersion.ProfessionDutyService.collectCrystals(visitor.player,p.hunterId).ok(),
                        "A foreign entry permit does not authorize resource information or collection");
                helper.assertTrue(!com.huntersandgates.immersion.ProfessionDutyService.collectCrystals(owner.player,p.hunterId).ok(),
                        "A miner is not an implicit collection request");
                helper.assertTrue(life.changeCareer(p.hunterId,com.huntersandgates.society.life.LifeState.Career.PORTER,f.cycle()),
                        "Existing member can change job without changing ownership");
                var porterScope = com.huntersandgates.immersion.NativeMiningWork.enter(f.server,guild);
                try {
                    helper.assertTrue(!com.huntersandgates.immersion.NativeMiningWork.miningCandidate(p),
                            "A porter cannot retain mining crew eligibility after a career change");
                } finally {
                    com.huntersandgates.immersion.NativeMiningWork.exit(porterScope);
                }
                helper.assertTrue(com.huntersandgates.immersion.ProfessionDutyService.interact(owner.player,p.hunterId).ok(),
                        "Porter can report the existing claim without a collection mutation");
                f.state.conceal(p.hunterId,true);
                helper.assertTrue(!com.huntersandgates.immersion.ProfessionDutyService.collectCrystals(owner.player,p.hunterId).ok(),
                        "A concealed worker cannot be invoked through a public service");
                helper.assertTrue(before.equals(f.operation(gate).save())
                                && !GateOperationsManager.isOwnedGate(unrelated)
                                && f.data.getGateMiningOperation(unrelated.getUUID()) == null,
                        "Read and denied actions leave both native Gates unchanged");
            } finally {
                if(body!=null)body.discard();
                f.data.allHunterProfiles().remove(p);
                guild.hunters.removeIf(h -> p.hunterId.equals(h.id));
            }
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void assignedInspectorRequiresActualBodyAndGateBeforeRecordingWork(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var services = SocietyServices.state(f.server);
            var p = new com.nexshey.huntersociety.data.SocietyHunterProfile(UUID.randomUUID(), null, "Test inspector", "E", "Fighter");
            p.markIndependent();
            f.data.putHunterProfile(p);
            var life = services.life();
            life.enroll(p.hunterId, com.huntersandgates.society.life.LifeState.Career.ASSOCIATION,
                    com.huntersandgates.society.life.LifeState.Specialty.GENERAL, "Serve", false, 25, false, f.cycle(), 0, 0);
            f.countries.enroll(p.hunterId,false,"",f.fixtureOrigin.getX(),f.fixtureOrigin.getZ(),true,null,f.cycle());
            f.state.observe(p.hunterId,false,p.name,0,"E",CivicState.LicenseStatus.ACTIVE,f.cycle());
            helper.assertTrue(f.state.assignStaff(0,CivicState.Department.GATES,p.hunterId),"Actual office assignment");
            var body = (net.solocraft.entity.HunterEntity) SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            try {
                com.huntersandgates.immersion.ProfessionDutyService.observeDaily(f.server,f.data,p.hunterId,f.cycle());
                helper.assertTrue(life.person(p.hunterId).workDays()==0,"An offscreen worker has not inspected a real Gate");
                Entity gate = f.gate();
                body.setPos(gate.getX()-1,gate.getY(),gate.getZ());
                body.setNoGravity(true);body.setNoAi(true);
                com.nexshey.huntersociety.presence.HunterPresenceManager.syncIdentity(p,body,helper.getLevel().getGameTime());
                helper.assertTrue(helper.getLevel().addFreshEntity(body),"Real worker body enters the level");
                p.presenceEntityId=body.getUUID();
                var before = gate.getPersistentData().copy();
                com.huntersandgates.immersion.ProfessionDutyService.observeDaily(f.server,f.data,p.hunterId,f.cycle());
                helper.assertTrue(life.person(p.hunterId).workDays()==1,"Real local assessment credits one professional day");
                com.huntersandgates.immersion.ProfessionDutyService.observeDaily(f.server,f.data,p.hunterId,f.cycle());
                helper.assertTrue(life.person(p.hunterId).workDays()==1 && before.equals(gate.getPersistentData())
                        && f.state.news().isEmpty(),"Repeating the observation neither opens the Gate nor invents rewards or news");
                f.state.removeStaff(p.hunterId);
                com.huntersandgates.immersion.ProfessionDutyService.observeDaily(f.server,f.data,p.hunterId,f.cycle()+1);
                helper.assertTrue(life.person(p.hunterId).workDays()==1,"Revoked assignment does not retain professional authority");
            } finally {
                if (body != null) body.discard();
                f.data.allHunterProfiles().remove(p);
            }
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void publicSpotlightPrintsOnlyActualNamedVerifiedAchievements(GameTestHelper helper) throws Exception {
        withReadyFixture(helper,f->{
            var customer=f.player(true);
            var viewer=customer.player;
            var services=SocietyServices.state(f.server);
            var subject=new SocietyHunterProfile(UUID.randomUUID(),null,"Recorded Hunter","E","Fighter");
            subject.markIndependent();
            f.data.putHunterProfile(subject);
            f.state.observe(subject.hunterId,false,subject.name,0,"E",CivicState.LicenseStatus.ACTIVE,f.cycle());
            var reporter=new SocietyHunterProfile(UUID.randomUUID(),null,"Local reporter","E","Fighter");
            reporter.markIndependent();
            f.data.putHunterProfile(reporter);
            var life=services.life();
            life.enroll(reporter.hunterId,com.huntersandgates.society.life.LifeState.Career.REPORTER,
                    com.huntersandgates.society.life.LifeState.Specialty.GENERAL,"Report",false,25,false,f.cycle(),0,0);
            f.countries.enroll(reporter.hunterId,false,"",viewer.getX(),viewer.getZ(),true,null,f.cycle());
            f.state.observe(reporter.hunterId,false,reporter.name,0,"E",CivicState.LicenseStatus.ACTIVE,f.cycle());
            var body=(net.solocraft.entity.HunterEntity)SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            try {
                body.setPos(viewer.getX()+1,viewer.getY(),viewer.getZ());body.setNoGravity(true);body.setNoAi(true);
                com.nexshey.huntersociety.presence.HunterPresenceManager.syncIdentity(reporter,body,helper.getLevel().getGameTime());
                helper.assertTrue(helper.getLevel().addFreshEntity(body),"Actual nearby reporter body");
                reporter.presenceEntityId=body.getUUID();
                var magazine=com.huntersandgates.immersion.HunterPublicityService.Edition.MAGAZINE;
                viewer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.BOOK));
                viewer.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(Items.INK_SAC,2));
                // Controlled ledger fixture: not a claim that five actual raids were run by this GameTest.
                for(int i=0;i<5;i++)f.state.publish(UUID.randomUUID(),CivicState.Topic.RAID_SUCCESS,
                        subject.hunterId,0,f.cycle(),"Unverified claim",false);
                helper.assertTrue(com.huntersandgates.immersion.HunterPublicityService.features(f.data,f.state,0,f.cycle()).isEmpty(),
                        "Unverified headlines cannot manufacture celebrity status");
                helper.assertTrue(!com.huntersandgates.immersion.HunterPublicityService.print(viewer,subject.hunterId,magazine).ok()
                                &&viewer.getMainHandItem().is(Items.BOOK)&&viewer.getOffhandItem().getCount()==2,
                        "Rejected printing consumes no material");
                for(int i=0;i<5;i++)helper.assertTrue(f.state.achievement(UUID.randomUUID(),subject.hunterId,0,
                        CivicState.Topic.RAID_SUCCESS,f.cycle(),true),"Record distinct verified achievement fixture");
                var featured=com.huntersandgates.immersion.HunterPublicityService.features(f.data,f.state,0,f.cycle());
                helper.assertTrue(featured.size()==1&&featured.getFirst().counts().raids()==5,"Only named verified records count");
                long wallet=PlayerGuildFunds.balance(viewer),gold=reporter.marketGold,xp=reporter.xp;
                helper.assertTrue(com.huntersandgates.immersion.HunterPublicityService.print(viewer,subject.hunterId,magazine).ok(),
                        "Available local reporter prints actual native written-book content");
                var content=viewer.getMainHandItem().get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
                helper.assertTrue(viewer.getMainHandItem().is(Items.WRITTEN_BOOK)&&content!=null&&content.pages().size()==3
                                &&viewer.getOffhandItem().getCount()==1&&life.person(reporter.hunterId).workDays()==1,
                        "Real book and ink are replaced by a single printed book, one work checkpoint");
                helper.assertTrue(wallet==PlayerGuildFunds.balance(viewer)&&gold==reporter.marketGold&&xp==reporter.xp,
                        "No additional gold or combat XP is awarded");
                viewer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.PAPER));
                var card=com.huntersandgates.immersion.HunterPublicityService.Edition.CARD;
                helper.assertTrue(!com.huntersandgates.immersion.HunterPublicityService.print(viewer,subject.hunterId,card).ok(),
                        "The same reporter cannot print again during their existing work day");
                f.cycle(f.cycle()+1);
                f.state.conceal(subject.hunterId,true);
                helper.assertTrue(!com.huntersandgates.immersion.HunterPublicityService.print(viewer,subject.hunterId,card).ok()
                                &&viewer.getMainHandItem().is(Items.PAPER)&&viewer.getOffhandItem().getCount()==1,
                        "Current concealment prevents new named merchandise even after prior public exposure");
                f.state.conceal(subject.hunterId,false);
                helper.assertTrue(com.huntersandgates.immersion.HunterPublicityService.print(viewer,subject.hunterId,card).ok()
                                &&viewer.getMainHandItem().is(Items.PAPER)
                                &&viewer.getMainHandItem().get(net.minecraft.core.component.DataComponents.LORE)!=null
                                &&viewer.getOffhandItem().isEmpty(),
                        "A new work day permits a single material-backed native collector card");

                f.cycle(f.cycle()+1);
                var poster=com.huntersandgates.immersion.HunterPublicityService.Edition.POSTER;
                viewer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.MAP));
                helper.assertTrue(!com.huntersandgates.immersion.HunterPublicityService.print(viewer,subject.hunterId,poster).ok()
                                &&viewer.getMainHandItem().is(Items.MAP),
                        "Missing ink leaves the blank map and appointment untouched");
                viewer.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(Items.INK_SAC));
                helper.assertTrue(com.huntersandgates.immersion.HunterPublicityService.print(viewer,subject.hunterId,poster).ok(),
                        "Reporter creates a real native poster map");
                var posterStack=viewer.getMainHandItem();
                var mapId=posterStack.get(net.minecraft.core.component.DataComponents.MAP_ID);
                var map=mapId==null?null:viewer.serverLevel().getMapData(mapId);
                helper.assertTrue(posterStack.is(Items.FILLED_MAP)&&posterStack.getCount()==1&&map!=null&&map.locked
                                &&viewer.getOffhandItem().isEmpty()&&life.person(reporter.hunterId).workDays()==3,
                        "One real empty map and ink create one locked native map using the existing daily receipt");
                var restored=net.minecraft.world.level.saveddata.maps.MapItemSavedData.load(
                        map.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
                helper.assertTrue(restored.locked&&java.util.Arrays.equals(map.colors,restored.colors)
                                &&map.colors.length==128*128,
                        "Native save/load retains locked poster pixels");
                viewer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.MAP));
                viewer.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(Items.INK_SAC));
                helper.assertTrue(!com.huntersandgates.immersion.HunterPublicityService.print(viewer,subject.hunterId,poster).ok()
                                &&viewer.getMainHandItem().is(Items.MAP)&&viewer.getOffhandItem().getCount()==1,
                        "Replay cannot create another poster without a new work appointment");
                var guild=f.guild(customer);
                var notice=com.huntersandgates.immersion.GuildPublicityService.localNotice(viewer,f.data,services,guild.id);
                helper.assertTrue(notice!=null&&!notice.regional()&&notice.id().equals(guild.id),
                        "Actual guild and registered home region authorize a public directory notice");
                helper.assertTrue(!com.huntersandgates.immersion.GuildPublicityService.print(viewer,guild.id).ok()
                                &&viewer.getMainHandItem().is(Items.MAP)&&viewer.getOffhandItem().getCount()==1,
                        "Guild notices share the same reporter daily receipt as other merchandise");
                f.cycle(f.cycle()+1);
                helper.assertTrue(!com.huntersandgates.immersion.GuildPublicityService.print(viewer,UUID.randomUUID()).ok()
                                &&viewer.getMainHandItem().is(Items.MAP)&&viewer.getOffhandItem().getCount()==1,
                        "Unknown guild cannot consume materials or manufacture a notice");
                helper.assertTrue(com.huntersandgates.immersion.GuildPublicityService.print(viewer,guild.id).ok(),
                        "Next work day permits a material-backed guild-directory poster");
                var noticeId=viewer.getMainHandItem().get(net.minecraft.core.component.DataComponents.MAP_ID);
                var noticeMap=noticeId==null?null:viewer.serverLevel().getMapData(noticeId);
                helper.assertTrue(noticeMap!=null&&noticeMap.locked&&!noticeId.equals(mapId)
                                &&viewer.getOffhandItem().isEmpty()&&life.person(reporter.hunterId).workDays()==4,
                        "A new locked native map has distinct ID and consumes exactly one actual map and ink");
                f.cycle(f.cycle()+1);
                var commerce=services.commerce();
                var commissionEdition=com.huntersandgates.immersion.PublicityOrder.Edition.MAGAZINE;
                long buyerBefore=PlayerGuildFunds.balance(viewer),reporterBefore=reporter.marketGold;
                viewer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.BOOK));
                viewer.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(Items.INK_SAC));
                var paid=com.huntersandgates.society.commerce.CommerceService.commissionPublicity(viewer,subject.hunterId,commissionEdition);
                helper.assertTrue(paid.ok()&&viewer.getMainHandItem().isEmpty()&&viewer.getOffhandItem().isEmpty()
                                &&PlayerGuildFunds.balance(viewer)==buyerBefore-10,"Real materials and labor move into existing escrow");
                var pending=commerce.order(paid.id());
                helper.assertTrue(pending.status==com.huntersandgates.society.commerce.CommerceState.OrderStatus.WORKING
                                &&pending.inputs.size()==2&&pending.outputs.isEmpty(),"No manufactured output before work");
                var restoredCommerce=com.huntersandgates.society.commerce.CommerceState.fromTag(commerce.toTag());
                helper.assertTrue(pending.publicity.equals(restoredCommerce.order(paid.id()).publicity),
                        "Additive print metadata survives the existing commerce save");
                com.huntersandgates.society.commerce.CommerceService.advance(f.server,f.data,commerce,f.cycle(),8);
                helper.assertTrue(pending.status==com.huntersandgates.society.commerce.CommerceState.OrderStatus.WORKING,"No same-day print");
                f.cycle(f.cycle()+1);
                f.state.conceal(subject.hunterId,true);
                com.huntersandgates.society.commerce.CommerceService.advance(f.server,f.data,commerce,f.cycle(),8);
                helper.assertTrue(pending.status==com.huntersandgates.society.commerce.CommerceState.OrderStatus.CANCELLED
                                &&pending.inputs.size()==2&&pending.outputs.isEmpty(),"Concealment cancels before named output is produced");
                helper.assertTrue(com.huntersandgates.society.commerce.CommerceService.claimProceeds(viewer,f.data,commerce).ok()
                                &&PlayerGuildFunds.balance(viewer)==buyerBefore&&reporter.marketGold==reporterBefore,
                        "Unperformed work refunds the whole native payment");
                helper.assertTrue(com.huntersandgates.society.commerce.CommerceService.claimOrder(viewer,f.data,commerce,paid.id()).ok()
                                &&!com.huntersandgates.society.commerce.CommerceService.claimOrder(viewer,f.data,commerce,paid.id()).ok(),
                        "Original materials may be recovered once");
                f.state.conceal(subject.hunterId,false);
                viewer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.BOOK));
                viewer.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(Items.INK_SAC));
                var next=com.huntersandgates.society.commerce.CommerceService.commissionPublicity(viewer,subject.hunterId,commissionEdition);
                helper.assertTrue(next.ok(),"Disclosed subject accepts a funded print order");
                f.cycle(f.cycle()+1);
                com.huntersandgates.society.commerce.CommerceService.advance(f.server,f.data,commerce,f.cycle(),8);
                var finished=commerce.order(next.id());
                helper.assertTrue(finished.status==com.huntersandgates.society.commerce.CommerceState.OrderStatus.READY
                                &&finished.inputs.isEmpty()&&finished.outputs.size()==1
                                &&ItemStack.parseOptional(f.server.registryAccess(),finished.outputs.getFirst()).is(Items.WRITTEN_BOOK)
                                &&PlayerGuildFunds.balance(viewer)==buyerBefore-10&&reporter.marketGold==reporterBefore+10,
                        "Daily work produces one magazine and pays the reporter from existing escrow");
                helper.assertTrue(com.huntersandgates.society.commerce.CommerceService.claimOrder(viewer,f.data,commerce,next.id()).ok()
                                &&!com.huntersandgates.society.commerce.CommerceService.claimOrder(viewer,f.data,commerce,next.id()).ok(),
                        "Completed print can be claimed exactly once");
            }finally{
                if(body!=null)body.discard();
                f.data.allHunterProfiles().remove(subject);
                f.data.allHunterProfiles().remove(reporter);
            }
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void guildBannerConsumesRealDyesAndNeverConfersMembership(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(true);
            var outsider = f.player(false);
            var guild = f.guild(owner);
            var crest = com.huntersandgates.immersion.GuildCrest.of(guild.id);
            var material = com.huntersandgates.immersion.GuildBrandingService.bannerMaterial(crest);
            var dye = com.huntersandgates.immersion.GuildBrandingService.dyeMaterial(crest);
            for (var actor : List.of(owner,outsider)) {
                actor.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(material));
                actor.player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(dye,2));
            }
            long wallet = PlayerGuildFunds.balance(owner.player);
            helper.assertTrue(!com.huntersandgates.immersion.GuildBrandingService.decorate(outsider.player,guild.id).ok()
                            && outsider.player.getOffhandItem().getCount()==2,
                    "A foreign guild cannot be selected by an unaffiliated player");
            helper.assertTrue(com.huntersandgates.immersion.GuildBrandingService.decorate(owner.player,guild.id).ok(),
                    "Native guild membership allows decorative branding with real materials");
            var banner=owner.player.getMainHandItem();
            var layers=banner.get(net.minecraft.core.component.DataComponents.BANNER_PATTERNS);
            helper.assertTrue(banner.is(material)&&banner.getCount()==1&&layers!=null&&layers.layers().size()==2
                            && owner.player.getOffhandItem().isEmpty()&&PlayerGuildFunds.balance(owner.player)==wallet,
                    "One native banner remains, two dyes are consumed, and money is unchanged");
            owner.player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(dye,2));
            helper.assertTrue(!com.huntersandgates.immersion.GuildBrandingService.decorate(owner.player,guild.id).ok()
                            && owner.player.getOffhandItem().getCount()==2,
                    "Repeated decoration of a patterned banner is refused without consuming materials");
            helper.assertTrue(f.guilds.getGuildForPlayer(outsider.player.getUUID())==null,
                    "The decorative object cannot confer guild rights");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void portableScannersMustObserveTheGateBeforeDisclosingItsThreat(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var player = f.player(true).player;
            var level = player.serverLevel();
            // The shared gate factory moves all players beside its new Gate.
            // Complete both factory calls before positioning the observer once.
            Entity near = f.gate();
            Entity farther = f.gate();
            var site = f.fixtureOrigin.atY(level.getMaxBuildHeight() - 20);
            player.setPos(site.getX() + .5, site.getY(), site.getZ() + .5);
            near.setPos(player.getX() + 6, player.getY(), player.getZ());
            var original = near.getPersistentData().copy();
            var pocket = player.getPersistentData().copy();
            long money = PlayerGuildFunds.balance(player);
            int rank = DungeonExpansionCompatibility.gateRank(near);
            helper.assertTrue(rank >= 1 && rank <= 9 && player.hasLineOfSight(near)
                    && com.huntersandgates.society.gate.GateAccessService.nearestGate(player) == near, "Open view of the real nearest Gate");
            var wall = new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
            try {
                for (int y = 0; y < 8; ++y) {
                    var cell = site.offset(3, y, 0);
                    var prior = level.getBlockState(cell);
                    helper.assertTrue(prior.isAir(), "Only build the temporary wall in open space");
                    wall.put(cell, prior);
                    level.setBlock(cell, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                }
                helper.assertTrue(!player.hasLineOfSight(near) && com.huntersandgates.society.gate.GateAccessService.nearestGate(player) == near,
                        "Native sight is blocked while the original Gate remains nearby");
                for (boolean advanced : new boolean[]{false, true}) {
                    var directed = com.huntersandgates.immersion.GateScannerService.readTarget(player, near, advanced);
                    var portable = com.huntersandgates.immersion.GateScannerService.read(player, advanced);
                    helper.assertTrue(directed.contains("no available Gate") && directed.equals(portable),
                            "An opaque wall must hide both the direct and portable reading, advanced=" + advanced
                                    + ", directed=" + directed + ", portable=" + portable);
                }
                helper.assertTrue(player.distanceToSqr(farther) > 16 * 16,
                        "The second Gate was outside scanner range during the wall test");
                farther.setPos(player.getX(), player.getY(), player.getZ() + 10);
                int other = DungeonExpansionCompatibility.gateRank(farther);
                helper.assertTrue(other >= 1 && other <= 9 && player.hasLineOfSight(farther)
                        && !player.hasLineOfSight(near) && player.distanceToSqr(near) == 36
                        && player.distanceToSqr(farther) == 100
                        && com.huntersandgates.society.gate.GateAccessService.nearestGate(player) == near,
                        "Second Gate is farther away but visible, original target is still occluded");
                for (boolean advanced : new boolean[]{false, true}) {
                    helper.assertTrue(com.huntersandgates.immersion.GateScannerService.read(player, advanced).equals(
                            com.huntersandgates.immersion.GateScannerReading.format(other, advanced)),
                            "Portable scanner selects the visible Gate behind a closer blocked candidate");
                }
                farther.discard();
            } finally {
                wall.forEach((cell, state) -> level.setBlock(cell, state, 2));
            }
            helper.assertTrue(player.hasLineOfSight(near) && original.equals(near.getPersistentData())
                    && pocket.equals(player.getPersistentData()) && PlayerGuildFunds.balance(player) == money
                    && !GateOperationsManager.isOwnedGate(near) && !GateEntryManager.isOccupied(near),
                    "Restoring visibility preserves the original Gate, player, reservations and money");
            for (boolean advanced : new boolean[]{false, true})
                helper.assertTrue(com.huntersandgates.immersion.GateScannerService.read(player, advanced).equals(
                        com.huntersandgates.immersion.GateScannerReading.format(rank, advanced)),
                        "Both scanners must observe the nearby Gate again after reopening the sightline");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void scannerReadsActualNearbyGateWithoutOpeningOrReservingIt(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var visitor = f.player(true);
            Entity gate = f.gate();
            var player = visitor.player;
            int threat = DungeonExpansionCompatibility.gateRank(gate);
            var before = gate.getPersistentData().copy();
            var playerBefore = player.getPersistentData().copy();
            long wallet = PlayerGuildFunds.balance(player);
            String expected = com.huntersandgates.immersion.GateScannerReading.format(threat);
            helper.assertTrue(threat >= 1 && threat <= 9, "Actual fixture has a native threat assessment");
            helper.assertTrue(com.huntersandgates.immersion.GateScannerService.readTarget(player, gate).equals(expected),
                    "Scanner uses the real loaded Gate and its native threat assessment");
            if (threat <= 6)
                helper.assertTrue(expected.contains("estimated " + DungeonExpansionCompatibility.rankLabel(threat) + "-rank"),
                        "Scanner's standard calibration agrees with the existing native display vocabulary");
            helper.assertTrue(com.huntersandgates.immersion.GateScannerService.readTarget(player, gate, true)
                            .equals("Gate scanner: estimated " + DungeonExpansionCompatibility.rankLabel(threat) + "-rank."),
                    "Advanced instrument uses the full existing native Gate vocabulary");
            helper.assertTrue(before.equals(gate.getPersistentData()) && playerBefore.equals(player.getPersistentData())
                            && PlayerGuildFunds.balance(player) == wallet
                            && !GateOperationsManager.isOwnedGate(gate) && !GateEntryManager.isOccupied(gate),
                    "Read-only measurement does not change native entry, ownership, session or funds");
            player.setPos(gate.getX() + 17, gate.getY(), gate.getZ());
            helper.assertTrue(com.huntersandgates.immersion.GateScannerService.readTarget(player, gate)
                            .contains("no available Gate"),
                    "A caller cannot scan a distant Gate by supplying its entity");
            f.near(player, gate);
            helper.assertTrue(com.huntersandgates.immersion.GateScannerService.readTarget(player, null)
                            .contains("no available Gate"),
                    "Missing target yields no invented reading");
            gate.discard();
            helper.assertTrue(com.huntersandgates.immersion.GateScannerService.readTarget(player, gate)
                            .contains("no available Gate"),
                    "A discarded Gate cannot continue yielding a reading");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void readinessReportsRealPublicStaffingWithoutBookingOrPaying(GameTestHelper helper) {
        withReadyFixture(helper, f -> {
            var visitor = f.player(false);
            var player = visitor.player;
            f.online(player);
            Entity gate = f.gate();
            helper.assertTrue(GateAccessService.nearestGate(player) == gate && player.hasLineOfSight(gate)
                            && GateAccessService.authorize(player, gate, Mode.SOLO).allowed()
                            && GateAccessService.authorize(player, gate, Mode.PARTY).allowed(),
                    "The independent visitor has both legal permissions at this visible public Gate");
            var before = GateEntryManager.buildSnapshot(player, gate, "");
            int available = before.getInt("availableIndependentHunters");
            int required = before.getInt("publicMinimumHunters");
            helper.assertTrue(before.getBoolean("valid") && !before.getBoolean("soloAllowed")
                            && before.getBoolean("entryCompatibilityReady") && !before.getBoolean("occupied")
                            && !before.getBoolean("playerLobbyActive") && required > 0 && available >= 0,
                    "The actual low-rank visitor needs an alternative to ordinary solo admission");
            var wallet = PlayerGuildFunds.balance(player);
            var inventory = player.getInventory().save(new ListTag()).copy();
            var reply = visitor.observeNativeCastFeedback(() -> {
                player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "huntergates readiness");
                return true;
            });
            String text = String.join(" ", reply.messages());
            helper.assertTrue(!reply.truncated() && text.contains("Standard solo entry is unavailable.")
                            && text.contains("Your native power is " + before.getLong("hunterPower") + " (provisional band ")
                            && text.contains("Your licence is separate.")
                            && !text.contains("/huntergates challenge confirm")
                            && !text.contains("Check the current raid and its joining rules.")
                            && text.contains("lists " + available + " independent Hunters")
                            && text.contains("requires " + required + " helpers")
                            && text.contains(available < required ? "needs " + (required - available) + " more" : "No helpers are reserved"),
                    "The real command must privately report native staffing without claiming admission: " + text);
            var after = GateEntryManager.buildSnapshot(player, gate, "");
            helper.assertTrue(!after.getBoolean("soloAllowed") && !after.getBoolean("playerLobbyActive")
                            && after.getInt("availableIndependentHunters") == available
                            && after.getBoolean("publicPartySelected") == before.getBoolean("publicPartySelected")
                            && inventory.equals(player.getInventory().save(new ListTag())),
                    "No new lobby, reserve, inventory change or clearance follows advice");
            f.assertNoEntry(player, gate, wallet, "Assessing access must not spend money or start a raid");
        });
    }

    /** Direct boundary control can run alongside legacy behavior. The enabled profile must also exercise native actions. */
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void alphaThreeNoPermitFromPowerOrGold(GameTestHelper helper) {
        withReadyFixture(helper,f->{
            var hunter=f.player(true).player;
            f.online(hunter);
            var gate=f.gate();
            var profile=f.data.getPlayerProfile(hunter.getUUID());
            helper.assertTrue(profile!=null && profile.soloGateClears==0 && profile.partyGateClears==0,
                    "Fresh career with no raid evidence");
            long balance=PlayerGuildFunds.balance(hunter);
            var snapshot=GateEntryManager.buildSnapshot(hunter,gate,"");
            helper.assertTrue(snapshot.getBoolean("valid") && snapshot.getBoolean("soloAllowed") && balance>0,
                    "The native balance and power control must be positive before testing denial");
            var cases=f.state.investigations();
            var denied=com.huntersandgates.society.gate.NativeGateClearance.start(hunter,gate,null,List.of(),"SOLO",1);
            helper.assertTrue(!denied.allowed() && !denied.reason().isBlank(),
                    "A fresh qualified profile must receive an explanation, never an implicit permit");
            if(com.huntersandgates.society.gate.NativeGateClearance.enabled()){
                GateEntryManager.handleAction(hunter,gate.getStringUUID(),"solo");
                f.assertNoEntry(hunter,gate,balance,"Native solo cannot silently grant clearance");
                GateEntryManager.handleAction(hunter,gate.getStringUUID(),"solo_permit");
                f.assertNoEntry(hunter,gate,balance,"Gold cannot replace demonstrated ability");
                helper.assertTrue(com.huntersandgates.society.gate.NativeGateClearance.apply(hunter,gate)==0,
                        "An explicit application is rejected without demonstration");
            }
            f.assertNoEntry(hunter,gate,balance,"Refused applications cannot allocate a session or charge");
            helper.assertTrue(cases.equals(f.state.investigations()) && profile.soloGateClears==0 && profile.partyGateClears==0,
                    "A refused application creates neither criminal evidence nor career credit");
            if(NativeGateClearance.enabled())checkDeliberateCrossing(f,hunter,gate,balance);
        });
    }

    /** Isolated pending/commit/settlement probe, only on the explicit Alpha 3 policy profile.
     * Uses the existing controlled portal fixture and native confirmation helper. No dungeon or combat claim. */
    private static void checkDeliberateCrossing(Fixture f,ServerPlayer hunter,Entity gate,long balance) throws Exception {
        var helper=f.helper;
        var profile=f.data.getPlayerProfile(hunter.getUUID());
        int standing=profile.publicReputation;
        long lost=profile.reputationLost;
        var cases=f.state.investigations();
        if(f.state.crimeIntensity()==0)f.state.configure(f.state.revision(),1,f.state.law(0));
        helper.assertTrue(NativeGateClearance.trespass(hunter,gate,null)==1,
                "Explicit warning available for an otherwise ready, unowned public Gate");
        helper.assertTrue(NativeGateClearance.trespass(hunter,gate,UUID.randomUUID())==0,
                "A different Gate cannot use the warning's confirmation");
        f.assertNoEntry(hunter,gate,balance,"No entry from reading consequences or naming the wrong Gate");
        helper.assertTrue(NativeGateClearance.trespass(hunter,gate,gate.getUUID())==1
                && NativeGateClearance.unapproved(hunter) && !GateEntryManager.isOccupied(gate)
                && cases.equals(f.state.investigations()) && profile.publicReputation==standing,
                "A deliberate request is pending only, without a violation or reputation change");
        confirm(hunter,gate,f.guilds,helper.getLevel().getGameTime());
        helper.assertTrue(GateEntryManager.isOccupied(gate) && f.state.investigations().size()==cases.size()+1
                && f.state.investigations().stream().anyMatch(c->c.subject().equals(hunter.getUUID())
                && c.offense()==CivicState.Offense.ILLEGAL_GATE_ENTRY && c.evidence().size()==1
                && c.evidence().getFirst().witness().equals(gate.getUUID()))
                && profile.publicReputation==standing-1 && profile.reputationLost==lost+1,
                "Actual confirmation must open one verified case and apply exactly one native standing loss");
        helper.assertTrue(GateAccessService.authorize(hunter,gate,Mode.SOLO).allowed(),
                "An investigation cannot strand the player");
        confirm(hunter,gate,f.guilds,helper.getLevel().getGameTime());
        GuildGateHelper.markGateCleared(helper.getLevel(),gate.getStringUUID());
        finish(hunter,f.guilds);
        finish(hunter,f.guilds);
        helper.assertTrue(!NativeGateClearance.unapproved(hunter) && !hunter.getPersistentData().hasUUID("hs_active_gate")
                && profile.publicReputation==standing-1 && profile.reputationLost==lost+1
                && f.state.investigations().size()==cases.size()+1
                && profile.soloGateClears==0 && profile.partyGateClears==0 && PlayerGuildFunds.balance(hunter)==balance,
                "Exit closes the original session without awarding an official clear or repeating the penalty");
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void publicUnclaimedGatePreservesNaturalFreeIndependentSolo(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var visitor = f.player(true);
            Entity gate = f.gate();
            long wallet = PlayerGuildFunds.balance(visitor.player);
            helper.assertTrue(f.state.gateRights().grants().isEmpty()
                            && f.guilds.getGuildForPlayer(visitor.player.getUUID()) == null
                            && GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed()
                            && GateEntryManager.buildSnapshot(visitor.player, gate, "").getBoolean("soloAllowed"),
                    "A naturally qualified independent Hunter needs no new permit or guild on a public unclaimed gate");
            GateEntryManager.handleAction(visitor.player, gate.getUUID().toString(), "solo");
            var session = visitor.player.getPersistentData();
            helper.assertTrue(session.hasUUID("hs_active_gate") && gate.getUUID().equals(session.getUUID("hs_active_gate"))
                            && session.getString("hs_active_gate_party_type").equals("SOLO")
                            && !session.hasUUID("hs_active_gate_guild")
                            && !session.getBoolean("hs_active_gate_permit_refund_pending")
                            && !GateOperationsManager.isOwnedGate(gate) && PlayerGuildFunds.balance(visitor.player) == wallet,
                    "The actual native public solo action begins freely without inventing guild membership or ownership");
            finish(visitor.player, f.guilds);
            f.assertNoEntry(visitor.player, gate, wallet, "Native cleanup closes the unconfirmed public transaction without a charge");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void foreignDirectActionsCannotSpendGoldOrAllocateNativeRaidState(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(false);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            visitor.state().golds = 200_000;
            visitor.player.getInventory().add(new ItemStack(Items.EMERALD, 7));
            ListTag inventory = visitor.player.getInventory().save(new ListTag()).copy();
            CompoundTag ownership = f.operation(gate).save();
            var before = GateEntryManager.buildSnapshot(visitor.player, gate, "");
            helper.assertTrue(!before.getBoolean("soloAllowed") && before.getLong("soloPermitCost") > 0,
                    "The actual underqualified native visitor would need the paid solo path if entry were lawful");
            for (String action : List.of("solo_permit", "solo", "guild_help", "public_team", "confirm_public_team",
                    "start_player_party", "join_occupied")) {
                GateEntryManager.handleAction(visitor.player, gate.getUUID().toString(), action);
                f.assertNoEntry(visitor.player, gate, 200_000,
                        "A direct native " + action + " packet cannot bypass the foreign owner's permission");
            }
            Method begin = GateEntryManager.class.getDeclaredMethod("beginRaid", ServerPlayer.class, Entity.class,
                    GuildData.class, List.class, String.class, GuildSavedData.class, long.class);
            begin.setAccessible(true);
            begin.invoke(null, visitor.player, gate, null, List.of(), "SOLO", f.guilds, before.getLong("soloPermitCost"));
            f.assertNoEntry(visitor.player, gate, 200_000,
                    "The fresh native transaction boundary also denies before preparation or debit when called without the menu dispatcher");
            helper.assertTrue(ownership.equals(f.operation(gate).save())
                            && inventory.equals(visitor.player.getInventory().save(new ListTag()))
                            && guild.deployments.isEmpty(),
                    "Denied native action packets preserve mining ownership, inventory and helper deployments");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void explicitGuildGrantOpensNativePromptWithoutConveyingOwnership(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(true);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            long wallet = PlayerGuildFunds.balance(visitor.player);
            int prompts = prompts().size();
            helper.assertTrue(Boolean.TRUE.equals(GateEntryManager.beforeGateEntry(helper.getLevel(), gate, visitor.player))
                            && prompts().size() == prompts,
                    "Foreign ownership denies a new interaction before the native prompt token is created");
            helper.assertTrue(!GateAccessService.grant(visitor.player, gate, visitor.player.getUUID(), Mode.BOTH, 3).ok(),
                    "A guildless recipient cannot issue itself the native owner's permission");
            helper.assertTrue(GateAccessService.grant(owner.player, gate, visitor.player.getUUID(), Mode.SOLO, 3).ok(),
                    "The real native guild master issues a gate-specific solo grant");
            helper.assertTrue(Boolean.TRUE.equals(GateEntryManager.beforeGateEntry(helper.getLevel(), gate, visitor.player))
                            && prompts().size() == prompts + 1,
                    "The scoped ownership redirect reaches the native prompt instead of bypassing entry preparation");
            helper.assertTrue(GateOperationsManager.isOwnedBy(gate, guild)
                            && f.guilds.getGuildForPlayer(visitor.player.getUUID()) == null
                            && !GateEntryManager.buildSnapshot(visitor.player, gate, "").getBoolean("ownedByGuild")
                            && GuildGateHelper.isGateReserved(gate),
                    "Permission leaves native ownership, truthful snapshot ownership, guildlessness and reservation intact");
            f.assertNoEntry(visitor.player, gate, wallet, "Opening the prompt cannot start or charge a raid");
            helper.assertTrue(!GateAccessService.authorize(visitor.player, gate, Mode.PARTY).allowed(),
                    "A SOLO grant cannot authorize a PARTY transaction");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void nativeGuildlessSoloEntryCommitAndRecordedClearBoundariesPreserveOwnership(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(true);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            Ownership ownership = f.ownership(gate);
            int gateRank = DungeonExpansionCompatibility.gateRank(gate);
            long wallet = PlayerGuildFunds.balance(visitor.player);
            helper.assertTrue(GateAccessService.grant(owner.player, gate, visitor.player.getUUID(), Mode.SOLO, 3).ok()
                            && GateEntryManager.buildSnapshot(visitor.player, gate, "").getBoolean("soloAllowed"),
                    "The independent visitor satisfies the unchanged native solo assessment and receives lawful entry");
            GateEntryManager.handleAction(visitor.player, gate.getUUID().toString(), "solo");
            var session = visitor.player.getPersistentData();
            helper.assertTrue(session.hasUUID("hs_active_gate") && session.getUUID("hs_active_gate").equals(gate.getUUID())
                            && session.getString("hs_active_gate_party_type").equals("SOLO")
                            && !session.hasUUID("hs_active_gate_guild") && !session.getBoolean("hs_active_gate_entered")
                            && gate.getPersistentData().getBoolean("hs_gate_entry_pending"),
                    "The real native solo action and portal interaction create the independent pending transaction");
            helper.assertTrue(PlayerGuildFunds.balance(visitor.player) == wallet && !GateEntryManager.isOccupied(gate),
                    "A naturally qualified solo starts free and does not claim occupancy before confirmation");

            // A boundary contract: no dungeon generation or combat is simulated by this invocation.
            confirm(visitor.player, gate, f.guilds, helper.getLevel().getGameTime());
            helper.assertTrue(session.getBoolean("hs_active_gate_entered") && GateEntryManager.isOccupied(gate)
                            && !gate.getPersistentData().getBoolean("hs_gate_entry_pending")
                            && ownership.equals(f.ownership(gate)) && GateOperationsManager.isOwnedBy(gate, guild),
                    "The native confirmation owner commits raid occupancy without transferring mining rights");
            helper.assertTrue(GateAccessService.revoke(owner.player, gate, visitor.player.getUUID()).ok()
                            && GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "Revoking future entry cannot strand the already confirmed independent raid");

            // Exercise the real recorded-clear consumer, not a combat or generated-dungeon claim.
            long before = f.data.getPlayerProfile(visitor.player.getUUID()).soloGateClears;
            GuildGateHelper.markGateCleared(helper.getLevel(), gate.getUUID().toString());
            finish(visitor.player, f.guilds);
            var profile = f.data.getPlayerProfile(visitor.player.getUUID());
            helper.assertTrue(profile.soloGateClears == before + 1 && profile.highestSoloGateRank == gateRank
                            && profile.partyGateClears == 0 && !session.hasUUID("hs_active_gate")
                            && f.guilds.getGuildForPlayer(visitor.player.getUUID()) == null,
                    "The native recorded-clear boundary credits exactly one guildless solo and closes its native session");
            finish(visitor.player, f.guilds);
            helper.assertTrue(profile.soloGateClears == before + 1,
                    "Replaying native cleanup after the session ended cannot grant another completed solo");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void allowedPaidSoloRetainsNativePendingDebitAndAbortRefund(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(false);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            visitor.state().golds = 200_000;
            helper.assertTrue(GateAccessService.grant(owner.player, gate, visitor.player.getUUID(), Mode.SOLO, 3).ok(),
                    "The native owner grants entry without granting solo capability or free payment");
            var snapshot = GateEntryManager.buildSnapshot(visitor.player, gate, "");
            long cost = snapshot.getLong("soloPermitCost");
            helper.assertTrue(!snapshot.getBoolean("soloAllowed") && cost > 0,
                    "A gate-rights grant leaves the original native paid-solo requirement intact");
            GateEntryManager.handleAction(visitor.player, gate.getUUID().toString(), "solo_permit");
            var session = visitor.player.getPersistentData();
            helper.assertTrue(session.hasUUID("hs_active_gate") && session.getBoolean("hs_active_gate_permit_refund_pending")
                            && session.getLong("hs_active_gate_permit_cost") == cost
                            && PlayerGuildFunds.balance(visitor.player) == 200_000 - cost,
                    "The real native action debits exactly its original solo fee and retains its pending refund checkpoint");
            finish(visitor.player, f.guilds);
            helper.assertTrue(PlayerGuildFunds.balance(visitor.player) == 200_000
                            && !session.hasUUID("hs_active_gate") && !session.getBoolean("hs_active_gate_permit_refund_pending")
                            && GateOperationsManager.isOwnedBy(gate, guild),
                    "Native cleanup refunds the failed unconfirmed entry once and preserves the owner's rights");
            finish(visitor.player, f.guilds);
            helper.assertTrue(PlayerGuildFunds.balance(visitor.player) == 200_000,
                    "Native cleanup replay cannot duplicate the refund");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void revokedExpiredAndChangedNativeOwnershipCannotReuseAnOldGrant(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(false);
            var buyer = f.player(false);
            GuildData guild = f.guild(owner);
            GuildData nextGuild = f.guild(buyer);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            visitor.state().golds = 200_000;
            f.grant(owner, visitor, gate, Mode.BOTH, 2);
            helper.assertTrue(GateAccessService.revoke(owner.player, gate, visitor.player.getUUID()).ok()
                            && !GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "Revocation immediately denies future entry without changing native ownership");
            f.grant(owner, visitor, gate, Mode.BOTH, 2);
            f.cycle(f.initialCycle + 2);
            GateEntryManager.handleAction(visitor.player, gate.getUUID().toString(), "solo_permit");
            f.assertNoEntry(visitor.player, gate, 200_000, "At the exact expiry cycle a stale native packet cannot start or pay");
            f.grant(owner, visitor, gate, Mode.BOTH, 3);
            var operation = f.operation(gate);
            long claimedAt = operation.claimedAtTick;
            operation.claimedAtTick++;
            helper.assertTrue(!GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "The same gate and guild cannot reuse a grant from another native claim generation");
            operation.claimedAtTick = claimedAt;
            UUID oldMaster = guild.ownerUUID;
            guild.ownerUUID = UUID.randomUUID();
            helper.assertTrue(!GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed()
                            && !GateAccessService.grant(owner.player, gate, visitor.player.getUUID(), Mode.BOTH, 3).ok(),
                    "A changed native master invalidates the old master's grant and issuing authority");
            guild.ownerUUID = oldMaster;
            helper.assertTrue("OK".equals(GateOperationsManager.transferRights(f.server, gate.getUUID(), guild, nextGuild))
                            && !GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "An actual native ownership transfer invalidates foreign entry before any new raid");
            helper.assertTrue("OK".equals(GateOperationsManager.transferRights(f.server, gate.getUUID(), nextGuild, guild))
                            && !GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "Transferring the same gate back does not revive permissions invalidated by the transition hook");
            f.grant(owner, visitor, gate, Mode.BOTH, 3);
            GateOperationsManager.release(owner.player, guild, gate.getUUID().toString());
            helper.assertTrue(!GateOperationsManager.isOwnedGate(gate), "The native master releases the real mining operation");
            f.claim(owner, guild, gate);
            helper.assertTrue(!GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "Release and reclaim in the same server tick cannot resurrect a previous permission");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void nativePartyReadinessDistanceAndEveryMembersGrantRemainRequired(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var leader = f.player(true);
            var member = f.player(true);
            f.online(leader.player);
            f.online(member.player);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            f.grant(owner, leader, gate, Mode.PARTY, 3);
            f.grant(owner, member, gate, Mode.PARTY, 3);
            GateRaidPartyManager.createLobby(leader.player, gate, f.guilds);
            GateRaidPartyManager.joinLobby(member.player, gate, f.guilds);
            helper.assertTrue(GateRaidPartyManager.lobbyPlayerCount(gate) == 2
                            && !GateRaidPartyManager.validateStart(leader.player, gate).allowed(),
                    "Lawful grants do not override the real native lobby's initial not-ready state");
            GateRaidPartyManager.toggleReady(leader.player, gate);
            GateRaidPartyManager.toggleReady(member.player, gate);
            helper.assertTrue(GateRaidPartyManager.validateStart(leader.player, gate).allowed(),
                    "Two online, nearby, ready, permitted independent players pass native start validation");
            GateAccessService.revoke(owner.player, gate, member.player.getUUID());
            helper.assertTrue(!GateRaidPartyManager.validateStart(leader.player, gate).allowed()
                            && GateRaidPartyManager.isReady(gate, member.player.getUUID())
                            && !GateAccessService.authorizeParty(leader.player, gate).allowed(),
                    "The transformed native successful-ready result is denied when any member loses entry permission");
            GateEntryManager.handleAction(leader.player, gate.getUUID().toString(), "start_player_party");
            f.assertNoEntry(leader.player, gate, PlayerGuildFunds.balance(leader.player),
                    "A stale ready-party action cannot start a raid using only the leader's permission");
            f.grant(owner, member, gate, Mode.PARTY, 3);
            member.player.setPos(gate.getX() + 65, gate.getY(), gate.getZ());
            helper.assertTrue(!GateRaidPartyManager.validateStart(leader.player, gate).allowed(),
                    "A valid grant does not weaken the native 64-block party distance limit");
            f.near(member.player, gate);
            GateRaidPartyManager.toggleReady(member.player, gate);
            helper.assertTrue(!GateRaidPartyManager.validateStart(leader.player, gate).allowed(),
                    "A valid grant still cannot convert a native not-ready failure into success");
            GateRaidPartyManager.toggleReady(member.player, gate);
            long wallet = PlayerGuildFunds.balance(leader.player);
            GateEntryManager.handleAction(leader.player, gate.getUUID().toString(), "start_player_party");
            var session = leader.player.getPersistentData();
            helper.assertTrue(session.hasUUID("hs_active_gate") && session.getUUID("hs_active_gate").equals(gate.getUUID())
                            && session.getString("hs_active_gate_party_type").equals("PLAYER_PARTY")
                            && gate.getPersistentData().getBoolean("hs_gate_entry_pending")
                            && !session.getBoolean("hs_active_gate_permit_refund_pending")
                            && PlayerGuildFunds.balance(leader.player) == wallet,
                    "The actual native start action begins the unchanged player-party transaction for two ready permitted humans");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void oneMemberNativeLobbyRequiresSoloPermissionDespiteItsPartyActionName(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var leader = f.player(true);
            f.online(leader.player);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            f.grant(owner, leader, gate, Mode.PARTY, 3);
            GateRaidPartyManager.createLobby(leader.player, gate, f.guilds);
            GateRaidPartyManager.toggleReady(leader.player, gate);
            helper.assertTrue(GateRaidPartyManager.lobbyPlayerCount(gate) == 1
                            && GateRaidPartyManager.isReady(gate, leader.player.getUUID())
                            && GateEntryManager.buildSnapshot(leader.player, gate, "").getBoolean("soloAllowed"),
                    "The native fixture is a ready one-human lobby whose independent leader is capable of natural solo entry");
            long wallet = PlayerGuildFunds.balance(leader.player);
            helper.assertTrue(!GateRaidPartyManager.validateStart(leader.player, gate).allowed(),
                    "A PARTY-only grant cannot exploit the native single-member lobby exception");
            GateEntryManager.handleAction(leader.player, gate.getUUID().toString(), "start_player_party");
            f.assertNoEntry(leader.player, gate, wallet,
                    "Naming an actually solo transaction start_player_party cannot avoid its SOLO permission requirement");
            f.grant(owner, leader, gate, Mode.SOLO, 3);
            helper.assertTrue(GateRaidPartyManager.validateStart(leader.player, gate).allowed(),
                    "The same ready native single-member lobby is allowed after receiving its actual SOLO entry permission");
            GateEntryManager.handleAction(leader.player, gate.getUUID().toString(), "start_player_party");
            helper.assertTrue(leader.player.getPersistentData().hasUUID("hs_active_gate")
                            && gate.getUUID().equals(leader.player.getPersistentData().getUUID("hs_active_gate"))
                            && gate.getPersistentData().getBoolean("hs_gate_entry_pending")
                            && PlayerGuildFunds.balance(leader.player) == wallet,
                    "Mode correction preserves the native singleton entry option for a naturally qualified, lawfully permitted leader");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void actualNativeSaveReloadRetainsGateIdentityModeAndOverlappingAuthority(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(true);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            f.grant(owner, visitor, gate, Mode.SOLO, 4);
            GateKey key = f.key(gate);
            var rule = f.state.gateRights().configure(key, 0, Restriction.ASSOCIATION, f.cycle());
            helper.assertTrue(!GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "An owner grant alone cannot override an overlapping Association restriction");
            helper.assertTrue(!GateAccessService.requestAssociationPermit(visitor.player, gate, Mode.SOLO).ok(),
                    "An unexpected overlapping restriction cannot be self-issued around native ownership");
            // Direct setup of a pre-existing overlapping mandate tests defensive loading;
            // the public configure control deliberately refuses to create this overlap.
            helper.assertTrue(f.state.gateRights().grant(new GateRightsState.Grant(key, visitor.player.getUUID(), Mode.SOLO,
                            Authority.ASSOCIATION, rule.mandate(), null, 0, rule.mandate(), f.cycle(), f.cycle() + 4), f.cycle())
                            && GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed(),
                    "Both independently recorded permissions are required for a pre-existing overlap");
            Entity associationGate = f.gate();
            f.state.gateRights().configure(f.key(associationGate), 0, Restriction.ASSOCIATION, f.cycle());
            long beforeRequest = PlayerGuildFunds.balance(visitor.player);
            helper.assertTrue(GateAccessService.requestAssociationPermit(visitor.player, associationGate, Mode.SOLO).ok()
                            && GateAccessService.authorize(visitor.player, associationGate, Mode.SOLO).allowed()
                            && PlayerGuildFunds.balance(visitor.player) == beforeRequest,
                    "A registered independent Hunter obtains actual Association entry permission without money or guild membership changes");
            long wallet = PlayerGuildFunds.balance(visitor.player);
            CompoundTag serialized = f.data.save(new CompoundTag(), helper.getLevel().registryAccess());
            HunterSocietySavedData loaded = load(serialized, helper.getLevel().registryAccess());
            var loadedServices = ((SocietyServicesCarrier) (Object) loaded).hg$getServices();
            helper.assertTrue(loadedServices != null && ((SocietyServicesCarrier) (Object) loaded).hg$getQuarantinedServices() == null,
                    "The actual native save loader restores healthy gate-rights service state");
            f.carrier.hg$setServices(loadedServices);
            helper.assertTrue(GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed()
                            && !GateAccessService.authorize(visitor.player, gate, Mode.PARTY).allowed()
                            && loaded.getGateMiningOperation(gate.getUUID()).guildId.equals(guild.id),
                    "The native save retains both permissions and native ownership while preserving the SOLO mode restriction");
            var rights = loadedServices.civic().gateRights();
            helper.assertTrue(!rights.hasGuildGrant(new GateKey(gate.getUUID(), "minecraft:the_nether"), visitor.player.getUUID(),
                                    Mode.SOLO, f.ownership(gate), f.cycle())
                            && !rights.hasAuthorityGrant(new GateKey(gate.getUUID(), "minecraft:the_nether"), visitor.player.getUUID(),
                                    Mode.SOLO, rule, f.cycle()),
                    "A persisted gate UUID cannot be replayed as permission in a different dimension");
            Entity anotherGate = f.gate();
            f.claim(owner, guild, anotherGate);
            GateEntryManager.handleAction(visitor.player, anotherGate.getUUID().toString(), "solo_permit");
            f.assertNoEntry(visitor.player, anotherGate, wallet, "A different real native gate cannot reuse a nearby gate's saved grant");
            rights.configure(key, 0, Restriction.GOVERNMENT, f.cycle());
            helper.assertTrue(!GateAccessService.authorize(visitor.player, gate, Mode.SOLO).allowed()
                            && !GateAccessService.requestAssociationPermit(visitor.player, gate, Mode.SOLO).ok(),
                    "Changing the civic mandate invalidates old Association permission and cannot be self-upgraded to government access");
        });
    }

    /** Controlled native dispatch and cancellation probe. Calls the real matcher and advances at its
     * recorded deadlines. This is not elapsed travel, a raid clear, or either seven-day recovery test. */
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void dueIndependentETrioReservesRechecksAndReleases(GameTestHelper helper) {
        withReadyFixture(helper,f -> {
            var gate=f.gate();
            var type=IndependentHunterWorldRuntime.class;
            var select=type.getDeclaredMethod("selectTeam",List.class,Set.class,int.class,Random.class);
            var match=type.getDeclaredMethod("matchSeekersToGates",MinecraftServer.class,ServerLevel.class,
                    GuildSavedData.class,HunterSocietySavedData.class,long.class,Random.class);
            var advance=type.getDeclaredMethod("advanceGroups",match.getParameterTypes());
            var eligible=type.getDeclaredMethod("eligibleLoadedGates",ServerLevel.class,GuildSavedData.class);
            for(var method:List.of(select,match,advance,eligible))method.setAccessible(true);
            var level=f.server.overworld();
            long now=level.getGameTime();
            String pending="huntersgates:independent_application_v1";
            String flag="huntersgates.alpha3.raidClearance";
            var roster=new ArrayList<SocietyHunterProfile>();
            String prior=System.getProperty(flag);
            try {
                System.setProperty(flag,"true");
                // Do not process anyone else's journey or use a different loaded Gate.
                helper.assertTrue(now>0 && DungeonExpansionCompatibility.gateRank(gate)==1
                        && HunterProgressionRules.gateTeamPower(1)==1100
                        && List.of(gate).equals(eligible.invoke(null,level,f.guilds))
                        && f.data.allHunterProfiles().stream().noneMatch(p->p.independentActivityGroupId!=null
                        || p.operationalState==HunterOperationalState.SEEKING_CONTRACT),
                        "Isolated capital needs one unclaimed E Gate and no competing independent activities");
                for(int i=0;i<3;i++) {
                    var rank=i==0?"C":"D";
                    var p=new SocietyHunterProfile(UUID.randomUUID(),null,"E trip "+i,rank,
                            List.of("Fighter","Healer","Assassin").get(i));
                    p.markIndependent();
                    p.level=1;
                    p.potential=50;
                    p.awakeningPower=List.of(602,289,259).get(i);
                    p.powerCeiling=List.of(693,346,301).get(i);
                    p.power=p.awakeningPower;
                    p.combatFatigue=0;
                    f.data.putHunterProfile(p);
                    roster.add(p);
                    var resident=f.countries.enroll(p.hunterId,false,"",gate.getX(),gate.getZ(),true,null,f.cycle());
                    f.state.observe(p.hunterId,false,p.name,resident.residence(),rank,CivicState.LicenseStatus.ACTIVE,f.cycle());
                    LifeService.enroll(SocietyServices.state(f.server).life(),p,f.cycle());
                    helper.assertTrue(p.isAvailable() && f.state.authorize(p.hunterId,0,f.countries,false,f.cycle()).allowed(),
                            "Current local Association license");
                }
                var tag=gate.getPersistentData();
                UUID cancelled=null;
                for(int attempt=0;attempt<2;attempt++) {
                    for(var p:roster) {
                        p.operationalState=HunterOperationalState.SEEKING_CONTRACT;
                        p.independentActivityStartedTick=Math.max(0,now-200);
                        p.independentActivityDueTick=now;
                    }
                    var third=roster.getLast();
                    var pair=(List<?>)select.invoke(null,new ArrayList<>(roster),Set.of(),1,new Random(10));
                    helper.assertTrue(pair.equals(roster.subList(0,2)) && roster.getFirst().power+roster.get(1).power==891,
                            "Native E early stop keeps C Fighter and D Healer");
                    third.independentActivityDueTick=now+1;
                    match.invoke(null,f.server,level,f.guilds,f.data,now,new Random(10));
                    helper.assertTrue(!tag.contains(pending) && roster.stream().allMatch(p->p.independentActivityGroupId==null
                            && p.independentActivityGateId==null && p.operationalState==HunterOperationalState.SEEKING_CONTRACT),
                            "Two due applicants cannot reserve the Gate or borrow a future third");
                    third.independentActivityDueTick=now;
                    match.invoke(null,f.server,level,f.guilds,f.data,now,new Random(10));
                    UUID group=third.independentActivityGroupId;
                    helper.assertTrue(group!=null && !group.equals(cancelled) && tag.getString(pending).startsWith(group+"/")
                            && roster.stream().allMatch(p->p.operationalState==HunterOperationalState.TRAVELING_TO_GATE
                            && group.equals(p.independentActivityGroupId) && gate.getUUID().equals(p.independentActivityGateId)
                            && p.independentActivityGateRank==1 && !p.isAvailable() && p.independentActivityDueTick>now),
                            "Actual native departure reserves exactly the three consenting Hunters");
                    long travel=roster.stream().mapToLong(p->p.independentActivityDueTick).max().orElseThrow();
                    advance.invoke(null,f.server,level,f.guilds,f.data,travel,new Random(10));
                    helper.assertTrue(roster.stream().allMatch(p->p.operationalState==HunterOperationalState.RAID_PREP
                            && p.independentActivityDueTick>travel) && !tag.getBoolean("hs_live_independent_raid"),
                            "Arrival still requires the original native preparation interval");
                    long ready=roster.stream().mapToLong(p->p.independentActivityDueTick).max().orElseThrow();
                    if(attempt==0) {
                        cancelled=group;
                        third.retirementRequested=true;
                        advance.invoke(null,f.server,level,f.guilds,f.data,ready,new Random(10));
                        helper.assertTrue(!tag.contains(pending) && !tag.getBoolean("hs_live_independent_raid")
                                && roster.stream().allMatch(p->!p.hasIndependentWorldActivity() && p.isAvailable()
                                && p.independentActivityGroupId==null && p.independentActivityGateId==null && p.raids==0),
                                "An invalidated member releases all reservations before occupation");
                        third.retirementRequested=false;
                    } else {
                        advance.invoke(null,f.server,level,f.guilds,f.data,ready-1,new Random(10));
                        helper.assertTrue(tag.contains(pending) && !tag.getBoolean("hs_live_independent_raid"),
                                "No occupation before the last deadline");
                        advance.invoke(null,f.server,level,f.guilds,f.data,ready,new Random(10));
                        helper.assertTrue(!tag.contains(pending) && tag.getBoolean("hs_live_independent_raid")
                                && group.equals(tag.getUUID("hs_live_independent_group"))
                                && roster.stream().allMatch(p->group.equals(p.independentActivityGroupId)
                                && p.operationalState==HunterOperationalState.RAIDING),
                                "Only the new matching group occupies this E Gate");
                    }
                }
            } finally {
                if(prior==null)System.clearProperty(flag);else System.setProperty(flag,prior);
                for(var p:roster) {
                    com.nexshey.huntersociety.presence.HunterPresenceManager.clearProfile(f.server,p);
                    f.data.allHunterProfiles().remove(p);
                }
            }
        });
    }

    /** D is the first unsupported independent party. Probe the real chooser and the pre-trip denial.
     * The portal supplies the existing fixture location only. This does not claim a D raid was run. */
    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void fiveLicensedDApplicantsCannotReserveAThreePlaceRoute(GameTestHelper helper) {
        withReadyFixture(helper,f -> {
            var site=f.gate();
            var roster=new ArrayList<SocietyHunterProfile>();
            var select=IndependentHunterWorldRuntime.class.getDeclaredMethod("selectTeam",
                    List.class,Set.class,int.class,Random.class);
            var maximum=IndependentHunterWorldRuntime.class.getDeclaredMethod("maximumTeamSize",int.class);
            maximum.setAccessible(true);
            select.setAccessible(true);
            int rank=2;
            int cap=(int)maximum.invoke(null,rank);
            long required=HunterProgressionRules.gateTeamPower(rank);
            helper.assertTrue(cap==3 && required>0,"The native D route must be requalified before expansion");
            try {
                for(int i=0;i<5;i++) {
                    var p=new SocietyHunterProfile(UUID.randomUUID(),null,"D applicant "+i,"D","Fighter");
                    p.markIndependent();
                    p.level=1;
                    p.potential=50;
                    p.awakeningPower=Math.toIntExact(required);
                    p.powerCeiling=p.awakeningPower;
                    p.power=p.awakeningPower;
                    p.combatFatigue=0;
                    f.data.putHunterProfile(p);
                    roster.add(p);
                    var citizen=f.countries.enroll(p.hunterId,false,"",site.getX(),site.getZ(),true,null,f.cycle());
                    f.state.observe(p.hunterId,false,p.name,citizen.residence(),"D",CivicState.LicenseStatus.ACTIVE,f.cycle());
                    LifeService.enroll(SocietyServices.state(f.server).life(),p,f.cycle());
                    helper.assertTrue(p.isAvailable() && f.state.authorize(p.hunterId,0,f.countries,false,f.cycle()).allowed(),
                            "Each applicant needs a current license and availability");
                }
                var report=com.huntersandgates.society.raid.NativeRaidRecruitment.inspectIndependent(rank,roster,Set.of());
                helper.assertTrue(report.rosterMet(),"The full five-person proposal meets the D legal minimum");
                var assigned=new java.util.HashSet<UUID>();
                var chosen=((List<?>)select.invoke(null,new ArrayList<>(roster),assigned,rank,new Random(1)))
                        .stream().map(SocietyHunterProfile.class::cast).toList();
                helper.assertTrue(chosen.size()>=2 && chosen.size()<=cap && roster.containsAll(chosen)
                                && chosen.stream().map(p->p.hunterId).distinct().count()==chosen.size()
                                && chosen.stream().mapToLong(p->p.power).sum()>=required,
                        "Real selector must return a powered but undersized native group");
                var others=roster.stream().filter(p->!chosen.contains(p)).toList();
                var result=com.huntersandgates.society.raid.NativeRaidRecruitment.propose(rank,5,null,
                        chosen,others,assigned,p->{throw new AssertionError("Unsupported route attempted admission");},
                        p->{throw new AssertionError("Unsupported route attempted encounter");});
                helper.assertTrue(result.status()==com.huntersandgates.society.raid.RaidRecruitment.Status.UNSUPPORTED_CAPACITY
                                && result.invitations().isEmpty() && assigned.isEmpty()
                                && roster.stream().allMatch(p->p.independentActivityGroupId==null
                                && p.independentActivityGateId==null && p.raids==0 && p.isAvailable()),
                        "A powerful prefix cannot reserve the D route or spend a raid");
            } finally {
                for(var p:roster) f.data.allHunterProfiles().remove(p);
            }
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    @SuppressWarnings("unchecked")
    public static void localIndependentPartyRejectsStaleMembersAndReplayedClear(GameTestHelper helper) {
        withReadyFixture(helper, f -> {
            var gate = f.gate();
            String runtime = IndependentHunterWorldRuntime.class.getName();
            int rank = DungeonExpansionCompatibility.gateRank(gate);
            helper.assertTrue(rank >= 1 && rank <= 9 && npcSelector(runtime, "canClaimForIndependentRaid", gate, f.guilds),
                    "A public, deployable local Gate is a native independent candidate");
            var select = IndependentHunterWorldRuntime.class.getDeclaredMethod("selectTeam",
                    List.class, Set.class, int.class, Random.class);
            select.setAccessible(true);
            var roster = new ArrayList<SocietyHunterProfile>();
            var storage = f.server.overworld().getDataStorage();
            var cache = ((WorkshopDataStorageAccessor)(Object)storage).huntersgates$cachedData();
            var key = cache.entrySet().stream().filter(e -> e.getValue() == f.data)
                    .map(Map.Entry::getKey).findFirst().orElseThrow();
            var registries = helper.getLevel().registryAccess();
            long required = HunterProgressionRules.gateTeamPower(rank);
            String partyRank = List.of("E","D","C","B","A","S").stream()
                    .filter(value -> HunterProgressionRules.rankScore(value) == rank).findFirst().orElseThrow();
            try {
                for (int i = 0; i < 2; i++) {
                    var p = new SocietyHunterProfile(UUID.randomUUID(), null, "Local " + i, partyRank, "Fighter");
                    p.markIndependent();
                    p.level = 1;
                    p.potential = 50;
                    p.awakeningPower = Math.toIntExact(required / 2 + 1);
                    p.powerCeiling = p.awakeningPower;
                    p.combatFatigue = 0;
                    p.marketGold = 100;
                    // The fixture needs both members to reach the native threshold.
                    p.power = Math.toIntExact(required / 2 + 1);
                    f.data.putHunterProfile(p);
                    roster.add(p);
                    var citizen = f.countries.enroll(p.hunterId, false, "", gate.getX(), gate.getZ(), true, null, f.cycle());
                    f.state.observe(p.hunterId, false, p.name, citizen.residence(), partyRank, CivicState.LicenseStatus.ACTIVE, f.cycle());
                    LifeService.enroll(SocietyServices.state(f.server).life(), p, f.cycle());
                    helper.assertTrue(citizen.city() == 0 && f.state.authorize(p.hunterId, 0, f.countries, false, f.cycle()).allowed()
                                    && p.isAvailableForPublicContract(f.server.overworld().getGameTime()) && p.isAvailable(),
                            "Local independent Hunter has Association clearance and public contract availability");
                }
                long beforeSelection = roster.stream().mapToLong(p -> p.power).sum();
                var party = (List<SocietyHunterProfile>)select.invoke(null, new ArrayList<>(roster), Set.of(), rank, new Random(1));
                com.mojang.logging.LogUtils.getLogger().info("HG_LOCAL_PARTY rank={} required={} selected={} details={} original={} compatible={} tactical={} current={}",
                        rank,required,party.size(),roster.stream().map(p->p.rank+":"+p.power+":"+p.powerCeiling+":"+p.status).toList(),
                        roster.stream().allMatch(p->f.data.getHunterProfile(p.hunterId)==p), LifeService.partyCompatible(roster),
                        com.huntersandgates.society.raid.NativeTacticalReadiness.approveIndependent(roster,rank),
                        com.huntersandgates.society.raid.NativeTacticalReadiness.currentIndependentParty(roster, Set.of()));
                var fresh = NativeSocietyPartyChecks.inspect(roster, Set.of(), rank, party);
                com.mojang.logging.LogUtils.getLogger().info("HG_PARTY_CHECK phase=fresh rank={} before={} tactics={} {}",
                        rank, beforeSelection, NativeTacticalReadiness.enabled(f.server, f.data), fresh);
                helper.assertTrue(party.size() == 2 && party.containsAll(roster)
                                && party.stream().mapToLong(p -> p.power).sum() >= required
                                && fresh.result() == NativeSocietyPartyChecks.Result.ROSTER_SHORT
                                && fresh.missingHunters() > 0 && fresh.rosterIssues() == 0
                                && fresh.selectedPower() >= fresh.required(),
                        "A two-Hunter selector control has combat power but lacks ordinary clearance. " + fresh);
                var ids = party.stream().map(p -> p.hunterId).toList();
                var reserved = Set.copyOf(ids);
                var stale = (List<?>)select.invoke(null, new ArrayList<>(roster), reserved, rank, new Random(1));
                helper.assertTrue(stale.isEmpty(), "The same native assignment set cannot supply a second party");
                var second = party.getLast();
                f.state.observe(second.hunterId, false, second.name, 0, partyRank, CivicState.LicenseStatus.SUSPENDED, f.cycle());
                helper.assertTrue(((List<?>)select.invoke(null, new ArrayList<>(roster), Set.of(), rank, new Random(1))).isEmpty(),
                        "Suspension invalidates the stale proposal even with optional tactics off");
                f.state.observe(second.hunterId, false, second.name, 0, partyRank, CivicState.LicenseStatus.ACTIVE, f.cycle());
                f.state.gateRights().configure(f.key(gate), 0, Restriction.ASSOCIATION, f.cycle());
                helper.assertTrue(!npcSelector(runtime, "canClaimForIndependentRaid", gate, f.guilds),
                        "A new restriction blocks the candidate before dispatch");
                f.state.gateRights().makePublic(f.key(gate));

                // Exercise the saved native group projection independently of the live dispatcher.
                var initial = f.data.save(new CompoundTag(), registries);
                var interrupted = load(initial.copy(), registries);
                var group = UUID.randomUUID();
                for (var id : ids) {
                    var p = interrupted.getHunterProfile(id);
                    p.independentActivityGroupId = group;
                    p.operationalState = HunterOperationalState.TRAVELING_TO_GATE;
                }
                var travelling = load(interrupted.save(new CompoundTag(), registries), registries);
                storage.set(key, travelling);
                var busy = ids.stream().map(travelling::getHunterProfile).toList();
                helper.assertTrue(busy.stream().allMatch(p -> group.equals(p.independentActivityGroupId)
                                && p.raids == 0 && p.marketGold == 100)
                                && !NativeTacticalReadiness.currentIndependentParty(busy, Set.of()),
                        "An interrupted group survives reload without a second assignment or premature reward");
                busy.getLast().status = HunterLifeStatus.DEAD;
                HunterMortality.remember(travelling, busy.getLast());
                var casualty = load(travelling.save(new CompoundTag(), registries), registries);
                storage.set(key, casualty);
                var lost = casualty.getHunterProfile(second.hunterId);
                helper.assertTrue(lost.status == HunterLifeStatus.DEAD && HunterMortality.recorded(casualty, second.hunterId)
                                && !NativeTacticalReadiness.currentIndependentParty(List.of(lost), Set.of())
                                && lost.raids == 0, "A saved casualty cannot rejoin or earn a fabricated result");

                // Separate uninterrupted control. Only the existing completion owner is invoked, exactly once.
                var active = load(initial, registries);
                storage.set(key, active);
                var members = ids.stream().map(active::getHunterProfile).toList();
                // Profile loading may change the available strength. Never settle a now-insufficient control.
                var restored = NativeSocietyPartyChecks.inspect(members, Set.of(), rank, members);
                var activeCivic = SocietyServices.state(f.server).civic();
                boolean cleared = members.stream().allMatch(p -> {
                    var license = activeCivic.registration(p.hunterId);
                    return license != null && license.status() == CivicState.LicenseStatus.ACTIVE
                            && activeCivic.authorize(p.hunterId, 0, f.countries, false, f.cycle()).allowed()
                            && p.isAvailableForPublicContract(f.server.overworld().getGameTime());
                });
                com.mojang.logging.LogUtils.getLogger().info("HG_PARTY_CHECK phase=restored rank={} cleared={} {}",
                        rank, cleared, restored);
                helper.assertTrue(NativeTacticalReadiness.currentIndependentParty(members, Set.of()) && cleared && restored.result() == NativeSocietyPartyChecks.Result.ROSTER_SHORT
                                && restored.missingHunters() == fresh.missingHunters() && restored.rosterIssues() == 0
                                && restored.selectedPower() >= restored.required()
                                && npcSelector(runtime, "canClaimForIndependentRaid", gate, f.guilds),
                        "Reload preserves the technical control and its headcount shortage. " + restored);
                // Replay the previously committed native result directly. This fixture never admits
                // a two-Hunter party through the ordinary Association entry path.
                var observations = new LinkedHashMap<UUID, CivicRaidObservation>();
                var mastery = new LinkedHashMap<UUID, Long>();
                for (var p : members) {
                    observations.put(p.hunterId, CivicRaidObservation.capture(p.hunterId, active.getSimulationCycle(),
                            p.raids, p.wins, p.losses));
                    mastery.put(p.hunterId, raidMastery(p) + Math.max(1L, Math.round(
                            HunterProgressionRules.adjustedRaidXp(p, rank, true) * (.85 + p.potential / 250.0))));
                }
                HunterLifeSimulation.recordRaidProfiles(ids, active, rank, true, new Random(7), false);
                var settled = load(active.save(new CompoundTag(), registries), registries);
                storage.set(key, settled);
                var civic = SocietyServices.state(f.server).civic();
                var before = civic.toJson();
                var profiles = ids.stream().map(id -> settled.getHunterProfile(id).save()).toList();
                CivicService.nativeRaidRecorded(f.server, settled, observations, true);
                CivicService.nativeRaidRecorded(f.server, settled, observations, false);
                helper.assertTrue(before.equals(civic.toJson())
                                && profiles.equals(ids.stream().map(id -> settled.getHunterProfile(id).save()).toList()),
                        "Replayed and conflicting observations leave the saved result unchanged");
                for (var id : ids) {
                    var p = settled.getHunterProfile(id);
                    var event = CivicState.derived(id, "native_raid", 1);
                    helper.assertTrue(p.raids == 1 && p.wins == 1 && p.losses == 0 && p.marketGold == 100
                                    && raidMastery(p) == mastery.get(id) && civic.registration(id).raids() == 1
                                    && civic.news().stream().filter(n -> n.id().equals(event)
                                            && n.topic() == CivicState.Topic.RAID_SUCCESS).count() == 1,
                            "One native progression award and one public clear per member, without changing the wallet");
                }
            } finally {
                storage.set(key, f.data);
                SocietyServices.nativeData(f.server);
                for (var p : roster) f.data.allHunterProfiles().remove(p);
            }
        });
    }

    private static long raidMastery(SocietyHunterProfile profile) {
        long total = profile.xp;
        for (int level = 1; level < profile.level; level++) total += HunterProgressionRules.xpForNextLevel(level);
        return total;
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void authorizedNpcGuildDispatchReservesOneGateAndOneFee(GameTestHelper helper) {
        withReadyFixture(helper, f -> {
            // One isolated native guild. Do not let any existing guild become the test responder.
            var level = helper.getLevel();
            var storage = f.server.overworld().getDataStorage();
            var cache = ((WorkshopDataStorageAccessor)(Object)storage).huntersgates$cachedData();
            var guildKey = cache.entrySet().stream().filter(e -> e.getValue() == f.guilds)
                    .map(Map.Entry::getKey).findFirst().orElseThrow();
            var societyKey = cache.entrySet().stream().filter(e -> e.getValue() == f.data)
                    .map(Map.Entry::getKey).findFirst().orElseThrow();
            var guilds = new GuildSavedData();
            var data = new HunterSocietySavedData();
            var services = new SocietyServicesState();
            ((SocietyServicesCarrier)(Object)data).hg$setServices(services);
            Entity gate = f.gate();
            try {
                storage.set(guildKey, guilds);
                storage.set(societyKey, data);
                helper.assertTrue(GuildSavedData.get(f.server.overworld()) == guilds
                                && SocietyServices.nativeData(f.server) == data,
                        "The isolated native owners must both be active");
                var guild = guilds.createGuild("Dispatch fixture", UUID.randomUUID(), "Home master");
                guild.level = 10;
                var profile = new SocietyGuildProfile(guild.id, "hg_dispatch_" + guild.id,
                        GuildStrategy.BALANCED, 1_000_000, 90);
                profile.targetRosterSize = 50;
                data.putProfile(profile);
                f.countries.registerGuild(guild.id, 0);
                var team = guild.teams.getFirst();
                var roles = List.of("Fighter", "Tanker", "Healer", "Fighter", "Mage", "Ranger", "Assassin");
                for (int i = 0; i < roles.size(); i++) {
                    var p = new SocietyHunterProfile(UUID.randomUUID(), guild.id, i == 0 ? guild.ownerName : "Squad " + i,
                            "C", roles.get(i));
                    p.level = 30;
                    p.potential = 50;
                    p.awakeningPower = 1_000;
                    p.powerCeiling = 2_000;
                    p.guildGrade = i == 0 ? GuildMemberGrade.GUILD_MASTER
                            : i == 1 ? GuildMemberGrade.VICE_MASTER : GuildMemberGrade.MEMBER;
                    HunterProgressionRules.recalculatePower(p);
                    data.putHunterProfile(p);
                    var member = new GuildHunter(p.hunterId, p.name, p.rank, p.hunterClass);
                    member.status = "idle";
                    guild.hunters.add(member);
                    if (i > 0) team.memberIds.add(p.hunterId);
                    f.countries.enroll(p.hunterId, false, "", gate.getX(), gate.getZ(), true, guild.id, 0);
                    services.civic().observe(p.hunterId, false, p.name, 0, p.rank, CivicState.LicenseStatus.ACTIVE, 0);
                }
                String runtime = "com.nexshey.huntersociety.gate.GateWorldRuntime";
                var start = Class.forName(runtime).getDeclaredMethod("tryStartNpcRaid", ServerLevel.class,
                        Entity.class, GuildSavedData.class, HunterSocietySavedData.class, long.class, Random.class);
                start.setAccessible(true);
                long before = GuildTreasuryManager.balance(guild, data);
                services.civic().gateRights().configure(f.key(gate), 0, Restriction.ASSOCIATION, 0);
                helper.assertTrue(!npcSelector(runtime, "isAvailableForNpcRaid", gate, guilds)
                                && GuildTreasuryManager.balance(guild, data) == before && !GateEntryManager.isOccupied(gate),
                        "A restricted Gate cannot become a dispatch candidate or incur an expense");
                services.civic().gateRights().makePublic(f.key(gate));
                helper.assertTrue(npcSelector(runtime, "isAvailableForNpcRaid", gate, guilds),
                        "The native autonomous selector authorizes the same public Gate");
                boolean started = (boolean)start.invoke(null, level, gate, guilds, data, level.getGameTime(), new Random(7));
                long paid = GuildTreasuryManager.balance(guild, data);
                var participants = GateEntryManager.occupiedHunterIds(gate);
                var assigned = Set.copyOf(participants);
                com.mojang.logging.LogUtils.getLogger().info(
                        "HG_GUILD_DISPATCH started={} selected={} fee={} eligibleSquad={}",
                        started, assigned.size(), before - paid, team.memberIds.size());
                helper.assertTrue(started && !assigned.isEmpty() && participants.size() == assigned.size()
                                && assigned.stream().allMatch(id -> guild.getHunter(id) != null)
                                && paid < before && paid >= 0 && GateEntryManager.isOccupied(gate),
                        "Only the native dispatcher may charge and commit a real NPC team");
                var access = level.registryAccess();
                var savedGuild = GuildData.load(guild.save(access), access);
                var savedData = load(data.save(new CompoundTag(), access), access);
                helper.assertTrue(!npcSelector(runtime, "isAvailableForNpcRaid", gate, guilds)
                                && GuildTreasuryManager.balance(guild, data) == paid
                                && GuildTreasuryManager.balance(savedGuild, savedData) == paid
                                && assigned.equals(Set.copyOf(GateEntryManager.occupiedHunterIds(gate)))
                                && savedData.recentOperations(guild.id, 20).isEmpty()
                                && assigned.stream().allMatch(id -> savedData.getHunterProfile(id).raids == 0),
                        "Committed occupancy blocks repeat selection and the saved debit precedes any raid reward");
            } finally {
                storage.set(societyKey, f.data);
                storage.set(guildKey, f.guilds);
                SocietyServices.nativeData(f.server);
            }
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void nativeAutonomousSelectorsAndClaimsRespectCivicRestrictionsBeforeCost(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            long treasury = GuildTreasuryManager.balance(guild, f.data);
            helper.assertTrue(npcSelector("com.nexshey.huntersociety.gate.GateWorldRuntime", "isAvailableForNpcRaid", gate, f.guilds)
                            && npcSelector("com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime", "canClaimForIndependentRaid", gate, f.guilds),
                    "Both actual native autonomous selectors retain their public, unused gate result");
            for (Restriction restriction : Restriction.values()) {
                f.state.gateRights().configure(f.key(gate), 0, restriction, f.cycle());
                helper.assertTrue(!npcSelector("com.nexshey.huntersociety.gate.GateWorldRuntime", "isAvailableForNpcRaid", gate, f.guilds)
                                && !npcSelector("com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime", "canClaimForIndependentRaid", gate, f.guilds),
                        "The transformed native selectors omit a " + restriction + " gate before dispatch or raid budgets");
                GateOperationsManager.claim(owner.player, guild, gate.getUUID().toString(), f.guilds);
                helper.assertTrue(f.data.getGateMiningOperation(gate.getUUID()) == null
                                && GuildTreasuryManager.balance(guild, f.data) == treasury
                                && !GuildGateHelper.isGateReserved(gate) && !GateEntryManager.isOccupied(gate)
                                && guild.deployments.isEmpty(),
                        "A restricted native claim cannot debit treasury, reserve a gate or allocate a deployment");
            }
            f.state.gateRights().makePublic(f.key(gate));
            helper.assertTrue(npcSelector("com.nexshey.huntersociety.gate.GateWorldRuntime", "isAvailableForNpcRaid", gate, f.guilds)
                            && npcSelector("com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime", "canClaimForIndependentRaid", gate, f.guilds),
                    "Removing the civic restriction restores the native public candidate without selecting a different team algorithm");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void publicPermissionDoesNotEraseNativeReservationOrGrantManagementAuthority(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(true);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            GuildGateHelper.reserveGate(gate, guild);
            helper.assertTrue(GuildGateHelper.prepareGateEntry(helper.getLevel(), gate, visitor.player)
                            && GuildGateHelper.isGateReserved(gate) && !GuildGateHelper.isGateInteracted(gate),
                    "An otherwise public gate still obeys the original SLR deployment reservation block");
            GuildGateHelper.clearReservation(gate);
            f.claim(owner, guild, gate);
            f.grant(owner, visitor, gate, Mode.BOTH, 3);
            CompoundTag operation = f.operation(gate).save();
            GateOperationsManager.release(visitor.player, guild, gate.getUUID().toString());
            GateOperationsManager.toggleMining(visitor.player, guild, gate.getUUID().toString(), "");
            GateOperationsManager.collectCrystals(visitor.player, guild, gate.getUUID().toString(), f.guilds);
            helper.assertTrue(operation.equals(f.operation(gate).save()) && GateOperationsManager.isOwnedBy(gate, guild),
                    "An entry permit cannot use native release, mining or collection management APIs as the guild master");
            helper.assertTrue(!GateAccessService.configure(visitor.player, gate, Restriction.GOVERNMENT).ok(),
                    "An ordinary permit holder cannot promote itself to civic configuration authority");
        });
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void otherDimensionCannotReserveAnOverworldRaidWhileCommittedReturnAndExitRemainOpen(GameTestHelper helper) throws Exception {
        withReadyFixture(helper, f -> {
            var owner = f.player(false);
            var visitor = f.player(true);
            GuildData guild = f.guild(owner);
            Entity gate = f.gate();
            f.claim(owner, guild, gate);
            f.grant(owner, visitor, gate, Mode.BOTH, 3);
            var nether = f.server.getLevel(Level.NETHER);
            helper.assertTrue(nether != null, "The real server has its native Nether level for a dimension-boundary fixture");
            visitor.player.setServerLevel(nether);
            try {
                var before = visitor.player.getPersistentData().copy();
                long wallet = PlayerGuildFunds.balance(visitor.player);
                String feedback = GateEntryManager.startRemoteMatchmaking(visitor.player, gate.getUUID().toString());
                helper.assertTrue(!GateAccessService.authorize(visitor.player, gate, Mode.PARTY).allowed()
                                && before.equals(visitor.player.getPersistentData())
                                && PlayerGuildFunds.balance(visitor.player) == wallet
                                && !gate.getPersistentData().getBoolean("hs_gate_entry_pending")
                                && !GateEntryManager.isOccupied(gate),
                        "The actual native remote-matchmaking API cannot create finder/reservation/raid state across dimensions: " + feedback);
                visitor.player.getPersistentData().putUUID("hs_active_gate", gate.getUUID());
                visitor.player.getPersistentData().putBoolean("hs_active_gate_entered", true);
                helper.assertTrue(GateAccessService.authorize(visitor.player, gate, Mode.PARTY).allowed(),
                        "A matching already confirmed native raid retains its return path across dimensions");
                visitor.player.getPersistentData().remove("hs_active_gate");
                visitor.player.getPersistentData().remove("hs_active_gate_entered");
                Entity exit = SololevelingModEntities.PORTAL_12.get().create(nether);
                helper.assertTrue(exit != null && !GuildGateHelper.isDeployableGate(exit)
                                && GateAccessService.authorize(visitor.player, exit, null).allowed(),
                        "The actual native dungeon-exit entity remains outside new Overworld raid authorization");
                exit.discard();
            } finally {
                visitor.player.getPersistentData().remove("hs_active_gate");
                visitor.player.getPersistentData().remove("hs_active_gate_entered");
                visitor.player.setServerLevel(helper.getLevel());
            }
        });
    }

    private static Map<?, ?> prompts() throws ReflectiveOperationException {
        Field field = GateEntryManager.class.getDeclaredField("PROMPTED_AT");
        field.setAccessible(true);
        return (Map<?, ?>) field.get(null);
    }

    private static void confirm(ServerPlayer player, Entity gate, GuildSavedData guilds, long tick) throws Exception {
        Method method = GateEntryManager.class.getDeclaredMethod("confirmActiveEntry", ServerPlayer.class, Entity.class,
                GuildSavedData.class, long.class);
        method.setAccessible(true);
        method.invoke(null, player, gate, guilds, tick);
    }

    private static void finish(ServerPlayer player, GuildSavedData guilds) throws Exception {
        Method method = GateEntryManager.class.getDeclaredMethod("finishRaid", ServerPlayer.class, GuildSavedData.class);
        method.setAccessible(true);
        method.invoke(null, player, guilds);
    }

    private static boolean npcSelector(String className, String name, Entity gate, GuildSavedData guilds) throws Exception {
        Method method = Class.forName(className).getDeclaredMethod(name, Entity.class, GuildSavedData.class);
        method.setAccessible(true);
        return (boolean) method.invoke(null, gate, guilds);
    }

    private static HunterSocietySavedData load(CompoundTag tag, HolderLookup.Provider registries) throws Exception {
        Method method = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
        method.setAccessible(true);
        return (HunterSocietySavedData) method.invoke(null, tag, registries);
    }

    /** Scoped real-native fixtures; private access only registers test identities or controls native completion boundaries. */
    static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final MinecraftServer server;
        final HunterSocietySavedData data;
        final GuildSavedData guilds;
        final SocietyServicesCarrier carrier;
        final SocietyServicesState previous;
        final Tag quarantine;
        final CivicState state;
        final CountryState countries;
        final Map<MinecraftServer, CountrySavedData> countryCache;
        final CountrySavedData previousCountries;
        final long initialCycle;
        final String previousCleared;
        final boolean previousSoloRequirement;
        final BlockPos fixtureOrigin;
        final List<TestHunters> players = new ArrayList<>();
        final List<ServerPlayer> online = new ArrayList<>();
        final List<GuildData> createdGuilds = new ArrayList<>();
        final List<Entity> gates = new ArrayList<>();

        Fixture(GameTestHelper helper) throws Exception {
            this(helper, null);
        }

        /** Explicit already-prepared arena anchor; historical callers retain their exact capital fixture. */
        @SuppressWarnings("unchecked")
        Fixture(GameTestHelper helper, BlockPos preparedOrigin) throws Exception {
            this.helper = helper;
            countries = new CountryState(56, new CountryConfig(1, 65_536, 0));
            var capital = countries.country(0).cities().getFirst();
            // Validate all placement before replacing any shared owner. A failed
            // constructor is not acquired by the caller's try-with-resources.
            fixtureOrigin = preparedOrigin == null
                    ? new ChunkPos(new BlockPos(capital.x(), 80, capital.z())).getMiddleBlockPosition(80)
                    : preparedOrigin.immutable();
            helper.assertTrue(countries.countryAt(fixtureOrigin.getX(), fixtureOrigin.getZ()) == 0,
                    "The selected native fixture anchor remains inside its unchanged synthetic country");
            server = helper.getLevel().getServer();
            data = HunterSocietySavedData.get(server.overworld());
            guilds = GuildSavedData.get(server.overworld());
            initialCycle = Math.max(0, data.getSimulationCycle());
            carrier = (SocietyServicesCarrier) (Object) data;
            previous = carrier.hg$getServices();
            quarantine = carrier.hg$getQuarantinedServices();
            Field countriesField = CountryServer.class.getDeclaredField("ACTIVE");
            countriesField.setAccessible(true);
            countryCache = (Map<MinecraftServer, CountrySavedData>) countriesField.get(null);
            previousCountries = CountryServer.data(server);
            previousCleared = SololevelingModVariables.MapVariables.get(server.overworld()).GatesCleared;
            previousSoloRequirement = HunterSocietyGameRules.soloPowerRequirement(helper.getLevel());
            var services = new SocietyServicesState();
            services.life().settings(false, true);
            state = services.civic();
            try {
                carrier.hg$setServices(services);
                carrier.hg$setQuarantinedServices(null);
                countryCache.put(server, new CountrySavedData(countries));
                SocietyServices.state(server);
                helper.getLevel().getGameRules().getRule(HunterSocietyGameRules.SOLO_POWER_REQUIREMENT).set(true, server);
            } catch (RuntimeException | Error failure) {
                restoreOwnerReferences();
                try {
                    helper.getLevel().getGameRules().getRule(HunterSocietyGameRules.SOLO_POWER_REQUIREMENT)
                            .set(previousSoloRequirement, server);
                } catch (RuntimeException | Error restorationFailure) {
                    failure.addSuppressed(restorationFailure);
                }
                throw failure;
            }
        }

        private void restoreOwnerReferences() {
            countryCache.put(server, previousCountries);
            carrier.hg$setServices(previous);
            carrier.hg$setQuarantinedServices(quarantine);
        }

        TestHunters player(boolean qualified) {
            TestHunters result = TestHunters.awakened(helper);
            players.add(result);
            result.player.setPos(fixtureOrigin.getX() + 0.5, fixtureOrigin.getY(), fixtureOrigin.getZ() + 0.5);
            result.player.setNoGravity(true);
            result.state().HunterRank = qualified ? 4 : 1;
            result.state().ranking = qualified ? "B" : "E";
            result.state().Level = qualified ? 60 : 1;
            result.state().golds = 10_000;
            data.getOrCreatePlayerProfile(result.player.getUUID());
            countries.enroll(result.player.getUUID(), true, "", result.player.getX(), result.player.getZ(), true, null, cycle());
            CivicService.registerPlayer(result.player);
            helper.assertTrue(state.registration(result.player.getUUID()) != null
                            && state.registration(result.player.getUUID()).status() == CivicState.LicenseStatus.ACTIVE,
                    "The fixture uses an actually awakened, registered native player");
            return result;
        }

        GuildData guild(TestHunters owner) {
            GuildData guild = guilds.createGuild("Gate rights fixture " + UUID.randomUUID().toString().substring(0, 8),
                    owner.player.getUUID(), "Native fixture master");
            helper.assertTrue(guild != null, "Native guild creation succeeds");
            createdGuilds.add(guild);
            guild.level = 10;
            data.putProfile(new SocietyGuildProfile(guild.id, "hg_gate_test_" + guild.id, GuildStrategy.BALANCED, 1_000_000, 90));
            var account = data.getOrCreatePlayerProfile(owner.player.getUUID());
            account.guildId = guild.id;
            account.role = PlayerGuildRole.OWNER;
            account.guildReputation = 90;
            data.getOrCreateGuildEconomyAccount(guild.id).treasury = 1_000_000;
            countries.registerGuild(guild.id, 0);
            return guild;
        }

        Entity gate() {
            Entity gate = SololevelingModEntities.PORTAL_1.get().create(helper.getLevel());
            helper.assertTrue(gate != null, "The pinned native portal entity factory is available");
            BlockPos position = fixtureOrigin.offset(1 + gates.size() * 2, 0, 0);
            gate.setPos(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
            gate.setNoGravity(true);
            if (gate instanceof Mob mob) mob.setNoAi(true);
            helper.assertTrue(helper.getLevel().addFreshEntity(gate), "The native gate is inserted into the real server entity lookup");
            gates.add(gate);
            helper.assertTrue(countries.countryAt(gate.getX(), gate.getZ()) == 0,
                    "The fixture must be inside its actual capital's jurisdiction: " + gate.blockPosition());
            helper.assertTrue(GuildGateHelper.isDeployableGate(gate),
                    "The fixture must retain the native deployable gate tag; removed=" + gate.isRemoved());
            helper.assertTrue(GuildGateHelper.findGate(helper.getLevel(), gate.getUUID()) == gate,
                    "The native UUID lookup must see the capital gate after batch chunk preparation; ticking="
                            + helper.getLevel().isPositionEntityTicking(gate.blockPosition()));
            for (TestHunters player : players) near(player.player, gate);
            return gate;
        }

        void near(ServerPlayer player, Entity gate) {
            player.setPos(gate.getX() - 1, gate.getY(), gate.getZ());
        }

        void claim(TestHunters owner, GuildData guild, Entity gate) {
            near(owner.player, gate);
            String response = GateOperationsManager.claim(owner.player, guild, gate.getUUID().toString(), guilds);
            helper.assertTrue(GateOperationsManager.isOwnedBy(gate, guild) && data.getGateMiningOperation(gate.getUUID()) != null,
                    "The real funded native master claims the gate: " + response);
        }

        GateMiningOperation operation(Entity gate) {
            var operation = data.getGateMiningOperation(gate.getUUID());
            helper.assertTrue(operation != null, "The real native saved mining operation exists");
            return operation;
        }

        Ownership ownership(Entity gate) {
            GateMiningOperation operation = operation(gate);
            return new Ownership(operation.guildId, guilds.getGuild(operation.guildId).ownerUUID, operation.claimedAtTick);
        }

        GateKey key(Entity gate) {
            return new GateKey(gate.getUUID(), gate.level().dimension().location().toString());
        }

        long cycle() { return Math.max(0, data.getSimulationCycle()); }

        void cycle(long cycle) throws Exception {
            Field field = HunterSocietySavedData.class.getDeclaredField("simulationCycle");
            field.setAccessible(true);
            field.setLong(data, cycle);
        }

        void grant(TestHunters owner, TestHunters recipient, Entity gate, Mode mode, int cycles) {
            var result = GateAccessService.grant(owner.player, gate, recipient.player.getUUID(), mode, cycles);
            helper.assertTrue(result.ok(), "The actual native owner issues the scoped grant: " + result.message());
        }

        @SuppressWarnings("unchecked")
        void online(ServerPlayer player) throws Exception {
            Field field = PlayerList.class.getDeclaredField("playersByUUID");
            field.setAccessible(true);
            Map<UUID, ServerPlayer> byId = (Map<UUID, ServerPlayer>) field.get(server.getPlayerList());
            byId.put(player.getUUID(), player);
            nativePlayers().add(player);
            online.add(player);
            helper.assertTrue(server.getPlayerList().getPlayer(player.getUUID()) == player,
                    "Native readiness resolves the fixture through the actual online player registry");
        }

        @SuppressWarnings("unchecked")
        private List<ServerPlayer> nativePlayers() throws Exception {
            Field field = PlayerList.class.getDeclaredField("players");
            field.setAccessible(true);
            return (List<ServerPlayer>) field.get(server.getPlayerList());
        }

        void assertNoEntry(ServerPlayer player, Entity gate, long wallet, String reason) {
            var tag = player.getPersistentData();
            helper.assertTrue(PlayerGuildFunds.balance(player) == wallet && !tag.hasUUID("hs_active_gate")
                            && !tag.getBoolean("hs_active_gate_permit_refund_pending")
                            && tag.getList("hs_active_gate_helpers", Tag.TAG_COMPOUND).isEmpty()
                            && !gate.getPersistentData().getBoolean("hs_gate_entry_pending")
                            && !GateEntryManager.isOccupied(gate), reason);
        }

        @Override
        @SuppressWarnings("unchecked")
        public void close() throws Exception {
            try {
                for (TestHunters player : players) {
                    if (player.player.getPersistentData().hasUUID("hs_active_gate")) finish(player.player, guilds);
                    for (Entity gate : gates) GateRaidPartyManager.leaveLobby(player.player, gate);
                    Method clear = GateEntryManager.class.getDeclaredMethod("removeTransientEntryState", UUID.class);
                    clear.setAccessible(true);
                    clear.invoke(null, player.player.getUUID());
                }
                Field field = PlayerList.class.getDeclaredField("playersByUUID");
                field.setAccessible(true);
                Map<UUID, ServerPlayer> byId = (Map<UUID, ServerPlayer>) field.get(server.getPlayerList());
                for (ServerPlayer player : online) {
                    byId.remove(player.getUUID(), player);
                    nativePlayers().remove(player);
                }
                for (Entity gate : gates) {
                    gate.discard();
                    data.removeGateMiningOperation(gate.getUUID());
                }
                for (GuildData guild : createdGuilds) {
                    data.removeGuildEconomyAccount(guild.id);
                    data.removeProfile(guild.id);
                    guilds.deleteGuild(guild.id);
                }
                for (TestHunters player : players) data.allPlayerProfiles().removeIf(profile -> profile.playerId.equals(player.player.getUUID()));
            } finally {
                try {
                    for (TestHunters player : players) player.close();
                    SololevelingModVariables.MapVariables.get(server.overworld()).GatesCleared = previousCleared;
                    helper.getLevel().getGameRules().getRule(HunterSocietyGameRules.SOLO_POWER_REQUIREMENT).set(previousSoloRequirement, server);
                    cycle(initialCycle);
                } finally {
                    restoreOwnerReferences();
                    data.setDirty();
                    guilds.markDirty();
                }
            }
        }
    }
}
