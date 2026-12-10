package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityFreightService;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityPropertyAccess;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityReconstruction;
import com.huntersandgates.citylife.TrainingService;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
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

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void laboratoryCannotRecordOrdinaryCastWhenActualNativePaymentFails(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var actor=TestHunters.awakened(helper)){
            fixture.buildArena();actor.state().golds=1_000;actor.player.setPos(Vec3.atCenterOf(fixture.training.entrance()));fixture.level.addNewPlayer(actor.player);
            com.huntersandgates.power.PowerProfiles.assignForTest(actor.player,com.huntersandgates.power.PowerFamily.SANS);
            net.solocraft.util.CooldownManager.set(actor.player,"mana_refresh",12000);
            actor.state().MP=net.solocraft.api.HunterMana.maximum(actor.player);
            String id="bone_barrage";
            var sources=new ArrayList<com.huntersandgates.entity.PowerConstructEntity>();
            try{
                helper.assertTrue(TrainingService.start(actor.player,fixture.training.id(),CityLifeState.Equipment.LABORATORY,CityLifeState.Grade.E).ok(),"The ordinary native cast opens a real contained laboratory session");
                fixture.registerPlayer(actor.player);TrainingService.tick(fixture.level.getServer(),fixture.state);
                helper.assertTrue(TrainingService.active(actor.player)&&net.solocraft.api.HunterMana.current(actor.player)>0
                        &&!net.solocraft.api.AbilityCooldowns.isOnCooldown(actor.player,"huntersgates",id),"The original laboratory actor begins with native mana and no ability cooldown: mana="
                        +net.solocraft.api.HunterMana.current(actor.player)+", cooldownTicks="+net.solocraft.api.AbilityCooldowns.remainingTicks(actor.player,"huntersgates",id));
                int nativeCost=net.solocraft.api.HunterMana.cost(actor.player,com.huntersandgates.power.PowerAbilities.byId(id).cost());
                helper.assertTrue(nativeCost>0,"The ordinary ability has a positive original native payment: cost="+nativeCost);
                java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> listener=event->{
                    if(event.getEntity() instanceof com.huntersandgates.entity.PowerConstructEntity source
                            &&source.ownedBy(actor.player)&&id.equals(source.abilityId())){
                        sources.add(source);
                        if(sources.size()==1){
                            int remaining=(int)net.solocraft.api.HunterMana.current(actor.player);
                            helper.assertTrue(remaining>0&&net.solocraft.api.HunterMana.spend(actor.player,remaining),
                                    "The actual construct join spends the real native reserve before the original ability payment: requested="+remaining
                                    +", mana="+net.solocraft.api.HunterMana.current(actor.player)+", cooldownTicks="+net.solocraft.api.AbilityCooldowns.remainingTicks(actor.player,"huntersgates",id));
                        }
                    }
                };
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class,listener);
                try{
                    net.solocraft.api.skill.HunterAbilityRegistry.cast(actor.player,com.huntersandgates.power.PowerAbilities.byId(id).name());
                }finally{net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listener);}
                helper.assertTrue(!sources.isEmpty(),"The actual ordinary native cast reaches original construct admission");
                double observedMana=net.solocraft.api.HunterMana.current(actor.player);
                int observedCooldown=net.solocraft.api.AbilityCooldowns.remainingTicks(actor.player,"huntersgates",id);
                // The pinned ordinary registry preserves its cooldown even when
                // its post-admission spend fails; laboratory credit still requires payment.
                helper.assertTrue(observedMana==0&&observedCooldown>0,
                        "Failed original native payment retains the external spend and original ordinary cooldown: mana="+observedMana
                        +", cooldownTicks="+observedCooldown+", nativeCost="+nativeCost);
                // Ordinary effects can be admitted before payment. Their existing
                // laboratory cleanup remains separate from the paid report gate.
                helper.assertTrue(TrainingService.stop(actor.player,true,"Ordinary native payment failure observed").ok(),"The original laboratory session stops through its production cleanup");
                var report=fixture.state.reports().stream().filter(r->r.actor().equals(actor.player.getUUID())&&r.scenario()==CityLifeState.Equipment.LABORATORY).findFirst().orElseThrow();
                helper.assertTrue(!report.reason().contains(id),"An ordinary ability whose actual native payment failed cannot enter the laboratory report");
                helper.assertTrue(sources.stream().allMatch(net.minecraft.world.entity.Entity::isRemoved),"Stopping the laboratory removes every original attempted construct");
            }finally{
                try{if(TrainingService.active(actor.player))TrainingService.stop(actor.player,false,"Ordinary native payment fixture cleanup");}
                finally{sources.forEach(net.minecraft.world.entity.Entity::discard);}
            }
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void laboratoryRecordsFundedSansOnlyAfterActualNativePayment(GameTestHelper helper)throws Exception{
        fundedLaboratoryExperiment(helper,false);helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void laboratoryCannotRecordARealPostAdmissionNativePaymentFailure(GameTestHelper helper)throws Exception{
        fundedLaboratoryExperiment(helper,true);helper.succeed();
    }

    /** Qualification is initial component setup; payment is the genuine transformed SLR cast. */
    private static void fundedLaboratoryExperiment(GameTestHelper helper,boolean drain)throws Exception{
        try(var fixture=new Fixture(helper,true);var actor=FormationGameTests.prepare(helper,com.huntersandgates.policy.PowerMastery.MASTER)){
            fixture.buildArena();actor.state().Level=100;actor.state().prevLevel=100;
            com.huntersandgates.power.PowerProfiles.ensureAwakening(actor.player);
            actor.state().golds=1_000;actor.player.setPos(Vec3.atCenterOf(fixture.training.entrance()));
            net.solocraft.util.CooldownManager.set(actor.player,"mana_refresh",12000);
            actor.state().MP=net.solocraft.api.HunterMana.maximum(actor.player);
            helper.assertTrue(TrainingService.start(actor.player,fixture.training.id(),CityLifeState.Equipment.LABORATORY,CityLifeState.Grade.E).ok(),"A qualified Sans opens a real native laboratory session");
            fixture.registerPlayer(actor.player);TrainingService.tick(fixture.level.getServer(),fixture.state);
            String id="sans_battle_trance";double before=net.solocraft.api.HunterMana.current(actor.player);int[] joined={0};
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> listener=event->{
                if(event.getEntity() instanceof com.huntersandgates.families.sans.SansStanceController stance&&stance.ownedBy(actor.player)){
                    joined[0]++;
                    if(drain)helper.assertTrue(net.solocraft.api.HunterMana.spend(actor.player,(int)net.solocraft.api.HunterMana.current(actor.player)),"The join callback spends the real remaining native reserve");
                }
            };
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class,listener);
            try{
                net.solocraft.api.skill.HunterAbilityRegistry.cast(actor.player,com.huntersandgates.power.PowerAbilities.byId(id).name());
            }finally{net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listener);}
            var sources=fixture.level.getEntitiesOfClass(com.huntersandgates.families.sans.SansStanceController.class,fixture.training.usableBounds().inflate(16),e->e.ownedBy(actor.player));
            boolean cooldown=net.solocraft.api.AbilityCooldowns.isOnCooldown(actor.player,"huntersgates",id);
            helper.assertTrue(joined[0]==1,"The actual native cast attempts exactly one counted stance admission");
            if(drain)helper.assertTrue(net.solocraft.api.HunterMana.current(actor.player)==0&&sources.isEmpty()&&!cooldown,"Failed native payment keeps the external spend and leaves no stance or cast cooldown");
            else helper.assertTrue(sources.size()==1&&cooldown&&Math.abs(net.solocraft.api.HunterMana.current(actor.player)-(before-Math.ceil(net.solocraft.api.HunterMana.maximum(actor.player)*.1)))<.001,"One funded stance pays its exact native ten-percent price before cooldown and laboratory evidence");
            TrainingService.stop(actor.player,true,"Funded laboratory integration complete");
            var report=fixture.state.reports().stream().filter(r->r.actor().equals(actor.player.getUUID())&&r.scenario()==CityLifeState.Equipment.LABORATORY).findFirst().orElseThrow();
            helper.assertTrue(report.reason().contains(id)!=drain&&sources.stream().allMatch(net.minecraft.world.entity.Entity::isRemoved),"Only an actually paid ability enters this actor's report; session cleanup removes its source");
        }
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
            var field=ModernWorldServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            @SuppressWarnings("unchecked") var active=(Map<ServerLevel,Boolean>)field.get(null);
            Boolean previous=active.put(fixture.level,true);
            try{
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
            }finally{if(previous==null)active.remove(fixture.level);else active.put(fixture.level,previous);}
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void municipalPowerFeedCapacityControlsRealRetailAndRecovers(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true,true,FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT);
                var customer=TestHunters.unawakened(helper)){
            var level=fixture.level;var server=level.getServer();var plan=InfrastructureServer.planFor(level).orElseThrow();
            var source=plan.powerFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            var shop=fixture.shop.id();var supermarket=plan.powerFacilities().stream().filter(f->f.kind()==FacilityKind.SUPERMARKET).findFirst().orElseThrow();
            for(var f:plan.powerFacilities())for(var cell:com.huntersandgates.city.infrastructure.MunicipalPowerFixtures.cells(f))
                level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),3);
            customer.state().golds=1_000;customer.player.setPos(Vec3.atCenterOf(fixture.shop.entrance()));
            long wallet=PlayerGuildFunds.balance(customer.player);
            int bread=fixture.state.business(shop).stock().get(CityLifeState.Good.BREAD);
            helper.assertTrue(!com.huntersandgates.citylife.MunicipalPowerService.reading(server,shop).available()
                    &&!CityLifeService.buyGoods(customer.player,shop,"bread",1).ok()
                    &&PlayerGuildFunds.balance(customer.player)==wallet,"Commissioned metadata alone does not produce electricity or settle purchases");
            for(var f:plan.powerFacilities())for(var cell:com.huntersandgates.city.infrastructure.MunicipalPowerFixtures.cells(f)){
                var point=cell.position();var expected=com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(f,point.getX(),point.getY(),point.getZ());
                helper.assertTrue(expected!=null&&expected.is(cell.block()),"The exact saved template authors the real feeder or meter cell");
                level.setBlock(point,expected,3);
            }
            var full=com.huntersandgates.citylife.MunicipalPowerService.reading(server,shop);
            helper.assertTrue(full.available()&&full.capacity()==6&&full.allocated()==5,"Three intact feeds cover the finite demand of the three commissioned connections");
            var damaged=com.huntersandgates.city.infrastructure.MunicipalPowerFixtures.cells(source).stream()
                    .filter(c->c.block()==Blocks.REDSTONE_BLOCK&&c.bit()<2).map(c->c.position()).toList();
            // The original native explosion test remains separate. This deterministic
            // fixture records exact original cells then removes the real blocks.
            CityReconstruction.observe(level,damaged);
            for(var point:damaged)level.setBlock(point,Blocks.AIR.defaultBlockState(),3);
            var shortage=com.huntersandgates.citylife.MunicipalPowerService.reading(server,shop);
            helper.assertTrue(!shortage.available()&&shortage.capacity()==2&&shortage.allocated()==2
                    &&com.huntersandgates.citylife.MunicipalPowerService.reading(server,supermarket.id()).available(),
                    "Partial physical failure supplies priority demand without oversubscribing the remaining feed");
            helper.assertTrue(CityLifeService.shopOffers(server,shop).isEmpty()
                    &&!CityLifeService.buyGoods(customer.player,shop,"bread",1).ok()
                    &&PlayerGuildFunds.balance(customer.player)==wallet
                    &&fixture.state.business(shop).stock().get(CityLifeState.Good.BREAD)==bread,"A real utility shortage blocks ordinary retail without financial settlement");
            var restored=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            helper.assertTrue(restored.hg$getServices().cityLife().municipalPowerObservation(source.id())==4,
                    "The existing Society save retains the partial physical observation");
            long cycle=CityLifeService.cycle(server),cityGold=fixture.state.totalGold(),treasury=fixture.state.publicBalance(0);
            CityReconstruction.advance(level,fixture.state,cycle+1,8);
            var recovered=com.huntersandgates.citylife.MunicipalPowerService.reading(server,shop);
            helper.assertTrue(damaged.stream().allMatch(p->level.getBlockState(p).is(Blocks.REDSTONE_BLOCK))
                    &&recovered.available()&&recovered.capacity()==6
                    &&fixture.state.publicBalance(0)==treasury-2&&fixture.state.totalGold()==cityGold,
                    "The existing funded original-block repairs restore the feed and conserve city money");
            helper.assertTrue(CityLifeService.buyGoods(customer.player,shop,"bread",1).ok()
                    &&PlayerGuildFunds.balance(customer.player)==wallet-4
                    &&fixture.state.business(shop).stock().get(CityLifeState.Good.BREAD)==bread-1,"Ordinary native retail resumes with its original stock and wallet");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void intactCopperAgingAndWaxingPreserveRealPowerButNotDamagedConnections(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true,true,FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT);
                var customer=TestHunters.unawakened(helper)){
            var level=fixture.level;var server=level.getServer();var plan=InfrastructureServer.planFor(level).orElseThrow();
            var source=plan.powerFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            var shop=fixture.shop.id();
            for(var f:plan.powerFacilities())for(var cell:com.huntersandgates.city.infrastructure.MunicipalPowerFixtures.cells(f))
                level.setBlock(cell.position(),cell.block().defaultBlockState(),3);
            var feeds=com.huntersandgates.city.infrastructure.MunicipalPowerFixtures.cells(source).stream()
                    .filter(c->c.block()==Blocks.COPPER_BLOCK).toList();
            var meters=com.huntersandgates.city.infrastructure.MunicipalPowerFixtures.cells(fixture.shop).stream()
                    .filter(c->c.block()==Blocks.COPPER_BLOCK).toList();
            for(var copper:List.of(Blocks.COPPER_BLOCK,Blocks.EXPOSED_COPPER,Blocks.WEATHERED_COPPER,Blocks.OXIDIZED_COPPER,
                    Blocks.WAXED_COPPER_BLOCK,Blocks.WAXED_EXPOSED_COPPER,Blocks.WAXED_WEATHERED_COPPER,Blocks.WAXED_OXIDIZED_COPPER)){
                feeds.forEach(c->level.setBlock(c.position(),copper.defaultBlockState(),3));
                meters.forEach(c->level.setBlock(c.position(),copper.defaultBlockState(),3));
                var reading=com.huntersandgates.citylife.MunicipalPowerService.reading(server,shop);
                helper.assertTrue(reading.available()&&reading.capacity()==6&&reading.allocated()==5,
                        "Intact native full copper, regardless of surface, keeps its original finite power allocation");
                helper.assertTrue(com.huntersandgates.city.infrastructure.DevelopmentBlueprint.matchesInstalled(copper.defaultBlockState(),Blocks.COPPER_BLOCK.defaultBlockState())
                        &&com.huntersandgates.city.infrastructure.DevelopmentBlueprint.matches(copper.defaultBlockState(),Blocks.COPPER_BLOCK.defaultBlockState())==(copper==Blocks.COPPER_BLOCK),
                        "Installed inspection recognizes copper aging without widening immediate write identity");
            }
            customer.state().golds=1_000;customer.player.setPos(Vec3.atCenterOf(fixture.shop.entrance()));
            long wallet=PlayerGuildFunds.balance(customer.player);
            for(var foreign:List.of(Blocks.CUT_COPPER,Blocks.COPPER_GRATE,Blocks.AIR)){
                level.setBlock(meters.getFirst().position(),foreign.defaultBlockState(),3);
                helper.assertTrue(!com.huntersandgates.citylife.MunicipalPowerService.reading(server,shop).available()
                        &&!CityLifeService.buyGoods(customer.player,shop,"bread",1).ok()
                        &&PlayerGuildFunds.balance(customer.player)==wallet,
                        "Non-full or missing copper cannot supply the original meter or settle a sale");
            }
            level.setBlock(meters.getFirst().position(),Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState(),3);
            level.setBlock(feeds.getFirst().position(),Blocks.AIR.defaultBlockState(),3);
            var shortage=com.huntersandgates.citylife.MunicipalPowerService.reading(server,shop);
            helper.assertTrue(!shortage.available()&&shortage.capacity()==4,
                    "A genuinely removed full copper feed loses its original two units");
            level.setBlock(feeds.getFirst().position(),Blocks.WEATHERED_COPPER.defaultBlockState(),3);
            helper.assertTrue(com.huntersandgates.citylife.MunicipalPowerService.reading(server,shop).available()
                    &&CityLifeService.buyGoods(customer.player,shop,"bread",1).ok()
                    &&PlayerGuildFunds.balance(customer.player)==wallet-4,
                    "A real restored full copper feed resumes the original paid retail operation");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void municipalWaterCisternContentsAndValveRepairControlRealRetail(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true,InfrastructurePlan.UTILITY_TEMPLATE_POLICY,FacilityKind.GOVERNMENT,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT);
                var customer=TestHunters.unawakened(helper)){
            var level=fixture.level;var server=level.getServer();var plan=InfrastructureServer.planFor(level).orElseThrow();
            var source=plan.waterFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            String shop=fixture.shop.id();
            for(var f:plan.powerFacilities())for(var cell:com.huntersandgates.city.infrastructure.MunicipalPowerFixtures.cells(f)){
                var p=cell.position();level.setBlock(p,com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ()),3);
            }
            for(var f:plan.waterFacilities())for(var cell:com.huntersandgates.city.infrastructure.MunicipalWaterFixtures.cells(f)){
                var p=cell.position();var expected=com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ());
                helper.assertTrue(expected!=null&&expected.is(cell.block()),"The exact utility template authors the physical cistern or valve cell");
                level.setBlock(p,expected,3);
            }
            customer.state().golds=1_000;customer.player.setPos(Vec3.atCenterOf(fixture.shop.entrance()));
            long wallet=PlayerGuildFunds.balance(customer.player);
            int bread=fixture.state.business(shop).stock().get(CityLifeState.Good.BREAD);
            var full=com.huntersandgates.citylife.MunicipalWaterService.reading(server,shop);
            helper.assertTrue(full.available()&&full.capacity()==6&&full.allocated()==4,"Two full intact cisterns supply all four demand units");
            var cells=com.huntersandgates.city.infrastructure.MunicipalWaterFixtures.cells(source);
            var tank=cells.stream().filter(c->c.module()==0&&c.block()==Blocks.WATER_CAULDRON).findFirst().orElseThrow().position();
            var fullTank=level.getBlockState(tank);
            level.setBlock(tank,Blocks.CAULDRON.defaultBlockState(),3);
            var dry=com.huntersandgates.citylife.MunicipalWaterService.reading(server,shop);
            helper.assertTrue(!dry.available()&&dry.capacity()==3&&dry.allocated()==3
                    &&com.huntersandgates.citylife.MunicipalPowerService.reading(server,shop).available(),
                    "An actual dry cistern reduces water capacity without fabricating a power failure");
            helper.assertTrue(CityLifeService.shopOffers(server,shop).isEmpty()&&!CityLifeService.buyGoods(customer.player,shop,"bread",1).ok()
                    &&PlayerGuildFunds.balance(customer.player)==wallet&&fixture.state.business(shop).stock().get(CityLifeState.Good.BREAD)==bread,
                    "Water scarcity prevents ordinary retail settlement");
            var saved=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            helper.assertTrue(saved.hg$getServices().cityLife().municipalWaterObservation(source.id())==3,"Native Society save retains observed reduced water capacity");
            level.setBlock(tank,fullTank,3);
            helper.assertTrue(com.huntersandgates.citylife.MunicipalWaterService.reading(server,shop).available(),"An actual full cistern state restores allocation");
            var valve=cells.stream().filter(c->c.module()==0&&c.block()==Blocks.IRON_BLOCK).findFirst().orElseThrow().position();
            CityReconstruction.observe(level,List.of(valve));level.setBlock(valve,Blocks.AIR.defaultBlockState(),3);
            helper.assertTrue(!com.huntersandgates.citylife.MunicipalWaterService.reading(server,shop).available(),"Recorded physical valve damage removes the first cistern's contribution");
            long cycle=CityLifeService.cycle(server),treasury=fixture.state.publicBalance(0),total=fixture.state.totalGold();
            CityReconstruction.advance(level,fixture.state,cycle+1,8);
            helper.assertTrue(level.getBlockState(valve).is(Blocks.IRON_BLOCK)
                    &&com.huntersandgates.citylife.MunicipalWaterService.reading(server,shop).available()
                    &&fixture.state.publicBalance(0)==treasury-1&&fixture.state.totalGold()==total,
                    "Existing funded repair restores the exact valve and permits service again");
            helper.assertTrue(CityLifeService.buyGoods(customer.player,shop,"bread",1).ok()
                    &&PlayerGuildFunds.balance(customer.player)==wallet-4
                    &&fixture.state.business(shop).stock().get(CityLifeState.Good.BREAD)==bread-1,"Native wallet and stock settle the reopened purchase exactly once");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void utilityRepairConsumesNativeSupplyAndRequiresEngineerAttendance(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true,InfrastructurePlan.MATERIAL_REPAIR_TEMPLATE_POLICY,FacilityKind.GOVERNMENT);
                var sponsor=TestHunters.awakened(helper)){
            var level=fixture.level;var state=fixture.state;var server=level.getServer();
            var plan=InfrastructureServer.planFor(level).orElseThrow();
            var source=plan.powerFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            var locker=com.huntersandgates.citylife.MunicipalRepairSupply.locker(source);
            var storageBlock=com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(source,locker.getX(),locker.getY(),locker.getZ());
            helper.assertTrue(storageBlock!=null&&storageBlock.is(Blocks.BARREL),"The exact saved template provides a real public material barrel");
            level.setBlock(locker,storageBlock,3);
            var storage=(net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(locker);
            helper.assertTrue(storage!=null,"Native barrel inventory exists");
            storage.clearContent();
            var point=com.huntersandgates.city.infrastructure.MunicipalPowerFixtures.cells(source).stream()
                    .filter(c->c.block()==Blocks.REDSTONE_BLOCK).findFirst().orElseThrow().position();
            level.setBlock(point,Blocks.REDSTONE_BLOCK.defaultBlockState(),3);
            CityReconstruction.observe(level,List.of(point));
            level.setBlock(point,Blocks.AIR.defaultBlockState(),3);
            var repair=state.repairs().stream().filter(j->j.facility().equals(source.id())).findFirst().orElseThrow();
            long cycle=CityLifeService.cycle(server),treasury=state.publicBalance(0),total=state.totalGold();
            storage.setItem(0,new ItemStack(Items.REDSTONE,4));
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(!repair.complete()&&repair.repairWorker()==null&&storage.getItem(0).getCount()==4
                    &&state.publicBalance(0)==treasury&&level.getBlockState(point).isAir(),"Money and unrelated physical stock cannot repair the utility");
            storage.setItem(1,new ItemStack(Items.REDSTONE_BLOCK,2));
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(repair.repairWorker()==null&&!repair.complete()&&storage.getItem(1).getCount()==2,"Material alone cannot perform autonomous construction");
            var engineer=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.workplace().isEmpty()).findFirst().orElseThrow();
            helper.assertTrue(state.employ(engineer.id(),fixture.workshop.id()),"An existing household identity becomes a real workshop employee");
            setCityField(engineer,"location",fixture.workshop.id());setCityField(engineer,"routine",CityLifeState.Routine.WORKING);
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(engineer.id().equals(repair.repairWorker())&&!repair.complete()&&state.publicBalance(0)==treasury,
                    "Reservation of an eligible engineer does not charge the treasury or create an arrival");
            var saved=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            helper.assertTrue(saved.hg$getServices().cityLife().repairs().stream().anyMatch(j->j.id().equals(repair.id())&&engineer.id().equals(j.repairWorker())),
                    "The existing native Society save retains the single repair assignment");
            // Explicit component fixture for attendance; not evidence of a
            // physically completed commute or automatically delivered cargo.
            setCityField(engineer,"location",source.id());
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(!repair.complete()&&storage.getItem(1).getCount()==2,"Saved worksite location alone does not establish actual attendance");
            var standing=point.offset(0,0,-2);
            level.setBlock(standing.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
            for(int i=0;i<2;i++){level.setBlock(standing.offset(0,i,0),Blocks.AIR.defaultBlockState(),3);level.setBlock(standing.offset(0,i,1),Blocks.AIR.defaultBlockState(),3);}
            var body=EntityType.VILLAGER.create(level);body.setUUID(engineer.id());body.setNoAi(true);body.setNoGravity(true);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);body.setPos(Vec3.atBottomCenterOf(standing));
            helper.assertTrue(level.addFreshEntity(body),"The original native worker body is present at the site");
            long gold=engineer.gold();
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(repair.complete()&&repair.repairWorker()==null&&level.getBlockState(point).is(Blocks.REDSTONE_BLOCK)
                    &&storage.getItem(1).getCount()==1&&state.publicBalance(0)==treasury-1&&state.totalGold()==total
                    &&engineer.gold()==gold+CityLifeState.wage(CityLifeState.Job.ENGINEER),
                    "One actual repair consumes one native item, pays the existing provider and wage ledger, and releases the worker");
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(storage.getItem(1).getCount()==1&&state.publicBalance(0)==treasury-1,"Repeated processing cannot consume or pay again");
            body.discard();

            var tank=com.huntersandgates.city.infrastructure.MunicipalWaterFixtures.cells(source).stream()
                    .filter(c->c.block()==Blocks.WATER_CAULDRON).findFirst().orElseThrow().position();
            level.setBlock(tank,com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(source,tank.getX(),tank.getY(),tank.getZ()),3);
            CityReconstruction.observe(level,List.of(tank));level.setBlock(tank,Blocks.AIR.defaultBlockState(),3);
            var cistern=state.repairs().stream().filter(j->!j.complete()&&j.facility().equals(source.id())).findFirst().orElseThrow();
            sponsor.state().golds=100;sponsor.player.setPos(Vec3.atBottomCenterOf(tank.offset(2,0,0)));
            storage.setItem(2,new ItemStack(Items.CAULDRON,1));
            var prepare=CityReconstruction.class.getDeclaredMethod("sponsorTarget",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class,long.class);
            prepare.setAccessible(true);var quote=prepare.invoke(null,level,state,cistern,cycle+1);
            helper.assertTrue(quote!=null,"Existing sponsor path requires the actual cauldron item");
            var perform=CityReconstruction.class.getDeclaredMethod("sponsor",net.minecraft.server.level.ServerPlayer.class,CityLifeState.class,quote.getClass(),long.class);
            perform.setAccessible(true);
            var occupied=EntityType.HUSK.create(level);occupied.setNoAi(true);occupied.setNoGravity(true);
            occupied.setPos(Vec3.atBottomCenterOf(tank));level.addFreshEntity(occupied);
            long wallet=PlayerGuildFunds.balance(sponsor.player);
            try{
                helper.assertTrue(!(boolean)perform.invoke(null,sponsor.player,state,quote,cycle+1)
                        &&PlayerGuildFunds.balance(sponsor.player)==wallet&&storage.getItem(2).getCount()==1
                        &&level.getBlockState(tank).isAir()&&!cistern.complete(),
                        "A blocked sponsored repair returns the exact reserved item and payment");
            }finally{occupied.discard();}
            helper.assertTrue((boolean)perform.invoke(null,sponsor.player,state,quote,cycle+1)
                    &&PlayerGuildFunds.balance(sponsor.player)==wallet-1&&storage.getItem(2).isEmpty()
                    &&level.getBlockState(tank).is(Blocks.CAULDRON)&&cistern.complete(),
                    "A real cauldron item rebuilds the cistern empty; water must be refilled separately");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void municipalProcurementRequiresExactStockAndPhysicalPickupDeliveryOrReturn(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true,InfrastructurePlan.PROCUREMENT_TEMPLATE_POLICY,FacilityKind.GOVERNMENT)){
            var level=fixture.level;var state=fixture.state;var server=level.getServer();
            var plan=InfrastructureServer.planFor(level).orElseThrow();
            var supplier=plan.repairSupplier().orElseThrow();
            var target=plan.powerFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            var originLocker=com.huntersandgates.citylife.MunicipalRepairSupply.locker(supplier);
            var destinationLocker=com.huntersandgates.citylife.MunicipalRepairSupply.locker(target);
            for(var f:List.of(supplier,target)){
                var p=com.huntersandgates.citylife.MunicipalRepairSupply.locker(f);
                var block=com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(f,p.getX(),p.getY(),p.getZ());
                helper.assertTrue(block!=null&&block.is(Blocks.BARREL),"Each original plan authors its own native material inventory");
                level.setBlock(p,block,3);
            }
            var origin=(net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(originLocker);
            var destination=(net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(destinationLocker);
            helper.assertTrue(origin!=null&&destination!=null,"Both native barrel entities exist");
            origin.clearContent();destination.clearContent();
            var point=com.huntersandgates.city.infrastructure.MunicipalPowerFixtures.cells(target).stream()
                    .filter(c->c.block()==Blocks.REDSTONE_BLOCK).findFirst().orElseThrow().position();
            level.setBlock(point,Blocks.REDSTONE_BLOCK.defaultBlockState(),3);CityReconstruction.observe(level,List.of(point));level.setBlock(point,Blocks.AIR.defaultBlockState(),3);
            var repair=state.repairs().stream().filter(j->j.facility().equals(target.id())).findFirst().orElseThrow();
            var engineer=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.workplace().isEmpty()).findFirst().orElseThrow();
            helper.assertTrue(state.employ(engineer.id(),supplier.id()),"Existing real engineer belongs to the designated supplier");
            setCityField(engineer,"location",supplier.id());setCityField(engineer,"routine",CityLifeState.Routine.WORKING);
            long cycle=CityLifeService.cycle(server),treasury=state.publicBalance(0),total=state.totalGold();
            var company=state.business(supplier.id());long seller=company.cash(),sales=company.totalSales();
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(repair.repairWorker()==null&&repair.repairCargo()==null&&state.publicBalance(0)==treasury,"No source item means no invented procurement");
            origin.setItem(0,new ItemStack(Items.REDSTONE_BLOCK,2));
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(engineer.id().equals(repair.repairWorker())&&repair.repairCargo()==null&&origin.getItem(0).getCount()==2,"Assignment does not extract or buy stock");
            var duty=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class);
            duty.setAccessible(true);duty.invoke(null,level,state,engineer);
            helper.assertTrue(repair.repairCargo()==null&&origin.getItem(0).getCount()==2,"A saved location without the native body cannot collect material");
            var body=EntityType.VILLAGER.create(level);body.setUUID(engineer.id());body.setNoAi(true);body.setNoGravity(true);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            // Component attendance fixtures intentionally place the same native worker;
            // genuine normal travel and generated-world acceptance remain separate.
            for(BlockPos locker:List.of(originLocker,destinationLocker,point)){
                var stand=locker.offset(0,0,-2);level.setBlock(stand.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                for(int i=0;i<2;i++){level.setBlock(stand.offset(0,i,0),Blocks.AIR.defaultBlockState(),3);level.setBlock(stand.offset(0,i,1),Blocks.AIR.defaultBlockState(),3);}
            }
            body.setPos(Vec3.atBottomCenterOf(originLocker.offset(0,0,-2)));
            helper.assertTrue(level.addFreshEntity(body),"Existing worker body arrives beside the actual source locker");
            duty.invoke(null,level,state,engineer);
            helper.assertTrue(repair.repairCargo()!=null&&repair.repairCargo().carrier().equals(engineer.id())
                    &&repair.repairCargo().item().equals("minecraft:redstone_block")&&origin.getItem(0).getCount()==1
                    &&destination.isEmpty()&&company.cash()==seller&&state.publicBalance(0)==treasury,"Exactly one native item leaves the supplier into unpaid repair custody");
            var saved=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            helper.assertTrue(saved.hg$getServices().cityLife().repairs().stream().anyMatch(j->j.id().equals(repair.id())&&repair.repairCargo().equals(j.repairCargo())),
                    "Original Society save preserves exact carrier, supplier, item and repair cursor");
            setCityField(engineer,"location",target.id());
            duty.invoke(null,level,state,engineer);
            helper.assertTrue(repair.repairCargo()!=null&&destination.isEmpty()&&state.publicBalance(0)==treasury,"Saved arrival alone cannot unload or charge the public account");
            body.setPos(Vec3.atBottomCenterOf(destinationLocker.offset(0,0,-2)));
            duty.invoke(null,level,state,engineer);
            helper.assertTrue(repair.repairCargo()==null&&destination.getItem(0).is(Items.REDSTONE_BLOCK)&&destination.getItem(0).getCount()==1
                    &&state.publicBalance(0)==treasury-18&&company.cash()==seller+18&&company.totalSales()==sales+18
                    &&state.totalGold()==total,"Actual locker attendance delivers and pays once using the original treasury and workshop");
            duty.invoke(null,level,state,engineer);
            helper.assertTrue(destination.getItem(0).getCount()==1&&state.publicBalance(0)==treasury-18,"Repeated duty cannot settle the same cargo");
            body.setPos(Vec3.atBottomCenterOf(point.offset(0,0,-2)));
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(repair.complete()&&destination.isEmpty()&&level.getBlockState(point).is(Blocks.REDSTONE_BLOCK)
                    &&state.publicBalance(0)==treasury-19&&state.totalGold()==total,"Delivered stock is consumed by the existing material repair and its separate work fee");
            // A superseded demand retains the purchased-unpaid physical item
            // and returns it to its original supplier without settlement.
            setCityField(engineer,"location",supplier.id());setCityField(engineer,"routine",CityLifeState.Routine.WORKING);
            body.setPos(Vec3.atBottomCenterOf(originLocker.offset(0,0,-2)));
            CityReconstruction.observe(level,List.of(point));level.setBlock(point,Blocks.AIR.defaultBlockState(),3);
            var cancelled=state.repairs().stream().filter(j->!j.complete()).findFirst().orElseThrow();
            CityReconstruction.advance(level,state,cycle+2,8);duty.invoke(null,level,state,engineer);
            helper.assertTrue(cancelled.repairCargo()!=null&&origin.getItem(0).isEmpty(),"A second demand holds the remaining actual stock");
            level.setBlock(point,Blocks.GOLD_BLOCK.defaultBlockState(),3);
            CityReconstruction.advance(level,state,cycle+2,8);
            helper.assertTrue(cancelled.complete()&&cancelled.repairCargo()!=null&&cancelled.repairWorker()==null,
                    "Inspection of a replacement releases work but preserves unpaid material for return");
            long beforeReturn=state.publicBalance(0),salesBeforeReturn=company.totalSales();
            duty.invoke(null,level,state,engineer);duty.invoke(null,level,state,engineer);
            helper.assertTrue(cancelled.repairCargo()==null&&origin.getItem(0).is(Items.REDSTONE_BLOCK)&&origin.getItem(0).getCount()==1
                    &&state.publicBalance(0)==beforeReturn&&company.totalSales()==salesBeforeReturn&&level.getBlockState(point).is(Blocks.GOLD_BLOCK),
                    "Physical return restores the exact unused source item once; no purchase or damage overwrite");
            body.discard();
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void municipalRepairProductionUsesRealRegisteredRecipesAndNativeWorkshopAttendance(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true,InfrastructurePlan.PROCUREMENT_TEMPLATE_POLICY,FacilityKind.GOVERNMENT)){
            var level=fixture.level;var state=fixture.state;var server=level.getServer();
            var plan=InfrastructureServer.planFor(level).orElseThrow();
            var supplier=plan.repairSupplier().orElseThrow();
            var target=plan.powerFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            for(var facility:List.of(supplier,target)){
                var p=com.huntersandgates.citylife.MunicipalRepairSupply.locker(facility);
                var block=com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(facility,p.getX(),p.getY(),p.getZ());
                helper.assertTrue(block!=null&&block.is(Blocks.BARREL),"Original template authors each native stock locker");
                level.setBlock(p,block,3);
            }
            var locker=com.huntersandgates.citylife.MunicipalRepairSupply.locker(supplier);
            var stock=(net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(locker);
            helper.assertTrue(stock!=null,"Actual supplier inventory exists");
            var b=supplier.footprint();var bench=new BlockPos(b.minX()+9,supplier.groundY()+1,b.maxZ()-4);
            var benchState=com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(supplier,bench.getX(),bench.getY(),bench.getZ());
            helper.assertTrue(benchState!=null&&benchState.is(Blocks.CRAFTING_TABLE),"Original commissioned workshop authors its native crafting table");
            level.setBlock(bench,benchState,3);
            var production=Class.forName("com.huntersandgates.citylife.MunicipalRepairProduction");
            var prepare=production.getDeclaredMethod("prepare",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,String.class);
            prepare.setAccessible(true);
            // Native registry preflight covers every supported vanilla recipe, not a synthetic recipe table.
            var inputs=List.of(Items.REDSTONE,Items.COPPER_INGOT,Items.IRON_INGOT,Items.IRON_INGOT,Items.IRON_INGOT);
            var outputs=List.of(Items.REDSTONE_BLOCK,Items.COPPER_BLOCK,Items.IRON_BLOCK,Items.IRON_BARS,Items.CAULDRON);
            int[] quantities={9,9,9,6,7},results={1,1,1,16,1};
            for(int n=0;n<inputs.size();n++){
                stock.clearContent();stock.setItem(0,new ItemStack(inputs.get(n),quantities[n]));
                String output=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(outputs.get(n)).toString();
                var batch=prepare.invoke(null,level,state,supplier,output);
                helper.assertTrue(batch!=null,"Actual native recipe admitted: "+output);
                var afterMethod=batch.getClass().getDeclaredMethod("after");afterMethod.setAccessible(true);
                var after=(List<?>)afterMethod.invoke(batch);int count=0;
                for(var entry:after){var stack=(ItemStack)entry;if(stack.is(outputs.get(n)))count+=stack.getCount();}
                helper.assertTrue(count==results[n]&&stock.getItem(0).getCount()==quantities[n],"Native recipe preflight preserves original inventory and accounts for full output: "+output);
            }
            stock.clearContent();
            stock.setItem(0,new ItemStack(Items.REDSTONE,8));
            var named=new ItemStack(Items.REDSTONE,16);
            named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Retained original named item"));
            stock.setItem(2,named.copy());stock.setItem(3,new ItemStack(Items.GOLD_INGOT,5));
            var point=com.huntersandgates.city.infrastructure.MunicipalPowerFixtures.cells(target).stream()
                    .filter(c->c.block()==Blocks.REDSTONE_BLOCK).findFirst().orElseThrow().position();
            level.setBlock(point,Blocks.REDSTONE_BLOCK.defaultBlockState(),3);
            CityReconstruction.observe(level,List.of(point));level.setBlock(point,Blocks.AIR.defaultBlockState(),3);
            var job=state.repairs().stream().filter(j->j.facility().equals(target.id())).findFirst().orElseThrow();
            var worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.workplace().isEmpty()).findFirst().orElseThrow();
            helper.assertTrue(state.employ(worker.id(),supplier.id()),"Real eligible supplier employee");
            setCityField(worker,"location",supplier.id());setCityField(worker,"routine",CityLifeState.Routine.WORKING);
            long cycle=CityLifeService.cycle(server),treasury=state.publicBalance(0),total=state.totalGold();
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(job.repairWorker()==null&&stock.getItem(0).getCount()==8,"Eight ordinary dust and unrelated component-bearing stock cannot craft a block");
            stock.setItem(1,new ItemStack(Items.REDSTONE));
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(worker.id().equals(job.repairWorker())&&job.repairCargo()==null,"Sufficient raw stock enables existing repair duty");
            var duty=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class);
            duty.setAccessible(true);duty.invoke(null,level,state,worker);
            helper.assertTrue(stock.getItem(0).getCount()==8&&stock.getItem(1).getCount()==1,"Saved location alone cannot operate the native bench");
            var body=EntityType.VILLAGER.create(level);body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            for(var endpoint:List.of(locker,bench)){
                var stand=endpoint.offset(0,0,-2);level.setBlock(stand.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                for(int i=0;i<2;i++){level.setBlock(stand.offset(0,i,0),Blocks.AIR.defaultBlockState(),3);level.setBlock(stand.offset(0,i,1),Blocks.AIR.defaultBlockState(),3);}
            }
            body.setPos(Vec3.atBottomCenterOf(locker.offset(0,0,-2)));
            helper.assertTrue(level.addFreshEntity(body),"Actual existing worker body at supplier");
            duty.invoke(null,level,state,worker);
            helper.assertTrue(stock.getItem(0).getCount()==8,"Presence at stock locker is not attendance at the crafting table");
            body.setPos(Vec3.atBottomCenterOf(bench.offset(0,0,-2)));
            level.setBlock(bench,Blocks.AIR.defaultBlockState(),3);duty.invoke(null,level,state,worker);
            helper.assertTrue(stock.getItem(0).getCount()==8,"Destroyed bench denies production");
            level.setBlock(bench,benchState,3);duty.invoke(null,level,state,worker);
            helper.assertTrue(stock.getItem(0).is(Items.REDSTONE_BLOCK)&&stock.getItem(0).getCount()==1&&stock.getItem(1).isEmpty()
                    &&ItemStack.matches(stock.getItem(2),named)&&stock.getItem(3).getCount()==5&&job.repairCargo()==null
                    &&state.publicBalance(0)==treasury&&state.totalGold()==total,
                    "Native worker consumes nine ordinary input items and preserves unrelated items and money");
            duty.invoke(null,level,state,worker);
            helper.assertTrue(stock.getItem(0).getCount()==1&&job.repairCargo()==null,"Finished stock prevents replayed production; pickup requires separate locker attendance");
            body.setPos(Vec3.atBottomCenterOf(locker.offset(0,0,-2)));duty.invoke(null,level,state,worker);
            helper.assertTrue(job.repairCargo()!=null&&job.repairCargo().item().equals("minecraft:redstone_block")&&stock.getItem(0).isEmpty()
                    &&state.publicBalance(0)==treasury,"Original procurement custody collects the produced item without premature settlement");
            body.discard();
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void municipalRawSupplyUsesFiniteNativeLootAndLoadsOrdinaryFurnace(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true,InfrastructurePlan.PROCUREMENT_TEMPLATE_POLICY,true,FacilityKind.GOVERNMENT)){
            var level=fixture.level;var state=fixture.state;var server=level.getServer();
            var plan=InfrastructureServer.planFor(level).orElseThrow();var source=plan.repairSupplier().orElseThrow();
            var civic=plan.powerFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
            var oreType=com.huntersandgates.city.infrastructure.MunicipalOreYard.Resource.REDSTONE;
            var cell=com.huntersandgates.city.infrastructure.MunicipalOreYard.cells(source).stream().filter(c->c.resource()==oreType).findFirst().orElseThrow();
            var ore=cell.position();
            var machine=com.huntersandgates.city.infrastructure.MunicipalOreYard.furnace(source);
            var stockPos=com.huntersandgates.citylife.MunicipalRepairSupply.locker(source);
            for(var f:List.of(source,civic)){
                var pos=com.huntersandgates.citylife.MunicipalRepairSupply.locker(f);
                level.setBlock(pos,com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ()),3);
            }
            var stock=(net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(stockPos);
            stock.clearContent();stock.setItem(0,new ItemStack(Items.IRON_PICKAXE));
            level.setBlock(ore,oreType.block.defaultBlockState(),3);
            level.setBlock(machine,com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(source,machine.getX(),machine.getY(),machine.getZ()),3);
            var furnace=(net.minecraft.world.level.block.entity.FurnaceBlockEntity)level.getBlockEntity(machine);
            furnace.clearContent();
            var red=com.huntersandgates.city.infrastructure.MunicipalPowerFixtures.cells(civic).stream().filter(c->c.block()==Blocks.REDSTONE_BLOCK).findFirst().orElseThrow().position();
            var copper=com.huntersandgates.city.infrastructure.MunicipalPowerFixtures.cells(civic).stream().filter(c->c.block()==Blocks.COPPER_BLOCK).findFirst().orElseThrow().position();
            level.setBlock(red,Blocks.REDSTONE_BLOCK.defaultBlockState(),3);CityReconstruction.observe(level,List.of(red));level.setBlock(red,Blocks.AIR.defaultBlockState(),3);
            var job=state.repairs().stream().filter(j->!j.complete()).findFirst().orElseThrow();
            var worker=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.workplace().isEmpty()).findFirst().orElseThrow();
            helper.assertTrue(state.employ(worker.id(),source.id()),"Existing engineer is employed at the finite public supplier");
            setCityField(worker,"location",source.id());setCityField(worker,"routine",CityLifeState.Routine.WORKING);
            var rule=level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
            boolean oldRule=rule.get();
            try{
                rule.set(true,server);
                long cycle=CityLifeService.cycle(server),money=state.totalGold();
                CityReconstruction.advance(level,state,cycle+1,8);
                helper.assertTrue(worker.id().equals(job.repairWorker()),"Actual native ore and stock tool admit an existing repair assignment");
                var body=EntityType.VILLAGER.create(level);body.setUUID(worker.id());body.setNoAi(true);body.setNoGravity(true);
                body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                for(var endpoint:List.of(ore,machine)){
                    var stand=endpoint.offset(0,0,-2);level.setBlock(stand.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                    for(int i=0;i<2;i++){
                        level.setBlock(stand.offset(0,i,0),Blocks.AIR.defaultBlockState(),3);
                        level.setBlock(stand.offset(0,i,1),Blocks.AIR.defaultBlockState(),3);
                    }
                }
                body.setPos(Vec3.atBottomCenterOf(ore.offset(0,0,-2)));
                helper.assertTrue(level.addFreshEntity(body),"Existing native worker attends the authored stockpile");
                var duty=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class);
                duty.setAccessible(true);
                for(int i=0;i<80;i++)duty.invoke(null,level,state,worker);
                helper.assertTrue(level.getBlockState(ore).is(oreType.block)&&stock.getItem(0).getDamageValue()==0,
                        "Same-tick repeats cannot satisfy observed mining time");
                var raw=Class.forName("com.huntersandgates.citylife.MunicipalRawSupply");
                var taskMethod=raw.getDeclaredMethod("task",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,String.class);
                taskMethod.setAccessible(true);var task=taskMethod.invoke(null,level,state,source,"minecraft:redstone_block");
                helper.assertTrue(task!=null,"Original finite native cell is eligible for actual settlement");
                // Isolated settlement component: deliberately invoke the private
                // commit operation after testing its same-tick guard. This is not
                // a claim that sixty real world ticks or native walking occurred.
                var extract=raw.getDeclaredMethod("extract",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,task.getClass(),net.minecraft.world.entity.npc.Villager.class);
                extract.setAccessible(true);
                helper.assertTrue((boolean)extract.invoke(null,level,state,source,task,body),"Native ore settlement succeeds using the exact original drop table");
                int dust=0;for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(Items.REDSTONE))dust+=stock.getItem(i).getCount();
                helper.assertTrue(dust>0&&level.getBlockState(ore).isAir()&&stock.getItem(0).getDamageValue()==1
                        &&state.municipalOreMask(source.id())==(1L<<cell.index())&&state.totalGold()==money,
                        "One real cell is removed, exact native loot is held, tool wears, and no money is minted");
                var saved=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
                helper.assertTrue(saved.hg$getServices().cityLife().municipalOreMask(source.id())==(1L<<cell.index()),"Depletion receipt survives native Society save decoding");
                level.setBlock(ore,oreType.block.defaultBlockState(),3);
                helper.assertTrue(!(boolean)extract.invoke(null,level,state,source,task,body)&&stock.getItem(0).getDamageValue()==1,
                        "A fixture replacement of a depleted cell cannot replay its extraction");
                int jobs=state.repairs().size();CityReconstruction.observe(level,List.of(ore));
                helper.assertTrue(state.repairs().size()==jobs,"Finite stockpile cells are excluded from automatic reconstruction");
                level.setBlock(red,Blocks.REDSTONE_BLOCK.defaultBlockState(),3);CityReconstruction.advance(level,state,cycle+1,8);
                setCityField(worker,"location",source.id());setCityField(worker,"routine",CityLifeState.Routine.WORKING);
                level.setBlock(copper,Blocks.COPPER_BLOCK.defaultBlockState(),3);CityReconstruction.observe(level,List.of(copper));level.setBlock(copper,Blocks.AIR.defaultBlockState(),3);
                stock.setItem(2,new ItemStack(Items.RAW_COPPER,8));stock.setItem(3,new ItemStack(Items.COAL));
                CityReconstruction.advance(level,state,cycle+1,8);
                body.setPos(Vec3.atBottomCenterOf(machine.offset(0,0,-2)));duty.invoke(null,level,state,worker);
                helper.assertTrue(stock.getItem(2).isEmpty()&&stock.getItem(3).isEmpty()
                        &&furnace.getItem(0).is(Items.RAW_COPPER)&&furnace.getItem(0).getCount()==8
                        &&furnace.getItem(1).is(Items.COAL)&&furnace.getItem(1).getCount()==1&&furnace.getItem(2).isEmpty(),
                        "Actual raw and fuel stacks move into the native furnace without instant ingot creation");
                duty.invoke(null,level,state,worker);
                helper.assertTrue(furnace.getItem(0).getCount()==8&&furnace.getItem(1).getCount()==1&&furnace.getItem(2).isEmpty()
                        &&state.totalGold()==money,"Repeated same-tick furnace duty cannot duplicate or fast-forward its native inventory");
                body.discard();
            }finally{rule.set(oldRule,server);}
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    public static void structuralRepairRequiresRealMaterialsAndFundedIntake(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,true,FacilityKind.GOVERNMENT);
                var seller=TestHunters.unawakened(helper)){
            var level=fixture.level;var state=fixture.state;var server=level.getServer();
            var plan=InfrastructureServer.planFor(level).orElseThrow();var source=plan.repairSupplier().orElseThrow();
            var shop=fixture.shop;var supply=com.huntersandgates.citylife.MunicipalSupplyIntake.class;
            for(var f:List.of(source,shop)){
                var pos=com.huntersandgates.citylife.MunicipalRepairSupply.locker(f);
                var block=com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ());
                helper.assertTrue(block!=null&&block.is(Blocks.BARREL),"Actual original material locker is present in each saved template");
                level.setBlock(pos,block,3);
            }
            var origin=(net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(com.huntersandgates.citylife.MunicipalRepairSupply.locker(source));
            var destination=(net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(com.huntersandgates.citylife.MunicipalRepairSupply.locker(shop));
            origin.clearContent();destination.clearContent();origin.setItem(4,new ItemStack(Items.GOLD_INGOT,5));
            var terminal=source.terminal();level.setBlock(terminal,com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(source,terminal.getX(),terminal.getY(),terminal.getZ()),3);
            seller.player.setPos(Vec3.atBottomCenterOf(terminal.offset(0,0,-2)));seller.state().golds=100;
            seller.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,new ItemStack(Items.WHITE_CONCRETE,4));
            var point=new BlockPos(shop.footprint().minX()+2,shop.groundY()+1,shop.footprint().minZ()+8);
            var original=com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(shop,point.getX(),point.getY(),point.getZ());
            helper.assertTrue(original!=null&&original.is(Blocks.WHITE_CONCRETE),"The actual original shop facade is eligible structural material");
            long cycle=CityLifeService.cycle(server),treasury=state.publicBalance(0),total=state.totalGold(),wallet=PlayerGuildFunds.balance(seller.player);
            var quote=com.huntersandgates.citylife.MunicipalSupplyIntake.quote(seller.player,source.id());
            helper.assertTrue(!quote.available(),"No current repair demand means no municipal material purchase");
            level.setBlock(point,original,3);CityReconstruction.observe(level,List.of(point));level.setBlock(point,Blocks.AIR.defaultBlockState(),3);
            var job=state.repairs().stream().filter(j->j.facility().equals(shop.id())).findFirst().orElseThrow();
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(!job.complete()&&level.getBlockState(point).isAir()&&state.publicBalance(0)==treasury,"Treasury money alone cannot recreate the original structural facade");
            quote=com.huntersandgates.citylife.MunicipalSupplyIntake.quote(seller.player,source.id());
            helper.assertTrue(quote.available()&&quote.count()==1&&quote.total()==4&&quote.item().equals("minecraft:white_concrete"),
                    "Exact server-owned outstanding work quotes a single needed ordinary block");
            helper.assertTrue(!com.huntersandgates.citylife.MunicipalSupplyIntake.sell(seller.player,source.id(),quote.item(),quote.count(),quote.total()+1).ok()
                    &&PlayerGuildFunds.balance(seller.player)==wallet&&seller.player.getMainHandItem().getCount()==4,"Tampered or stale quote transfers nothing");
            var named=new ItemStack(Items.WHITE_CONCRETE,4);
            named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Original named material"));
            seller.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,named);
            helper.assertTrue(!com.huntersandgates.citylife.MunicipalSupplyIntake.quote(seller.player,source.id()).available(),"Component-bearing material is not silently stripped or accepted");
            seller.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,new ItemStack(Items.WHITE_CONCRETE,4));
            var sale=com.huntersandgates.citylife.MunicipalSupplyIntake.sell(seller.player,source.id(),quote.item(),quote.count(),quote.total());
            helper.assertTrue(sale.ok()&&seller.player.getMainHandItem().getCount()==3&&origin.getItem(0).is(Items.WHITE_CONCRETE)
                    &&origin.getItem(0).getCount()==1&&origin.getItem(4).getCount()==5&&PlayerGuildFunds.balance(seller.player)==wallet+4
                    &&state.publicBalance(0)==treasury-4&&state.totalGold()==total-4,
                    "Actual intake transfers one physical item and four original native gold, preserving unrelated stock");
            helper.assertTrue(!com.huntersandgates.citylife.MunicipalSupplyIntake.sell(seller.player,source.id(),quote.item(),quote.count(),quote.total()).ok(),
                    "Already stocked demand cannot be paid twice");
            var managed=supply.getDeclaredMethod("managedLocker",ServerLevel.class,CityLifeState.class,InfrastructurePlan.class,BlockPos.class);
            managed.setAccessible(true);
            helper.assertTrue((boolean)managed.invoke(null,level,state,plan,com.huntersandgates.citylife.MunicipalRepairSupply.locker(source))
                    &&(boolean)managed.invoke(null,level,state,plan,com.huntersandgates.citylife.MunicipalRepairSupply.locker(shop)),
                    "New managed public lockers deny ordinary direct container retrieval; earlier plans are distinct");
            var engineer=state.civilians().stream().filter(c->c.job()!=CityLifeState.Job.STUDENT&&c.workplace().isEmpty()).findFirst().orElseThrow();
            helper.assertTrue(state.employ(engineer.id(),source.id()),"Existing workshop engineer");
            setCityField(engineer,"location",source.id());setCityField(engineer,"routine",CityLifeState.Routine.WORKING);
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(engineer.id().equals(job.repairWorker())&&!job.complete(),"A funded genuine stock item enters the existing physical procurement assignment");
            var body=EntityType.VILLAGER.create(level);body.setUUID(engineer.id());body.setNoAi(true);body.setNoGravity(true);
            body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
            var originPos=com.huntersandgates.citylife.MunicipalRepairSupply.locker(source);
            var destinationPos=com.huntersandgates.citylife.MunicipalRepairSupply.locker(shop);
            for(var endpoint:List.of(originPos,destinationPos)){
                var stand=endpoint.offset(0,0,-2);level.setBlock(stand.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                for(int i=0;i<2;i++){level.setBlock(stand.offset(0,i,0),Blocks.AIR.defaultBlockState(),3);level.setBlock(stand.offset(0,i,1),Blocks.AIR.defaultBlockState(),3);}
            }
            var stand=point.offset(2,0,0);level.setBlock(stand.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
            for(int i=0;i<2;i++){level.setBlock(stand.offset(0,i,0),Blocks.AIR.defaultBlockState(),3);level.setBlock(stand.offset(-1,i,0),Blocks.AIR.defaultBlockState(),3);}
            body.setPos(Vec3.atBottomCenterOf(originPos.offset(0,0,-2)));
            helper.assertTrue(level.addFreshEntity(body),"Actual existing engineer body attends supplier");
            var duty=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class);
            duty.setAccessible(true);duty.invoke(null,level,state,engineer);
            helper.assertTrue(job.repairCargo()!=null&&origin.getItem(0).isEmpty(),"Actual sold facade item enters exact unpaid delivery custody");
            setCityField(engineer,"location",shop.id());body.setPos(Vec3.atBottomCenterOf(destinationPos.offset(0,0,-2)));
            duty.invoke(null,level,state,engineer);
            helper.assertTrue(job.repairCargo()==null&&destination.getItem(0).is(Items.WHITE_CONCRETE)&&state.publicBalance(0)==treasury-12,
                    "Original local delivery settles the structural material once");
            body.setPos(Vec3.atBottomCenterOf(stand));
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(job.complete()&&level.getBlockState(point).equals(original)&&destination.isEmpty()
                    &&state.publicBalance(0)==treasury-13&&state.totalGold()==total-4,
                    "Actual item and attendance restore the original facade, with conserved internal money and the one external intake payment");
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(state.publicBalance(0)==treasury-13&&PlayerGuildFunds.balance(seller.player)==wallet+4,"Repeated work cannot pay or restore twice");
            body.discard();
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void publicRetailResumesAfterRecordedPhysicalRepair(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var customer=TestHunters.unawakened(helper)){
            customer.state().golds=1_000;
            var level=fixture.level;String shop=fixture.shop.id();
            var point=fixture.shop.entrance().relative(Direction.SOUTH,4);
            level.setBlock(point,Blocks.BRICKS.defaultBlockState(),3);
            // Deliberate original-block fixture; the separate explosion test retains
            // genuine native explosion and protection coverage.
            CityReconstruction.observe(level,List.of(point));
            level.setBlock(point,Blocks.AIR.defaultBlockState(),3);
            customer.player.setPos(Vec3.atCenterOf(fixture.shop.entrance()));
            long cycle=CityLifeService.cycle(level.getServer());
            long wallet=PlayerGuildFunds.balance(customer.player),total=fixture.state.totalGold();
            int stock=fixture.state.business(shop).stock().get(CityLifeState.Good.BREAD);
            helper.assertTrue(fixture.state.ordinaryRetailRepairPending(shop)
                    &&CityLifeService.shopOffers(level.getServer(),shop).isEmpty()
                    &&!CityLifeService.buyGoods(customer.player,shop,"bread",1).ok()
                    &&PlayerGuildFunds.balance(customer.player)==wallet
                    &&fixture.state.business(shop).stock().get(CityLifeState.Good.BREAD)==stock,
                    "A recorded public repair holds ordinary purchases without moving stock or gold");
            var restored=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            helper.assertTrue(restored.hg$getServices().cityLife().ordinaryRetailRepairPending(shop),
                    "The hold survives the original Society save decoder");
            var occupant=EntityType.HUSK.create(level);occupant.setNoAi(true);occupant.setNoGravity(true);
            occupant.setPos(Vec3.atBottomCenterOf(point));level.addFreshEntity(occupant);
            try{
                CityReconstruction.advance(level,fixture.state,cycle+1,8);
                helper.assertTrue(fixture.state.ordinaryRetailRepairPending(shop)&&level.getBlockState(point).isAir()
                        &&fixture.state.totalGold()==total,"An occupied repair remains pending without a charge");
            }finally{occupant.discard();}
            long treasury=fixture.state.publicBalance(0),company=fixture.state.business(fixture.workshop.id()).cash();
            CityReconstruction.advance(level,fixture.state,cycle+1,8);
            helper.assertTrue(level.getBlockState(point).is(Blocks.BRICKS)&&!fixture.state.ordinaryRetailRepairPending(shop)
                    &&fixture.state.publicBalance(0)==treasury-1&&fixture.state.business(fixture.workshop.id()).cash()==company+1
                    &&fixture.state.totalGold()==total,"The native repair reopens ordinary retail and transfers one existing funded payment");
            CityReconstruction.advance(level,fixture.state,cycle+1,8);
            helper.assertTrue(fixture.state.publicBalance(0)==treasury-1,"Repeated processing cannot pay again");
            helper.assertTrue(CityLifeService.buyGoods(customer.player,shop,"bread",1).ok()
                    &&PlayerGuildFunds.balance(customer.player)==wallet-4
                    &&fixture.state.business(shop).stock().get(CityLifeState.Good.BREAD)==stock-1,
                    "The original purchase path resumes with finite stock and exact native payment");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void retailRestockWaitsForCommissioningAndPublicRepairRelease(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true)){
            var level=fixture.level;var state=fixture.state;var server=level.getServer();
            var plan=InfrastructureServer.planFor(level).orElseThrow();String shop=fixture.shop.id();
            var company=state.business(shop);long cycle=CityLifeService.cycle(server);
            var restock=CityLifeService.class.getDeclaredMethod("restockReadyBusiness",ServerLevel.class,
                    CityLifeState.class,InfrastructurePlan.class,String.class,long.class);restock.setAccessible(true);
            var checkpoint=InfrastructureServer.checkpointFor(level).orElseThrow();
            var stock=company.stock();long cash=company.cash(),treasury=state.publicBalance(0),total=state.totalGold();
            // Declare a saved registered business with the same frozen plan,
            // but no completed infrastructure chunks. Do not destroy real chunks.
            fixture.active.put(level,InfrastructureSavedData.create(plan));
            try{
                helper.assertTrue(!InfrastructureServer.isReady(level,shop)
                        &&!(boolean)restock.invoke(null,level,state,plan,shop,cycle)
                        &&company.stock().equals(stock)&&company.cash()==cash&&state.publicBalance(0)==treasury&&state.totalGold()==total,
                        "Uncommissioned retail cannot buy supplier stock or spend company funds");
            }finally{fixture.active.put(level,checkpoint);}
            helper.assertTrue(InfrastructureServer.isReady(level,shop),"Restore the original completed infrastructure checkpoint");
            var point=fixture.shop.entrance().relative(Direction.SOUTH,4);
            level.setBlock(point,Blocks.BRICKS.defaultBlockState(),3);
            CityReconstruction.observe(level,List.of(point));
            level.setBlock(point,Blocks.AIR.defaultBlockState(),3);
            helper.assertTrue(state.ordinaryRetailRepairPending(shop)
                    &&!(boolean)restock.invoke(null,level,state,plan,shop,cycle)
                    &&company.stock().equals(stock)&&company.cash()==cash&&state.publicBalance(0)==treasury&&state.totalGold()==total,
                    "An observed public repair also defers the daily supplier transaction without spending funds");
            CityReconstruction.advance(level,state,cycle+1,8);
            helper.assertTrue(level.getBlockState(point).is(Blocks.BRICKS)&&!state.ordinaryRetailRepairPending(shop)
                    &&state.totalGold()==total,"The original repair owner restores the physical block and releases retail");
            long afterRepairTreasury=state.publicBalance(0),afterRepairCash=company.cash();
            helper.assertTrue((boolean)restock.invoke(null,level,state,plan,shop,cycle),
                    "Both denials retained the original unused daily restock opportunity");
            long cost=0;
            for(var good:CityLifeState.Good.values()){
                int added=company.stock().getOrDefault(good,0)-stock.getOrDefault(good,0);
                helper.assertTrue(added==(good.admitted("SHOP")?8:0),"Only the original bounded admitted supplier goods replenish");
                cost+=(long)added*good.supplierPrice();
            }
            helper.assertTrue(cost>0&&company.cash()==afterRepairCash-cost&&state.publicBalance(0)==afterRepairTreasury+cost
                    &&state.totalGold()==total,"A successful funded restock conserves the original company and public accounts");
            var finalStock=company.stock();
            helper.assertTrue(!(boolean)restock.invoke(null,level,state,plan,shop,cycle)
                    &&company.stock().equals(finalStock)&&company.cash()==afterRepairCash-cost&&state.totalGold()==total,
                    "A successful same-cycle delivery cannot replay");
            var restored=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            var recovered=restored.hg$getServices().cityLife();
            helper.assertTrue(recovered.business(shop).stock().equals(finalStock)&&recovered.totalGold()==total
                    &&!recovered.restock(shop,cycle),"The original saved stock and successful daily checkpoint survive codec readback");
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

    /** A disposable component fixture: original template cells and real native settlement,
     * not a claim about a naturally generated CityWorld shop or physical walking. */
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void indoorCountersUseOriginalFacilityAndConserveBulkRetailAndCare(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var customer=TestHunters.unawakened(helper)){
            var level=fixture.level;
            var flag=ModernWorldServer.class.getDeclaredField("ACTIVE");flag.setAccessible(true);
            @SuppressWarnings("unchecked") var active=(Map<ServerLevel,Boolean>)flag.get(null);
            var old=active.put(level,true);
            try{
                customer.state().golds=1_000;
                var shop=fixture.shop;var hospital=fixture.hospital;
                var shopPos=com.huntersandgates.city.ui.CityTerminalAccess.interiorPosition(shop).orElseThrow();
                var hospitalPos=com.huntersandgates.city.ui.CityTerminalAccess.interiorPosition(hospital).orElseThrow();
                helper.assertTrue(com.huntersandgates.city.ui.CityTerminalAccess.interiorPosition(fixture.home).isEmpty(),
                        "A private residence cannot become a public retail terminal");
                for(var f:List.of(shop,hospital)){
                    var pos=com.huntersandgates.city.ui.CityTerminalAccess.interiorPosition(f).orElseThrow();
                    var expected=com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ());
                    helper.assertTrue(expected.is(Blocks.LECTERN),"The authored original facility contains its exact indoor lectern");
                    level.setBlock(pos.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                    level.setBlock(pos,expected,3);
                    var approach=pos.offset(1,0,0);
                    level.setBlock(approach.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                    level.setBlock(approach,Blocks.AIR.defaultBlockState(),3);
                    level.setBlock(approach.above(),Blocks.AIR.defaultBlockState(),3);
                }
                customer.player.setPos(Vec3.atBottomCenterOf(shopPos.offset(1,0,0)));
                helper.assertTrue(com.huntersandgates.city.ui.CityTerminalAccess.permittedInterior(customer.player,shop.id(),shopPos),
                        "The real nearby original indoor shop counter is admitted");
                var unrelated=shopPos.offset(2,0,0);level.setBlock(unrelated,Blocks.LECTERN.defaultBlockState(),3);
                helper.assertTrue(!com.huntersandgates.city.ui.CityTerminalAccess.permittedInterior(customer.player,shop.id(),unrelated)
                        &&!com.huntersandgates.city.ui.CityTerminalAccess.permittedInterior(customer.player,hospital.id(),hospitalPos),
                        "Unrelated furniture and distant facility counters are denied");
                var section=com.huntersandgates.city.ui.CityTerminalNetwork.Section.SERVICES;
                var bread=CityLifeState.Good.BREAD;
                var business=fixture.state.business(shop.id());
                int before=business.stock().get(bread);long cash=business.cash(),sales=business.totalSales(),total=fixture.state.totalGold();
                int inventory=customer.player.getInventory().countItem(Items.BREAD);
                com.huntersandgates.city.ui.CityTerminalNetwork.Action action=null;
                int offset=0;
                for(int page=0;page<16&&action==null;page++){
                    var snapshot=com.huntersandgates.city.ui.CityTerminalPortal.handle(customer.player,
                            new com.huntersandgates.city.ui.CityTerminalNetwork.Request(page,shop.id(),section,offset,"read","","",0));
                    action=snapshot.rows().stream().flatMap(row->row.actions().stream()).filter(a->a.verb().equals("shop_buy")&&a.target().equals("bread")&&a.value().equals("16")).findFirst().orElse(null);
                    offset+=snapshot.rows().size();if(offset>=snapshot.total())break;
                }
                helper.assertTrue(action!=null,"The actual services page advertises sixteen in-stock bread items");
                var purchase=new com.huntersandgates.city.ui.CityTerminalNetwork.Request(20,shop.id(),section,0,action.verb(),action.target(),action.value(),0);
                var result=com.huntersandgates.city.ui.CityTerminalPortal.handle(customer.player,purchase);
                helper.assertTrue(result.message().startsWith("Purchased")&&PlayerGuildFunds.balance(customer.player)==936
                        &&customer.player.getInventory().countItem(Items.BREAD)==inventory+16&&business.stock().get(bread)==before-16
                        &&business.cash()==cash+64&&business.totalSales()==sales+64&&fixture.state.totalGold()==total+64,
                        "The original purchase path transfers actual stock, items, wallet and revenue exactly");
                result=com.huntersandgates.city.ui.CityTerminalPortal.handle(customer.player,purchase);
                helper.assertTrue(!result.message().startsWith("Purchased")&&PlayerGuildFunds.balance(customer.player)==936
                        &&customer.player.getInventory().countItem(Items.BREAD)==inventory+16&&business.cash()==cash+64,
                        "The now-empty stock cannot settle a repeated purchase");
                level.setBlock(shopPos,Blocks.AIR.defaultBlockState(),3);
                helper.assertTrue(!com.huntersandgates.city.ui.CityTerminalAccess.permittedInterior(customer.player,shop.id(),shopPos),
                        "Removing the real original lectern disables its indoor interaction");
                customer.player.setPos(Vec3.atBottomCenterOf(hospitalPos.offset(1,0,0)));customer.player.setHealth(5);
                helper.assertTrue(com.huntersandgates.city.ui.CityTerminalAccess.permittedInterior(customer.player,hospital.id(),hospitalPos),
                        "The same original access policy admits the hospital's physical indoor counter");
                var care=new com.huntersandgates.city.ui.CityTerminalNetwork.Request(21,hospital.id(),section,0,"medical_care","","",0);
                var treated=com.huntersandgates.city.ui.CityTerminalPortal.handle(customer.player,care);
                helper.assertTrue(treated.message().startsWith("Medical care")&&customer.player.getHealth()==13
                        &&PlayerGuildFunds.balance(customer.player)==896,"The existing treatment owner applies one paid bounded recovery");
                com.huntersandgates.city.ui.CityTerminalPortal.handle(customer.player,care);
                helper.assertTrue(customer.player.getHealth()==13&&PlayerGuildFunds.balance(customer.player)==896,
                        "Repeated treatment cannot bypass the saved daily limit");
                var restored=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
                helper.assertTrue(restored.hg$getServices().cityLife().business(shop.id()).stock().equals(business.stock())
                        &&restored.hg$getServices().cityLife().business(shop.id()).cash()==business.cash()
                        &&restored.hg$getServices().cityLife().totalGold()==fixture.state.totalGold(),
                        "Native Society serialization preserves original inventory and payment records");
                InfrastructureServer.clear(level);
                helper.assertTrue(!com.huntersandgates.city.ui.CityTerminalAccess.permittedInterior(customer.player,hospital.id(),hospitalPos)
                        &&!com.huntersandgates.city.ui.CityTerminalAccess.permitted(customer.player,hospital.id()),
                        "A real block cannot replace construction authority");
            }finally{if(old==null)active.remove(level);else active.put(level,old);}
        }helper.succeed();
    }

    /** Component fixture with genuine native entities and original counter geometry.
     * Role assignment and explicit fixture positioning are not a walked-route receipt. */
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void originalCounterRolesAdmitOnlyPresentAssignedEmployees(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true);var customer=TestHunters.unawakened(helper)){
            var level=fixture.level;
            var flag=ModernWorldServer.class.getDeclaredField("ACTIVE");flag.setAccessible(true);
            @SuppressWarnings("unchecked") var active=(Map<ServerLevel,Boolean>)flag.get(null);
            var old=active.put(level,true);
            try{
                var shop=fixture.shop;
                var counter=com.huntersandgates.city.ui.CityTerminalAccess.interiorPosition(shop).orElseThrow();
                // Use actual authored counter and native floor; no fictional inventory or business.
                level.setBlock(counter.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                level.setBlock(counter,com.huntersandgates.city.infrastructure.ModernFacilityTemplates.block(shop,counter.getX(),counter.getY(),counter.getZ()),3);
                for(int dx=-2;dx<=2;dx++)for(int dz=-1;dz<=1;dz++){
                    if(dx==0&&dz==0)continue;
                    var pos=counter.offset(dx,0,dz);
                    level.setBlock(pos.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                    level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
                    level.setBlock(pos.above(),Blocks.AIR.defaultBlockState(),3);
                }
                var staff=fixture.state.civilians().stream().filter(p->p.job()!=CityLifeState.Job.STUDENT&&p.job()!=CityLifeState.Job.RETIRED&&p.workplace().isEmpty()).findFirst().orElseThrow();
                helper.assertTrue(fixture.state.employ(staff.id(),shop.id()),"The original business employs the existing civilian identity");
                setCityField(staff,"location",shop.id());setCityField(staff,"routine",CityLifeState.Routine.WORKING);
                var shopper=fixture.state.civilians().stream().filter(p->!p.id().equals(staff.id())).findFirst().orElseThrow();
                setCityField(shopper,"location",shop.id());setCityField(shopper,"routine",CityLifeState.Routine.SHOPPING);
                var destination=com.huntersandgates.citylife.CityCounterActivity.class.getDeclaredMethod("destination",ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,CityLifeState.Civilian.class,net.minecraft.world.entity.Entity.class);
                destination.setAccessible(true);
                var staffPoint=(BlockPos)destination.invoke(null,level,fixture.state,shop,staff,null);
                var customerPoint=(BlockPos)destination.invoke(null,level,fixture.state,shop,shopper,null);
                helper.assertTrue(staffPoint!=null&&customerPoint!=null&&staffPoint.getX()<counter.getX()&&customerPoint.getX()>counter.getX(),
                        "Existing employees and shoppers have separate loaded supported sides of the original counter");
                var body=EntityType.VILLAGER.create(level);body.setUUID(staff.id());
                body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                body.setPos(Vec3.atBottomCenterOf(staffPoint));
                helper.assertTrue(level.addFreshEntity(body),"Original employee has its actual native villager view");
                customer.player.setPos(Vec3.atBottomCenterOf(customerPoint));
                helper.assertTrue(com.huntersandgates.citylife.CityCounterActivity.staffAtCounter(customer.player,body).orElseThrow().equals(shop.id()),
                        "A player beside the actual assigned employee can open the original facility service");
                setCityField(staff,"routine",CityLifeState.Routine.HOME);
                helper.assertTrue(com.huntersandgates.citylife.CityCounterActivity.staffAtCounter(customer.player,body).isEmpty(),
                        "Off-duty identity cannot authorize an employee interaction");
                setCityField(staff,"routine",CityLifeState.Routine.WORKING);
                body.setPos(Vec3.atBottomCenterOf(customerPoint.offset(1,0,0)));
                helper.assertTrue(com.huntersandgates.citylife.CityCounterActivity.staffAtCounter(customer.player,body).isEmpty(),
                        "A worker away from its staff position cannot substitute for a counter");
                body.setPos(Vec3.atBottomCenterOf(staffPoint));
                level.setBlock(counter,Blocks.AIR.defaultBlockState(),3);
                helper.assertTrue(destination.invoke(null,level,fixture.state,shop,staff,body)==null
                        &&com.huntersandgates.citylife.CityCounterActivity.staffAtCounter(customer.player,body).isEmpty(),
                        "No target or employee interaction is issued after the physical counter disappears");
                level.setBlock(counter,Blocks.LECTERN.defaultBlockState(),3);
                InfrastructureServer.clear(level);
                helper.assertTrue(destination.invoke(null,level,fixture.state,shop,staff,body)==null
                        &&com.huntersandgates.citylife.CityCounterActivity.staffAtCounter(customer.player,body).isEmpty(),
                        "An assigned body and intact lectern do not replace the original construction owner");
            }finally{if(old==null)active.remove(level);else active.put(level,old);}
        }helper.succeed();
    }

    /** Exercise the actual routine scheduler with a deferred departure and
     * its original economic ledger. This is not a physical trip receipt. */
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void deferredCivilianDeparturePreservesRoutineAndLedger(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper,true)){
            var level=fixture.level;
            var server=level.getServer();
            var plan=InfrastructureServer.planFor(level).orElseThrow();
            var state=fixture.state;
            var shop=state.business(fixture.shop.id());
            var worker=state.civilians().stream().filter(c->c.workplace().isEmpty()
                    &&c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.gold()>=8).findFirst().orElseThrow();
            helper.assertTrue(state.employ(worker.id(),fixture.shop.id()),"Existing household member is assigned to the original business");
            var process=CityLifeService.class.getDeclaredMethod("processPerson",net.minecraft.server.MinecraftServer.class,
                    CityLifeState.class,CityLifeState.Civilian.class,long.class,long.class,InfrastructurePlan.class);
            process.setAccessible(true);
            long now=level.getGameTime(),cycle=CityLifeService.cycle(server);
            setCityField(worker,"lastRoutineSlot",now/6_000);
            setCityField(worker,"nextTravelTick",Long.MAX_VALUE);
            setCityField(worker,"location",fixture.shop.id());
            long gold=worker.gold(),cash=shop.cash(),wages=shop.totalWages(),sales=shop.totalSales();

            setCityField(worker,"destination",worker.home());
            setCityField(worker,"routine",CityLifeState.Routine.HOME);
            process.invoke(null,server,state,worker,cycle,now,plan);
            helper.assertTrue(worker.trip()==null&&worker.destination().equals(worker.home())
                    &&worker.routine()==CityLifeState.Routine.HOME&&worker.gold()==gold
                    &&shop.cash()==cash&&shop.totalWages()==wages&&shop.totalSales()==sales,
                    "Waiting for the trip home must not turn the employee back into a worker or pay wages");

            setCityField(worker,"destination",fixture.hotel.id());
            setCityField(worker,"routine",CityLifeState.Routine.SHOPPING);
            process.invoke(null,server,state,worker,cycle,now,plan);
            helper.assertTrue(worker.trip()==null&&worker.destination().equals(fixture.hotel.id())
                    &&worker.routine()==CityLifeState.Routine.SHOPPING&&worker.gold()==gold
                    &&shop.cash()==cash&&shop.totalWages()==wages&&shop.totalSales()==sales,
                    "A deferred shopping departure must not debit the wallet or pay wages at the old shop");

            setCityField(worker,"destination","");
            setCityField(worker,"routine",CityLifeState.Routine.COMMUTING);
            process.invoke(null,server,state,worker,cycle,now,plan);
            helper.assertTrue(worker.routine()==CityLifeState.Routine.WORKING&&worker.gold()>gold
                    &&shop.totalWages()>wages,"A settled commute still enters work and pays through the original employer");
            long paidGold=worker.gold(),paidWages=shop.totalWages();
            process.invoke(null,server,state,worker,cycle,now,plan);
            helper.assertTrue(worker.gold()==paidGold&&shop.totalWages()==paidWages,
                    "The same work cycle cannot pay twice");

            setCityField(worker,"routine",CityLifeState.Routine.SHOPPING);
            var foodBefore=shop.stock();
            helper.assertTrue(foodBefore.getOrDefault(CityLifeState.Good.BREAD,0)>=2,"The commissioned shop offers the original finite bread basket");
            process.invoke(null,server,state,worker,cycle,now,plan);
            helper.assertTrue(worker.routine()==CityLifeState.Routine.SHOPPING&&worker.gold()==paidGold-8
                    &&shop.totalSales()==sales+8&&shop.totalWages()==paidWages,
                    "A settled shopping routine at its own workplace uses the existing purchase rather than becoming work again");
            helper.assertTrue(shop.stock().get(CityLifeState.Good.BREAD)==foodBefore.get(CityLifeState.Good.BREAD)-2,
                    "The same settled civilian purchase consumes exactly two advertised bread from the shared shop ledger");
            var foodAfter=shop.stock();
            process.invoke(null,server,state,worker,cycle,now,plan);
            helper.assertTrue(worker.gold()==paidGold-8&&shop.totalSales()==sales+8,
                    "Repeated processing in one cycle cannot charge twice");
            helper.assertTrue(shop.stock().equals(foodAfter),"The original daily receipt also prevents stock replay");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void soldOutCivilianBooksAffordableAlternateAndPreservesFoodBudget(GameTestHelper helper)throws Exception{
        alternateShopping(helper,true,false);
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void soldOutCivilianWithoutAffordableAlternateRetainsWalletAndLocation(GameTestHelper helper)throws Exception{
        alternateShopping(helper,false,false);
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void scheduledShoppingSkipsSoldOutStoreAndPreservesFoodBudget(GameTestHelper helper)throws Exception{
        alternateShopping(helper,true,true);
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void scheduledShoppingWithoutAffordableStockDoesNotBookBlindTrip(GameTestHelper helper)throws Exception{
        alternateShopping(helper,false,true);
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void deferredNecessitiesRetrySkipsSoldOutStoreAndPreservesFoodBudget(GameTestHelper helper)throws Exception{
        alternateShopping(helper,true,false,true);
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void deferredNecessitiesRetryWithoutAffordableStockRetainsFunds(GameTestHelper helper)throws Exception{
        alternateShopping(helper,false,false,true);
    }
    private static void alternateShopping(GameTestHelper helper,boolean affordable,boolean scheduled)throws Exception{
        alternateShopping(helper,affordable,scheduled,false);
    }
    /** Declared finite stores and registered service routes exercise the real
     * scheduler and booking owner, not a physical passenger arrival. The
     * initial-appointment cases declare dayPart=2 without writing the clock.
     * Deferred controls declare before/due retry states without advancing it. */
    private static void alternateShopping(GameTestHelper helper,boolean affordable,boolean scheduled,boolean deferred)throws Exception{
        try(var fixture=new Fixture(helper,true,FacilityKind.SUPERMARKET,FacilityKind.RESTAURANT)){
            var level=fixture.level;var server=level.getServer();var state=fixture.state;
            var plan=InfrastructureServer.planFor(level).orElseThrow();
            var current=state.business(fixture.shop.id());
            String supermarket="f/0/0/supermarket/0",restaurant="f/0/0/restaurant/0";
            var first=state.business(supermarket);var second=state.business(restaurant);
            var worker=state.civilians().stream().filter(c->c.workplace().isEmpty()
                    &&c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.gold()>=13).findFirst().orElseThrow();
            helper.assertTrue(state.employ(worker.id(),fixture.shop.id()),"The original resident has an existing employer");
            helper.assertTrue(state.spendCivilian(worker.id(),worker.gold()-13),"Declare an exact funded thirteen-gold wallet through its owner");
            var stockField=current.getClass().getDeclaredField("stock");stockField.setAccessible(true);
            @SuppressWarnings("unchecked") var stock=(Map<CityLifeState.Good,Integer>)stockField.get(current);
            stock.put(CityLifeState.Good.BREAD,1);stock.put(CityLifeState.Good.APPLE,1);stock.put(CityLifeState.Good.BAKED_POTATO,0);
            long now=level.getGameTime(),cycle=CityLifeService.cycle(server);
            String origin=scheduled||deferred?fixture.hotel.id():fixture.shop.id();
            setCityField(worker,"location",origin);setCityField(worker,"routine",scheduled?CityLifeState.Routine.HOME:CityLifeState.Routine.SHOPPING);
            setCityField(worker,"destination",deferred?fixture.shop.id():"");setCityField(worker,"lastRoutineSlot",now/6_000);
            var transport=SocietyServices.state(server).transport();
            if(scheduled||deferred)transport.register(new TransportState.Route("shopping/sold_out",origin,fixture.shop.id(),TransportState.Mode.BUS,0,50,1,5,1,
                    TransportState.ServiceStatus.READY,"Declared cheap service to a sold-out shop",List.of()));
            transport.register(new TransportState.Route("shopping/too_expensive",origin,supermarket,TransportState.Mode.BUS,0,300,6,30,1,
                    TransportState.ServiceStatus.READY,"Declared shopping service fixture",List.of()));
            if(affordable)transport.register(new TransportState.Route("shopping/affordable",origin,restaurant,TransportState.Mode.BUS,0,450,5,45,1,
                    TransportState.ServiceStatus.READY,"Declared shopping service fixture",List.of()));
            long total=state.totalGold(),outflow=state.externalOutflow();
            var currentStock=current.stock();var firstStock=first.stock();var secondStock=second.stock();
            long currentSales=current.totalSales(),firstSales=first.totalSales(),secondSales=second.totalSales();
            if(scheduled){
                var schedule=CityLifeService.class.getDeclaredMethod("scheduleRoutine",net.minecraft.server.MinecraftServer.class,
                        CityLifeState.class,CityLifeState.Civilian.class,long.class,int.class);
                schedule.setAccessible(true);schedule.invoke(null,server,state,worker,cycle,2);
                helper.assertTrue(worker.routine()==CityLifeState.Routine.SHOPPING&&worker.location().equals(origin)
                        &&worker.trip()==null&&worker.destination().isEmpty()&&worker.gold()==13&&transport.trips().isEmpty()
                        &&state.totalGold()==total&&state.externalOutflow()==outflow,
                        "The actual appointment decision declares shopping at the current stop without booking the cheap sold-out destination");
            }
            var process=CityLifeService.class.getDeclaredMethod("processPerson",net.minecraft.server.MinecraftServer.class,
                    CityLifeState.class,CityLifeState.Civilian.class,long.class,long.class,InfrastructurePlan.class);
            process.setAccessible(true);
            if(deferred){
                // Explicitly declare the pending retry before its deadline.
                // Neither route selection nor purchasing may bypass this clock.
                setCityField(worker,"nextTravelTick",now+200);
                process.invoke(null,server,state,worker,cycle,now,plan);
                helper.assertTrue(worker.trip()==null&&worker.destination().equals(fixture.shop.id())
                        &&worker.location().equals(origin)&&worker.gold()==13&&transport.trips().isEmpty()
                        &&state.totalGold()==total&&state.externalOutflow()==outflow
                        &&current.stock().equals(currentStock)&&first.stock().equals(firstStock)&&second.stock().equals(secondStock),
                        "The original unpaid retail departure retains its state and wallet before its retry is due");
                setCityField(worker,"nextTravelTick",now);
            }
            process.invoke(null,server,state,worker,cycle,now,plan);
            if(affordable){
                var trip=worker.trip()==null?null:transport.trip(worker.trip());
                helper.assertTrue(trip!=null&&trip.purpose()==TransportState.Purpose.SHOP
                        &&trip.actor().equals(new TransportState.Actor(TransportState.ActorKind.CIVILIAN,worker.id()))
                        &&trip.origin().equals(origin)&&trip.destination().equals(restaurant)&&trip.paid()==5
                        &&worker.destination().equals(restaurant)&&worker.gold()==8&&transport.trips().size()==1
                        &&state.totalGold()==total-5&&state.externalOutflow()==outflow+5,
                        "The original ticket owner rejects the six-gold route, books only the five-gold alternate and retains the food budget");
            }else helper.assertTrue(worker.trip()==null&&worker.destination().isEmpty()&&worker.gold()==13
                        &&transport.trips().isEmpty()&&state.totalGold()==total&&state.externalOutflow()==outflow,
                        "No affordable alternate creates a ticket, destination, debit or fake food receipt");
            var tripId=worker.trip();long wallet=worker.gold(),money=state.totalGold();
            process.invoke(null,server,state,worker,cycle,now,plan);
            helper.assertTrue(java.util.Objects.equals(tripId,worker.trip())&&wallet==worker.gold()&&money==state.totalGold()
                    &&worker.location().equals(origin)&&worker.routine()==CityLifeState.Routine.SHOPPING
                    &&current.stock().equals(currentStock)&&first.stock().equals(firstStock)&&second.stock().equals(secondStock)
                    &&current.totalSales()==currentSales&&first.totalSales()==firstSales&&second.totalSales()==secondSales,
                    "Repeated same-tick scheduling cannot book twice, fabricate arrival, or consume stock before arrival");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void lateShoppingArrivalPurchasesBeforeRoutineChange(GameTestHelper helper)throws Exception{
        lateShoppingArrival(helper,false);
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void lateShoppingArrivalRechecksStockAndDoesNotReplay(GameTestHelper helper)throws Exception{
        lateShoppingArrival(helper,true);
    }
    /** Actual ticket booking and ordinary offscreen transport owner settlement.
     * Declared slot and transport clock inputs; not a physical passenger receipt. */
    private static void lateShoppingArrival(GameTestHelper helper,boolean soldOut)throws Exception{
        try(var fixture=new Fixture(helper,true)){
            var level=fixture.level;var server=level.getServer();var state=fixture.state;
            var plan=InfrastructureServer.planFor(level).orElseThrow();
            var transport=SocietyServices.state(server).transport();
            var shop=state.business(fixture.shop.id());
            var worker=state.civilians().stream().filter(c->c.workplace().isEmpty()
                    &&c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED&&c.gold()>=13).findFirst().orElseThrow();
            helper.assertTrue(state.employ(worker.id(),fixture.shop.id()),"The original worker has an employer");
            helper.assertTrue(state.spendCivilian(worker.id(),worker.gold()-13),"Declare a funded thirteen-gold wallet");
            long now=level.getGameTime(),cycle=CityLifeService.cycle(server),slot=now/6_000;
            setCityField(worker,"location",fixture.hotel.id());setCityField(worker,"routine",CityLifeState.Routine.SHOPPING);
            setCityField(worker,"lastRoutineSlot",slot-1);setCityField(worker,"nextTravelTick",0L);
            var route=new TransportState.Route("shopping/late_arrival",fixture.hotel.id(),fixture.shop.id(),
                    TransportState.Mode.BUS,0,300,5,30,1,TransportState.ServiceStatus.READY,"Declared late shopping route",List.of());
            transport.register(route);
            var travel=CityLifeService.class.getDeclaredMethod("travel",net.minecraft.server.MinecraftServer.class,
                    CityLifeState.class,CityLifeState.Civilian.class,String.class);travel.setAccessible(true);
            var settle=CityLifeService.class.getDeclaredMethod("settleRoutineTrip",net.minecraft.server.MinecraftServer.class,
                    CityLifeState.class,CityLifeState.Civilian.class,InfrastructurePlan.class,long.class,long.class);settle.setAccessible(true);
            long total=state.totalGold(),outflow=state.externalOutflow(),sales=shop.totalSales(),cash=shop.cash();
            travel.invoke(null,server,state,worker,fixture.shop.id());
            var ticket=worker.trip()==null?null:transport.trip(worker.trip());
            helper.assertTrue(ticket!=null&&ticket.purpose()==TransportState.Purpose.SHOP&&ticket.paid()==5
                    &&worker.gold()==8&&!ticket.terminal()&&state.totalGold()==total-5&&state.externalOutflow()==outflow+5,
                    "The original booking owner collects only the declared five-gold fare");
            var before=shop.stock();
            helper.assertTrue(before.getOrDefault(CityLifeState.Good.BREAD,0)>=2,"Finite bread is initially available");
            settle.invoke(null,server,state,worker,plan,cycle,slot);
            helper.assertTrue(ticket.id().equals(worker.trip())&&worker.location().equals(fixture.hotel.id())
                    &&shop.stock().equals(before)&&shop.totalSales()==sales&&worker.gold()==8,
                    "A stale routine alone cannot purchase while the exact ticket remains active");
            if(soldOut){
                var field=shop.getClass().getDeclaredField("stock");field.setAccessible(true);
                @SuppressWarnings("unchecked") var stock=(Map<CityLifeState.Good,Integer>)field.get(shop);
                stock.put(CityLifeState.Good.BREAD,1);stock.put(CityLifeState.Good.APPLE,1);stock.put(CityLifeState.Good.BAKED_POTATO,0);
            }
            var arrivalStock=shop.stock();
            transport.advanceOffscreen(ticket.id(),Math.max(ticket.departureCycle(),ticket.lastCycle())+route.duration());
            helper.assertTrue(transport.trip(ticket.id()).status()==TransportState.Status.ARRIVED,"The original offscreen transport owner settles the declared route");
            settle.invoke(null,server,state,worker,plan,cycle,slot);
            helper.assertTrue(worker.trip()==null&&worker.destination().isEmpty()&&worker.location().equals(fixture.shop.id())
                    &&worker.routine()==CityLifeState.Routine.SHOPPING&&state.totalGold()==total-5&&state.externalOutflow()==outflow+5,
                    "Arrival settles the actual location before a new routine and conserves funds");
            if(soldOut)helper.assertTrue(worker.gold()==8&&shop.stock().equals(arrivalStock)&&shop.totalSales()==sales&&shop.cash()==cash,
                    "A shortage arising during the paid trip denies the basket without a second debit");
            else helper.assertTrue(worker.gold()==0&&shop.stock().get(CityLifeState.Good.BREAD)==arrivalStock.get(CityLifeState.Good.BREAD)-2
                    &&shop.totalSales()==sales+8&&shop.cash()==cash+8,"Late arrival purchases exactly one available finite basket");
            long afterGold=worker.gold(),afterCash=shop.cash(),afterSales=shop.totalSales();var afterStock=shop.stock();
            settle.invoke(null,server,state,worker,plan,cycle,slot);
            helper.assertTrue(worker.gold()==afterGold&&shop.cash()==afterCash&&shop.totalSales()==afterSales&&shop.stock().equals(afterStock),
                    "Repeating arrival handling without an active ticket cannot replay the sale");
            var schedule=CityLifeService.class.getDeclaredMethod("scheduleRoutine",net.minecraft.server.MinecraftServer.class,
                    CityLifeState.class,CityLifeState.Civilian.class,long.class,int.class);schedule.setAccessible(true);
            schedule.invoke(null,server,state,worker,cycle,3);
            helper.assertTrue(worker.routine()==CityLifeState.Routine.HOME&&shop.stock().equals(afterStock)&&shop.totalSales()==afterSales,
                    "The original next home routine can proceed without undoing or replaying the arrival purchase");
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

    @GameTest(template="empty",batch="huntersgates_citylife_ready_views",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+260)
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

    @GameTest(template="empty",batch="huntersgates_citylife_hidden_views",timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+260)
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
        var required=new ArrayList<net.minecraft.world.level.ChunkPos>();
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
                    var chunk=new net.minecraft.world.level.ChunkPos(x,z);required.add(chunk);
                    if(!fixture.level.getForcedChunks().contains(chunk.toLong())){fixture.level.setChunkForced(x,z,true);forced.add(chunk);}
                }
            observer.player.setPos(Vec3.atBottomCenterOf(fixture.apartment.entrance()));fixture.level.addNewPlayer(observer.player);
            long preparationStarted=System.nanoTime();
            java.util.function.BooleanSupplier residenceReady=()->required.stream().allMatch(chunk->fixture.level.areEntitiesLoaded(chunk.toLong())
                    &&fixture.level.isPositionEntityTicking(new BlockPos(chunk.getMiddleBlockX(),81,chunk.getMiddleBlockZ())));
            // Preserve both setup contracts: the original 240 unready polls with
            // at most 50 ms of native completion work per poll, and the shared
            // 30-second preparation bound. The 20 gameplay ticks start only
            // after the unchanged native entity-loading predicates are true.
            NativeFixtureReadiness.run(helper,"native_residence",()->{
                if(residenceReady.getAsBoolean())return true;
                helper.assertTrue(++ticks[0]<240,"The explicit residence fixture must finish native entity IO and enter ticking status; polls="+ticks[0]
                        +", wallMillis="+(System.nanoTime()-preparationStarted)/1_000_000L+", pending="+required.stream()
                        .filter(chunk->!fixture.level.areEntitiesLoaded(chunk.toLong())
                                ||!fixture.level.isPositionEntityTicking(new BlockPos(chunk.getMiddleBlockX(),81,chunk.getMiddleBlockZ())))
                        .map(chunk->chunk+"/forced="+fixture.level.getForcedChunks().contains(chunk.toLong())
                                +"/loaded="+fixture.level.areEntitiesLoaded(chunk.toLong())
                                +"/ticking="+fixture.level.isPositionEntityTicking(new BlockPos(chunk.getMiddleBlockX(),81,chunk.getMiddleBlockZ()))).toList());
                long sliceEnd=System.nanoTime()+50_000_000L;
                fixture.level.getServer().managedBlock(()->residenceReady.getAsBoolean()||System.nanoTime()>=sliceEnd);
                return false;
            },20,()->{
                if(done[0])return;
                try{assertion.check(fixture,observer);cleanup.run();helper.succeed();}
                catch(Exception|Error error){cleanup.run();if(error instanceof Error fatal)throw fatal;throw new RuntimeException(error);}
            },cleanup,()->NativeFixtureReadiness.describe(fixture.level,required.stream().map(net.minecraft.world.level.ChunkPos::toLong).toList(),81,preparationStarted));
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
                com.huntersandgates.citylife.ForgePresentation.tick(smithBody);
                helper.assertTrue(sequences.containsKey(smithBody),"A native swing and sound/particle presentation leave a bounded continuation");
                smithBody.setPos(Vec3.atBottomCenterOf(fixture.hotel.entrance()));
                com.huntersandgates.citylife.ForgePresentation.tick(smithBody);
                helper.assertTrue(!sequences.containsKey(smithBody),"Leaving the actual workshop cancels remaining visual swings");
                var restored=(SocietyServicesCarrier)(Object)load(fixture.data.save(new CompoundTag(),fixture.level.registryAccess()),fixture.level.registryAccess());
                helper.assertTrue(restored.hg$getServices().cityLife().property(workshop).owner().id().equals(worker.id())
                        &&restored.hg$getServices().cityLife().business(workshop).stock().equals(business.stock())
                        &&restored.hg$getServices().commerce().lots().stream().filter(l->l.status==com.huntersandgates.society.commerce.CommerceState.LotStatus.FIXED_PRICE).count()==2,
                        "Private deed, remaining finite supply and original products survive native save/load");
            }finally{if(smithBody!=null)smithBody.discard();fixture.data.allHunterProfiles().remove(smith);}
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
        final String municipalUtilityTemplate;
        final boolean municipalOreSupplier;
        final String municipalSupplierTemplate;
        InfrastructurePlan.Facility home,training,workshop,hotel,shop,hospital,apartment,police,school;
        Fixture(GameTestHelper helper,boolean facilities)throws Exception{this(helper,facilities,new FacilityKind[0]);}
        Fixture(GameTestHelper helper,boolean facilities,FacilityKind...additional)throws Exception{this(helper,facilities,false,additional);}
        Fixture(GameTestHelper helper,boolean facilities,boolean municipalPowerPilot,FacilityKind...additional)throws Exception{
            this(helper,facilities,municipalPowerPilot?InfrastructurePlan.POWER_TEMPLATE_POLICY:InfrastructurePlan.TEMPLATE_POLICY,additional);
        }
        Fixture(GameTestHelper helper,boolean facilities,String municipalUtilityTemplate,FacilityKind...additional)throws Exception{
            this(helper,facilities,municipalUtilityTemplate,false,additional);
        }
        Fixture(GameTestHelper helper,boolean facilities,String municipalUtilityTemplate,boolean municipalOreSupplier,FacilityKind...additional)throws Exception{
            this(helper,facilities,municipalUtilityTemplate,municipalOreSupplier?InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY:InfrastructurePlan.REPAIR_SUPPLIER_TEMPLATE_POLICY,additional);
        }
        Fixture(GameTestHelper helper,boolean facilities,String municipalUtilityTemplate,String supplierTemplate,FacilityKind...additional)throws Exception{
            this(helper,facilities,municipalUtilityTemplate,supplierTemplate,null,additional);
        }
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper,boolean facilities,String municipalUtilityTemplate,String supplierTemplate,BlockPos declaredFixtureOrigin,FacilityKind...additional)throws Exception{
            this.municipalUtilityTemplate=municipalUtilityTemplate;this.municipalSupplierTemplate=supplierTemplate;
            this.municipalOreSupplier=!InfrastructurePlan.REPAIR_SUPPLIER_TEMPLATE_POLICY.equals(supplierTemplate);
            level=helper.getLevel();data=HunterSocietySavedData.get(level);carrier=(SocietyServicesCarrier)(Object)data;
            previous=carrier.hg$getServices();quarantine=carrier.hg$getQuarantinedServices();carrier.hg$setServices(new SocietyServicesState());carrier.hg$setQuarantinedServices(null);
            state=SocietyServices.state(level.getServer()).cityLife();
            var field=InfrastructureServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);active=(Map<ServerLevel,InfrastructureSavedData>)field.get(null);oldInfrastructure=active.remove(level);
            if(!facilities)return;
            int x=100_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getX(),1_000)*512;
            int z=100_000+Math.floorMod(helper.absolutePos(BlockPos.ZERO).getZ(),1_000)*512;
            if(declaredFixtureOrigin!=null){x=declaredFixtureOrigin.getX();z=declaredFixtureOrigin.getZ();}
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
            return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(java.util.Locale.ROOT)+"/0",new SiteKey(0,0),kind,footprint,80,Direction.NORTH,com.huntersandgates.city.infrastructure.MunicipalPowerFixtures.supported(kind)?municipalUtilityTemplate:
                    kind==FacilityKind.WORKSHOP&&(InfrastructurePlan.PROCUREMENT_TEMPLATE_POLICY.equals(municipalUtilityTemplate)||InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY.equals(municipalUtilityTemplate))?municipalSupplierTemplate:InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,footprint,80));}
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
