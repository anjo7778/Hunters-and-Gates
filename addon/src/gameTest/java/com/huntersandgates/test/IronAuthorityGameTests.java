package com.huntersandgates.test;

import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.*;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.equipment.MonarchAuthorityRuntimeFixture;
import com.huntersandgates.test.monarch.MonarchLineageFixture;
import com.huntersandgates.test.monarch.MonarchQualificationFixture;
import java.lang.reflect.Field;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Effect acceptance with explicitly synthetic prior mastery and Authority trial history.
 * Native claim selection and original physical fragment consumption are real. All subsequent
 * weapon attacks, shield admissions, payment, expiry and cooldowns use their native owners. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class IronAuthorityGameTests {
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private IronAuthorityGameTests() {}
    @GameTest(template="formation_arena",batch=PvpBatchFixture.IRON_AUTHORITY_BATCH,timeoutTicks=450)
    public static void completeIronBreaksOneAcceptedNativeShieldWithItsOwnPaidImpact(GameTestHelper h){new Scene(h).start();}

    private record Block(UUID defender,boolean original,boolean blocked,boolean canceled,float amount) {}
    private static final class Scene implements AutoCloseable {
        final GameTestHelper h;final PowerPolicy policyBefore;final List<TestHunters> players=new ArrayList<>();
        final Set<ChunkPos> forced=new HashSet<>();final List<NativeCastCommits.Receipt> payments=new ArrayList<>();
        final List<Block> blocks=new ArrayList<>();final TreeMap<Long,Runnable> actions=new TreeMap<>();
        final List<String> attackTrace=new ArrayList<>();ServerPlayer observedAttacker;LivingEntity observedTarget;
        TestHunters fixture;ServerPlayer owner,first,second;Wolf ally;Vec3 origin;
        MonarchQualificationFixture.Scope qualification;MonarchLineageFixture.Scope lineage;
        MonarchAuthorityRuntimeFixture.PendingStage pending;NativeCastCommits.Subscription paymentObserver;
        PvpBatchFixture.Registration registration;IronDefense source;PowerEngine.StepLease lease;
        long started,comparisonAt,paidAt;int phase;boolean closed,listening,cancelNext,canceled,observedOwnerHit;
        double nativeDamage;String action="setup";
        final Consumer<LivingShieldBlockEvent> shield=e->{if(!closed&&owner!=null&&e.getDamageSource().getEntity()==owner)
            blocks.add(new Block(e.getEntity().getUUID(),e.getOriginalBlock(),e.getBlocked(),e.isCanceled(),e.getBlockedDamage()));};
        final Consumer<LivingIncomingDamageEvent> veto=e->{if(cancelNext&&e.getEntity()==first&&e.getSource().getEntity()==owner){e.setCanceled(true);canceled=true;}};
        final Consumer<AttackEntityEvent> attacks=e->{if(e.getEntity()==observedAttacker&&e.getTarget()==observedTarget)
            trace("attack canceled="+e.isCanceled());};
        final Consumer<LivingIncomingDamageEvent> incoming=e->{if(observedAttacker!=null&&(e.getEntity()==observedTarget
                ||e.getEntity()==owner&&e.getSource().getEntity()==observedAttacker)){
            if(observedAttacker!=owner&&e.getEntity()==owner)observedOwnerHit=true;
            trace("incoming target="+identity(e.getEntity())+",amount="+e.getAmount()+",canceled="+e.isCanceled()+",kind="+e.getSource().getMsgId()
                    +",actor="+identity(e.getSource().getEntity())+",direct="+identity(e.getSource().getDirectEntity()));}};
        final Consumer<LivingDamageEvent.Post> damage=e->{
            if(observedAttacker!=null&&(e.getEntity()==observedTarget||e.getEntity()==owner&&e.getSource().getEntity()==observedAttacker))
                trace("post target="+identity(e.getEntity())+",damage="+e.getNewDamage()+",kind="+e.getSource().getMsgId()
                    +",actor="+identity(e.getSource().getEntity())+",direct="+identity(e.getSource().getDirectEntity()));
            if(owner!=null&&e.getSource().getEntity()==owner&&e.getSource().getDirectEntity()==owner
                    &&(e.getEntity()==first||e.getEntity()==second))nativeDamage+=e.getNewDamage();};
        Scene(GameTestHelper h){this.h=h;policyBefore=PowerPolicyServer.policy(h.getLevel().getServer());}
        void start(){guard(()->{
            registration=PvpBatchFixture.observe(h,true,this::close);
            for(int i=0;i<3;i++){var p=TestHunters.opposing(h);players.add(p);p.observeNativePresences();p.acknowledgeNativeTeleports();}
            fixture=players.getFirst();owner=fixture.player;first=players.get(1).player;second=players.get(2).player;
            var families=new LinkedHashMap<>(policyBefore.families());var old=families.get("super_strength");
            families.put("super_strength",new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED,old.rarity(),old.playerWeight(),old.npcWeight(),true,false,
                    new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.TRANSCENDENT)));
            policy(new PowerPolicy(families,policyBefore.playerPools(),policyBefore.npcPools(),policyBefore.npcMastery(),policyBefore.playerStart(),
                    new MonarchRules(MonarchRules.Mode.LIVING_WORLD,false,0)));
            PowerProfiles.assignForTest(owner,PowerFamily.fromId("super_strength").orElseThrow());
            var portfolio=PowerProgression.get(owner).orElseThrow();var family=portfolio.families().get("super_strength");
            h.assertTrue(PowerProgression.updatePlayer(owner,portfolio.revision(),portfolio.progress("super_strength",
                    family.preserveLegacy(PowerMastery.TRANSCENDENT,family.legacyAbilities()))),"Prior earned Transcendent mastery is explicit effect-test setup");
            for(int x=6;x<=24;x++)for(int z=6;z<=24;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
            for(int x:new int[]{6,15,24})for(int z:new int[]{6,15,24}){
                var chunk=new ChunkPos(h.absolutePos(new BlockPos(x,2,z)));
                if(!h.getLevel().getForcedChunks().contains(chunk.toLong())){h.getLevel().setChunkForced(chunk.x,chunk.z,true);forced.add(chunk);}}
            origin=h.absoluteVec(new Vec3(15.5,2,13.5));
            for(int i=0;i<players.size();i++){
                var p=players.get(i).player;p.connection.teleport(origin.x+i*3,origin.y,origin.z,0,0);players.get(i).acknowledgeNativeTeleports();
                p.setNoGravity(false);EpicFightCapabilities.getServerPlayerPatch(p).toVanillaMode(false);
                p.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            }
            started=now();h.onEachTick(()->{if(!closed)guard(this::tick);});
        });}
        void qualify(){
            action="actual native claim and explicitly staged Authority prerequisites";
            fixture.state().Intelligence=100;qualification=MonarchQualificationFixture.prepare(owner,MonarchTechniques.IRON_REBUKE);
            PowerProfiles.ensureAwakening(owner);lineage=MonarchLineageFixture.prepareAdvanced(owner,MonarchTechniques.IRON_REBUKE);
            fixture.state().Mana=HunterMana.maximum(owner);fixture.state().MP=fixture.state().Mana;
            MonarchAuthorityRuntimeFixture.attuned(h,owner);
            pending=MonarchAuthorityRuntimeFixture.beginSyntheticStage(h,owner,AuthorityLedger.Stage.PARTIAL);phase=1;
            for(var p:players){p.player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(256);p.player.setHealth(p.player.getMaxHealth());
                // Native trace 51d4066: an aggressor's sword also swept the interposing owner,
                // legitimately spending its own barrier reserve after the full companion hit.
                // Pickaxes isolate the companion attack; the owner keeps its original shield-test sword.
                p.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(p.player==owner?Items.WOODEN_SWORD:Items.WOODEN_PICKAXE));
                if(p.player!=owner)p.player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));}
            ally=EntityType.WOLF.create(h.getLevel());h.assertTrue(ally!=null,"A real native allied body exists");
            ally.setTame(true,false);ally.setOwnerUUID(owner.getUUID());ally.setNoAi(true);ally.getAttribute(Attributes.MAX_HEALTH).setBaseValue(256);
            ally.setHealth(256);ally.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);move(ally,origin.add(0,0,-1.4));
            h.assertTrue(h.getLevel().addFreshEntity(ally)&&PowerTargets.ally(owner,ally),"Native ownership recognizes the actual allied companion");
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingShieldBlockEvent.class,shield);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingIncomingDamageEvent.class,veto);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,AttackEntityEvent.class,attacks);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingIncomingDamageEvent.class,incoming);
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,damage);listening=true;
            paymentObserver=NativeCastCommits.observe(owner,200,payments::add).orElseThrow();
        }
        void tick(){
            for(var p:players){p.acknowledgeNativeKeepAlives();p.acknowledgeNativeTeleports();p.player.doTick();}
            h.assertTrue(players.stream().allMatch(p->p.player.isAlive()),"Every controlled native combatant survives without health refills: "+diagnostic());
            if(phase==0){if(now()-started>=65)qualify();return;}
            if(phase==1){if(now()<=pending.startedAt())return;pending.finish(h);pending=MonarchAuthorityRuntimeFixture.beginSyntheticStage(h,owner,AuthorityLedger.Stage.COMPLETE);phase=2;return;}
            if(phase==2){if(now()-pending.startedAt()<16)return;pending.finish(h);unpaid();phase=3;return;}
            if(phase==3){if(now()-comparisonAt<6)return;
                action="unpaid source native shield negative";strike(first,true,true);
                h.assertTrue(!first.getCooldowns().isOnCooldown(Items.SHIELD)&&payments.isEmpty(),"An unpaid compatibility source cannot disable a real accepted native shield");
                first.stopUsingItem();PowerRuntime.clear(owner);paid();phase=4;return;
            }
            while(!closed&&!actions.isEmpty()&&actions.firstKey()<=now())actions.pollFirstEntry().getValue().run();
        }
        void unpaid(){
            action="unpaid source original attack comparison";double mana=HunterMana.current(owner);
            h.assertTrue(PowerEngine.execute(owner,ability()),"The explicitly unpaid compatibility source exists only for the negative comparison");
            protectionAttack(first,false);
            h.assertTrue(!PowerRuntime.hasPaidMonarchOutcomeSource(owner,MonarchTechniques.IRON_REBUKE)&&payments.isEmpty()
                    &&HunterMana.current(owner)==mana,"An actual native hostile attack cannot manufacture a cast payment");
            blocking(first,true);comparisonAt=now();
        }
        void paid(){
            action="original native paid Rebuke";double mana=HunterMana.current(owner);
            paymentObserver.close();paymentObserver=NativeCastCommits.observe(owner,200,payments::add).orElseThrow();
            h.assertTrue(NativeActionCastGate.reason(owner)==null&&!AbilityCooldowns.isOnCooldown(owner,"huntersgates",MonarchTechniques.IRON_REBUKE),
                    "The genuine cast uses an available original native action and cooldown");
            h.assertTrue(HunterAbilityRegistry.cast(owner,ability().name())&&payments.size()==1&&payments.getFirst().paidAmount()>0
                    &&!payments.getFirst().borrowed()&&HunterMana.current(owner)<mana
                    &&AbilityCooldowns.isOnCooldown(owner,"huntersgates",MonarchTechniques.IRON_REBUKE),"Exactly one actual native payment and cooldown funds Rebuke");
            source=(IronDefense)active("ironDefense");lease=(PowerEngine.StepLease)active("lease");paidAt=now();
            h.assertTrue(PowerRuntime.ownsIronDefense(owner,lease,source)&&MonarchAuthorityTrials.completeQualified(owner),"The exact original paid helper owns the qualified response");
            later(25,()->{
                action="reconstructed and wrong-owner helper negatives";
                var duplicate=IronDefense.create(owner,lease);var foreign=IronDefense.create(first,lease);
                h.assertTrue(duplicate!=null&&foreign!=null&&!PowerRuntime.ownsIronDefense(owner,lease,duplicate)
                        &&!PowerRuntime.ownsIronDefense(first,lease,foreign),"A copied lease or wrong entity cannot become the runtime's original helper");
                duplicate.defended(second,32,false);foreign.defended(second,32,false);
                h.assertTrue(impacts(duplicate).aggressors().isEmpty()&&impacts(foreign).aggressors().isEmpty()
                        &&impacts(source).aggressors().isEmpty(),"Invented prevention cannot bank any impact under reconstructed or foreign ownership");
                blocking(second,true);
            });
            later(31,()->{action="wrong helper has no shield privilege";strike(second,true,true);
                h.assertTrue(!second.getCooldowns().isOnCooldown(Items.SHIELD)&&!broken(),"An actual accepted block remains intact when only unauthenticated helpers claimed prevention");second.stopUsingItem();});
            later(34,()->{action="original protection funds first real counter";protectionAttack(first,true);blocking(first,false);});
            later(56,()->{action="rear hit is not a native shield block";strike(first,false,false);
                h.assertTrue(!first.getCooldowns().isOnCooldown(Items.SHIELD)&&!broken()&&!impacts(source).aggressors().contains(first.getUUID()),
                        "A real rear weapon hit can spend its ordinary Tempered Counter, but cannot consume the once-only native shield response");first.stopUsingItem();});
            later(66,()->{action="fresh original prevention before cancellation";protectionAttack(first,true);blocking(first,true);});
            later(88,()->{
                action="late incoming cancellation";int count=blocks.size();float health=first.getHealth();double dealt=nativeDamage;
                h.assertTrue(first.isBlocking()&&impacts(source).aggressors().contains(first.getUUID()),"The native shield and original live impact are ready before the cancellation negative");
                cancelNext=true;canceled=false;try{weaponAttack(first);}finally{cancelNext=false;}
                h.assertTrue(canceled&&blocks.size()==count&&first.getHealth()==health&&nativeDamage==dealt
                        &&!first.getCooldowns().isOnCooldown(Items.SHIELD)&&!broken()&&impacts(source).aggressors().contains(first.getUUID()),
                        "An incoming native veto runs before shield admission and preserves the exact finite impact and once-only response");
            });
            later(110,()->{
                action="positive actual front shield riposte";strike(first,true,false);
                h.assertTrue(first.getCooldowns().isOnCooldown(Items.SHIELD)&&!first.isUsingItem()&&broken()
                        &&!impacts(source).aggressors().contains(first.getUUID())&&PowerRuntime.ownsIronDefense(owner,lease,source),
                        "One actual accepted front block spends the original prevention, applies vanilla shield cooldown and lets the original weapon damage through");
            });
            later(118,()->{action="second real aggressor banks under the same source";protectionAttack(second,true);blocking(second,true);});
            later(140,()->{
                action="same paid source cannot break a second shield";strike(second,true,true);
                h.assertTrue(!second.getCooldowns().isOnCooldown(Items.SHIELD)&&broken()&&payments.size()==1
                        &&PowerRuntime.ownsIronDefense(owner,lease,source),"A new genuine aggressor impact cannot renew this original source's already-spent shield response");
            });
            later(181,()->h.assertTrue(!PowerRuntime.ownsIronDefense(owner,lease,source)
                    &&!PowerRuntime.hasPaidMonarchOutcomeSource(owner,MonarchTechniques.IRON_REBUKE),"The original paid source retires at its finite native lifetime"));
            later(215,()->{
                action="natural shield and source expiry";
                h.assertTrue(!first.getCooldowns().isOnCooldown(Items.SHIELD)&&!second.getCooldowns().isOnCooldown(Items.SHIELD)
                        &&AbilityCooldowns.isOnCooldown(owner,"huntersgates",MonarchTechniques.IRON_REBUKE)&&payments.size()==1,
                        "The actual vanilla shield cooldown expires naturally while the longer original Rebuke cooldown remains; no recast, refund or clock reset occurred");
                close();h.succeed();
            });
        }
        void protectionAttack(ServerPlayer aggressor,boolean paid){
            aggressor.stopUsingItem();move(owner,origin);move(aggressor,origin.add(0,0,1.4));move(ally,origin.add(0,0,-1.4));
            move(aggressor==first?second:first,origin.add(4,0,0));
            aggressor.lookAt(EntityAnchorArgument.Anchor.EYES,ally.getEyePosition());
            h.assertTrue(aggressor.getMainHandItem().is(Items.WOODEN_PICKAXE)
                    &&!aggressor.getMainHandItem().canPerformAction(ItemAbilities.SWORD_SWEEP),
                    "The real opposing weapon isolates its direct companion attack without an owner sweep");
            h.assertTrue(aggressor.distanceTo(ally)<3&&PowerTargets.ally(owner,ally)&&NativeHunterAccess.isValidTarget(owner,aggressor)
                    &&PowerCombat.hasLoadedLineOfSight(aggressor,ally)&&ally.invulnerableTime<=0
                    &&aggressor.getAttackStrengthScale(.5f)>=.95f,"Actual direct native ally attack has ordinary reach, sight and attack readiness: "+diagnostic());
            h.assertTrue(NativeHunterAccess.isValidTarget(aggressor,ally),"The actual opposing native player may attack this owned companion: "
                    +identity(aggressor)+" -> "+identity(ally)+"; owner="+identity(ally.getOwner()));
            double reserve=((Number)active("ironReserve")).doubleValue();float health=ally.getHealth();nativeAttack(aggressor,ally);
            double spent=reserve-((Number)active("ironReserve")).doubleValue();
            trace("protection health="+health+"->"+ally.getHealth()+",reserve="+reserve+"->"+(reserve-spent));
            h.assertTrue(!observedOwnerHit,"The actual companion attack caused no separate owner self-defense event: "+diagnostic());
            h.assertTrue(ally.getHealth()<health,"The original native opposing-player weapon causes real companion health loss: "+diagnostic());
            h.assertTrue(paid?spent>0&&impacts(source).aggressors().contains(aggressor.getUUID()):spent==0,
                    "Only original paid interposition banks a genuine native hostile reduction: "+diagnostic());
        }
        void blocking(ServerPlayer defender,boolean facing){
            move(owner,origin);move(defender,origin.add(0,0,1.8));move(defender==first?second:first,origin.add(4,0,0));
            defender.lookAt(EntityAnchorArgument.Anchor.EYES,facing?owner.getEyePosition():defender.getEyePosition().add(0,0,5));
            defender.startUsingItem(InteractionHand.OFF_HAND);
        }
        void strike(ServerPlayer defender,boolean original,boolean blocked){
            move(owner,origin);move(defender,origin.add(0,0,1.8));
            int count=blocks.size();float health=defender.getHealth();double dealt=nativeDamage;weaponAttack(defender);
            h.assertTrue(blocks.size()==count+1,"The actual native attack reached exactly one shield decision: "+diagnostic());var observed=blocks.getLast();
            h.assertTrue(observed.defender().equals(defender.getUUID())&&observed.original()==original&&observed.blocked()==blocked&&!observed.canceled()
                    &&(blocked?defender.getHealth()==health&&nativeDamage==dealt:defender.getHealth()<health&&nativeDamage>dealt),
                    "Native original/final block admission and original weapon health outcome agree: "+observed+"; "+diagnostic());
        }
        void weaponAttack(ServerPlayer defender){
            h.assertTrue(owner.getAttackStrengthScale(.5f)>=.95f&&defender.invulnerableTime<=0&&NativeActionCastGate.reason(owner)==null
                    &&owner.distanceTo(defender)<3&&NativeHunterAccess.isValidTarget(owner,defender),"Original native weapon opportunity is ready without resetting combat clocks: "+diagnostic());
            owner.lookAt(EntityAnchorArgument.Anchor.EYES,defender.getEyePosition());nativeAttack(owner,defender);
        }
        void nativeAttack(ServerPlayer attacker,LivingEntity target){
            attackTrace.clear();observedOwnerHit=false;observedAttacker=attacker;observedTarget=target;
            var patch=EpicFightCapabilities.getServerPlayerPatch(attacker);
            trace("before attacker="+identity(attacker)+",target="+identity(target)+",strength="+attacker.getAttackStrengthScale(.5f)
                    +",attack="+attacker.getAttributeValue(Attributes.ATTACK_DAMAGE)+",vanilla="+(patch!=null&&patch.isVanillaMode())
                    +",ground="+attacker.onGround()+",sprinting="+attacker.isSprinting()
                    +",action="+NativeActionCastGate.reason(attacker)+",held="+attacker.getMainHandItem()
                    +",health="+target.getHealth()+",absorption="+target.getAbsorptionAmount()+",armor="+target.getArmorValue()
                    +",invulnerable="+target.isInvulnerableTo(attacker.damageSources().playerAttack(attacker))+",iframes="+target.invulnerableTime);
            try{attacker.attack(target);}finally{
                trace("after health="+target.getHealth()+",absorption="+target.getAbsorptionAmount()+",iframes="+target.invulnerableTime
                        +",strength="+attacker.getAttackStrengthScale(.5f));
                observedAttacker=null;observedTarget=null;
            }
        }
        void trace(String value){if(attackTrace.size()<12)attackTrace.add(value);}
        String identity(Entity body){return body==null?"none":body.getType()+"/"+body.getUUID();}
        void move(Entity body,Vec3 at){body.setPos(at);body.setDeltaMovement(Vec3.ZERO);}
        long now(){return h.getLevel().getGameTime();}
        void later(int ticks,Runnable work){h.assertTrue(actions.putIfAbsent(paidAt+ticks,work)==null,"Each native action has its own actual world tick");}
        PowerCatalog.Ability ability(){return PowerCatalog.get().abilities().get(MonarchTechniques.IRON_REBUKE);}
        Object active(String member){
            var states=(Map<?,?>)field(PowerRuntime.class,null,"ACTIVE");var entries=(List<?>)states.get(owner);
            if(entries!=null)for(var state:entries)if(((PowerEngine.StepLease)field(state.getClass(),state,"lease")).abilityId().equals(MonarchTechniques.IRON_REBUKE))
                return field(state.getClass(),state,member);
            throw new AssertionError("Missing actual original Rebuke state: "+diagnostic());
        }
        IronDefenseRules impacts(IronDefense value){return (IronDefenseRules)field(IronDefense.class,value,"impacts");}
        boolean broken(){return (boolean)field(IronDefense.class,source,"guardBroken");}
        Object field(Class<?> type,Object object,String name){try{Field value=type.getDeclaredField(name);value.setAccessible(true);return value.get(object);}
            catch(ReflectiveOperationException failure){throw new AssertionError("Read-only original source observation failed",failure);}}
        String diagnostic(){return action+"; tick="+now()+"; paid age="+(paidAt==0?-1:now()-paidAt)+"; mana="+(owner==null?-1:HunterMana.current(owner))
                +"; weapon="+(owner==null?-1:owner.getAttackStrengthScale(.5f))+"; first shield="+(first!=null&&first.isBlocking())
                +"; attack events="+attackTrace.size()+"; owner hit="+observedOwnerHit+"; trace in HG_IRON_AUTHORITY_FAILURE log";}
        void policy(PowerPolicy value){var server=h.getLevel().getServer();PowerPolicyServer.update(server,PowerPolicyServer.revision(server),value);
            h.assertTrue(PowerPolicyServer.policy(server).equals(value),"Disposable fixture policy reaches the original world owner");}
        void guard(Runnable work){try{work.run();}catch(RuntimeException|Error failure){
            // GameTest's failure book has a 1024-character page limit. Preserve the full bounded
            // native trace in the server log without placing it in every assertion or saved book.
            LOG.error("HG_IRON_AUTHORITY_FAILURE owner={} context={} native_attack={}",identity(owner),diagnostic(),List.copyOf(attackTrace));
            try{close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}throw failure;}}
        @Override public void close(){if(closed)return;closed=true;
            PvpBatchFixture.cleanupAll(()->{if(paymentObserver!=null)paymentObserver.close();},
                    ()->{if(listening){NeoForge.EVENT_BUS.unregister(shield);NeoForge.EVENT_BUS.unregister(veto);NeoForge.EVENT_BUS.unregister(damage);
                        NeoForge.EVENT_BUS.unregister(attacks);NeoForge.EVENT_BUS.unregister(incoming);}},
                    ()->{if(owner!=null)PowerCombat.clear(owner);},()->{if(lineage!=null)lineage.close();},()->{if(qualification!=null)qualification.close();},
                    ()->{if(ally!=null)ally.discard();},()->players.forEach(TestHunters::close),
                    ()->forced.forEach(c->h.getLevel().setChunkForced(c.x,c.z,false)),()->policy(policyBefore),()->{if(registration!=null)registration.close();});
        }
    }
}
