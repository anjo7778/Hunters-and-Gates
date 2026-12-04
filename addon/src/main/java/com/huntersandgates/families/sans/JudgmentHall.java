package com.huntersandgates.families.sans;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.progression.MasteryEvidence;
import static com.huntersandgates.families.sans.JudgmentTrialProgress.Trial;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.solocraft.api.HunterMana;
import static com.huntersandgates.families.sans.JudgmentTrialRules.Chamber;
import static com.huntersandgates.families.sans.JudgmentTrialRules.Kind;
import static com.huntersandgates.families.sans.JudgmentArenaLayout.*;

/** Actual ordered Judgment encounters. One isolated hall per server.
 * Only native combat, paid casts, actual movement and observed deaths issue witnesses.
 * This class never assigns a native Vessel, skill, Authority, experience or mana.
 */
public final class JudgmentHall {
    public static final ResourceKey<Level> DIMENSION=ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath("huntersgates","judgment_hall"));
    private static final String TAG="huntersgates_judgment_attempt";
    private static final Map<MinecraftServer,Session> ACTIVE=new IdentityHashMap<>();
    private static final net.minecraft.server.level.TicketType<UUID> ROOM_TICKET=net.minecraft.server.level.TicketType.create("huntersgates_judgment",UUID::compareTo);
    private static final System.Logger LOG=System.getLogger(JudgmentHall.class.getName());
    private static boolean nativeHooksRegistered;
    private static final Set<String> BONES=Set.of("bone_barrage","sans_bone_lance","sans_bone_spikes","sans_bone_prison","sans_bone_wall","sans_bone_wave","sans_bone_storm","sans_blue_bones","sans_orange_bones","sans_bone_fortress","sans_bone_cage");
    private static final Set<String> SOUL=Set.of("sans_blue_soul","sans_soul_slam","sans_soul_impact","sans_soul_immobilization","sans_soul_grip","sans_soul_crush","sans_soul_drain","sans_soul_levitation","sans_karmic_retribution","sans_gravity_reversal","sans_advanced_telekinesis");
    private static final Set<String> SHORTCUTS=Set.of("shortcut","sans_chain_shortcut","sans_emergency_shortcut","sans_spatial_pursuit","sans_spatial_exchange");
    private enum Purpose { CERTIFICATION, PRACTICE, FRAGMENT, CLAIM_RECOVERY }
    private JudgmentHall(){}
    static void register(IEventBus bus){
        if(nativeHooksRegistered)return;nativeHooksRegistered=true;
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event)->event.enqueueWork(()->{
            yesman.epicfight.api.event.EpicFightEventHooks.Player.CAST_SKILL.registerEvent(cast->{
                if(!(cast.getPlayerPatch() instanceof yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch patch)
                        ||cast.getSkillContainer()==null||cast.getSkillContainer().getSkill()==null)return;
                var category=cast.getSkillContainer().getSkill().getCategory();
                if((category==yesman.epicfight.skill.SkillCategories.BASIC_ATTACK||category==yesman.epicfight.skill.SkillCategories.WEAPON_INNATE)
                        &&!permitsNativeAttack(patch.getOriginal()))cast.cancel();
            },"huntersgates:judgment_sanctuary_skill",Integer.MAX_VALUE);
            yesman.epicfight.api.event.EpicFightEventHooks.Player.COMBO_ATTACK.registerEvent(attack->{
                if(!permitsNativeAttack(attack.getPlayerPatch().getOriginal()))attack.cancel();
            },"huntersgates:judgment_sanctuary_combo",Integer.MAX_VALUE);
        }));
    }
    private static boolean hall(Level level){return level.dimension().equals(DIMENSION);}
    private static Session session(Entity entity){
        return entity!=null&&entity.level() instanceof ServerLevel level?ACTIVE.get(level.getServer()):null;
    }
    private static boolean eligible(ServerPlayer p){
        return p!=null&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()
                &&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&!HunterMana.isFree(p)&&PowerCombat.eligible(p,com.huntersandgates.power.PowerFamily.SANS);
    }
    private static boolean known(ServerPlayer p,String id){
        var ability=PowerCatalog.get().abilities().get(id);
        return ability!=null&&PowerEvolution.canUse(p,ability)&&NativeHunterAccess.hasLearned(p,ability.name());
    }
    static String enter(ServerPlayer p){
        var saved=JudgmentTrialStore.read(p).orElse(null);
        Trial chosen=saved!=null&&saved.activeTrial()!=null?saved.activeTrial():
                saved!=null&&!saved.certified(Trial.TRANSCENDENCE)&&SansQualification.mayEnterTranscendent(p)?Trial.TRANSCENDENCE:Trial.JOB_CHANGE;
        return enter(p,chosen);
    }
    static String enter(ServerPlayer p,Trial trial){return enter(p,trial,
            SansAuthorityProgression.mayRecoverClaim(p,trial)?Purpose.CLAIM_RECOVERY:Purpose.CERTIFICATION);}
    static String practice(ServerPlayer p,Trial trial){return enter(p,trial,Purpose.PRACTICE);}
    static String fragmentChallenge(ServerPlayer p){return enter(p,Trial.TRANSCENDENCE,Purpose.FRAGMENT);}
    private static String enter(ServerPlayer p,Trial trial,Purpose purpose){
        if(trial==null)return "Choose an authored Judgment trial.";
        boolean practice=purpose==Purpose.PRACTICE,fragment=purpose==Purpose.FRAGMENT;
        if(!eligible(p)||p.isPassenger()||!p.level().dimension().equals(Level.OVERWORLD))return "Enter from supported Overworld ground as a survival Sans owner.";
        String reason=SansQualification.lockReason(p,trial);if(!practice&&!reason.isEmpty())return reason;
        if(fragment&&(!SansQualification.newTranscendent(p)||!SansAuthorityProgression.mayEarnFragment(p)))
            return "A qualified Transcendent owner with an unclaimed Judgment fragment is required.";
        if(purpose==Purpose.CLAIM_RECOVERY&&!SansAuthorityProgression.mayRecoverClaim(p,trial))
            return "Claim recovery requires the earlier certificate and the current native qualification prerequisites.";
        var server=p.getServer();var level=server.getLevel(DIMENSION);
        if(level==null)return "Judgment Hall dimension is unavailable.";
        if(ACTIVE.containsKey(server)||!level.players().isEmpty()||JudgmentReturnStore.pending(p)||hall(p.level()))
            return "A hall session or return recovery is already active.";
        if(level.getDifficulty()==Difficulty.PEACEFUL)return "The trial requires hostile native mobs; Peaceful is not supported.";
        if(!com.huntersandgates.platform.PowerTargets.standable(p,p.position()))return "Enter from supported, unobstructed ground.";
        // No live session exists here. A continuous checkpoint left by a crash
        // cannot resume after its timer and live encounter evidence disappeared.
        JudgmentTrialStore.interrupted(p);
        var save=JudgmentTrialStore.read(p).orElse(null);
        if(save==null)return "Saved trial data is unavailable and has been preserved.";
        if(practice&&!save.certified(trial))return "Practice requires the completed trial certificate.";
        if(purpose==Purpose.CERTIFICATION&&save.certified(trial))return "Already certified. Practice does not grant unique rewards.";
        if(purpose!=Purpose.CERTIFICATION&&save.activeTrial()!=null)return "Finish or abandon the active certification attempt before this challenge.";
        if(save.activeTrial()!=null&&save.activeTrial()!=trial)return "Finish or abandon the other trial attempt before entering this one.";
        if(!trial.continuous()&&(BONES.stream().filter(id->known(p,id)).count()<(trial==Trial.JOB_CHANGE?3:2)||!known(p,"shortcut")||SOUL.stream().noneMatch(id->known(p,id))))
            return "Learn three of the trial bone techniques, Hunter Shortcut and a soul technique before entering.";
        if(!JudgmentReturnStore.journal(p))return "Could not journal the native return location.";
        var proof=purpose!=Purpose.CERTIFICATION?JudgmentTrialRules.Attempt.resume(p.getUUID(),UUID.randomUUID(),trial,0):JudgmentTrialStore.beginOrResume(p,trial).orElse(null);
        if(proof==null){JudgmentReturnStore.recover(p);return "Could not reserve the native trial checkpoint.";}
        var s=new Session(p,level,proof,purpose);ACTIVE.put(server,s);
        try{
            if(!s.start())throw new IllegalStateException("Arena could not admit its real entities");
            return practice?"Practice entered. Native costs and ordinary death apply; no unique certificate or reward can be earned.":fragment
                    ?"Judgment fragment challenge entered. Complete the entire Transcendence trial in this visit; no earlier room is credited."
                    :purpose==Purpose.CLAIM_RECOVERY?"Claim recovery entered. Complete the entire continuous trial to restore its missing claim; your earlier certificate is preserved."
                    :trial.continuous()?"Continuous Judgment trial entered. Leaving, dying or disconnecting restarts the whole attempt."
                    :"Trial of Judgment entered. Complete the marked objectives. /hunterjudgment leave keeps completed rooms.";
        }catch(RuntimeException failure){LOG.log(System.Logger.Level.ERROR,"Judgment arena admission failed",failure);finish(s,true);return "Arena admission failed; return recovery retained.";}
    }
    static String leave(ServerPlayer p,boolean abandon){
        var s=session(p);
        if(s==null||s.owner!=p){
            if(hall(p.level())||JudgmentReturnStore.pending(p))JudgmentReturnStore.recover(p);
            if(abandon){
                var saved=JudgmentTrialStore.read(p).orElse(null);
                if(saved!=null&&saved.attempt()!=null&&JudgmentTrialStore.abandon(p,saved.attempt()))return "Trial abandoned. Previous certificates preserved.";
            }
            return "No active Judgment encounter.";
        }
        if(abandon&&s.purpose==Purpose.CERTIFICATION&&!JudgmentTrialStore.abandon(p,s.proof.id()))return "Checkpoint could not be abandoned safely.";
        boolean continuous=s.proof.trial().continuous()||s.purpose==Purpose.FRAGMENT;
        finish(s,true);return abandon?"Trial abandoned.":continuous?"Returned; this continuous challenge must restart.":"Returned; completed chamber checkpoints preserved.";
    }
    static String status(ServerPlayer p){
        var s=session(p);return s==null||s.owner!=p?"No active hall encounter.":s.status();
    }
    private static void finish(Session s,boolean recover){
        if(!ACTIVE.remove(s.level.getServer(),s))return;
        s.clearRoom();PowerCombat.clear(s.owner);JudgmentTrialStore.interrupted(s.owner);
        if(recover&&s.owner.isAlive())JudgmentReturnStore.recover(s.owner);
    }
    public static boolean isTrialEntity(Entity entity){return entity!=null&&hall(entity.level())&&entity.getPersistentData().contains(TAG);}
    /** Native target adapters consult actual active encounter ownership, never an entity-supplied flag. */
    public static boolean protectedTarget(Entity target){
        var s=session(target);return s!=null&&s.sanctuary&&s.enemies.get(target.getUUID())==target;
    }
    private static boolean permitsNativeAttack(Entity actor){
        var s=session(actor);if(s==null||s.owner!=actor||!s.sanctuary)return true;
        s.sanctuaryViolated=true;s.tell("Sanctuary: native attack admission refused. This restraint attempt must restart.");return false;
    }
    /** Refuse offensive admission before native mana/cooldown payment during announced sanctuary. */
    public static boolean permitsAbilityAdmission(LivingEntity actor,String abilityId){
        var s=session(actor);if(s==null||s.owner!=actor||!s.sanctuary)return true;
        var ability=PowerCatalog.get().abilities().get(abilityId);
        boolean peaceful=ability!=null&&!ability.steps().isEmpty()&&ability.steps().stream().allMatch(JudgmentHall::peacefulStep);
        if(!peaceful){s.sanctuaryViolated=true;s.tell("Sanctuary: offensive admission refused. This restraint attempt must restart.");}
        return peaceful;
    }
    private static boolean peacefulStep(PowerCatalog.Step step){
        if(step.number("damage",0)!=0||step.number("reflection",0)!=0||step.number("fire_ticks",0)!=0)return false;
        return Set.of(PowerCatalog.Operator.HEAL,PowerCatalog.Operator.REPAIR,PowerCatalog.Operator.REVIVE,
                        PowerCatalog.Operator.BUFF,PowerCatalog.Operator.TELEPORT,PowerCatalog.Operator.DASH,
                        PowerCatalog.Operator.PHASE,PowerCatalog.Operator.BARRIER).contains(step.type())
                ||step.type()==PowerCatalog.Operator.AUTOMATIC_DEFENSE&&Set.of("sans_dodge","emergency_shortcut").contains(step.text("mode",""))
                ||Set.of(PowerCatalog.Operator.BEAM,PowerCatalog.Operator.BONE_FIELD,PowerCatalog.Operator.FORMATION).contains(step.type())&&step.text("behavior","").equals("shield")
                ||step.type()==PowerCatalog.Operator.EXTENSION&&Set.of("sans:phantom_step","sans:dimensional_shortcut",
                        "sans:shortcut_anchor","sans:battle_trance","sans:osteoforge","sans:infinite_corridor").contains(step.text("handler",""));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void attack(AttackEntityEvent event){
        if(!permitsNativeAttack(event.getEntity()))event.setCanceled(true);
    }
    private static Vec3 position(Cell c){return new Vec3(c.x()+.5,c.y(),c.z()+.5);}
    static void build(ServerLevel level,int room){
        if(!hall(level))throw new IllegalArgumentException("Judgment geometry is restricted to its own dimension");
        int cx=center(room);
        for(int x=Math.floorDiv(cx-RADIUS,16);x<=Math.floorDiv(cx+RADIUS,16);x++)
            for(int z=Math.floorDiv(-RADIUS,16);z<=Math.floorDiv(RADIUS,16);z++)
                level.getChunkAt(new BlockPos(x*16,FEET,z*16));
        // A fixed 25x25x10 footprint, not a player-selected or arbitrary world region.
        for(int x=cx-RADIUS;x<=cx+RADIUS;x++)for(int z=-RADIUS;z<=RADIUS;z++){
            for(int y=FLOOR;y<=ROOF;y++){
                boolean boundary=Math.abs(x-cx)==RADIUS||Math.abs(z)==RADIUS;
                var block=boundary||y==ROOF?Blocks.BEDROCK:y==FLOOR?Blocks.DEEPSLATE_TILES:Blocks.AIR;
                if(y==FLOOR&&!boundary&&(x-cx)%6==0&&z%6==0)block=Blocks.SEA_LANTERN;
                level.setBlock(new BlockPos(x,y,z),block.defaultBlockState(),3);
            }
        }
        if(room==Chamber.SPACE.ordinal())for(var seal:seals(room))
            level.setBlock(new BlockPos(seal.x(),seal.y(),seal.z()),Blocks.CRYING_OBSIDIAN.defaultBlockState(),3);
        else for(int dx:new int[]{-5,5})for(int z:new int[]{-4,4})for(int y=FEET;y<FEET+3;y++)
            level.setBlock(new BlockPos(cx+dx,y,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState(),3);
    }
    private static String branch(String id){
        if(id==null||!id.startsWith("sans_")&&!Set.of("bone_barrage","gaster_blaster","shortcut").contains(id))return null;
        if(id.equals("sans_osteoforge"))return "osteoforge";
        if(id.equals("sans_soul_restoration")||id.equals("sans_skeletal_reconstruction")||id.equals("sans_revival"))return "vitality";
        if(BONES.contains(id)||id.contains("bone_")||id.equals("sans_skeletal_cataclysm"))return "bone";
        if(SOUL.contains(id)||id.contains("soul_")||id.contains("gravity")||id.contains("telekinesis"))return "soul";
        if(SHORTCUTS.contains(id)||id.contains("spatial")||id.contains("shortcut")
                ||Set.of("sans_causality_lock","sans_infinite_corridor","sans_phantom_step","sans_instinctive_dodge").contains(id))return "spatial";
        if(id.contains("blaster")||id.contains("colossus")||Set.of("sans_crossfire","sans_concentrated_judgment","sans_gaster_constellation","sans_judgment_rain","sans_gaster_armageddon").contains(id))return "blaster";
        return null;
    }
    private static final class Session {
        final ServerPlayer owner;final ServerLevel level;final Purpose purpose;
        final long attemptStarted;
        JudgmentTrialRules.Attempt proof;Chamber chamber;
        final Map<UUID,Mob> enemies=new LinkedHashMap<>();
        final Set<UUID> killed=new HashSet<>();
        final Set<String> paidBones=new HashSet<>();
        final Set<UUID> soulTargets=new HashSet<>();
        final Set<Integer> visitedSeals=new HashSet<>();
        final Map<BlockPos,BlockState> cageBlocks=new LinkedHashMap<>();
        long start,lastTick=-1,lastGuard=-100,lastMelee=-100;
        long lastPersonalOutcome=-100,lastPersonalSecond=-100;
        JudgmentTrialEvidence evidence;
        net.minecraft.world.level.ChunkPos roomTicket;
        int checkpoint,boneEvasions,formationOutcomes,weaponSwitches,heals,addWaves;
        long nextBoneWave,boneStrike=-1,nextDuelist=-1,duelistStrike=-1,nextChannel=-1,channelStrike=-1;
        long lastColossusHit=-1,lastColossusSecond=-1;
        double boneLane,wounded;Vec3 duelistAim;UUID channelTarget,colossusSource;
        int melee,guards,wave,clearedWaves,evasions,phase=1,bossActions,attackCount,elapsed;
        long cageUntil=-1,sweepStart=-1,eruptionAt=-1;
        final List<Vec3> eruptionRings=new ArrayList<>();int eruptionIndex;
        boolean phaseOneBeam,phaseOnePhysical,phaseTwoCage,phaseThreeSweep,phaseThreeRings;
        Vec3 sweepBase;boolean sweepHit;
        JudgmentColossus boss;
        Vec3 lastPosition,hazard,facing=new Vec3(0,0,1),rayStart,rayEnd;
        long strike=-1,nextHazard,attackAt=-1,recoverAt;
        boolean hazardEvaded,bossAttacked,spawnedWave,transitioning;
        String attack="";
        boolean sanctuary,sanctuaryViolated,sanctuaryWarned;
        int sanctuaries;long sanctuaryUntil=-1;
        final Map<UUID,Boolean> sanctuaryAi=new HashMap<>(),sanctuaryInvulnerability=new HashMap<>();
        Vec3 secondBeamOrigin,secondBeamEnd;long secondBeamAt=-1;
        Session(ServerPlayer p,ServerLevel level,JudgmentTrialRules.Attempt proof,Purpose purpose){
            owner=p;this.level=level;this.proof=proof;this.purpose=purpose;attemptStarted=level.getGameTime();
        }
        boolean live(){
            return ACTIVE.get(level.getServer())==this&&eligible(owner)&&(purpose==Purpose.PRACTICE?JudgmentTrialStore.read(owner).filter(s->s.certified(proof.trial())).isPresent()
                    :purpose==Purpose.FRAGMENT?SansQualification.newTranscendent(owner)&&SansAuthorityProgression.mayEarnFragment(owner)
                    :purpose==Purpose.CLAIM_RECOVERY?SansAuthorityProgression.mayRecoverClaim(owner,proof.trial())
                    :JudgmentTrialStore.ready(owner,proof.trial()))&&owner.level()==level&&!transitioning
                    &&!owner.isPassenger()
                    &&inside(chamber.ordinal(),owner.getX(),owner.getY(),owner.getZ())
                    &&level.players().stream().allMatch(p->p==owner);
        }
        boolean accepts(Mob mob){return mob!=null&&enemies.get(mob.getUUID())==mob&&!killed.contains(mob.getUUID());}
        boolean advanced(){return proof.trial()!=Trial.JOB_CHANGE;}
        boolean authority(){return proof.trial()==Trial.AUTHORITY;}
        boolean ascension(){return proof.trial()==Trial.ASCENSION;}
        String status(){return switch(chamber){
            case BONES -> "Bones: "+killed.size()+"/"+(advanced()?3:8)+" guardians; "+paidBones.size()+"/"+(advanced()?2:3)+" useful paid roots"+(advanced()?"; "+proof.count(Kind.PAID_TECHNIQUE)+"/6 outcomes; "+boneEvasions+"/3 waves evaded.":".");
            case ARSENAL -> "Arsenal: "+melee+"/12 melee hits; "+guards+"/3 real guards; defeat the duelist.";
            case ENDURANCE -> "Endurance: "+Math.min(90,proof.combatTicks()/20)+"/90 combat seconds; "+clearedWaves+"/3 waves.";
            case SPACE -> "Space: "+visitedSeals.size()+"/4 seals; "+evasions+"/4 paid evasions"+(advanced()?"; "+guards+"/2 real defenses.":".");
            case SOUL -> "Soul: "+killed.size()+"/3 guardians; "+soulTargets.size()+"/3 paid outcomes"+(advanced()?"; "+proof.count(Kind.CHANNEL_INTERRUPT)+"/1 interrupted channel.":".");
            case BLASTERS -> "Blasters: "+formationOutcomes+"/3 formation outcomes; personal combat "+proof.personalSeconds()+"/20 seconds and "+proof.count(Kind.PERSONAL_OUTCOME)+"/6 outcomes across 3 targets; clear room.";
            case OSTEOFORGE -> "Osteoforge: spear "+proof.formHits("spear")+"/2, staff "+proof.formHits("staff")+"/2, eclipse "+proof.formHits("eclipse")+"/2; "+guards+"/2 defenses; "+weaponSwitches+"/2 safe transitions.";
            case VITALITY -> "Vitality: "+proof.combatTicks()/20+"/60 combat seconds; "+clearedWaves+"/2 waves; "+heals+"/2 paid hostile-wound heals (5% max HP each).";
            case RESTRAINT -> "Restraint: "+proof.combatTicks()/20+"/60 combat seconds; "+killed.size()+"/4 guardians; "+proof.branchCount()+"/2 attack branches; "+sanctuaries+"/2 sanctuary intervals.";
            case RESISTANCE -> "Resistance: "+proof.combatTicks()/20+"/60 combat seconds; "+soulTargets.size()+"/3 non-displacement soul outcomes; "+killed.size()+"/3 guardians"
                    +(ascension()?"; "+evasions+"/3 paid safe evasions; "+heals+"/2 paid wound heals.":"; "+proof.count(Kind.ROOT_OUTCOME)+"/3 other-branch damage outcomes.");
            case COORDINATION -> "Coordination: "+proof.combatTicks()/20+"/60 combat seconds; "+proof.count(Kind.ROOT_OUTCOME)+"/6 useful outcomes across "+proof.branchCount()+"/3 branches; "+guards+"/2 defenses; personal combat "+proof.personalSeconds()+"/20 seconds; "+clearedWaves+"/2 waves.";
            case COMMAND -> "Command: "+proof.combatTicks()/20+"/60 combat seconds; "+melee+"/3 native weapon outcomes; "+formationOutcomes+"/3 formation outcomes; "+proof.count(Kind.PERSONAL_OUTCOME)+"/6 personal outcomes across 3 targets; "+clearedWaves+"/3 waves.";
            case COLOSSUS -> "Judgment Colossus: phase "+phase+"/3"+(proof.trial()==Trial.TRANSCENDENCE?"; "+proof.combatTicks()/20+"/120 combat seconds; useful paid roots "+proof.rootCount()+"/4; branches "+proof.branchCount()+"/3."
                    :ascension()?"; "+proof.combatTicks()/20+"/60 combat seconds; whole-attempt advanced roots "+proof.attemptRootCount()+"/3 across "+proof.attemptBranchCount()+"/2 branches; "+Math.max(0,(12000-(level.getGameTime()-attemptStarted))/20)+" seconds remain.":".");
        };}
        boolean start(){
            transitioning=true;chamber=proof.chamber();checkpoint=proof.checkpoint();
            if(chamber==null)return false;
            clearRoom();
            build(level,chamber.ordinal());
            roomTicket=new net.minecraft.world.level.ChunkPos(new BlockPos(center(chamber.ordinal()),FEET,0));
            // The 25x25 room crosses chunk borders. Radius three keeps every
            // intersecting chunk entity-ticking, including negative coordinates.
            level.getChunkSource().addRegionTicket(ROOM_TICKET,roomTicket,3,proof.id());
            PowerCombat.clear(owner);var at=position(entry(chamber.ordinal()));
            if(owner.level()==level)owner.connection.teleport(at.x,at.y,at.z,0,0);
            else owner.teleportTo(level,at.x,at.y,at.z,0,0);
            if(owner.level()!=level)return false;
            owner.setDeltaMovement(Vec3.ZERO);owner.fallDistance=0;
            start=level.getGameTime();lastTick=-1;lastGuard=lastMelee=-100;melee=guards=wave=clearedWaves=evasions=0;
            lastPersonalOutcome=lastPersonalSecond=-100;
            phase=1;bossActions=attackCount=elapsed=0;strike=attackAt=sweepStart=cageUntil=-1;recoverAt=start+30;nextHazard=start+20;
            sweepBase=null;sweepHit=false;eruptionAt=-1;eruptionRings.clear();eruptionIndex=0;
            phaseOneBeam=phaseOnePhysical=phaseTwoCage=phaseThreeSweep=phaseThreeRings=false;
            hazard=null;rayStart=rayEnd=null;hazardEvaded=bossAttacked=spawnedWave=false;
            paidBones.clear();soulTargets.clear();visitedSeals.clear();
            boneEvasions=formationOutcomes=weaponSwitches=heals=addWaves=0;wounded=0;
            nextBoneWave=start+40;boneStrike=-1;nextDuelist=start+40;duelistStrike=-1;
            nextChannel=start+40;channelStrike=-1;channelTarget=colossusSource=null;lastColossusHit=lastColossusSecond=-1;
            sanctuary=sanctuaryViolated=sanctuaryWarned=false;sanctuaries=0;sanctuaryUntil=-1;
            secondBeamAt=-1;secondBeamOrigin=secondBeamEnd=null;
            lastPosition=owner.position();transitioning=false;
            boolean spawned=switch(chamber){
                case BONES -> spawnGroup(advanced()?3:8,"Bone Guardian",advanced()?3.0:1.2);
                case ARSENAL,OSTEOFORGE -> spawnDuelist();
                case ENDURANCE,VITALITY,COORDINATION,COMMAND -> spawnWave(1);
                case SPACE -> !advanced()||spawnGroup(2,"Spatial Sentinel",2.0);
                case SOUL -> spawnGroup(3,"Soul Guardian",1.8);
                case COLOSSUS -> spawnBoss();
                case BLASTERS -> spawnGroup(4,"Formation Guardian",4.0);
                case RESTRAINT -> spawnGroup(4,"Restraint Guardian",4.0);
                case RESISTANCE -> spawnGroup(3,"Resistant Guardian",4.5);
            };
            if(!spawned||!armWatch())return false;
            tell("Chamber "+(checkpoint+1)+"/"+JudgmentTrialRules.chamberCount(proof.trial())+" — "+status());return true;
        }
        boolean armWatch(){
            if(evidence!=null)evidence.close();
            evidence=JudgmentTrialEvidence.open(owner,this::live,
                    target->target==owner||target instanceof Mob mob&&enemies.get(mob.getUUID())==mob,this::outcome);
            return evidence!=null;
        }
        void clearRoom(){
            endSanctuary();
            if(roomTicket!=null){level.getChunkSource().removeRegionTicket(ROOM_TICKET,roomTicket,3,proof.id());roomTicket=null;}
            if(evidence!=null){evidence.close();evidence=null;}
            for(var mob:enemies.values())if(!mob.isRemoved())mob.discard();
            enemies.clear();killed.clear();boss=null;clearCage();
        }
        boolean spawnGroup(int count,String name,double hp){
            var points=guardians(chamber.ordinal());
            for(int i=0;i<count;i++){
                var mob=EntityType.HUSK.create(level);if(mob==null)return false;
                var at=position(points.get(i));mob.setPos(at.x,at.y,at.z);
                mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(28,owner.getMaxHealth()*hp+(NativeHunterAccess.strength(owner)+NativeHunterAccess.intelligence(owner))*.8));
                mob.setHealth(mob.getMaxHealth());mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.clamp(owner.getMaxHealth()*.15,3,18));
                if(chamber==Chamber.RESISTANCE)mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                if(!add(mob,name))return false;
            }
            return true;
        }
        boolean spawnDuelist(){
            var mob=EntityType.HUSK.create(level);if(mob==null)return false;
            mob.setPos(center(chamber.ordinal())+.5,FEET,3.5);
            mob.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(120,owner.getMaxHealth()*6+(NativeHunterAccess.strength(owner)+NativeHunterAccess.intelligence(owner))*2));
            mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.clamp(owner.getMaxHealth()*.18,4,24));
            mob.setHealth(mob.getMaxHealth());return add(mob,"Arsenal Duelist");
        }
        boolean spawnWave(int next){
            wave=next;spawnedWave=true;return spawnGroup(next+2,
                    chamber==Chamber.COORDINATION?"Coordination Guardian "+next:chamber==Chamber.COMMAND?"Command Guardian "+next:"Endurance Guardian "+next,
                    proof.trial().continuous()?2.2:1.1);
        }
        boolean spawnBoss(){
            boss=JudgmentRegistration.BOSS.get().create(level);if(boss==null)return false;
            boss.setPos(center(chamber.ordinal())+.5,FEET,2.5);
            // Native current stats remain the scaling inputs, including any
            // genuinely qualified higher-rank stats; no display rank multiplier.
            boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(240,(owner.getMaxHealth()*10+(NativeHunterAccess.strength(owner)+NativeHunterAccess.intelligence(owner))*4)
                    *(authority()?1.5:advanced()?1.25:1)));boss.setHealth(boss.getMaxHealth());
            if(!add(boss,"Judgment Colossus"))return false;
            boss.present("assemble",level.getGameTime()+22,facing,null,null);
            return witness(Kind.BOSS_PHASE,boss.getUUID(),"phase_1");
        }
        boolean add(Mob mob,String name){
            if(!inside(chamber.ordinal(),mob.getX(),mob.getY(),mob.getZ())
                    ||!PowerCombat.isLoadedAndUnobstructed(level,mob,mob.getBoundingBox()))return false;
            mob.setPersistenceRequired();mob.setCanPickUpLoot(false);mob.setCustomName(Component.literal(name));
            mob.getPersistentData().putString(TAG,proof.id().toString());
            mob.getPersistentData().putBoolean("huntersgates_mastery_farm",true);
            enemies.put(mob.getUUID(),mob);
            if(!level.addFreshEntity(mob)){enemies.remove(mob.getUUID());mob.discard();return false;}
            mob.setTarget(owner);return true;
        }
        boolean witness(Kind kind,UUID source,String detail){
            if(!live()||proof.chamber()!=chamber)return false;
            return proof.accept(new JudgmentTrialRules.Witness(owner.getUUID(),proof.id(),chamber,kind,source,level.getGameTime(),detail));
        }
        boolean witness(Kind kind,UUID source,String detail,UUID target){
            if(!live()||proof.chamber()!=chamber)return false;
            return proof.accept(new JudgmentTrialRules.Witness(owner.getUUID(),proof.id(),chamber,kind,source,level.getGameTime(),detail,target));
        }
        void outcome(JudgmentTrialEvidence.Outcome value){
            if(!live()||proof.chamber()!=chamber)return;
            String ability=value.ability();UUID target=value.target();
            boolean useful=value.kind()==JudgmentTrialEvidence.Kind.DAMAGE||value.kind()==JudgmentTrialEvidence.Kind.CONTROL;
            if(sanctuary&&useful){sanctuaryViolated=true;return;}
            if(useful)personal(value.event(),ability,target);
            if(ascension())attemptRoot(value.event(),ability,target);
            if(chamber==Chamber.BONES&&useful&&BONES.contains(ability)
                    &&witness(Kind.PAID_TECHNIQUE,value.event(),ability,target))paidBones.add(ability);
            if(chamber==Chamber.SOUL&&useful&&SOUL.contains(ability)){
                if(!soulTargets.contains(target)&&witness(Kind.SOUL_OUTCOME,target,ability,target))soulTargets.add(target);
                if(advanced()&&target.equals(channelTarget)&&channelStrike>level.getGameTime()
                        &&witness(Kind.CHANNEL_INTERRUPT,value.event(),ability,target))stopChannel();
            }
            if((chamber==Chamber.SPACE&&advanced()||chamber==Chamber.COORDINATION)&&value.kind()==JudgmentTrialEvidence.Kind.DEFENSE
                    &&witness(Kind.GUARD,value.event(),ability,target))guards++;
            if((chamber==Chamber.SPACE||chamber==Chamber.RESISTANCE&&ascension())&&value.kind()==JudgmentTrialEvidence.Kind.TELEPORT&&SHORTCUTS.contains(ability)
                    &&hazard!=null&&!hazardEvaded&&level.getGameTime()<strike&&value.from()!=null&&value.to()!=null
                    &&value.from().distanceToSqr(hazard)<2.56&&value.to().distanceToSqr(hazard)>=9
                    &&witness(Kind.SAFE_EVASION,value.event(),ability,target)){hazardEvaded=true;evasions++;}
            if((chamber==Chamber.BLASTERS||chamber==Chamber.COMMAND)&&value.kind()==JudgmentTrialEvidence.Kind.DAMAGE){
                var cast=PowerCatalog.get().abilities().get(ability);
                if(cast!=null&&cast.steps().stream().anyMatch(step->step.integer("node_count",0)>0)
                        &&witness(Kind.FORMATION_OUTCOME,value.event(),ability,target))formationOutcomes++;
            }
            if((chamber==Chamber.VITALITY||chamber==Chamber.RESISTANCE&&ascension())&&value.kind()==JudgmentTrialEvidence.Kind.HEAL&&ability.equals("sans_soul_restoration")){
                double restored=Math.min(wounded,value.amount());wounded=Math.max(0,wounded-value.amount());
                if(restored>=owner.getMaxHealth()*.05&&witness(Kind.WOUND_HEAL,value.event(),ability,target))heals++;
            }
            if(chamber==Chamber.COLOSSUS&&advanced()){
                String branch=branch(ability);
                if(branch!=null&&witness(Kind.ROOT_OUTCOME,value.event(),ability+":"+branch,target)){}
            }
            if(chamber==Chamber.RESISTANCE&&value.kind()==JudgmentTrialEvidence.Kind.DAMAGE){
                // These guardians have full native displacement resistance.
                // Credit damage, never a resisted/failed hard-control request.
                if(Set.of("sans_soul_impact","sans_soul_crush","sans_soul_drain","sans_karmic_retribution").contains(ability)){
                    if(!soulTargets.contains(target)&&witness(Kind.SOUL_OUTCOME,target,ability,target))soulTargets.add(target);
                }else if(authority()&&!"soul".equals(branch(ability)))rootOutcome(value.event(),ability,target);
            }
            if(chamber==Chamber.RESTRAINT&&value.kind()==JudgmentTrialEvidence.Kind.DAMAGE
                    ||chamber==Chamber.COORDINATION&&useful)rootOutcome(value.event(),ability,target);
        }
        void rootOutcome(UUID event,String ability,UUID target){
            String kind=branch(ability);if(kind!=null)witness(Kind.ROOT_OUTCOME,event,ability+":"+kind,target);
        }
        void personal(UUID event,String ability,UUID target){
            if(!(chamber==Chamber.BLASTERS||chamber==Chamber.COORDINATION||chamber==Chamber.COMMAND)||target==null||!enemies.containsKey(target))return;
            String kind=branch(ability);
            if(kind!=null&&Set.of("bone","soul","spatial","osteoforge").contains(kind)
                    &&witness(Kind.PERSONAL_OUTCOME,event,kind,target))lastPersonalOutcome=level.getGameTime();
        }
        void attemptRoot(UUID event,String ability,UUID target){
            var cast=PowerCatalog.get().abilities().get(ability);String kind=branch(ability);
            if(ascension()&&cast!=null&&cast.family().equals("sans")&&kind!=null&&known(owner,ability)
                    &&cast.requiredMastery().ordinal()>=com.huntersandgates.policy.PowerMastery.ADVANCED.ordinal())
                witness(Kind.ATTEMPT_ROOT,event,ability+":"+kind,target);
        }
        void stopChannel(){
            var target=channelTarget==null?null:enemies.get(channelTarget);if(target!=null)target.setNoAi(false);
            channelTarget=null;channelStrike=-1;nextChannel=level.getGameTime()+100;
        }
        void death(Mob mob){
            if(!accepts(mob)||!live())return;
            killed.add(mob.getUUID());
            switch(chamber){
                case BONES,SOUL,RESTRAINT,RESISTANCE -> witness(Kind.GUARDIAN_DEFEAT,mob.getUUID(),"");
                case ARSENAL,OSTEOFORGE -> witness(Kind.DUELIST_DEFEAT,mob.getUUID(),"");
                case COLOSSUS -> {if(mob==boss)witness(Kind.BOSS_DEFEAT,mob.getUUID(),"");}
                default -> {}
            }
        }
        boolean allDead(){return !enemies.isEmpty()&&killed.containsAll(enemies.keySet());}
        boolean addsClear(){return enemies.values().stream().filter(m->m!=boss).allMatch(m->killed.contains(m.getUUID()));}
        void tick(){
            if(!live()){finish(this,true);return;}
            long now=level.getGameTime();if(now==lastTick)return;lastTick=now;
            if(!JudgmentTrialRules.withinAttempt(proof.trial(),attemptStarted,proof.complete()?proof.completedAt():now)){
                tell("Ascension's ten-minute attempt expired. Earlier certificates are preserved; this attempt restarts.");finish(this,true);return;
            }
            if(proof.advancedFrom(checkpoint)){
                if(purpose==Purpose.CERTIFICATION&&!JudgmentTrialStore.checkpoint(owner,proof)){finish(this,true);return;}
                if(proof.complete()){
                    if(purpose==Purpose.FRAGMENT)tell(SansAuthorityProgression.completeFragmentChallenge(owner,proof));
                    else if(purpose==Purpose.CLAIM_RECOVERY)tell(SansAuthorityProgression.completeClaimRecovery(owner,proof));
                    else tell(purpose==Purpose.PRACTICE?"Practice complete. No unique certificate or reward was granted.":switch(proof.trial()){
                        case JOB_CHANGE -> "Trial of Judgment completed. Use /hunterjudgment claim for native Soul Warden selection.";
                        case TRANSCENDENCE -> "Transcendent Judgment certified. Native skill learning and job ownership are preserved.";
                        case AUTHORITY -> "Authority trial certified. Your native-compatible attunement and earned lineage decide Authority eligibility.";
                        case ASCENSION -> "Ascension trial certified. Native qualification and the complete attempt decide God of Judgment eligibility.";
                    });finish(this,true);return;
                }
                var next=proof.trial().continuous()?proof.continueAfterCheckpoint():purpose!=Purpose.CERTIFICATION
                        ?JudgmentTrialRules.Attempt.resume(owner.getUUID(),proof.id(),proof.trial(),proof.checkpoint()):JudgmentTrialStore.beginOrResume(owner,proof.trial()).orElse(null);
                if(next==null){finish(this,true);return;}proof=next;
                if(!start()){finish(this,true);}return;
            }
            if(evidence==null||!evidence.tick()){finish(this,true);return;}
            for(var mob:enemies.values())if(!killed.contains(mob.getUUID())){
                if(mob.isRemoved()||!mob.isAlive()||!inside(chamber.ordinal(),mob.getX(),mob.getY(),mob.getZ())){
                    tell("Encounter interrupted. The unfinished chamber will restart.");finish(this,true);return;
                }
                if(mob!=boss&&!mob.isNoAi()&&mob.getTarget()!=owner)mob.setTarget(owner);
            }
            // Native chunk/entity admission is asynchronous after a dimension
            // transfer. Loading time is never combat time or a free objective.
            if(!level.isPositionEntityTicking(owner.blockPosition())||enemies.values().stream()
                    .filter(mob->!killed.contains(mob.getUUID())).anyMatch(mob->!level.isPositionEntityTicking(mob.blockPosition())))return;
            if(requiredDamageExhausted()){
                tell("Required damage objectives were missed before the guardians reached their protection floor. Restart and use the marked techniques while they have health.");
                finish(this,true);return;
            }
            if(elapsed<Integer.MAX_VALUE)elapsed++;
            if((chamber==Chamber.BLASTERS||chamber==Chamber.COORDINATION)&&lastPersonalOutcome>=start
                    &&now-lastPersonalOutcome<=40&&now-lastPersonalSecond>=20&&enemies.values().stream().anyMatch(Mob::isAlive)
                    &&witness(Kind.PERSONAL_SECOND,owner.getUUID(),"recent_personal_outcome"))lastPersonalSecond=now;
            switch(chamber){
                case BONES -> {boneWave(now);if(allDead()){tell("Complete the useful bone objectives before clearing this room.");finish(this,true);return;}}
                case ARSENAL,OSTEOFORGE -> {duelist(now);if(allDead()){tell("Complete the native weapon and defense objectives before the duel ends.");finish(this,true);return;}}
                case SOUL -> {soulChannel(now);if(allDead()){tell("Complete each paid soul objective before the guardians fall.");finish(this,true);return;}}
                case ENDURANCE,VITALITY -> {
                    if(enemies.values().stream().anyMatch(m->m.isAlive()&&!killed.contains(m.getUUID())))witness(Kind.ACTIVE_TICK,null,"");
                    if(spawnedWave&&allDead()){
                        if(witness(Kind.WAVE_CLEAR,UUID.randomUUID(),"wave_"+wave))clearedWaves++;
                        spawnedWave=false;enemies.clear();killed.clear();
                    }
                    int total=chamber==Chamber.VITALITY?2:3;
                    if(!spawnedWave&&wave<total&&elapsed>=waveStart(wave+1)&&!spawnWave(wave+1)){finish(this,true);return;}
                }
                case SPACE -> space(now);
                case BLASTERS -> {if(allDead())witness(Kind.ROOM_CLEAR,UUID.randomUUID(),"");}
                case RESTRAINT -> {
                    restraint(now);
                    if(ACTIVE.get(level.getServer())!=this)return;
                    if(!sanctuary&&enemies.values().stream().anyMatch(m->m.isAlive()&&!killed.contains(m.getUUID())))witness(Kind.ACTIVE_TICK,null,"");
                    if(allDead()&&!proof.advancedFrom(checkpoint)){tell("Restraint objectives were unfinished when the final guardian fell.");finish(this,true);return;}
                }
                case RESISTANCE -> {
                    if(enemies.values().stream().anyMatch(m->m.isAlive()&&!killed.contains(m.getUUID())))witness(Kind.ACTIVE_TICK,null,"");
                    soulChannel(now);if(ascension())spatialHazard(now);
                    if(allDead()&&!proof.advancedFrom(checkpoint)){tell("Resistance objectives were unfinished when the final guardian fell.");finish(this,true);return;}
                }
                case COORDINATION,COMMAND -> {
                    if(enemies.values().stream().anyMatch(m->m.isAlive()&&!killed.contains(m.getUUID())))witness(Kind.ACTIVE_TICK,null,"");
                    if(spawnedWave&&allDead()){
                        if(witness(Kind.WAVE_CLEAR,UUID.randomUUID(),"wave_"+wave))clearedWaves++;
                        spawnedWave=false;enemies.clear();killed.clear();
                    }
                    int total=chamber==Chamber.COMMAND?3:2;
                    if(!spawnedWave&&wave<total&&elapsed>=wave*400&&!spawnWave(wave+1)){finish(this,true);return;}
                }
                case COLOSSUS -> {
                    if(advanced()&&boss!=null&&boss.isAlive())witness(Kind.ACTIVE_TICK,null,"");
                    if(boss!=null&&boss.isAlive())bossTick(now);
                }
            }
            lastPosition=owner.position();
            if(now%40==0)tell(status());
        }
        boolean requiredDamageExhausted(){
            if(!proof.trial().continuous())return false;
            var alive=enemies.values().stream().filter(Mob::isAlive).toList();
            if(alive.isEmpty())return false;
            boolean noDamageHealth=alive.stream().allMatch(m->m.getHealth()<=1.0001f);
            // Never award a hit against an invulnerable health floor. If an
            // indispensable damage witness has become impossible, fail the
            // attempt explicitly instead of leaving a permanently stuck room.
            return switch(chamber){
                case RESTRAINT -> noDamageHealth&&proof.branchCount()<2;
                case RESISTANCE -> alive.stream().anyMatch(m->m.getHealth()<=1.0001f&&!soulTargets.contains(m.getUUID()))
                        ||authority()&&noDamageHealth&&proof.count(Kind.ROOT_OUTCOME)<3;
                case COMMAND -> wave==3&&noDamageHealth&&(melee<3||formationOutcomes<3||proof.count(Kind.PERSONAL_OUTCOME)<6);
                case COORDINATION -> wave==2&&noDamageHealth&&proof.personalSeconds()<20;
                default -> false;
            };
        }
        void space(long now){
            var cells=seals(chamber.ordinal());
            for(int i=0;i<cells.size();i++){
                var seal=cells.get(i);if(!visitedSeals.contains(i)&&position(new Cell(seal.x(),FEET,seal.z())).distanceToSqr(owner.position())<1.2
                        &&witness(Kind.SEAL,UUID.nameUUIDFromBytes((proof.id()+":seal:"+i).getBytes(StandardCharsets.UTF_8)),"seal_"+i)){
                    visitedSeals.add(i);level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,seal.x()+.5,FEET+.5,seal.z()+.5,18,.25,.3,.25,.01);
                }
            }
            spatialHazard(now);
        }
        void spatialHazard(long now){
            if(hazard==null&&now>=nextHazard){hazard=owner.position();strike=now+HAZARD_WARNING;hazardEvaded=false;}
            if(hazard!=null){
                if(now<strike){if(now%4==0)mark(hazard,1.6);}
                else{if(owner.position().distanceToSqr(hazard)<2.56)owner.hurt(owner.damageSources().magic(),(float)Math.clamp(owner.getMaxHealth()*.12,3,40));
                    hazard=null;nextHazard=now+76;}
            }
        }
        void restraint(long now){
            if(sanctuary){
                if(now<sanctuaryUntil){if(now%10==0)for(var mob:enemies.values())if(mob.isAlive())mark(mob.position(),1.4);return;}
                boolean clean=!sanctuaryViolated;endSanctuary();
                if(!clean){tell("Restraint failed: an attack was attempted during the announced sanctuary. Restart the trial.");finish(this,true);return;}
                if(witness(Kind.SANCTUARY,UUID.nameUUIDFromBytes((proof.id()+":sanctuary:"+sanctuaries).getBytes(StandardCharsets.UTF_8)),"protected_interval"))sanctuaries++;
                sanctuaryWarned=false;return;
            }
            if(sanctuaries>=2)return;
            int begins=sanctuaries==0?300:800;
            if(elapsed>=begins-40&&!sanctuaryWarned){sanctuaryWarned=true;tell("Sanctuary in two seconds — cease all attacks until the protection ends.");}
            if(elapsed<begins)return;
            // Revoke owned offense before native target protection begins;
            // a paid persistent source cannot keep hitting through sanctuary.
            PowerCombat.clear(owner);sanctuary=true;sanctuaryViolated=false;sanctuaryUntil=now+60;
            for(var mob:enemies.values())if(mob.isAlive()){
                sanctuaryAi.put(mob.getUUID(),mob.isNoAi());sanctuaryInvulnerability.put(mob.getUUID(),mob.isInvulnerable());
                mob.setInvulnerable(true);mob.setNoAi(true);mob.getNavigation().stop();mob.setDeltaMovement(Vec3.ZERO);
            }
            tell("Sanctuary active for three seconds — hold fire. Healing, movement and defense remain available.");
        }
        void endSanctuary(){
            for(var mob:enemies.values()){
                var ai=sanctuaryAi.remove(mob.getUUID());if(ai!=null&&mob.isNoAi())mob.setNoAi(ai);
                var invulnerability=sanctuaryInvulnerability.remove(mob.getUUID());if(invulnerability!=null&&mob.isInvulnerable())mob.setInvulnerable(invulnerability);
            }
            sanctuaryAi.clear();sanctuaryInvulnerability.clear();sanctuary=false;sanctuaryUntil=-1;
        }
        void boneWave(long now){
            if(boneStrike<0&&now>=nextBoneWave){boneLane=owner.getZ();boneStrike=now+24;tell("Bone wave — leave the marked lane.");}
            if(boneStrike<0)return;
            if(now<boneStrike){
                if(now%4==0)for(int x=-10;x<=10;x++)level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,center(chamber.ordinal())+x+.5,FEET+.15,boneLane,1,.08,0,.25,0);
                return;
            }
            boolean hit=Math.abs(owner.getZ()-boneLane)<1.2;
            if(hit){var attacker=enemies.values().stream().filter(Mob::isAlive).findFirst().orElse(null);
                if(attacker!=null)owner.hurt(owner.damageSources().mobAttack(attacker),(float)Math.max(3,owner.getMaxHealth()*.12));}
            else if(advanced()&&witness(Kind.HAZARD_EVASION,UUID.randomUUID(),"marked_bone_wave"))boneEvasions++;
            boneStrike=-1;nextBoneWave=now+80;
        }
        void duelist(long now){
            var duel=enemies.values().stream().filter(Mob::isAlive).findFirst().orElse(null);if(duel==null)return;
            if(duelistStrike>=0){
                if(now<duelistStrike){if(now%4==0&&duelistAim!=null)mark(duelistAim,1.4);return;}
                boolean heavy=attackCount%3==0;
                if(duel.distanceToSqr(owner)<3.5*3.5&&duelistAim!=null&&owner.position().distanceToSqr(duelistAim)<4&&PowerCombat.hasLoadedLineOfSight(duel,owner)){
                    var source=new yesman.epicfight.world.damagesource.EpicFightDamageSource(owner.damageSources().mobAttack(duel))
                            .setUsedItem(duel.getMainHandItem().copy()).setBaseImpact(heavy?6:2)
                            .setStunType(heavy?yesman.epicfight.world.damagesource.StunType.LONG:yesman.epicfight.world.damagesource.StunType.SHORT)
                            .setInitialPosition(duel.position());
                    owner.hurt(source,(float)Math.max(4,owner.getMaxHealth()*(heavy?.22:.12)));
                }
                duel.setNoAi(false);duelistStrike=-1;nextDuelist=now+45;return;
            }
            if(now>=nextDuelist&&duel.distanceToSqr(owner)<36){
                attackCount++;duelistAim=owner.position();duelistStrike=now+(attackCount%3==0?24:14);
                duel.setNoAi(true);duel.setDeltaMovement(Vec3.ZERO);duel.getLookControl().setLookAt(owner);
                duel.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                tell(attackCount%3==0?"Duelist heavy strike — high guard impact. Evade or defend.":"Duelist strike — defend after the warning.");
            }
        }
        void soulChannel(long now){
            if(channelTarget!=null){
                var guardian=enemies.get(channelTarget);
                if(guardian==null||!guardian.isAlive()){stopChannel();return;}
                if(now<channelStrike){if(now%4==0){mark(guardian.position(),1.4);mark(owner.position(),.7);}return;}
                if(PowerCombat.hasLoadedLineOfSight(guardian,owner))owner.hurt(owner.damageSources().mobAttack(guardian),(float)Math.max(3,owner.getMaxHealth()*.16));
                stopChannel();return;
            }
            if(now>=nextChannel){
                var guardian=enemies.values().stream().filter(Mob::isAlive).findFirst().orElse(null);if(guardian==null)return;
                channelTarget=guardian.getUUID();channelStrike=now+40;guardian.setNoAi(true);guardian.setDeltaMovement(Vec3.ZERO);
                tell(chamber==Chamber.RESISTANCE?"Soul strike incoming — use cover or defense."
                        :"Soul channel — interrupt the marked guardian with a useful owned soul technique.");
            }
        }
        void mark(Vec3 at,double radius){
            for(int i=0;i<16;i++){double angle=i*Math.PI/8;level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    at.x+Math.cos(angle)*radius,at.y+.12,at.z+Math.sin(angle)*radius,1,0,0,0,0);}
        }
        void clearCage(){
            for(var entry:cageBlocks.entrySet()){
                if(level.hasChunkAt(entry.getKey())&&level.getBlockState(entry.getKey()).is(Blocks.IRON_BARS))
                    level.setBlockAndUpdate(entry.getKey(),entry.getValue());
            }
            cageBlocks.clear();cageUntil=-1;
        }
        void cage(Vec3 at,long now){
            clearCage();var c=BlockPos.containing(at);
            // Two opposed gaps keep the cage escapable. Never overwrite terrain,
            // place bars inside a living body, or build outside the fixed room.
            for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
                if(Math.max(Math.abs(dx),Math.abs(dz))!=2||dx==0)continue;
                for(int dy=0;dy<2;dy++){
                    var pos=c.offset(dx,dy,dz);
                    if(!inside(chamber.ordinal(),pos.getX()+.5,pos.getY(),pos.getZ()+.5)
                            ||!level.hasChunkAt(pos)||!level.isEmptyBlock(pos)
                            ||!level.getEntitiesOfClass(LivingEntity.class,new AABB(pos),LivingEntity::isAlive).isEmpty())continue;
                    var prior=level.getBlockState(pos);
                    if(level.setBlockAndUpdate(pos,Blocks.IRON_BARS.defaultBlockState()))cageBlocks.put(pos,prior);
                }
            }
            cageUntil=now+50;
        }
        float bossDamage(){return (float)Math.max(4,owner.getMaxHealth()*(phase==1?.13:phase==2?.17:.20)*(authority()?1.25:advanced()?1.15:1));}
        void sweep(long now){
            long elapsed=now-sweepStart;int end=advanced()?48:16;
            if(elapsed>=end){sweepStart=-1;recoverAt=now+40;phaseThreeSweep=true;phaseReady();return;}
            if(advanced()&&elapsed>=16&&elapsed<32){
                if(elapsed==16){boss.present("beam_charge",now+16,facing,rayStart,rayEnd);tell("Sweep reversing — move through a safe sector.");}
                return;
            }
            if(elapsed%2!=0)return;
            double t=elapsed<16?elapsed/14d:1-(elapsed-32)/14d;
            double sign=attackCount%4==0?1:-1;
            facing=sweepBase.yRot((float)(sign*(-.48+.96*Math.clamp(t,0,1)))).normalize();
            if(ascension())showSafeSectors(facing);
            var m=ColossusRig.mouth(new ColossusRig.V(boss.getX(),boss.getY(),boss.getZ()),new ColossusRig.V(facing.x,facing.y,facing.z));
            var origin=new Vec3(m.x(),m.y(),m.z());var stop=PowerCombat.blockedEnd(level,boss,origin,origin.add(facing.scale(32)));
            boss.present("beam_fire",now+3,facing,origin,stop);
            if(!sweepHit&&owner.getBoundingBox().clip(origin,stop).isPresent()&&PowerCombat.hasLoadedLineOfSight(boss,owner)){
                sweepHit=true;owner.hurt(owner.damageSources().mobAttack(boss),bossDamage());
            }
        }
        void phaseReady(){bossAttacked=switch(phase){case 1->phaseOneBeam&&phaseOnePhysical;case 2->phaseTwoCage;default->phaseThreeSweep&&phaseThreeRings;};}
        void eruption(long now){
            if(eruptionAt<0||eruptionIndex>=eruptionRings.size())return;
            Vec3 ring=eruptionRings.get(eruptionIndex);
            if(now<eruptionAt){if(now%4==0)mark(ring,2.2);return;}
            boss.present("ground_slam_impact",now+6,facing,null,null);
            if(ring.distanceToSqr(owner.position())<2.2*2.2)owner.hurt(owner.damageSources().mobAttack(boss),bossDamage());
            eruptionIndex++;
            if(eruptionIndex<eruptionRings.size())eruptionAt=now+20;
            else{eruptionAt=-1;recoverAt=now+40;phaseThreeRings=true;phaseReady();}
        }
        void bossTick(long now){
            if(secondBeamAt>=0){
                if(now<secondBeamAt&&now%4==0&&secondBeamOrigin!=null){
                    var end=PowerCombat.blockedEnd(level,boss,secondBeamOrigin,secondBeamEnd);
                    for(int i=1;i<=16;i++){var point=secondBeamOrigin.lerp(end,i/16d);level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,point.x,point.y,point.z,1,0,0,0,0);}
                }else if(now>=secondBeamAt){
                    var end=PowerCombat.blockedEnd(level,boss,secondBeamOrigin,secondBeamEnd);
                    boss.present("beam_fire",now+6,secondBeamEnd.subtract(secondBeamOrigin).normalize(),secondBeamOrigin,end);
                    if(owner.getBoundingBox().clip(secondBeamOrigin,end).isPresent()&&PowerCombat.hasLoadedLineOfSight(boss,owner))owner.hurt(owner.damageSources().mobAttack(boss),bossDamage());
                    secondBeamAt=-1;secondBeamOrigin=secondBeamEnd=null;recoverAt=now+30;return;
                }
            }
            if(secondBeamAt>=0&&attackAt<0)return;
            if(cageUntil>=0&&now>=cageUntil)clearCage();
            if(sweepStart>=0){sweep(now);return;}
            if(eruptionAt>=0){eruption(now);return;}
            if(phase==2&&addWaves<2&&addsClear()&&now>=recoverAt){
                if(!spawnGroup(ascension()?3:2,"Judgment Reinforcement",1.2)){finish(this,true);return;}addWaves++;recoverAt=now+20;return;
            }
            if(nextBossPhase(phase,boss.getHealth(),boss.getMaxHealth(),bossAttacked,addsClear()&&(phase!=2||addWaves>=2))){
                phase++;bossAttacked=false;attackAt=-1;recoverAt=now+20;attack="";clearCage();
                witness(Kind.BOSS_PHASE,boss.getUUID(),"phase_"+phase);
                if(phase==2){addWaves=1;if(!spawnGroup(ascension()?3:2,"Judgment Reinforcement",1.2)){finish(this,true);return;}}
                tell(status());return;
            }
            if(attackAt>=0){
                if(now<attackAt){if(!attack.equals("beam")&&!attack.equals("sweep")&&hazard!=null&&now%4==0)mark(hazard,2.5);return;}
                if(now==attackAt){
                    float damage=bossDamage();
                    if(attack.equals("sweep")){
                        sweepStart=now;sweepHit=false;bossActions++;attackAt=-1;sweep(now);return;
                    }
                    if(attack.equals("cage")){
                        if(hazard!=null)cage(hazard,now);phaseTwoCage=true;
                        boss.present("ground_slam_impact",now+6,facing,null,null);
                    }else if(attack.equals("eruption")){
                        eruptionRings.clear();eruptionRings.add(hazard);eruptionRings.add(new Vec3(center(chamber.ordinal())-6+.5,FEET,-5.5));eruptionRings.add(new Vec3(center(chamber.ordinal())+6+.5,FEET,5.5));
                        eruptionIndex=0;eruptionAt=now;attackAt=-1;eruption(now);return;
                    }else if(attack.equals("beam")){phaseOneBeam=true;
                        Vec3 stop=PowerCombat.blockedEnd(level,boss,rayStart,rayEnd);
                        boss.present("beam_fire",now+6,facing,rayStart,stop);
                        if(owner.getBoundingBox().clip(rayStart,stop).isPresent()&&PowerCombat.hasLoadedLineOfSight(boss,owner))
                            owner.hurt(owner.damageSources().mobAttack(boss),damage);
                    }else{
                        phaseOnePhysical=true;boss.present(attack+"_impact",now+6,facing,null,null);
                        if(hazard!=null&&hazard.distanceToSqr(owner.position())<6.25&&PowerCombat.hasLoadedLineOfSight(boss,owner))
                            owner.hurt(owner.damageSources().mobAttack(boss),damage);
                    }
                    phaseReady();bossActions++;
                }
                attackAt=-1;recoverAt=now+(phase==3?40:30);return;
            }
            if(now<recoverAt||secondBeamAt>=0)return;
            var delta=owner.getBoundingBox().getCenter().subtract(boss.position().add(0,2.35,0));
            facing=delta.lengthSqr()>.001?delta.normalize():new Vec3(0,0,1);
            if(phase==1&&boss.distanceToSqr(owner)>64&&attackCount%2==0){
                Vec3 step=delta.multiply(1,0,1).normalize().scale(.28);
                if(PowerCombat.isLoadedAndUnobstructed(level,boss,boss.getBoundingBox().expandTowards(step))){
                    boss.move(MoverType.SELF,step);boss.present("walk",-1,facing,null,null);return;
                }
            }
            attackCount++;attackAt=now+20;
            if((phase==1&&boss.distanceToSqr(owner)>25)||attackCount%2==0){
                attack=phase==3?"sweep":"beam";attackAt=now+(phase==3||authority()||ascension()?30:24);
                sweepBase=facing;
                if(phase==3)for(int side:new int[]{-1,1}){
                    Vec3 safe=new Vec3(center(chamber.ordinal())+side*7+.5,FEET,-7.5);
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER,safe.x,safe.y+.2,safe.z,20,1.2,.1,1.2,0);
                }
                // Preview the first real heading of the sweep. Every later
                // heading is derived from the frozen aim, not homing on the player.
                double angle=phase==3?(attackCount%4==0?-.48:.48):0;
                facing=facing.yRot((float)angle).normalize();
                var m=ColossusRig.mouth(new ColossusRig.V(boss.getX(),boss.getY(),boss.getZ()),new ColossusRig.V(facing.x,facing.y,facing.z));
                rayStart=new Vec3(m.x(),m.y(),m.z());rayEnd=rayStart.add(facing.scale(32));
                boss.present("beam_charge",attackAt,facing,rayStart,PowerCombat.blockedEnd(level,boss,rayStart,rayEnd));
                if(authority()&&phase!=3){
                    var second=facing.yRot((float)(attackCount%4==0?.28:-.28)).normalize();
                    secondBeamOrigin=rayStart;secondBeamEnd=rayStart.add(second.scale(32));secondBeamAt=attackAt+12;
                    tell("Two staggered beams — both lanes are marked. Use cover or leave both lanes.");
                }
                if(ascension()&&phase==3)showSafeSectors(facing);
            }else{
                attack=phase==1?(attackCount%3==0?"bite":"claw"):phase==2?"cage":"eruption";
                attackAt=now+(phase==1?12:20);
                hazard=phase==1?boss.position().add(facing.multiply(1,0,1).normalize().scale(2)):owner.position();
                boss.present(attack.equals("cage")||attack.equals("eruption")?"ground_slam":attack,attackAt,facing,null,null);
            }
        }
        void showSafeSectors(Vec3 heading){
            // Two actual lateral sectors move with the frozen sweep heading;
            // they stay outside its current narrow ray and inside the fixed room.
            var horizontal=heading.multiply(1,0,1);if(horizontal.lengthSqr()<.001)return;
            horizontal=horizontal.normalize();var side=new Vec3(-horizontal.z,0,horizontal.x);
            for(int sign:new int[]{-1,1}){
                var at=boss.position().add(side.scale(sign*7)).add(horizontal.scale(-3));
                if(inside(chamber.ordinal(),at.x,FEET,at.z))level.sendParticles(ParticleTypes.HAPPY_VILLAGER,at.x,FEET+.2,at.z,10,.8,.1,.8,0);
            }
        }
        void tell(String message){owner.displayClientMessage(Component.literal(message),true);}
    }
    static boolean liveBoss(JudgmentColossus boss){
        var s=session(boss);return s!=null&&s.boss==boss&&s.accepts(boss)&&s.live();
    }
    /** Real Epic Fight guard observer and vanilla shield event share the same deduplication. */
    public static void guard(ServerPlayer owner,Entity attacker,float amount){
        var s=session(owner);
        if(s==null||s.owner!=owner||!(s.chamber==Chamber.ARSENAL||s.chamber==Chamber.OSTEOFORGE||s.chamber==Chamber.COORDINATION||s.chamber==Chamber.SPACE&&s.advanced())||!(attacker instanceof Mob mob)||!s.accepts(mob)||!s.live()
                ||!Float.isFinite(amount)||amount<=0||s.guards>=(s.chamber==Chamber.ARSENAL?3:2)||s.level.getGameTime()-s.lastGuard<8)return;
        if(s.witness(Kind.GUARD,UUID.randomUUID(),"native_guard")){s.guards++;s.lastGuard=s.level.getGameTime();}
    }
    /** Compatibility only: a source name is not proof of payment. */
    public static void soulOutcome(LivingEntity actor,LivingEntity target,String source,boolean changed){}
    public static void nativeWeaponOutcome(ServerPlayer owner,LivingEntity target,MasteryEvidence.Kind kind,MasteryEvidence.Tactic form){
        var s=session(owner);
        if(s==null||s.owner!=owner||!s.live()||target==null||s.enemies.get(target.getUUID())!=target)return;
        String named=switch(form){case OSTEOFORGE_SPEAR->"spear";case OSTEOFORGE_STAFF->"staff";case OSTEOFORGE_ECLIPSE->"eclipse";default->"";};
        if(named.isEmpty())return;
        if(s.chamber==Chamber.OSTEOFORGE){
            if(kind==MasteryEvidence.Kind.HIT)s.witness(Kind.WEAPON_HIT,UUID.randomUUID(),named,target.getUUID());
            else if(kind==MasteryEvidence.Kind.TRANSFORMATION&&s.witness(Kind.SAFE_SWITCH,UUID.randomUUID(),named,target.getUUID()))s.weaponSwitches++;
        }
        if(kind==MasteryEvidence.Kind.HIT){
            UUID event=UUID.randomUUID();
            s.personal(event,"sans_osteoforge",target.getUUID());
            if(s.chamber==Chamber.COLOSSUS&&s.advanced()||s.chamber==Chamber.COORDINATION||s.chamber==Chamber.RESTRAINT||s.chamber==Chamber.RESISTANCE&&s.authority())
                s.rootOutcome(event,"sans_osteoforge",target.getUUID());
            if(s.ascension())s.attemptRoot(event,"sans_osteoforge",target.getUUID());
        }
    }
    static void colossusOutcome(ServerPlayer owner,ColossusLeaseAnchor anchor,ColossusBody body,LivingEntity target,double actual){
        var s=session(owner);
        if(s==null||s.owner!=owner||!(s.chamber==Chamber.BLASTERS||s.chamber==Chamber.COORDINATION||s.chamber==Chamber.COMMAND)||!s.live()||actual<=0||!Double.isFinite(actual)
                ||!anchor.ownedBy(owner)||!anchor.fundedActive()||!anchor.leaseValid()||!anchor.ownsBody(body)||!body.combatReady()
                ||s.enemies.get(target.getUUID())!=target||s.colossusSource!=null&&!s.colossusSource.equals(body.getUUID()))return;
        s.colossusSource=body.getUUID();s.lastColossusHit=s.level.getGameTime();
        UUID event=UUID.randomUUID();s.witness(Kind.COLOSSUS_OUTCOME,event,body.getUUID().toString(),target.getUUID());
        if(s.chamber==Chamber.COORDINATION)s.rootOutcome(event,"sans_gaster_colossus",target.getUUID());
        if(s.ascension())s.attemptRoot(event,"sans_gaster_colossus",target.getUUID());
    }
    static void colossusUpkeep(ServerPlayer owner,ColossusLeaseAnchor anchor,UUID body){
        var s=session(owner);long now=owner.serverLevel().getGameTime();
        if(s==null||s.owner!=owner||!(s.chamber==Chamber.BLASTERS||s.chamber==Chamber.COORDINATION)||!s.live()||body==null||s.colossusSource==null||!s.colossusSource.equals(body)
                ||!anchor.ownedBy(owner)||!anchor.fundedActive()||!anchor.leaseValid()||!anchor.combatReady()
                ||s.lastColossusHit<0||s.enemies.values().stream().noneMatch(Mob::isAlive)||s.lastColossusSecond>=0&&now-s.lastColossusSecond<20)return;
        if(s.witness(Kind.COLOSSUS_SECOND,body,"paid_upkeep"))s.lastColossusSecond=now;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void shield(LivingShieldBlockEvent e){
        if(!e.isCanceled()&&e.getBlocked()&&e.getOriginalBlock()&&e.getEntity() instanceof ServerPlayer p)
            guard(p,e.getDamageSource().getEntity(),e.getBlockedDamage());
    }
    private static boolean ownerDamage(Session s,net.minecraft.world.damagesource.DamageSource source){
        if(source.getEntity()!=s.owner)return false;
        var direct=source.getDirectEntity();
        return direct==null||!direct.getPersistentData().contains("huntersgates_summoner");
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void incoming(LivingIncomingDamageEvent e){
        var victim=e.getEntity();if(!hall(victim.level()))return;var s=session(victim);
        if(victim.getPersistentData().contains(TAG)){
            if(s!=null&&s.sanctuary&&ownerDamage(s,e.getSource()))s.sanctuaryViolated=true;
            if(s==null||s.sanctuary||!(victim instanceof Mob mob)||!s.accepts(mob)||!s.live()||!ownerDamage(s,e.getSource()))e.setCanceled(true);
        }else if(victim instanceof ServerPlayer p){
            if(s==null||s.owner!=p){e.setCanceled(true);return;}
            var attacker=e.getSource().getEntity();
            if(attacker!=null&&(!(attacker instanceof Mob mob)||!s.accepts(mob)))e.setCanceled(true);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void cap(LivingDamageEvent.Pre e){
        if(!(e.getEntity() instanceof Mob mob)||!hall(mob.level()))return;
        var s=session(mob);if(s==null||!s.accepts(mob)||!s.live()||!ownerDamage(s,e.getSource()))return;
        if(s.chamber==Chamber.ARSENAL){
            float cap=s.melee<12?mob.getMaxHealth()/16:Float.MAX_VALUE;
            if(s.melee<12||s.guards<3)cap=Math.min(cap,Math.max(0,mob.getHealth()-1));
            e.setNewDamage(Math.min(e.getNewDamage(),cap));
        }
        if(s.chamber==Chamber.OSTEOFORGE&&!s.proof.objectivesBeforeDefeat())
            e.setNewDamage(Math.min(e.getNewDamage(),Math.min(mob.getMaxHealth()/16,Math.max(0,mob.getHealth()-1))));
        if(s.advanced()&&(s.chamber==Chamber.BONES||s.chamber==Chamber.BLASTERS)&&!s.proof.objectivesBeforeDefeat()){
            float cap=mob.getMaxHealth()/12;
            if(s.enemies.values().stream().filter(Mob::isAlive).count()==1)cap=Math.min(cap,Math.max(0,mob.getHealth()-1));
            e.setNewDamage(Math.min(e.getNewDamage(),cap));
        }
        if((s.chamber==Chamber.ENDURANCE&&s.wave==3||s.chamber==Chamber.VITALITY&&s.wave==2)
                &&s.enemies.values().stream().filter(Mob::isAlive).count()==1&&!s.proof.objectivesBeforeDefeat())
            e.setNewDamage(Math.min(e.getNewDamage(),Math.max(0,mob.getHealth()-1)));
        if((s.chamber==Chamber.RESTRAINT||s.chamber==Chamber.RESISTANCE||s.chamber==Chamber.COORDINATION&&s.wave==2||s.chamber==Chamber.COMMAND&&s.wave==3)
                &&!s.proof.objectivesBeforeDefeat()&&s.enemies.values().stream().filter(Mob::isAlive).count()==1)
            e.setNewDamage(Math.min(e.getNewDamage(),Math.max(0,mob.getHealth()-1)));
        if(s.chamber==Chamber.RESISTANCE&&!s.soulTargets.contains(mob.getUUID()))
            e.setNewDamage(Math.min(e.getNewDamage(),Math.max(0,mob.getHealth()-1)));
        if(s.chamber==Chamber.SOUL&&(!s.soulTargets.contains(mob.getUUID())||s.advanced()&&s.proof.count(Kind.CHANNEL_INTERRUPT)<1))
            e.setNewDamage(Math.min(e.getNewDamage(),Math.max(0,mob.getHealth()-1)));
        if(mob==s.boss){
            float floor=(float)bossFloor(s.phase,s.bossAttacked,s.addsClear(),mob.getMaxHealth());
            if(s.phase==3&&!s.proof.objectivesBeforeDefeat())floor=Math.max(floor,1);
            e.setNewDamage(Math.min(e.getNewDamage(),Math.max(0,mob.getHealth()-floor)));
        }
    }
    @SubscribeEvent public static void damaged(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0||!hall(e.getEntity().level()))return;
        var s=session(e.getEntity());
        if(s!=null&&e.getEntity()==s.owner&&e.getSource().getEntity() instanceof Mob aggressor&&s.accepts(aggressor)){
            s.wounded=Math.min(s.owner.getMaxHealth(),s.wounded+e.getNewDamage());return;
        }
        if(!(e.getEntity() instanceof Mob mob))return;
        if(s==null||!(s.chamber==Chamber.ARSENAL||s.chamber==Chamber.COMMAND)||!s.live()||!s.accepts(mob)||s.melee>=(s.chamber==Chamber.COMMAND?3:12)
                ||e.getSource().getEntity()!=s.owner||e.getSource().getDirectEntity()!=s.owner
                ||!e.getSource().is(DamageTypes.PLAYER_ATTACK)||s.level.getGameTime()-s.lastMelee<4)return;
        if(s.chamber==Chamber.COMMAND){
            var held=s.owner.getMainHandItem();
            if(held.isEmpty())return;
            var capability=yesman.epicfight.world.capabilities.EpicFightCapabilities.getItemStackCapability(held);
            if(!(capability instanceof yesman.epicfight.world.capabilities.item.WeaponCapability)||capability.isEmpty())return;
        }
        if(s.witness(Kind.MELEE_HIT,UUID.randomUUID(),"native_melee")){s.melee++;s.lastMelee=s.level.getGameTime();}
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent e){
        if(e.isCanceled()||!hall(e.getEntity().level()))return;
        var s=session(e.getEntity());if(s==null)return;
        if(e.getEntity()==s.owner){finish(s,false);return;}
        if(e.getEntity() instanceof Mob mob&&s.accepts(mob)&&ownerDamage(s,e.getSource()))s.death(mob);
    }
    @SubscribeEvent public static void drops(LivingDropsEvent e){if(hall(e.getEntity().level())&&e.getEntity().getPersistentData().contains(TAG))e.setCanceled(true);}
    @SubscribeEvent public static void experience(LivingExperienceDropEvent e){if(hall(e.getEntity().level())&&e.getEntity().getPersistentData().contains(TAG))e.setDroppedExperience(0);}
    @SubscribeEvent public static void join(EntityJoinLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel level)||!hall(level))return;
        var s=ACTIVE.get(level.getServer());
        if(s!=null&&s.sanctuary&&e.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile shot
                &&shot.getOwner()==s.owner&&!peacefulProjectile(shot)&&!permitsNativeAttack(s.owner)){e.setCanceled(true);return;}
        if(!e.getEntity().getPersistentData().contains(TAG))return;
        if(s==null||!(e.getEntity() instanceof Mob mob)||!s.accepts(mob))e.setCanceled(true);
    }
    private static boolean peacefulProjectile(net.minecraft.world.entity.projectile.Projectile shot){
        if(shot instanceof net.minecraft.world.entity.projectile.ThrownEnderpearl
                ||shot instanceof net.minecraft.world.entity.projectile.ThrownExperienceBottle)return true;
        if(shot instanceof net.minecraft.world.entity.projectile.ThrownPotion potion){
            var contents=potion.getItem().getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS,
                    net.minecraft.world.item.alchemy.PotionContents.EMPTY);
            boolean beneficial=false;
            for(var effect:contents.getAllEffects()){if(!effect.getEffect().value().isBeneficial())return false;beneficial=true;}
            return beneficial;
        }
        return false;
    }
    @SubscribeEvent public static void breakBlock(BlockEvent.BreakEvent e){
        if(!(e.getLevel() instanceof ServerLevel level)||!hall(level))return;
        e.setCanceled(true);var s=ACTIVE.get(level.getServer());
        if(s!=null&&e.getPlayer()==s.owner&&s.live()&&s.cageBlocks.containsKey(e.getPos())&&e.getState().is(Blocks.IRON_BARS)){
            // Only generated cage bars are breakable. Restore without item drops or modifying arena terrain.
            var original=s.cageBlocks.remove(e.getPos());level.setBlockAndUpdate(e.getPos(),original);
        }
    }
    @SubscribeEvent public static void placeBlock(BlockEvent.EntityPlaceEvent e){if(e.getLevel() instanceof ServerLevel level&&hall(level))e.setCanceled(true);}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        var s=ACTIVE.get(event.getServer());if(s!=null){try{s.tick();}catch(RuntimeException failure){LOG.log(System.Logger.Level.ERROR,"Judgment encounter interrupted",failure);finish(s,true);}}
        var level=event.getServer().getLevel(DIMENSION);if(level==null)return;
        for(var p:List.copyOf(level.players())){
            var active=ACTIVE.get(event.getServer());if(active==null||active.owner!=p){JudgmentTrialStore.interrupted(p);JudgmentReturnStore.recover(p);}
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        var s=session(e.getEntity());if(s!=null&&s.owner==e.getEntity())finish(s,false);
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            JudgmentTrialStore.interrupted(p);
            if(JudgmentReturnStore.pending(p))JudgmentReturnStore.recover(p);
        }
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&JudgmentReturnStore.pending(p))JudgmentReturnStore.recover(p);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){
        var s=ACTIVE.remove(e.getServer());if(s!=null){s.clearRoom();JudgmentTrialStore.interrupted(s.owner);}
    }
}
