package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentHallTestAccess;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentSessionTestAccess;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentStoreTestAccess;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.AuthorityFragmentCustody;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.FamilyTestFixture;
import com.huntersandgates.test.equipment.AuthorityFragmentFixture;
import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Earlier mastery/trials and rare discovery are explicit synthetic prerequisites.
 * The native job claim, physical attunement, Partial trial and (in the full journey)
 * all four continuous Authority rooms are performed through production actions.
 * Fixture placement controls opponents; this is reachability, not a balance playtest. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class JudgmentAuthorityGameTests {
    // The pinned fixture's empowered boss has 2,160 HP; phase three retains
    // 756. The native diagnostic reached that phase at journey tick ~9,799.
    // Its sweep/reversal and eruption pair takes 232 ticks, including two
    // forty-tick recoveries. Seven full pairs allow 42 ordinary melee windows
    // (three per recovery), covering the remaining health at the observed
    // approximately twenty damage per hit. This bound leaves another pair and
    // transition margin; all encounter clocks, health and objectives stay native.
    private static final int COMPLETE_JOURNEY_TICKS=12000;
    private JudgmentAuthorityGameTests() {}
    @GameTest(template="formation_arena",batch="judgment_authority_partial",setupTicks=4,timeoutTicks=2200)
    public static void exactFragmentAttunementAndActualConcordanceEarnOnlyPartialAuthority(GameTestHelper h){
        new Journey(h,false,(player,close)->{close.run();h.succeed();}).start();
    }
    @GameTest(template="formation_arena",batch="judgment_authority_complete",setupTicks=4,timeoutTicks=COMPLETE_JOURNEY_TICKS)
    public static void originalConsumedFragmentAndAllContinuousNativeRoomsEarnCompleteAuthority(GameTestHelper h){
        earnThen(h,(player,close)->{close.run();h.succeed();});
    }
    /** Tests of later effects may share the actual completed journey; callback receives no synthetic Authority grant. */
    public static void earnThen(GameTestHelper h,BiConsumer<ServerPlayer,Runnable> earned){new Journey(h,true,earned).start();}

    private static final class Journey implements AutoCloseable {
        final GameTestHelper h;final boolean complete;final BiConsumer<ServerPlayer,Runnable> earned;
        final FamilyTestFixture fixture;final ServerPlayer owner;final Set<UUID> paired=new HashSet<>();
        final Set<Integer> bossPhases=new HashSet<>();
        final Map<Integer,Long> bossPhaseAt=new LinkedHashMap<>();
        boolean closed,handedOff,colossusCommanded,sawSecondBeam,fullEntered,partialIntentVerified;
        net.minecraft.world.entity.monster.Husk partialMarkTarget;long partialMarkAt;
        int pairs,castCount,bossMeleeAttempts,bossDamagingMelee;double bossMeleeDamage;long lastCast=-1000,lastAttack=-1000,roomStarted;
        JudgmentTrialRules.Chamber room;UUID fragment,attunement,partial,fullAttempt,preparationTarget;String lastStatus="before admission",lastCommand="",commandFeedback="";
        Journey(GameTestHelper h,boolean complete,BiConsumer<ServerPlayer,Runnable> earned){
            this.h=h;this.complete=complete;this.earned=earned;fixture=FamilyTestFixture.opposing(h);owner=fixture.player;
        }
        void start(){guard(()->{
            h.testInfo.addListener(new GameTestListener(){
                @Override public void testStructureLoaded(GameTestInfo test){}
                @Override public void testPassed(GameTestInfo test,GameTestRunner runner){close();}
                @Override public void testFailed(GameTestInfo test,GameTestRunner runner){close();}
                @Override public void testAddedForRerun(GameTestInfo a,GameTestInfo b,GameTestRunner runner){close();}
            });
            fixture.observeNativePresences();PowerProfiles.assignForTest(owner,PowerFamily.SANS);PowerProfiles.ensureAwakening(owner);
            var state=fixture.state();state.Player=true;state.Level=state.prevLevel=100;state.Strength=100;state.Intelligence=200;
            state.jobtimer=JobChangeQuestManager.STATE_SELECTION;state.jobadvpoint=JobChangeQuestManager.requiredPoints(owner);
            SansQualificationFixture.newTranscendent(owner);
            owner.setData(JudgmentStoreTestAccess.state().get(),new JudgmentTrialProgress(owner.getUUID(),3,null,null,0).encode());
            var ground=h.absolutePos(new BlockPos(8,1,8));owner.serverLevel().setBlockAndUpdate(ground,Blocks.STONE.defaultBlockState());
            owner.connection.teleport(ground.getX()+.5,ground.getY()+1,ground.getZ()+.5,0,0);
            fixture.acknowledgeNativeTeleports();owner.setNoGravity(false);owner.setOnGround(true);
            for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))
                owner.setItemSlot(slot,new ItemStack(switch(slot){case HEAD->Items.DIAMOND_HELMET;case CHEST->Items.DIAMOND_CHESTPLATE;case LEGS->Items.DIAMOND_LEGGINGS;default->Items.DIAMOND_BOOTS;}));
            h.runAfterDelay(65,()->guard(this::admit));
            h.onEachTick(()->{if(!closed)guard(()->{fixture.acknowledgeNativeKeepAlives();fixture.acknowledgeNativeTeleports();if(!handedOff&&room!=null)tick();});});
            h.runAfterDelay(complete?COMPLETE_JOURNEY_TICKS-100:2100,()->{if(!closed&&!handedOff)guard(()->{throw new AssertionError("Bounded native Authority journey incomplete: "+lastStatus);});});
        });}
        void admit(){
            lastStatus="actual native Soul Warden selection";
            JobChangeQuestManager.selectVessel(owner,Vessel.Kind.MONARCH.legacyType(),JudgmentNativeAccess.SOUL_WARDEN.toString());
            h.assertTrue(JudgmentNativeAccess.view(owner).filter(v->v.soulWarden()&&v.nativeFinished()&&v.system()).isPresent(),
                    "The real native selection owns the Soul Warden job and claim; prior trial certificates are explicit setup");
            PowerProfiles.ensureAwakening(owner);
            for(String id:List.of("bone_barrage","sans_bone_lance","sans_bone_spikes","shortcut","sans_soul_impact",
                    "sans_soul_crush","sans_soul_immobilization","sans_blaster_formation","sans_gaster_colossus"))
                NativeHunterAccess.learn(owner,PowerCatalog.get().abilities().get(id).name());
            fixture.state().Mana=HunterMana.maximum(owner);fixture.state().MP=fixture.state().Mana;
            owner.setHealth(owner.getMaxHealth());
            lastStatus="original physical Judgment fragment issuance";
            var original=AuthorityFragmentFixture.issue(h,owner,"judgment");fragment=original.id();
            owner.setData(JudgmentStoreTestAccess.state().get(),new JudgmentTrialProgress(owner.getUUID(),7,null,null,0).encode());
            h.assertTrue(!SansQualification.trueAuthority(owner),"An old Authority certificate without the physical world chain remains inert");
            owner.setData(JudgmentStoreTestAccess.state().get(),new JudgmentTrialProgress(owner.getUUID(),3,null,null,0).encode());
            lastStatus="actual fragment attunement and rejection checks";
            fixture.state().Player=false;command("hunterjudgment attune");
            h.assertTrue(progress()==null&&AuthorityFragmentCustody.ownedFragment(owner,"judgment").isPresent(),
                    "Missing authentic native System qualification does not consume the original fragment");
            fixture.state().Player=true;
            owner.getInventory().setItem(35,owner.getMainHandItem().copy());command("hunterjudgment attune");
            h.assertTrue(progress()==null&&PowerPolicyServer.authorityLedger(owner.server).fragment(fragment).orElseThrow().available(),
                    "An extra physical copy prevents attunement before native inventory mutation");
            owner.getInventory().setItem(35,ItemStack.EMPTY);command("hunterjudgment attune");
            var progress=progress();h.assertTrue(progress!=null&&progress.stage()==AuthorityLedger.Stage.ATTUNED,"Actual command consumed exactly one original into ATTUNED");
            attunement=progress.attunement();var ledger=PowerPolicyServer.authorityLedger(owner.server);var attempt=ledger.attempts().get(attunement);
            var tx=ledger.transactions().get(attempt.consumedBy());
            h.assertTrue(tx.state()==AuthorityLedger.TxStatus.COMMITTED&&tx.nativeReceipt()!=null&&tx.attempt().equals(attunement)
                    &&tx.fragment().equals(fragment)&&owner.getMainHandItem().isEmpty()&&!JudgmentAuthorityProgress.partialQualified(owner)
                    &&!SansQualification.trueAuthority(owner),"One real physical debit and native receipt grants only attunement");
            long revision=ledger.revision();command("hunterjudgment attune");
            h.assertTrue(PowerPolicyServer.authorityLedger(owner.server).revision()==revision&&progress().attunement().equals(attunement),
                    "Successful attunement replay neither consumes another fragment nor appends another stage");
            owner.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_SWORD));
            var combat=EpicFightCapabilities.getServerPlayerPatch(owner);combat.toEpicFightMode(false);
            combat.getSkill(SkillSlots.GUARD).setSkill(EpicFightSkills.GUARD.get());combat.setStamina(combat.getMaxStamina());
            lastStatus="first actual Partial encounter admission";
            command("hunterjudgment enter partial");var interrupted=active(AuthorityLedger.Stage.PARTIAL).id();
            command("hunterjudgment leave");fixture.acknowledgeNativeTeleports();
            h.assertTrue(PowerPolicyServer.authorityLedger(owner.server).attempts().get(interrupted).status()==AuthorityLedger.AttemptStatus.ABANDONED
                    &&progress().stage()==AuthorityLedger.Stage.ATTUNED,"Leaving the real Partial encounter abandons its own attempt without a grant");
            lastStatus="fresh Partial encounter after actual abandonment";
            command("hunterjudgment enter partial");partial=active(AuthorityLedger.Stage.PARTIAL).id();
            h.assertTrue(!partial.equals(interrupted),"A fresh continuous attempt cannot resume the previous room's unfinished evidence");
            prepareRoom();
        }
        AuthorityLedger.Progress progress(){return PowerPolicyServer.authorityLedger(owner.server).progress(PowerHolder.player(owner.getUUID()),"judgment").orElse(null);}
        AuthorityLedger.Attempt active(AuthorityLedger.Stage stage){return PowerPolicyServer.authorityLedger(owner.server).attempts().values().stream()
                .filter(a->a.holder().equals(PowerHolder.player(owner.getUUID()))&&a.monarch().equals("judgment")&&a.stage()==stage&&a.status()==AuthorityLedger.AttemptStatus.ACTIVE)
                .findFirst().orElseThrow(()->new AssertionError("No actual ACTIVE "+stage+" attempt after "+lastCommand+"; native command feedback="+commandFeedback
                        +"; hall="+JudgmentHallTestAccess.status(owner)+"; position="+owner.position()+"; dimension="+owner.level().dimension().location()
                        +"; standable="+com.huntersandgates.platform.PowerTargets.standable(owner,owner.position())
                        +"; native eligibility="+JudgmentAuthorityProgress.attunementBlocker(owner)));}
        JudgmentSessionTestAccess session(){return (JudgmentSessionTestAccess)JudgmentHallTestAccess.sessions().get(owner.server);}
        void prepareRoom(){
            var s=session();h.assertTrue(s!=null,"Actual Hall session must be admitted: "+JudgmentHallTestAccess.status(owner));
            room=s.chamber();roomStarted=owner.level().getGameTime();colossusCommanded=false;castCount=0;
            for(var mob:s.enemies().values()){mob.setNoAi(true);mob.setDeltaMovement(Vec3.ZERO);}
            var occupied=new HashSet<ChunkPos>();occupied.add(owner.chunkPosition());s.enemies().values().forEach(m->occupied.add(m.chunkPosition()));
            var required=new TreeSet<Long>();for(var chunk:occupied)for(int x=chunk.x-2;x<=chunk.x+2;x++)for(int z=chunk.z-2;z<=chunk.z+2;z++)required.add(ChunkPos.asLong(x,z));
            for(long key:required)owner.serverLevel().getChunk(ChunkPos.getX(key),ChunkPos.getZ(key),ChunkStatus.FULL,true);
            fixture.acknowledgeNativeTeleports();
        }
        void tick(){
            if(session()!=null)lastStatus=JudgmentHallTestAccess.status(owner)+"; room ticks="+(owner.level().getGameTime()-roomStarted)
                    +"; health="+owner.getHealth()+"/"+owner.getMaxHealth()+"; action="+NativeActionCastGate.reason(owner)
                    +"; prepared guardians="+session().preparations().size()+"; driver pairs="+pairs+"; aimed guardian="+preparationTarget+"; player="+owner.position()
                    +(session().chamber()==JudgmentTrialRules.Chamber.COLOSSUS?bossDiagnostic(session()):"");
            var progress=progress();
            if(progress.stage()==AuthorityLedger.Stage.PARTIAL&&!fullEntered){
                h.assertTrue(progress.partial().equals(partial)&&JudgmentAuthorityProgress.partialQualified(owner)&&!SansQualification.trueAuthority(owner)
                        &&!JudgmentTrialStore.read(owner).orElseThrow().certified(JudgmentTrialProgress.Trial.AUTHORITY),
                        "Actual distinct Concordance proof grants Partial without the original full Authority certificate");
                var proof=PowerPolicyServer.authorityLedger(owner.server).attempts().get(partial);
                h.assertTrue(proof.status()==AuthorityLedger.AttemptStatus.COMPLETED&&JudgmentAuthorityProof.qualifyingFacts(proof).size()==1
                        &&proof.endedAt()-proof.startedAt()>=600,"Paid soul/native melee, real guards and actual combat time produced the exact terminal fact");
                if(!partialIntentVerified){
                    if(partialMarkTarget==null){
                        partialMarkTarget=EntityType.HUSK.create(owner.serverLevel());h.assertTrue(partialMarkTarget!=null,"Native mark target exists");
                        partialMarkTarget.setPos(owner.position().add(0,0,4));partialMarkTarget.setNoAi(true);
                        h.assertTrue(owner.serverLevel().addFreshEntity(partialMarkTarget),"A real ordinary hostile is admitted after the earned Partial trial");
                        owner.lookAt(EntityAnchorArgument.Anchor.EYES,partialMarkTarget.getEyePosition());owner.setYHeadRot(owner.getYRot());
                        double mana=HunterMana.current(owner);float health=partialMarkTarget.getHealth();
                        h.assertTrue(SansSoulRefinements.condemn(owner)&&SansSoulRefinements.priority(owner)==partialMarkTarget
                                &&HunterMana.current(owner)==mana&&partialMarkTarget.getHealth()==health
                                &&AbilityCooldowns.isOnCooldown(owner,"huntersgates","sans_condemn"),
                                "Genuinely earned Partial Authority marks one observed hostile with the original native clock, without creating damage or spending a hidden resource");
                        partialMarkAt=owner.level().getGameTime();return;
                    }
                    if(owner.level().getGameTime()-partialMarkAt<20)return;
                    h.assertTrue(partialMarkTarget.getHealth()==partialMarkTarget.getMaxHealth()&&SansSoulRefinements.priority(owner)==partialMarkTarget,
                            "An actual marked interval creates no free offense without a separately funded source");
                    partialMarkTarget.setPos(owner.position().add(0,0,70));
                    h.assertTrue(SansSoulRefinements.priority(owner)==null,"Partial target intent ends beyond its own actual sixty-four-block observation range");
                    partialMarkTarget.discard();partialIntentVerified=true;
                }
                if(!complete){success();return;}
                fullEntered=true;command("hunterjudgment enter authority");fullAttempt=active(AuthorityLedger.Stage.COMPLETE).id();prepareRoom();return;
            }
            if(progress.stage()==AuthorityLedger.Stage.COMPLETE){
                h.assertTrue(fullEntered&&progress.complete().equals(fullAttempt)&&progress.partial().equals(partial)&&progress.attunement().equals(attunement)
                        &&progress.fragment().equals(fragment)&&JudgmentAuthorityProgress.completeQualified(owner)&&SansQualification.trueAuthority(owner),
                        "All four actual continuous rooms and the same original consumed fragment qualify Complete Authority");
                h.assertTrue(JudgmentTrialStore.read(owner).orElseThrow().certified(JudgmentTrialProgress.Trial.AUTHORITY)
                        &&!SansQualification.godQualified(owner)&&bossPhases.containsAll(Set.of(1,2,3))&&sawSecondBeam,
                        "Only the full native trial projects its certificate after the empowered three-phase boss; God stays locked");
                success();return;
            }
            var s=session();h.assertTrue(s!=null&&owner.isAlive()&&owner.level().dimension().equals(JudgmentHall.DIMENSION),
                    "Continuous native attempt stayed alive: hall="+JudgmentHallTestAccess.status(owner)+"; alive="+owner.isAlive()
                            +"; health="+owner.getHealth()+"; native death="+owner.getCombatTracker().getDeathMessage().getString()+"; last live room="+lastStatus);
            if(s.chamber()!=room){prepareRoom();s=session();}
            var observed=s;
            var mobs=s.enemies().values().stream().filter(m->m.isAlive()&&!observed.killed().contains(m.getUUID())).toList();
            for(var mob:mobs)if(!(mob instanceof JudgmentColossus)){mob.setNoAi(true);mob.setDeltaMovement(Vec3.ZERO);}
            if(!owner.serverLevel().isPositionEntityTicking(owner.blockPosition())||mobs.stream().anyMatch(m->m.tickCount==0))return;
            owner.doTick();owner.setOnGround(true);long now=owner.level().getGameTime();if(mobs.isEmpty())return;
            switch(room){
                case ATTUNEMENT->concordance(s,mobs,now);
                case RESTRAINT->restraint(s,mobs,now);
                case RESISTANCE->resistance(s,mobs,now);
                case COORDINATION->coordination(s,mobs,now);
                case COLOSSUS->finale(s,mobs,now);
                default->throw new AssertionError("Unexpected later trial room "+room);
            }
        }
        void concordance(JudgmentSessionTestAccess s,List<Mob> mobs,long now){
            if(s.duelistStrike()>=0){
                // The authored strike continues when fixture opponents have NoAI.
                // React to its real warning by moving out of the marked position;
                // do not freeze its timer, alter damage, or replenish the owner.
                EpicFightCapabilities.getServerPlayerPatch(owner).resetHolding();
                var safe=new Vec3(JudgmentArenaLayout.center(room.ordinal())+8.5,JudgmentArenaLayout.FEET,-8.5);
                var delta=safe.subtract(owner.position()).multiply(1,0,1);
                if(delta.lengthSqr()>.2)owner.move(MoverType.SELF,delta.normalize().scale(.45));
                return;
            }
            if(s.guards()<2){nativeGuard(mobs.getFirst(),now);return;}EpicFightCapabilities.getServerPlayerPatch(owner).resetHolding();
            if(pairs<3){
                var target=mobs.stream().filter(m->!paired.contains(m.getUUID())).findFirst().orElseThrow();
                preparationTarget=target.getUUID();String ability=pairs==1?"sans_soul_crush":"sans_soul_impact";
                boolean prepared=ability.equals(preparedBy(s,target));
                // Previously struck guardians must not remain on the next
                // target's native ray or inside the next close-range burst.
                int parked=0;for(var other:mobs)if(other!=target)
                    other.setPos(JudgmentArenaLayout.center(room.ordinal())-5.5+parked++*3,JudgmentArenaLayout.FEET,7.5);
                // Cast the ranged preparation from its normal range, then close
                // for the actual follow-up instead of waiting in melee reach.
                line(target,prepared?1.8:4);
                if(prepared){
                    if(now-lastAttack>=20&&ready()){
                        int before=count("Concordance: ",3);lastAttack=now;owner.attack(target);
                        if(count("Concordance: ",3)>before){paired.add(target.getUUID());pairs++;}
                    }
                }else if(now-lastCast>=20&&!AbilityCooldowns.isOnCooldown(owner,"huntersgates",ability)&&ready())cast(ability,target);
            }else if(count("real guards; ",30)>=30)attack(mobs,now);
            else retreat(mobs);
        }
        String preparedBy(JudgmentSessionTestAccess s,Mob target){
            var preparation=s.preparations().get(target.getUUID());if(preparation==null)return "";
            try{var method=preparation.getClass().getDeclaredMethod("ability");method.setAccessible(true);return (String)method.invoke(preparation);}
            catch(ReflectiveOperationException failure){throw new AssertionError("Read-only observation of the actual paid soul preparation failed",failure);}
        }
        void restraint(JudgmentSessionTestAccess s,List<Mob> mobs,long now){
            if(s.sanctuaryActive()){
                h.assertTrue(mobs.stream().allMatch(m->m.isInvulnerable()&&!NativeHunterAccess.isValidTarget(owner,m)),
                        "Actual sanctuary bodies reject native damage and addon target admission");retreat(mobs);return;
            }
            if(count("combat seconds; ",2)<2&&ready()&&now-lastCast>=40){
                String id=castCount%2==0?"sans_bone_lance":"sans_soul_impact";
                if(!AbilityCooldowns.isOnCooldown(owner,"huntersgates",id)){line(mobs.getFirst(),4);cast(id,mobs.getFirst());castCount++;}
            }else if(count("Restraint: ",60)>=60&&s.sanctuaries()>=2)attack(mobs,now);else retreat(mobs);
        }
        void resistance(JudgmentSessionTestAccess s,List<Mob> mobs,long now){
            var pending=mobs.stream().filter(m->!s.soulTargets().contains(m.getUUID())).findFirst().orElse(null);
            if(pending!=null){
                line(pending,4);if(ready()&&now-lastCast>=20&&!AbilityCooldowns.isOnCooldown(owner,"huntersgates","sans_soul_impact"))cast("sans_soul_impact",pending);
            }else if(count("non-displacement soul targets; ",3)<3){
                line(mobs.getFirst(),4);if(ready()&&now-lastCast>=30&&!AbilityCooldowns.isOnCooldown(owner,"huntersgates","sans_bone_lance"))cast("sans_bone_lance",mobs.getFirst());
            }else if(count("Resistance: ",60)>=60)attack(mobs,now);else retreat(mobs);
        }
        void coordination(JudgmentSessionTestAccess s,List<Mob> mobs,long now){
            if(s.guards()<2){nativeGuard(mobs.getFirst(),now);return;}EpicFightCapabilities.getServerPlayerPatch(owner).resetHolding();
            var anchors=owner.serverLevel().getEntitiesOfClass(ColossusLeaseAnchor.class,owner.getBoundingBox().inflate(40),a->a.ownedBy(owner));
            if(anchors.isEmpty()&&count("one paid Colossus ",20)<20){
                if(ready()&&now-lastCast>=20&&!AbilityCooldowns.isOnCooldown(owner,"huntersgates","sans_gaster_colossus"))cast("sans_gaster_colossus",mobs.getFirst());return;
            }
            var bodies=owner.serverLevel().getEntitiesOfClass(ColossusBody.class,owner.getBoundingBox().inflate(40),b->b.getPersistentData().getString("huntersgates_summoner").equals(owner.getUUID().toString()));
            if(!bodies.isEmpty()&&!bodies.getFirst().visualFrame().getString("phase").equals("assemble")){
                if(!colossusCommanded){command("huntercolossus repair false");command("huntercolossus beam disabled");command("huntercolossus guard");colossusCommanded=true;}
                var body=bodies.getFirst();var frame=body.visualFrame();var facing=new Vec3(frame.getDouble("look_x"),0,frame.getDouble("look_z")).normalize();
                if(facing.lengthSqr()<.1)facing=new Vec3(0,0,1);
                for(int i=0;i<mobs.size();i++)mobs.get(i).setPos(body.position().add(facing.scale(3.7)).add((i%2)*1.2,0,(i/2)*1.2));
            }
            if(count("combat seconds; ",6)<6||count("useful outcomes across ",3)<3){
                String id=List.of("sans_bone_lance","sans_soul_impact","sans_blaster_formation").get(castCount%3);
                if(ready()&&now-lastCast>=45&&!AbilityCooldowns.isOnCooldown(owner,"huntersgates",id)){cast(id,mobs.getFirst());castCount++;}
            }else if(count("one paid Colossus ",20)>=20){
                if(!bodies.isEmpty())command("huntercolossus dismiss");
                if(count("Coordination: ",60)>=60)attack(mobs,now);
            }
        }
        void finale(JudgmentSessionTestAccess s,List<Mob> mobs,long now){
            bossPhases.add(s.phase());bossPhaseAt.putIfAbsent(s.phase(),now-roomStarted);if(s.secondBeamAt()>=0)sawSecondBeam=true;
            if(s.attackAt()>=now||s.secondBeamAt()>=0||s.sweepStart()>=0||s.eruptionAt()>=0){
                var safe=new Vec3(JudgmentArenaLayout.center(room.ordinal())+8.5,JudgmentArenaLayout.FEET,-8.5);
                var delta=safe.subtract(owner.position()).multiply(1,0,1);
                if(delta.lengthSqr()>.2)owner.move(MoverType.SELF,delta.normalize().scale(.45));return;
            }
            attack(mobs,now);
        }
        String bossDiagnostic(JudgmentSessionTestAccess s){
            var boss=s.enemies().values().stream().filter(JudgmentColossus.class::isInstance).findFirst().orElse(null);
            boolean addsClear=s.enemies().values().stream().filter(m->m!=boss).allMatch(m->s.killed().contains(m.getUUID()));
            return "; phase starts="+bossPhaseAt+"; boss="+(boss==null?"missing":boss.getHealth()+"/"+boss.getMaxHealth())
                    +"; attackReady="+s.bossAttacked()+"; sweep/rings="+s.phaseThreeSweep()+"/"+s.phaseThreeRings()+"; addsClear="+addsClear
                    +"; attack/sweep/eruption="+s.attackAt()+"/"+s.sweepStart()+"/"+s.eruptionAt()
                    +"; native boss melee attempts/hits/damage="+bossMeleeAttempts+"/"+bossDamagingMelee+"/"+bossMeleeDamage;
        }
        void nativeGuard(Mob target,long now){
            line(target,1.8);var patch=EpicFightCapabilities.getServerPlayerPatch(owner);
            var guard=patch.getSkill(SkillSlots.GUARD);if(!patch.isHoldingAny())h.assertTrue(guard.requestHold(patch,new CompoundTag()),"Original learned native guard begins");
            if(now-lastAttack>=24){lastAttack=now;float hp=owner.getHealth(),stamina=patch.getStamina();owner.invulnerableTime=0;
                owner.hurt(owner.damageSources().mobAttack(target),4);
                h.assertTrue(owner.getHealth()==hp&&patch.getStamina()<stamina,"Actual native hostile damage is blocked with native stamina expenditure");}
        }
        void attack(List<Mob> mobs,long now){
            if(now-lastAttack<12||!ready())return;lastAttack=now;
            var target=mobs.stream().filter(m->!(m instanceof JudgmentColossus)).findFirst().orElse(mobs.getFirst());
            line(target,target instanceof JudgmentColossus?3.8:1.8);float before=target.getHealth();owner.attack(target);
            if(target instanceof JudgmentColossus){bossMeleeAttempts++;if(before>target.getHealth()){bossDamagingMelee++;bossMeleeDamage+=before-target.getHealth();}}
        }
        void retreat(List<Mob> mobs){
            var center=JudgmentArenaLayout.center(room.ordinal());owner.setPos(center+.5,JudgmentArenaLayout.FEET,-8.5);
            for(int i=0;i<mobs.size();i++)mobs.get(i).setPos(center-3.5+i*2,JudgmentArenaLayout.FEET,5.5);
        }
        void line(Mob target,double distance){
            var center=JudgmentArenaLayout.center(room.ordinal());owner.setPos(center+.5,JudgmentArenaLayout.FEET,-1.5);
            target.setPos(center+.5,JudgmentArenaLayout.FEET,-1.5+distance);owner.setYRot(0);owner.setXRot(0);owner.setYHeadRot(0);
            EpicFightCapabilities.getServerPlayerPatch(owner).setModelYRot(0,true);
        }
        boolean ready(){return NativeActionCastGate.reason(owner)==null;}
        void cast(String id,Mob target){
            if(target!=null){owner.lookAt(EntityAnchorArgument.Anchor.EYES,target.getEyePosition());owner.setYHeadRot(owner.getYRot());}
            double mana=HunterMana.current(owner);boolean handled=HunterAbilityRegistry.cast(owner,PowerCatalog.get().abilities().get(id).name());
            h.assertTrue(handled&&HunterMana.current(owner)<mana,"Actual original native cost for "+id+" in "+lastStatus+"; mana="+mana+"->"+HunterMana.current(owner));lastCast=owner.level().getGameTime();
        }
        int count(String prefix,int denominator){
            var match=java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(prefix)+"(\\d+)/"+denominator).matcher(JudgmentHallTestAccess.status(owner));
            return match.find()?Integer.parseInt(match.group(1)):0;
        }
        void command(String text){try{
            lastCommand=text;commandFeedback="";
            var observed=new net.minecraft.commands.CommandSource(){
                @Override public void sendSystemMessage(net.minecraft.network.chat.Component message){commandFeedback=message.getString();owner.sendSystemMessage(message);}
                @Override public boolean acceptsSuccess(){return true;}
                @Override public boolean acceptsFailure(){return true;}
                @Override public boolean shouldInformAdmins(){return false;}
            };
            h.assertTrue(owner.server.getCommands().getDispatcher().execute(text,owner.createCommandSourceStack().withPermission(0).withSource(observed))==1,
                    "Actual owner command "+text+"; feedback="+commandFeedback);}
            catch(com.mojang.brigadier.exceptions.CommandSyntaxException invalid){throw new IllegalStateException(invalid);}}
        void success(){
            var before=progress();var save=owner.saveWithoutId(new CompoundTag());owner.load(save);
            h.assertTrue(progress().equals(before)&&(!complete||SansQualification.trueAuthority(owner)),"Original native player save/load preserves the exact earned world-ledger chain");
            handedOff=true;earned.accept(owner,this::close);
        }
        void guard(Runnable action){try{action.run();}catch(RuntimeException|Error failure){String status=lastStatus;
            try{close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}
            var reported=new GameTestAssertException(failure.getMessage()+"; native Authority status="+status);reported.initCause(failure);throw reported;}}
        @Override public void close(){
            if(closed)return;closed=true;
            try{JudgmentHallTestAccess.leave(owner,true);fixture.acknowledgeNativeTeleports();PowerCombat.clear(owner);
                if(partialMarkTarget!=null)partialMarkTarget.discard();
                VesselClaimSavedData.get(owner.serverLevel()).release(owner.getUUID());}
            finally{fixture.close();}
        }
    }
}
