package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerProgression;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Actual paid manifestation, original native combo requests/colliders, observed
 * health loss, per-form mastery evidence, and a return after earned native charge. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class OsteoforgeCombatGameTests {
    @GameTest(template="formation_arena",batch="osteoforge_combat",setupTicks=4,timeoutTicks=420)
    public static void allThreeNativeFormsHitAndReturnWithoutResettingEarnedCharge(GameTestHelper h){
        new Trial(h).start();
    }
    @GameTest(template="formation_arena",batch="osteoforge_combat",setupTicks=4,timeoutTicks=520)
    public static void skeletalCounterRequiresRealNativeParryAndEmpowersOnlyOneCommittedHit(GameTestHelper h){new Trial(h,true).start();}
    @GameTest(template="formation_arena",batch="osteoforge_shortcut",setupTicks=4,timeoutTicks=480)
    public static void paidOsteoforgeFollowsActualShortcutWithoutChangingNativeIdentity(GameTestHelper h){new Trial(h,false,true).start();}
    private static final class Trial implements AutoCloseable {
        final GameTestHelper h;
        final TestHunters fixture;
        final NativeCombatArena arena;
        final List<LivingEntity> targets=new ArrayList<>();
        OsteoforgeManifestation source;
        double paidMana;
        final boolean counterProof,shortcutProof;
        boolean counterAttacked;
        CounterProbe counterProbe;
        MasteryProbe masteryProbe;
        LivingEntity guardAttacker;
        float spearResource;
        int spearStack;
        boolean closed;
        String requestedCombat="";
        Trial(GameTestHelper h){this(h,false);}
        Trial(GameTestHelper h,boolean counterProof){this(h,counterProof,false);}
        Trial(GameTestHelper h,boolean counterProof,boolean shortcutProof){this.h=h;this.counterProof=counterProof;this.shortcutProof=shortcutProof;
            fixture=FormationGameTests.prepare(h,PowerMastery.MASTER);arena=new NativeCombatArena(h,counterProof?1:shortcutProof?2:0);}
        void start(){
            try{
                var p=fixture.player;
                fixture.state().Level=counterProof?18:5;fixture.state().prevLevel=fixture.state().Level;
                PowerProfiles.ensureAwakening(p);
                if(shortcutProof)com.huntersandgates.integration.NativeHunterAccess.learn(p,PowerCatalog.get().abilities().get("shortcut").name());
                net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
                var patch=EpicFightCapabilities.getServerPlayerPatch(p);
                h.assertTrue(patch!=null,"Actual native combat patch required");patch.toEpicFightMode(false);
                // This fixture represents a player who learned the original
                // native Guard skill; production never grants that skill.
                patch.getSkill(SkillSlots.GUARD).setSkill(counterProof?EpicFightSkills.PARRYING.get():EpicFightSkills.GUARD.get());
                patch.setStamina(patch.getMaxStamina());
                arena.prepare();var origin=arena.at(8,2,8);
                p.setPos(origin.getX()+.5,origin.getY(),origin.getZ()+.5);p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                p.setNoGravity(false);p.setOnGround(true);p.doTick();
                // The in-memory transport has no real network connection tick.
                // Drive the original player update once per actual server tick.
                h.onEachTick(()->{
                    try{if(!closed&&!p.isRemoved())p.doTick();}
                    catch(RuntimeException|Error failure){close();throw failure;}
                });
                h.runAfterDelay((counterProof?520:shortcutProof?480:420)-5,()->{
                    if(!closed){close();h.fail("Original native weapon scenario did not finish within its fixture budget");}
                });
                later(1,()->admitWhenTicking(0));
            }catch(RuntimeException|Error failure){close();throw failure;}
        }
        void observeArenaReadiness(){
            new NativeFailureObservation("osteoforge_original_arena_readiness",line->com.mojang.logging.LogUtils.getLogger().info(line)).capture(()->{
                var p=fixture.player;var level=p.serverLevel();var facts=new LinkedHashMap<String,Object>();
                facts.put("tick",level.getGameTime());facts.put("player",p.getUUID().toString());facts.put("position",p.position().toString());
                facts.put("same_native_lookup",level.getEntity(p.getUUID())==p);facts.put("registered",level.getServer().getPlayerList().getPlayer(p.getUUID())==p);
                facts.put("alive",p.isAlive());facts.put("removed",p.isRemoved());facts.put("player_ticks",p.tickCount);
                facts.put("entity_frozen",level.tickRateManager().isEntityFrozen(p));facts.put("entity_ticking",level.isPositionEntityTicking(p.blockPosition()));
                facts.put("distance_ticking",level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(p.chunkPosition().toLong()));
                var chunks=new ArrayList<Object>();var center=p.chunkPosition();
                for(int x=center.x-1;x<=center.x+1;x++)for(int z=center.z-1;z<=center.z+1;z++){
                    long key=ChunkPos.asLong(x,z);chunks.add(Map.of("x",x,"z",z,"loaded",level.getChunkSource().getChunkNow(x,z)!=null,
                            "forced",level.getForcedChunks().contains(key),"distance_ticking",level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(key)));
                }
                facts.put("original_arena_chunks",chunks);return facts;
            });
        }
        void admitWhenTicking(int elapsed){
            var p=fixture.player;
            if(!p.serverLevel().isPositionEntityTicking(p.blockPosition())){
                if(elapsed==80)observeArenaReadiness();
                h.assertTrue(elapsed<80,"The finite native combat arena must become genuinely entity-ticking before payment");
                later(1,()->admitWhenTicking(elapsed+1));return;
            }
            // Keep both original native fields coherent. HunterMana.maximum
            // derives its value from Intelligence, while the original tick
            // regeneration/clamp procedure reads the stored Mana field.
            fixture.state().Mana=HunterMana.maximum(p);fixture.state().MP=fixture.state().Mana;
            paidMana=HunterMana.current(p)-OsteoforgeSkillRules.price(HunterMana.maximum(p));
            HunterAbilityRegistry.cast(p,PowerCatalog.get().abilities().get(OsteoforgeSkillRules.ID).name());
            h.assertTrue(OsteoforgeManifestation.current(p).isPresent()&&HunterMana.current(p)==paidMana,
                    "The level-5 learned native skill pays and creates an actual pending manifestation");
            source=OsteoforgeManifestation.current(p).orElseThrow();
            later(26,()->attack(0));
        }
        void attack(int index){
            var p=fixture.player;var form=OsteoforgeNativeForms.Form.values()[index];
            h.assertTrue(source.manifested()&&source.form().orElse(null)==form&&source.generation()==index+1,
                    "A paid current native "+form+" must be equipped before the real attack");
            var target=enemy(1000);
            if(counterProof&&index==0){masteryProbe=new MasteryProbe(this,target);masteryProbe.start();}
            var origin=arena.at(8,2,8);p.setPos(origin.getX()+.5,origin.getY(),origin.getZ()+.5);
            // Each independently staged strike begins at rest. A fixture teleport
            // does not itself clear the previous native Staff action's momentum.
            p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.fallDistance=0;
            p.setYRot(0);p.setXRot(0);p.setOnGround(true);
            target.setPos(p.getX(),p.getY(),p.getZ()+1.7);
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);patch.setModelYRot(0,true);patch.setAttackTarget(target);
            // Native MultiCollider samples the patch's previous position. Let
            // real native ticks settle this independently staged fixture before
            // requesting its original combo; never retry an already missed hit.
            later(2,()->beginAttack(index,target));
        }
        void beginAttack(int index,LivingEntity target){
            var p=fixture.player;var form=OsteoforgeNativeForms.Form.values()[index];
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            var previous=new net.minecraft.world.phys.Vec3(patch.getXOld(),patch.getYOld(),patch.getZOld());
            h.assertTrue(previous.distanceToSqr(p.position())<.000001,
                    "Native collider history must settle before an independently staged strike: previous="+previous+", current="+p.position());
            var combo=patch.getSkill(SkillSlots.COMBO_ATTACKS);
            h.assertTrue(combo!=null&&combo.hasSkill()&&combo.requestCasting(patch,new CompoundTag()),
                    "Original native combo request must be accepted for "+form);
            requestedCombat="animation="+patch.getServerAnimator().animationPlayer.getRealAnimation()+", owner="+p.position()
                    +", native previous="+previous+", target="+target.position()+", velocity="+p.getDeltaMovement()+", grounded="+p.onGround();
            h.assertTrue(!source.cycle(p,source.getUUID(),source.generation()),
                    "An active native attack cannot be canceled by a form switch");
            observe(index,target,0);
        }
        void observe(int index,LivingEntity target,int elapsed){
            var p=fixture.player;
            if(target.getHealth()==1000||!OsteoforgeNativeSwitchWindow.ready(p)){
                h.assertTrue(elapsed<85,"Native "+source.form()+" combo must actually hit and finish; health="+target.getHealth()
                        +"; request "+requestedCombat+"; now owner="+p.position()+", target="+target.position()+", velocity="+p.getDeltaMovement()
                        +", grounded="+p.onGround()+", animation="+EpicFightCapabilities.getServerPlayerPatch(p).getServerAnimator().animationPlayer.getRealAnimation());
                later(2,()->observe(index,target,elapsed+2));return;
            }
            var form=OsteoforgeNativeForms.Form.values()[index];
            String goal="sans_cert_osteoforge_"+form.name().toLowerCase(Locale.ROOT);
            var earned=PowerProgression.get(p).orElseThrow().families().get("sans").evidence().get(goal);
            if(masteryProbe!=null&&index==0)masteryProbe.result(form,earned,elapsed);
            h.assertTrue(earned!=null&&earned.outcomes()==1&&earned.targets().contains(target.getUUID()),
                    "Actual "+form+" health loss must reach the existing family mastery evidence owner");
            h.assertTrue(HunterMana.current(p)==paidMana&&p.getMainHandItem().getDamageValue()==0,
                    "Native combo retains paid manifestation without extra SLR mana or durability use: actual mana="
                    +HunterMana.current(p)+", paid="+paidMana+", maximum="+HunterMana.maximum(p)
                    +", native Mana field="+fixture.state().Mana+", weapon damage="+p.getMainHandItem().getDamageValue());
            if(index==0){
                var innate=EpicFightCapabilities.getServerPlayerPatch(p).getSkill(SkillSlots.WEAPON_INNATE);
                spearResource=innate.getResource();spearStack=innate.getStack();
                h.assertTrue(spearResource>0||spearStack>0,"The real Agony hit must earn native innate charge");
                if(shortcutProof){shortcut(target);return;}
            }
            cycleAfterAttack(index,target);
        }
        void shortcut(LivingEntity target){
            var p=fixture.player;var origin=p.position();var identity=OsteoforgeManifestation.request(p.getMainHandItem()).orElseThrow();
            var sourceId=source.getUUID();long generation=source.generation();var form=source.form().orElseThrow();
            p.setYRot(0);p.setXRot(0);p.setYHeadRot(0);p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            int price=HunterMana.cost(p,com.huntersandgates.power.PowerAbilities.byId("shortcut").cost());
            h.assertTrue(HunterAbilityRegistry.cast(p,PowerCatalog.get().abilities().get("shortcut").name())
                            &&price>0&&HunterMana.current(p)==paidMana-price
                            &&net.solocraft.api.AbilityCooldowns.isOnCooldown(p,"huntersgates","shortcut")
                            &&p.position().distanceToSqr(origin)>16,
                    "The actual paid native Shortcut crosses the manifestation's original four-block source range");
            paidMana-=price;
            // Observe after real entity ticks; no pure source check is weakened
            // to accept a stale, distant controller between native updates.
            later(3,()->{
                fixture.acknowledgeNativeTeleports();
                var innate=EpicFightCapabilities.getServerPlayerPatch(p).getSkill(SkillSlots.WEAPON_INNATE);
                h.assertTrue(OsteoforgeManifestation.current(p).orElse(null)==source&&source.manifested()
                                &&source.fundedActive()&&source.leaseValid()&&source.getUUID().equals(sourceId)
                                &&source.generation()==generation&&source.form().orElse(null)==form
                                &&OsteoforgeManifestation.request(p.getMainHandItem()).orElseThrow().equals(identity),
                        "Ordinary same-dimension paid travel retains the original funded source, native form, generation and equipped custody");
                h.assertTrue(Float.compare(innate.getResource(),spearResource)==0&&innate.getStack()==spearStack
                                &&HunterMana.current(p)==paidMana&&p.getMainHandItem().getDamageValue()==0,
                        "The real native hit's earned charge survives paid travel without re-manifesting, refill or extra mana/durability use");
                finishGuard(0);
            });
        }
        void cycleAfterAttack(int index,LivingEntity target){
            var p=fixture.player;var form=OsteoforgeNativeForms.Form.values()[index];
            h.assertTrue(source.cycle(p,source.getUUID(),source.generation()),"Finished native attack permits the ordinary safe switch");
            later(18,()->{
                var evidence=PowerProgression.get(p).orElseThrow().families().get("sans").evidence();
                var transition=evidence.get("sans_cert_osteoforge_transition");
                var encounter=evidence.get("sans_cert_osteoforge_encounters");
                h.assertTrue(transition!=null&&transition.outcomes()>=1&&transition.targets().contains(target.getUUID())
                                &&encounter!=null&&encounter.outcomes()>=1&&!encounter.encounters().isEmpty(),
                        "A real restored-generation switch under pressure reaches transition and encounter certificate evidence: form="+form
                                +", transition="+transition+", encounter="+encounter+", expected target="+target.getUUID());
                target.discard();
                if(index<2){attack(index+1);return;}
                h.assertTrue(source.manifested()&&source.form().orElse(null)==OsteoforgeNativeForms.Form.SPEAR&&source.generation()==4,
                        "All original native forms return to the same paid source");
                var innate=EpicFightCapabilities.getServerPlayerPatch(p).getSkill(SkillSlots.WEAPON_INNATE);
                h.assertTrue(Float.compare(innate.getResource(),spearResource)==0&&innate.getStack()==spearStack,
                        "Returning to Agony retains its actually earned native charge, without refill or reset");
                // Original basic Guard supports Eclipse's TACHI category, not
                // Agony's SPEAR. Exercise the real supported native pairing.
                h.assertTrue(source.cycle(p,source.getUUID(),source.generation()),"Idle Agony may cycle toward the native guard form");
                later(18,()->{
                    h.assertTrue(source.cycle(p,source.getUUID(),source.generation()),"Idle Staff may cycle to native Eclipse guard");
                    later(18,this::guard);
                });
            });
        }
        void guard(){
            var p=fixture.player;var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            var attacker=enemy(10000);
            guardAttacker=attacker;
            attacker.setPos(p.getX(),p.getY(),p.getZ()+1.7);
            p.setYRot(0);p.setXRot(0);p.setOnGround(true);patch.setModelYRot(0,true);
            var guard=patch.getSkill(SkillSlots.GUARD);
            if(counterProof)h.assertTrue(SansReactionPreferences.set(p,"counter",true),"Player explicitly enables the earned counter reaction");
            h.assertTrue(guard.requestHold(patch,new CompoundTag())&&patch.isHoldingSkill(guard.getSkill()),
                    "Original learned Guard accepts its ordinary native hold request with Eclipse: skill="+guard.getSkill()
                    +", native executable="+guard.getSkill().canExecute(guard)+", state="+guard.getSkill().isExecutableState(patch)
                    +", stamina="+patch.getStamina()+", inAir="+patch.isInAir()+", entity="+patch.getEntityState());
            h.assertTrue(!source.cycle(p,source.getUUID(),source.generation()),"A native guard hold cannot be canceled by switching form");
            later(2,()->{
                float health=p.getHealth(),stamina=patch.getStamina();
                p.hurt(p.damageSources().mobAttack(attacker),4);
                h.assertTrue(p.getHealth()==health&&patch.getStamina()<stamina,
                        "Original native Guard blocks real incoming health damage and pays its own stamina cost");
                if(counterProof){
                    int price=(int)Math.ceil(HunterMana.maximum(p)*.02);
                    h.assertTrue(HunterMana.current(p)==paidMana-price
                            &&net.solocraft.api.AbilityCooldowns.remainingTicks(p,"huntersgates","sans_skeletal_counter")==160,
                            "Original successful native parry arms exactlyone paid2%counter and160tick native recovery");
                    paidMana-=price;
                }
                var progress=PowerProgression.get(p).orElseThrow().families().get("sans");
                var defended=progress.evidence().get("sans_cert_osteoforge_defense");
                h.assertTrue(defended!=null&&defended.outcomes()==1&&defended.targets().contains(attacker.getUUID()),
                        "Only the original successful native guard contributes paid Osteoforge defense evidence");
                patch.resetHolding();
                finishGuard(0);
            });
        }
        void finishGuard(int elapsed){
            if(!OsteoforgeNativeSwitchWindow.ready(fixture.player)){
                h.assertTrue(elapsed<40,"Native action recovery must end before ordinary dismissal");
                later(2,()->finishGuard(elapsed+2));return;
            }
            if(counterProof&&!counterAttacked){counterAttacked=true;counterAttack(0);return;}
            h.assertTrue(source.dismiss(fixture.player,source.getUUID(),source.generation()),"Native idle dismissal succeeds after actual combat");
            if(shortcutProof)h.assertTrue(source.isRemoved()&&OsteoforgeManifestation.current(fixture.player).isEmpty()
                            &&!OsteoforgeEquipmentEscrow.marked(fixture.player.getMainHandItem()),
                    "The same followed source still performs ordinary native equipment cleanup on dismissal");
            close();h.succeed();
        }
        void counterAttack(int index){
            var p=fixture.player;var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            guardAttacker.setPos(p.getX(),p.getY(),p.getZ()+1.7);p.setYRot(0);p.setXRot(0);p.setOnGround(true);
            patch.setModelYRot(0,true);patch.setAttackTarget(guardAttacker);
            counterProbe=CounterProbe.watch(p);float health=guardAttacker.getHealth();
            h.assertTrue(patch.getSkill(SkillSlots.COMBO_ATTACKS).requestCasting(patch,new CompoundTag()),
                    "Counter uses an ordinary original committed native Eclipse combo");
            observeCounter(index,health,0);
        }
        void observeCounter(int index,float before,int elapsed){
            if(guardAttacker.getHealth()==before||!OsteoforgeNativeSwitchWindow.ready(fixture.player)){
                h.assertTrue(elapsed<80,"Real counter combo must resolve actual health damage and native recovery");
                later(2,()->observeCounter(index,before,elapsed+2));return;
            }
            h.assertTrue(counterProbe.hits>0&&Math.abs(counterProbe.after-counterProbe.before*(index==0?1.25f:1))<.001,
                    "Actual native hit modifier is exactly"+(index==0?"25%once":"zero after consuming its one counter")
                    +"; before="+counterProbe.before+", after="+counterProbe.after);
            counterProbe.close();counterProbe=null;
            h.assertTrue(HunterMana.current(fixture.player)==paidMana,"Native counter combos create no repeat mana charge or refund");
            if(index==0)counterAttack(1);else finishGuard(0);
        }
        void later(int ticks,Runnable action){h.runAfterDelay(ticks,()->{try{action.run();}catch(RuntimeException|Error failure){close();throw failure;}});}
        LivingEntity enemy(float health){
            var target=EntityType.HUSK.create(h.getLevel());h.assertTrue(target!=null,"Original native hostile type is available");
            targets.add(target);
            var at=arena.at(8,2,10);target.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
            h.assertTrue(h.getLevel().addFreshEntity(target),"Actual native hostile is admitted in the loaded combat arena");
            target.setNoAi(true);target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);target.setHealth(health);
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);return target;
        }
        @Override public void close(){
            if(closed)return;closed=true;
            try{
                if(counterProbe!=null)counterProbe.close();
                if(masteryProbe!=null)masteryProbe.close();
                PowerCombat.clear(fixture.player);OsteoforgeEquipmentEscrow.recover(fixture.player);
                targets.forEach(LivingEntity::discard);fixture.close();
            }finally{arena.close();}
        }
    }
    /** Vanilla randomizes GameTest grids across +/-15 million blocks. Pinned
     * Epic Fight casts world translation to float in MultiCollider, losing up
     * to a block there. Native weapon integration therefore uses isolated,
     * deterministic coordinates, with the original colliders and hit distance.
     * Only this fixture's changed blocks and newly forced chunks are released. */
    private static final class NativeCombatArena implements AutoCloseable {
        private record Changed(BlockState before,BlockState placed){}
        final GameTestHelper h;final ServerLevel level;final BlockPos origin;
        final Map<BlockPos,Changed> changed=new LinkedHashMap<>();final Set<Long> forced=new LinkedHashSet<>();
        NativeCombatArena(GameTestHelper h,int slot){this.h=h;level=h.getLevel();origin=new BlockPos(256+slot*64,-60,256);}
        BlockPos at(int x,int y,int z){return origin.offset(x,y,z);}
        void prepare(){
            var center=new ChunkPos(at(8,2,8));
            for(int x=center.x-1;x<=center.x+1;x++)for(int z=center.z-1;z<=center.z+1;z++){
                long key=ChunkPos.asLong(x,z);
                if(!level.getForcedChunks().contains(key)){level.setChunkForced(x,z,true);forced.add(key);}
                level.getChunk(x,z);
            }
            for(int x=5;x<=12;x++)for(int z=5;z<=14;z++)for(int y=1;y<=5;y++){
                var pos=at(x,y,z);var before=level.getBlockState(pos);var placed=(y==1?Blocks.STONE:Blocks.AIR).defaultBlockState();
                if(!before.equals(placed)){
                    h.assertTrue(level.getBlockEntity(pos)==null,"A native combat fixture must not overwrite an existing block entity");
                    changed.put(pos,new Changed(before,placed));level.setBlock(pos,placed,2);
                }
            }
            h.assertTrue(Math.ulp((float)origin.getX())<.001&&Math.ulp((float)origin.getZ())<.001,
                    "Native float matrices retain submillimeter precision throughout this deterministic arena");
            System.getLogger(OsteoforgeCombatGameTests.class.getName()).log(System.Logger.Level.INFO,
                    "Original native weapon collision arena "+origin.toShortString()+"; randomized test grid "+h.absolutePos(BlockPos.ZERO).toShortString());
        }
        @Override public void close(){
            changed.forEach((pos,value)->{if(level.getBlockState(pos).equals(value.placed()))level.setBlock(pos,value.before(),2);});changed.clear();
            for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);forced.clear();
        }
    }
    /** First counter-fixture strike only. Retain real event attribution and the already-read
     * mastery result without calling any authority/validation method again. */
    private static final class MasteryProbe implements AutoCloseable {
        private static final int MAX_EVENTS=32,MAX_BYTES=64*1024;
        final Trial trial;final LivingEntity originalTarget;final long started;
        final List<Map<String,Object>> events=new ArrayList<>();
        final java.util.IdentityHashMap<net.minecraft.world.damagesource.DamageSource,Integer> sources=new java.util.IdentityHashMap<>();
        final java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> incoming=this::incoming;
        final java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre> pre=this::pre;
        final java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post> post=this::post;
        boolean incomingRegistered,preRegistered,postRegistered,closed;int incomingCount,preCount,postCount,dropped,errors;
        Map<String,Object> result;
        MasteryProbe(Trial trial,LivingEntity target){this.trial=trial;originalTarget=target;started=target.level().getGameTime();}
        void start(){
            try{
                var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
                bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST,true,net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class,incoming);incomingRegistered=true;
                bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,false,net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre.class,pre);preRegistered=true;
                bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST,false,net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post.class,post);postRegistered=true;
            }catch(RuntimeException|LinkageError failure){errors++;close();}
        }
        boolean matches(LivingEntity target,net.minecraft.world.damagesource.DamageSource damage){
            return !closed&&(target==originalTarget||damage.getEntity()==trial.fixture.player);
        }
        void incoming(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e){
            if(!matches(e.getEntity(),e.getSource()))return;incomingCount++;
            observe("incoming_lowest",e.getEntity(),e.getSource(),e.getAmount(),e.isCanceled());
        }
        void pre(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre e){
            if(!matches(e.getEntity(),e.getSource()))return;preCount++;
            observe("pre_highest",e.getEntity(),e.getSource(),e.getNewDamage(),null);
        }
        void post(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e){
            if(!matches(e.getEntity(),e.getSource()))return;postCount++;
            observe("post_lowest",e.getEntity(),e.getSource(),e.getNewDamage(),null);
        }
        void observe(String phase,LivingEntity target,net.minecraft.world.damagesource.DamageSource damage,float amount,Boolean canceled){
            if(events.size()>=MAX_EVENTS){dropped++;return;}
            try{
                var owner=trial.fixture.player;var row=new LinkedHashMap<String,Object>();
                row.put("phase",phase);row.put("tick",target.level().getGameTime());row.put("damage",amount);row.put("canceled",canceled);
                row.put("target",target.getUUID().toString());row.put("target_is_original",target==originalTarget);
                row.put("target_type",net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());
                row.put("health",target.getHealth());row.put("absorption",target.getAbsorptionAmount());row.put("iframes",target.invulnerableTime);
                row.put("target_alive",target.isAlive());row.put("target_removed",target.isRemoved());
                row.put("target_position",position(target));row.put("owner_position",position(owner));
                if(!sources.containsKey(damage)&&sources.size()<MAX_EVENTS)sources.put(damage,sources.size()+1);
                row.put("damage_source_identity",sources.get(damage));
                row.put("damage_class",damage.getClass().getName());row.put("damage_type",damage.typeHolder().unwrapKey().map(key->key.location().toString()).orElse("unregistered"));
                row.put("attacker",damage.getEntity()==null?null:damage.getEntity().getUUID().toString());row.put("attacker_is_owner",damage.getEntity()==owner);
                row.put("direct",damage.getDirectEntity()==null?null:damage.getDirectEntity().getUUID().toString());row.put("direct_is_owner",damage.getDirectEntity()==owner);
                row.put("held_item",net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(owner.getMainHandItem().getItem()).toString());row.put("held_damage",owner.getMainHandItem().getDamageValue());
                row.put("source_removed",trial.source.isRemoved());row.put("source_generation",trial.source.generation());
                row.put("epic_fight",damage instanceof yesman.epicfight.world.damagesource.EpicFightDamageSource);
                if(damage instanceof yesman.epicfight.world.damagesource.EpicFightDamageSource nativeDamage){
                    row.put("animation",bounded(String.valueOf(nativeDamage.getAnimation()),256));
                    row.put("used_item",net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(nativeDamage.getUsedItem().getItem()).toString());
                    row.put("used_item_matches_held",net.minecraft.world.item.ItemStack.matches(nativeDamage.getUsedItem(),owner.getMainHandItem()));
                }
                events.add(row);
            }catch(RuntimeException|LinkageError failure){errors++;}
        }
        void result(OsteoforgeNativeForms.Form form,com.huntersandgates.progression.ChallengeProgress earned,int elapsed){
            if(closed)return;
            try{
                result=new LinkedHashMap<>();result.put("form",form.name());result.put("observe_elapsed_ticks",elapsed);
                result.put("earned_present",earned!=null);result.put("outcomes_exactly_one",earned!=null&&earned.outcomes()==1);
                result.put("contains_original_target",earned!=null&&earned.targets().contains(originalTarget.getUUID()));
                if(earned!=null){
                    result.put("outcomes",earned.outcomes());result.put("last_tick",earned.lastTick());
                    result.put("events",earned.events().stream().map(Object::toString).sorted().toList());
                    result.put("targets",earned.targets().stream().map(Object::toString).sorted().toList());
                    result.put("encounters",earned.encounters().stream().map(Object::toString).sorted().toList());result.put("pairs",earned.pairs().stream().sorted().toList());
                }
            }catch(RuntimeException|LinkageError failure){errors++;}
            close();
        }
        @Override public void close(){
            if(closed)return;closed=true;
            try{if(incomingRegistered)net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(incoming);}catch(RuntimeException|LinkageError failure){errors++;}
            try{if(preRegistered)net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(pre);}catch(RuntimeException|LinkageError failure){errors++;}
            try{if(postRegistered)net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(post);}catch(RuntimeException|LinkageError failure){errors++;}
            try{
                var receipt=new LinkedHashMap<String,Object>();receipt.put("schema",1);receipt.put("kind","native_osteoforge_mastery_observation");
                receipt.put("source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"));
                receipt.put("test","skeletalCounterRequiresRealNativeParryAndEmpowersOnlyOneCommittedHit");
                receipt.put("scope","First SPEAR strike only; read-only NeoForge observer points, not a replay of production witness validation or a counter outcome.");
                receipt.put("owner",trial.fixture.player.getUUID().toString());receipt.put("target",originalTarget.getUUID().toString());receipt.put("source",trial.source.getUUID().toString());
                receipt.put("start_tick",started);receipt.put("end_tick",originalTarget.level().getGameTime());
                receipt.put("final_health",originalTarget.getHealth());receipt.put("requested_combat",bounded(trial.requestedCombat,2048));
                receipt.put("mastery_assertion_observed",result!=null);receipt.put("mastery",result);receipt.put("event_limit",MAX_EVENTS);
                receipt.put("incoming_count",incomingCount);receipt.put("pre_count",preCount);receipt.put("post_count",postCount);
                receipt.put("retained_events",events.size());receipt.put("dropped_events",dropped);receipt.put("observer_errors",errors);receipt.put("events",events);
                String json=new com.google.gson.Gson().toJson(receipt);byte[] bytes=(json+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if(bytes.length>MAX_BYTES){unavailable("byte_limit");return;}
                System.getLogger(OsteoforgeCombatGameTests.class.getName()).log(System.Logger.Level.WARNING,"HG_NATIVE_OSTEOFORGE_MASTERY_OBSERVATION "+json);
                String folder=java.nio.file.Path.of("").toAbsolutePath().normalize().getFileName().toString();
                String profile=switch(folder){case "gametest-world"->"full";case "gametest-without-society"->"without-society";default->"other";};
                var file=java.nio.file.Path.of("..","modern-native-evidence",profile+"-osteoforge-mastery-observation.json");
                java.nio.file.Files.createDirectories(file.getParent());java.nio.file.Files.write(file,bytes);
            }catch(java.io.IOException|RuntimeException|LinkageError failure){unavailable(failure.getClass().getSimpleName());}
        }
        static List<Double> position(LivingEntity entity){return List.of(entity.getX(),entity.getY(),entity.getZ());}
        static String bounded(String value,int maximum){return value.length()<=maximum?value:value.substring(0,maximum);}
        static void unavailable(String reason){System.getLogger(OsteoforgeCombatGameTests.class.getName()).log(System.Logger.Level.WARNING,"HG_NATIVE_OSTEOFORGE_MASTERY_OBSERVATION_UNAVAILABLE "+reason);}
    }
    /** Read-only observers around the real native damage callback, never an injected test hit. */
    private static final class CounterProbe implements AutoCloseable {
        static final java.util.Map<java.util.UUID,CounterProbe> WATCHES=new java.util.HashMap<>();
        static boolean registered;
        final java.util.UUID owner;float before,after;int hits;
        yesman.epicfight.api.event.types.entity.DealDamageEvent.Pre event;
        CounterProbe(java.util.UUID owner){this.owner=owner;}
        static CounterProbe watch(net.minecraft.server.level.ServerPlayer p){
            if(!registered){
                var hook=yesman.epicfight.api.event.EpicFightEventHooks.Entity.DELIVER_DAMAGE_PRE;
                hook.registerEvent(e->{var probe=WATCHES.get(e.getEntityPatch().getOriginal().getUUID());
                    if(probe!=null&&probe.hits==0){probe.event=e;probe.before=e.getModifiedDamage();}},"huntersgates:counter_fixture_before",-999);
                hook.registerEvent(e->{var probe=WATCHES.get(e.getEntityPatch().getOriginal().getUUID());
                    if(probe!=null&&probe.event==e&&probe.hits==0){probe.after=e.getModifiedDamage();probe.hits++;}},"huntersgates:counter_fixture_after",-1001);
                registered=true;
            }
            var probe=new CounterProbe(p.getUUID());WATCHES.put(p.getUUID(),probe);return probe;
        }
        @Override public void close(){WATCHES.remove(owner,this);}
    }
}
