package com.huntersandgates.immersion;

import com.huntersandgates.HuntersGates;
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
        var instance=DungeonInstanceSavedData.get(level).getInstance(instanceId).orElse(null);
        if(instance==null)return false;
        var pos=body.blockPosition();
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
        if(collector==null||drop==null||!(collector.level() instanceof ServerLevel level)
                ||drop.level()!=level||!level.getServer().isSameThread()||collector.isRemoved()
                ||!collector.isAlive()||collector.getTarget()!=null||collector.isOnFire()||collector.isPassenger()
                ||drop.isRemoved()||collector.distanceToSqr(drop)>16||!collector.hasLineOfSight(drop)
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
                ||!inside(level,instanceId,collector)||!inside(level,instanceId,drop)
                ||level.getEntity(drop.getUUID())!=drop)return null;
        var person=services.life().person(profile.hunterId);
        if(person==null||person.career()!=LifeState.Career.MATERIAL_COLLECTOR
                ||ProfessionDutyService.publicDuty(services,profile.hunterId)!=ProfessionDutyService.Duty.GATE_RESOURCES
                ||!services.life().canRecordProfessionalWork(profile.hunterId,data.getSimulationCycle()))return null;
        return guildId;
    }

    /** One bounded check per loaded collector, without forcing dungeon chunks. */
    public static void tick(HunterEntity collector,ServerLevel level){
        if(level.dimension().equals(Level.OVERWORLD)||!level.getServer().isSameThread())return;
        var data=SocietyServices.nativeData(level.getServer());var services=ProfessionDutyService.existingServices(data);
        if(services==null)return;
        var profile=HunterPresenceManager.profileFor(data,collector);
        var person=profile==null?null:services.life().person(profile.hunterId);
        if(person==null||person.career()!=LifeState.Career.MATERIAL_COLLECTOR
                ||!services.life().canRecordProfessionalWork(profile.hunterId,data.getSimulationCycle()))return;
        var drops=level.getEntitiesOfClass(ItemEntity.class,collector.getBoundingBox().inflate(4),
                item->item.getPersistentData().contains(PROOF));
        for(var drop:drops.stream().sorted(Comparator.comparingDouble((ItemEntity item)->collector.distanceToSqr(item))
                .thenComparing(ItemEntity::getUUID)).limit(8).toList())
            if(CommerceService.collectDungeonMaterial(collector,drop))return;
    }
}
