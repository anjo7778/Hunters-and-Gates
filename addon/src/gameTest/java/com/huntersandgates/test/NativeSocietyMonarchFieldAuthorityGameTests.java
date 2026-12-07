package com.huntersandgates.test;

import com.huntersandgates.entity.FrostConstructEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.*;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.society.*;
import com.huntersandgates.society.commerce.CreationMaterialAccess;
import com.huntersandgates.test.equipment.MonarchAuthorityRuntimeFixture;
import com.huntersandgates.test.monarch.MonarchLineageFixture;
import com.huntersandgates.test.monarch.MonarchMaterialFixture;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.lang.reflect.Field;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.huntersandgates.policy.AuthorityLedger.Stage;

/** Native effect acceptance after explicitly synthetic earned-stage history and real original-fragment consumption.
 * These cases never stand in for natural rare discovery or expedition earning. Resources, clocks and source lifetimes stay native. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchFieldAuthorityGameTests {
    @GameTest(template="formation_arena", batch="authority_frost_guardian", timeoutTicks=280)
    public static void partialWinterOrdersOnlyTheOriginalPaidGuardian(GameTestHelper h) {
        new Scene(h,"ice",MonarchTechniques.FROST_MANIFESTATION,false).start(s -> {
            h.assertTrue(!PowerRuntime.authorityCommand(s.actor(),"winter_hold"),"A stage alone cannot manufacture an unpaid guardian");
            s.cast(s.ability);
            var body=PowerRuntime.liveOwnedSummons(s.actor()).stream().filter(FrostConstructEntity.class::isInstance)
                    .map(FrostConstructEntity.class::cast).filter(b->!b.pillar()).findFirst().orElseThrow();
            Vec3 station=body.position(); float health=body.getHealth();
            h.assertTrue(PowerRuntime.authorityCommand(s.actor(),"winter_hold")
                            &&!PowerRuntime.authorityCommand(s.actor(),"winter_hold"),"One real paid guardian accepts hold without replacement");
            s.move(s.fixture.target,s.origin.add(5,0,5));
            s.later(30,()->{
                h.assertTrue(body.isAlive()&&body.position().distanceToSqr(station)<.05&&body.getHealth()==health
                                &&PowerRuntime.liveOwnedSummons(s.actor()).equals(List.of(body)),
                        "The commanded physical guardian holds its original position and health while a real hostile remains elsewhere");
                h.assertTrue(PowerRuntime.authorityCommand(s.actor(),"winter_follow"),"Follow releases the same paid body");
            });
            s.later(65,()->h.assertTrue(body.position().distanceToSqr(station)>.5,
                    "The same finite guardian resumes actual collision-aware movement after follow"));
            s.later(220,()->{
                h.assertTrue(body.isRemoved()&&PowerRuntime.liveOwnedSummons(s.actor()).isEmpty()
                                &&!PowerRuntime.authorityCommand(s.actor(),"winter_hold")&&s.payments.size()==1,
                        "Orders never extend the original lifetime, summon replacements or create a second payment");
                s.finish();
            });
        });
    }

    @GameTest(template="formation_arena", batch="authority_frost_bastion", timeoutTicks=200)
    public static void completeWinterReformsTheExistingWallOnceWithoutRestoringHealth(GameTestHelper h) {
        new Scene(h,"ice",MonarchTechniques.FROST_DOMAIN,true).start(s->{
            s.cast(s.ability);
            var pillars=PowerRuntime.liveOwnedSummons(s.actor()).stream().filter(FrostConstructEntity.class::isInstance)
                    .map(FrostConstructEntity.class::cast).filter(FrostConstructEntity::pillar).toList();
            h.assertTrue(pillars.size()==3,"The original paid Cold Bastion admits exactly its three learned physical pillars");
            var positions=pillars.stream().map(Entity::position).toList();
            var health=pillars.stream().map(LivingEntity::getHealth).toList();
            s.move(s.fixture.target,s.origin.add(5,0,0));s.actor().setTarget(s.fixture.target);
            h.assertTrue(PowerRuntime.authorityCommand(s.actor(),"winter_reform")
                            &&!PowerRuntime.authorityCommand(s.actor(),"winter_reform"),
                    "Complete Authority reserves one physical reformation of the existing wall");
            s.later(65,()->{
                h.assertTrue(pillars.stream().allMatch(b->b.isAlive()&&PowerTargets.standable(b,b.position()))
                                &&java.util.stream.IntStream.range(0,3).allMatch(i->pillars.get(i).getHealth()==health.get(i))
                                &&java.util.stream.IntStream.range(0,3).anyMatch(i->pillars.get(i).position().distanceToSqr(positions.get(i))>1)
                                &&new HashSet<>(PowerRuntime.liveOwnedSummons(s.actor())).equals(new HashSet<>(pillars))
                                &&s.payments.size()==1,
                        "Real native ticks move the original wall through loaded collision-free space without extra bodies, healing or payment");
                PowerRuntime.clear(s.actor());
                h.assertTrue(pillars.stream().allMatch(Entity::isRemoved),"Original source cleanup removes every reformed pillar");s.finish();
            });
        });
    }

    @GameTest(template="formation_arena", batch="authority_plague_carriers", timeoutTicks=220)
    public static void completePlagueRedirectsTheOriginalHealAndBoundsCarrierHealingDenial(GameTestHelper h) {
        new Scene(h,"poison",MonarchTechniques.PLAGUE_DOMAIN,true).start(s->{
            s.certificates(MonarchResearch.PLAGUE_SYMBIOSIS);
            var carrier=s.spawn(EntityType.PILLAGER,s.origin.add(0,0,4));carrier.setHealth(768);
            var patient=s.wolf(s.origin.add(2,0,3));patient.setHealth(200);
            s.actor().setTarget(carrier);s.cast(s.ability);
            s.later(45,()->{
                h.assertTrue(carrier.hasEffect(MobEffects.POISON)&&patient.getHealth()>200&&patient.getHealth()<=212,
                        "Positive damage by the paid colony redirects its original bounded symbiosis heal through a surviving real carrier");
                float before=carrier.getHealth();carrier.heal(8);
                h.assertTrue(Math.abs(carrier.getHealth()-before-6)<.01,
                        "Complete Authority denies two points of one actual eight-point native heal on its own wounded carrier");
                before=carrier.getHealth();carrier.heal(8);
                h.assertTrue(Math.abs(carrier.getHealth()-before-8)<.01,
                        "The same carrier cannot consume another response inside the original forty-tick cadence");
            });
            s.later(90,()->{
                carrier.removeEffect(MobEffects.POISON);float before=carrier.getHealth();carrier.heal(8);
                h.assertTrue(Math.abs(carrier.getHealth()-before-8)<.01&&patient.getHealth()<=212.001f&&s.payments.size()==1,
                        "Actual cleansing breaks healing denial after its cadence reopens; allied redirection never exceeds twelve points for this paid field");
                PowerRuntime.clear(s.actor());s.finish();
            });
        });
    }

    @GameTest(template="formation_arena", batch="authority_creation_guard", timeoutTicks=260)
    public static void completeCreationSharesOriginalGuardianHealthAndRelaysOnePaidWorkshop(GameTestHelper h) {
        new Scene(h,"creation",MonarchTechniques.CREATION_CONSTRUCT,true).start(s->{
            s.supplier=TestHunters.awakened(h);
            s.materials=MonarchMaterialFixture.prepare(s.actor(),s.supplier.player,s.ability);
            s.cast(s.ability);s.materials.verifySpent();
            var body=PowerRuntime.livePaidCreationGuardians(s.actor()).getFirst();
            s.move(body,s.origin.add(0,0,8));
            var patient=s.wolf(s.origin.add(0,0,6));
            var sword=new ItemStack(Items.IRON_SWORD);sword.setDamageValue(40);patient.setItemSlot(EquipmentSlot.MAINHAND,sword);
            s.move(s.fixture.target,s.origin.add(0,0,11));
            h.assertTrue(PowerRuntime.authorityCommand(s.actor(),"creation_sentinel")
                            &&!PowerRuntime.authorityCommand(s.actor(),"creation_sentinel"),
                    "One original two-ingot guardian becomes a stationary sentinel once");
            float bodyBefore=body.getHealth();float[] incoming={-1};
            Consumer<LivingIncomingDamageEvent> after=e->{if(e.getEntity()==patient)incoming[0]=e.getAmount();};
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingIncomingDamageEvent.class,after);
            try {patient.hurt(patient.damageSources().mobAttack(s.fixture.target),8);}
            finally {NeoForge.EVENT_BUS.unregister(after);}
            float spent=bodyBefore-body.getHealth();
            h.assertTrue(spent>0&&spent<=4&&Math.abs(8-incoming[0]-spent)<.001,
                    "A real crossing native attack loses only the exact health actually spent by the original attackable guardian");
            s.move(patient,s.origin.add(0,0,11));s.move(s.fixture.target,s.origin.add(5,0,12));
            h.assertTrue(patient.distanceToSqr(s.actor())>36&&body.distanceToSqr(patient)<36,
                    "The genuine repair patient is outside the owner's ordinary workshop radius and inside its original guardian's relay radius");
            s.whenReady(MonarchTechniques.CREATION_WORKSHOP,()->{
                h.assertTrue(CreationMaterialAccess.quote(s.actor(),1).isPresent(),"The single original remaining ingot funds the separate native workshop");
                s.cast(MonarchTechniques.CREATION_WORKSHOP);
                h.assertTrue(CreationMaterialAccess.quote(s.actor(),1).isEmpty(),"Both casts consume the finite original three-ingot stock without a refill");
                s.later(45,()->{
                    h.assertTrue(sword.getDamageValue()<40&&sword.getDamageValue()>=16&&body.getHealth()<=bodyBefore-spent
                                    &&body.position().distanceToSqr(s.origin.add(0,0,8))<.25&&s.payments.size()==2,
                            "The original finite workshop repairs remote native equipment through its stationary guardian, preserving material debit and guardian wounds");
                    PowerRuntime.clear(s.actor());h.assertTrue(body.isRemoved(),"Clearing the paid construct removes its sentinel and relay");s.finish();
                });
            });
        });
    }

    @GameTest(template="formation_arena", batch="authority_void_recall", timeoutTicks=190)
    public static void completeVoidRecallsOnlyAfterRealHarmAndRechecksNativeTeleportListeners(GameTestHelper h) {
        new Scene(h,"dimensional_manipulation",MonarchTechniques.VOID_DOMAIN,true).start(s->{
            s.cast(s.ability);Vec3 anchor=s.actor().position();
            s.move(s.actor(),anchor.add(4,0,0));
            h.assertTrue(!PowerRuntime.authorityCommand(s.actor(),"void_recall"),"Paid Authority cannot recall without a real subsequent hostile wound");
            float before=s.actor().getHealth();int iframes=s.actor().invulnerableTime;
            int defense=s.actor().getPersistentData().getInt("slr_hunter_defense_cd");
            LivingIncomingDamageEvent[] incoming={null};float[] damage={0};
            Consumer<LivingIncomingDamageEvent> reaction=e->{
                if(e.getEntity()!=s.actor()||e.getSource().getEntity()!=s.fixture.target)return;
                incoming[0]=e;
                // Control only the pinned SLR defense roll at its genuine incoming boundary,
                // as NativeSocietyKineticGameTests does for the non-defense branch. A Fighter
                // otherwise randomly blocks/dodges this one hit. No timer or damage is edited.
                s.actor().level().random.setSeed(2048L);
            };
            Consumer<LivingDamageEvent.Post> witness=e->{
                if(e.getEntity()==s.actor()&&e.getSource().getEntity()==s.fixture.target)damage[0]+=e.getNewDamage();
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,LivingIncomingDamageEvent.class,reaction);
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,witness);
            boolean accepted;
            try {accepted=s.actor().hurt(s.actor().damageSources().mobAttack(s.fixture.target),12);}
            finally {NeoForge.EVENT_BUS.unregister(reaction);NeoForge.EVENT_BUS.unregister(witness);}
            h.assertTrue(accepted&&incoming[0]!=null&&!incoming[0].isCanceled()&&damage[0]>=1&&before-s.actor().getHealth()>=1,
                    "Actual uncancelled native hostile damage funds this defensive return: accepted="+accepted
                            +" incoming="+(incoming[0]==null?"absent":"cancelled="+incoming[0].isCanceled()+", amount="+incoming[0].getAmount())
                            +" post="+damage[0]+" health="+before+"->"+s.actor().getHealth()
                            +" original_iframes="+iframes+" defense="+defense+"->"+s.actor().getPersistentData().getInt("slr_hunter_defense_cd"));
            Vec3 displaced=s.actor().position();
            Consumer<EntityTeleportEvent> veto=e->{if(e.getEntity()==s.actor())e.setCanceled(true);};
            NeoForge.EVENT_BUS.addListener(EntityTeleportEvent.class,veto);
            try {h.assertTrue(!PowerRuntime.authorityCommand(s.actor(),"void_recall")&&s.actor().position().distanceToSqr(displaced)<.001,
                    "A native teleport veto preserves the original position and finite recall opportunity");}
            finally {NeoForge.EVENT_BUS.unregister(veto);}
            Consumer<EntityTeleportEvent> move=e->{if(e.getEntity()==s.actor())s.move(s.actor(),displaced.add(0,0,1));};
            NeoForge.EVENT_BUS.addListener(EntityTeleportEvent.class,move);
            try {h.assertTrue(!PowerRuntime.authorityCommand(s.actor(),"void_recall")&&s.actor().position().distanceToSqr(displaced.add(0,0,1))<.001,
                    "The original field respects a listener's actual move and cannot overwrite it using stale preflight geometry");}
            finally {NeoForge.EVENT_BUS.unregister(move);}
            h.assertTrue(PowerRuntime.authorityCommand(s.actor(),"void_recall")&&s.actor().position().distanceToSqr(anchor)<.001
                            &&!PowerRuntime.authorityCommand(s.actor(),"void_recall")&&s.payments.size()==1,
                    "The same still-valid wound permits one later native return to the exact original anchor without a fresh payment or reusable recall");
            var field=(MonarchFields)s.source(s.ability,"monarchField");
            s.fixture.target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
            s.move(s.fixture.target,anchor.add(0,0,4));
            h.assertTrue(field.blocksTeleport(s.fixture.target,s.fixture.target,anchor.add(0,0,12))
                            &&!field.blocksTeleport(s.fixture.target,s.fixture.target,anchor.add(0,0,6))
                            &&PowerRuntime.authorityInterdictedArrival(h.getLevel(),anchor.add(0,0,4))
                            &&!PowerRuntime.authorityInterdictedArrival(h.getLevel(),anchor.add(0,0,12)),
                    "The original paid Complete field blocks hostile boundary crossing and native arrival admission, while movement within its boundary stays available");
            s.fixture.target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            h.assertTrue(!field.blocksTeleport(s.fixture.target,s.fixture.target,anchor.add(0,0,12)),
                    "Actual native complete knockback resistance counters the hostile travel interdiction");
            s.completeAllowed(false);
            h.assertTrue(!PowerRuntime.authorityInterdictedArrival(h.getLevel(),anchor.add(0,0,4)),
                    "Current world policy revocation disables the existing source's Complete benefit immediately");s.finish();
        });
    }

    @GameTest(template="formation_arena", batch="authority_iron_projectile", timeoutTicks=150)
    public static void partialIronReadsTheActualProjectileSegmentAndSharesItsOriginalReserve(GameTestHelper h) {
        new Scene(h,"super_strength",MonarchTechniques.IRON_REBUKE,false).start(s->{
            var patient=s.wolf(s.origin.add(0,0,-2));s.move(s.fixture.target,s.origin.add(0,0,3));s.cast(s.ability);
            var shot=new Arrow(EntityType.ARROW,h.getLevel());shot.setOwner(s.fixture.target);shot.setNoGravity(true);
            shot.setPos(patient.getEyePosition());shot.xo=s.origin.x;shot.yo=patient.getEyeY();shot.zo=s.origin.z+3;
            h.assertTrue(h.getLevel().addFreshEntity(shot),"The controlled native projectile has its actual original shooter and physical previous segment");s.extras.add(shot);
            double reserve=((Number)s.source(s.ability,"ironReserve")).doubleValue();float[] after={-1};
            Consumer<LivingIncomingDamageEvent> observer=e->{if(e.getEntity()==patient)after[0]=e.getAmount();};
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingIncomingDamageEvent.class,observer);
            try {patient.hurt(patient.damageSources().arrow(shot,s.fixture.target),8);}
            finally {NeoForge.EVENT_BUS.unregister(observer);shot.discard();}
            double debit=reserve-((Number)s.source(s.ability,"ironReserve")).doubleValue();
            h.assertTrue(debit>0&&debit<=2.8001&&Math.abs(8-after[0]-debit)<.001,
                    "The actual native arrow damage spends at most thirty-five percent from the same original Rebuke reserve");
            s.later(25,()->{
                var flank=new Arrow(EntityType.ARROW,h.getLevel());flank.setOwner(s.fixture.target);flank.setNoGravity(true);
                flank.setPos(patient.getEyePosition());flank.xo=patient.getX()+3;flank.yo=patient.getEyeY();flank.zo=patient.getZ();
                h.assertTrue(h.getLevel().addFreshEntity(flank),"The second controlled real projectile approaches the ally's flank");s.extras.add(flank);
                double original=((Number)s.source(s.ability,"ironReserve")).doubleValue();
                patient.hurt(patient.damageSources().arrow(flank,s.fixture.target),8);flank.discard();
                h.assertTrue(((Number)s.source(s.ability,"ironReserve")).doubleValue()==original&&s.payments.size()==1,
                        "The unchanged remote shooter's front position cannot disguise an actual flanking projectile segment");s.finish();
            });
        });
    }

    private static final class Scene implements AutoCloseable {
        final GameTestHelper h; final String family,ability; final boolean complete;
        final PowerPolicy original;final AuthoritySettings authoritySettings;
        final List<Entity> extras=new ArrayList<>();final Set<ChunkPos> forced=new HashSet<>();
        final List<NativeCastCommits.Receipt> payments=new ArrayList<>();final TreeMap<Long,Runnable> actions=new TreeMap<>();
        ManagedFamilyFixture fixture;MonarchLineageFixture.Scope lineage;NativeCastCommits.Subscription subscription;
        PvpBatchFixture.Registration registration;MonarchAuthorityRuntimeFixture.PendingStage pending;
        TestHunters supplier;MonarchMaterialFixture.Scope materials;Vec3 origin;long began;int phase;boolean closed;
        Consumer<Scene> ready;String waiting;Runnable waitingAction;
        Scene(GameTestHelper h,String family,String ability,boolean complete){this.h=h;this.family=family;this.ability=ability;this.complete=complete;
            original=PowerPolicyServer.policy(h.getLevel().getServer());authoritySettings=PowerPolicyServer.authorityLedger(h.getLevel().getServer()).settings();}
        net.solocraft.entity.HunterEntity actor(){return fixture.hunter;}
        void start(Consumer<Scene> ready){this.ready=ready;guard(()->{
            registration=PvpBatchFixture.observe(h,false,this::close);
            var families=new LinkedHashMap<>(original.families());var old=families.get(family);
            families.put(family,new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED,old.rarity(),old.playerWeight(),old.npcWeight(),true,false,
                    new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.TRANSCENDENT)));
            policy(new PowerPolicy(families,original.playerPools(),original.npcPools(),original.npcMastery(),original.playerStart(),new MonarchRules(MonarchRules.Mode.LEGACY,false,0)));
            fixture=new ManagedFamilyFixture(h,PowerFamily.fromId(family).orElseThrow());
            fixture.qualifyMonarch(PowerCatalog.get().abilities().get(ability));
            lineage=MonarchLineageFixture.prepareAdvanced(actor(),ability);
            policy(PowerPolicyServer.policy(actor().getServer()).withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD,false,0)));
            completeAllowed(complete);
            for(int x=3;x<30;x++)for(int z=3;z<30;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
            for(int x:new int[]{3,16,29})for(int z:new int[]{3,16,29}){
                var chunk=new ChunkPos(h.absolutePos(new BlockPos(x,2,z)));
                if(!h.getLevel().getForcedChunks().contains(chunk.toLong())){h.getLevel().setChunkForced(chunk.x,chunk.z,true);forced.add(chunk);}}
            origin=h.absoluteVec(new Vec3(16.5,2,12.5));move(actor(),origin);move(fixture.target,origin.add(0,0,5));
            fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);fixture.target.setHealth(1024);
            fixture.target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);actor().setTarget(fixture.target);
            var profile=(SocietyHunterProfile)fixture.profile;profile.presenceX=origin.x;profile.presenceY=origin.y;profile.presenceZ=origin.z;
            var observer=((NativeSocietyCombatGameTests.Fixture)fixture.nativeFixture).observer();
            observer.player.connection.teleport(origin.x,origin.y,origin.z-4,0,0);
            MonarchAuthorityRuntimeFixture.attuned(h,actor());pending=MonarchAuthorityRuntimeFixture.beginSyntheticStage(h,actor(),Stage.PARTIAL);
            began=now();subscription=NativeCastCommits.observe(actor(),200,payments::add).orElseThrow();
            // Install the only driver before any delayed action; no callback mutates GameTest's scheduled map.
            h.onEachTick(()->{if(!closed)guard(this::tick);});
        });}
        void tick(){
            if(phase==0){if(now()<=pending.startedAt())return;pending.finish(h);phase=1;
                if(complete){pending=MonarchAuthorityRuntimeFixture.beginSyntheticStage(h,actor(),Stage.COMPLETE);return;}}
            if(phase==1){if(complete){if(now()<=pending.startedAt())return;pending.finish(h);}phase=2;ready.accept(this);}
            if(closed)return;
            if(waiting!=null){
                var tag=actor().getPersistentData();
                if(NativePowerStorage.state(actor()).orElseThrow().ready(waiting,actor().getServer().overworld().getGameTime())
                        &&now()>=tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY)){
                    var action=waitingAction;waiting=null;waitingAction=null;action.run();
                }else h.assertTrue(now()-began<180,"The next independent cast waits only for its actual original native action deadline");
            }
            while(!closed&&!actions.isEmpty()&&actions.firstKey()<=now())actions.pollFirstEntry().getValue().run();
        }
        void cast(String id){fixture.reacquireTrialTarget(actor().getTarget()==null?fixture.target:actor().getTarget());int before=fixture.fatigue(),count=payments.size();
            h.assertTrue(PowerEngine.castNpc(actor(),PowerCatalog.get().abilities().get(id))&&fixture.fatigue()>before&&fixture.cooldown(id)
                            &&payments.size()==count+1&&payments.getLast().paidAmount()>0&&!payments.getLast().borrowed(),
                    "Each Authority effect retains the real native fatigue, cooldown and exact positive payment: "+id+fixture.diagnostic(id));}
        void certificates(String...ids){var portfolio=PowerProgression.get(actor()).orElseThrow();var old=portfolio.families().get(family);
            var completed=new HashSet<>(old.completed());completed.addAll(List.of(ids));
            h.assertTrue(SocietyPowerAccess.updatePortfolio(actor(),portfolio.revision(),portfolio.progress(family,
                    new FamilyProgress(old.earned(),completed,old.evidence(),old.legacyAbilities(),old.lastOutcomeTick()))),
                    "Optional learned certificates are explicit prerequisites for effect acceptance, never claimed natural earning");}
        <T extends LivingEntity>T spawn(EntityType<T> type,Vec3 at){var body=type.create(h.getLevel());h.assertTrue(body!=null,"The native scene creates a real body");
            if(body instanceof Mob mob)mob.setNoAi(true);body.setNoGravity(true);body.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);body.setHealth(1024);
            body.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);move(body,at);h.assertTrue(h.getLevel().addFreshEntity(body),"The controlled native body enters the actual server world");extras.add(body);return body;}
        Wolf wolf(Vec3 at){var body=spawn(EntityType.WOLF,at);body.setTame(true,false);body.setOwnerUUID(actor().getUUID());
            body.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);body.setHealth(1024);
            h.assertTrue(PowerTargets.ally(actor(),body),"Original native friendship recognizes the real allied companion");return body;}
        void move(Entity body,Vec3 at){body.teleportTo(at.x,at.y,at.z);body.setDeltaMovement(Vec3.ZERO);}
        long now(){return h.getLevel().getGameTime();}
        void later(int ticks,Runnable action){h.assertTrue(actions.putIfAbsent(now()+ticks,action)==null,"Each controlled scene action has a distinct actual native tick");}
        void whenReady(String id,Runnable action){h.assertTrue(waiting==null,"Only one independent native cast waits at a time");waiting=id;waitingAction=action;}
        Object source(String id,String field){try{Field active=PowerRuntime.class.getDeclaredField("ACTIVE");active.setAccessible(true);
            for(var state:(List<?>)((Map<?,?>)active.get(null)).getOrDefault(actor(),null)){
                Field lease=state.getClass().getDeclaredField("lease");lease.setAccessible(true);
                if(id.equals(((PowerEngine.StepLease)lease.get(state)).abilityId())){Field value=state.getClass().getDeclaredField(field);value.setAccessible(true);return value.get(state);}}
            throw new AssertionError("Missing actual paid source "+id);
        }catch(ReflectiveOperationException failure){throw new AssertionError("Read-only original-source observation failed",failure);}}
        void completeAllowed(boolean enabled){var server=h.getLevel().getServer();var ledger=PowerPolicyServer.authorityLedger(server);var old=ledger.settings();
            var next=ledger.withSettings(new AuthoritySettings(true,true,true,enabled,old.discoveryChancePerMillion(),old.npcAccess()));
            if(next!=ledger)h.assertTrue(PowerPolicyServer.updateAuthorityLedger(server,PowerPolicyServer.revision(server),ledger,next),"Explicit disposable NPC Authority policy uses the same original world owner");}
        void policy(PowerPolicy next){var server=h.getLevel().getServer();PowerPolicyServer.update(server,PowerPolicyServer.revision(server),next);
            h.assertTrue(PowerPolicyServer.policy(server).equals(next),"The explicit scene policy commits through its original native world owner");}
        void guard(Runnable action){try{action.run();}catch(RuntimeException|Error failure){close();throw failure;}}
        void finish(){close();h.succeed();}
        @Override public void close(){if(closed)return;closed=true;
            try{PvpBatchFixture.cleanupAll(()->{if(subscription!=null)subscription.close();},()->{if(fixture!=null)PowerRuntime.clear(actor());},
                    ()->{if(materials!=null)materials.close();},()->{if(supplier!=null)supplier.close();},()->{if(lineage!=null)lineage.close();},
                    ()->extras.forEach(Entity::discard),()->{if(fixture!=null)fixture.close();});}
            finally{for(var chunk:forced)h.getLevel().setChunkForced(chunk.x,chunk.z,false);
                var server=h.getLevel().getServer();var ledger=PowerPolicyServer.authorityLedger(server);var restored=ledger.withSettings(authoritySettings);
                if(restored!=ledger)PowerPolicyServer.updateAuthorityLedger(server,PowerPolicyServer.revision(server),ledger,restored);
                policy(original);if(registration!=null)registration.close();}}
    }
}
