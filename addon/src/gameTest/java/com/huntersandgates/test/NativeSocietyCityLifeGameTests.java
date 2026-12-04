package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityFreightService;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityPropertyAccess;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityReconstruction;
import com.huntersandgates.citylife.TrainingService;
import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.families.fire.PowerFieldEntity;
import com.huntersandgates.families.sans.SansCombatStates;
import com.huntersandgates.families.sans.SansStanceController;
import com.huntersandgates.families.sans.SansSustainedProfiles;
import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.history.ChronicleCarrier;
import com.huntersandgates.history.ChronicleStorage;
import com.huntersandgates.history.CityChronicleSource;
import com.huntersandgates.history.StoryObjectives;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.TransportState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native service tests use explicit disposable facility fixtures; world generation acceptance is a separate lane. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCityLifeGameTests {
    private static final String BATCH="huntersgates_citylife";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void actualNativeSaveKeepsCivilianWalletsAndMigratesExactLegacyEnvelope(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,false)){
            var state=fixture.state;state.bind("a".repeat(64));
            for(int n=0;n<4;n++)state.registerFacility("f/0/0/house/"+n,"HOUSE",0,0,(n+1)+" Oak Street");
            state.registerFacility("f/0/0/shop/0","SHOP",0,0,"12 Oak Street");
            var civilian=state.civilians().iterator().next();
            helper.assertTrue(fixture.data.getHunterProfile(civilian.id())==null,"Civilian creation never creates a fake native Hunter or combat progression profile");
            helper.assertTrue(CityLifeService.spendCivilian(fixture.level.getServer(),civilian.id(),12)
                    &&CityLifeService.creditPublic(fixture.level.getServer(),0,12),"Existing shared-gold account transfers commit through the production adapter");
            CompoundTag nativeTag=fixture.data.save(new CompoundTag(),fixture.level.registryAccess());
            var restored=load(nativeTag,fixture.level.registryAccess());var recovered=((SocietyServicesCarrier)(Object)restored).hg$getServices();
            helper.assertTrue(recovered!=null&&CityLifeCodec.encode(recovered.cityLife()).equals(CityLifeCodec.encode(state))
                    &&restored.getHunterProfile(civilian.id())==null,"Native save/load retains exact households, wallets and independent civilian identity");
            CompoundTag legacy=nativeTag.copy();var envelope=legacy.getCompound(SocietyServicesStorage.TAG_KEY);
            envelope.putInt("schema",1);envelope.remove("citylife");envelope.remove("transport");
            var migrated=(SocietyServicesCarrier)(Object)load(legacy,fixture.level.registryAccess());
            helper.assertTrue(migrated.hg$getServices()!=null&&migrated.hg$getQuarantinedServices()==null
                    &&migrated.hg$getServices().cityLife().properties().isEmpty()&&migrated.hg$getServices().transport().trips().isEmpty(),
                    "Exact old native envelope migrates empty new domains while keeping all established native services");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void malformedCityModuleQuarantinesWholeNativeExtensionWithoutErasingOriginal(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,false)){
            CompoundTag valid=fixture.data.save(new CompoundTag(),fixture.level.registryAccess());
            for(int mode=0;mode<4;mode++){
                CompoundTag malformed=valid.copy();CompoundTag envelope=malformed.getCompound(SocietyServicesStorage.TAG_KEY);
                if(mode==0)envelope.putInt("schema",99);
                else if(mode==1)envelope.putString("citylife","not bytes");
                else if(mode==2)envelope.remove("transport");
                else envelope.putByteArray("citylife",new byte[]{(byte)0xff});
                var loaded=load(malformed,fixture.level.registryAccess());var carrier=(SocietyServicesCarrier)(Object)loaded;
                helper.assertTrue(carrier.hg$getServices()==null&&carrier.hg$getQuarantinedServices()!=null,"Malformed module cannot publish a partially usable economy");
                CompoundTag saved=loaded.save(new CompoundTag(),fixture.level.registryAccess());
                helper.assertTrue(saved.get(SocietyServicesStorage.TAG_KEY).equals(envelope),"Original unreadable entire extension survives the actual native save method by value");
            }
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void finishedDeedPurchaseUsesNativeGoldAndPreventsStaleOrUnreadyTransactions(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var buyer=TestHunters.unawakened(helper);var stranger=TestHunters.unawakened(helper)){
            buyer.state().golds=100_000;stranger.state().golds=100_000;
            String id=fixture.home.id();var property=fixture.state.property(id);long publicBefore=fixture.state.publicBalance(0),version=property.version();
            helper.assertTrue(CityLifeService.purchase(buyer.player,id,version).ok(),"An independent unawakened player can buy a completed furnished listing using native gold");
            helper.assertTrue(PlayerGuildFunds.balance(buyer.player)==30_000&&fixture.state.publicBalance(0)==publicBefore+70_000
                    &&property.owner().id().equals(buyer.player.getUUID()),"One native-wallet debit and funded public credit transfer the exact deed");
            helper.assertTrue(!CityLifeService.purchase(stranger.player,id,version).ok()&&PlayerGuildFunds.balance(stranger.player)==100_000,
                    "A stale competing listing cannot charge a second buyer or duplicate ownership");
            BlockPos privateRoom=fixture.home.entrance().relative(Direction.SOUTH,2).atY(fixture.home.privateFloorY());
            helper.assertTrue(CityLifeService.mayUse(buyer.player,privateRoom,true)&&!CityLifeService.mayUse(stranger.player,privateRoom,false),"Actual world-volume access checks use registered owner identity");
            fixture.registerPlayer(buyer.player);fixture.registerPlayer(stranger.player);
            long beforeGrant=property.version();
            helper.assertTrue(CityLifeService.accessQuoted(buyer.player,id,beforeGrant,stranger.player.getUUID(),true).ok()
                    &&CityLifeService.mayUse(stranger.player,privateRoom,false)&&!CityLifeService.mayUse(stranger.player,privateRoom,true),
                    "An exact owner guest quote grants native entry, never building alteration");
            helper.assertTrue(!CityLifeService.accessQuoted(buyer.player,id,beforeGrant,stranger.player.getUUID(),false).ok(),
                    "Stale guest direction cannot revoke a later deed version");
            helper.assertTrue(CityLifeService.replaceKeycard(stranger.player,id,property.version()).ok()
                    &&CityLifeService.carriesCurrentKeycard(stranger.player,property)
                    &&!CityLifeService.replaceKeycard(stranger.player,id,property.version()).ok(),"Named guest receives one current native keycard");
            helper.assertTrue(CityLifeService.accessQuoted(buyer.player,id,property.version(),stranger.player.getUUID(),false).ok()
                    &&!CityLifeService.mayUse(stranger.player,privateRoom,false)&&!CityLifeService.carriesCurrentKeycard(stranger.player,property)
                    &&!CityLifeService.replaceKeycard(stranger.player,id,property.version()).ok(),"Revoked guest cannot reuse or replace a retained card");
            var transport=SocietyServices.state(fixture.level.getServer()).transport();
            transport.configurePassportChecks(true);
            var nbt=com.huntersandgates.transport.service.TransportCodec.encode(transport);
            helper.assertTrue(com.huntersandgates.transport.service.TransportCodec.decode(nbt).passportChecks(),"Opt-in passport policy survives native NBT");
            nbt.getCompound("options").remove("passports");
            helper.assertTrue(!com.huntersandgates.transport.service.TransportCodec.decode(nbt).passportChecks(),"Legacy transport saves retain their original permissive policy");
            String hotel=fixture.hotel.id();long original=PlayerGuildFunds.balance(buyer.player);
            helper.assertTrue(CityLifeService.rent(buyer.player,hotel,2,fixture.state.property(hotel).version()).ok()
                    &&PlayerGuildFunds.balance(buyer.player)==original-60,"An actual hotel stay pays the native wallet for its bounded society-cycle duration");
            var restored=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
            helper.assertTrue(restored.hg$getServices().cityLife().property(id).owner().id().equals(buyer.player.getUUID())
                    &&restored.hg$getServices().cityLife().property(hotel).renter().equals(buyer.player.getUUID()),"Deed, guests and lease survive the authoritative native checkpoint");
            InfrastructureServer.clear(fixture.level);long balance=PlayerGuildFunds.balance(buyer.player);
            helper.assertTrue(!CityLifeService.purchase(buyer.player,fixture.training.id(),fixture.state.property(fixture.training.id()).version()).ok()
                    &&PlayerGuildFunds.balance(buyer.player)==balance,"An unready physical property cannot be sold from a mere metadata record");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void realPlayerEntryEnforcesDeedAndRevokedGuestsCanExitSafely(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var owner=TestHunters.unawakened(helper);var guest=TestHunters.unawakened(helper)){
            owner.state().golds=100_000;helper.assertTrue(CityLifeService.purchase(owner.player,fixture.home.id(),0).ok(),"A built deed is purchased with native gold");
            BlockPos inside=fixture.home.entrance().relative(Direction.SOUTH,3).atY(fixture.home.privateFloorY());fixture.level.setBlock(inside.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
            fixture.level.setBlock(inside,Blocks.AIR.defaultBlockState(),3);fixture.level.setBlock(inside.above(),Blocks.AIR.defaultBlockState(),3);
            Vec3 interior=Vec3.atBottomCenterOf(inside),outside=Vec3.atBottomCenterOf(fixture.home.entrance());
            guest.player.setPos(outside);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(guest.player));
            Vec3 lobby=Vec3.atBottomCenterOf(fixture.home.entrance().relative(Direction.SOUTH,3));guest.player.setPos(lobby);CityPropertyAccess.enforce(guest.player);
            helper.assertTrue(guest.player.position().equals(lobby)&&CityLifeService.mayUse(guest.player,BlockPos.containing(lobby),false)
                    &&!CityLifeService.mayUse(owner.player,BlockPos.containing(lobby),true),"The penthouse leaves its shared lower-floor lobby accessible and outside the private alteration deed");
            guest.player.setPos(interior);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(guest.player));
            helper.assertTrue(!fixture.home.usableBounds().contains(guest.player.position()),"The actual server player tick ejects unauthorized entry through the open door to a loaded exterior point");
            helper.assertTrue(CityLifeService.mayUse(guest.player,fixture.home.terminal(),false),"The listing terminal remains accessible outside the protected interior");
            helper.assertTrue(CityLifeService.access(owner.player,fixture.home.id(),guest.player.getUUID(),true).ok(),"Owner grants the actual visitor permission");
            guest.player.setPos(interior);CityPropertyAccess.enforce(guest.player);
            helper.assertTrue(guest.player.position().equals(interior),"An authorized guest can physically enter without being moved");
            helper.assertTrue(CityLifeService.access(owner.player,fixture.home.id(),guest.player.getUUID(),false).ok(),"Owner revokes access while the guest is inside");
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(guest.player));
            helper.assertTrue(!fixture.home.usableBounds().contains(guest.player.position())&&fixture.level.noCollision(guest.player),"Revocation produces a collision-free exit rather than trapping the occupant inside");
            owner.player.setPos(interior);CityPropertyAccess.enforce(owner.player);helper.assertTrue(owner.player.position().equals(interior),"The deed holder remains authorized");
            owner.player.setPos(outside);CityPropertyAccess.enforce(owner.player);helper.assertTrue(owner.player.position().equals(outside),"The owner can leave the property normally");
            var saved=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
            fixture.carrier.hg$setServices(saved.hg$getServices());guest.player.setPos(interior);CityPropertyAccess.enforce(guest.player);
            helper.assertTrue(!fixture.home.usableBounds().contains(guest.player.position()),"Physical denial and revoked access survive the real native save/load boundary");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void ownedIslandKeepsItsFerryCounterAndPierPublicWhileItsHomeRemainsPrivate(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true,FacilityKind.ISLAND_ESTATE);var owner=TestHunters.unawakened(helper);var visitor=TestHunters.unawakened(helper)){
            var island=InfrastructureServer.planFor(fixture.level).orElseThrow().facilities().stream().filter(f->f.kind()==FacilityKind.ISLAND_ESTATE).findFirst().orElseThrow();
            owner.state().golds=1_000_000;
            helper.assertTrue(CityLifeService.purchase(owner.player,island.id(),0).ok(),"The real paid island deed must be owned before testing public ferry access");
            var box=island.footprint();
            for(var local:List.of(new BlockPos(31,1,6),new BlockPos(51,1,30),new BlockPos(44,1,56),new BlockPos(31,0,62))){
                var point=local.offset(box.minX(),island.groundY(),box.minZ());
                fixture.level.setBlock(point.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                fixture.level.setBlock(point,Blocks.AIR.defaultBlockState(),3);fixture.level.setBlock(point.above(),Blocks.AIR.defaultBlockState(),3);
                var position=Vec3.atBottomCenterOf(point);visitor.player.setPos(position);CityPropertyAccess.enforce(visitor.player);
                helper.assertTrue(visitor.player.position().equals(position)&&CityLifeService.mayUse(visitor.player,point,false)
                        &&!CityLifeService.mayUse(visitor.player,point,true)&&!CityLifeService.mayUse(owner.player,point,true),
                        "The bounded public ferry passage remains usable but cannot be demolished by its island owner or visitor");
            }
            var inside=new BlockPos(box.minX()+31,island.groundY()+1,box.minZ()+10);
            var apron=new BlockPos(box.minX()+32,island.groundY()+1,box.minZ()+50);
            helper.assertTrue(!CityLifeService.mayUse(visitor.player,inside,false)&&!CityLifeService.mayUse(visitor.player,apron,false)
                    &&CityLifeService.mayUse(owner.player,inside,true),"Public ferry access cannot unlock the home or private helicopter apron");
            visitor.player.setPos(Vec3.atBottomCenterOf(inside));CityPropertyAccess.enforce(visitor.player);
            helper.assertTrue(island.publicPassage(visitor.player.blockPosition()),"Unauthorized entry returns the visitor to the already loaded public pier");
            var loaded=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
            fixture.carrier.hg$setServices(loaded.hg$getServices());
            helper.assertTrue(CityLifeService.mayUse(visitor.player,island.entrance(),false)&&!CityLifeService.mayUse(visitor.player,inside,false),
                    "Public ferry access and private ownership survive the native society save and load");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void physicalPracticeContainsTargetsSuppressesDropsAndCleansGravityAtExit(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var actor=TestHunters.awakened(helper)){
            actor.state().Player=true;actor.state().Level=20;actor.state().golds=100_000;fixture.buildArena();actor.player.setPos(Vec3.atCenterOf(fixture.training.entrance()));
            var started=TrainingService.start(actor.player,fixture.training.id(),CityLifeState.Equipment.DUMMY,CityLifeState.Grade.E);
            helper.assertTrue(started.ok()&&TrainingService.active(actor.player),"Actual paid practice creates a bounded session in a loaded physical arena");
            var arena=fixture.training.rooms().stream().filter(r->r.kind().equals("combat_arena")).findFirst().orElseThrow();
            var targets=fixture.level.getEntitiesOfClass(Husk.class,arena.bounds(),e->e.getPersistentData().getBoolean(TrainingService.SIMULATION));
            helper.assertTrue(targets.size()==1,"One actual native Husk serves as the adjustable practice target");
            Husk target=targets.getFirst();var bystander=EntityType.VILLAGER.create(fixture.level);bystander.moveTo(actor.player.getX()+2,actor.player.getY(),actor.player.getZ(),0,0);fixture.level.addFreshEntity(bystander);
            helper.assertTrue(!TrainingService.allowedTarget(actor.player,bystander)&&TrainingService.allowedTarget(actor.player,target),"Shared power and ordinary damage boundaries isolate participants from civilian bystanders");
            float health=bystander.getHealth();bystander.hurt(fixture.level.damageSources().playerAttack(actor.player),4);
            helper.assertTrue(bystander.getHealth()==health,"The real NeoForge incoming-damage event suppresses out-of-session melee damage");
            target.hurt(fixture.level.damageSources().playerAttack(actor.player),1000);
            helper.assertTrue(target.isRemoved()&&fixture.level.getEntitiesOfClass(ItemEntity.class,arena.bounds()).isEmpty(),"The actual death boundary discards the simulated opponent without item drops");
            helper.assertTrue(TrainingService.stop(actor.player,true,"Native test complete").ok()&&!TrainingService.active(actor.player)
                    &&fixture.state.trainingSessions().isEmpty()&&fixture.state.reports().size()==1,"Exit clears participants, runtime state and active save reservation exactly once");
            var report=fixture.state.reports().iterator().next();
            helper.assertTrue(report.hits()>0&&report.damage()>0&&report.damage()<=20&&actor.player.totalExperience==0
                            &&actor.state().Level==20&&PlayerGuildFunds.balance(actor.player)==99_980,
                    "Measured damage is actual health loss rather than overkill, and a System participant gains neither vanilla XP, native levels nor gold from a simulation");
            var property=fixture.state.property(fixture.training.id());helper.assertTrue(CityLifeService.purchase(actor.player,property.id(),property.version()).ok(),"Independent players can own a built private facility");
            helper.assertTrue(CityLifeService.install(actor.player,property.id(),CityLifeState.Equipment.GRAVITY,CityLifeState.Grade.A).ok(),"Professional installation upgrades an existing reserved gravity chamber");
            actor.player.setPos(Vec3.atCenterOf(fixture.training.entrance()));double gravity=actor.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY);
            helper.assertTrue(TrainingService.start(actor.player,property.id(),CityLifeState.Equipment.GRAVITY,CityLifeState.Grade.E).ok()
                    &&actor.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY)>gravity,"Real movement gravity changes for a paid installed scenario");
            TrainingService.stop(actor.player,false,"Emergency stop");helper.assertTrue(actor.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY)==gravity,"Emergency exit restores the original gravity without altering other modifiers");
            bystander.discard();
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void realExplosionReconstructionNeverOverwritesPrivateInventoryOrReplacementBlocks(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var owner=TestHunters.unawakened(helper)){
            owner.state().golds=100_000;helper.assertTrue(CityLifeService.purchase(owner.player,fixture.home.id(),0).ok(),"Fixture acquires a real deed through native gold");
            BlockPos owned=fixture.home.entrance().relative(Direction.SOUTH,4).atY(fixture.home.privateFloorY());fixture.level.setBlock(owned,Blocks.CHEST.defaultBlockState(),3);
            var chest=(ChestBlockEntity)fixture.level.getBlockEntity(owned);chest.setItem(0,new ItemStack(Items.DIAMOND,3));
            fixture.level.explode(null,owned.getX()+.5,owned.getY()+.5,owned.getZ()+.5,4,Level.ExplosionInteraction.BLOCK);
            helper.assertTrue(fixture.level.getBlockEntity(owned) instanceof ChestBlockEntity protectedChest&&protectedChest.getItem(0).getCount()==3,
                    "An actual explosion preserves owned building blocks and existing inventory contents");
            BlockPos publicBlock=fixture.workshop.entrance().relative(Direction.SOUTH,4);fixture.level.setBlock(publicBlock,Blocks.BRICKS.defaultBlockState(),3);
            fixture.level.explode(null,publicBlock.getX()+.5,publicBlock.getY()+.5,publicBlock.getZ()+.5,4,Level.ExplosionInteraction.BLOCK);
            helper.assertTrue(fixture.level.getBlockState(publicBlock).isAir()&&!fixture.state.repairs().isEmpty(),"Actual public infrastructure destruction records a bounded original-block reconstruction job");
            var occupant=EntityType.HUSK.create(fixture.level);occupant.setNoAi(true);occupant.setNoGravity(true);occupant.setPos(Vec3.atBottomCenterOf(publicBlock));fixture.level.addFreshEntity(occupant);
            long balance=fixture.state.totalGold();for(int i=0;i<32;i++)CityReconstruction.advance(fixture.level,fixture.state,CityLifeService.cycle(fixture.level.getServer())+1,8);
            helper.assertTrue(fixture.level.getBlockState(publicBlock).isAir(),"A real living occupant postpones reconstruction without being entombed");occupant.discard();
            var loose=new ItemEntity(fixture.level,publicBlock.getX()+.5,publicBlock.getY()+.25,publicBlock.getZ()+.5,new ItemStack(Items.IRON_INGOT,2));fixture.level.addFreshEntity(loose);
            for(int i=0;i<32;i++)CityReconstruction.advance(fixture.level,fixture.state,CityLifeService.cycle(fixture.level.getServer())+1,8);
            helper.assertTrue(fixture.level.getBlockState(publicBlock).is(Blocks.BRICKS)&&fixture.state.totalGold()==balance,
                    "A funded workshop restores the recorded public block while conserving treasury and employer gold");
            helper.assertTrue(!loose.isRemoved()&&loose.getItem().getCount()==2,"Loose possessions remain intact while reconstruction resumes after the occupant leaves");loose.discard();
            BlockPos replacement=publicBlock.offset(2,0,0);fixture.level.setBlock(replacement,Blocks.BRICKS.defaultBlockState(),3);
            CityReconstruction.observe(fixture.level,List.of(replacement));fixture.level.setBlock(replacement,Blocks.GOLD_BLOCK.defaultBlockState(),3);
            for(int i=0;i<32;i++)CityReconstruction.advance(fixture.level,fixture.state,CityLifeService.cycle(fixture.level.getServer())+2,8);
            helper.assertTrue(fixture.level.getBlockState(replacement).is(Blocks.GOLD_BLOCK),"Reconstruction never overwrites a newer replacement or player item");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=180)
    public static void discoveredBossReplayContainsNativeEffectsProjectilesAndPaysNoRealLoot(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var actor=TestHunters.awakened(helper)){
            actor.state().golds=100_000;fixture.buildArena();actor.player.setPos(Vec3.atCenterOf(fixture.training.entrance()));
            helper.assertTrue(!TrainingService.replay(actor.player,fixture.training.id(),"minecraft:wither",CityLifeState.Grade.E).ok(),"Undiscovered bosses cannot be selected from a public terminal");
            fixture.data.getOrCreatePlayerProfile(actor.player.getUUID()).soloGateClears=1;
            actor.player.awardStat(net.minecraft.stats.Stats.ENTITY_KILLED.get(EntityType.HUSK));
            actor.player.awardStat(net.minecraft.stats.Stats.ENTITY_KILLED.get(EntityType.WITHER));
            helper.assertTrue(TrainingService.discoveredEncounters(actor.player).size()==2,"Replay choices come from actual personal native encounter history and kill statistics");
            helper.assertTrue(TrainingService.replay(actor.player,fixture.training.id(),"minecraft:husk",CityLifeState.Grade.E).ok(),"A personally discovered enemy can be physically replayed");
            fixture.registerPlayer(actor.player);TrainingService.tick(fixture.level.getServer(),fixture.state);
            helper.assertTrue(TrainingService.active(actor.player),"Standing on the arena floor remains inside containment after the actual session tick");
            var arena=fixture.training.rooms().stream().filter(r->r.kind().equals("combat_arena")).findFirst().orElseThrow();
            var husk=fixture.level.getEntitiesOfClass(Husk.class,arena.bounds()).getFirst();
            actor.player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.HUNGER,200),husk);
            helper.assertTrue(actor.player.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER),"A real native simulation attack can produce its native debuff during practice");
            TrainingService.stop(actor.player,false,"Safety exit");helper.assertTrue(!actor.player.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER)
                    &&!actor.player.getPersistentData().contains("huntersgates:training_effect_cleanup"),"Emergency exit removes only recorded simulation debuffs and their restart cleanup marker");
            var property=fixture.state.property(fixture.training.id());helper.assertTrue(CityLifeService.purchase(actor.player,property.id(),property.version()).ok(),"The independent player purchases real containment");
            helper.assertTrue(CityLifeService.install(actor.player,property.id(),CityLifeState.Equipment.SIMULATION,CityLifeState.Grade.A).ok()
                    &&CityLifeService.install(actor.player,property.id(),CityLifeState.Equipment.SIMULATION,CityLifeState.Grade.S).ok(),"Funded professional installations reach a boss-capable facility grade sequentially");
            actor.player.setPos(Vec3.atCenterOf(fixture.training.entrance()));helper.assertTrue(TrainingService.replay(actor.player,property.id(),"minecraft:wither",CityLifeState.Grade.S).ok(),"A discovered boss is admitted only with sufficient purchased containment");
            var boss=fixture.level.getEntitiesOfClass(net.minecraft.world.entity.boss.wither.WitherBoss.class,arena.bounds()).getFirst();
            var grief=new net.neoforged.neoforge.event.entity.EntityMobGriefingEvent(fixture.level,boss);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(grief);
            helper.assertTrue(!grief.canGrief(),"The actual native mob-griefing event prohibits simulated boss block damage");
            var skull=EntityType.WITHER_SKULL.create(fixture.level);skull.setOwner(boss);skull.moveTo(arena.minX()-2,arena.minY()+1,arena.minZ()+2,0,0);fixture.level.addFreshEntity(skull);
            helper.assertTrue(skull.isRemoved(),"A real native boss projectile cannot escape the registered simulation room");
            boss.hurt(fixture.level.damageSources().playerAttack(actor.player),100_000);
            helper.assertTrue(boss.isRemoved()&&fixture.level.getEntitiesOfClass(ItemEntity.class,arena.bounds()).isEmpty(),"Defeating the actual native boss entity cannot create nether stars, XP items or raid loot");
            TrainingService.stop(actor.player,true,"Native boss replay complete");
            helper.assertTrue(fixture.state.reports().stream().anyMatch(r->r.reason().contains("minecraft:wither")),"The measured report records which discovered boss was replayed");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void laboratoryUsesNativeLearnedAbilitiesManaAndSharedEffectCleanup(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var actor=TestHunters.awakened(helper)){
            fixture.buildArena();actor.state().golds=1_000;actor.player.setPos(Vec3.atCenterOf(fixture.training.entrance()));fixture.level.addNewPlayer(actor.player);
            com.huntersandgates.power.PowerProfiles.assignForTest(actor.player,com.huntersandgates.power.PowerFamily.SANS);
            actor.state().MP=net.solocraft.api.HunterMana.maximum(actor.player);
            helper.assertTrue(TrainingService.start(actor.player,fixture.training.id(),CityLifeState.Equipment.LABORATORY,CityLifeState.Grade.E).ok(),"The installed laboratory opens a real contained experiment workspace");
            fixture.registerPlayer(actor.player);TrainingService.tick(fixture.level.getServer(),fixture.state);
            helper.assertTrue(TrainingService.active(actor.player),"Native laboratory participants are retained while standing on the arena floor");
            double mana=actor.state().MP;
            net.solocraft.api.skill.HunterAbilityRegistry.cast(actor.player,com.huntersandgates.power.PowerAbilities.byId("bone_barrage").name());
            var constructs=fixture.level.getEntitiesOfClass(com.huntersandgates.entity.PowerConstructEntity.class,fixture.training.usableBounds().inflate(16),e->e.ownedBy(actor.player));
            helper.assertTrue(constructs.size()==3&&actor.state().MP<mana,"A laboratory experiment creates three actual native power constructs and pays the original SLR mana cost");
            TrainingService.stop(actor.player,true,"Laboratory experiment complete");
            helper.assertTrue(constructs.stream().allMatch(net.minecraft.world.entity.Entity::isRemoved)
                    &&fixture.state.reports().stream().anyMatch(r->r.scenario()==CityLifeState.Equipment.LABORATORY&&r.reason().contains("bone_barrage")),
                    "The shared power lifecycle removes experiment effects and records only the ability that actually executed");
        }helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_training_native_commit",timeoutTicks=160)
    public static void laboratoryRecordsFundedAndRefinedNativeCommitsOnce(GameTestHelper helper)throws Exception{
        var fixture=new Fixture(helper,true);TestHunters actor;
        try{actor=TestHunters.awakened(helper);}catch(Exception|Error error){fixture.close();throw error;}
        var chunks=new ArrayList<net.minecraft.world.level.ChunkPos>();
        var ownedTickets=new ArrayList<net.minecraft.world.level.ChunkPos>();boolean[] closed={false};
        Runnable cleanup=()->{
            if(closed[0])return;closed[0]=true;
            try{fixture.close();}finally{try{PowerCombat.clear(actor.player);}finally{try{actor.close();}
                finally{for(var chunk:ownedTickets)fixture.level.setChunkForced(chunk.x,chunk.z,false);}}}
        };
        helper.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo test){}
            @Override public void testPassed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testFailed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){cleanup.run();}
        });
        try{
            fixture.buildArena();prepareLaboratoryPower(helper,fixture,actor,PowerFamily.SANS);fixture.registerPlayer(actor.player);
            var arena=fixture.training.rooms().stream().filter(r->r.kind().equals("combat_arena")).findFirst().orElseThrow();
            for(int x=Math.floorDiv(arena.minX(),16);x<=Math.floorDiv(arena.maxX(),16);x++)
                for(int z=Math.floorDiv(arena.minZ(),16);z<=Math.floorDiv(arena.maxZ(),16);z++){
                    var chunk=new net.minecraft.world.level.ChunkPos(x,z);chunks.add(chunk);
                    if(!fixture.level.getForcedChunks().contains(chunk.toLong())){
                        fixture.level.setChunkForced(x,z,true);ownedTickets.add(chunk);
                    }
                }
            // This asynchronous fixture owns the temporary city state until cleanup,
            // so its separate batch cannot overlap another city fixture's state swap.
            helper.onEachTick(()->{
                if(closed[0]||chunks.stream().anyMatch(chunk->!fixture.level.areEntitiesLoaded(chunk.toLong())
                        ||!fixture.level.isPositionEntityTicking(new BlockPos(chunk.getMiddleBlockX(),arena.minY(),chunk.getMiddleBlockZ()))))return;
                try{
                    helper.assertTrue(TrainingService.start(actor.player,fixture.training.id(),CityLifeState.Equipment.LABORATORY,CityLifeState.Grade.E).ok(),
                            "The original laboratory opens after actual native entity IO and ticking readiness");
                    TrainingService.tick(fixture.level.getServer(),fixture.state);
                    helper.assertTrue(TrainingService.active(actor.player)&&fixture.level.isPositionEntityTicking(actor.player.blockPosition()),
                            "The participant and refinement source occupy a genuinely entity-ticking room");
                    verifyFundedAndRefinedLaboratory(helper,fixture,actor);helper.succeed();
                }finally{cleanup.run();}
            });
        }catch(Exception|Error error){cleanup.run();throw error;}
    }

    private static void verifyFundedAndRefinedLaboratory(GameTestHelper helper,Fixture fixture,TestHunters actor){
        String funded="sans_battle_trance",refined="sans_bone_armor";
        var receipts=new ArrayList<NativeCastCommits.Receipt>();
        double before=net.solocraft.api.HunterMana.current(actor.player);
        try(var watch=NativeCastCommits.observe(actor.player,100,receipts::add).orElseThrow()){
            net.solocraft.api.skill.HunterAbilityRegistry.cast(actor.player,PowerAbilities.byId(funded).name());
            var sources=fixture.level.getEntitiesOfClass(SansStanceController.class,actor.player.getBoundingBox().inflate(24),e->e.ownedBy(actor.player));
            helper.assertTrue(sources.size()==1&&sources.getFirst().fundedActive()&&receipts.size()==1
                    &&receipts.getFirst().abilityId().equals(funded)&&receipts.getFirst().paidAmount()>0
                    &&net.solocraft.api.HunterMana.current(actor.player)==before-receipts.getFirst().paidAmount(),
                    "A funded laboratory controller records one actual completed native payment");
            sources.getFirst().tick();helper.assertTrue(SansCombatStates.battleTrance(actor.player),"The paid controller activates its real native stance");
            double paid=net.solocraft.api.HunterMana.current(actor.player);
            net.solocraft.api.skill.HunterAbilityRegistry.cast(actor.player,PowerAbilities.byId(funded).name());
            TrainingService.committed(actor.player,receipts.getFirst());
            helper.assertTrue(receipts.size()==1&&net.solocraft.api.HunterMana.current(actor.player)==paid,
                    "Cooldown refusal and repeated observation cannot charge or repeat the committed experiment");
            helper.assertTrue(SansSustainedProfiles.select(actor.player,SansSustainedProfiles.Mode.ARMOR,true),"The original root and separate refinement qualification are present");
            var ability=PowerCatalog.get().abilities().get(refined);
            helper.assertTrue(TrainingService.permits(actor.player,ability)&&com.huntersandgates.platform.PowerEvolution.canUse(actor.player,ability)
                    &&com.huntersandgates.integration.NativeHunterAccess.hasLearned(actor.player,ability.name()),
                    "The four-node refinement remains learned, eligible and permitted by the unchanged laboratory bounds");
            double beforeRefinement=net.solocraft.api.HunterMana.current(actor.player);
            int quote=NativeCastCommits.previewPlayerMana(actor.player,ability);
            boolean returned=net.solocraft.api.skill.HunterAbilityRegistry.cast(actor.player,PowerAbilities.byId(refined).name());
            var formations=fixture.level.getEntitiesOfClass(PowerFormationEntity.class,actor.player.getBoundingBox().inflate(24),e->e.ownedBy(actor.player));
            helper.assertTrue(formations.size()==1&&formations.getFirst().refinementMode()==SansSustainedProfiles.Mode.ARMOR
                    &&formations.getFirst().fundedActive()&&formations.getFirst().renderAdmitted()
                    &&receipts.size()==2&&receipts.getLast().abilityId().equals(refined),
                    "The refinement's native committed allocation is observed despite its separate engine path; returned="+returned
                            +", receipts="+receipts.stream().map(NativeCastCommits.Receipt::abilityId).toList()
                            +", sources="+formations.size()+", modes="+formations.stream().map(PowerFormationEntity::refinementMode).toList()
                            +", funded="+formations.stream().map(PowerFormationEntity::fundedActive).toList()
                            +", ticking="+fixture.level.isPositionEntityTicking(actor.player.blockPosition())
                            +", mana="+net.solocraft.api.HunterMana.current(actor.player)+", quote="+quote
                            +", cooldown="+net.solocraft.api.AbilityCooldowns.isOnCooldown(actor.player,"huntersgates",refined));
            helper.assertTrue(quote>0&&receipts.getLast().paidAmount()==quote
                    &&net.solocraft.api.HunterMana.current(actor.player)==beforeRefinement-quote
                    &&net.solocraft.api.AbilityCooldowns.isOnCooldown(actor.player,"huntersgates",refined),
                    "The exact original refinement quote is paid once with its native cooldown");
            helper.assertTrue(SansCombatStates.battleTrance(actor.player)&&sources.getFirst().fundedActive(),
                    "Armor is not an exclusive stance and leaves the independently paid Battle Trance active");
            TrainingService.stop(actor.player,true,"Committed native laboratory");
            helper.assertTrue(sources.getFirst().isRemoved()&&formations.getFirst().isRemoved()&&!SansCombatStates.hasPaidActive(actor.player)
                    &&fixture.state.reports().stream().anyMatch(r->r.reason().equals("Committed native laboratory · tested "+funded+","+refined)),
                    "The report lists each committed ability once and shared cleanup removes both paid sources");
        }
        helper.assertTrue(TrainingService.start(actor.player,fixture.training.id(),CityLifeState.Equipment.LABORATORY,CityLifeState.Grade.E).ok(),"A separate paid room reservation can begin");
        for(var receipt:receipts)TrainingService.committed(actor.player,receipt);
        TrainingService.stop(actor.player,true,"Fresh laboratory without casts");
        helper.assertTrue(fixture.state.reports().stream().anyMatch(r->r.reason().equals("Fresh laboratory without casts")),
                "Even same-tick retained native receipts cannot be replayed into the new cast session");
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void laboratoryRejectsUnpaidExecutionAndCanceledNativeAllocations(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var actor=TestHunters.awakened(helper)){
            openPowerLaboratory(helper,fixture,actor,PowerFamily.SANS);
            var receipts=new ArrayList<NativeCastCommits.Receipt>();int[] canceled={0};
            double before=net.solocraft.api.HunterMana.current(actor.player);
            helper.assertTrue(PowerEngine.execute(actor.player,PowerCatalog.get().abilities().get("bone_barrage")),
                    "The direct-engine control produces a useful effect without going through native payment");
            helper.assertTrue(!PowerEngine.execute(actor.player,PowerCatalog.get().abilities().get("sans_battle_trance")),
                    "The funded controller independently rejects direct unpaid engine entry");
            helper.assertTrue(SansSustainedProfiles.select(actor.player,SansSustainedProfiles.Mode.ARMOR,true),"The canceled refinement is otherwise natively eligible");
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> cancel=event->{
                if(event.getEntity() instanceof LeasedFamilyController controller&&controller.ownedBy(actor.player)
                        ||event.getEntity() instanceof PowerFormationEntity formation&&formation.ownedBy(actor.player)){
                    canceled[0]++;event.setCanceled(true);
                }
            };
            try(var watch=NativeCastCommits.observe(actor.player,100,receipts::add).orElseThrow()){
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class,cancel);
                try{
                    net.solocraft.api.skill.HunterAbilityRegistry.cast(actor.player,PowerAbilities.byId("sans_battle_trance").name());
                    net.solocraft.api.skill.HunterAbilityRegistry.cast(actor.player,PowerAbilities.byId("sans_bone_armor").name());
                }finally{net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(cancel);}
                helper.assertTrue(canceled[0]==2&&receipts.isEmpty()&&net.solocraft.api.HunterMana.current(actor.player)==before
                        &&!net.solocraft.api.AbilityCooldowns.isOnCooldown(actor.player,"huntersgates","sans_battle_trance")
                        &&!net.solocraft.api.AbilityCooldowns.isOnCooldown(actor.player,"huntersgates","sans_bone_armor"),
                        "Canceled funded and refinement world admissions publish no commit and spend no native mana or cooldown");
            }
            helper.assertTrue(!TrainingService.permits(actor.player,PowerCatalog.get().abilities().get("sans_blaster_wall"))
                    &&!TrainingService.permits(actor.player,PowerCatalog.get().abilities().get("sans_orange_bones")),
                    "Both authored and handler-owned node counts retain the laboratory's four-node containment bound");
            TrainingService.stop(actor.player,true,"Rejected laboratory attempts");
            helper.assertTrue(PowerCombat.activeConstructs(actor.player)==0
                    &&fixture.state.reports().stream().anyMatch(r->r.reason().equals("Rejected laboratory attempts")),
                    "Cleanup removes unpaid effects while the report contains no uncommitted ability");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=240)
    public static void laboratoryContainsCurrentPowerOwnersWithoutDeletingAnotherCaster(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true)){
            for(var family:List.of(PowerFamily.SANS,PowerFamily.fromId("fire").orElseThrow(),PowerFamily.SPIRIT_ARSENAL)){
                try(var actor=TestHunters.awakened(helper);var other=TestHunters.awakened(helper)){
                    openPowerLaboratory(helper,fixture,actor,family);
                    prepareLaboratoryPower(helper,fixture,other,family);other.player.setPos(actor.player.position().add(3,0,0));
                    String ability=switch(family.id()){case "fire"->"fire_firebreak";case "spirit_arsenal"->"arsenal_blade_guard";default->"sans_bone_armor";};
                    net.solocraft.api.skill.HunterAbilityRegistry.cast(other.player,PowerAbilities.byId(ability).name());
                    Entity foreign=laboratoryPowerSource(helper,fixture,other,family);
                    net.solocraft.api.skill.HunterAbilityRegistry.cast(actor.player,PowerAbilities.byId(ability).name());
                    Entity owned=laboratoryPowerSource(helper,fixture,actor,family);
                    var arena=fixture.training.rooms().stream().filter(r->r.kind().equals("combat_arena")).findFirst().orElseThrow();
                    owned.setPos(arena.maxX()+2,actor.player.getY(),actor.player.getZ());TrainingService.contain(owned);
                    helper.assertTrue(owned.isRemoved()&&!foreign.isRemoved(),"Room containment retires only the participant's actual "+family.id()+" controller");
                    TrainingService.stop(actor.player,true,"Owned controller containment");
                    helper.assertTrue(PowerCombat.activeConstructs(actor.player)==0&&!foreign.isRemoved(),
                            "Ending the session preserves another caster's independently leased controller");
                    PowerCombat.clear(other.player);helper.assertTrue(foreign.isRemoved(),"The other controller remains governed by its own native cleanup owner");
                }
            }
        }helper.succeed();
    }

    private static void openPowerLaboratory(GameTestHelper helper,Fixture fixture,TestHunters actor,PowerFamily family)throws Exception{
        fixture.buildArena();prepareLaboratoryPower(helper,fixture,actor,family);fixture.registerPlayer(actor.player);
        helper.assertTrue(TrainingService.start(actor.player,fixture.training.id(),CityLifeState.Equipment.LABORATORY,CityLifeState.Grade.E).ok(),
                "The installed laboratory admits this native hunter");
        TrainingService.tick(fixture.level.getServer(),fixture.state);helper.assertTrue(TrainingService.active(actor.player),"The native player remains in the actual loaded room");
    }
    private static void prepareLaboratoryPower(GameTestHelper helper,Fixture fixture,TestHunters actor,PowerFamily family){
        actor.player.setPos(Vec3.atCenterOf(fixture.training.entrance()));actor.player.setNoGravity(true);fixture.level.addNewPlayer(actor.player);
        for(int i=0;i<61;i++)actor.player.tick();
        actor.state().Level=100;actor.state().prevLevel=100;actor.state().Intelligence=100;actor.state().golds=1_000;
        PowerProfiles.assignForTest(actor.player,family);var portfolio=PowerProgression.get(actor.player).orElseThrow();var old=portfolio.families().get(family.id());
        var next=portfolio.progress(family.id(),old.preserveLegacy(PowerMastery.MASTER,old.legacyAbilities()));
        helper.assertTrue(next.equals(portfolio)||PowerProgression.updatePlayer(actor.player,portfolio.revision(),next),"Seed only the native fixture's earned family mastery");
        PowerProfiles.ensureAwakening(actor.player);PowerProfiles.ensureAwakening(actor.player);
        actor.state().MP=net.solocraft.api.HunterMana.maximum(actor.player);net.solocraft.util.CooldownManager.set(actor.player,"mana_refresh",12000);
    }
    private static Entity laboratoryPowerSource(GameTestHelper helper,Fixture fixture,TestHunters actor,PowerFamily family){
        List<? extends Entity> sources=switch(family.id()){
            case "fire"->fixture.level.getEntitiesOfClass(PowerFieldEntity.class,actor.player.getBoundingBox().inflate(24),e->e.ownedBy(actor.player));
            case "spirit_arsenal"->fixture.level.getEntitiesOfClass(PowerArmamentEntity.class,actor.player.getBoundingBox().inflate(24),e->e.ownedBy(actor.player));
            default->fixture.level.getEntitiesOfClass(PowerFormationEntity.class,actor.player.getBoundingBox().inflate(24),e->e.ownedBy(actor.player));
        };
        helper.assertTrue(sources.size()==1,"One actual native "+family.id()+" controller is present; found "+sources.size());return sources.getFirst();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=120)
    public static void medicalDispatchCodecPreservesCrewPrivatePickupAndVehicleThroughBothLegs(GameTestHelper helper){
        var s=new TransportState();
        var pickup=new com.huntersandgates.transport.service.MedicalPickup(896,0);
        String prefix=com.huntersandgates.transport.service.MedicalPickup.ROUTE;
        var out=new TransportState.Route(prefix+UUID.randomUUID(),"hospital",pickup.id(),TransportState.Mode.TAXI,0,128,2,16,1,
                TransportState.ServiceStatus.READY,"out-proof",List.of());
        var back=new TransportState.Route(prefix+UUID.randomUUID(),pickup.id(),"hospital",TransportState.Mode.TAXI,0,128,2,16,1,
                TransportState.ServiceStatus.READY,"back-proof",List.of());
        s.register(out);s.register(back);
        var patient=new TransportState.Actor(TransportState.ActorKind.PLAYER,UUID.randomUUID());
        var another=new TransportState.Actor(TransportState.ActorKind.PLAYER,UUID.randomUUID());
        UUID clinician=UUID.randomUUID(),registration=UUID.randomUUID(),entity=UUID.randomUUID();
        String manifest=TransportState.medicalCrewManifest(clinician);
        var ticket=s.book(UUID.randomUUID(),patient,TransportState.Purpose.EMERGENCY,List.of(out,back),0,manifest);
        var restored=com.huntersandgates.transport.service.TransportCodec.decode(com.huntersandgates.transport.service.TransportCodec.encode(s));
        helper.assertTrue(ticket.equals(restored.trip(ticket.id()))&&ticket.equals(restored.activeMedicalCrew(clinician))
                &&restored.itinerary("hospital",pickup.id(),0,100,java.util.Set.of(TransportState.Mode.TAXI)).isEmpty(),
                "The native NBT round trip retains the private pickup and the exact crew reservation");
        var owner=new TransportState.Actor(TransportState.ActorKind.PUBLIC,new UUID(0,1));
        restored.registerVehicle(new TransportState.Vehicle(registration,owner,"huntersgates:ambulance","hospital",TransportState.VehicleStatus.STORED,
                entity,null,null,-1,0,true,java.util.Set.of(),0,100,""));
        helper.assertTrue(restored.materialize(ticket.id(),registration,0)&&restored.arrivePhysical(ticket.id(),registration,16),
                "The outbound physical ledger leg reaches transfer");
        restored.registerVehicle(new TransportState.Vehicle(registration,owner,"huntersgates:ambulance",pickup.id(),TransportState.VehicleStatus.STORED,
                entity,null,null,-1,0,true,java.util.Set.of(),128,100,"{original:1}"));
        var reopened=com.huntersandgates.transport.service.TransportCodec.decode(com.huntersandgates.transport.service.TransportCodec.encode(restored));
        helper.assertTrue(reopened.trip(ticket.id()).status()==TransportState.Status.TRANSFER&&clinician.equals(reopened.trip(ticket.id()).clinician())
                &&entity.equals(reopened.vehicle(registration).entityId())&&"{original:1}".equals(reopened.vehicle(registration).nativeData()),
                "The native save retains the same registered ambulance, crew and exact captured components at pickup");
        helper.assertTrue(reopened.materialize(ticket.id(),registration,16)&&reopened.arrivePhysical(ticket.id(),registration,32)
                &&!reopened.arrivePhysical(ticket.id(),registration,33)&&reopened.revenue(0)==4&&reopened.refund(patient)==0
                &&reopened.activeMedicalCrew(clinician)==null,"Two physical ledger legs earn each fare once and release the crew");
        var legacy=reopened.book(UUID.randomUUID(),another,TransportState.Purpose.EMERGENCY,List.of(out,back),33,TransportState.MEDICAL_DISPATCH);
        var legacySaved=com.huntersandgates.transport.service.TransportCodec.decode(com.huntersandgates.transport.service.TransportCodec.encode(reopened));
        helper.assertTrue(legacy.equals(legacySaved.trip(legacy.id()))&&legacySaved.trip(legacy.id()).clinician()==null,
                "Unstaffed legacy manifests remain readable alongside the new staffed records");
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=120)
    public static void ambulanceAdmissionRejectsHealthyAndUnverifiedRequestsWithoutCharging(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var patient=TestHunters.unawakened(helper)){
            var server=fixture.level.getServer();patient.state().golds=1000;
            patient.player.setPos(Vec3.atCenterOf(fixture.shop.entrance()));patient.player.setHealth(patient.player.getMaxHealth());
            helper.assertTrue(com.huntersandgates.citylife.CityMedicalResponse.ambulanceQuote(patient.player)==null,
                    "A healthy player is not offered medical transportation");
            patient.player.setHealth(5);
            helper.assertTrue(com.huntersandgates.citylife.CityMedicalResponse.dispatchQuote(patient.player)==null,
                    "No completed staffed ticking outbound route means no medical dispatch");
            helper.assertTrue(com.huntersandgates.citylife.CityMedicalResponse.sceneQuote(patient.player)==null
                    &&!com.huntersandgates.citylife.CityMedicalResponse.sceneCare(patient.player,null).ok()
                    &&PlayerGuildFunds.balance(patient.player)==1000&&patient.player.getHealth()==5,
                    "No physical assessed dispatch means no scene treatment, charge or healing");
            helper.assertTrue(com.huntersandgates.citylife.CityMedicalResponse.stretcherQuote(patient.player)==null
                    &&!com.huntersandgates.citylife.CityMedicalResponse.assistBoarding(patient.player,null).ok()
                    &&!patient.player.isPassenger()&&PlayerGuildFunds.balance(patient.player)==1000,
                    "Unassessed injured players cannot create a stretcher or mount through an untrusted request");
            var dispatch=com.huntersandgates.transport.service.TransportService.requestMedicalDispatch(patient.player,null);
            helper.assertTrue(!dispatch.ok()&&PlayerGuildFunds.balance(patient.player)==1000,"No authenticated dispatch quote means no charge");
            var result=com.huntersandgates.transport.service.TransportService.requestMedicalTransport(patient.player,null);
            helper.assertTrue(!result.ok()&&PlayerGuildFunds.balance(patient.player)==1000
                    &&SocietyServices.state(server).transport().trips().isEmpty(),"No authenticated route quote means no ticket or fare");
            var generic=com.huntersandgates.transport.service.TransportService.requestTrip(server,patient.player.getUUID(),
                    TransportState.ActorKind.PLAYER,fixture.shop.id(),fixture.hospital.id(),TransportState.Purpose.EMERGENCY,1000);
            helper.assertTrue(!generic.ok()&&PlayerGuildFunds.balance(patient.player)==1000&&patient.player.getHealth()==5,
                    "A generic player emergency request cannot bypass the medical admission or heal a patient");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=120)
    public static void phoneFixedPriceCheckoutSharesNativeStockAndRejectsStaleQuotes(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var customer=TestHunters.unawakened(helper);var other=TestHunters.unawakened(helper)){
            fixture.registerPlayer(customer.player);fixture.registerPlayer(other.player);
            customer.state().golds=1000;other.state().golds=1000;
            customer.player.setPos(Vec3.atCenterOf(fixture.shop.terminal()));other.player.setPos(customer.player.position());
            try(var activation=NativeRoadHookTestControl.activationOnly(fixture.level)){
                helper.assertTrue(com.huntersandgates.phone.PhoneShopService.offers(customer.player).isEmpty(),"No bank card, no phone checkout");
                var card=new ItemStack(com.huntersandgates.phone.PhoneItems.BANK_CARD.get());var tag=new CompoundTag();
                tag.putInt("credential_schema",1);tag.putUUID("holder",customer.player.getUUID());tag.putString("credential_target","wallet");
                card.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.of(tag));
                customer.player.getInventory().setItem(8,card);
                // Bind a disposable test device without opening unrelated apps.
                var phone=new ItemStack(com.huntersandgates.phone.PhoneItems.SMARTPHONE.get());
                var phoneTag=new CompoundTag();phoneTag.putUUID("hg_phone_owner",customer.player.getUUID());
                phone.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.of(phoneTag));
                customer.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,phone);
                helper.assertTrue(com.huntersandgates.phone.SmartphoneItem.ownedBy(customer.player.getMainHandItem(),customer.player),
                        "The checkout fixture holds its owner-bound device");
                var offer=com.huntersandgates.phone.PhoneShopService.offers(customer.player).stream()
                        .filter(q->q.stock().id().equals("bread")).findFirst().orElseThrow();
                var services=SocietyServices.state(fixture.level.getServer());
                var market=com.huntersandgates.phone.PhoneMarketService.open(customer.player,services);
                int marketIndex=-1;
                for(int i=0;i<market.rows().size();i++){
                    var row=market.rows().get(i);
                    if(row.action()==com.huntersandgates.phone.PhoneMarket.Action.BUY_SHOP
                            &&row.shop().unitPrice()==4&&row.item().equals("minecraft:bread")){marketIndex=i;break;}
                }
                var banking=com.huntersandgates.phone.PhoneFinanceService.open(customer.player);
                int bankingIndex=-1;
                for(int i=0;i<banking.rows().size();i++){
                    var row=banking.rows().get(i);
                    if(row.action()==com.huntersandgates.phone.PhoneFinance.Action.BUY_GOODS
                            &&row.title().equals("Buy Bread")&&row.unitPrice()==4){bankingIndex=i;break;}
                }
                helper.assertTrue(marketIndex>=0&&bankingIndex>=0&&market.token()!=null&&banking.token()!=null,
                        "Both phone apps expose the same actual local native stock");
                var request=new com.huntersandgates.phone.PhoneNetwork.MarketRequest(market.token(),marketIndex,
                        com.huntersandgates.phone.PhoneMarket.Action.BUY_SHOP,3,0);
                var staleBank=new com.huntersandgates.phone.PhoneNetwork.FinanceRequest(banking.token(),bankingIndex,
                        com.huntersandgates.phone.PhoneFinance.Action.BUY_GOODS,1);
                int before=fixture.state.business(fixture.shop.id()).stock().get(CityLifeState.Good.BREAD);
                long cash=fixture.state.business(fixture.shop.id()).cash();
                helper.assertTrue(!com.huntersandgates.phone.PhoneShopService.purchase(other.player,offer,3).ok()
                        &&!com.huntersandgates.phone.PhoneShopService.purchase(customer.player,offer,17).ok(),"Reject foreign and oversized checkout");
                helper.assertTrue(!com.huntersandgates.phone.PhoneMarketService.act(other.player,request).market().available(),
                        "A foreign actor cannot consume the owner's phone checkout lease");
                var reply=com.huntersandgates.phone.PhoneMarketService.act(customer.player,request);
                helper.assertTrue(reply.market().message().startsWith("Purchased")
                        &&PlayerGuildFunds.balance(customer.player)==988&&customer.player.getInventory().countItem(Items.BREAD)==3
                        &&fixture.state.business(fixture.shop.id()).stock().get(CityLifeState.Good.BREAD)==before-3
                        &&fixture.state.business(fixture.shop.id()).cash()==cash+12,"Exact native stock, wallet, items and shop proceeds settle once through Market");
                helper.assertTrue(!com.huntersandgates.phone.PhoneMarketService.act(customer.player,request).market().available()
                        &&!com.huntersandgates.phone.PhoneFinanceService.act(customer.player,staleBank).finance().available()
                        &&PlayerGuildFunds.balance(customer.player)==988,
                        "The consumed market token and the older banking token cannot settle a second purchase");
                helper.assertTrue(!com.huntersandgates.phone.PhoneShopService.purchase(customer.player,offer,3).ok()
                        &&PlayerGuildFunds.balance(customer.player)==988,"A changed stock quote cannot replay");
                var fresh=com.huntersandgates.phone.PhoneShopService.offers(customer.player).stream()
                        .filter(q->q.stock().id().equals("bread")).findFirst().orElseThrow();
                customer.player.getInventory().setItem(8,ItemStack.EMPTY);
                helper.assertTrue(!com.huntersandgates.phone.PhoneShopService.purchase(customer.player,fresh,1).ok()
                        &&PlayerGuildFunds.balance(customer.player)==988,"Removing the actual card invalidates the quote");
            }
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=120)
    public static void playerGroceriesUseNativeInventoryStockAndOnceDailyPaidMedicalCare(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var customer=TestHunters.unawakened(helper)){
            customer.state().golds=1_000;customer.player.setPos(Vec3.atCenterOf(fixture.shop.entrance()));
            int before=fixture.state.business(fixture.shop.id()).stock().get(CityLifeState.Good.BREAD);long treasury=fixture.state.totalGold();
            helper.assertTrue(CityLifeService.buyGoods(customer.player,fixture.shop.id(),"bread",3).ok()
                    &&PlayerGuildFunds.balance(customer.player)==988,"A real grocery purchase charges the original native gold wallet");
            helper.assertTrue(customer.player.getInventory().countItem(Items.BREAD)==3
                    &&fixture.state.business(fixture.shop.id()).stock().get(CityLifeState.Good.BREAD)==before-3
                    &&fixture.state.totalGold()==treasury+12,"Actual items arrive once while the finite saved store stock and cash change by the exact trade");
            long cycle=CityLifeService.cycle(fixture.level.getServer());long conserved=fixture.state.totalGold();
            helper.assertTrue(fixture.state.restock(fixture.shop.id(),cycle)&&!fixture.state.restock(fixture.shop.id(),cycle)
                    &&fixture.state.totalGold()==conserved,"Supplier restock is funded and cannot replay within one native society day");
            customer.player.setPos(Vec3.atCenterOf(fixture.hospital.entrance()));customer.player.setHealth(5);
            helper.assertTrue(CityLifeService.medicalCare(customer.player,fixture.hospital.id()).ok()&&customer.player.getHealth()==13
                    &&PlayerGuildFunds.balance(customer.player)==948,"Actual clinical care pays native gold and heals only its bounded amount");
            helper.assertTrue(!CityLifeService.medicalCare(customer.player,fixture.hospital.id()).ok()&&customer.player.getHealth()==13
                    &&PlayerGuildFunds.balance(customer.player)==948,"Repeating treatment cannot create unlimited health or charge a failed request");
            var restored=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
            helper.assertTrue(restored.hg$getServices().cityLife().business(fixture.shop.id()).stock().equals(fixture.state.business(fixture.shop.id()).stock()),
                    "Actual supply stock survives the same native save as its funded revenues and households");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=120)
    public static void physicalPressCounterSellsExactExistingConsignmentOnce(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var customer=TestHunters.unawakened(helper)){
            var server=fixture.level.getServer();
            var services=SocietyServices.state(server);
            var clerk=fixture.state.civilians().stream().filter(c->c.workplace().isEmpty()
                    &&c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
            helper.assertTrue(fixture.state.employ(clerk.id(),fixture.shop.id()),"Existing city civilian staffs the real shop");
            var feature=new com.huntersandgates.immersion.HunterPublicityService.Feature(UUID.randomUUID(),"Public fixture","E",
                    new com.huntersandgates.immersion.PublicityRules.Counts(5,0,0,0),0);
            var item=com.huntersandgates.immersion.HunterPublicityService.createCommissionEdition(feature,0,
                    com.huntersandgates.immersion.PublicityOrder.Edition.CARD);
            // Fixture supplies one already-produced exact consignment. It is not a native raid or production test.
            var owner=UUID.randomUUID();var id=UUID.randomUUID();
            CompoundTag row=new CompoundTag();row.putUUID("id",id);
            CompoundTag seller=new CompoundTag();seller.putUUID("id",owner);seller.putString("kind","HUNTER");row.put("owner",seller);
            row.put("stack",item.save(server.registryAccess()));row.putString("title","Recorded card");
            row.putString("status","STORED");row.putLong("created",0);row.putLong("opened",0);row.putLong("ends",0);
            row.putLong("reserve",12);row.putLong("bid",0);row.putInt("bids",0);row.putBoolean("equipped",false);
            row.putString("previous_weapon","");row.putLong("last_action",-1);row.putString("press_shop",fixture.shop.id());
            var tag=services.commerce().toTag();tag.getList("lots",Tag.TAG_COMPOUND).add(row);
            var commerce=com.huntersandgates.society.commerce.CommerceState.fromTag(tag);
            fixture.carrier.hg$setServices(new SocietyServicesState(services.life(),commerce,services.civic(),0,fixture.state,services.transport()));
            customer.state().golds=1000;customer.player.setPos(Vec3.atCenterOf(fixture.hospital.entrance()));
            helper.assertTrue(!com.huntersandgates.society.commerce.CityPressService.buy(customer.player,fixture.shop.id(),id).ok()
                            &&PlayerGuildFunds.balance(customer.player)==1000,"Remote requests cannot buy physical stock");
            customer.player.setPos(Vec3.atCenterOf(fixture.shop.terminal()));
            helper.assertTrue(com.huntersandgates.society.commerce.CityPressService.buy(customer.player,fixture.shop.id(),id).ok()
                            &&PlayerGuildFunds.balance(customer.player)==988
                            &&commerce.payments().stream().anyMatch(p->p.owner.id().equals(owner)&&p.amount==12),
                    "Physical purchase pays exactly the original owner through native escrow");
            helper.assertTrue(customer.player.getInventory().items.stream().anyMatch(stack->ItemStack.matches(stack,item))
                            &&commerce.lot(id).stack.isEmpty()&&commerce.lot(id).pressShop.isEmpty()
                            &&!com.huntersandgates.society.commerce.CityPressService.buy(customer.player,fixture.shop.id(),id).ok(),
                    "Original item transfers exactly once with its saved components");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void nativeFreightEscrowMovesExactItemOnlyAfterMatchingTripArrivalAndSurvivesReload(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var sender=TestHunters.unawakened(helper)){
            fixture.registerPlayer(sender.player);sender.state().golds=1_000;sender.player.setPos(Vec3.atCenterOf(fixture.shop.entrance()));
            var transport=SocietyServices.state(fixture.level.getServer()).transport();
            var route=new TransportState.Route("fixture/freight",fixture.shop.id(),fixture.workshop.id(),TransportState.Mode.FREIGHT_ROAD,0,96,7,1,1,TransportState.ServiceStatus.READY,"explicit_native_service_fixture",List.of());
            transport.register(route);
            ItemStack original=new ItemStack(Items.DIAMOND_SWORD);original.setDamageValue(37);
            CompoundTag serial=new CompoundTag();serial.putString("serial",UUID.randomUUID().toString());
            original.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.of(serial));
            sender.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,original.copy());
            var sent=CityFreightService.send(sender.player,fixture.shop.id(),fixture.workshop.id(),sender.player.getUUID(),20);
            helper.assertTrue(sent.ok()&&sender.player.getMainHandItem().isEmpty()&&PlayerGuildFunds.balance(sender.player)==993,
                    "Actual freight booking debits the native fare and consumes exactly the original held stack into escrow");
            UUID parcelId=UUID.fromString(sent.id());UUID tripId=fixture.state.parcel(parcelId).trip();
            helper.assertTrue(!CityFreightService.claim(sender.player,parcelId).ok(),"An unarrived parcel cannot be collected early");
            CompoundTag checkpoint=fixture.data.save(new CompoundTag(),fixture.level.registryAccess());
            var restored=(SocietyServicesCarrier)(Object)load(checkpoint,fixture.level.registryAccess());fixture.carrier.hg$setServices(restored.hg$getServices());
            var recovered=SocietyServices.state(fixture.level.getServer());long cycle=CityLifeService.cycle(fixture.level.getServer());
            recovered.transport().advanceOffscreen(tripId,com.huntersandgates.transport.service.TransportService.clock(fixture.level.getServer())+2);
            helper.assertTrue(recovered.transport().trip(tripId).status()==TransportState.Status.ARRIVED,
                    "The existing shared scheduler completes cargo travel without teleporting its sender");
            sender.player.setPos(Vec3.atCenterOf(fixture.workshop.entrance()));
            helper.assertTrue(CityFreightService.claim(sender.player,parcelId).ok()
                    &&ItemStack.matches(original,sender.player.getMainHandItem()),"A matching arrived trip releases the exact native item with original wear and custom serial");
            helper.assertTrue(!CityFreightService.claim(sender.player,parcelId).ok()&&recovered.transport().trip(tripId)==null,
                    "Claim tombstones cargo once and retires only its matching terminal freight record");
            var finalSave=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
            helper.assertTrue(finalSave.hg$getServices().cityLife().parcel(parcelId).status()==CityLifeState.ParcelStatus.CLAIMED,
                    "A second native save retains the claim tombstone, preventing item replay after another reload");
        }helper.succeed();
    }

    static HunterSocietySavedData load(CompoundTag tag,HolderLookup.Provider registries)throws Exception{
        var method=HunterSocietySavedData.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);method.setAccessible(true);
        return (HunterSocietySavedData)method.invoke(null,tag,registries);
    }

    @GameTest(template="empty",batch="huntersgates_citylife_ready_views",timeoutTicks=260)
    public static void civilianViewsKeepOneIndependentIdentityAcrossProximityAndNativeReload(GameTestHelper helper)throws Exception{
        whenResidenceReady(helper,(fixture,observer)->{
            fixture.state.density(2);
            var plan=InfrastructureServer.planFor(fixture.level).orElseThrow();
            var materialize=CityLifeService.class.getDeclaredMethod("materialize",net.minecraft.server.MinecraftServer.class,CityLifeState.class,CityLifeState.Civilian.class,InfrastructurePlan.class);materialize.setAccessible(true);
            var people=new ArrayList<>(fixture.state.civilians());helper.assertTrue(people.size()==24,"The commissioned apartment funds twelve independent two-person households");
            for(int i=0;i<3;i++)materialize.invoke(null,fixture.level.getServer(),fixture.state,people.get(i),plan);
            var first=fixture.level.getEntity(people.get(0).id());var second=fixture.level.getEntity(people.get(1).id());
            helper.assertTrue(first instanceof net.minecraft.world.entity.npc.Villager&&second instanceof net.minecraft.world.entity.npc.Villager
                    &&fixture.level.getEntity(people.get(2).id())==null&&first.distanceToSqr(second)>.35,
                    "Nearby identities create collision-separated native civilian views under the actual density cap");
            helper.assertTrue(fixture.data.getHunterProfile(first.getUUID())==null&&fixture.data.getHunterProfile(second.getUUID())==null,"Neither view becomes a duplicate Hunter biography");
            long gold=people.get(0).gold();UUID id=people.get(0).id();
            var restored=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());fixture.carrier.hg$setServices(restored.hg$getServices());
            var current=CityLifeService.state(fixture.level.getServer());materialize.invoke(null,fixture.level.getServer(),current,current.civilian(id),plan);
            helper.assertTrue(fixture.level.getEntity(id)==first&&current.civilian(id).gold()==gold,"Reload reuses the same physical UUID and funded wallet instead of adding a second person");
            observer.player.setPos(observer.player.position().add(2_000,0,0));materialize.invoke(null,fixture.level.getServer(),current,current.civilian(id),plan);
            helper.assertTrue(first.isRemoved()&&current.civilian(id).position()!=null&&current.civilian(id).gold()==gold,"Leaving proximity removes only the view and checkpoints its actual position");
            observer.player.setPos(Vec3.atCenterOf(fixture.apartment.entrance()));materialize.invoke(null,fixture.level.getServer(),current,current.civilian(id),plan);
            helper.assertTrue(fixture.level.getEntity(id) instanceof net.minecraft.world.entity.npc.Villager&&fixture.level.getEntity(id)!=first
                    &&current.civilian(id).gold()==gold,"Returning restores the original person and money, with exactly one replacement view");
        });
    }

    @GameTest(template="empty",batch="huntersgates_citylife_hidden_views",timeoutTicks=260)
    public static void hiddenNativeSectionsKeepCivilianIdentityWithoutAllocationOrChunkCopy(GameTestHelper helper)throws Exception{
        whenResidenceReady(helper,(fixture,observer)->{
            fixture.state.density(1);var person=fixture.state.civilians().iterator().next();
            var plan=InfrastructureServer.planFor(fixture.level).orElseThrow();
            var materialize=CityLifeService.class.getDeclaredMethod("materialize",net.minecraft.server.MinecraftServer.class,CityLifeState.class,CityLifeState.Civilian.class,InfrastructurePlan.class);materialize.setAccessible(true);
            materialize.invoke(null,fixture.level.getServer(),fixture.state,person,plan);
            var original=(net.minecraft.world.entity.npc.Villager)fixture.level.getEntity(person.id());
            helper.assertTrue(original!=null,"A loaded entity-ticking residence publishes one canonical civilian body");
            original.setNoAi(true);original.setHealth(11);var position=original.blockPosition();
            var chunk=new net.minecraft.world.level.ChunkPos(position);
            var sections=((com.huntersandgates.society.mixin.CityEntitySectionsAccessor)(Object)fixture.level).hg$entitySections();
            try{
                helper.assertTrue(original.shouldBeSaved()&&!original.saveAsPassenger(new CompoundTag()),
                        "The native manager still selects the view for unload, while the authoritative city biography prevents a second chunk/passenger copy");
                sections.updateChunkStatus(chunk,net.minecraft.world.level.entity.Visibility.HIDDEN);
                helper.assertTrue(sections.isLoaded(person.id())&&fixture.level.getEntity(person.id())==null,
                        "The real native hidden section owns the UUID even though visible lookup returns null");
                helper.assertTrue(person.position().equals(new CityLifeState.Position(position.getX(),position.getY(),position.getZ()))&&person.health()==11,
                        "Native visibility loss checkpoints actual position and health before the view is retired");
                var counter=net.minecraft.world.entity.Entity.class.getDeclaredField("ENTITY_COUNTER");counter.setAccessible(true);
                var ids=(java.util.concurrent.atomic.AtomicInteger)counter.get(null);int before=ids.get();
                for(int repeat=0;repeat<32;repeat++)materialize.invoke(null,fixture.level.getServer(),fixture.state,person,plan);
                helper.assertTrue(ids.get()==before&&!original.isRemoved()&&!CityLifeService.mayPublishView(fixture.level,person.id(),position),
                        "Repeated ordinary service work makes no speculative entity allocations while the hidden UUID remains owned");
                sections.updateChunkStatus(chunk,net.minecraft.world.level.entity.Visibility.TICKING);
                materialize.invoke(null,fixture.level.getServer(),fixture.state,person,plan);
                helper.assertTrue(fixture.level.getEntity(person.id())==original&&original.getHealth()==11,
                        "Revealing the same native section reuses the exact body and health instead of duplicating the citizen");
                sections.updateChunkStatus(chunk,net.minecraft.world.level.entity.Visibility.HIDDEN);
                var unload=net.minecraft.world.level.entity.PersistentEntitySectionManager.class.getDeclaredMethod("processChunkUnload",long.class);unload.setAccessible(true);
                helper.assertTrue((boolean)unload.invoke(sections,chunk.toLong())&&!sections.isLoaded(person.id())&&original.isRemoved(),
                        "Native chunk retirement releases the actual UUID and does not leak an unsaved hidden body");
            }finally{
                if(!original.isRemoved())original.discard();
                sections.updateChunkStatus(chunk,net.minecraft.world.level.entity.Visibility.TICKING);
            }
        });
    }

    @FunctionalInterface interface ResidenceAssertion { void check(Fixture fixture,TestHunters observer)throws Exception; }
    static void whenResidenceReady(GameTestHelper helper,ResidenceAssertion assertion)throws Exception{
        var fixture=new Fixture(helper,true);var observer=TestHunters.unawakened(helper);
        var forced=new ArrayList<net.minecraft.world.level.ChunkPos>();boolean[] done={false};int[] ticks={0};
        Runnable cleanup=()->{if(done[0])return;done[0]=true;observer.close();fixture.close();
            for(var chunk:forced)fixture.level.setChunkForced(chunk.x,chunk.z,false);};
        try{
            fixture.buildResidence();fixture.state.density(0);
            // Entity IO is asynchronous, so keep this disposable cohort out of ordinary commute
            // selection while it prepares. Otherwise a real failed booking advances its retry
            // throttle before the test issues the explicit trip below.
            var routine=CityLifeState.Civilian.class.getDeclaredField("routine");routine.setAccessible(true);
            for(var person:fixture.state.civilians())routine.set(person,CityLifeState.Routine.SHELTERED);
            var bounds=fixture.apartment.footprint();
            for(int x=Math.floorDiv(bounds.minX(),16)-1;x<=Math.floorDiv(bounds.maxX(),16)+1;x++)
                for(int z=Math.floorDiv(bounds.minZ(),16)-1;z<=Math.floorDiv(bounds.maxZ(),16)+1;z++){
                    var chunk=new net.minecraft.world.level.ChunkPos(x,z);if(!fixture.level.getForcedChunks().contains(chunk.toLong())){fixture.level.setChunkForced(x,z,true);forced.add(chunk);}
                }
            observer.player.setPos(Vec3.atBottomCenterOf(fixture.apartment.entrance()));fixture.level.addNewPlayer(observer.player);
            helper.onEachTick(()->{
                if(done[0])return;
                try{
                    boolean ready=forced.stream().allMatch(chunk->fixture.level.areEntitiesLoaded(chunk.toLong())
                            &&fixture.level.isPositionEntityTicking(new BlockPos(chunk.getMiddleBlockX(),81,chunk.getMiddleBlockZ())));
                    if(!ready){helper.assertTrue(++ticks[0]<240,"The explicit residence fixture must finish native entity IO and enter ticking status");return;}
                    assertion.check(fixture,observer);cleanup.run();helper.succeed();
                }catch(Exception|Error error){cleanup.run();if(error instanceof Error fatal)throw fatal;throw new RuntimeException(error);}
            });
        }catch(Exception|Error error){cleanup.run();throw error;}
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=180)
    public static void localSupplierFundsSeveralNativeRecipesAndActualForgePresentation(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true)){
            var server=fixture.level.getServer();var services=SocietyServices.state(server);var ledger=services.commerce();
            long cycle=fixture.data.getSimulationCycle();
            var smith=new com.nexshey.huntersociety.data.SocietyHunterProfile(UUID.randomUUID(),null,"Local production smith","E","Fighter");
            smith.level=1;smith.potential=50;smith.awakeningPower=100;smith.powerCeiling=500;smith.marketGold=1000;smith.markIndependent();
            com.nexshey.huntersociety.hunter.HunterProgressionRules.recalculatePower(smith);fixture.data.putHunterProfile(smith);
            net.solocraft.entity.HunterEntity smithBody=null;
            try{
                var life=services.life();
                life.enroll(smith.hunterId,com.huntersandgates.society.life.LifeState.Career.BLACKSMITH,com.huntersandgates.society.life.LifeState.Specialty.FRONTLINE,"Native production",false,25,false,cycle,0,0);
                life.observe(smith.hunterId,cycle,0,0,true,false,0,com.huntersandgates.society.life.LifeState.Routine.WORKING);
                var worker=fixture.state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
                String workshop=fixture.workshop.id();
                helper.assertTrue(fixture.state.employ(worker.id(),workshop),"Existing real civilian has the native workshop job");
                var location=CityLifeState.Civilian.class.getDeclaredField("location");location.setAccessible(true);location.set(worker,workshop);
                var routine=CityLifeState.Civilian.class.getDeclaredField("routine");routine.setAccessible(true);
                var step=com.huntersandgates.society.commerce.CommerceService.class.getDeclaredMethod("autonomousBlacksmith",
                        net.minecraft.server.MinecraftServer.class,HunterSocietySavedData.class,
                        com.huntersandgates.society.commerce.CommerceState.class,com.nexshey.huntersociety.data.SocietyHunterProfile.class,long.class);
                step.setAccessible(true);
                helper.assertTrue(fixture.state.restock(workshop,cycle),"Ready workshop receives only its funded supplier stock");
                var business=fixture.state.business(workshop);
                long money=fixture.state.totalGold()+smith.marketGold;
                step.invoke(null,server,fixture.data,ledger,smith,cycle);
                helper.assertTrue(ledger.lots().isEmpty()&&smith.marketGold==1000,"Unstaffed workshop cannot supply a blacksmith");
                routine.set(worker,CityLifeState.Routine.WORKING);
                helper.assertTrue(fixture.state.creditCivilian(worker.id(),10_000)&&fixture.state.tryAcquireBusiness(worker.id(),workshop),
                        "Existing employee buys the actual workshop from funded savings");
                money=fixture.state.totalGold()+smith.marketGold;
                var point=fixture.workshop.entrance().relative(Direction.SOUTH,3);
                fixture.level.setBlock(point.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                fixture.level.setBlock(point,Blocks.AIR.defaultBlockState(),3);fixture.level.setBlock(point.above(),Blocks.AIR.defaultBlockState(),3);
                var anvil=point.relative(Direction.EAST,1);var farther=point.relative(Direction.SOUTH).relative(Direction.EAST);
                fixture.level.setBlock(anvil.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                fixture.level.setBlock(farther.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                fixture.level.setBlock(anvil,Blocks.ANVIL.defaultBlockState(),3);
                fixture.level.setBlock(farther,Blocks.CHIPPED_ANVIL.defaultBlockState(),3);
                smithBody=(net.solocraft.entity.HunterEntity)net.solocraft.init.SololevelingModEntities.HUNTER.get().create(fixture.level);
                smithBody.setNoAi(true);smithBody.setNoGravity(true);smithBody.setPos(Vec3.atBottomCenterOf(point));
                com.nexshey.huntersociety.presence.HunterPresenceManager.syncIdentity(smith,smithBody,fixture.level.getGameTime());
                helper.assertTrue(fixture.level.addFreshEntity(smithBody),"The original native blacksmith has a real local body");
                smith.presenceEntityId=smithBody.getUUID();
                // Direct individual decision controls use the real clock and recipe owner;
                // actual scheduler cadence is a separate existing queue acceptance.
                for(int i=0;i<6;i++)step.invoke(null,server,fixture.data,ledger,smith,cycle);
                var products=ledger.lots().stream().filter(l->l.status==com.huntersandgates.society.commerce.CommerceState.LotStatus.FIXED_PRICE)
                        .map(l->ItemStack.parseOptional(server.registryAccess(),l.stack)).toList();
                helper.assertTrue(products.size()==2&&products.stream().anyMatch(s->s.is(Items.IRON_SWORD))
                        &&products.stream().anyMatch(s->s.is(Items.IRON_PICKAXE)),"Two different actual registered native recipes completed from paid finite stock");
                helper.assertTrue(business.stock().get(CityLifeState.Good.IRON_INGOT)==3&&business.stock().get(CityLifeState.Good.STICK)==5
                        &&smith.marketGold==954&&fixture.state.totalGold()+smith.marketGold==money,
                        "Five ingots and three sticks consumed; 46 gold moved into the actual company without minting money");
                var active=com.huntersandgates.citylife.ForgePresentation.class.getDeclaredField("ACTIVE");active.setAccessible(true);
                var sequences=(Map<?,?>)active.get(null);
                helper.assertTrue(sequences.containsKey(smithBody),"Completed production schedules visible work for the original loaded blacksmith");
                var sequence=sequences.get(smithBody);var anvilField=sequence.getClass().getDeclaredField("anvil");anvilField.setAccessible(true);
                helper.assertTrue(anvil.equals(anvilField.get(sequence)),"Native production selects the nearest real loaded anvil inside its workshop");
                var beforeHand=smithBody.getMainHandItem().copy();var beforePosition=smithBody.position();
                com.huntersandgates.citylife.ForgePresentation.tick(smithBody);
                helper.assertTrue(sequences.containsKey(smithBody)&&ItemStack.matches(beforeHand,smithBody.getMainHandItem())
                        &&smithBody.position().equals(beforePosition)&&fixture.level.getBlockState(anvil).is(Blocks.ANVIL),
                        "Native workstation swing preserves original equipment, position and anvil");
                var hammers=fixture.level.getEntitiesOfClass(com.huntersandgates.entity.ForgeHammerEntity.class,smithBody.getBoundingBox().inflate(5));
                helper.assertTrue(hammers.size()==1&&hammers.getFirst().ownedBy(smithBody)
                        &&hammers.getFirst().anvil().equals(anvil)&&!hammers.getFirst().isPickable()
                        &&!hammers.getFirst().isPushable(),
                        "An authorized native swing creates exactly one non-item hammer visual at its real anvil");
                var hammer=hammers.getFirst();
                for(int tick=1;tick<=com.huntersandgates.entity.ForgeHammerEntity.IMPACT_TICK;tick++)hammer.tick();
                helper.assertTrue(!hammer.isRemoved()&&hammer.age()==com.huntersandgates.entity.ForgeHammerEntity.IMPACT_TICK
                        &&ItemStack.matches(beforeHand,smithBody.getMainHandItem())&&smithBody.position().equals(beforePosition)
                        &&fixture.level.getBlockState(anvil).is(Blocks.ANVIL),
                        "The exact timed cosmetic impact leaves held items, body position and real anvil unchanged");
                fixture.level.setBlock(anvil,Blocks.AIR.defaultBlockState(),3);
                hammer.tick();
                com.huntersandgates.citylife.ForgePresentation.tick(smithBody);
                helper.assertTrue(hammer.isRemoved()&&!sequences.containsKey(smithBody),
                        "Removing the selected anvil cancels both its hammer visual and remaining presentation");
                // Re-enter the presentation boundary only, without another
                // production/payment decision; check fallback station selection.
                com.huntersandgates.citylife.ForgePresentation.begin(server,fixture.data,smith);
                helper.assertTrue(sequences.containsKey(smithBody)&&farther.equals(anvilField.get(sequences.get(smithBody))),
                        "A fresh presentation uses the remaining reachable real anvil");
                smithBody.setPos(Vec3.atBottomCenterOf(fixture.hotel.entrance()));
                com.huntersandgates.citylife.ForgePresentation.tick(smithBody);
                helper.assertTrue(!sequences.containsKey(smithBody),"Leaving the actual workshop cancels remaining visual swings");
                // Native local approach control: a six-block, genuinely supported
                // corridor and a single distant anvil. No production or wallet mutation.
                fixture.level.setBlock(farther,Blocks.AIR.defaultBlockState(),3);
                for(int x=-1;x<=7;x++)for(int z=-1;z<=1;z++){
                    var stand=point.offset(x,0,z);
                    fixture.level.setBlock(stand.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                    fixture.level.setBlock(stand,Blocks.AIR.defaultBlockState(),3);
                    fixture.level.setBlock(stand.above(),Blocks.AIR.defaultBlockState(),3);
                }
                var distant=point.relative(Direction.EAST,6);
                fixture.level.setBlock(distant,Blocks.ANVIL.defaultBlockState(),3);
                smithBody.setPos(Vec3.atBottomCenterOf(point));smithBody.setNoAi(false);
                smithBody.setOnGround(true);smithBody.getNavigation().stop();
                var positionBeforeApproach=smithBody.position();
                var handBeforeApproach=smithBody.getMainHandItem().copy();
                var ledgerBeforeApproach=ledger.toTag();
                com.huntersandgates.citylife.ForgePresentation.begin(server,fixture.data,smith);
                var approaching=sequences.get(smithBody);
                helper.assertTrue(approaching!=null&&distant.equals(anvilField.get(approaching))
                        &&smithBody.getNavigation().getPath()!=null&&smithBody.getNavigation().getPath().canReach()
                        &&smithBody.position().equals(positionBeforeApproach),
                        "An idle native blacksmith requests an actual reachable local path rather than teleporting to the distant anvil");
                var approachField=approaching.getClass().getDeclaredField("approach");approachField.setAccessible(true);
                helper.assertTrue(approachField.get(approaching)==smithBody.getNavigation().getPath(),
                        "The workstation approach owns only its exact native navigation path");
                fixture.level.setBlock(distant,Blocks.AIR.defaultBlockState(),3);
                com.huntersandgates.citylife.ForgePresentation.tick(smithBody);
                helper.assertTrue(!sequences.containsKey(smithBody)&&smithBody.getNavigation().isDone()
                        &&smithBody.position().equals(positionBeforeApproach)
                        &&ItemStack.matches(handBeforeApproach,smithBody.getMainHandItem())&&ledger.toTag().equals(ledgerBeforeApproach),
                        "Removing the distant anvil cancels just its own navigation without moving the actor or replaying production");
                fixture.level.setBlock(distant,Blocks.ANVIL.defaultBlockState(),3);
                var navigation=smithBody.getNavigation();
                var unrelated=navigation.createPath(point.relative(Direction.EAST,3),0);
                helper.assertTrue(unrelated!=null&&unrelated.canReach()&&navigation.moveTo(unrelated,.8)
                        &&navigation.getPath()==unrelated&&!navigation.isDone(),
                        "An independent native goal has its own reachable path");
                com.huntersandgates.citylife.ForgePresentation.begin(server,fixture.data,smith);
                helper.assertTrue(!sequences.containsKey(smithBody)&&navigation.getPath()==unrelated&&!navigation.isDone(),
                        "Completed crafting presentation yields to a pre-existing unrelated native goal");
                navigation.stop();
                com.huntersandgates.citylife.ForgePresentation.begin(server,fixture.data,smith);
                var ownedApproach=sequences.get(smithBody);
                helper.assertTrue(ownedApproach!=null&&approachField.get(ownedApproach)==navigation.getPath(),
                        "Idle smith can request the local workstation path again");
                var replacement=navigation.createPath(point.relative(Direction.EAST,3),0);
                helper.assertTrue(replacement!=null&&replacement.canReach()&&navigation.moveTo(replacement,.8)
                        &&replacement!=approachField.get(ownedApproach)&&navigation.getPath()==replacement&&!navigation.isDone(),
                        "An independent goal replaces the exact workstation path");
                com.huntersandgates.citylife.ForgePresentation.tick(smithBody);
                helper.assertTrue(!sequences.containsKey(smithBody)&&navigation.getPath()==replacement&&!navigation.isDone()
                        &&smithBody.position().equals(positionBeforeApproach)
                        &&ItemStack.matches(handBeforeApproach,smithBody.getMainHandItem())&&ledger.toTag().equals(ledgerBeforeApproach),
                        "Forge interruption preserves the replacement route and exact original economic state");
                navigation.stop();smithBody.setNoAi(true);
                var restored=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
                helper.assertTrue(restored.hg$getServices().cityLife().property(workshop).owner().id().equals(worker.id())
                        &&restored.hg$getServices().cityLife().business(workshop).stock().equals(business.stock())
                        &&restored.hg$getServices().commerce().lots().stream().filter(l->l.status==com.huntersandgates.society.commerce.CommerceState.LotStatus.FIXED_PRICE).count()==2,
                        "Private deed, remaining finite supply and original products survive native save/load");
            }finally{if(smithBody!=null)smithBody.discard();fixture.data.allHunterProfiles().remove(smith);}
        }helper.succeed();
    }

    /** Test-scoped day checkpoints on the native clock and saved commerce queue.
     * No direct production-method calls, no global clock changes outside this synchronous fixture,
     * and no claim that six real elapsed society days or ordinary commuting were rendered. */
    @GameTest(template="empty",batch=BATCH,timeoutTicks=180)
    public static void fundedWorkshopProductionUsesOneCommittedDecisionPerDayAcrossReload(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true)){
            var server=fixture.level.getServer();var data=fixture.data;
            var clock=HunterSocietySavedData.class.getDeclaredField("simulationCycle");clock.setAccessible(true);
            long originalCycle=clock.getLong(data);
            var smith=new com.nexshey.huntersociety.data.SocietyHunterProfile(UUID.randomUUID(),null,"Daily workshop smith","E","Fighter");
            smith.level=1;smith.potential=50;smith.awakeningPower=100;smith.powerCeiling=500;smith.marketGold=1000;smith.markIndependent();
            com.nexshey.huntersociety.hunter.HunterProgressionRules.recalculatePower(smith);data.putHunterProfile(smith);
            var owner=com.huntersandgates.society.commerce.CommerceState.Owner.hunter(smith.hunterId);
            var ledgerClass=com.huntersandgates.society.commerce.CommerceState.class;
            var queueField=ledgerClass.getDeclaredField("pendingHunters");queueField.setAccessible(true);
            var dayField=ledgerClass.getDeclaredField("pendingCycle");dayField.setAccessible(true);
            var cursorField=ledgerClass.getDeclaredField("hunterCursor");cursorField.setAccessible(true);
            try{
                var initial=SocietyServices.state(server);
                long start=Math.max(1,originalCycle);
                clock.setLong(data,start);
                initial.life().enroll(smith.hunterId,com.huntersandgates.society.life.LifeState.Career.BLACKSMITH,
                        com.huntersandgates.society.life.LifeState.Specialty.FRONTLINE,"Daily native work",false,25,false,start,0,0);
                initial.life().observe(smith.hunterId,start,0,0,true,false,0,com.huntersandgates.society.life.LifeState.Routine.WORKING);
                String workshop=fixture.workshop.id();
                var worker=fixture.state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT
                        &&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
                helper.assertTrue(fixture.state.employ(worker.id(),workshop),"Use an existing eligible workshop employee");
                var location=CityLifeState.Civilian.class.getDeclaredField("location");location.setAccessible(true);location.set(worker,workshop);
                var routine=CityLifeState.Civilian.class.getDeclaredField("routine");routine.setAccessible(true);routine.set(worker,CityLifeState.Routine.WORKING);
                helper.assertTrue(fixture.state.restock(workshop,start),"Initial paid shipment supplies finite workshop stock");
                long conserved=fixture.state.totalGold()+smith.marketGold;
                int reputation=smith.professionalReputation;
                long[] expectedGold={984,982,982,958,954,954};
                int[] expectedIron={6,6,6,3,3,3},expectedSticks={8,7,7,7,5,5};
                int[] expectedProducts={0,0,1,1,1,2};
                for(int day=0;day<6;day++){
                    long cycle=start+day;clock.setLong(data,cycle);
                    var services=SocietyServices.state(server);var ledger=services.commerce();
                    @SuppressWarnings("unchecked") var queue=(List<UUID>)queueField.get(ledger);
                    // Scope the existing native queue to this one disposable specialist.
                    // Do not let unrelated native world profiles trade during the fixture.
                    queue.clear();queue.add(smith.hunterId);dayField.setLong(ledger,cycle);cursorField.setInt(ledger,0);
                    com.huntersandgates.society.commerce.CommerceService.advance(server,data,ledger,cycle,1);
                    var stock=services.cityLife().business(workshop).stock();
                    long productCount=ledger.lots().stream().filter(l->owner.equals(l.owner)&&!l.stack.isEmpty())
                            .map(l->ItemStack.parseOptional(server.registryAccess(),l.stack))
                            .filter(s->s.is(Items.IRON_SWORD)||s.is(Items.IRON_PICKAXE)).count();
                    helper.assertTrue(ledger.pendingActors()==0&&smith.marketGold==expectedGold[day]
                            &&stock.get(CityLifeState.Good.IRON_INGOT)==expectedIron[day]
                            &&stock.get(CityLifeState.Good.STICK)==expectedSticks[day]
                            &&productCount==expectedProducts[day]&&services.cityLife().totalGold()+smith.marketGold==conserved,
                            "Day "+day+" commits exactly one funded procurement or production decision");
                    // Native save/load of the actual extension envelope, including the spent queue cursor.
                    var saved=load(data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
                    var restored=((SocietyServicesCarrier)(Object)saved).hg$getServices();
                    helper.assertTrue(restored!=null&&restored.commerce().pendingActors()==0
                            &&restored.commerce().toTag().equals(ledger.toTag())
                            &&CityLifeCodec.encode(restored.cityLife()).equals(CityLifeCodec.encode(services.cityLife()))
                            &&saved.getHunterProfile(smith.hunterId)!=null
                            &&saved.getHunterProfile(smith.hunterId).marketGold==smith.marketGold,
                            "Day "+day+" reload retains exact inputs, products, company and original wallet");
                    fixture.carrier.hg$setServices(restored);
                    // Snapshot each exact original item and owner separately from the
                    // ordinary maintenance/status cursor, which is allowed to advance.
                    var beforeLots=restored.commerce().lots().stream().collect(java.util.stream.Collectors.toMap(
                            lot->lot.id,lot->Map.entry(lot.owner,lot.stack.copy())));
                    String cityBefore=CityLifeCodec.encode(restored.cityLife());
                    long beforeGold=smith.marketGold;int beforeReputation=smith.professionalReputation;
                    com.huntersandgates.society.commerce.CommerceService.advance(server,data,restored.commerce(),cycle,1);
                    // Lot inspection may advance the ordinary maintenance cursor or expire a listing,
                    // but it cannot replay a purchase or create another product on this day.
                    helper.assertTrue(restored.commerce().pendingActors()==0&&smith.marketGold==beforeGold
                            &&smith.professionalReputation==beforeReputation
                            &&CityLifeCodec.encode(restored.cityLife()).equals(cityBefore)
                            &&restored.commerce().payments().isEmpty()
                            &&restored.commerce().lots().stream().collect(java.util.stream.Collectors.toMap(
                                lot->lot.id,lot->Map.entry(lot.owner,lot.stack.copy()))).equals(beforeLots),
                            "Day "+day+" completed cursor does not permit repeat workshop production after reload");
                }
                var finalServices=SocietyServices.state(server);
                var products=finalServices.commerce().lots().stream().filter(l->owner.equals(l.owner)&&!l.stack.isEmpty())
                        .map(l->ItemStack.parseOptional(server.registryAccess(),l.stack)).toList();
                helper.assertTrue(products.size()==2&&products.stream().anyMatch(s->s.is(Items.IRON_SWORD))
                        &&products.stream().anyMatch(s->s.is(Items.IRON_PICKAXE))
                        &&smith.professionalReputation==Math.min(100,reputation+2)
                        &&finalServices.cityLife().totalGold()+smith.marketGold==conserved,
                        "Six native day checkpoints retain both exact recipe products and two completed work rewards");
            }finally{clock.setLong(data,originalCycle);data.allHunterProfiles().remove(smith);}
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void paidOriginalOakSuppliesNativePlanksSticksAndBlacksmithSword(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var seller=TestHunters.unawakened(helper)){
            var server=fixture.level.getServer();var data=fixture.data;var services=SocietyServices.state(server);
            var ledger=services.commerce();long cycle=data.getSimulationCycle();
            var smith=new com.nexshey.huntersociety.data.SocietyHunterProfile(UUID.randomUUID(),null,"Wood supply smith","E","Fighter");
            smith.level=1;smith.potential=50;smith.awakeningPower=100;smith.powerCeiling=500;smith.marketGold=1000;smith.markIndependent();
            com.nexshey.huntersociety.hunter.HunterProgressionRules.recalculatePower(smith);data.putHunterProfile(smith);
            try{
                services.life().enroll(smith.hunterId,com.huntersandgates.society.life.LifeState.Career.BLACKSMITH,
                        com.huntersandgates.society.life.LifeState.Specialty.FRONTLINE,"Wood supply",false,25,false,cycle,0,0);
                services.life().observe(smith.hunterId,cycle,0,0,true,false,0,com.huntersandgates.society.life.LifeState.Routine.WORKING);
                var commerce=com.huntersandgates.society.commerce.CommerceService.class;
                var owner=com.huntersandgates.society.commerce.CommerceState.Owner.hunter(smith.hunterId);
                var step=commerce.getDeclaredMethod("autonomousBlacksmith",net.minecraft.server.MinecraftServer.class,
                        HunterSocietySavedData.class,com.huntersandgates.society.commerce.CommerceState.class,
                        com.nexshey.huntersociety.data.SocietyHunterProfile.class,long.class);step.setAccessible(true);
                long sellerGold=PlayerGuildFunds.balance(seller.player);
                var iron=new ItemStack(Items.IRON_INGOT,2);
                seller.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,iron.copy());
                var ironOffer=com.huntersandgates.society.commerce.CommerceService.openFixedPrice(seller.player,data,ledger,1,3);
                helper.assertTrue(ironOffer.ok()&&seller.player.getMainHandItem().isEmpty(),"Original iron enters native escrow");
                step.invoke(null,server,data,ledger,smith,cycle);
                helper.assertTrue(ledger.lot(ironOffer.id()).owner.equals(owner)&&smith.marketGold==999
                        &&ItemStack.matches(iron,ItemStack.parseOptional(server.registryAccess(),ledger.lot(ironOffer.id()).stack)),
                        "Autonomous procurement buys the exact original iron from the native wallet");
                var original=new ItemStack(Items.OAK_LOG,2);
                seller.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,original.copy());
                var offered=com.huntersandgates.society.commerce.CommerceService.openFixedPrice(seller.player,data,ledger,1,3);
                helper.assertTrue(offered.ok()&&seller.player.getMainHandItem().isEmpty(),"Plain wood enters actual finite escrow");
                // A changed datapack must not make the smith repeatedly buy unusable wood.
                // Restore the original registry before every later native decision.
                var recipes=server.getRecipeManager();var originals=java.util.List.copyOf(recipes.getRecipes());
                for(String absent:java.util.List.of("minecraft:oak_planks","minecraft:stick")){
                    try{
                        recipes.replaceRecipes(originals.stream().filter(r->!r.id().toString().equals(absent)).toList());
                        step.invoke(null,server,data,ledger,smith,cycle);
                        helper.assertTrue(ledger.lot(offered.id()).owner.equals(
                                com.huntersandgates.society.commerce.CommerceState.Owner.player(seller.player.getUUID()))
                                &&ItemStack.matches(original,ItemStack.parseOptional(server.registryAccess(),ledger.lot(offered.id()).stack))
                                &&smith.marketGold==999,"Missing "+absent+" leaves original wood and native wallet untouched");
                    }finally{recipes.replaceRecipes(originals);}
                }
                step.invoke(null,server,data,ledger,smith,cycle);
                var bought=ledger.lot(offered.id());
                helper.assertTrue(bought.owner.equals(owner)&&ItemStack.matches(original,ItemStack.parseOptional(server.registryAccess(),bought.stack))
                        &&smith.marketGold==998,"Native daily decision buys exact real wood at the listed price, without abstract delivery");
                seller.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.OAK_LOG));
                var duplicate=com.huntersandgates.society.commerce.CommerceService.openFixedPrice(seller.player,data,ledger,1,3);
                helper.assertTrue(duplicate.ok(),"A second real seller offer remains available for the transit control");
                var receivedStatus=bought.status;
                try{
                    // Negative custody fixture, not a simulated freight arrival.
                    bought.status=com.huntersandgates.society.commerce.CommerceState.LotStatus.IN_TRANSIT;
                    step.invoke(null,server,data,ledger,smith,cycle);
                    helper.assertTrue(smith.marketGold==998&&ledger.lot(duplicate.id()).owner.equals(
                            com.huntersandgates.society.commerce.CommerceState.Owner.player(seller.player.getUUID()))
                            &&ItemStack.matches(original,ItemStack.parseOptional(server.registryAccess(),bought.stack)),
                            "An already funded original shipment blocks duplicate purchasing and premature consumption");
                }finally{bought.status=receivedStatus;}
                helper.assertTrue(com.huntersandgates.society.commerce.CommerceService.cancelFixedPrice(
                        seller.player,data,ledger,duplicate.id(),1).ok(),"The untouched duplicate offer can be cancelled by its original seller");
                java.util.function.ToIntFunction<net.minecraft.world.item.Item> count=item->ledger.lots().stream()
                        .filter(l->l.owner.equals(owner)&&l.status==com.huntersandgates.society.commerce.CommerceState.LotStatus.STORED)
                        .map(l->ItemStack.parseOptional(server.registryAccess(),l.stack)).filter(stack->stack.is(item)).mapToInt(ItemStack::getCount).sum();
                step.invoke(null,server,data,ledger,smith,cycle);
                helper.assertTrue(count.applyAsInt(Items.OAK_LOG)==1&&count.applyAsInt(Items.OAK_PLANKS)==4
                        &&count.applyAsInt(Items.STICK)==0,"One original log is consumed by the actual oak planks recipe");
                step.invoke(null,server,data,ledger,smith,cycle);
                helper.assertTrue(count.applyAsInt(Items.OAK_LOG)==1&&count.applyAsInt(Items.OAK_PLANKS)==2
                        &&count.applyAsInt(Items.STICK)==4,"Two real planks become exactly four sticks in a separate decision");
                step.invoke(null,server,data,ledger,smith,cycle);
                helper.assertTrue(count.applyAsInt(Items.IRON_INGOT)==0&&count.applyAsInt(Items.STICK)==3
                        &&ledger.lots().stream().filter(l->l.owner.equals(owner)&&l.status==com.huntersandgates.society.commerce.CommerceState.LotStatus.FIXED_PRICE)
                          .map(l->ItemStack.parseOptional(server.registryAccess(),l.stack)).filter(stack->stack.is(Items.IRON_SWORD)).count()==1,
                        "Actual native sword consumes the paid iron and one genuinely crafted stick");
                helper.assertTrue(com.huntersandgates.society.commerce.CommerceService.claimProceeds(seller.player,data,ledger).ok()
                        &&PlayerGuildFunds.balance(seller.player)==sellerGold+2&&smith.marketGold==998,
                        "Only two original paid listings move gold; intermediate conversions never mint money");
                var restored=(SocietyServicesCarrier)(Object)load(data.save(new CompoundTag(),server.registryAccess()),server.registryAccess());
                var recovered=restored.hg$getServices().commerce();
                helper.assertTrue(recovered.lots().stream().filter(l->l.owner.equals(owner)).map(l->ItemStack.parseOptional(server.registryAccess(),l.stack))
                        .filter(stack->stack.is(Items.STICK)).mapToInt(ItemStack::getCount).sum()==3
                        &&ItemStack.matches(ItemStack.parseOptional(server.registryAccess(),recovered.lot(offered.id()).stack),new ItemStack(Items.OAK_LOG)),
                        "Exact remaining original log and crafted sticks survive native save/reload");
            }finally{data.allHunterProfiles().remove(smith);}
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=180)
    public static void staffedEquipmentCounterUsesOneRealLocalConsignmentAndNativeSettlement(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var source=TestHunters.unawakened(helper);var buyer=TestHunters.unawakened(helper)){
            var server=fixture.level.getServer();var services=SocietyServices.state(server);
            var ledger=services.commerce();long cycle=fixture.data.getSimulationCycle();
            var seller=new com.nexshey.huntersociety.data.SocietyHunterProfile(UUID.randomUUID(),null,"Consigning Hunter","E","Fighter");
            seller.level=1;seller.potential=50;seller.awakeningPower=100;seller.powerCeiling=500;seller.marketGold=1000;seller.markIndependent();
            com.nexshey.huntersociety.hunter.HunterProgressionRules.recalculatePower(seller);
            fixture.data.putHunterProfile(seller);
            try{
                var life=services.life();
                life.enroll(seller.hunterId,com.huntersandgates.society.life.LifeState.Career.HUNTER,com.huntersandgates.society.life.LifeState.Specialty.FRONTLINE,"Test consignment",false,25,false,cycle,0,0);
                life.observe(seller.hunterId,cycle,0,0,true,false,0,com.huntersandgates.society.life.LifeState.Routine.AVAILABLE);
                var sword=new ItemStack(Items.IRON_SWORD);sword.setDamageValue(7);
                sword.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Real consigned sword"));
                source.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,sword.copy());
                var acquired=com.huntersandgates.society.commerce.CommerceService.openFixedPrice(source.player,fixture.data,ledger,1,3);
                helper.assertTrue(acquired.ok()&&com.huntersandgates.society.commerce.CommerceService.buyFixedPriceHunter(server,fixture.data,ledger,seller.hunterId,acquired.id(),1).ok()
                        &&com.huntersandgates.society.commerce.CommerceService.claimProceeds(source.player,fixture.data,ledger).ok()
                        &&com.huntersandgates.society.commerce.CommerceService.openHunterFixedPrice(server,fixture.data,ledger,seller.hunterId,acquired.id()).ok(),
                        "The counter stock originates in an actual native Hunter-owned lot");
                buyer.state().golds=1_000_000_000_000L;
                var point=fixture.workshop.entrance().relative(Direction.SOUTH,2);
                fixture.level.setBlock(point.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                fixture.level.setBlock(point,Blocks.AIR.defaultBlockState(),3);fixture.level.setBlock(point.above(),Blocks.AIR.defaultBlockState(),3);
                buyer.player.setPos(Vec3.atBottomCenterOf(point));
                helper.assertTrue(!com.huntersandgates.citylife.CityEquipmentCounter.open(buyer.player,fixture.workshop.id()).open(),"An empty building is not an operating counter");
                var worker=fixture.state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.workplace().isEmpty()).findFirst().orElseThrow();
                helper.assertTrue(fixture.state.employ(worker.id(),fixture.workshop.id()),"A real existing civilian is employed by the workshop");
                // Disposable fixture establishes the saved arrival/work checkpoint and an actual local native body;
                // this test does not certify the separate commuting scheduler.
                var location=CityLifeState.Civilian.class.getDeclaredField("location");location.setAccessible(true);location.set(worker,fixture.workshop.id());
                var routine=CityLifeState.Civilian.class.getDeclaredField("routine");routine.setAccessible(true);routine.set(worker,CityLifeState.Routine.WORKING);
                var body=EntityType.VILLAGER.create(fixture.level);body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);
                body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);body.setPos(Vec3.atBottomCenterOf(point));
                helper.assertTrue(fixture.level.addFreshEntity(body),"The assigned employee has a real loaded body");
                var view=com.huntersandgates.citylife.CityEquipmentCounter.open(buyer.player,fixture.workshop.id());
                helper.assertTrue(view.open()&&view.rows().size()==1&&view.rows().getFirst().title().equals("Real consigned sword")&&view.token()!=null,"Only the exact local Hunter listing appears");
                long balance=PlayerGuildFunds.balance(buyer.player),price=view.rows().getFirst().totalPrice(),hunterGold=seller.marketGold;
                helper.assertTrue(!com.huntersandgates.citylife.CityEquipmentCounter.purchase(source.player,view.token(),0).ok(),"Foreign player cannot use the quote");
                life.observe(seller.hunterId,cycle,0,0,true,false,1,com.huntersandgates.society.life.LifeState.Routine.AVAILABLE);
                helper.assertTrue(!com.huntersandgates.citylife.CityEquipmentCounter.purchase(buyer.player,view.token(),0).ok()&&PlayerGuildFunds.balance(buyer.player)==balance,"Changed consignment region fails without debit");
                life.observe(seller.hunterId,cycle,0,0,true,false,0,com.huntersandgates.society.life.LifeState.Routine.AVAILABLE);
                var staffed=com.huntersandgates.citylife.CityEquipmentCounter.open(buyer.player,fixture.workshop.id());
                routine.set(worker,CityLifeState.Routine.HOME);
                helper.assertTrue(!com.huntersandgates.citylife.CityEquipmentCounter.purchase(buyer.player,staffed.token(),0).ok()&&PlayerGuildFunds.balance(buyer.player)==balance,"Employee going off duty invalidates checkout");
                routine.set(worker,CityLifeState.Routine.WORKING);
                var fresh=com.huntersandgates.citylife.CityEquipmentCounter.open(buyer.player,fixture.workshop.id());
                buyer.player.setPos(Vec3.atBottomCenterOf(fixture.hotel.entrance()));
                helper.assertTrue(!com.huntersandgates.citylife.CityEquipmentCounter.purchase(buyer.player,fresh.token(),0).ok()&&PlayerGuildFunds.balance(buyer.player)==balance,"Leaving the actual counter invalidates checkout");
                buyer.player.setPos(Vec3.atBottomCenterOf(point));
                var finalQuote=com.huntersandgates.citylife.CityEquipmentCounter.open(buyer.player,fixture.workshop.id());
                helper.assertTrue(com.huntersandgates.citylife.CityEquipmentCounter.purchase(buyer.player,finalQuote.token(),0).ok()
                        &&!com.huntersandgates.citylife.CityEquipmentCounter.purchase(buyer.player,finalQuote.token(),0).ok()
                        &&PlayerGuildFunds.balance(buyer.player)==balance-price,"One native price is paid; the one-use quote cannot replay");
                helper.assertTrue(com.huntersandgates.society.commerce.CommerceService.claimLot(buyer.player,fixture.data,ledger,acquired.id()).ok()
                        &&ItemStack.matches(sword,buyer.player.getMainHandItem())&&ledger.payments().size()==1
                        &&ledger.payments().getFirst().owner.equals(com.huntersandgates.society.commerce.CommerceState.Owner.hunter(seller.hunterId)),
                        "Claim returns the original component-bearing item and actual NPC seller owns the sole payable");
                com.huntersandgates.society.commerce.CommerceService.advance(server,fixture.data,ledger,cycle,8);
                helper.assertTrue(seller.marketGold==hunterGold+price&&ledger.payments().isEmpty(),"Native seller wallet receives the exact sale once");
                helper.assertTrue(com.huntersandgates.citylife.CityEquipmentCounter.open(buyer.player,fixture.workshop.id()).rows().isEmpty(),"Counter does not create replacement stock after purchase");
            }finally{fixture.data.allHunterProfiles().remove(seller);}
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=180)
    public static void emergencyWorkersAndEvacueesTakeRealTripsAndResolutionClearsOnlyItsOwnClosure(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true)){
            var server=fixture.level.getServer();var people=fixture.state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT).toList();
            helper.assertTrue(fixture.state.employ(people.get(0).id(),fixture.police.id())&&fixture.state.employ(people.get(1).id(),fixture.hospital.id()),"Existing funded residents take real police and medical jobs");
            var transport=SocietyServices.state(server).transport();
            for(var destination:List.of(fixture.hotel,fixture.hospital))transport.register(new TransportState.Route("fixture/rescue/"+destination.kind().name().toLowerCase(java.util.Locale.ROOT),
                    fixture.apartment.id(),destination.id(),TransportState.Mode.BUS,0,128,20,1,1,TransportState.ServiceStatus.READY,"explicit_native_rescue_fixture",List.of()));
            long cycle=CityLifeService.cycle(server);UUID incident=UUID.randomUUID();BlockPos origin=fixture.apartment.entrance();
            fixture.state.reportIncident(incident,CityLifeState.IncidentKind.GATE_BREAK,0,0,"native-fixture-gate",new CityLifeState.Position(origin.getX(),origin.getY(),origin.getZ()),cycle);
            UUID other=UUID.randomUUID();com.huntersandgates.transport.service.TransportService.setIncidentRoadClosure(server,other,origin,32,true);
            var process=CityLifeService.class.getDeclaredMethod("processIncidents",net.minecraft.server.MinecraftServer.class,CityLifeState.class,long.class,InfrastructurePlan.class,int.class);process.setAccessible(true);
            var plan=InfrastructureServer.planFor(fixture.level).orElseThrow();long money=fixture.state.totalGold();
            for(int step=0;step<8;step++){
                process.invoke(null,server,fixture.state,cycle,plan,2);
                for(var trip:List.copyOf(transport.trips()))if(!trip.terminal())transport.advanceOffscreen(trip.id(),com.huntersandgates.transport.service.TransportService.clock(server)+2);
            }
            var event=fixture.state.incident(incident);
            helper.assertTrue(event.workers().size()==2&&!event.affected().isEmpty()&&event.status()==CityLifeState.IncidentStatus.RESPONDING,
                    "Ordinary responders travel to shelter/hospital while all other residents reach a registered safe facility without player intervention");
            helper.assertTrue(transport.trips().stream().allMatch(t->t.purpose()==TransportState.Purpose.EMERGENCY&&t.paid()==0&&t.status()==TransportState.Status.ARRIVED)
                    &&fixture.state.totalGold()==money,"Emergency transport uses real zero-fare trip identities and funded wages, preserving total city gold");
            helper.assertTrue(fixture.state.civilian(people.get(0).id()).routine()==CityLifeState.Routine.RESPONDING
                    &&fixture.state.civilian(people.get(1).id()).location().equals(fixture.hospital.id()),"Responders remain at their actual assigned destinations");
            CityLifeService.resolvedGateBreak(server,incident);process.invoke(null,server,fixture.state,cycle,plan,2);
            helper.assertTrue(!transport.closedRoadEdges().isEmpty(),"Resolving one gate does not reopen another incident's overlapping road closure");
            com.huntersandgates.transport.service.TransportService.setIncidentRoadClosure(server,other,origin,32,false);
            process.invoke(null,server,fixture.state,cycle+1,plan,2);
            helper.assertTrue(event.status()==CityLifeState.IncidentStatus.CLOSED&&transport.closedRoadEdges().isEmpty(),"Native resolution leads through recovery and releases only its own traffic restrictions");
            var restored=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
            helper.assertTrue(restored.hg$getServices().cityLife().incident(incident).workers().equals(event.workers()),"Real responder identities and completed disaster outcome survive the native checkpoint");
        }helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void historicalMemorialUsesRealParkBlocksAndDoesNotOverwrite(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true,FacilityKind.PARK)){
            var park=InfrastructureServer.planFor(fixture.level).orElseThrow().facilities().stream()
                    .filter(f->f.kind()==FacilityKind.PARK).findFirst().orElseThrow();
            long seed=7L;
            UUID region=com.huntersandgates.history.CivicChronicleSource.countryRegion(seed,park.countryId());
            var history=com.huntersandgates.history.WorldChronicle.existingWorld(seed,10,
                    com.huntersandgates.history.WorldChronicle.Era.ESTABLISHED,List.of(region));
            UUID incident=UUID.randomUUID();
            var sourceType=com.huntersandgates.history.CityChronicleSource.IncidentType.FIRE;
            var closedStage=com.huntersandgates.history.CityChronicleSource.Stage.CLOSED;
            var closure=com.huntersandgates.history.CityChronicleSource.closureId(incident);
            var placement=Class.forName("com.huntersandgates.citylife.CityHistoryRuntime").getDeclaredMethod(
                    "placeMemorial",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,
                    com.huntersandgates.history.WorldChronicle.class,UUID.class,UUID.class,CityLifeState.IncidentKind.class,long.class);
            placement.setAccessible(true);
            BlockPos pos=new BlockPos(park.footprint().minX()+7,park.groundY()+1,park.footprint().minZ()+7);
            BlockPos sign=pos.above();
            // Deliberately supplied test geometry and closed-incident input, not a claim of generated or played history.
            fixture.level.setBlock(pos.below(),com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(
                    park,pos.getX(),pos.getY()-1,pos.getZ()),3);
            fixture.level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
            fixture.level.setBlock(sign,Blocks.AIR.defaultBlockState(),3);
            java.util.function.BooleanSupplier place=()->{
                try{return ((com.huntersandgates.history.CityChronicleSource.Update)placement.invoke(null,
                        fixture.level,fixture.state,park,history,region,closure,CityLifeState.IncidentKind.FIRE,12L)).changed();}
                catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
            };
            helper.assertTrue(!place.getAsBoolean()&&fixture.level.getBlockState(pos).isAir(),"No native closure, no memorial");
            UUID root=CityChronicleSource.rootId(incident,sourceType);
            helper.assertTrue(history.enqueue(new WorldChronicle.Event(root,10,region,
                    WorldChronicle.Kind.CITY_FIRE_REPORTED,WorldChronicle.Origin.COMMITTED,
                    WorldChronicle.Visibility.PUBLIC,List.of(),List.of()))==WorldChronicle.Offer.QUEUED,
                    "Disposable public city report queued");
            helper.assertTrue(history.enqueue(new WorldChronicle.Event(closure,11,region,
                    WorldChronicle.Kind.CITY_CLOSED_OBSERVED,WorldChronicle.Origin.COMMITTED,
                    WorldChronicle.Visibility.PUBLIC,List.of(),List.of(root)))==WorldChronicle.Offer.QUEUED,
                    "Disposable closure queued, not archived");
            helper.assertTrue(!place.getAsBoolean()&&fixture.level.getBlockState(pos).isAir()&&
                    fixture.level.getBlockState(sign).isAir(),"Pending evidence cannot authorize any physical memorial blocks");
            helper.assertTrue(history.drain(1).recorded()==1&&!place.getAsBoolean()&&
                    fixture.level.getBlockState(pos).isAir()&&fixture.level.getBlockState(sign).isAir(),
                    "An archived report without an archived closure cannot place a memorial");
            helper.assertTrue(history.drain(1).recorded()==1,"Closure now has its archived causal parent");
            com.huntersandgates.history.CityChronicleSource.incident(history,incident,region,sourceType,closedStage,true,11);
            fixture.level.setBlock(pos,Blocks.GOLD_BLOCK.defaultBlockState(),3);
            helper.assertTrue(!place.getAsBoolean()&&fixture.level.getBlockState(pos).is(Blocks.GOLD_BLOCK),
                    "Existing replacement block is preserved");
            fixture.level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
            var occupant=EntityType.HUSK.create(fixture.level);occupant.setNoAi(true);occupant.setNoGravity(true);
            occupant.setPos(Vec3.atBottomCenterOf(pos));fixture.level.addFreshEntity(occupant);
            helper.assertTrue(!place.getAsBoolean()&&fixture.level.getBlockState(pos).isAir(),"Living body prevents placement");
            occupant.discard();
            helper.assertTrue(place.getAsBoolean()&&fixture.level.getBlockState(pos).is(Blocks.POLISHED_DEEPSLATE)&&
                    fixture.level.getBlockEntity(sign) instanceof net.minecraft.world.level.block.entity.SignBlockEntity plaque&&
                    plaque.isWaxed()&&plaque.getFrontText().getMessage(1,false).getString().equals("City fire"),
                    "Actual public park memorial has a stone pedestal and waxed readable inscription");
            int count=history.archivedCount();
            helper.assertTrue(!place.getAsBoolean()&&history.archivedCount()==count,"Existing memorial cannot duplicate its receipt");
            var restored=com.huntersandgates.history.ChronicleCodec.decode(com.huntersandgates.history.ChronicleCodec.encode(history));
            helper.assertTrue(restored.retainedEvent(com.huntersandgates.history.CityChronicleSource.identity(
                    park.identity(),com.huntersandgates.history.WorldChronicle.Kind.CITY_MEMORIAL_INSTALLED)).isPresent(),
                    "Actual block placement receipt survives history serialization");
            fixture.level.setBlock(sign,Blocks.AIR.defaultBlockState(),3);
            fixture.level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void individualHunterMemorialKeepsExactNameAndSeparateParkSlots(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true,FacilityKind.PARK)){
            var park=InfrastructureServer.planFor(fixture.level).orElseThrow().facilities().stream()
                    .filter(f->f.kind()==FacilityKind.PARK).findFirst().orElseThrow();
            long seed=7L;
            UUID region=com.huntersandgates.history.CivicChronicleSource.countryRegion(seed,park.countryId());
            var history=com.huntersandgates.history.WorldChronicle.existingWorld(seed,10,
                    com.huntersandgates.history.WorldChronicle.Era.ESTABLISHED,List.of(region));
            UUID hunter=UUID.randomUUID(),other=UUID.randomUUID();
            var civic=SocietyServices.state(fixture.level.getServer()).civic();
            // Explicit fixture identities: drive the real civic retirement/death publisher,
            // without pretending a native battle occurred in this test.
            civic.bindHistoryFactPublisher(fact -> history.observe(com.huntersandgates.history.CivicHistoryFacts.event(fact,seed)));
            civic.observe(hunter,false,"Mira Vale",0,"A",
                    com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE,10);
            civic.observe(hunter,false,"Mira Vale",0,"A",
                    com.huntersandgates.society.civic.CivicState.LicenseStatus.DECEASED,11);
            var death=history.snapshot().events().stream().filter(e->e.kind()==
                    com.huntersandgates.history.WorldChronicle.Kind.HUNTER_DECEASED&&e.subjects().equals(List.of(hunter)))
                    .findFirst().orElseThrow();
            helper.assertTrue(civic.memorial(hunter).name().equals("Mira Vale"),"Real civic owner preserves disclosed name");
            var placement=Class.forName("com.huntersandgates.citylife.CityHistoryRuntime").getDeclaredMethod(
                    "placeHunterMemorial",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,
                    com.huntersandgates.history.WorldChronicle.class,UUID.class,UUID.class,UUID.class,String.class,int.class,long.class);
            placement.setAccessible(true);
            BlockPos recovery=new BlockPos(park.footprint().minX()+7,park.groundY()+1,park.footprint().minZ()+7);
            BlockPos named=new BlockPos(park.footprint().maxX()-7,park.groundY()+1,park.footprint().minZ()+7);
            fixture.level.setBlock(recovery,Blocks.GOLD_BLOCK.defaultBlockState(),3);
            fixture.level.setBlock(named.below(),com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(
                    park,named.getX(),named.getY()-1,named.getZ()),3);
            fixture.level.setBlock(named,Blocks.AIR.defaultBlockState(),3);
            fixture.level.setBlock(named.above(),Blocks.AIR.defaultBlockState(),3);
            java.util.function.Function<String,Boolean> place=name->{
                try{return ((com.huntersandgates.history.CityChronicleSource.Update)placement.invoke(null,
                        fixture.level,fixture.state,park,history,region,hunter,death.id(),name,0,12L)).changed();}
                catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
            };
            helper.assertTrue(!place.apply("Anonymous Hunter")&&fixture.level.getBlockState(named).isAir(),
                    "Anonymous or invalid inscription cannot place a named monument");
            helper.assertTrue(place.apply("Mira Vale")&&fixture.level.getBlockState(named).is(Blocks.POLISHED_DEEPSLATE)&&
                    fixture.level.getBlockEntity(named.above()) instanceof net.minecraft.world.level.block.entity.SignBlockEntity plaque&&
                    plaque.isWaxed()&&plaque.getFrontText().getMessage(1,false).getString().equals("Mira Vale")&&
                    plaque.getBackText().getMessage(1,false).getString().equals("Mira Vale")&&
                    fixture.level.getBlockState(recovery).is(Blocks.GOLD_BLOCK),
                    "Actual waxed named memorial preserves the independent city remembrance corner");
            helper.assertTrue(!place.apply("Mira Vale"),"Repeat placement does not create a duplicate");
            civic.observe(other,false,"Hidden Hunter",0,"A",
                    com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE,10);
            civic.conceal(other,true);
            civic.observe(other,false,"Hidden Hunter",0,"A",
                    com.huntersandgates.society.civic.CivicState.LicenseStatus.DECEASED,12);
            helper.assertTrue(history.snapshot().events().stream().noneMatch(e->e.subjects().contains(other)),
                    "Concealed civic death does not supply public memorial evidence");
            var restored=com.huntersandgates.history.ChronicleCodec.decode(com.huntersandgates.history.ChronicleCodec.encode(history));
            helper.assertTrue(restored.retainedEvent(com.huntersandgates.history.HunterMemorialSource.receiptId(hunter)).isPresent(),
                    "Physical individual memorial receipt survives codec reload");
            fixture.level.setBlock(named.above(),Blocks.AIR.defaultBlockState(),3);
            fixture.level.setBlock(named,Blocks.AIR.defaultBlockState(),3);
            fixture.level.setBlock(recovery,Blocks.AIR.defaultBlockState(),3);
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void sponsoredReconstructionPaysActualWorkshopAndRestoresOneBlock(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var actor=TestHunters.awakened(helper)){
            actor.state().golds=100;
            var level=fixture.level;long cycle=CityLifeService.cycle(level.getServer());
            BlockPos point=fixture.workshop.entrance().relative(Direction.SOUTH,4);
            level.setBlock(point,Blocks.BRICKS.defaultBlockState(),3);
            CityReconstruction.observe(level,List.of(point)); // Explicit retained original-block fixture.
            level.setBlock(point,Blocks.AIR.defaultBlockState(),3);
            var job=fixture.state.repairs().stream().filter(j->j.facility().equals(fixture.workshop.id())).findFirst().orElseThrow();
            actor.player.setPos(Vec3.atBottomCenterOf(point.offset(2,0,0)));
            var prepare=CityReconstruction.class.getDeclaredMethod("sponsorTarget",ServerLevel.class,CityLifeState.class,
                    CityLifeState.RepairJob.class,long.class);prepare.setAccessible(true);
            var target=prepare.invoke(null,level,fixture.state,job,cycle+1);
            helper.assertTrue(target!=null,"Actual loaded original-block repair is eligible");
            var sponsor=CityReconstruction.class.getDeclaredMethod("sponsor",net.minecraft.server.level.ServerPlayer.class,
                    CityLifeState.class,target.getClass(),long.class);sponsor.setAccessible(true);
            long wallet=PlayerGuildFunds.balance(actor.player),treasury=fixture.state.publicBalance(0),
                    cityGold=fixture.state.totalGold(),provider=fixture.state.business(fixture.workshop.id()).cash();
            var occupied=EntityType.HUSK.create(level);occupied.setNoAi(true);occupied.setNoGravity(true);
            occupied.setPos(Vec3.atBottomCenterOf(point));level.addFreshEntity(occupied);
            helper.assertTrue(!(boolean)sponsor.invoke(null,actor.player,fixture.state,target,cycle+1)&&
                    PlayerGuildFunds.balance(actor.player)==wallet&&level.getBlockState(point).isAir()&&job.restored()==0,
                    "Occupied repair fails and refunds the exact native payment");
            occupied.discard();
            helper.assertTrue((boolean)sponsor.invoke(null,actor.player,fixture.state,target,cycle+1)&&
                    level.getBlockState(point).is(Blocks.BRICKS)&&job.restored()==1&&job.complete()&&
                    PlayerGuildFunds.balance(actor.player)==wallet-1&&fixture.state.publicBalance(0)==treasury&&
                    fixture.state.totalGold()==cityGold+1&&fixture.state.business(fixture.workshop.id()).cash()==provider+1,
                    "One real sponsored block restoration transfers exact native gold and preserves public treasury");
            helper.assertTrue(!(boolean)sponsor.invoke(null,actor.player,fixture.state,target,cycle+1)&&
                    PlayerGuildFunds.balance(actor.player)==wallet-1,"Stale repair cannot spend or restore twice");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void sponsoredCivilianTreatmentPaysActualClinicAndPreservesEvacuation(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var actor=TestHunters.awakened(helper)){
            actor.state().golds=100;
            var level=fixture.level;long cycle=CityLifeService.cycle(level.getServer());
            var person=fixture.state.civilians().iterator().next();
            var hospital=fixture.hospital;
            // Explicit disposable patient/incident setup, no fabricated player rescue credit.
            setCityField(person,"location",hospital.id());
            setCityField(person,"routine",CityLifeState.Routine.SHELTERED);
            setCityField(person,"health",8);
            setCityField(person,"recoveryUntil",cycle);
            UUID id=UUID.randomUUID();
            BlockPos pos=new BlockPos(hospital.footprint().minX()+6,hospital.groundY()+1,hospital.footprint().minZ()+6);
            var incident=fixture.state.reportIncident(id,CityLifeState.IncidentKind.FIRE,0,0,"disposable-care-fixture",
                    new CityLifeState.Position(pos.getX(),pos.getY(),pos.getZ()),cycle);
            setCityField(incident,"hospital",hospital.id());setCityField(incident,"status",CityLifeState.IncidentStatus.RESPONDING);
            var affected=CityLifeState.Incident.class.getDeclaredField("affected");affected.setAccessible(true);
            @SuppressWarnings("unchecked") var set=(java.util.Set<UUID>)affected.get(incident);set.add(person.id());
            for(int x=0;x<=4;x++)for(int y=0;y<=2;y++)level.setBlock(pos.offset(x,y,0),Blocks.AIR.defaultBlockState(),3);
            var patient=EntityType.VILLAGER.create(level);
            patient.setUUID(person.id());patient.setNoAi(true);patient.setNoGravity(true);
            patient.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            patient.setPos(Vec3.atBottomCenterOf(pos));patient.setHealth(8);
            helper.assertTrue(level.addFreshEntity(patient),"Original loaded civilian body joins");
            actor.player.setPos(Vec3.atBottomCenterOf(pos.offset(3,0,0)));
            var prepare=CityLifeService.class.getDeclaredMethod("aidTarget",net.minecraft.server.level.ServerPlayer.class,
                    CityLifeState.class,CityLifeState.Incident.class,long.class);prepare.setAccessible(true);
            var target=prepare.invoke(null,actor.player,fixture.state,incident,cycle);
            helper.assertTrue(target!=null,"Actual arrived injured patient within line of sight is eligible");
            var sponsor=CityLifeService.class.getDeclaredMethod("sponsorCivilianCare",net.minecraft.server.level.ServerPlayer.class,
                    CityLifeState.class,target.getClass(),long.class);sponsor.setAccessible(true);
            long wallet=PlayerGuildFunds.balance(actor.player),treasury=fixture.state.publicBalance(0),cash=fixture.state.business(hospital.id()).cash(),
                    oldGold=person.gold(),cityGold=fixture.state.totalGold();
            helper.assertTrue((boolean)sponsor.invoke(null,actor.player,fixture.state,target,cycle)&&
                    patient.getHealth()==12&&person.health()==12&&person.routine()==CityLifeState.Routine.SHELTERED&&
                    PlayerGuildFunds.balance(actor.player)==wallet-8&&fixture.state.business(hospital.id()).cash()==cash+8&&
                    fixture.state.publicBalance(0)==treasury&&person.gold()==oldGold&&fixture.state.totalGold()==cityGold+8,
                    "Real civilian care increases actual health and transfers only the sponsor's native gold");
            helper.assertTrue(!(boolean)sponsor.invoke(null,actor.player,fixture.state,target,cycle)&&
                    PlayerGuildFunds.balance(actor.player)==wallet-8&&patient.getHealth()==12,
                    "Existing native recovery deadline prevents repeated paid care");
            patient.discard();
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=180)
    public static void rescueUsesExactNativeCivilianJourneyAndSafeArrival(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var actor=TestHunters.awakened(helper)){
            var level=fixture.level;var server=level.getServer();long cycle=CityLifeService.cycle(server);
            actor.state().golds=100;
            var person=fixture.state.civilians().stream().filter(c->c.home().equals(fixture.apartment.id())).findFirst().orElseThrow();
            setCityField(person,"location",fixture.apartment.id());
            setCityField(person,"routine",CityLifeState.Routine.EVACUATING);
            setCityField(person,"health",8);
            setCityField(person,"nextTravelTick",0L);
            var start=fixture.apartment.entrance();var finish=fixture.hospital.entrance();
            UUID incidentId=UUID.randomUUID();
            // A disposable chronology tracks the exact native ticket, not an invented completion.
            UUID region=com.huntersandgates.history.CivicChronicleSource.countryRegion(7L,0);
            var history=WorldChronicle.existingWorld(7L,cycle,WorldChronicle.Era.ESTABLISHED,List.of(region));
            var root=CityChronicleSource.rootId(incidentId,CityChronicleSource.IncidentType.GATE_BREAK);
            var type=StoryObjectives.Type.CIVILIAN_RESCUE;
            UUID player=actor.player.getUUID();
            var incident=fixture.state.reportIncident(incidentId,CityLifeState.IncidentKind.GATE_BREAK,0,0,"disposable-rescue-fixture",
                    new CityLifeState.Position(start.getX(),start.getY(),start.getZ()),cycle);
            setCityField(incident,"status",CityLifeState.IncidentStatus.EVACUATING);
            setCityField(incident,"hospital",fixture.hospital.id());
            setCityField(incident,"shelter",fixture.hotel.id());
            helper.assertTrue(CityChronicleSource.incident(history,incidentId,region,CityChronicleSource.IncidentType.GATE_BREAK,
                    CityChronicleSource.Stage.EVACUATING,false,cycle).changed()&&
                    StoryObjectives.accept(history,player,root,type,cycle)==WorldChronicle.Result.ADDED,
                    "Explicit player acceptance of the fixture incident before actual native booking");
            var affected=CityLifeState.Incident.class.getDeclaredField("affected");affected.setAccessible(true);
            @SuppressWarnings("unchecked") var ids=(java.util.Set<UUID>)affected.get(incident);ids.add(person.id());
            var transport=SocietyServices.state(server).transport();
            transport.register(new TransportState.Route("fixture/evacuation_walk",fixture.apartment.id(),fixture.hospital.id(),
                    TransportState.Mode.WALK,0,160,0,1,1,TransportState.ServiceStatus.READY,"explicit_native_rescue_fixture",List.of()));
            for(var pos:List.of(start,finish))for(int x=0;x<=4;x++)for(int y=0;y<=2;y++)
                level.setBlock(pos.offset(x,y,0),Blocks.AIR.defaultBlockState(),3);
            var body=EntityType.VILLAGER.create(level);body.setUUID(person.id());body.setNoAi(true);body.setNoGravity(true);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            body.setPos(Vec3.atBottomCenterOf(start));body.setHealth(8);
            helper.assertTrue(level.addFreshEntity(body),"The actual original civilian body is present at the source");
            actor.player.setPos(Vec3.atBottomCenterOf(start.offset(3,0,0)));
            var prepare=CityLifeService.class.getDeclaredMethod("rescueTarget",net.minecraft.server.level.ServerPlayer.class,
                    CityLifeState.class,CityLifeState.Incident.class);prepare.setAccessible(true);
            var target=prepare.invoke(null,actor.player,fixture.state,incident);
            helper.assertTrue(target!=null,"Nearby affected living civilian is eligible for real dispatch");
            var dispatch=CityLifeService.class.getDeclaredMethod("dispatchRescue",net.minecraft.server.level.ServerPlayer.class,
                    CityLifeState.class,target.getClass());dispatch.setAccessible(true);
            long wallet=PlayerGuildFunds.balance(actor.player),civilianGold=person.gold();
            var trip=(TransportState.Trip)dispatch.invoke(null,actor.player,fixture.state,target);
            helper.assertTrue(trip!=null&&trip.actor().id().equals(person.id())&&trip.id().equals(person.trip())&&
                    trip.purpose()==TransportState.Purpose.EMERGENCY&&trip.destination().equals(fixture.hospital.id())&&
                    PlayerGuildFunds.balance(actor.player)==wallet&&person.gold()==civilianGold&&trip.paid()==0,
                    "Dispatch books the exact civilian through the ordinary free emergency route, not a second ticket");
            helper.assertTrue(prepare.invoke(null,actor.player,fixture.state,incident)==null,"A booked civilian cannot be dispatched again");
            var claim=new com.huntersandgates.history.StoryObjectives.RescueTicket(person.id(),trip.id(),
                    com.huntersandgates.history.StoryObjectives.rescueDestination(trip.destination()));
            var confirm=CityLifeService.class.getDeclaredMethod("rescueArrival",net.minecraft.server.level.ServerPlayer.class,
                    CityLifeState.class,CityLifeState.Incident.class,com.huntersandgates.history.StoryObjectives.RescueTicket.class);
            confirm.setAccessible(true);
            helper.assertTrue(StoryObjectives.rescueDispatched(history,player,root,claim,cycle)==WorldChronicle.Result.ADDED&&
                    StoryObjectives.status(history,player,root,type)==StoryObjectives.Status.DISPATCHED,
                    "Real booked ticket is recorded privately as dispatched, never completed");
            var dispatchSave=load(fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            ((ChronicleCarrier)(Object)dispatchSave).hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
            var dispatchReload=load(dispatchSave.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            var dispatchHistory=((ChronicleCarrier)(Object)dispatchReload).hg$getChronicleSnapshot().chronicle();
            var dispatchServices=((SocietyServicesCarrier)(Object)dispatchReload).hg$getServices();
            helper.assertTrue(dispatchServices!=null&&dispatchServices.cityLife().civilian(person.id()).trip().equals(trip.id())&&
                    dispatchServices.transport().trips().stream().anyMatch(t->t.id().equals(trip.id()))&&
                    StoryObjectives.rescueTicket(dispatchHistory,player,root).orElseThrow().equals(claim),
                    "Actual transformed native save retains the matching city, transport and private dispatch receipt together");
            helper.assertTrue(!(boolean)confirm.invoke(null,actor.player,fixture.state,incident,claim)&&
                    !com.huntersandgates.transport.service.TransportService.completeWalk(server,trip.actor(),trip.id()),
                    "A reservation and an actor at the wrong physical stop cannot complete evacuation");
            // Explicit fixture relocation exercises the existing real arrival predicate; this is not proof of walked routing.
            body.setPos(Vec3.atBottomCenterOf(finish));
            actor.player.setPos(Vec3.atBottomCenterOf(finish.offset(3,0,0)));
            helper.assertTrue(com.huntersandgates.transport.service.TransportService.completeWalk(server,trip.actor(),trip.id()),
                    "Native arrival predicate accepts the original living civilian at the exact destination");
            var update=CityLifeService.class.getDeclaredMethod("updateTrip",net.minecraft.server.MinecraftServer.class,
                    CityLifeState.class,CityLifeState.Civilian.class);update.setAccessible(true);
            update.invoke(null,server,fixture.state,person);
            helper.assertTrue(person.trip()==null&&person.location().equals(fixture.hospital.id())&&
                    person.routine()==CityLifeState.Routine.SHELTERED,"Native civilian owner records actual arrival");
            helper.assertTrue((boolean)confirm.invoke(null,actor.player,fixture.state,incident,claim),
                    "Player beside the original living body can confirm its retained arrived ticket");
            var incorrect=new com.huntersandgates.history.StoryObjectives.RescueTicket(person.id(),UUID.randomUUID(),claim.destination());
            helper.assertTrue(!(boolean)confirm.invoke(null,actor.player,fixture.state,incident,incorrect),"Unrelated journey never qualifies");
            helper.assertTrue(StoryObjectives.rescueArrived(history,player,root,claim,cycle)==WorldChronicle.Result.ADDED&&
                    StoryObjectives.rescueArrived(history,player,root,claim,cycle)==WorldChronicle.Result.CONFLICT,
                    "After the native arrival predicate passes, exactly one private completion is recorded");
            var completedSave=load(fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            ((ChronicleCarrier)(Object)completedSave).hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
            var completedReload=load(completedSave.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            var completedHistory=((ChronicleCarrier)(Object)completedReload).hg$getChronicleSnapshot().chronicle();
            var completedServices=((SocietyServicesCarrier)(Object)completedReload).hg$getServices();
            var recoveredPerson=completedServices.cityLife().civilian(person.id());
            helper.assertTrue(recoveredPerson.trip()==null&&recoveredPerson.location().equals(fixture.hospital.id())&&
                    recoveredPerson.routine()==CityLifeState.Routine.SHELTERED&&
                    StoryObjectives.status(completedHistory,player,root,type)==StoryObjectives.Status.COMPLETED&&
                    completedHistory.publicPage(0,128).stream().noneMatch(e->e.kind().name().startsWith("STORY_")),
                    "Native shelter outcome and private completion survive one combined save without public identity leakage");
            actor.player.setPos(Vec3.atBottomCenterOf(start));
            helper.assertTrue(!(boolean)confirm.invoke(null,actor.player,fixture.state,incident,claim),"Remote confirmation never qualifies");
            body.discard();
        }helper.succeed();
    }

    private static void setCityField(Object target,String name,Object value)throws Exception{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);
    }

    static final class Fixture implements AutoCloseable{
        final ServerLevel level;final HunterSocietySavedData data;final SocietyServicesCarrier carrier;final SocietyServicesState previous;final Tag quarantine;
        final CityLifeState state;final Map<ServerLevel,InfrastructureSavedData> active;final InfrastructureSavedData oldInfrastructure;
        final List<net.minecraft.server.level.ServerPlayer> registered=new ArrayList<>();
        InfrastructurePlan.Facility home,training,workshop,hotel,shop,hospital,apartment,police,school;
        Fixture(GameTestHelper helper,boolean facilities)throws Exception{this(helper,facilities,new FacilityKind[0]);}
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper,boolean facilities,FacilityKind...additional)throws Exception{
            level=helper.getLevel();data=HunterSocietySavedData.get(level);carrier=(SocietyServicesCarrier)(Object)data;
            previous=carrier.hg$getServices();quarantine=carrier.hg$getQuarantinedServices();carrier.hg$setServices(new SocietyServicesState());carrier.hg$setQuarantinedServices(null);
            state=SocietyServices.state(level.getServer()).cityLife();
            var field=InfrastructureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);active=(Map<ServerLevel,InfrastructureSavedData>)field.get(null);oldInfrastructure=active.remove(level);
            if(!facilities)return;
            int x=100_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1_000)*512;
            int z=100_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1_000)*512;
            home=facility(FacilityKind.PENTHOUSE,x,z);training=facility(FacilityKind.TRAINING_CENTER,x+64,z);
            workshop=facility(FacilityKind.WORKSHOP,x+144,z);hotel=facility(FacilityKind.HOTEL,x+208,z);
            shop=facility(FacilityKind.SHOP,x+256,z);hospital=facility(FacilityKind.HOSPITAL,x+304,z);
            apartment=facility(FacilityKind.APARTMENT,x+368,z);police=facility(FacilityKind.POLICE,x+416,z);school=facility(FacilityKind.SCHOOL,x+464,z);
            List<InfrastructurePlan.Facility> all=new ArrayList<>(List.of(home,training,workshop,hotel,shop,hospital,apartment,police,school));
            for(int index=0;index<additional.length;index++)all.add(facility(additional[index],x+544+index*128,z));
            var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
            var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),all,List.of(),List.of());
            var checkpoint=InfrastructureSavedData.create(plan);state.bind(plan.fingerprint());
            for(var facility:plan.facilities()){
                for(int cx=Math.floorDiv(facility.footprint().minX(),16);cx<=Math.floorDiv(facility.footprint().maxX(),16);cx++)
                    for(int cz=Math.floorDiv(facility.footprint().minZ(),16);cz<=Math.floorDiv(facility.footprint().maxZ(),16);cz++){
                        level.getChunk(cx,cz);checkpoint.markComplete(cx,cz);
                    }
                state.registerFacility(facility.id(),facility.kind().name(),0,0,facility.address());
                BlockPos entry=facility.entrance();level.setBlock(entry.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);level.setBlock(entry,Blocks.AIR.defaultBlockState(),3);level.setBlock(entry.above(),Blocks.AIR.defaultBlockState(),3);
            }
            active.put(level,checkpoint);
        }
        private InfrastructurePlan.Facility facility(FacilityKind kind,int x,int z){var footprint=new InfrastructurePlan.Footprint(x,z,x+kind.width()-1,z+kind.depth()-1);
            return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",new SiteKey(0,0),kind,footprint,80,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,footprint,80));}
        void buildArena(){var arena=training.rooms().stream().filter(r->r.kind().equals("combat_arena")).findFirst().orElseThrow();
            for(int x=arena.minX();x<=arena.maxX();x++)for(int z=arena.minZ();z<=arena.maxZ();z++){
                level.setBlock(new BlockPos(x,arena.minY()-1,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                for(int y=arena.minY();y<=arena.maxY();y++)level.setBlock(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState(),3);
            }}
        void buildResidence(){for(var room:apartment.rooms())if(room.kind().equals("residence"))
            for(int x=room.minX();x<=room.maxX();x++)for(int z=room.minZ();z<=room.maxZ();z++){
                level.setBlock(new BlockPos(x,room.minY()-1,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                for(int y=room.minY();y<=room.maxY();y++)level.setBlock(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState(),3);
            }}
        @SuppressWarnings("unchecked") void registerPlayer(net.minecraft.server.level.ServerPlayer player)throws Exception{
            var field=net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");field.setAccessible(true);
            ((Map<UUID,net.minecraft.server.level.ServerPlayer>)field.get(level.getServer().getPlayerList())).put(player.getUUID(),player);registered.add(player);
        }
        @Override public void close(){for(var citizen:state.civilians()){var view=level.getEntity(citizen.id());if(view!=null)view.discard();}
            CityLifeService.stopped(level.getServer());active.remove(level);if(oldInfrastructure!=null)active.put(level,oldInfrastructure);
            try{var field=net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");field.setAccessible(true);@SuppressWarnings("unchecked") var players=(Map<UUID,net.minecraft.server.level.ServerPlayer>)field.get(level.getServer().getPlayerList());registered.forEach(p->players.remove(p.getUUID(),p));}catch(ReflectiveOperationException error){throw new AssertionError(error);}
            carrier.hg$setServices(previous);carrier.hg$setQuarantinedServices(quarantine);data.setDirty();}
    }
}
