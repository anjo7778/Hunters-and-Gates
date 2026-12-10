package com.huntersandgates.citylife;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.destruction.DestructionCityBridge;
import com.huntersandgates.destruction.DestructionService;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Common-safe event boundary. Optional Society classes are called only after the explicit runtime guard. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class CityLifeEvents {
    private CityLifeEvents() {}
    private static boolean available(){return ModList.get().isLoaded("hunter_society");}
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void incoming(LivingIncomingDamageEvent event){
        if(!available()||!(event.getEntity().level() instanceof ServerLevel))return;
        if(!TrainingService.allowedTarget(event.getSource().getEntity(),event.getEntity())){event.setCanceled(true);return;}
        TrainingService.beforeHit(event.getEntity(),event.getSource().getEntity());
        if(event.getEntity() instanceof ServerPlayer player&&TrainingService.active(player)&&event.getAmount()>=player.getHealth()-1){
            event.setCanceled(true);TrainingService.stop(player,false,"Safety stop: lethal hit intercepted");
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damage(LivingDamageEvent.Post event){
        if(!available()||!(event.getEntity().level() instanceof ServerLevel level))return;
        TrainingService.observedHit(event.getEntity(),event.getSource().getEntity(),event.getNewDamage());
        if(!CityWorkCargoRecovery.deferLethalDamage(event.getEntity()))CityLifeService.injured(level,event.getEntity());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void died(LivingDeathEvent event){
        if(!available()||!(event.getEntity().level() instanceof ServerLevel level))return;
        if(event.getEntity().getPersistentData().getBoolean(TrainingService.SIMULATION)){
            event.setCanceled(true);TrainingService.defeated(event.getEntity());return;
        }
        // Carried municipal material waits for the final cancellation state.
        // Ordinary damage still updates health in LivingDamageEvent.Post.
        if(!CityWorkCargoRecovery.observeDeath(event))CityLifeService.injured(level,event.getEntity());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void drops(LivingDropsEvent event){
        if(event.getEntity().getPersistentData().getBoolean(TrainingService.SIMULATION)){event.getDrops().clear();event.setCanceled(true);}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void experience(LivingExperienceDropEvent event){
        if(event.getEntity().getPersistentData().getBoolean(TrainingService.SIMULATION)){event.setDroppedExperience(0);event.setCanceled(true);}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void heal(LivingHealEvent event){
        if(available()&&!TrainingService.healingAllowed(event.getEntity()))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void grief(EntityMobGriefingEvent event){
        if(event.getEntity()!=null&&(event.getEntity().getPersistentData().getBoolean(TrainingService.SIMULATION)||TrainingService.active(event.getEntity())))event.setCanGrief(false);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void effect(MobEffectEvent.Applicable event){
        if(available()&&event.getEffectSource()!=event.getEntity()&&!TrainingService.allowedTarget(event.getEffectSource(),event.getEntity()))event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void effectAdded(MobEffectEvent.Added event){
        if(available())TrainingService.inducedEffect(event.getEntity(),event.getEffectSource(),event.getEffectInstance());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void breakBlock(BlockEvent.BreakEvent event){
        if(!available()||!(event.getPlayer() instanceof ServerPlayer player))return;
        if(TrainingService.active(player)||TrainingService.blocksAt(player.serverLevel(),event.getPos())||!CityLifeService.mayUse(player,event.getPos(),true))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void placeBlock(BlockEvent.EntityPlaceEvent event){
        if(!available()||!(event.getEntity() instanceof ServerPlayer player))return;
        if(TrainingService.active(player)||TrainingService.blocksAt(player.serverLevel(),event.getPos())){
            event.setCanceled(true);return;
        }
        if(!CityLifeService.mayUse(player,event.getPos(),true)&&!MunicipalStorageRecovery.permits(player,event))
            event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void explosion(ExplosionEvent.Detonate event){
        if(!available()||!(event.getLevel() instanceof ServerLevel level))return;
        var source=event.getExplosion().getIndirectSourceEntity();
        if(TrainingService.active(source)||TrainingService.blocksAt(level,net.minecraft.core.BlockPos.containing(event.getExplosion().center()))){
            event.getAffectedBlocks().clear();event.getAffectedEntities().removeIf(e->!TrainingService.allowedTarget(source,e));
        }else event.getAffectedBlocks().removeIf(pos->TrainingService.blocksAt(level,pos));
        var plan=InfrastructureServer.planFor(level).orElse(null);var state=CityLifeService.state(level.getServer());
        if(plan!=null&&state!=null)event.getAffectedBlocks().removeIf(pos->{
            var facility=plan.at(pos.getX(),pos.getY(),pos.getZ()).orElse(null);var property=facility==null?null:state.property(facility.id());
            return property!=null&&(property.owner().kind()!=CityLifeState.OwnerKind.PUBLIC||property.renter()!=null);
        });
        CityReconstruction.observe(level,DestructionCityBridge.legacyObservationCandidates(
                level,event.getAffectedBlocks(),pos->DestructionService.excludesLegacyRepair(level,pos)));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.RightClickBlock event){
        if(!available()||!(event.getEntity() instanceof ServerPlayer player))return;
        if(!CityLifeService.mayUse(player,event.getPos(),false)){event.setCanceled(true);player.displayClientMessage(Component.literal("This property requires its owner's keycard or permission."),true);return;}
        var level=player.serverLevel();var pos=event.getPos();
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var city=CityLifeService.state(level.getServer());
        if(MunicipalSupplyIntake.managedLocker(level,city,plan,pos)){
            event.setCanceled(true);
            var regional=plan.at(pos.getX(),pos.getY(),pos.getZ()).filter(f->f.regionalRecoveryDonor()
                    &&MunicipalRepairSupply.locker(f).equals(pos)).orElse(null);
            if(regional!=null){
                if(event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND&&player.isShiftKeyDown()){
                    var result=MunicipalRegionalProduction.contribute(player,regional.id());
                    player.displayClientMessage(Component.literal(result.message()),true);
                }else player.displayClientMessage(Component.literal("Regional reserve: crouch-use with ordinary recipe inputs to contribute the exact missing material for current replacement hardware. Furnaces and lecterns require the original regional manufacturing station."),true);
                return;
            }
            var source=plan.at(pos.getX(),pos.getY(),pos.getZ()).filter(f->f.municipalRepairSupplier()&&MunicipalRepairSupply.locker(f).equals(pos)).orElse(null);
            if(source!=null&&source.municipalWorkshopAssetRepair()&&city!=null
                    &&MunicipalWorkshopAssets.terminalRecoveryPending(level,city,source)){
                if(event.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND&&player.isShiftKeyDown()){
                    var result=MunicipalSupplyIntake.recoverTerminalStock(player,source.id());
                    player.displayClientMessage(Component.literal(result.message()),true);
                }else player.displayClientMessage(Component.literal("Terminal damaged: crouch-use this stock barrel with the current needed plain hardware or the exact missing ingredient that completes its workshop recipe. Unrelated materials are refused."),true);
            }else player.displayClientMessage(Component.literal("Municipal stock: use the public supplier terminal to sell needed materials."),true);
            return;
        }
        var regionalMachine=plan==null?null:plan.at(pos.getX(),pos.getY(),pos.getZ())
                .filter(f->com.huntersandgates.city.infrastructure.MunicipalRegionalSmelter.cell(f,pos)).orElse(null);
        if(regionalMachine!=null&&(city==null||city.property(regionalMachine.id())==null
                ||city.property(regionalMachine.id()).owner().equals(CityLifeState.Owner.publicOwner(regionalMachine.countryId())))){
            event.setCanceled(true);player.displayClientMessage(Component.literal("Regional public furnace: contribute current needed raw inputs at its reserve locker."),true);return;
        }
        if(MunicipalPowerService.bound(city,plan)&&plan.at(pos.getX(),pos.getY(),pos.getZ()).filter(f->f.municipalOreSupplier()
                &&pos.equals(com.huntersandgates.city.infrastructure.MunicipalOreYard.furnace(f))
                &&city.property(f.id())!=null&&city.property(f.id()).owner().equals(CityLifeState.Owner.publicOwner(f.countryId()))).isPresent()){
            event.setCanceled(true);player.displayClientMessage(Component.literal(MunicipalSupplyIntake.enabled(plan)
                    ?"Municipal furnace: use the public supplier terminal.":"Municipal furnace: use its public supplier barrel for material deliveries."),true);return;
        }
        if(level.hasChunkAt(pos)){
            var block=level.getBlockState(pos);
            if(block.is(net.minecraft.world.level.block.Blocks.CAULDRON)||block.is(net.minecraft.world.level.block.Blocks.WATER_CAULDRON))
                MunicipalWaterService.invalidateThreatened(level,CityLifeService.state(level.getServer()),InfrastructureServer.planFor(level).orElse(null),java.util.List.of(pos));
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void mount(EntityMountEvent event){
        if(available()&&event.isMounting()&&event.getLevel() instanceof ServerLevel level
                &&!CityLifeService.mayBoardRoadVehicle(level,event.getEntityMounting(),event.getEntityBeingMounted()))
            event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void joined(EntityJoinLevelEvent event){
        if(!available()||!(event.getLevel() instanceof ServerLevel level))return;
        CityLifeService.joined(level,event.getEntity());
        if(event.getEntity() instanceof LivingEntity living)TrainingService.joined(living);
        else TrainingService.contain(event.getEntity());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void leaving(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event){
        if(available()&&event.getLevel() instanceof ServerLevel level)CityLifeService.leaving(level,event.getEntity());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void beforeEntityTick(EntityTickEvent.Pre event){
        if(available())CityWorksiteSleep.beforeTick(event.getEntity());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void entityTick(EntityTickEvent.Post event){
        if(available()&&!event.getEntity().level().isClientSide){
            if(event.getEntity().level() instanceof ServerLevel level)
                CityWorkCargoRecovery.flush(level,CityLifeService.state(level.getServer()));
            TrainingService.contain(event.getEntity());CityLifeService.tickPhysical(event.getEntity());
            if(event.getEntity() instanceof net.solocraft.entity.HunterEntity hunter){
                HunterCityTravel.tickPhysical(hunter);ForgePresentation.tick(hunter);
            }
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(available()&&event.getEntity() instanceof ServerPlayer player){CityPropertyAccess.forget(player);CityMedicalResponse.logout(player);if(TrainingService.active(player))TrainingService.stop(player,false,"Participant disconnected");}
    }
    @SubscribeEvent public static void playerTick(PlayerTickEvent.Post event){
        if(available()&&event.getEntity() instanceof ServerPlayer player){CityPropertyAccess.enforce(player);CityMedicalResponse.tick(player);}
    }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event){if(available()){CityWorkCargoRecovery.stopped(event.getServer());CityLifeService.stopped(event.getServer());ForgePresentation.stopped(event.getServer());}}
}
