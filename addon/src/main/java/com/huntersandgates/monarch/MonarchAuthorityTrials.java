package com.huntersandgates.monarch;
import com.huntersandgates.HuntersGates;
import com.huntersandgates.equipment.AuthorityFragmentItem;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.*;
import com.huntersandgates.policy.MonarchAuthorityJourney.*;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.PowerMasteryEvents.AuthorityOutcome;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.HunterMana;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;

/** Seven original Monarchs share custody, not powers or a second progression owner.
 * Awards follow native payment, original encounter death and saved safe return.
 * Shadow and Judgment keep their existing independent owners. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class MonarchAuthorityTrials {
    public enum Change { RESERVE, ARM, DEFEAT, FAIL, RETURN }
    private enum Step { RESERVE, WAIT_GATE, BUILD, CUSTODY, JOIN, ATTUNE, COMBAT, RETURN }
    private static final Map<ServerPlayer,Session> ACTIVE=new IdentityHashMap<>();
    private static final System.Logger LOG=System.getLogger(MonarchAuthorityTrials.class.getName());
    private MonarchAuthorityTrials() {}
    /** Only Session.publish constructs this current-call capability. */
    public static final class NativeChange {
        private final Session original;
        private final Change operation;
        private final AuthorityLedger expected;
        private final long now;
        private final int tick;
        private final UUID award=UUID.randomUUID();
        private NativeChange(Session original,Change operation,AuthorityLedger expected){
            this.original=original;this.operation=operation;this.expected=expected;
            now=original.server.overworld().getGameTime();tick=original.server.getTickCount();
        }
        public MinecraftServer server(){return original.server;} public Change operation(){return operation;}
        public UUID owner(){return original.owner.getUUID();} public UUID attempt(){return original.attempt;}
        public UUID session(){return original.actorSession;} public String monarch(){return original.monarch;}
        public String claim(){return original.claim;} public Kind kind(){return original.kind;}
        public UUID fragment(){return original.fragment;} public UUID transaction(){return original.transaction;}
        public UUID issueReceipt(){return original.issueReceipt;} public UUID parent(){return original.parent;}
        public UUID parentReceipt(){return original.parentReceipt;} public long now(){return now;}
        public double homeX(){return original.home.x;} public double homeY(){return original.home.y;}
        public double homeZ(){return original.home.z;} public float homeYaw(){return original.yaw;}
        public float homePitch(){return original.pitch;} public String dimension(){return original.dimension;}
        public UUID instance(){return original.instanceId;} public UUID awardEvent(){return award;}
        public List<UUID> roster(){return original.roster.stream().map(Entity::getUUID).toList();}
        public List<Paid> useful(){return List.copyOf(original.useful);}
        public List<Paid> fatal(){return original.roster.stream().map(b->original.fatals.get(b.getUUID())).toList();}
        public List<Defeat> defeats(){return original.roster.stream().map(b->original.defeats.get(b.getUUID())).toList();}
        public UUID returnReceipt(){return original.returnProof==null?null:original.returnProof.receipt;}
        public boolean authenticates(MinecraftServer server,AuthorityLedger ledger){
            if(server!=original.server||!server.isSameThread()||ledger!=expected||original.pendingChange!=this
                    ||tick!=server.getTickCount()||now!=server.overworld().getGameTime()||!original.live()||!physical(original.owner)
                    ||!PowerPolicyServer.authorityHealthy(server)||PowerPolicyServer.authorityLedger(server)!=ledger
                    ||ledger.monarchJourneys().get(attempt())!=original.checkpoint)return false;
            return switch(operation){
                case RESERVE->original.step==Step.RESERVE&&original.checkpoint==null&&original.eligible()
                        &&ledger.pendingMonarchJourney(owner()).isEmpty()&&original.reserveAllowed(ledger)
                        &&original.owner.serverLevel()==server.overworld()&&original.owner.position().equals(original.home)
                        &&MonarchAuthorityArena.safe(server.overworld(),original.owner,original.home);
                case ARM->original.checkpoint!=null&&original.checkpoint.state()==State.RESERVED&&original.eligible()
                        &&original.encounterCurrent()&&original.actorSession.equals(PowerCombat.castSession(original.owner))
                        &&(kind()==Kind.DISCOVERY?original.step==Step.CUSTODY
                            :original.step==Step.JOIN&&original.joinedOriginals());
                case DEFEAT->original.checkpoint!=null&&original.eligible()
                        &&(kind()==Kind.ATTUNEMENT?original.step==Step.ATTUNE&&original.consumed():original.step==Step.COMBAT&&original.victory());
                case FAIL->original.step==Step.RETURN&&kind()!=Kind.ATTUNEMENT&&original.checkpoint!=null
                        &&(original.checkpoint.state()==State.RESERVED||original.checkpoint.state()==State.ARMED);
                case RETURN->original.step==Step.RETURN&&original.checkpoint!=null
                        &&(original.checkpoint.state()==State.DEFEATED||original.checkpoint.state()==State.FAILED_RETURN_PENDING)
                        &&original.returnProof!=null&&original.returnProof.original==original.checkpoint
                        &&original.returnProof.owner==original.owner&&original.returnProof.current();
            };
        }
    }
    public record Observation(String monarch,String kind,String step,String checkpoint,UUID attempt,UUID instance,
                              int goals,int requiredGoals,List<UUID> originals,int confirmedDefeats,String reason){}
    public static Optional<Observation> observe(ServerPlayer p){
        var s=ACTIVE.get(p);if(s==null||!s.live())return Optional.empty();
        return Optional.of(new Observation(s.monarch,s.kind.name(),s.step.name(),s.checkpoint==null?"":s.checkpoint.state().name(),
                s.attempt,s.instanceId,s.useful.size(),MonarchAuthorityRules.goals(s.monarch,s.kind).size(),
                s.roster.stream().map(Entity::getUUID).toList(),s.defeats.size(),s.reason));
    }
    /** Immutable observations of this owner's already performed lesson. These
     * records cannot open a source or authenticate a progression transition. */
    public static List<Paid> lessonProgress(ServerPlayer p){
        var s=ACTIVE.get(p);return s!=null&&s.live()?List.copyOf(s.useful):List.of();
    }
    public static boolean observing(LivingEntity actor){return actor instanceof ServerPlayer p&&ACTIVE.containsKey(p)&&ACTIVE.get(p).combatCurrent();}
    public static boolean ownsReturn(ServerPlayer p){return p!=null&&p.server!=null&&p.server.isSameThread()
            &&PowerPolicyServer.authorityHealthy(p.server)&&(ACTIVE.containsKey(p)||PowerPolicyServer.authorityLedger(p.server).pendingMonarchJourney(p.getUUID()).isPresent());}
    public static void outcome(AuthorityOutcome witness){
        if(witness==null||!witness.current()||!(witness.actor() instanceof ServerPlayer p))return;
        var s=ACTIVE.get(p);if(s!=null)s.observe(witness);
    }
    private static boolean physical(ServerPlayer p){return p!=null&&p.server!=null&&p.server.isSameThread()&&p.isAlive()&&!p.isRemoved()
            &&!p.isCreative()&&!p.isSpectator()&&!p.isInvulnerable()&&!p.noPhysics&&!HunterMana.isFree(p)
            &&p.server.getPlayerList().getPlayer(p.getUUID())==p&&p.serverLevel().getEntity(p.getUUID())==p;}

    public static String begin(ServerPlayer p,Kind kind){
        if(p!=null&&NaturalMonarchChoice.independent(p))
            return "Your path advances through combat and Gate clears. Use /huntermonarch authority for current goals.";
        if(p!=null&&com.huntersandgates.families.sans.ranged.JudgmentAwakening.awakened(p))
            return "Use /hunterjudgment for your own advancement goals.";
        if(kind==null||!MonarchEndgameQualification.mayBegin(p))return "Earn your original Monarch Job, level 100 and Transcendent family mastery first. Survival and native paid resources are required.";
        var ledger=PowerPolicyServer.authorityLedger(p.server);
        if(ownsReturn(p)){recover(p);return "Settle the original Monarch journey before beginning another. Use /huntermonarch authority status.";}
        var definition=MonarchEndgameQualification.identity(p).orElseThrow();
        if(ledger.monarchJourney(p.getUUID(),definition.id(),kind).isPresent())return "This original returned stage is already recorded.";
        if(p.serverLevel()!=p.server.overworld()||p.isPassenger()||p.isVehicle()||!MonarchAuthorityArena.safe(p.serverLevel(),p,p.position()))
            return "Begin on safe supported Overworld ground.";
        if(ACTIVE.size()>=64)return "Original Monarch journey capacity is currently occupied.";
        if(kind==Kind.DISCOVERY&&ledger.monarchJourneys().values().stream().anyMatch(h->h.owner().equals(p.getUUID())&&h.kind()==Kind.DISCOVERY&&h.returnedVictory()))
            return "Your first matching expedition Fragment has already been earned. Existing native Fragment trading and exceptional discoveries remain available.";
        if(kind!=Kind.ATTUNEMENT){
            var requiredResearch=missingResearch(p,definition.id(),kind);
            if(requiredResearch!=null)return "Learn "+requiredResearch+" through its original combat research before this trial.";
            var learned=NativeHunterAccess.learned(p);
            var missing=MonarchAuthorityRules.goals(definition.id(),kind).stream().map(MonarchAuthorityRules.Goal::ability).distinct()
                    .filter(id->{var ability=com.huntersandgates.platform.PowerCatalog.get().abilities().get(id);return ability==null||!learned.contains(ability.name());}).toList();
            if(!missing.isEmpty())return "Learn the original techniques for this lesson first: "+String.join(", ",missing)+".";
        }
        var s=new Session(p,definition.id(),MonarchNativeAccess.claimKey(definition).orElseThrow(),kind,null);
        if(kind==Kind.ATTUNEMENT){
            var f=AuthorityFragmentCustody.ownedFragment(p,s.monarch).orElse(null);
            if(f==null)return "Carry one authentic matching Authority Fragment in your original inventory.";
            var mark=AuthorityFragmentItem.read(AuthorityFragmentCustody.item(p.server,f.custody(),f.id())).orElse(null);
            if(mark==null)return "The original physical Fragment receipt is unavailable.";
            s.fragment=f.id();s.parent=f.id();s.parentReceipt=mark.receipt();s.issueReceipt=mark.receipt();
        }else if(MonarchAuthorityRules.combat(kind)){
            var parentKind=kind==Kind.PARTIAL?Kind.ATTUNEMENT:kind==Kind.COMPLETE?Kind.PARTIAL:Kind.COMPLETE;
            var h=MonarchEndgameQualification.returned(p,s.monarch,parentKind).orElse(null);
            if(h==null)return "Earn and physically return from the original "+parentKind.name().toLowerCase(Locale.ROOT)+" stage first.";
            s.parent=h.attempt();s.parentReceipt=h.returned().orElseThrow().receipt();s.fragment=h.fragment();s.transaction=h.transaction();s.issueReceipt=h.issueReceipt();
            var level=p.server.getLevel(MonarchAuthorityArena.DIMENSION);
            if(level==null||level.getDifficulty()==Difficulty.PEACEFUL)return "The hostile Monarch chamber is unavailable.";
            s.arena=MonarchAuthorityArena.acquire(p,s.attempt).orElse(null);
            if(s.arena==null)return "Another original solo Monarch chamber or return currently owns the realm.";
        }
        s.homeCustody=MonarchAuthorityHomeCustody.admit(p,s.attempt,s.home).orElse(null);
        if(s.homeCustody==null){s.close();return "The original already-loaded home could not be retained for safe return.";}
        ACTIVE.put(p,s);
        if(!MonarchAuthorityNativeCheckpoint.player(p)||!s.publish(Change.RESERVE)){s.close();return "Original admission checkpoints did not settle; no new reward was granted.";}
        s.step=kind==Kind.ATTUNEMENT?Step.ATTUNE:kind==Kind.DISCOVERY?Step.WAIT_GATE:Step.BUILD;
        s.reason=kind==Kind.DISCOVERY?"Enter an ordinary solo S-rank Gate, complete your authored lesson and defeat its original boss with your own paid source; use the native Gate to return."
                :kind==Kind.ATTUNEMENT?"Settling the original physical Fragment consumption.":"Preparing the bounded original chamber. Native costs, cooldowns, AI and death remain active.";
        return s.reason;
    }
    private static String missingResearch(ServerPlayer p,String monarch,Kind kind){
        var goals=MonarchAuthorityRules.goals(monarch,kind);
        boolean summon=goals.stream().anyMatch(g->g.mechanic()==MonarchAuthorityRules.Mechanic.SUMMON_ASSIST);
        if(summon&&monarch.equals("frost")&&!MonarchFrostDevelopment.has(p,MonarchFrostDevelopment.GUARDIANS))return "Frost Guardians";
        if(summon&&Set.of("destruction","evolution").contains(monarch)&&MonarchLineages.deployments(p,monarch,1).isEmpty())return "an original "+monarch+" cohort";
        if(monarch.equals("iron_body")&&goals.stream().anyMatch(g->g.mechanic()==MonarchAuthorityRules.Mechanic.CONTROL)
                &&!MonarchIronDevelopment.has(p,MonarchIronDevelopment.TEMPERED_COUNTER))return "Tempered Counter";
        return null;
    }
    public static String leave(ServerPlayer p){
        var s=ACTIVE.get(p);if(s==null){recover(p);return "Original Monarch return checked.";}
        if(s.kind==Kind.ATTUNEMENT)return "Original physical Fragment consumption must settle; it cannot be abandoned after reservation.";
        s.returning("Journey abandoned. No new stage will be earned.");return s.kind==Kind.DISCOVERY?"Use the original native Gate to return; this request does not bypass Gate custody.":"Safe original return requested.";
    }
    public static List<String> status(ServerPlayer p){
        if(p==null||!PowerPolicyServer.authorityHealthy(p.server))return List.of("Original Authority history is unavailable and preserved.");
        var lines=new ArrayList<String>();var s=ACTIVE.get(p);
        if(s!=null){lines.add(s.monarch+" "+s.kind.name().toLowerCase(Locale.ROOT)+": "+s.step.name().toLowerCase(Locale.ROOT)+". "+s.reason);
            var goals=MonarchAuthorityRules.goals(s.monarch,s.kind);if(s.step==Step.COMBAT&&s.useful.size()<goals.size()){
                var next=goals.get(s.useful.size());lines.add("Next lesson "+(s.useful.size()+1)+"/"+goals.size()+": "+next.id()+" ("+next.ability()+", "+next.mechanic().name().toLowerCase(Locale.ROOT)+").");}
            lines.add("Confirmed original paid defeats: "+s.defeats.size()+"/"+s.roster.size()+".");
        }else{
            if(!ownsReturn(p)){
                var common=NaturalMonarchProgress.status(p);
                if(!common.isEmpty())return common;
                if(com.huntersandgates.families.sans.ranged.JudgmentAwakening.awakened(p))
                    return com.huntersandgates.families.sans.ranged.JudgmentDevelopment.status(p);
            }
            var identity=MonarchEndgameQualification.identity(p).orElse(null);
            if(identity==null)return List.of("No current shared Monarch endgame identity. Shadow and Judgment retain their original progression owners.");
            lines.add(identity.name()+": "+MonarchEndgameQualification.earnedAuthority(p).map(Enum::name).orElse("unattuned")
                    +"; God qualification "+(MonarchEndgameQualification.earnedGod(p).isPresent()?"earned":"unearned")+".");
            if(PowerPolicyServer.authorityLedger(p.server).pendingMonarchJourney(p.getUUID()).isPresent())lines.add("Original return or Fragment settlement is pending; /huntermonarch authority return resumes it.");
            else if(p.serverLevel()==p.server.overworld())lines.add(MonarchTrialPreparation.describe(p));
        }
        lines.add("Use authority expedition, attune, partial, complete or divine. Each later trial needs its own completed physical return.");
        return List.copyOf(lines);
    }

    private record Death(Mob body,LivingDeathEvent nativeEvent,UUID event,long at,int tick){}
    private record Damage(AuthorityOutcome source,Paid paid,int tick){}
    private static final class Session {
        final ServerPlayer owner;final MinecraftServer server;final UUID attempt;
        final String monarch,claim;final Kind kind;final Vec3 home;final float yaw,pitch;
        UUID actorSession,fragment=UUID.randomUUID(),transaction=UUID.randomUUID(),issueReceipt=UUID.randomUUID(),parent,parentReceipt,instanceId;
        String dimension="minecraft:overworld",reason="Waiting for original admission.";
        Step step=Step.RESERVE;MonarchAuthorityJourney checkpoint;MonarchAuthorityArena arena;MonarchAuthorityHomeCustody.Lease homeCustody;
        DungeonInstanceSavedData saved;DungeonInstanceSavedData.Instance instance;ServerLevel world;
        final Map<UUID,Mob> originals=new LinkedHashMap<>();final List<Mob> roster=new ArrayList<>();
        final List<Paid> useful=new ArrayList<>();final Map<UUID,Damage> damage=new HashMap<>();
        final Map<UUID,Death> deaths=new HashMap<>();final Map<UUID,Paid> fatals=new HashMap<>();final Map<UUID,Defeat> defeats=new HashMap<>();
        NativeChange pendingChange;MonarchAuthorityNativeCheckpoint.ReturnProof returnProof;
        int started;boolean closed;final long buildStartedNanos;
        int buildHomeObservationTick=-1;Boolean buildHomeReady;boolean buildTimeoutObserved;
        Session(ServerPlayer p,String monarch,String claim,Kind kind,MonarchAuthorityJourney original){
            owner=p;server=p.server;this.monarch=monarch;this.claim=claim;this.kind=kind;checkpoint=original;
            attempt=original==null?UUID.randomUUID():original.attempt();instanceId=original==null?attempt:original.instance();
            actorSession=original==null?PowerCombat.castSession(p):original.session();
            home=original==null?p.position():new Vec3(original.homeX(),original.homeY(),original.homeZ());
            yaw=original==null?p.getYRot():original.homeYaw();pitch=original==null?p.getXRot():original.homePitch();started=server.getTickCount();
            buildStartedNanos=System.nanoTime();
            if(original!=null){fragment=original.fragment();transaction=original.transaction();issueReceipt=original.issueReceipt();parent=original.parent().orElse(null);
                parentReceipt=original.parentReceipt().orElse(null);dimension=original.dimension();}
        }
        boolean live(){return !closed&&server.isSameThread()&&ACTIVE.get(owner)==this;}
        boolean eligible(){return MonarchEndgameQualification.mayBegin(owner)&&MonarchEndgameQualification.identity(owner)
                .filter(d->d.id().equals(monarch)&&MonarchNativeAccess.claimKey(d).filter(claim::equals).isPresent()).isPresent();}
        boolean reserveAllowed(AuthorityLedger ledger){
            if(ledger.monarchJourney(owner.getUUID(),monarch,kind).isPresent())return false;
            if(kind==Kind.DISCOVERY)return ledger.monarchJourneys().values().stream().noneMatch(h->h.owner().equals(owner.getUUID())&&h.kind()==Kind.DISCOVERY&&h.returnedVictory());
            if(kind==Kind.ATTUNEMENT){var f=ledger.fragments().get(fragment);return f!=null&&f.id().equals(parent)
                    &&AuthorityFragmentCustody.authentic(server,f,true)&&f.custody().equals(AuthorityFragmentCustody.inventory(owner.getUUID()))
                    &&AuthorityFragmentItem.read(AuthorityFragmentCustody.item(server,f.custody(),f.id())).filter(m->m.receipt().equals(parentReceipt)).isPresent()
                    &&ledger.progress().get(new AuthorityLedger.Key(PowerHolder.player(owner.getUUID()),monarch))==null;}
            var wanted=kind==Kind.PARTIAL?Kind.ATTUNEMENT:kind==Kind.COMPLETE?Kind.PARTIAL:Kind.COMPLETE;
            return MonarchEndgameQualification.returned(owner,monarch,wanted).filter(h->h.attempt().equals(parent)&&h.fragment().equals(fragment)
                    &&h.transaction().equals(transaction)&&h.returned().orElseThrow().receipt().equals(parentReceipt)).isPresent();
        }
        boolean publish(Change operation){
            if(!live()||!PowerPolicyServer.authorityHealthy(server))return false;
            var expected=PowerPolicyServer.authorityLedger(server);var change=new NativeChange(this,operation,expected);pendingChange=change;
            try{boolean committed=PowerPolicyServer.publishMonarchJourney(change);var after=PowerPolicyServer.authorityLedger(server).monarchJourneys().get(attempt);
                if(after!=null)checkpoint=after;return committed&&after!=null;
            }finally{pendingChange=null;}
        }
        boolean consumed(){var t=PowerPolicyServer.authorityLedger(server).transactions().get(transaction);
            return checkpoint!=null&&checkpoint.state()==State.RESERVED&&t!=null&&t.kind()==AuthorityLedger.TxKind.CONSUME
                    &&t.state()==AuthorityLedger.TxStatus.COMMITTED&&t.fragment().equals(fragment)&&attempt.equals(t.attempt())
                    &&t.source().holder().filter(PowerHolder.player(owner.getUUID())::equals).isPresent();}
        boolean encounterCurrent(){
            return physical(owner)&&world!=null&&owner.serverLevel()==world&&saved!=null&&DungeonInstanceSavedData.get(world)==saved
                    &&instance!=null&&saved.getInstance(instanceId).orElse(null)==instance&&instance.dimension().equals(world.dimension())
                    &&instance.participants().equals(Set.of(owner.getUUID()))
                    &&(kind==Kind.DISCOVERY?instance.id().toString().equals(owner.getPersistentData().getString("slr_dungeon_instance"))&&inside(instance,owner)
                        :arena!=null&&arena.current()&&arena.inside(owner)&&world.players().size()==1&&world.players().getFirst()==owner);
        }
        boolean combatCurrent(){return live()&&step==Step.COMBAT&&eligible()&&encounterCurrent()&&checkpoint!=null&&checkpoint.state()==State.ARMED
                &&PowerPolicyServer.authorityLedger(server).monarchJourneys().get(attempt)==checkpoint&&PowerCombat.isCurrentSession(owner,actorSession);}
        /** Only after the original COMBAT guard has refused. These observations
         * cannot create a cast session, load a chunk or refresh a saved owner.
         * The tick's existing physical/eligibility/ledger checks already passed;
         * no admission predicate or SavedData factory is queried a second time. */
        void traceCombatCustodyRefusal(){
            try{
                var currentWorld=owner.serverLevel();var feet=owner.blockPosition();
                var tag=owner.getPersistentData().getString("slr_dungeon_instance");
                var row=new LinkedHashMap<String,Object>();row.put("schema",1);
                row.put("scope","read_only_after_original_combat_refusal");
                row.put("monarch",monarch);row.put("kind",kind.name());row.put("step",step.name());
                row.put("actor",owner.getStringUUID());row.put("attempt",attempt.toString());
                row.put("native_tick",server.getTickCount());row.put("world_tick",server.overworld().getGameTime());
                row.put("tick_entry_physical_eligible_ledger_checks_passed",true);
                row.put("active_session_owner",ACTIVE.get(owner)==this);row.put("closed",closed);
                row.put("captured_cast_session",actorSession==null?"":actorSession.toString());
                row.put("captured_cast_session_current",PowerCombat.isCurrentSession(owner,actorSession));
                row.put("checkpoint_state",checkpoint==null?"":checkpoint.state().name());
                row.put("checkpoint_session",checkpoint==null?"":checkpoint.session().toString());
                row.put("checkpoint_instance",checkpoint==null?"":checkpoint.instance().toString());
                row.put("armed_at",checkpoint==null?-1:checkpoint.armedAt());
                row.put("actual_dimension",custodyText(currentWorld.dimension().location().toString()));
                row.put("captured_dimension",world==null?"":custodyText(world.dimension().location().toString()));
                row.put("same_world_reference",currentWorld==world);
                row.put("saved_owner_present",saved!=null);
                row.put("instance",instanceId==null?"":instanceId.toString());
                row.put("same_saved_instance_reference",saved!=null&&instance!=null&&saved.getInstance(instanceId).orElse(null)==instance);
                row.put("instance_dimension_matches",instance!=null&&world!=null&&instance.dimension().equals(world.dimension()));
                row.put("participant_count",instance==null?-1:instance.participants().size());
                row.put("owner_is_participant",instance!=null&&instance.participants().contains(owner.getUUID()));
                row.put("native_instance_tag",custodyText(tag));row.put("native_instance_tag_truncated",tag.length()>128);
                row.put("native_instance_tag_matches",instance!=null&&instance.id().toString().equals(tag));
                row.put("position",List.of(owner.getX(),owner.getY(),owner.getZ()));
                row.put("feet",List.of(feet.getX(),feet.getY(),feet.getZ()));
                row.put("current_chunk_present",currentWorld.getChunkSource().getChunkNow(feet.getX()>>4,feet.getZ()>>4)!=null);
                int rooms=instance==null?0:instance.rooms().size(),sampled=Math.min(256,rooms);boolean roomMember=false;
                for(int i=0;i<sampled;i++)if(instance.rooms().get(i).bounds().contains(feet))roomMember=true;
                row.put("original_room_member",roomMember);row.put("rooms_sampled",sampled);row.put("rooms_truncated",rooms>sampled);
                row.put("changing_dimension",owner.isChangingDimension());
                row.put("connected_original_actor",server.getPlayerList().getPlayer(owner.getUUID())==owner);
                row.put("tracked_original_actor",currentWorld.getEntity(owner.getUUID())==owner);
                if(kind!=Kind.DISCOVERY){
                    row.put("arena_current",arena!=null&&arena.current());row.put("inside_arena",arena!=null&&arena.inside(owner));
                    row.put("captured_world_player_count",world==null?-1:world.players().size());
                    row.put("captured_world_has_only_owner",world!=null&&world.players().size()==1&&world.players().getFirst()==owner);
                }
                LOG.log(System.Logger.Level.WARNING,"HG_MONARCH_AUTHORITY_CUSTODY_REFUSAL "+new com.google.gson.Gson().toJson(row));
            }catch(RuntimeException diagnostic){
                LOG.log(System.Logger.Level.WARNING,"HG_MONARCH_AUTHORITY_CUSTODY_REFUSAL_UNAVAILABLE "+diagnostic.getClass().getSimpleName());
            }
        }
        private static String custodyText(String value){return value.length()>128?value.substring(0,128):value;}
        boolean joinedOriginals(){
            if(!MonarchAuthorityRules.combat(kind)||!encounterCurrent()||roster.size()!=MonarchAuthorityRules.opponents(kind)
                    ||!PowerCombat.isCurrentSession(owner,actorSession)||owner.isChangingDimension())return false;
            return roster.stream().allMatch(body->originals.get(body.getUUID())==body&&world.getEntity(body.getUUID())==body
                    &&body.level()==world&&body.isAlive()&&!body.isRemoved()&&!body.isNoAi()&&!body.noPhysics&&!body.isInvulnerable()
                    &&inside(instance,body)&&world.isPositionEntityTicking(body.blockPosition())
                    &&attempt.toString().equals(body.getPersistentData().getString(DungeonMobLevelAdapter.INSTANCE_TAG)));
        }
        boolean captureGate(){
            var tag=owner.getPersistentData().getString("slr_dungeon_instance");if(tag.isBlank()||owner.serverLevel()==server.overworld())return false;
            try{var id=UUID.fromString(tag);var level=owner.serverLevel();
                // Native entry can expose a cached/loading FULL chunk before
                // its distance tickets and entity visibility have settled.
                // Wait before the first session capture/ARM; an already armed
                // encounter keeps every original custody/refusal requirement.
                if(owner.isChangingDimension()||!level.isPositionEntityTicking(owner.blockPosition()))return false;
                var data=DungeonInstanceSavedData.get(level);var candidate=data.getInstance(id).orElse(null);
                if(candidate==null||candidate.completed()||!candidate.dimension().equals(level.dimension())||!candidate.participants().equals(Set.of(owner.getUUID()))
                        ||candidate.rooms().isEmpty()||candidate.rooms().size()>256||candidate.encounters().size()>256||!inside(candidate,owner)
                        ||!MonarchAuthorityGate.ordinaryS(owner,candidate))return false;
                // Native Gate entry can precede its first encounter activation.
                // Do not start personal lesson clocks before a current original
                // cohort exists; later rooms and waves remain ordinary captures.
                var candidates=captureCandidates(level,candidate,id);
                if(candidates.isEmpty())return false;
                // A loaded original may still await entity visibility under an
                // existing native ticking demand. Distant active rooms outside
                // that demand keep their ordinary multi-room capture behavior.
                for(var original:candidates){
                    var body=original.body();
                    if(level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(body.chunkPosition().toLong())
                            &&!level.isPositionEntityTicking(body.blockPosition()))return false;
                }
                world=level;saved=data;instance=candidate;instanceId=id;dimension=level.dimension().location().toString();actorSession=PowerCombat.castSession(owner);
                return true;
            }catch(IllegalArgumentException malformed){return false;}
        }
        private record OriginalCapture(UUID id,Mob body,boolean boss){}
        /** Current references only; no pre-ARM body or readiness is retained. */
        List<OriginalCapture> captureCandidates(ServerLevel level,DungeonInstanceSavedData.Instance candidate,UUID candidateId){
            var result=new ArrayList<OriginalCapture>();var seen=new HashSet<>(originals.keySet());int bosses=roster.size();
            for(var encounter:candidate.encounters()){
                if(!encounter.activated()||encounter.completed())continue;
                for(var id:encounter.trackedMobs()){
                    if(seen.contains(id))continue;var entity=level.getEntity(id);
                    if(!(entity instanceof Mob mob)||!mob.isAlive()||mob.isRemoved()||mob.isNoAi()||mob.noPhysics||mob.isInvulnerable()
                            ||mob instanceof OwnableEntity||!inside(candidate,mob)||!NativeHunterAccess.isValidTarget(owner,mob))continue;
                    var tag=mob.getPersistentData();String marker=tag.getString(DungeonMobLevelAdapter.MARKER_TAG);
                    if(!tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)||!candidateId.toString().equals(tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG))
                            ||!encounter.key().equals(tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG))
                            ||encounter.markers().stream().noneMatch(m->m.id().equals(marker))||seen.size()>=128)continue;
                    boolean boss=kind==Kind.DISCOVERY&&encounter.boss()&&DungeonMobLevelAdapter.MobRole.BOSS.id().equals(tag.getString(DungeonMobLevelAdapter.ROLE_TAG));
                    seen.add(id);result.add(new OriginalCapture(id,mob,boss));
                    if(boss&&++bosses>8)return result;
                }
            }
            return result;
        }
        void captureBodies(){
            if(!encounterCurrent())return;
            for(var original:captureCandidates(world,instance,instanceId)){
                originals.put(original.id(),original.body());
                if(original.boss()){
                    if(roster.size()>=8){returning("Original expedition boss roster exceeds the supported bound.");return;}roster.add(original.body());
                }
            }
        }
        void observe(AuthorityOutcome source){
            if(!combatCurrent()||!source.current()||source.actor()!=owner)return;
            var target=source.target();boolean repair=source.mechanic()==MonarchAuthorityRules.Mechanic.REPAIR&&target==owner;
            if(!repair&&(originals.get(target.getUUID())!=target||world.getEntity(target.getUUID())!=target||!source.hostile()))return;
            var receipt=NativeCastCommits.paidReceipt(owner,source.lease()).orElse(null);var definition=MonarchEndgameQualification.identity(owner).orElse(null);
            if(receipt==null||receipt.borrowed()||receipt.paymentKind()!=NativeCastCommits.PaymentKind.PLAYER_MANA||receipt.paidAmount()<1
                    ||receipt.level()!=world||!receipt.actorId().equals(owner.getUUID())||!receipt.castSession().equals(actorSession)
                    ||definition==null||!receipt.ability().family().equals(definition.familyId()))return;
            long now=server.overworld().getGameTime();var paid=new Paid(source.event(),target.getUUID(),receipt.eventId(),source.lease().abilityId(),source.mechanic(),source.magnitude(),receipt.paidAmount(),now,false);
            if(MonarchAuthorityRules.accepts(monarch,kind,useful,paid,checkpoint.armedAt()))useful.add(paid);
            if(source.damaging()){
                var candidate=new Damage(source,paid,server.getTickCount());damage.put(target.getUUID(),candidate);
                var death=deaths.get(target.getUUID());
                if(!target.isAlive()&&death!=null&&death.tick()==candidate.tick()&&!death.nativeEvent().isCanceled()
                        &&death.nativeEvent().getSource().getEntity()==owner)fatal(candidate,death);
            }
        }
        void fatal(Damage hit,Death death){
            if(!roster.contains(death.body())||hit.source().target()!=death.body()||death.nativeEvent().isCanceled()
                    ||!hit.source().originalLethal()||hit.source().damageSource()==null||hit.source().damageSource()!=death.nativeEvent().getSource()
                    ||death.nativeEvent().getSource().getEntity()!=owner||death.tick()!=hit.tick()||death.at()!=hit.paid().at())return;
            var p=hit.paid();var fatal=new Paid(p.event(),p.target(),p.cast(),p.ability(),p.mechanic(),p.magnitude(),p.mana(),p.at(),true);
            fatals.put(death.body().getUUID(),fatal);
            for(int i=0;i<useful.size();i++)if(useful.get(i).event().equals(fatal.event()))useful.set(i,fatal);
        }
        void death(LivingDeathEvent event){
            if(!combatCurrent()||event.isCanceled()||!(event.getEntity() instanceof Mob body)||originals.get(body.getUUID())!=body)return;
            var death=new Death(body,event,UUID.randomUUID(),server.overworld().getGameTime(),server.getTickCount());deaths.put(body.getUUID(),death);
            var hit=damage.get(body.getUUID());
            // Only the original complete hurt sequence may own this death.
            // Same-tick or same-owner damage alone is never a paid fatal proof.
            if(hit!=null&&hit.source().damageSource()!=null&&hit.source().damageSource()==event.getSource())fatal(hit,death);
        }
        void confirmDeaths(){
            long now=server.overworld().getGameTime();
            for(var body:roster){var d=deaths.get(body.getUUID());var p=fatals.get(body.getUUID());
                if(d!=null&&p!=null&&!defeats.containsKey(body.getUUID())&&now>d.at()&&!d.nativeEvent().isCanceled()
                        &&!body.isAlive()&&body.deathTime>0&&world.getEntity(body.getUUID())==body)
                    defeats.put(body.getUUID(),new Defeat(body.getUUID(),d.event(),p.event(),d.at(),now));
            }
        }
        boolean waitingForOriginalDeathTick(long now){
            if(roster.isEmpty()||!completeGoals())return false;
            boolean waiting=false;
            for(var body:roster){
                var id=body.getUUID();if(defeats.containsKey(id))continue;
                var death=deaths.get(id);var hit=damage.get(id);var fatal=fatals.get(id);
                if(death==null||hit==null||fatal==null||originals.get(id)!=body
                        ||hit.source().actor()!=owner||death.nativeEvent().getSource().getEntity()!=owner)return false;
                var facts=new MonarchAuthorityRules.DeathTick(id,body,world.getEntity(id),death.body(),hit.source().target(),
                        hit.source().damageSource(),death.nativeEvent().getSource(),hit.paid(),fatal,
                        death.at(),death.tick(),hit.tick(),hit.source().originalLethal(),death.nativeEvent().isCanceled(),body.isAlive(),body.isRemoved());
                if(!MonarchAuthorityRules.waitingForDeathTick(facts,now,server.getTickCount(),checkpoint.armedAt()))return false;
                waiting=true;
            }
            return waiting;
        }
        /** Refusal-only observations of already retained facts. No receipt,
         * lease, target, planner or chunk-loading query is performed here. */
        void traceDefeatRefusal(long now){
            try{
                var row=new LinkedHashMap<String,Object>();row.put("schema",1);
                row.put("scope","read_only_after_original_cleared_encounter_refusal");
                row.put("actor",owner.getStringUUID());row.put("attempt",attempt.toString());row.put("monarch",monarch);
                row.put("world_tick",now);row.put("native_tick",server.getTickCount());row.put("armed_at",checkpoint.armedAt());
                row.put("goals",useful.size());row.put("required_goals",MonarchAuthorityRules.goals(monarch,kind).size());
                var bodies=new ArrayList<Map<String,Object>>();
                for(var body:roster){
                    if(bodies.size()>=8)break;
                    var id=body.getUUID();var death=deaths.get(id);var hit=damage.get(id);var fatal=fatals.get(id);
                    var detail=new LinkedHashMap<String,Object>();detail.put("body",id.toString());
                    detail.put("original_body",originals.get(id)==body);detail.put("tracked_body",world.getEntity(id)==body);
                    detail.put("alive",body.isAlive());detail.put("removed",body.isRemoved());detail.put("death_time",body.deathTime);
                    detail.put("death_present",death!=null);detail.put("damage_present",hit!=null);detail.put("fatal_present",fatal!=null);
                    detail.put("defeat_present",defeats.containsKey(id));
                    if(death!=null){detail.put("death_body_matches",death.body()==body);detail.put("death_at",death.at());
                        detail.put("death_tick",death.tick());detail.put("death_canceled",death.nativeEvent().isCanceled());
                        detail.put("death_owner_matches",death.nativeEvent().getSource().getEntity()==owner);}
                    if(hit!=null){detail.put("damage_body_matches",hit.source().target()==body);detail.put("damage_owner_matches",hit.source().actor()==owner);
                        detail.put("damage_tick",hit.tick());detail.put("paid_at",hit.paid().at());detail.put("paid_cast",hit.paid().cast().toString());
                        detail.put("paid_root",hit.paid().ability());detail.put("original_lethal",hit.source().originalLethal());
                        detail.put("same_death_source",death!=null&&hit.source().damageSource()!=null&&hit.source().damageSource()==death.nativeEvent().getSource());
                        detail.put("same_fatal_outcome",MonarchAuthorityRules.sameFatalOutcome(hit.paid(),fatal));}
                    if(fatal!=null){detail.put("fatal_at",fatal.at());detail.put("fatal_cast",fatal.cast().toString());}
                    bodies.add(detail);
                }
                row.put("originals",bodies);row.put("roster_truncated",roster.size()>bodies.size());
                LOG.log(System.Logger.Level.WARNING,"HG_MONARCH_AUTHORITY_DEFEAT_REFUSAL "+new com.google.gson.Gson().toJson(row));
            }catch(RuntimeException diagnostic){
                LOG.log(System.Logger.Level.WARNING,"HG_MONARCH_AUTHORITY_DEFEAT_REFUSAL_UNAVAILABLE "+diagnostic.getClass().getSimpleName());
            }
        }
        boolean victory(){
            if(!combatCurrent()||roster.isEmpty()||defeats.size()!=roster.size()||fatals.size()!=roster.size()||!instance.completed())return false;
            if(kind!=Kind.DISCOVERY&&(arena==null||!arena.completedOriginal()||roster.size()!=MonarchAuthorityRules.opponents(kind)))return false;
            return completeGoals();
        }
        boolean completeGoals(){
            try{MonarchAuthorityJourney.validateGoals(monarch,kind,useful,checkpoint.armedAt(),server.overworld().getGameTime());return true;}
            catch(IllegalArgumentException incomplete){return false;}
        }
        void traceBuildTimeout(){
            if(buildTimeoutObserved)return;buildTimeoutObserved=true;
            try{
                var row=new LinkedHashMap<String,Object>();row.put("scope","diagnostic_only_original_build_timeout");
                row.put("owner",owner.getStringUUID());row.put("monarch",monarch);row.put("kind",kind.name());row.put("attempt",attempt.toString());
                row.put("started_tick",started);row.put("native_tick",server.getTickCount());row.put("elapsed_ticks",server.getTickCount()-started);
                row.put("elapsed_monotonic_nanos",System.nanoTime()-buildStartedNanos);
                row.put("last_home_check_tick",buildHomeObservationTick);row.put("home_ready",buildHomeReady==null?"not_evaluated":buildHomeReady);
                row.put("home_custody_present",homeCustody!=null);
                if(homeCustody!=null){row.put("home_reason",homeCustody.reason());row.put("held_home_chunks",homeCustody.heldChunks());}
                row.put("arena_present",arena!=null);if(arena!=null)row.put("arena",arena.preparationObservation());
                LOG.log(System.Logger.Level.WARNING,"HG_MONARCH_AUTHORITY_BUILD_TIMEOUT "+new com.google.gson.Gson().toJson(row));
            }catch(RuntimeException diagnostic){
                LOG.log(System.Logger.Level.WARNING,"HG_MONARCH_AUTHORITY_BUILD_TIMEOUT_UNAVAILABLE "+diagnostic.getClass().getSimpleName());
            }
        }
        void tick(){
            if(!live())return;
            if(!physical(owner)||!PowerPolicyServer.authorityHealthy(server)){close();return;}
            if(checkpoint==null||PowerPolicyServer.authorityLedger(server).monarchJourneys().get(attempt)!=checkpoint){close();return;}
            if(step!=Step.RETURN&&kind!=Kind.ATTUNEMENT&&!eligible()){returning("Original native claim or earned eligibility changed.");return;}
            switch(step){
                case RESERVE->returning("Original admission was interrupted before encounter custody settled.");
                case WAIT_GATE->{
                    if(captureGate()){step=Step.CUSTODY;captureBodies();if(!publish(Change.ARM)){returning("Original S-rank encounter admission did not settle.");return;}
                        step=Step.COMBAT;started=server.getTickCount();reason="Complete the listed personal lesson and your own paid original boss defeat, then clear the whole native instance.";tell(owner,reason);}
                    else if(server.overworld().getGameTime()-checkpoint.admittedAt()>72_000)returning("Original expedition admission expired before an eligible S-rank Gate was entered.");
                }
                case BUILD->{
                    if(server.getTickCount()-started>1200){traceBuildTimeout();returning("Native chamber construction did not settle.");return;}
                    if(owner.serverLevel()!=server.overworld()||!owner.position().equals(home)){returning("Original admission position changed.");return;}
                    boolean nativeHomeReady=homeCustody.ready();buildHomeReady=nativeHomeReady;buildHomeObservationTick=server.getTickCount();
                    if(!nativeHomeReady){reason=homeCustody.reason();return;}if(arena==null||!arena.prepare(kind))return;
                    PowerCombat.clear(owner);owner.stopRiding();owner.teleportTo(arena.level,MonarchAuthorityArena.ENTRY.x,MonarchAuthorityArena.ENTRY.y,MonarchAuthorityArena.ENTRY.z,0,0);
                    if(!arena.inside(owner)){returning("Native chamber travel did not complete.");return;}
                    owner.setDeltaMovement(Vec3.ZERO);owner.fallDistance=0;step=Step.CUSTODY;started=server.getTickCount();
                }
                case CUSTODY->{
                    if(server.getTickCount()-started>200){returning("Original chamber custody did not settle.");return;}
                    if(arena==null||!arena.current()||!arena.inside(owner)||arena.level.players().size()!=1){returning("Solo chamber custody changed.");return;}
                    if(server.getTickCount()==started)return;
                    if(!MonarchAuthorityNativeCheckpoint.player(owner))return;
                    var bodies=arena.spawn(kind);if(bodies.size()!=MonarchAuthorityRules.opponents(kind)){returning("Original native opponents could not be admitted.");return;}
                    world=arena.level;saved=DungeonInstanceSavedData.get(world);instance=saved.getInstance(attempt).orElse(null);instanceId=attempt;
                    dimension=world.dimension().location().toString();actorSession=PowerCombat.castSession(owner);roster.addAll(bodies);bodies.forEach(b->originals.put(b.getUUID(),b));
                    // A successful original add does not promise that the
                    // level UUID lookup has joined the same body this tick.
                    // Retain that one roster inside the existing custody
                    // deadline; neither initialize nor insert it a second time.
                    step=Step.JOIN;
                }
                case JOIN->{
                    if(server.getTickCount()-started>200){returning("Original native opponent tracking did not settle.");return;}
                    if(arena==null||!arena.current()||!encounterCurrent()||!PowerCombat.isCurrentSession(owner,actorSession)){
                        returning("Original chamber or paid actor custody changed before combat.");return;}
                    if(!joinedOriginals())return;
                    if(!publish(Change.ARM)){returning("Original native opponent roster did not settle.");return;}
                    step=Step.COMBAT;started=server.getTickCount();reason="Use each authored personal mechanic and defeat every original guardian with your own paid source. No resources were reset.";tell(owner,reason);
                }
                case ATTUNE->{
                    if(!eligible()){reason="Original identity must be restored before the reserved physical consumption can settle.";return;}
                    if(!AuthorityFragmentCustody.finishPreparedConsumption(owner,transaction)){reason="Waiting for the original native Fragment consumption receipt.";return;}
                    if(!publish(Change.DEFEAT)){reason="Waiting for the committed original consumption checkpoint.";return;}
                    step=Step.RETURN;
                }
                case COMBAT->{
                    if(!combatCurrent()){traceCombatCustodyRefusal();returning("Original encounter, participant or paid session custody changed.");return;}
                    captureBodies();if(step!=Step.COMBAT)return;confirmDeaths();
                    if(victory()){if(publish(Change.DEFEAT)){step=Step.RETURN;reason="Original victory confirmed. Safe physical return and native saves must settle before the award.";tell(owner,reason);}return;}
                    long now=server.overworld().getGameTime();
                    if(now-checkpoint.armedAt()>MonarchAuthorityRules.MAX_TICKS){returning("Original encounter time expired.");return;}
                    var goals=MonarchAuthorityRules.goals(monarch,kind);long previous=useful.isEmpty()?checkpoint.armedAt():useful.getLast().at();
                    if(useful.size()<goals.size()&&now-previous>goals.get(useful.size()).maximumGap()){returning("The authored mechanic sequence expired. Retry with the original techniques ready.");return;}
                    if(instance.completed()&&roster.stream().allMatch(b->!b.isAlive())){
                        // Native completion can occur inside the original hurt
                        // after entity ticks. Only its already paired paid fatal
                        // may wait for the unchanged later-tick death check.
                        if(waitingForOriginalDeathTick(now))return;
                        traceDefeatRefusal(now);
                        returning("Native encounter cleared without every required personal mechanic and paid original defeat.");
                    }
                }
                case RETURN->settleReturn();
            }
        }
        void returning(String why){
            if(closed)return;reason=why;step=Step.RETURN;
            if(checkpoint!=null&&(checkpoint.state()==State.RESERVED||checkpoint.state()==State.ARMED)&&kind!=Kind.ATTUNEMENT)publish(Change.FAIL);
            tell(owner,why);
        }
        void settleReturn(){
            if(checkpoint.state()==State.RESERVED||checkpoint.state()==State.ARMED){
                if(kind==Kind.ATTUNEMENT){step=Step.ATTUNE;return;}if(!publish(Change.FAIL))return;
            }
            if(owner.serverLevel()!=server.overworld()){
                if(kind==Kind.DISCOVERY){reason="Use the original native Gate to return; native dungeon exit custody remains active.";return;}
                if(!owner.serverLevel().dimension().equals(MonarchAuthorityArena.DIMENSION)){reason="Original chamber return waits for its own current realm.";return;}
                if(homeCustody==null||!homeCustody.ready()){reason=homeCustody==null?"Original home custody is unavailable.":homeCustody.reason();return;}
                var destination=safeHome();if(destination==null){reason="Original home and its bounded existing fallback positions are obstructed.";return;}
                PowerCombat.clear(owner);owner.stopRiding();owner.teleportTo(server.overworld(),destination.x,destination.y,destination.z,yaw,pitch);
                owner.setDeltaMovement(Vec3.ZERO);owner.fallDistance=0;return;
            }
            if(!MonarchAuthorityArena.safe(server.overworld(),owner,owner.position())){reason="Stand on safe supported Overworld ground to settle the original return.";return;}
            MonarchAuthorityArena.cleanupRecovered(owner,checkpoint);
            returnProof=MonarchAuthorityNativeCheckpoint.returned(owner,checkpoint).orElse(null);if(returnProof==null)return;
            if(!publish(Change.RETURN))return;
            if(arena!=null)arena.retainAfterReturn(kind,checkpoint.returnedVictory());
            if(kind==Kind.DISCOVERY&&checkpoint.returnedVictory())deliverFragment(owner,checkpoint);
            tell(owner,checkpoint.returnedVictory()?"Original "+kind.name().toLowerCase(Locale.ROOT)+" and physical return recorded.":"Original failed journey safely returned; no new stage was awarded.");close();
            MonarchAuthorityRewards.reconcile(owner);
            tell(owner,MonarchTrialPreparation.describe(owner));
        }
        Vec3 safeHome(){
            if(MonarchAuthorityArena.safe(server.overworld(),owner,home))return home;
            for(int distance=1;distance<=2;distance++)for(int x=-distance;x<=distance;x++)for(int z=-distance;z<=distance;z++)for(int y=0;y<=2;y++){
                if(Math.max(Math.abs(x),Math.abs(z))!=distance)continue;var at=new Vec3(Math.floor(home.x)+.5+x,Math.floor(home.y)+y,Math.floor(home.z)+.5+z);
                if(MonarchAuthorityArena.safe(server.overworld(),owner,at))return at;
            }return null;
        }
        void close(){if(closed)return;closed=true;ACTIVE.remove(owner,this);
            if(arena!=null)arena.close();if(homeCustody!=null)homeCustody.close();originals.clear();damage.clear();deaths.clear();}
    }
    private static boolean inside(DungeonInstanceSavedData.Instance instance,LivingEntity body){return body.level() instanceof ServerLevel level
            &&level.getChunkSource().getChunkNow(body.blockPosition().getX()>>4,body.blockPosition().getZ()>>4)!=null
            &&instance.rooms().stream().anyMatch(r->r.bounds().contains(body.blockPosition()));}
    private static void deliverFragment(ServerPlayer p,MonarchAuthorityJourney original){
        if(!original.returnedVictory()||original.kind()!=Kind.DISCOVERY||!original.owner().equals(p.getUUID())||!MonarchAuthorityNativeCheckpoint.ownsCertificate(p,original))return;
        var ledger=PowerPolicyServer.authorityLedger(p.server);if(ledger.monarchJourneys().get(original.attempt())!=original)return;
        var tx=ledger.transactions().get(original.transaction());var f=ledger.fragments().get(original.fragment());
        if(tx==null||f==null||tx.state()!=AuthorityLedger.TxStatus.PREPARED||tx.kind()!=AuthorityLedger.TxKind.ISSUE)return;
        if(AuthorityFragmentCustody.commitObserved(p.server,tx.id()))return;
        if(AuthorityFragmentCustody.physicalCopies(p.server,f.id(),null,tx.destination())!=0)return;
        var mark=new AuthorityFragmentItem.Mark(f.id(),f.provenance().event(),f.monarch(),1,tx.id(),original.issueReceipt());
        var receipt=new AuthorityFragmentReceipt(tx.id(),f.id(),original.issueReceipt(),1,AuthorityFragmentReceipt.Role.ISSUED);
        if(AuthorityFragmentCustody.receivePlayerOriginal(p,AuthorityFragmentItem.marked(mark),receipt))AuthorityFragmentCustody.commitObserved(p.server,tx.id());
        else tell(p,"Your matching original Fragment is reserved. Keep an empty inventory slot; delivery will retry without a duplicate reward.");
    }
    private static void recover(ServerPlayer p){
        if(!physical(p)||ACTIVE.containsKey(p)||ACTIVE.size()>=64||!PowerPolicyServer.authorityHealthy(p.server))return;
        var original=PowerPolicyServer.authorityLedger(p.server).pendingMonarchJourney(p.getUUID()).orElse(null);if(original==null)return;
        var s=new Session(p,original.monarch(),original.claim(),original.kind(),original);s.homeCustody=MonarchAuthorityHomeCustody.recover(p,original).orElse(null);
        if(s.homeCustody==null)return;ACTIVE.put(p,s);s.step=original.kind()==Kind.ATTUNEMENT&&original.state()==State.RESERVED?Step.ATTUNE:Step.RETURN;
        s.reason="Recovering the exact original saved journey; interrupted live combat cannot be resumed as a victory.";
    }
    private static void tell(ServerPlayer p,String message){p.sendSystemMessage(Component.literal(message));}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        for(var s:List.copyOf(ACTIVE.values()))if(s.server==event.getServer())try{s.tick();}catch(RuntimeException failure){
            LOG.log(System.Logger.Level.WARNING,"Original Monarch journey interrupted; persistent custody retained",failure);s.close();}
        if(event.getServer().getTickCount()%100!=0)return;
        for(var p:event.getServer().getPlayerList().getPlayers()){
            recover(p);if(!PowerPolicyServer.authorityHealthy(p.server))continue;
            for(var h:PowerPolicyServer.authorityLedger(p.server).monarchJourneys(p.getUUID()))if(h.kind()==Kind.DISCOVERY&&h.returnedVictory())deliverFragment(p,h);
            MonarchAuthorityRewards.reconcile(p);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void died(LivingDeathEvent event){
        if(event.isCanceled())return;
        if(event.getEntity() instanceof ServerPlayer p){var s=ACTIVE.get(p);if(s!=null)s.close();return;}
        for(var s:List.copyOf(ACTIVE.values()))if(event.getEntity().level()==s.world)s.death(event);
    }
    @SubscribeEvent public static void drops(LivingDropsEvent event){if(MonarchAuthorityArena.owns(event.getEntity())&&!(event.getEntity() instanceof ServerPlayer))event.setCanceled(true);}
    @SubscribeEvent public static void xp(LivingExperienceDropEvent event){if(MonarchAuthorityArena.owns(event.getEntity()))event.setDroppedExperience(0);}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){if(event.getEntity() instanceof ServerPlayer p){var s=ACTIVE.get(p);if(s!=null)s.close();MonarchAuthorityRewards.forget(p);}}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){for(var s:List.copyOf(ACTIVE.values()))if(s.server==event.getServer())s.close();}
}
