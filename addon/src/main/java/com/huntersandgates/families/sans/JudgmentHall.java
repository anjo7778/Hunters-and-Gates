package com.huntersandgates.families.sans;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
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
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.solocraft.api.HunterMana;
import static com.huntersandgates.families.sans.JudgmentTrialRules.Chamber;
import static com.huntersandgates.families.sans.JudgmentTrialRules.Kind;
import static com.huntersandgates.families.sans.JudgmentArenaLayout.*;

/** Actual first Job Change encounter owner. One isolated hall per server.
 * Only native combat, paid casts, actual movement and observed deaths issue witnesses.
 * This class never assigns a native Vessel, skill, Authority, experience or mana.
 */
public final class JudgmentHall {
    public static final ResourceKey<Level> DIMENSION=ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath("huntersgates","judgment_hall"));
    private static final String TAG="huntersgates_judgment_attempt";
    private static final Map<MinecraftServer,Session> ACTIVE=new IdentityHashMap<>();
    private static final Set<String> BONES=Set.of("bone_barrage","sans_bone_lance","sans_bone_spikes","sans_bone_prison","sans_bone_wall");
    private static final Set<String> SOUL=Set.of("sans_blue_soul","sans_soul_slam","sans_soul_impact","sans_soul_immobilization","sans_soul_grip","sans_soul_crush");
    private JudgmentHall(){}
    private static boolean hall(Level level){return level.dimension().equals(DIMENSION);}
    private static Session session(Entity entity){
        return entity!=null&&entity.level() instanceof ServerLevel level?ACTIVE.get(level.getServer()):null;
    }
    private static boolean eligible(ServerPlayer p){
        return p!=null&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&!p.isPassenger()
                &&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&!HunterMana.isFree(p)&&JudgmentTrialStore.jobReady(p);
    }
    private static boolean known(ServerPlayer p,String id){
        var ability=PowerCatalog.get().abilities().get(id);
        return ability!=null&&PowerEvolution.canUse(p,ability)&&NativeHunterAccess.hasLearned(p,ability.name());
    }
    static String enter(ServerPlayer p){
        if(!eligible(p)||!p.level().dimension().equals(Level.OVERWORLD))return "Enter from the Overworld with native Sans Job Change selection and requirements ready in survival mode.";
        var server=p.getServer();var level=server.getLevel(DIMENSION);
        if(level==null)return "Judgment Hall dimension is unavailable.";
        if(ACTIVE.containsKey(server)||!level.players().isEmpty()||JudgmentReturnStore.pending(p)||hall(p.level()))
            return "A hall session or return recovery is already active.";
        if(level.getDifficulty()==Difficulty.PEACEFUL)return "The trial requires hostile native mobs; Peaceful is not supported.";
        if(!com.huntersandgates.platform.PowerTargets.standable(p,p.position()))return "Enter from supported, unobstructed ground.";
        var save=JudgmentTrialStore.read(p).orElse(null);
        if(save==null||save.next().orElse(null)!=JudgmentTrialProgress.Trial.JOB_CHANGE)return "No uncompleted Job Change trial.";
        if(BONES.stream().filter(id->known(p,id)).count()<3||!known(p,"shortcut")||SOUL.stream().noneMatch(id->known(p,id)))
            return "Learn three of the trial bone techniques, Hunter Shortcut and a soul technique before entering.";
        if(!JudgmentReturnStore.journal(p))return "Could not journal the native return location.";
        var proof=JudgmentTrialStore.beginOrResumeJob(p).orElse(null);
        if(proof==null){JudgmentReturnStore.recover(p);return "Could not reserve the native trial checkpoint.";}
        var s=new Session(p,level,proof);ACTIVE.put(server,s);
        try{
            if(!s.start())throw new IllegalStateException("Arena could not admit its real entities");
            return "Trial of Judgment entered. Complete the marked objectives. /hunterjudgment leave keeps completed rooms.";
        }catch(RuntimeException failure){finish(s,true);return "Arena admission failed; return recovery retained.";}
    }
    static String leave(ServerPlayer p,boolean abandon){
        var s=session(p);
        if(s==null||s.owner!=p){
            if(hall(p.level())||JudgmentReturnStore.pending(p))JudgmentReturnStore.recover(p);
            if(abandon){
                var saved=JudgmentTrialStore.read(p).orElse(null);
                if(saved!=null&&saved.attempt()!=null&&JudgmentTrialStore.abandonJob(p,saved.attempt()))return "Trial abandoned. Previous certificates preserved.";
            }
            return "No active Judgment encounter.";
        }
        if(abandon&&!JudgmentTrialStore.abandonJob(p,s.proof.id()))return "Checkpoint could not be abandoned safely.";
        finish(s,true);return abandon?"Trial abandoned.":"Returned; completed chamber checkpoints preserved.";
    }
    static String status(ServerPlayer p){
        var s=session(p);return s==null||s.owner!=p?"No active hall encounter.":s.status();
    }
    private static void finish(Session s,boolean recover){
        if(!ACTIVE.remove(s.level.getServer(),s))return;
        s.clearRoom();PowerCombat.clear(s.owner);
        if(recover&&s.owner.isAlive())JudgmentReturnStore.recover(s.owner);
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
    private static final class Session {
        final ServerPlayer owner;final ServerLevel level;
        JudgmentTrialRules.Attempt proof;Chamber chamber;
        final Map<UUID,Mob> enemies=new LinkedHashMap<>();
        final Set<UUID> killed=new HashSet<>();
        final Set<String> paidBones=new HashSet<>();
        final Set<UUID> soulTargets=new HashSet<>();
        final Set<Integer> visitedSeals=new HashSet<>();
        final Map<String,Set<UUID>> pendingSoul=new HashMap<>();
        final Map<BlockPos,BlockState> cageBlocks=new LinkedHashMap<>();
        long soulTick=-1,start,lastTick=-1,lastGuard=-100,lastMelee=-100,watchUntil=-1;
        NativeCastCommits.Subscription watch;
        int melee,guards,wave,clearedWaves,evasions,phase=1,bossActions,attackCount,elapsed;
        long cageUntil=-1,sweepStart=-1;
        Vec3 sweepBase;boolean sweepHit;
        JudgmentColossus boss;
        Vec3 lastPosition,hazard,facing=new Vec3(0,0,1),rayStart,rayEnd;
        long strike=-1,nextHazard,attackAt=-1,recoverAt;
        boolean hazardEvaded,bossAttacked,spawnedWave,transitioning;
        String attack="";
        Session(ServerPlayer p,ServerLevel level,JudgmentTrialRules.Attempt proof){owner=p;this.level=level;this.proof=proof;}
        boolean live(){
            return ACTIVE.get(level.getServer())==this&&eligible(owner)&&owner.level()==level&&!transitioning
                    &&inside(chamber.ordinal(),owner.getX(),owner.getY(),owner.getZ())
                    &&level.players().stream().allMatch(p->p==owner);
        }
        boolean accepts(Mob mob){return mob!=null&&enemies.get(mob.getUUID())==mob&&!killed.contains(mob.getUUID());}
        String status(){return switch(chamber){
            case BONES -> "Bones: "+killed.size()+"/8 guardians; "+paidBones.size()+"/3 paid bone techniques.";
            case ARSENAL -> "Arsenal: "+melee+"/12 melee hits; "+guards+"/3 real guards; defeat the duelist.";
            case ENDURANCE -> "Endurance: "+Math.min(90,elapsed/20)+"/90 seconds; "+clearedWaves+"/3 waves.";
            case SPACE -> "Space: "+visitedSeals.size()+"/4 seals; "+evasions+"/4 paid evasions.";
            case SOUL -> "Soul: "+killed.size()+"/3 guardians; "+soulTargets.size()+"/3 paid soul outcomes.";
            case COLOSSUS -> "Judgment Colossus: phase "+phase+"/3.";
        };}
        boolean start(){
            transitioning=true;chamber=proof.chamber();
            if(chamber==null)return false;
            clearRoom();
            build(level,chamber.ordinal());
            PowerCombat.clear(owner);var at=position(entry(chamber.ordinal()));
            if(owner.level()==level)owner.connection.teleport(at.x,at.y,at.z,0,0);
            else owner.teleportTo(level,at.x,at.y,at.z,0,0);
            if(owner.level()!=level)return false;
            owner.setDeltaMovement(Vec3.ZERO);owner.fallDistance=0;
            start=level.getGameTime();lastTick=-1;lastGuard=lastMelee=-100;melee=guards=wave=clearedWaves=evasions=0;
            phase=1;bossActions=attackCount=elapsed=0;strike=attackAt=sweepStart=cageUntil=-1;recoverAt=start+30;nextHazard=start+20;
            sweepBase=null;sweepHit=false;
            hazard=null;rayStart=rayEnd=null;hazardEvaded=bossAttacked=spawnedWave=false;
            paidBones.clear();soulTargets.clear();visitedSeals.clear();pendingSoul.clear();soulTick=-1;
            lastPosition=owner.position();transitioning=false;
            boolean spawned=switch(chamber){
                case BONES -> spawnGroup(8,"Bone Guardian",1.2);
                case ARSENAL -> spawnDuelist();
                case ENDURANCE -> spawnWave(1);
                case SPACE -> true;
                case SOUL -> spawnGroup(3,"Soul Guardian",1.8);
                case COLOSSUS -> spawnBoss();
            };
            if(!spawned||!armWatch())return false;
            tell("Chamber "+(chamber.ordinal()+1)+"/6 — "+status());return true;
        }
        boolean armWatch(){
            if(watch!=null)watch.close();
            watch=NativeCastCommits.observe(owner,180,this::live,this::paid).orElse(null);
            watchUntil=level.getGameTime()+120;return watch!=null;
        }
        void clearRoom(){
            if(watch!=null){watch.close();watch=null;}
            for(var mob:enemies.values())if(!mob.isRemoved())mob.discard();
            enemies.clear();killed.clear();boss=null;clearCage();
        }
        boolean spawnGroup(int count,String name,double hp){
            var points=guardians(chamber.ordinal());
            for(int i=0;i<count;i++){
                var mob=EntityType.HUSK.create(level);if(mob==null)return false;
                var at=position(points.get(i));mob.setPos(at.x,at.y,at.z);
                mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.clamp(owner.getMaxHealth()*hp,28,240));
                mob.setHealth(mob.getMaxHealth());mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.clamp(owner.getMaxHealth()*.15,3,18));
                if(!add(mob,name))return false;
            }
            return true;
        }
        boolean spawnDuelist(){
            var mob=EntityType.HUSK.create(level);if(mob==null)return false;
            mob.setPos(center(chamber.ordinal())+.5,FEET,3.5);
            mob.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.clamp(owner.getMaxHealth()*6,120,600));
            mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.clamp(owner.getMaxHealth()*.18,4,24));
            mob.setHealth(mob.getMaxHealth());return add(mob,"Arsenal Duelist");
        }
        boolean spawnWave(int next){
            wave=next;spawnedWave=true;return spawnGroup(next+2,"Endurance Guardian "+next,1.1);
        }
        boolean spawnBoss(){
            boss=JudgmentRegistration.BOSS.get().create(level);if(boss==null)return false;
            boss.setPos(center(chamber.ordinal())+.5,FEET,2.5);
            boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.clamp(owner.getMaxHealth()*10,240,1600));boss.setHealth(boss.getMaxHealth());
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
        void paid(NativeCastCommits.Receipt r){
            if(!live()||!r.actorId().equals(owner.getUUID())||r.level()!=level||r.borrowed()
                    ||r.paymentKind()!=NativeCastCommits.PaymentKind.PLAYER_MANA||r.paidAmount()<=0)return;
            if(chamber==Chamber.BONES&&BONES.contains(r.abilityId())&&!paidBones.contains(r.abilityId())
                    &&witness(Kind.PAID_TECHNIQUE,r.eventId(),r.abilityId()))paidBones.add(r.abilityId());
            if(chamber==Chamber.SOUL&&SOUL.contains(r.abilityId())&&soulTick==r.tick()){
                for(var target:pendingSoul.getOrDefault(r.abilityId(),Set.of()))
                    if(!soulTargets.contains(target)&&witness(Kind.SOUL_OUTCOME,target,r.abilityId()))soulTargets.add(target);
                pendingSoul.remove(r.abilityId());
            }
            if(chamber==Chamber.SPACE&&r.abilityId().equals("shortcut")&&hazard!=null&&!hazardEvaded
                    &&level.getGameTime()<strike&&lastPosition!=null&&lastPosition.distanceToSqr(owner.position())>=4
                    &&hazard.distanceToSqr(owner.position())>=9&&witness(Kind.SAFE_EVASION,r.eventId(),"shortcut")){
                hazardEvaded=true;evasions++;
            }
        }
        void soul(Entity target,String source){
            if(chamber!=Chamber.SOUL||!live()||!SOUL.contains(source)||!(target instanceof Mob mob)||!accepts(mob))return;
            long now=level.getGameTime();if(soulTick!=now){pendingSoul.clear();soulTick=now;}
            pendingSoul.computeIfAbsent(source,k->new HashSet<>()).add(target.getUUID());
        }
        void death(Mob mob){
            if(!accepts(mob)||!live())return;
            killed.add(mob.getUUID());
            switch(chamber){
                case BONES,SOUL -> witness(Kind.GUARDIAN_DEFEAT,mob.getUUID(),"");
                case ARSENAL -> witness(Kind.DUELIST_DEFEAT,mob.getUUID(),"");
                case COLOSSUS -> {if(mob==boss)witness(Kind.BOSS_DEFEAT,mob.getUUID(),"");}
                default -> {}
            }
        }
        boolean allDead(){return !enemies.isEmpty()&&killed.containsAll(enemies.keySet());}
        boolean addsClear(){return enemies.values().stream().filter(m->m!=boss).allMatch(m->killed.contains(m.getUUID()));}
        void tick(){
            if(!live()){finish(this,true);return;}
            long now=level.getGameTime();if(now==lastTick)return;lastTick=now;
            if(elapsed<Integer.MAX_VALUE)elapsed++;
            if(proof.advancedFrom(chamber.ordinal())){
                if(!JudgmentTrialStore.checkpointJob(owner,proof)){finish(this,true);return;}
                if(proof.complete()){tell("Trial of Judgment completed. Return and use /hunterjudgment claim to open native Soul Warden selection.");finish(this,true);return;}
                var next=JudgmentTrialStore.beginOrResumeJob(owner).orElse(null);
                if(next==null){finish(this,true);return;}proof=next;
                if(!start()){finish(this,true);}return;
            }
            if(now>=watchUntil&&!armWatch()){finish(this,true);return;}
            for(var mob:enemies.values())if(!killed.contains(mob.getUUID())){
                if(mob.isRemoved()||!mob.isAlive()||!inside(chamber.ordinal(),mob.getX(),mob.getY(),mob.getZ())){
                    tell("Encounter interrupted. The unfinished chamber will restart.");finish(this,true);return;
                }
                if(mob!=boss&&!mob.isNoAi()&&mob.getTarget()!=owner)mob.setTarget(owner);
            }
            switch(chamber){
                case BONES,ARSENAL,SOUL -> {
                    if(allDead()){tell("Required techniques or defenses were not completed. Retry this chamber.");finish(this,true);return;}
                }
                case ENDURANCE -> {
                    // Exactly one real active observation per server tick; never infer
                    // missing witness ticks from a clock jump or command.
                    witness(Kind.ACTIVE_TICK,null,"");
                    if(spawnedWave&&allDead()){
                        if(witness(Kind.WAVE_CLEAR,UUID.randomUUID(),"wave_"+wave))clearedWaves++;
                        spawnedWave=false;enemies.clear();killed.clear();
                    }
                    if(!spawnedWave&&wave<3&&elapsed>=waveStart(wave+1)&&!spawnWave(wave+1)){finish(this,true);return;}
                }
                case SPACE -> space(now);
                case COLOSSUS -> {if(boss!=null&&boss.isAlive())bossTick(now);}
            }
            lastPosition=owner.position();
            if(now%40==0)tell(status());
        }
        void space(long now){
            var cells=seals(chamber.ordinal());
            for(int i=0;i<cells.size();i++){
                var seal=cells.get(i);if(!visitedSeals.contains(i)&&position(new Cell(seal.x(),FEET,seal.z())).distanceToSqr(owner.position())<1.2
                        &&witness(Kind.SEAL,UUID.nameUUIDFromBytes((proof.id()+":seal:"+i).getBytes(StandardCharsets.UTF_8)),"seal_"+i)){
                    visitedSeals.add(i);level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,seal.x()+.5,FEET+.5,seal.z()+.5,18,.25,.3,.25,.01);
                }
            }
            if(hazard==null&&now>=nextHazard){hazard=owner.position();strike=now+HAZARD_WARNING;hazardEvaded=false;}
            if(hazard!=null){
                if(now<strike){if(now%4==0)mark(hazard,1.6);}
                else{if(owner.position().distanceToSqr(hazard)<2.56)owner.hurt(owner.damageSources().magic(),(float)Math.clamp(owner.getMaxHealth()*.12,3,40));
                    hazard=null;nextHazard=now+76;}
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
        float bossDamage(){return (float)Math.clamp(owner.getMaxHealth()*(phase==1?.13:phase==2?.17:.20),4,80);}
        void sweep(long now){
            if(now-sweepStart>=16){sweepStart=-1;recoverAt=now+24;return;}
            if((now-sweepStart)%2!=0)return;
            double t=(now-sweepStart)/14d;
            double sign=attackCount%4==0?1:-1;
            facing=sweepBase.yRot((float)(sign*(-.48+.96*t))).normalize();
            var m=ColossusRig.mouth(new ColossusRig.V(boss.getX(),boss.getY(),boss.getZ()),new ColossusRig.V(facing.x,facing.y,facing.z));
            var origin=new Vec3(m.x(),m.y(),m.z());var stop=PowerCombat.blockedEnd(level,boss,origin,origin.add(facing.scale(32)));
            boss.present("beam_fire",now+3,facing,origin,stop);
            if(!sweepHit&&owner.getBoundingBox().clip(origin,stop).isPresent()&&PowerCombat.hasLoadedLineOfSight(boss,owner)){
                sweepHit=true;owner.hurt(owner.damageSources().mobAttack(boss),bossDamage());
            }
        }
        void bossTick(long now){
            if(cageUntil>=0&&now>=cageUntil)clearCage();
            if(sweepStart>=0){sweep(now);return;}
            if(nextBossPhase(phase,boss.getHealth(),boss.getMaxHealth(),bossAttacked,addsClear())){
                phase++;bossAttacked=false;attackAt=-1;recoverAt=now+20;attack="";clearCage();
                witness(Kind.BOSS_PHASE,boss.getUUID(),"phase_"+phase);
                if(phase==2&&!spawnGroup(3,"Judgment Reinforcement",1.2)){finish(this,true);return;}
                tell(status());return;
            }
            if(attackAt>=0){
                if(now<attackAt){if(!attack.equals("beam")&&!attack.equals("sweep")&&hazard!=null&&now%4==0)mark(hazard,2.5);return;}
                if(now==attackAt){
                    float damage=bossDamage();
                    if(attack.equals("sweep")){
                        sweepStart=now;sweepHit=false;bossAttacked=true;bossActions++;attackAt=-1;sweep(now);return;
                    }
                    if(attack.equals("cage")){
                        if(hazard!=null)cage(hazard,now);
                        boss.present("ground_slam_impact",now+6,facing,null,null);
                    }else if(attack.equals("beam")){
                        Vec3 stop=PowerCombat.blockedEnd(level,boss,rayStart,rayEnd);
                        boss.present("beam_fire",now+6,facing,rayStart,stop);
                        if(owner.getBoundingBox().clip(rayStart,stop).isPresent()&&PowerCombat.hasLoadedLineOfSight(boss,owner))
                            owner.hurt(owner.damageSources().mobAttack(boss),damage);
                    }else{
                        boss.present(attack+"_impact",now+6,facing,null,null);
                        if(hazard!=null&&hazard.distanceToSqr(owner.position())<6.25&&PowerCombat.hasLoadedLineOfSight(boss,owner))
                            owner.hurt(owner.damageSources().mobAttack(boss),damage);
                    }
                    bossAttacked=true;bossActions++;
                }
                attackAt=-1;recoverAt=now+(phase==3?24:40);return;
            }
            if(now<recoverAt)return;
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
                attack=phase==3?"sweep":"beam";
                sweepBase=facing;
                // Preview the first real heading of the sweep. Every later
                // heading is derived from the frozen aim, not homing on the player.
                double angle=phase==3?(attackCount%4==0?-.48:.48):0;
                facing=facing.yRot((float)angle).normalize();
                var m=ColossusRig.mouth(new ColossusRig.V(boss.getX(),boss.getY(),boss.getZ()),new ColossusRig.V(facing.x,facing.y,facing.z));
                rayStart=new Vec3(m.x(),m.y(),m.z());rayEnd=rayStart.add(facing.scale(32));
                boss.present("beam_charge",attackAt,facing,rayStart,PowerCombat.blockedEnd(level,boss,rayStart,rayEnd));
            }else{
                attack=phase==1?"claw":phase==2?"cage":"ground_slam";
                hazard=phase==1?boss.position().add(facing.multiply(1,0,1).normalize().scale(2)):owner.position();
                boss.present(attack.equals("cage")?"ground_slam":attack,attackAt,facing,null,null);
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
        if(s==null||s.owner!=owner||s.chamber!=Chamber.ARSENAL||!(attacker instanceof Mob mob)||!s.accepts(mob)||!s.live()
                ||!Float.isFinite(amount)||amount<=0||s.guards>=3||s.level.getGameTime()-s.lastGuard<8)return;
        if(s.witness(Kind.GUARD,UUID.randomUUID(),"native_guard")){s.guards++;s.lastGuard=s.level.getGameTime();}
    }
    public static void soulOutcome(LivingEntity actor,LivingEntity target,String source,boolean changed){
        if(!changed||!(actor instanceof ServerPlayer p)||source==null)return;
        var s=session(p);if(s!=null&&s.owner==p)s.soul(target,source);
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
            if(s==null||!(victim instanceof Mob mob)||!s.accepts(mob)||!s.live()||!ownerDamage(s,e.getSource()))e.setCanceled(true);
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
        if(s.chamber==Chamber.SOUL&&!s.soulTargets.contains(mob.getUUID()))
            e.setNewDamage(Math.min(e.getNewDamage(),Math.max(0,mob.getHealth()-1)));
        if(mob==s.boss){
            float floor=(float)bossFloor(s.phase,s.bossAttacked,s.addsClear(),mob.getMaxHealth());
            e.setNewDamage(Math.min(e.getNewDamage(),Math.max(0,mob.getHealth()-floor)));
        }
    }
    @SubscribeEvent public static void damaged(LivingDamageEvent.Post e){
        if(!(e.getEntity() instanceof Mob mob)||!hall(mob.level())||e.getNewDamage()<=0)return;
        var s=session(mob);
        if(s==null||s.chamber!=Chamber.ARSENAL||!s.live()||!s.accepts(mob)||s.melee>=12
                ||e.getSource().getEntity()!=s.owner||e.getSource().getDirectEntity()!=s.owner
                ||!e.getSource().is(DamageTypes.PLAYER_ATTACK)||s.level.getGameTime()-s.lastMelee<4)return;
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
        if(!(e.getLevel() instanceof ServerLevel level)||!hall(level)||!e.getEntity().getPersistentData().contains(TAG))return;
        var s=ACTIVE.get(level.getServer());
        if(s==null||!(e.getEntity() instanceof Mob mob)||!s.accepts(mob))e.setCanceled(true);
    }
    @SubscribeEvent public static void breakBlock(BlockEvent.BreakEvent e){if(e.getLevel() instanceof ServerLevel level&&hall(level))e.setCanceled(true);}
    @SubscribeEvent public static void placeBlock(BlockEvent.EntityPlaceEvent e){if(e.getLevel() instanceof ServerLevel level&&hall(level))e.setCanceled(true);}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        var s=ACTIVE.get(event.getServer());if(s!=null){try{s.tick();}catch(RuntimeException failure){finish(s,true);}}
        var level=event.getServer().getLevel(DIMENSION);if(level==null)return;
        for(var p:List.copyOf(level.players())){
            var active=ACTIVE.get(event.getServer());if(active==null||active.owner!=p)JudgmentReturnStore.recover(p);
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        var s=session(e.getEntity());if(s!=null&&s.owner==e.getEntity())finish(s,false);
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&JudgmentReturnStore.pending(p))JudgmentReturnStore.recover(p);
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&JudgmentReturnStore.pending(p))JudgmentReturnStore.recover(p);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){
        var s=ACTIVE.remove(e.getServer());if(s!=null)s.clearRoom();
    }
}
