package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.JudgmentNativeAccess;
import com.huntersandgates.families.sans.RangedLegacyHallCustody;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.platform.extensions.FamilyDamageObservations;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterSkills;

/** The replacement six-chamber player Job Change encounter. Only this private
 * owner can register enemy bodies and advance its own server checkpoint. Native
 * quest/level/points/selection and the original Vessel claim still own the job.
 * No normal-world Sans NPC registration, paid-cost reset or Authority grant. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class RangedJobTrial {
    // The dungeon suffix also preserves original route/dimension restrictions.
    public static final ResourceKey<Level> DIMENSION=ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"sans_judgment_dungeon"));
    private static final String TAG="huntersgates_sans_ranged_trial";
    private static final int FEET=64,RADIUS=18,ROOM_TICKS=6000,CUSTODY_TICKS=1200;
    private static final IdentityHashMap<MinecraftServer,Session> ACTIVE=new IdentityHashMap<>();
    private static final ThreadPoolExecutor IO=new ThreadPoolExecutor(1,1,60,TimeUnit.SECONDS,new ArrayBlockingQueue<>(8),
            Thread.ofPlatform().daemon(true).name("HG-SansJobSaveProof-",0).factory(),new ThreadPoolExecutor.AbortPolicy());
    private static final System.Logger LOG=System.getLogger(RangedJobTrial.class.getName());
    private RangedJobTrial(){}
    public static boolean adopted(ServerPlayer p){return p!=null&&p.server.isSameThread()&&PowerPolicyServer.healthy(p.server)&&PowerPolicyServer.sansRangedVersion(p.server)==1;}
    private static boolean physical(ServerPlayer p){return p!=null&&p.server.isSameThread()&&p.isAlive()&&!p.isRemoved()&&!p.isCreative()&&!p.isSpectator()&&!p.isInvulnerable()&&!p.noPhysics
            &&!HunterMana.isFree(p)&&p.server.getPlayerList().getPlayer(p.getUUID())==p&&p.serverLevel().getEntity(p.getUUID())==p;}
    private static boolean nativeReady(ServerPlayer p){return physical(p)&&adopted(p)&&JudgmentNativeAccess.view(p).filter(v->v.ownsSans()&&v.system()&&v.vacant()
            &&v.selectionPending()&&v.nativePointsMet()&&!v.nativeFinished()&&v.jobLevel()>0&&v.level()>=v.jobLevel()).isPresent();}
    private static boolean learned(ServerPlayer p,RangedLegacyRoutes.Destination destination){
        return RangedLegacyRoutes.legacyIds().stream().filter(id->RangedLegacyRoutes.route(id).orElseThrow().destination()==destination)
                .map(id->PowerCatalog.get().abilities().get(id)).anyMatch(a->a!=null&&HunterSkills.hasLearned(p,a.name())&&PowerEvolution.canUse(p,a));
    }
    public static String enter(ServerPlayer p){
        if(!JudgmentAwakening.trialsEnabled())return "Legacy Judgment trials are disabled. No chamber is needed for Association awakening.";
        if(!nativeReady(p))return "Complete the native Job Change quest, level and points requirements before entering.";
        if(!p.level().dimension().equals(Level.OVERWORLD)||p.isPassenger()||p.isVehicle()||!safe(p.serverLevel(),p,p.position()))return "Enter from safe supported Overworld ground.";
        if(RangedLegacyHallCustody.inspect(p).status()!=RangedLegacyHallCustody.Status.NONE)return "Original return custody must settle before a new trial.";
        if(RangedPlayerSessions.ready(p).isEmpty())return RangedPlayerSessions.pendingReason(p);
        if(!learned(p,RangedLegacyRoutes.Destination.GASTER_DOMINION)||!learned(p,RangedLegacyRoutes.Destination.BONE_DOMINION)
                ||!learned(p,RangedLegacyRoutes.Destination.SOUL_GRAVITY)||RangedPlayerControls.learnedEvasion(p)==null)return "Learn an available native Gaster, Bone, gravity and evasion skill first.";
        var level=p.server.getLevel(DIMENSION);if(level==null)return "The replacement Judgment trial dimension is unavailable.";
        if(level.getDifficulty()==Difficulty.PEACEFUL)return "The Judgment trial requires native hostile mobs.";
        if(ACTIVE.containsKey(p.server)||!level.players().isEmpty())return "A solo Judgment encounter or return is already active.";
        var journal=RangedJobJournal.get(p.server);if(!journal.healthy())return "Original Judgment checkpoint is unavailable and has been preserved.";
        var old=journal.read(p.getUUID());if(old!=null&&old.pendingReturn())return "A saved return must settle before another trial entry.";
        if(old!=null&&old.completed()==6)return "All six chambers are certified. Use the native Vessel selection in the Overworld.";
        var checkpoint=journal.enter(p);if(checkpoint==null)return "The native trial checkpoint could not be reserved.";
        var session=new Session(p,level,journal,checkpoint);ACTIVE.put(p.server,session);
        session.save(Step.ENTER);return "Judgment admission reserved. Waiting for the original native return save; ordinary costs and death apply.";
    }
    public static String leave(ServerPlayer p,boolean abandon){
        var active=ACTIVE.get(p.server);
        if(active!=null&&active.owner==p){active.returning(abandon?"Encounter abandoned; previously completed chambers preserved.":"Returning; completed chambers preserved.");return "Judgment return requested.";}
        recover(p);return "Saved Judgment return checked. Completed chambers remain preserved.";
    }
    public static String status(ServerPlayer p){
        if(JudgmentAwakening.awakened(p))return JudgmentControl.status(p);
        var session=ACTIVE.get(p.server);if(session!=null&&session.owner==p)return session.progressMessage();
        var journal=RangedJobJournal.get(p.server);if(!journal.healthy())return "Original Judgment checkpoint is preserved read-only.";
        var saved=journal.read(p.getUUID());
        if(saved!=null&&saved.pendingReturn())return "Your return is pending. "+saved.completed()+"/6 chambers complete. Wait for the return before entering again.";
        var job=JudgmentNativeAccess.view(p).orElse(null);
        if(job==null||!job.ownsSans())return "Your native job record is unavailable. Check again before entering.";
        if(job.soulWarden()&&job.nativeFinished())return "Monarch of Judgment (Soul Warden). Basic Sovereign Resistance is "
                +(RangedSovereignResistance.active(p)?"active.":"inactive.")+" The Last Judgment is still locked.";
        if(!job.vacant()||job.nativeFinished())return "Your existing native job is preserved. Soul Warden selection is unavailable.";
        if(!job.system())return "Soul Mage. The native Job Change quest requires the System.";
        if(job.jobLevel()<=0)return "Soul Mage. The native Job Change level requirement is unavailable.";
        if(job.level()<job.jobLevel())return "Soul Mage. Reach level "+job.jobLevel()+" for Job Change. You are level "+job.level()+".";
        if(!job.selectionPending()||!job.nativePointsMet()){
            int points=net.solocraft.util.JobChangeQuestManager.advancementPoints(p);
            int required=net.solocraft.util.JobChangeQuestManager.requiredPoints(p);
            return "Soul Mage. Job Change points "+points+"/"+required+". "
                    +(job.nativePointsMet()?"Finish the native quest and return through its portal.":"Earn the required points in the native Job Change quest.")
                    +" Leave your job slot open for the six Judgment chambers.";
        }
        if(saved!=null&&saved.completed()==6)return "Soul Mage. All six chambers complete. Use /hunterjudgment claim in the Overworld and select Soul Warden.";
        int done=saved==null?0:saved.completed();
        return "Soul Mage. "+done+"/6 chambers complete. Next up is "+roomName(RangedJobAttempt.Chamber.values()[done])
                +". Use /hunterjudgment enter job on safe Overworld ground with Gaster, bones, gravity and evasion learned.";
    }
    /** Read-only eligibility. Never writes native job, quest, points or skills. */
    public static boolean certified(ServerPlayer p){
        if(!nativeReady(p)||!p.level().dimension().equals(Level.OVERWORLD)
                ||RangedPlayerSessions.ready(p).filter(ready->ready.current(p)).isEmpty())return false;
        return durableCompletion(p);
    }
    /** After native selection the slot is occupied. Check the original
     * checkpoint without ever making the occupied job eligible for a claim. */
    public static boolean completedAfterClaim(ServerPlayer p){
        return physical(p)&&adopted(p)&&p.level().dimension().equals(Level.OVERWORLD)
                &&RangedPlayerSessions.alreadyReady(p)
                &&JudgmentNativeAccess.view(p).filter(v->v.ownsSans()&&v.soulWarden()&&v.nativeFinished()
                        &&!v.vacant()&&!v.selectionPending()).isPresent()&&durableCompletion(p);
    }
    private static boolean durableCompletion(ServerPlayer p){
        var journal=RangedJobJournal.get(p.server);var saved=journal.read(p.getUUID());
        if(saved==null||saved.pendingReturn()||saved.completed()!=6||!journal.durable())return false;
        // A saved-data load proves original durable custody. In-process writes
        // wait for the session's readback before exposing this gate.
        var session=ACTIVE.get(p.server);return session==null||session.owner!=p;
    }
    public static boolean isTrialEntity(Entity entity){return entity!=null&&entity.level().dimension().equals(DIMENSION)&&entity.getPersistentData().contains(TAG);}
    /** Read-only original encounter diagnostics. No method accepts this DTO as
     * a witness, checkpoint, native selection permission or effect token. */
    public record Observation(String step,String chamber,int completed,List<UUID> originalEnemies,boolean gaster,boolean bones,boolean gravity,boolean evasion){
        public Observation{originalEnemies=List.copyOf(originalEnemies);}
    }
    public static Optional<Observation> observe(ServerPlayer p){
        if(p==null||!p.server.isSameThread())return Optional.empty();var s=ACTIVE.get(p.server);if(s==null||s.owner!=p)return Optional.empty();
        var a=s.attempt;return Optional.of(new Observation(s.step.name(),a==null||a.completed()>=6?"":a.chamber().name(),s.checkpoint.completed(),s.enemies.stream().map(Entity::getUUID).toList(),
                a!=null&&a.gasterObserved(),a!=null&&a.bonesObserved(),a!=null&&a.gravityObserved(),a!=null&&a.evasionObserved()));
    }
    private static String roomName(RangedJobAttempt.Chamber room){
        return switch(room){
            case GASTER->"Gaster";
            case BONES->"Bone Dominion";
            case GRAVITY->"Soul Gravity";
            case EVASION->"Evasion";
            case COMBINED->"Combined Combat";
            case GUARDIAN->"Judgment Guardian";
        };
    }
    private enum Step { ENTER,BUILD,CUSTODY,COMBAT,CHECKPOINT,RETURN,RETURN_SAVE }
    private record Death(Mob original,LivingDeathEvent event){}
    private static final class Session {
        final ServerPlayer owner;final ServerLevel level;final RangedJobJournal journal;
        RangedJobJournal.Checkpoint checkpoint;RangedJobAttempt attempt;
        final List<Mob> enemies=new ArrayList<>();final List<Death> deaths=new ArrayList<>();
        FamilyDamageObservations.Subscription outcomes;
        RangedJobJournal.DiskProof proof;CompletableFuture<Boolean> reading;
        Step step=Step.ENTER;int started,nextRead,buildCursor;String reason="";
        Session(ServerPlayer owner,ServerLevel level,RangedJobJournal journal,RangedJobJournal.Checkpoint checkpoint){this.owner=owner;this.level=level;this.journal=journal;this.checkpoint=checkpoint;started=owner.server.getTickCount();}
        int lastObserved;
        int progressFlags(){
            return (attempt.evasionObserved()?1:0)|(attempt.gravityObserved()?2:0)
                    |(attempt.gasterObserved()?4:0)|(attempt.bonesObserved()?8:0);
        }
        String lastObjective="";
        String objective(){
            if(attempt==null||!attempt.current()||attempt.completed()>=6)return "Waiting for the trial to resume.";
            var room=attempt.chamber();
            if(attempt.objectives())return "Combat objective met. Defeat the remaining enemies yourself.";
            if(room==RangedJobAttempt.Chamber.GUARDIAN)return "Land a damaging, mana-paid Sans attack on the Guardian.";
            var missing=new ArrayList<String>();
            boolean combined=room==RangedJobAttempt.Chamber.COMBINED;
            if((combined||room==RangedJobAttempt.Chamber.EVASION)&&!attempt.evasionObserved())missing.add("evade an archer's arrow using mana");
            if((combined||room==RangedJobAttempt.Chamber.GRAVITY)&&!attempt.gravityObserved())missing.add("move an enemy with gravity");
            if((combined||room==RangedJobAttempt.Chamber.GASTER)&&!attempt.gasterObserved())missing.add("deal Gaster damage");
            if((combined||room==RangedJobAttempt.Chamber.BONES)&&!attempt.bonesObserved())missing.add("deal bone damage");
            return "Before defeating all enemies, "+String.join(", ",missing)+".";
        }
        String progressMessage(){
            int done=checkpoint.completed();
            return switch(step){
                case ENTER,BUILD,CUSTODY->"Preparing your next Judgment chamber. "+done+"/6 complete.";
                case COMBAT->"Chamber "+(done+1)+"/6 ("+roomName(attempt.chamber())+"). "+objective();
                case CHECKPOINT->"Saving chamber "+done+"/6. Wait for confirmation.";
                case RETURN,RETURN_SAVE->"Returning from Judgment. "+done+"/6 complete. "+reason;
            };
        }
        void save(Step next){proof=journal.flush(owner.server);reading=null;nextRead=owner.server.getTickCount();step=next;started=owner.server.getTickCount();}
        boolean durable(){
            int now=owner.server.getTickCount();if(reading==null){
                if(now<nextRead||IO.getQueue().remainingCapacity()==0)return false;
                var immutable=proof;try{reading=CompletableFuture.supplyAsync(immutable::matches,IO);}catch(RejectedExecutionException busy){return false;}return false;
            }
            if(!reading.isDone())return false;boolean result=reading.join();reading=null;
            if(!result){nextRead=now+20;return false;}journal.confirm(proof);return journal.matches(checkpoint)&&journal.durable();
        }
        void tick(){
            if(ACTIVE.get(owner.server)!=this)return;
            if(!physical(owner)){close(false);return;}
            int now=owner.server.getTickCount();
            if(step!=Step.RETURN&&step!=Step.RETURN_SAVE&&!journal.matches(checkpoint)){returning("Original checkpoint changed; encounter interrupted.");return;}
            if(step!=Step.RETURN&&step!=Step.RETURN_SAVE&&!nativeReady(owner)){returning("Native Job Change eligibility changed.");return;}
            if(step!=Step.COMBAT&&step!=Step.RETURN&&now-started>CUSTODY_TICKS){returning("Native checkpoint custody did not settle; return retained.");return;}
            switch(step){
                case ENTER->{
                    if(!durable())return;
                    step=Step.BUILD;buildCursor=0;
                }
                case BUILD->{
                    if(!level.players().isEmpty()){returning("Solo arena custody changed during preparation.");return;}
                    buildCursor=build(level,buildCursor);if(buildCursor<(2*RADIUS+1)*(2*RADIUS+1)*18)return;
                    if(owner.serverLevel()!=owner.server.overworld()||owner.position().distanceToSqr(checkpoint.home().position())>.0025
                            ||!safe(owner.serverLevel(),owner,owner.position())||RangedPlayerSessions.ready(owner).isEmpty()){
                        returning("Admission position changed; return preserved.");return;
                    }
                    PowerCombat.clear(owner);owner.stopRiding();owner.teleportTo(level,.5,FEET,-10.5,0,0);
                    if(owner.serverLevel()!=level){returning("Native trial travel did not complete.");return;}
                    owner.setDeltaMovement(Vec3.ZERO);owner.fallDistance=0;step=Step.CUSTODY;started=now;
                }
                case CUSTODY->{
                    if(!solo()){returning("Solo arena custody changed.");return;}
                    if(RangedPlayerSessions.ready(owner).isEmpty())return;
                    attempt=RangedJobAttempt.begin(owner,checkpoint).orElse(null);
                    if(attempt==null){returning("Actual native trial readiness changed.");return;}
                    startRoom();
                }
                case COMBAT->{
                    if(!solo()||!attempt.current()||!inside(owner.position())){returning("Original solo actor or arena boundary changed.");return;}
                    if(now-started>ROOM_TICKS){returning("The chamber deadline expired; previous chambers preserved.");return;}
                    for(var death:List.copyOf(deaths)){
                        if(death.event.isCanceled()){deaths.remove(death);continue;}
                        if(death.original.deathTime>0&&!death.original.isAlive()){
                            attempt.nativeDeath(death.original,death.event.getSource().getEntity() instanceof LivingEntity attacker?attacker:null);deaths.remove(death);
                        }
                    }
                    int observed=progressFlags();
                    if(observed!=lastObserved){
                        lastObserved=observed;
                        var remaining=objective();
                        if(!remaining.equals(lastObjective)&&enemies.stream().anyMatch(Entity::isAlive)){
                            lastObjective=remaining;tell(owner,remaining);
                        }
                    }
                    if(attempt.advance()){
                        if(outcomes!=null){outcomes.close();outcomes=null;}
                        RangedCombatRuntime.current(owner).ifPresent(RangedCombatRuntime::finishTrialSources);
                        clearEnemies();checkpoint=journal.checkpoint(checkpoint,attempt);
                        if(checkpoint==null)throw new IllegalStateException("Original chamber checkpoint refused its current attempt");
                        save(Step.CHECKPOINT);tell(owner,"Chamber completed through native combat. Saving "+checkpoint.completed()+"/6.");
                    }else if(enemies.stream().allMatch(e->!e.isAlive())&&deaths.isEmpty()){
                        returning("Enemies were defeated before the chamber objective. Completed earlier chambers preserved.");
                    }else if(enemies.stream().anyMatch(e->e.isRemoved()&&e.isAlive()||e.isAlive()&&!inside(e.position()))){
                        returning("An original chamber enemy left native arena custody.");
                    }
                }
                case CHECKPOINT->{if(durable()){if(attempt.complete())returning("All six chambers completed. Return and select the native Vessel.");else startRoom();}}
                case RETURN->{
                    if(owner.serverLevel()==level){
                        var destination=owner.server.overworld();var home=checkpoint.home();Vec3 at=returnPosition(destination,owner,home.position());
                        if(at==null){reason="No loaded safe return position; original journal retained.";return;}
                        owner.stopRiding();owner.teleportTo(destination,at.x,at.y,at.z,home.yaw(),home.pitch());
                        if(owner.serverLevel()==level)return;owner.setDeltaMovement(Vec3.ZERO);owner.fallDistance=0;
                    }
                    // Death/respawn or another legitimate native exit retains
                    // its actual destination. Never rewind a surviving body.
                    var next=journal.returned(checkpoint);if(next==null){close(false);return;}checkpoint=next;save(Step.RETURN_SAVE);
                }
                case RETURN_SAVE->{if(durable()&&RangedPlayerSessions.ready(owner).filter(ready->ready.current(owner)).isPresent()){tell(owner,reason);close(false);}}
            }
        }
        boolean solo(){return owner.serverLevel()==level&&level.players().size()==1&&level.players().getFirst()==owner;}
        void startRoom(){
            if(!attempt.current()||!solo())throw new IllegalStateException("Original solo trial body required");
            clearEnemies();RangedCombatRuntime.current(owner).ifPresent(RangedCombatRuntime::finishTrialSources);
            // No MP/HP, learned skills, cooldowns, fatigue or inventory reset.
            switch(attempt.chamber()){
                case GASTER,BONES->{spawn(EntityType.HUSK,-4,8,false);spawn(EntityType.HUSK,4,8,false);}
                case GRAVITY->spawn(EntityType.HUSK,0,8,false);
                case EVASION->spawn(EntityType.SKELETON,0,8,false);
                case COMBINED->{spawn(EntityType.HUSK,-6,8,false);spawn(EntityType.HUSK,6,8,false);spawn(EntityType.SKELETON,0,12,false);}
                case GUARDIAN->spawn(EntityType.WITHER_SKELETON,0,8,true);
            }
            if(!attempt.beginChamber(enemies))throw new IllegalStateException("Original active native chamber bodies rejected");
            step=Step.COMBAT;started=owner.server.getTickCount();
            outcomes=FamilyDamageObservations.open(owner,()->step==Step.COMBAT&&attempt.current()&&solo(),attempt::accepts,attempt::paidDamage).orElse(null);
            if(outcomes==null)throw new IllegalStateException("Original paid outcome observer is unavailable");
            lastObserved=progressFlags();lastObjective=objective();
            tell(owner,switch(attempt.chamber()){
                case GASTER->"Gaster chamber: land paid Gaster damage, then defeat the enemies.";
                case BONES->"Bone chamber: land paid Bone Dominion damage, then defeat the enemies.";
                case GRAVITY->"Gravity chamber: move an enemy with paid gravity, then defeat it.";
                case EVASION->"Evasion chamber: evade an actual enemy arrow using paid evasion, then defeat the archer.";
                case COMBINED->"Combined chamber: paid Gaster and bone damage, real gravity movement and paid arrow evasion; then defeat all enemies.";
                case GUARDIAN->"Judgment Guardian: land paid Sans damage and defeat the Guardian. Ordinary damage and death apply.";
            });
        }
        <T extends Mob> void spawn(EntityType<T> type,int x,int z,boolean guardian){
            var body=type.create(level);if(body==null)throw new IllegalStateException("Native chamber mob unavailable");
            boolean placed=false;
            for(var offset:List.of(new BlockPos(0,0,0),new BlockPos(-4,0,0),new BlockPos(4,0,0),new BlockPos(0,0,-4),new BlockPos(-4,0,-4),new BlockPos(4,0,-4))){
                body.moveTo(x+offset.getX()+.5,FEET,z+offset.getZ()+.5,180,0);
                var box=body.getBoundingBox();var feet=body.blockPosition();
                if(inside(body.position())&&level.hasChunkAt(feet)&&level.noCollision(body,box)&&!level.containsAnyLiquid(box)
                        &&level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP)
                        &&level.getEntitiesOfClass(LivingEntity.class,box,e->e.isAlive()).isEmpty()){placed=true;break;}
            }
            if(!placed)throw new IllegalStateException("No loaded unobstructed supported authored enemy placement");
            body.finalizeSpawn(level,level.getCurrentDifficultyAt(body.blockPosition()),MobSpawnType.EVENT,null);
            if(guardian){body.setCustomName(Component.literal("Judgment Guardian"));body.setCustomNameVisible(true);
                Objects.requireNonNull(body.getAttribute(Attributes.MAX_HEALTH)).setBaseValue(120);body.setHealth(body.getMaxHealth());
                Objects.requireNonNull(body.getAttribute(Attributes.ATTACK_DAMAGE)).setBaseValue(6);
            }
            body.setPersistenceRequired();body.setCanPickUpLoot(false);body.setTarget(owner);
            body.getPersistentData().putUUID(TAG,checkpoint.attempt());body.getPersistentData().putBoolean("huntersgates_mastery_farm",true);
            // Register exact identity before EntityJoinLevelEvent. The tag only
            // suppresses abandoned trial farming; it never proves an objective.
            enemies.add(body);if(!level.addFreshEntity(body)||body.isNoAi()||body.noPhysics||body.isInvulnerable())throw new IllegalStateException("Native active enemy admission failed");
        }
        void clearEnemies(){for(var body:List.copyOf(enemies))if(!body.isRemoved())body.discard();enemies.clear();deaths.clear();}
        void returning(String message){
            reason=message;clearEnemies();if(outcomes!=null){outcomes.close();outcomes=null;}if(attempt!=null){attempt.close();attempt=null;}
            PowerCombat.clear(owner);step=Step.RETURN;started=owner.server.getTickCount();
        }
        void close(boolean recover){
            clearEnemies();if(outcomes!=null)outcomes.close();if(attempt!=null)attempt.close();ACTIVE.remove(owner.server,this);
            if(recover&&physical(owner))RangedJobTrial.recover(owner);
        }
    }
    static void gravityOutcome(ServerPlayer owner,RangedGravityController original){var session=ACTIVE.get(owner.server);if(session!=null&&session.owner==owner&&session.step==Step.COMBAT&&session.attempt!=null)session.attempt.gravityOutcome(original);}
    static void evasionOutcome(ServerPlayer owner){var session=ACTIVE.get(owner.server);if(session!=null&&session.owner==owner&&session.step==Step.COMBAT&&session.attempt!=null)session.attempt.evasionOutcome();}
    private static boolean inside(Vec3 at){return Double.isFinite(at.lengthSqr())&&Math.abs(at.x)<RADIUS-1&&Math.abs(at.z)<RADIUS-1&&at.y>=FEET-1&&at.y<FEET+15;}
    private static boolean safe(ServerLevel level,ServerPlayer owner,Vec3 at){
        var feet=BlockPos.containing(at);var box=owner.getBoundingBox().move(at.subtract(owner.position()));
        return Double.isFinite(at.lengthSqr())&&level.hasChunkAt(feet)&&level.hasChunkAt(feet.below())&&level.getWorldBorder().isWithinBounds(box)
                &&feet.getY()>level.getMinBuildHeight()&&feet.getY()<level.getMaxBuildHeight()-2
                &&PowerCombat.isLoadedAndUnobstructed(level,owner,box)&&!level.containsAnyLiquid(box)
                &&level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP)
                &&level.getEntitiesOfClass(LivingEntity.class,box,e->e!=owner&&e.isAlive()).isEmpty();
    }
    private static Vec3 returnPosition(ServerLevel level,ServerPlayer p,Vec3 home){
        if(safe(level,p,home))return home;
        for(int y=0;y<=4;y++)for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){var at=home.add(x,y,z);if(safe(level,p,at))return at;}
        return null; // Do not load a distant chunk, erase terrain or replace a journal.
    }
    private static int build(ServerLevel level,int cursor){
        if(!level.dimension().equals(DIMENSION))throw new IllegalStateException("Owned trial dimension only");
        // Fixed authored geometry only. Never write to an ordinary world or
        // accept player-selected coordinates/radii; no world terrain powers.
        int side=2*RADIUS+1,total=side*side*18,end=Math.min(total,cursor+512);
        for(;cursor<end;cursor++){
            int y=FEET-1+cursor%18,z=-RADIUS+(cursor/18)%side,x=-RADIUS+cursor/(18*side);
            boolean wall=Math.abs(x)==RADIUS||Math.abs(z)==RADIUS||y==FEET+16;
            var block=wall?Blocks.BEDROCK:y==FEET-1?((x%6==0&&z%6==0)?Blocks.SEA_LANTERN:Blocks.DEEPSLATE_TILES):Blocks.AIR;
            var pos=new BlockPos(x,y,z);if(!level.getBlockState(pos).is(block))level.setBlock(pos,block.defaultBlockState(),3);
        }
        return cursor;
    }
    private static void recover(ServerPlayer p){
        if(!physical(p)||!adopted(p)||ACTIVE.containsKey(p.server))return;
        var journal=RangedJobJournal.get(p.server);var saved=journal.read(p.getUUID());if(saved==null||!saved.pendingReturn())return;
        var level=p.server.getLevel(DIMENSION);if(level==null)return;
        var session=new Session(p,level,journal,saved);session.step=Step.RETURN;session.reason="Interrupted Judgment encounter recovered; completed chambers preserved.";ACTIVE.put(p.server,session);
    }
    private static void tell(ServerPlayer p,String message){if(message!=null&&!message.isBlank())p.sendSystemMessage(Component.literal(message));}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        var s=ACTIVE.get(event.getServer());if(s!=null)try{s.tick();}catch(RuntimeException failure){LOG.log(System.Logger.Level.ERROR,"Sans Job Change interrupted; original checkpoint and return preserved",failure);s.returning("Judgment encounter interrupted; original return retained.");}
        if(event.getServer().getTickCount()%100==0)for(var p:event.getServer().getPlayerList().getPlayers())if(!ACTIVE.containsKey(event.getServer()))recover(p);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void died(LivingDeathEvent event){
        if(!(event.getEntity().level() instanceof ServerLevel level))return;var session=ACTIVE.get(level.getServer());if(session==null)return;
        if(event.getEntity()==session.owner){if(!event.isCanceled())session.close(false);return;}
        if(event.getEntity() instanceof Mob mob&&session.enemies.stream().anyMatch(body->body==mob)&&!event.isCanceled())session.deaths.add(new Death(mob,event));
    }
    @SubscribeEvent public static void drops(LivingDropsEvent event){if(isTrialEntity(event.getEntity()))event.setCanceled(true);}
    @SubscribeEvent public static void xp(LivingExperienceDropEvent event){if(isTrialEntity(event.getEntity()))event.setDroppedExperience(0);}
    @SubscribeEvent public static void joined(EntityJoinLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel level)||!level.dimension().equals(DIMENSION)||!(event.getEntity() instanceof Mob mob))return;
        var s=ACTIVE.get(level.getServer());if(s==null||s.enemies.stream().noneMatch(body->body==mob))event.setCanceled(true);
    }
    @SubscribeEvent public static void broken(BlockEvent.BreakEvent event){if(event.getLevel() instanceof ServerLevel level&&level.dimension().equals(DIMENSION))event.setCanceled(true);}
    @SubscribeEvent public static void placed(BlockEvent.EntityPlaceEvent event){if(event.getLevel() instanceof ServerLevel level&&level.dimension().equals(DIMENSION))event.setCanceled(true);}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){if(event.getEntity() instanceof ServerPlayer p){var s=ACTIVE.get(p.server);if(s!=null&&s.owner==p)s.close(false);}}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){var session=ACTIVE.get(event.getServer());if(session!=null)session.close(false);}
}
