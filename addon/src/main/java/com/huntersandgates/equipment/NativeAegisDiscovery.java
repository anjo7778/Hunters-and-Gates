package com.huntersandgates.equipment;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.Set;
import java.lang.ref.WeakReference;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.entity.HunterEntity;

/** Authenticated God-pilot boss-room discoveries: one unique core and a separately bounded rare crystal roll. */
public final class NativeAegisDiscovery {
    private static final ResourceLocation DUNGEON=ResourceLocation.parse("slrdungeons:the_absolute_being");
    private static final ResourceLocation BOSS_ROOM=ResourceLocation.parse("slrdungeons:the_absolute_being_lair");
    private static final String CARRIER="sololeveling:dungeon_dimension_s";
    public static final String CORE_TOKEN="huntersgates:aegis_core";
    private static final String NPC_DROP="huntersgates:aegis_original_npc_drop";
    /** A native helper has a stable profile and a separate, native-recorded raid body. */
    public record NpcParty(UUID finder,UUID player,UUID gate,UUID party,UUID instance,UUID body){}
    private record Pending(UUID instance,long seed,String encounter,String marker,UUID finder,UUID actor,NpcParty npc,long tick){}
    private static final Map<LivingEntity,Pending> PENDING=new WeakHashMap<>();
    private static final class Admission {
        final WeakReference<HunterEntity> body;
        final ServerPlayer player;
        final NpcParty party;
        final String type;
        final Set<UUID> members;
        DatapackGateEntity gate;
        Admission(HunterEntity body,ServerPlayer player,NpcParty party,DatapackGateEntity gate){
            this.body=new WeakReference<>(body);this.player=player;this.party=party;this.gate=gate;
            this.type=GateEntryManager.occupiedPartyType(gate);this.members=members(gate);
        }
    }
    // Session-only authority, captured at the donor's actual helper-spawn
    // completion. No item/entity tag can create or copy this witness, and a
    // replacement body cannot inherit it after native transition or restart.
    private static final Map<HunterEntity,Admission> ADMISSIONS=new WeakHashMap<>();
    private static Pending authorize(LivingEntity mob,LivingEntity killer){
        if(!(mob.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
            ||killer==null||killer.level()!=level
            ||!level.dimension().location().toString().equals(CARRIER)
            ||!level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT))return null;
        var tag=mob.getPersistentData();
        if(!tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG))return null;
        UUID id;
        try{id=UUID.fromString(tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG));}
        catch(IllegalArgumentException invalid){return null;}
        NpcParty npc=null;UUID finder;
        if(killer instanceof ServerPlayer player){
            if(!UniqueAegisService.survival(player)
                ||!id.toString().equals(player.getPersistentData().getString("slr_dungeon_instance")))return null;
            finder=player.getUUID();
        }else if(killer instanceof HunterEntity hunter&&ModList.get().isLoaded("hunter_society")){
            npc=npcParty(hunter,id);if(npc==null)return null;finder=npc.finder();
        }else return null;
        var ledger=UniqueAegisLedger.get(level.getServer());
        if(ledger.discovered()&&!ExceptionalCrystalLedger.get(level.getServer()).available(id)
            &&!ExceptionalTreasureLedger.get(level.getServer()).available(id))return null;
        var deposits=GateDepositLedger.get(level.getServer());
        if(!deposits.healthy()||deposits.receipt(id).filter(r->r.nativeThreat()==9
            &&r.dimension().equals(CARRIER)&&r.plannedBlocks()==GateDepositPlan.count(9)).isEmpty())return null;
        var instance=DungeonInstanceSavedData.get(level).getInstance(id).orElse(null);
        if(instance==null||instance.completed()||!instance.dimension().equals(level.dimension())
            ||!DUNGEON.equals(instance.dungeonId())
            ||!instance.participants().contains(npc==null?finder:npc.player()))return null;
        String encounterId=tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG);
        String markerId=tag.getString(DungeonMobLevelAdapter.MARKER_TAG);
        if(!encounterId.matches("[a-zA-Z0-9_.:/-]{1,160}")||!markerId.matches("[a-zA-Z0-9_.:/-]{1,160}"))return null;
        var encounter=instance.encounter(encounterId).orElse(null);
        if(encounter==null||!encounter.activated()||encounter.completed()||!encounter.trackedMobs().contains(mob.getUUID()))return null;
        var marker=encounter.markers().stream().filter(m->markerId.equals(m.id())).findFirst().orElse(null);
        if(marker==null)return null;
        var definition=DungeonDataManager.snapshot().room(BOSS_ROOM).orElse(null);
        if(definition==null||!definition.role().name().equalsIgnoreCase("boss"))return null;
        long bossRooms=instance.rooms().stream().filter(room->BOSS_ROOM.toString().equals(room.roomId())
            &&definition.structure().equals(room.structureId())&&room.bounds().contains(marker.position())
            &&room.bounds().contains(mob.blockPosition())).count();
        if(bossRooms!=1||instance.rooms().stream().noneMatch(room->room.bounds().contains(killer.blockPosition())))return null;
        return new Pending(id,instance.seed(),encounterId,markerId,finder,killer.getUUID(),npc,level.getGameTime());
    }

    /**
     * Read only the donor's admitted player, original gate party and exact helper
     * body. Native offscreen raids and arbitrary profiles/tags confer no entry.
     * Native helpers are deliberately not inserted into instance.participants:
     * their real authorization is the participant's committed native roster.
     */
    public static NpcParty npcParty(HunterEntity hunter,UUID instanceId){
        var witness=ADMISSIONS.get(hunter);
        if(witness==null)return null;
        var active=witness.player.getPersistentData();
        if(witness.player.isRemoved()||!active.getBoolean("hs_active_gate_entered")
                ||!active.hasUUID("hs_active_gate")||!witness.party.gate().equals(active.getUUID("hs_active_gate"))
                ||!active.hasUUID("hs_active_gate_party_id")||!witness.party.party().equals(active.getUUID("hs_active_gate_party_id"))
                ||!witness.party.instance().toString().equals(active.getString("slr_dungeon_instance"))){
            ADMISSIONS.remove(hunter);return null;
        }
        var party=sessionParty(hunter,instanceId);if(party==null)return null;
        var server=hunter.getServer();
        if(witness.body.get()!=hunter||witness.player!=server.getPlayerList().getPlayer(party.player())
                ||!witness.party.equals(party)){
            ADMISSIONS.remove(hunter);return null;
        }
        var loaded=server.overworld().getEntity(party.gate());
        if(loaded!=null){
            if(!(loaded instanceof DatapackGateEntity gate)||!gateMatches(gate,party,witness)){
                ADMISSIONS.remove(hunter);return null;
            }
            witness.gate=(DatapackGateEntity)loaded;
        }else if(witness.gate.isRemoved()&&witness.gate.getRemovalReason()!=Entity.RemovalReason.UNLOADED_TO_CHUNK){
            ADMISSIONS.remove(hunter);return null;
        }
        return party;
    }
    /** Called only after native spawnRaidHelpers has committed its actual body rows. */
    public static void nativeHelpersSpawned(ServerPlayer player){
        if(!ModList.get().isLoaded("hunter_society")||!UniqueAegisService.survival(player)
                ||!player.getServer().isSameThread())return;
        UUID instance;
        try{instance=UUID.fromString(player.getPersistentData().getString("slr_dungeon_instance"));}
        catch(IllegalArgumentException invalid){return;}
        var rows=player.getPersistentData().getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
        if(rows.isEmpty()||rows.size()>64)return;
        for(int i=0;i<rows.size();i++){
            var row=rows.getCompound(i);
            if(!row.hasUUID("id")||!(player.serverLevel().getEntity(row.getUUID("id")) instanceof HunterEntity body))continue;
            var party=sessionParty(body,instance);
            if(party==null||!party.player().equals(player.getUUID()))continue;
            if(player.getServer().overworld().getEntity(party.gate()) instanceof DatapackGateEntity gate
                    &&gateMatches(gate,party,null))ADMISSIONS.put(body,new Admission(body,player,party,gate));
        }
    }
    private static Set<UUID> members(DatapackGateEntity gate){
        var rows=gate.getPersistentData().getList("hs_raid_party_members",Tag.TAG_COMPOUND);
        if(rows.isEmpty()||rows.size()>64)return Set.of();
        var ids=new java.util.HashSet<UUID>();
        for(int i=0;i<rows.size();i++){
            var row=rows.getCompound(i);if(!row.hasUUID("id")||!ids.add(row.getUUID("id")))return Set.of();
        }
        return Set.copyOf(ids);
    }
    private static boolean gateMatches(DatapackGateEntity gate,NpcParty party,Admission expected){
        if(gate.isRemoved()||!gate.getUUID().equals(party.gate())||!DatapackDungeonGateHandler.isGenerated(gate)
                ||!GateEntryManager.isOccupied(gate)||DatapackDungeonGateHandler.binding(gate).filter(DUNGEON::equals).isEmpty())return false;
        var tag=gate.getPersistentData();String type=GateEntryManager.occupiedPartyType(gate);
        var roster=members(gate);
        return tag.hasUUID("hs_raid_party_id")&&party.party().equals(tag.getUUID("hs_raid_party_id"))
            &&party.instance().toString().equals(tag.getString("slr_datapack_gate_instance"))
            &&Set.of("PUBLIC_PARTY","GUILD_PARTY","PLAYER_PARTY","NPC_GUILD","INDEPENDENT_RAID","GUILD_DEPLOYMENT").contains(type)
            &&roster.contains(party.finder())&&roster.contains(party.player())
            &&(expected==null||expected.type.equals(type)&&expected.members.equals(roster));
    }
    private static NpcParty sessionParty(HunterEntity hunter,UUID instanceId){
        if(hunter==null||instanceId==null||!ModList.get().isLoaded("hunter_society")
                ||!(hunter.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!hunter.isAlive()||hunter.isRemoved()||hunter.isNoAi()||level.getEntity(hunter.getUUID())!=hunter
                ||!HunterPresenceManager.isSocietyCombatant(hunter)
                ||com.huntersandgates.tournament.TournamentService.protectedEntity(hunter)
                ||com.huntersandgates.tournament.TournamentSuppression.limited(hunter)
                ||com.huntersandgates.platform.PowerOperations.suppressed(hunter)
                ||com.huntersandgates.platform.PowerOperations.phasing(hunter))return null;
        var body=hunter.getPersistentData();
        if(!body.getBoolean("hs_raid_helper")||!body.hasUUID("hs_party_owner"))return null;
        var server=level.getServer();var data=HunterSocietySavedData.get(server.overworld());
        var profile=HunterPresenceManager.profileFor(data,hunter);
        if(profile==null||profile.hunterId==null||profile.status!=HunterLifeStatus.ACTIVE||profile.retirementRequested
                ||profile.operationalState!=HunterOperationalState.RAIDING
                ||data.getHunterProfile(profile.hunterId)!=profile||data.getPlayerProfile(profile.hunterId)!=null
                ||server.getPlayerList().getPlayer(profile.hunterId)!=null)return null;
        var player=server.getPlayerList().getPlayer(body.getUUID("hs_party_owner"));
        if(!UniqueAegisService.survival(player)||player.level()!=level)return null;
        var active=player.getPersistentData();
        if(!active.getBoolean("hs_active_gate_entered")||!active.hasUUID("hs_active_gate")
                ||!active.hasUUID("hs_active_gate_party_id")
                ||!instanceId.toString().equals(active.getString("slr_dungeon_instance")))return null;
        UUID gateId=active.getUUID("hs_active_gate"),partyId=active.getUUID("hs_active_gate_party_id");
        var instance=DungeonInstanceSavedData.get(server).getInstance(instanceId).orElse(null);
        if(instance==null||!DUNGEON.equals(instance.dungeonId())||!instance.dimension().equals(level.dimension())
                ||!instance.participants().contains(player.getUUID())
                ||instance.rooms().stream().noneMatch(room->room.bounds().contains(hunter.blockPosition()))
                ||instance.rooms().stream().noneMatch(room->room.bounds().contains(player.blockPosition())))return null;
        if(!one(active.getList("hs_active_gate_helpers",Tag.TAG_COMPOUND),"id",profile.hunterId))return null;
        var bodies=active.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
        if(!one(bodies,"id",hunter.getUUID())||!one(bodies,"profile",profile.hunterId))return null;
        boolean exact=false;
        for(int i=0;i<bodies.size();i++){
            var row=bodies.getCompound(i);
            if(row.hasUUID("id")&&row.getUUID("id").equals(hunter.getUUID()))
                exact=!row.getBoolean("dead")&&row.hasUUID("profile")&&row.getUUID("profile").equals(profile.hunterId);
        }
        return exact?new NpcParty(profile.hunterId,player.getUUID(),gateId,partyId,instanceId,hunter.getUUID()):null;
    }
    private static boolean one(ListTag rows,String key,UUID id){
        if(rows.isEmpty()||rows.size()>64)return false;
        int matches=0;
        for(int i=0;i<rows.size();i++)if(rows.getCompound(i).hasUUID(key)&&id.equals(rows.getCompound(i).getUUID(key)))matches++;
        return matches==1;
    }
    @SubscribeEvent public static void nativePartyEntityLeft(EntityLeaveLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var entity=event.getEntity();
        if(entity instanceof HunterEntity body&&body.isRemoved())ADMISSIONS.remove(body);
        if(entity instanceof ServerPlayer player)ADMISSIONS.values().removeIf(a->a.player==player);
        if(entity instanceof DatapackGateEntity gate&&gate.isRemoved()
                &&gate.getRemovalReason()!=Entity.RemovalReason.UNLOADED_TO_CHUNK)
            ADMISSIONS.values().removeIf(a->a.party.gate().equals(gate.getUUID()));
    }
    @SubscribeEvent public static void nativePartyLogout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer player&&player.getServer().isSameThread())
            ADMISSIONS.values().removeIf(a->a.player==player);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void beforeDeath(LivingDeathEvent event){
        var mob=event.getEntity();
        if(mob.level().isClientSide)return;
        PENDING.remove(mob);
        if(event.getSource().getEntity() instanceof LivingEntity killer){
            var approved=authorize(mob,killer);
            if(approved!=null)PENDING.put(mob,approved);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void drops(LivingDropsEvent event){
        var mob=event.getEntity();var approved=PENDING.remove(mob);
        if(approved==null||!(mob.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
            ||!(event.getSource().getEntity() instanceof LivingEntity killer)
            ||killer.level()!=level||!approved.actor().equals(killer.getUUID())||approved.tick()!=level.getGameTime()
            ||!mob.isDeadOrDying()||!level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT))return;
        if(approved.npc()==null){if(!(killer instanceof ServerPlayer player)||!UniqueAegisService.survival(player))return;}
        else if(!(killer instanceof HunterEntity hunter)||!approved.npc().equals(npcParty(hunter,approved.instance())))return;
        if(approved.npc()!=null&&killer instanceof HunterEntity hunter)
            NativeAuthorityDiscovery.nativeNpcDrop(event,hunter,approved.finder(),
                    new com.huntersandgates.policy.AuthorityLedger.Source(approved.instance(),approved.encounter(),approved.marker(),
                            level.getServer().overworld().getGameTime()));
        var discovery=UniqueAegisLedger.get(level.getServer()).discover(approved.finder(),approved.instance(),
            approved.encounter(),approved.marker()).orElse(null);
        if(discovery!=null){
            var drop=addDrop(event,level,mob,core(discovery));
            if(approved.npc()!=null){
                var proof=new CompoundTag();var party=approved.npc();
                proof.putUUID("original",drop.getUUID());proof.putUUID("finder",party.finder());proof.putUUID("body",party.body());
                proof.putUUID("player",party.player());proof.putUUID("gate",party.gate());proof.putUUID("party",party.party());
                proof.putUUID("instance",party.instance());drop.getPersistentData().put(NPC_DROP,proof);
            }
        }
        // This is independent of whether the one world-unique core already exists.
        // Even a NONE outcome is permanently recorded for the native instance.
        var receipt=ExceptionalCrystalLedger.get(level.getServer()).discover(approved.instance(),approved.seed(),
            approved.finder(),approved.encounter(),approved.marker(),safeDivineProof(event,approved,killer,level)).orElse(null);
        if(receipt!=null){
            var crystal=switch(receipt.outcome()){
                case NONE -> ItemStack.EMPTY;
                case OMEGA -> new ItemStack(RankedCrystalContent.OMEGA.item().get());
                case GOD -> new ItemStack(RankedCrystalContent.GOD.item().get());
            };
            if(!crystal.isEmpty())addDrop(event,level,mob,crystal);
        }
        // Separate bounded nonunique treasure roll. Empty results are saved as
        // permanently as successful drops; native recovery cannot reroll it.
        var treasure=ExceptionalTreasureLedger.get(level.getServer()).discover(approved.instance(),approved.seed(),
            approved.finder(),approved.encounter(),approved.marker()).orElse(null);
        if(treasure!=null&&!treasure.outcome().isBlank()){
            var key=ResourceLocation.parse(treasure.outcome());
            if(net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(key))
                addDrop(event,level,mob,new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(key)));
        }
    }
    /** An unavailable optional milestone provider must not break an existing native loot transaction. */
    private static com.huntersandgates.evolution.divine.DivineProgression.Proof safeDivineProof(
            LivingDropsEvent event, Pending approved, LivingEntity killer, ServerLevel level) {
        try { return divineProof(event,approved,killer,level); }
        catch (RuntimeException failure) {
            com.mojang.logging.LogUtils.getLogger().error("NPC divine proof withheld; retaining the original crystal loot path for instance {}",approved.instance(),failure);
            return null;
        }
    }

    /** Same original admitted NPC and same source receipt; no additional death observer or item grant. */
    private static com.huntersandgates.evolution.divine.DivineProgression.Proof divineProof(
            LivingDropsEvent event, Pending approved, LivingEntity killer, ServerLevel level) {
        var server=level.getServer();
        if(event.isCanceled()||approved.npc()==null||!(killer instanceof HunterEntity hunter)
            ||!com.huntersandgates.evolution.EvolutionPolicyServer.npcDivineEnabled(server)
            ||!com.huntersandgates.society.NativeSocietyPowerBridge.eligible(hunter)
            ||!com.huntersandgates.society.NativeSocietyPowerBridge.identity(hunter).filter(approved.finder()::equals).isPresent())return null;
        var portfolio=com.huntersandgates.society.NativeSocietyPowerBridge.portfolio(hunter).orElse(null);
        if(portfolio==null)return null;
        String family=portfolio.primary();
        var holder=com.huntersandgates.policy.PowerHolder.nativeHunter(approved.finder());
        if(!com.huntersandgates.policy.PowerPolicyServer.mayEarnNpcDivine(server,holder,family))return null;
        var progress=portfolio.families().get(family);
        var required=com.huntersandgates.progression.PowerMasteryCatalog.challenges(family);
        if(progress==null||required.isEmpty()||progress.earned()!=com.huntersandgates.policy.PowerMastery.TRANSCENDENT
            ||com.huntersandgates.society.NativeSocietyPowerBridge.effectiveMastery(hunter,family).orElse(null)
                !=com.huntersandgates.policy.PowerMastery.TRANSCENDENT
            ||required.stream().anyMatch(challenge->!progress.completed().contains(challenge.id())))return null;
        boolean gravityComplete=family.equals("gravity")
            &&com.huntersandgates.society.NativeNpcAuthorityBridge.activeStage(hunter,family)
                ==com.huntersandgates.policy.AuthorityLedger.Stage.COMPLETE;
        return new com.huntersandgates.evolution.divine.DivineProgression.Proof(family,server.overworld().getGameTime(),gravityComplete);
    }
    private static ItemEntity addDrop(LivingDropsEvent event,ServerLevel level,LivingEntity mob,ItemStack stack){
        var drop=new ItemEntity(level,mob.getX(),mob.getY()+.2,mob.getZ(),stack);
        drop.setDefaultPickUpDelay();event.getDrops().add(drop);
        return drop;
    }
    /** Only the actual delayed ground entity from the witnessed NPC kill can enter NPC escrow. */
    public static UUID npcCoreOwner(HunterEntity hunter,ItemEntity drop){
        if(hunter==null||drop==null||!(hunter.level() instanceof ServerLevel level)||drop.level()!=level
                ||!level.getServer().isSameThread()||drop.isRemoved()||!drop.isAlive()
                ||level.getEntity(drop.getUUID())!=drop||!drop.getPersistentData().contains(NPC_DROP,Tag.TAG_COMPOUND))return null;
        var discovery=UniqueAegisLedger.get(level.getServer()).discovery().orElse(null);
        if(discovery==null||!authentic(discovery,discovery.finder(),drop.getItem()))return null;
        var party=npcParty(hunter,discovery.instance());if(party==null)return null;
        var proof=drop.getPersistentData().getCompound(NPC_DROP);
        var expected=java.util.Map.of("original",drop.getUUID(),"finder",party.finder(),"body",party.body(),
            "player",party.player(),"gate",party.gate(),"party",party.party(),"instance",party.instance());
        for(var entry:expected.entrySet())if(!proof.hasUUID(entry.getKey())||!entry.getValue().equals(proof.getUUID(entry.getKey())))return null;
        return discovery.finder().equals(party.finder())?party.finder():null;
    }
    @SubscribeEvent public static void npcTick(EntityTickEvent.Post event){
        if(event.getEntity() instanceof HunterEntity hunter&&!hunter.level().isClientSide&&hunter.tickCount%20==0
                &&ModList.get().isLoaded("hunter_society"))
        {
            com.huntersandgates.society.commerce.NpcAegisEscrow.tick(hunter);
            com.huntersandgates.society.commerce.NpcAuthorityEscrow.tick(hunter);
        }
    }
    static ItemStack core(UniqueAegisLedger.Discovery discovery){
        var stack=new ItemStack(ArtifactContent.AEGIS_CORE.get());
        CustomData.update(DataComponents.CUSTOM_DATA,stack,root->{
            var tag=new CompoundTag();tag.putUUID("identity",discovery.identity());tag.putUUID("token",discovery.token());
            root.put(CORE_TOKEN,tag);
        });
        return stack;
    }
    public static boolean authentic(UniqueAegisLedger.Discovery discovery,UUID finder,ItemStack stack){
        if(discovery==null||finder==null||!finder.equals(discovery.finder())||stack==null
            ||!stack.is(ArtifactContent.AEGIS_CORE.get())||stack.getCount()!=1)return false;
        var data=stack.get(DataComponents.CUSTOM_DATA);
        if(data==null)return false;
        var root=data.copyTag();
        if(!root.contains(CORE_TOKEN,Tag.TAG_COMPOUND))return false;
        var tag=root.getCompound(CORE_TOKEN);
        return tag.hasUUID("identity")&&tag.hasUUID("token")&&tag.getUUID("identity").equals(discovery.identity())
            &&tag.getUUID("token").equals(discovery.token());
    }
    private NativeAegisDiscovery(){}
}
