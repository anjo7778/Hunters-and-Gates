package com.huntersandgates.immersion;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.monster.MonsterTerrain;
import com.huntersandgates.power.PowerCombat;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.gate.GateAccessService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.gate.GateOperationsManager;
import com.nexshey.huntersociety.guild.GuildStorageManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildSavedData;

/** Fail-closed bridge: native encounters and actual original item entities own all loot.
 * Never grants a dungeon entrance, synthesizes loot, opens reward chests or alters player raids. */
public final class NativeDungeonMaterialWork {
    private static final String PROOF="huntersgates:dungeon_material_proof";
    private static final String EXACT="exact";
    private record Walk(UUID item,UUID instance,Path path,long started){}
    private static final Map<HunterEntity,Walk> WALKS=new WeakHashMap<>();
    private record Mining(UUID instance,com.huntersandgates.equipment.GateDepositPlan.Placement placement,
                          ItemStack tool,long started,long checked,int work){}
    private record OreWalk(UUID instance,com.huntersandgates.equipment.GateDepositPlan.Placement placement,
                           ItemStack tool,Path path,long started){}
    private static final Map<HunterEntity,Mining> MINING=new WeakHashMap<>();
    private static final Map<HunterEntity,OreWalk> ORE_WALKS=new WeakHashMap<>();
    private static final java.util.Set<HunterEntity> SETTLING=new java.util.HashSet<>();
    /** Idle actors keep their old cadence; only active local work checks more often. */
    public static int workCadence(HunterEntity hunter){
        return MINING.containsKey(hunter)?5:ORE_WALKS.containsKey(hunter)?10:40;
    }
    private static final class Budget {
        long tick=Long.MIN_VALUE;int used;
        boolean take(long now){
            if(tick!=now){tick=now;used=0;}
            if(used>=2)return false;
            used++;return true;
        }
    }
    private static final Map<MinecraftServer,Budget> BUDGETS=new WeakHashMap<>();
    public static final TagKey<Item> MATERIALS=TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"dungeon_materials"));
    private NativeDungeonMaterialWork(){}

    private static GuildData guildFor(HunterSocietySavedData data,ServerLevel level,UUID participant){
        var server=level.getServer();
        if(data.getPlayerProfile(participant)!=null||server.getPlayerList().getPlayer(participant)!=null)return null;
        var p=data.getHunterProfile(participant);
        if(p==null||p.canonical||p.slrGuildId==null||p.status!=HunterLifeStatus.ACTIVE)return null;
        var guild=GuildSavedData.get(server.overworld()).getGuild(p.slrGuildId);
        return NativeMiningWork.autonomousGuild(server,data,guild)&&guild.getHunter(participant)!=null?guild:null;
    }

    /** Read-only native roster proof. Does not infer party ownership from names or proximity. */
    public static UUID guildForInstance(ServerLevel level,UUID instanceId){
        if(level==null||instanceId==null||level.dimension().equals(Level.OVERWORLD)
                ||!level.getServer().isSameThread())return null;
        var data=SocietyServices.nativeData(level.getServer());
        if(ProfessionDutyService.existingServices(data)==null)return null;
        var instance=DungeonInstanceSavedData.get(level).getInstance(instanceId).orElse(null);
        if(instance==null||!level.dimension().equals(instance.dimension()))return null;
        return DungeonMaterialPolicy.unanimousGuild(instance.participants(),id->{
            var guild=guildFor(data,level,id);return guild==null?null:guild.id;
        });
    }

    /** Resolve a currently loaded public, native guild claim with the actual dungeon-instance link. */
    private static CompoundTag claim(ServerLevel level,UUID instance,UUID guildId){
        if(guildId==null)return null;
        var server=level.getServer();var data=SocietyServices.nativeData(server);
        var guild=GuildSavedData.get(server.overworld()).getGuild(guildId);
        if(!NativeMiningWork.autonomousGuild(server,data,guild))return null;
        CompoundTag result=null;
        for(var op:data.allGateMiningOperations().stream().limit(128).toList()){
            if(op==null||!guildId.equals(op.guildId)||op.gateId==null)continue;
            var gate=server.overworld().getEntity(op.gateId);
            if(gate==null||gate.isRemoved()||!instance.toString().equals(
                    gate.getPersistentData().getString("slr_datapack_gate_instance"))
                    ||!GateOperationsManager.isOwnedBy(gate,guild)||!GateAccessService.autonomousAccess(server,gate)
                    ||TournamentService.protectedEntity(gate))continue;
            if(result!=null)return null; // ambiguous native instance association
            result=new CompoundTag();result.putUUID("instance",instance);result.putUUID("gate",op.gateId);
            result.putUUID("guild",guildId);result.putLong("claim",op.claimedAtTick);
        }
        return result;
    }
    private static boolean current(ServerLevel level,CompoundTag proof,boolean completed){
        if(!proof.hasUUID("instance")||!proof.hasUUID("gate")||!proof.hasUUID("guild")
                ||!proof.contains("claim"))return false;
        UUID id=proof.getUUID("instance"),guild=proof.getUUID("guild");
        var instance=DungeonInstanceSavedData.get(level).getInstance(id).orElse(null);
        if(instance==null||completed&&!instance.completed()||!guild.equals(guildForInstance(level,id)))return false;
        var now=claim(level,id,guild);
        return now!=null&&now.getUUID("gate").equals(proof.getUUID("gate"))
                &&now.getLong("claim")==proof.getLong("claim");
    }
    private static boolean inside(ServerLevel level,UUID instanceId,net.minecraft.world.entity.Entity body){
        return inside(level,instanceId,body.blockPosition());
    }
    private static boolean inside(ServerLevel level,UUID instanceId,BlockPos pos){
        var instance=DungeonInstanceSavedData.get(level).getInstance(instanceId).orElse(null);
        if(instance==null)return false;
        return instance.rooms().stream().anyMatch(room->{
            var bounds=room.bounds();var min=bounds.min();
            return pos.getX()>=min.getX()&&(long)pos.getX()< (long)min.getX()+bounds.sizeX()
                    &&pos.getY()>=min.getY()&&(long)pos.getY()< (long)min.getY()+bounds.sizeY()
                    &&pos.getZ()>=min.getZ()&&(long)pos.getZ()< (long)min.getZ()+bounds.sizeZ();
        });
    }
    public static boolean material(ItemStack stack){
        if(stack.isEmpty()||stack.getCount()>stack.getMaxStackSize()||stack.getCount()>64)return false;
        if(stack.is(MATERIALS))return true;
        int rank=GuildStorageManager.crystalRank(stack);
        if(rank<1||rank>9)return false;
        var crystal=GuildStorageManager.crystalForRank(rank);
        return crystal!=null&&stack.is(crystal);
    }

    /** At the actual native encounter observer's entry, while the mob is still tracked. */
    public static void beforeNativeDeath(LivingDeathEvent event){
        var mob=event.getEntity();
        mob.getPersistentData().remove(PROOF);
        if(event.isCanceled()||!(mob.level() instanceof ServerLevel level)
                ||!(event.getSource().getEntity() instanceof HunterEntity killer)
                ||killer.level()!=level||TournamentService.protectedEntity(mob))return;
        try{
            UUID id=UUID.fromString(mob.getPersistentData().getString("slr_dungeon_instance"));
            var instance=DungeonInstanceSavedData.get(level).getInstance(id).orElse(null);
            String encounter=mob.getPersistentData().getString("slr_dungeon_encounter");
            if(instance==null||instance.completed()||instance.encounter(encounter)
                    .filter(e->e.trackedMobs().contains(mob.getUUID())).isEmpty())return;
            var data=SocietyServices.nativeData(level.getServer());
            var profile=HunterPresenceManager.profileFor(data,killer);
            if(profile==null||profile.hunterId==null||!killer.getUUID().equals(profile.presenceEntityId)
                    ||!instance.participants().contains(profile.hunterId)
                    ||!HunterPresenceManager.isSocietyCombatant(killer)||!inside(level,id,mob))return;
            UUID guild=guildForInstance(level,id);
            if(guild==null||!guild.equals(profile.slrGuildId))return;
            var proof=claim(level,id,guild);if(proof!=null)mob.getPersistentData().put(PROOF,proof);
        }catch(IllegalArgumentException malformed){/* No native provenance. */}
    }

    /** Mark only actual vanilla/NeoForge drop entities from that observed native death.
     * Keep exact original components and count so item merging or mutation invalidates admission. */
    public static void observeDrops(LivingDropsEvent event){
        if(event.isCanceled()||!(event.getEntity().level() instanceof ServerLevel level)
                ||!event.getEntity().getPersistentData().contains(PROOF))return;
        var proof=event.getEntity().getPersistentData().getCompound(PROOF);
        event.getEntity().getPersistentData().remove(PROOF);
        if(!current(level,proof,false))return;
        for(var drop:event.getDrops()){
            var stack=drop.getItem();
            if(!material(stack)||hasAssignedOwner(drop))continue;
            var exact=(CompoundTag)stack.save(level.registryAccess());
            if(exact.toString().length()>65_536)continue;
            var record=proof.copy();record.put(EXACT,exact);drop.getPersistentData().put(PROOF,record);
        }
    }
    private static boolean hasAssignedOwner(ItemEntity drop){
        var saved=drop.saveWithoutId(new CompoundTag());
        return saved.contains("Owner")||saved.contains("Thrower");
    }

    /** A real licensed local collector must already be present in the native cleared room.
     * Never teleport, recruit into combat, or cross a player/foreign guild's loot boundary. */
    public static UUID collectionOwner(HunterEntity collector,ItemEntity drop){
        return workTarget(collector,drop,DungeonMaterialPolicy.PICKUP_RANGE);
    }
    private static UUID workTarget(HunterEntity collector,ItemEntity drop,int range){
        if(collector==null||drop==null||!(collector.level() instanceof ServerLevel level)
                ||drop.level()!=level||level.dimension().equals(Level.OVERWORLD)
                ||!level.getServer().isSameThread()||collector.isRemoved()
                ||!collector.isAlive()||collector.getTarget()!=null||collector.isOnFire()||collector.isPassenger()
                ||collector.getLastDamageSource()!=null||collector.isInWater()
                ||drop.isRemoved()||!DungeonMaterialPolicy.within(collector.distanceToSqr(drop),range)||!collector.hasLineOfSight(drop)
                ||hasAssignedOwner(drop)||!material(drop.getItem())
                ||!drop.getPersistentData().contains(PROOF))return null;
        var proof=drop.getPersistentData().getCompound(PROOF);
        if(!current(level,proof,true)||!proof.getCompound(EXACT).equals(drop.getItem().save(level.registryAccess())))return null;
        UUID instanceId=proof.getUUID("instance"),guildId=proof.getUUID("guild");
        var instance=DungeonInstanceSavedData.get(level).getInstance(instanceId).orElse(null);
        var data=SocietyServices.nativeData(level.getServer());var services=ProfessionDutyService.existingServices(data);
        var profile=HunterPresenceManager.profileFor(data,collector);
        if(instance==null||services==null||profile==null||profile.hunterId==null||profile.canonical
                ||profile.status!=HunterLifeStatus.ACTIVE||profile.retirementRequested||profile.injuryDaysRemaining>0
                ||!collector.getUUID().equals(profile.presenceEntityId)||!guildId.equals(profile.slrGuildId)
                ||!instance.participants().contains(profile.hunterId)
                ||!HunterPresenceManager.isSocietyCombatant(collector)||TournamentService.protectedEntity(collector)
                ||CommerceService.securityReserved(profile.hunterId)
                ||profile.hasActivePublicContractReservation(level.getServer().overworld().getGameTime())
                ||!inside(level,instanceId,collector)||!inside(level,instanceId,drop)
                ||level.getEntity(drop.getUUID())!=drop)return null;
        var person=services.life().person(profile.hunterId);
        if(person==null||person.career()!=LifeState.Career.MATERIAL_COLLECTOR
                ||ProfessionDutyService.publicDuty(services,profile.hunterId)!=ProfessionDutyService.Duty.GATE_RESOURCES
                ||!services.life().canRecordProfessionalWork(profile.hunterId,data.getSimulationCycle()))return null;
        var journey=services.cityLife().hunterJourney(profile.hunterId);
        if(journey!=null&&!journey.terminal())return null;
        return guildId;
    }

    private static final int ORE_REACH=3;
    private static boolean readyMiner(HunterEntity miner,ServerLevel level){
        if(miner==null||miner.level()!=level||!level.getServer().isSameThread()
                ||!miner.isAlive()||miner.isRemoved()||miner.isNoAi()||!miner.onGround()
                ||miner.getTarget()!=null||miner.isOnFire()||miner.isPassenger()
                ||miner.getLastDamageSource()!=null||miner.isInWater()
                ||!HunterPresenceManager.isSocietyCombatant(miner)
                ||TournamentService.protectedEntity(miner)
                ||!miner.getMainHandItem().is(net.minecraft.tags.ItemTags.PICKAXES)
                ||!level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING))return false;
        return true;
    }

    /** Same actual native claim, unanimous roster, assigned crew and local licensed body.
     * No caller-supplied guild, rank, tool or loot can authorize extraction. */
    private static UUID oreTarget(HunterEntity miner,UUID id,com.huntersandgates.equipment.GateDepositPlan.Placement placement){
        if(miner==null||id==null||placement==null||!(miner.level() instanceof ServerLevel level)
                ||!readyMiner(miner,level))return null;
        var server=level.getServer();var data=SocietyServices.nativeData(server);
        var services=ProfessionDutyService.existingServices(data);
        var profile=HunterPresenceManager.profileFor(data,miner);
        if(services==null||profile==null||profile.hunterId==null||profile.canonical
                ||profile.status!=HunterLifeStatus.ACTIVE||profile.retirementRequested||profile.injuryDaysRemaining>0
                ||!miner.getUUID().equals(profile.presenceEntityId)||profile.slrGuildId==null
                ||CommerceService.securityReserved(profile.hunterId)
                ||profile.hasActivePublicContractReservation(server.overworld().getGameTime()))return null;
        var person=services.life().person(profile.hunterId);
        if(person==null||person.career()!=LifeState.Career.GATE_MINER
                ||ProfessionDutyService.publicDuty(services,profile.hunterId)!=ProfessionDutyService.Duty.GATE_RESOURCES
                ||!services.life().canRecordProfessionalWork(profile.hunterId,data.getSimulationCycle()))return null;
        var journey=services.cityLife().hunterJourney(profile.hunterId);
        if(journey!=null&&!journey.terminal())return null;
        var instance=DungeonInstanceSavedData.get(level).getInstance(id).orElse(null);
        if(instance==null||!instance.completed()||!instance.participants().contains(profile.hunterId)
                ||!profile.slrGuildId.equals(guildForInstance(level,id))||!inside(level,id,miner)
                ||level.players().stream().anyMatch(player->inside(level,id,player)))return null;
        var proof=claim(level,id,profile.slrGuildId);
        if(proof==null)return null;
        var operation=data.getGateMiningOperation(proof.getUUID("gate"));
        var gate=server.overworld().getEntity(proof.getUUID("gate"));
        var receipt=com.huntersandgates.equipment.GateDepositLedger.get(server).receipt(id).orElse(null);
        if(operation==null||!operation.active||!operation.crewIds.contains(profile.hunterId)
                ||operation.claimedAtTick!=proof.getLong("claim")||receipt==null||receipt.nativeThreat()!=operation.gateRank
                ||gate==null||gate.getPersistentData().getBoolean("hs_gate_entry_pending")
                ||gate.getPersistentData().getBoolean("hs_live_npc_raid"))return null;
        var cell=placement.cell();var pos=new BlockPos(cell.x(),cell.y(),cell.z());
        if(!inside(level,id,pos)||!DungeonMaterialPolicy.within(miner.getEyePosition().distanceToSqr(
                net.minecraft.world.phys.Vec3.atCenterOf(pos)),DungeonMaterialPolicy.SEARCH_RANGE)
                ||!MonsterTerrain.loadedArea(level,pos,1)||TournamentService.protectedBlock(level,pos)
                ||!com.huntersandgates.equipment.NativeGateDepositContext.originalOreCandidates(level,id).contains(placement))return null;
        var block=level.getBlockState(pos);var tool=miner.getMainHandItem();
        if(!tool.isCorrectToolForDrops(block)||block.getDestroySpeed(level,pos)<0)return null;
        return CommerceService.canAcceptOriginalOre(server,profile.slrGuildId,id,placement)?profile.slrGuildId:null;
    }
    private static BlockPos orePos(com.huntersandgates.equipment.GateDepositPlan.Placement p){
        var c=p.cell();return new BlockPos(c.x(),c.y(),c.z());
    }
    private static boolean inReach(ServerLevel level,HunterEntity miner,BlockPos pos,net.minecraft.world.phys.Vec3 eye){
        var center=net.minecraft.world.phys.Vec3.atCenterOf(pos);
        if(!DungeonMaterialPolicy.within(eye.distanceToSqr(center),ORE_REACH))return false;
        var hit=level.clip(new net.minecraft.world.level.ClipContext(eye,center,
                net.minecraft.world.level.ClipContext.Block.OUTLINE,
                net.minecraft.world.level.ClipContext.Fluid.NONE,miner));
        return hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&hit.getBlockPos().equals(pos);
    }
    public static UUID oreOwner(HunterEntity miner,UUID id,com.huntersandgates.equipment.GateDepositPlan.Placement placement){
        UUID owner=oreTarget(miner,id,placement);
        if(owner==null||!miner.getNavigation().isDone())return null;
        var level=(ServerLevel)miner.level();
        return inReach(level,miner,orePos(placement),miner.getEyePosition())?owner:null;
    }
    /** Only the first checkpoint of a real currently admitted session may pay for Haste. */
    public static boolean miningArtifactReady(HunterEntity miner){
        if(miner==null||!(miner.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        var work=MINING.get(miner);
        return work!=null&&work.work()==0&&work.started()==level.getGameTime()
                &&ItemStack.matches(work.tool(),miner.getMainHandItem())
                &&oreOwner(miner,work.instance(),work.placement())!=null;
    }
    /** A public transaction entry point is not permission to skip the work checkpoints. */
    public static boolean oreSettlementReady(HunterEntity miner,UUID id,
            com.huntersandgates.equipment.GateDepositPlan.Placement placement){
        if(miner==null||!SETTLING.contains(miner))return false;
        var work=MINING.get(miner);
        return work!=null&&work.work()>=DungeonMaterialPolicy.ORE_WORK_REQUIRED
                &&work.instance().equals(id)&&work.placement().equals(placement)
                &&ItemStack.matches(work.tool(),miner.getMainHandItem());
    }
    private static void releaseMinerWalk(HunterEntity miner){
        var walk=ORE_WALKS.remove(miner);
        if(walk!=null&&miner.getNavigation().getPath()==walk.path())miner.getNavigation().stop();
    }
    private static void cancelMining(HunterEntity miner){
        MINING.remove(miner);releaseMinerWalk(miner);
    }
    private static void beginMining(HunterEntity miner,ServerLevel level,UUID id,
            com.huntersandgates.equipment.GateDepositPlan.Placement placement){
        if(MINING.size()>=64||oreOwner(miner,id,placement)==null)return;
        long now=level.getGameTime();
        MINING.put(miner,new Mining(id,placement,miner.getMainHandItem().copy(),now,now,0));
        com.huntersandgates.society.commerce.NpcArtifactUse.beforeMining(miner);
        miner.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
    }
    private static BlockPos approach(ServerLevel level,HunterEntity miner,UUID id,BlockPos ore){
        var eyeOffset=miner.getEyePosition().subtract(miner.position());
        BlockPos best=null;double distance=Double.POSITIVE_INFINITY;
        for(var dir:java.util.List.of(Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST)){
            for(int dy=0;dy>=-1;dy--){
                var goal=ore.relative(dir).offset(0,dy,0);
                if(!safeNode(level,miner,id,goal))continue;
                var feet=new net.minecraft.world.phys.Vec3(goal.getX()+.5,goal.getY(),goal.getZ()+.5);
                if(!inReach(level,miner,ore,feet.add(eyeOffset)))continue;
                double d=miner.position().distanceToSqr(feet);
                if(d<distance){best=goal;distance=d;}
            }
        }
        return best;
    }

    /** Real native navigation and actual timed work, with no chunk tickets, travel or ore refill. */
    private static void mineTick(HunterEntity miner,ServerLevel level,HunterSocietySavedData data,
                                 com.nexshey.huntersociety.data.SocietyHunterProfile profile){
        if(!readyMiner(miner,level)||profile.slrGuildId==null){cancelMining(miner);return;}
        long now=level.getGameTime();var old=MINING.get(miner);
        if(old!=null){
            long elapsed=now-old.checked();
            if(!ItemStack.matches(old.tool(),miner.getMainHandItem())
                    ||oreOwner(miner,old.instance(),old.placement())==null
                    ||now<old.started()||now-old.started()>120||elapsed<1||elapsed>10){
                cancelMining(miner);return;
            }
            var haste=miner.getEffect(net.minecraft.world.effect.MobEffects.DIG_SPEED);
            // Credit only a native status observed with sufficient remaining duration.
            int amplifier=haste!=null&&(haste.isInfiniteDuration()||haste.getDuration()>elapsed)?haste.getAmplifier():-1;
            int work=old.work()+DungeonMaterialPolicy.miningWorkUnits((int)elapsed,amplifier);
            var updated=new Mining(old.instance(),old.placement(),old.tool(),old.started(),now,work);
            MINING.put(miner,updated);
            if(work<DungeonMaterialPolicy.ORE_WORK_REQUIRED){
                if((now-old.started())%10==0)miner.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                return;
            }
            SETTLING.add(miner);
            try{
                miner.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                CommerceService.extractOriginalOre(miner,old.instance(),old.placement());
            }finally{SETTLING.remove(miner);MINING.remove(miner);}
            return;
        }
        var navigation=miner.getNavigation();
        var walk=ORE_WALKS.get(miner);
        if(walk!=null){
            if(navigation.getPath()!=walk.path()){ORE_WALKS.remove(miner);return;}
            if(!ItemStack.matches(walk.tool(),miner.getMainHandItem())
                    ||oreTarget(miner,walk.instance(),walk.placement())==null
                    ||DungeonMaterialPolicy.expired(walk.started(),now)){releaseMinerWalk(miner);return;}
            if(inReach(level,miner,orePos(walk.placement()),miner.getEyePosition())){
                releaseMinerWalk(miner);beginMining(miner,level,walk.instance(),walk.placement());return;
            }
            if(navigation.isDone()||!safePath(level,miner,walk.instance(),walk.path()))releaseMinerWalk(miner);
            return;
        }
        if(!navigation.isDone()||!BUDGETS.computeIfAbsent(level.getServer(),ignored->new Budget()).take(now))return;
        for(var op:data.allGateMiningOperations().stream().limit(128).toList()){
            if(op==null||!op.active||op.gateId==null||!profile.slrGuildId.equals(op.guildId)
                    ||!op.crewIds.contains(profile.hunterId))continue;
            var gate=level.getServer().overworld().getEntity(op.gateId);
            if(gate==null)continue;
            final UUID instance;
            try{instance=UUID.fromString(gate.getPersistentData().getString("slr_datapack_gate_instance"));}
            catch(IllegalArgumentException invalid){continue;}
            var candidates=com.huntersandgates.equipment.NativeGateDepositContext.originalOreCandidates(level,instance).stream()
                .filter(p->DungeonMaterialPolicy.within(miner.getEyePosition().distanceToSqr(
                    net.minecraft.world.phys.Vec3.atCenterOf(orePos(p))),DungeonMaterialPolicy.SEARCH_RANGE))
                .sorted(java.util.Comparator.comparingDouble(p->miner.getEyePosition().distanceToSqr(
                    net.minecraft.world.phys.Vec3.atCenterOf(orePos(p))))).toList();
            for(var placement:candidates){
                if(oreOwner(miner,instance,placement)!=null){beginMining(miner,level,instance,placement);return;}
            }
            if(ORE_WALKS.size()>=64)continue;
            double follow=miner.getAttributeValue(Attributes.FOLLOW_RANGE);
            if(!Double.isFinite(follow)||follow<=0||follow>48
                    ||!MonsterTerrain.loadedArea(level,miner.blockPosition(),(int)Math.ceil(follow)+16))return;
            for(var placement:candidates){
                if(oreTarget(miner,instance,placement)==null)continue;
                var goal=approach(level,miner,instance,orePos(placement));
                if(goal==null)continue;
                var path=navigation.createPath(goal,0);
                if(safePath(level,miner,instance,path)&&navigation.moveTo(path,.8)
                        &&navigation.getPath()==path)
                    ORE_WALKS.put(miner,new OreWalk(instance,placement,miner.getMainHandItem().copy(),path,now));
                return; // One actual native path request per checkpoint.
            }
        }
    }
    private static void release(HunterEntity collector){
        Walk walk=WALKS.remove(collector);
        // Native AI may replace our path; never stop the replacement.
        if(walk!=null&&collector.getNavigation().getPath()==walk.path())collector.getNavigation().stop();
    }

    private static boolean safeNode(ServerLevel level,HunterEntity collector,UUID instance,BlockPos pos){
        if(!inside(level,instance,pos)||!inside(level,instance,pos.above())
                ||pos.getY()<=level.getMinBuildHeight()||pos.getY()+2>=level.getMaxBuildHeight()
                ||!level.getWorldBorder().isWithinBounds(pos)||!MonsterTerrain.loadedArea(level,pos,1)
                ||TournamentService.protectedBlock(level,pos))return false;
        var floor=level.getBlockState(pos.below());
        if(!floor.isFaceSturdy(level,pos.below(),Direction.UP)
                ||floor.is(Blocks.MAGMA_BLOCK)||floor.is(Blocks.CACTUS)||floor.is(Blocks.POWDER_SNOW)
                ||floor.is(Blocks.CAMPFIRE)||floor.is(Blocks.SOUL_CAMPFIRE)
                ||!level.getFluidState(pos).isEmpty()||!level.getFluidState(pos.above()).isEmpty())return false;
        AABB box=collector.getBoundingBox().move(pos.getX()+.5-collector.getX(),
                pos.getY()-collector.getY(),pos.getZ()+.5-collector.getZ());
        return !TournamentService.protectedArea(level,box)
                &&PowerCombat.isLoadedAndUnobstructed(level,collector,box);
    }
    private static boolean safePath(ServerLevel level,HunterEntity collector,UUID instance,Path path){
        if(path==null||!path.canReach()||!DungeonMaterialPolicy.validPathSize(path.getNodeCount()))return false;
        for(int i=Math.max(0,path.getNextNodeIndex());i<path.getNodeCount();i++)
            if(!safeNode(level,collector,instance,path.getNodePos(i)))return false;
        return true;
    }

    /** Only already-admitted physical collectors may walk to proven nearby drops.
     * No entry, recruitment, chunk tickets, native travel override or credit for walking alone. */
    public static void tick(HunterEntity collector,ServerLevel level){
        if(!level.getServer().isSameThread())return;
        if(level.dimension().equals(Level.OVERWORLD)||!collector.isAlive()||collector.isRemoved()){
            cancelMining(collector);release(collector);return;
        }
        var data=SocietyServices.nativeData(level.getServer());var services=ProfessionDutyService.existingServices(data);
        if(services==null){cancelMining(collector);release(collector);return;}
        var profile=HunterPresenceManager.profileFor(data,collector);
        var person=profile==null||profile.hunterId==null?null:services.life().person(profile.hunterId);
        if(person!=null&&person.career()==LifeState.Career.GATE_MINER
                &&services.life().canRecordProfessionalWork(profile.hunterId,data.getSimulationCycle())){
            release(collector);mineTick(collector,level,data,profile);return;
        }
        cancelMining(collector);
        if(person==null||person.career()!=LifeState.Career.MATERIAL_COLLECTOR
                ||!services.life().canRecordProfessionalWork(profile.hunterId,data.getSimulationCycle())){
            release(collector);return;
        }
        long now=level.getGameTime();var navigation=collector.getNavigation();
        Walk walk=WALKS.get(collector);
        if(walk!=null){
            if(navigation.getPath()!=walk.path()){WALKS.remove(collector);return;}
            var entity=level.getEntity(walk.item());
            if(!(entity instanceof ItemEntity item)||collector.isNoAi()
                    ||workTarget(collector,item,DungeonMaterialPolicy.SEARCH_RANGE)==null
                    ||!item.getPersistentData().getCompound(PROOF).getUUID("instance").equals(walk.instance())){
                release(collector);return;
            }
            if(collectionOwner(collector,item)!=null){
                release(collector);CommerceService.collectDungeonMaterial(collector,item);return;
            }
            if(navigation.isDone()||DungeonMaterialPolicy.expired(walk.started(),now)
                    ||!safePath(level,collector,walk.instance(),walk.path()))release(collector);
            return;
        }
        var drops=level.getEntitiesOfClass(ItemEntity.class,
                collector.getBoundingBox().inflate(DungeonMaterialPolicy.SEARCH_RANGE),
                item->item.getPersistentData().contains(PROOF));
        var nearby=drops.stream().sorted(Comparator.comparingDouble((ItemEntity item)->collector.distanceToSqr(item))
                .thenComparing(ItemEntity::getUUID)).limit(8).toList();
        // Prioritize a real pickup before requesting any navigation.
        for(var drop:nearby)if(collectionOwner(collector,drop)!=null){
            if(CommerceService.collectDungeonMaterial(collector,drop))return;
        }
        if(collector.isNoAi()||!collector.onGround()||!navigation.isDone()
                ||collector.getTarget()!=null||collector.getLastDamageSource()!=null)return;
        double follow=collector.getAttributeValue(Attributes.FOLLOW_RANGE);
        if(!Double.isFinite(follow)||follow<=0||follow>48
                ||!MonsterTerrain.loadedArea(level,collector.blockPosition(),(int)Math.ceil(follow)+16))return;
        for(var drop:nearby){
            if(workTarget(collector,drop,DungeonMaterialPolicy.SEARCH_RANGE)==null
                    ||collectionOwner(collector,drop)!=null)continue;
            UUID instance=drop.getPersistentData().getCompound(PROOF).getUUID("instance");
            BlockPos goal=drop.blockPosition();
            if(!safeNode(level,collector,instance,goal))continue;
            if(!BUDGETS.computeIfAbsent(level.getServer(),ignored->new Budget()).take(now))return;
            Path path=navigation.createPath(goal,0);
            if(safePath(level,collector,instance,path)&&navigation.moveTo(path,.8)
                    &&navigation.getPath()==path)WALKS.put(collector,new Walk(drop.getUUID(),instance,path,now));
            return; // at most one path search per worker checkpoint
        }
    }
    public static void stopped(MinecraftServer server){
        WALKS.keySet().removeIf(body->body.getServer()==server);
        MINING.keySet().removeIf(body->body.getServer()==server);
        ORE_WALKS.keySet().removeIf(body->body.getServer()==server);
        SETTLING.removeIf(body->body.getServer()==server);
        BUDGETS.remove(server);
    }
}
