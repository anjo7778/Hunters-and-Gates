package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerProgression;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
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
    private static final class Trial implements AutoCloseable {
        final GameTestHelper h;
        final TestHunters fixture;
        final List<LivingEntity> targets=new ArrayList<>();
        OsteoforgeManifestation source;
        double paidMana;
        final boolean counterProof;
        boolean counterAttacked;
        CounterProbe counterProbe;
        LivingEntity guardAttacker;
        float spearResource;
        int spearStack;
        boolean closed;
        Trial(GameTestHelper h){this(h,false);}
        Trial(GameTestHelper h,boolean counterProof){this.h=h;this.counterProof=counterProof;fixture=FormationGameTests.prepare(h,PowerMastery.MASTER);}
        void start(){
            try{
                var p=fixture.player;
                fixture.state().Level=counterProof?18:5;fixture.state().prevLevel=fixture.state().Level;
                PowerProfiles.ensureAwakening(p);
                net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
                var patch=EpicFightCapabilities.getServerPlayerPatch(p);
                h.assertTrue(patch!=null,"Actual native combat patch required");patch.toEpicFightMode(false);
                // This fixture represents a player who learned the original
                // native Guard skill; production never grants that skill.
                patch.getSkill(SkillSlots.GUARD).setSkill(counterProof?EpicFightSkills.PARRYING.get():EpicFightSkills.GUARD.get());
                patch.setStamina(patch.getMaxStamina());
                for(int x=5;x<=12;x++)for(int z=5;z<=14;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
                p.setNoGravity(false);p.setOnGround(true);p.doTick();
                // The in-memory transport has no real network connection tick.
                // Drive the original player update once per actual server tick.
                h.onEachTick(()->{if(!closed&&!p.isRemoved())p.doTick();});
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
            }catch(RuntimeException|Error failure){close();throw failure;}
        }
        void attack(int index){
            var p=fixture.player;var form=OsteoforgeNativeForms.Form.values()[index];
            h.assertTrue(source.manifested()&&source.form().orElse(null)==form&&source.generation()==index+1,
                    "A paid current native "+form+" must be equipped before the real attack");
            var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,10));targets.add(target);
            target.setNoGravity(true);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);target.setHealth(1000);
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            var origin=h.absolutePos(new BlockPos(8,2,8));p.setPos(origin.getX()+.5,origin.getY(),origin.getZ()+.5);
            p.setYRot(0);p.setXRot(0);p.setOnGround(true);
            target.setPos(p.getX(),p.getY(),p.getZ()+1.7);
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);patch.setModelYRot(0,true);patch.setAttackTarget(target);
            var combo=patch.getSkill(SkillSlots.COMBO_ATTACKS);
            h.assertTrue(combo!=null&&combo.hasSkill()&&combo.requestCasting(patch,new CompoundTag()),
                    "Original native combo request must be accepted for "+form);
            h.assertTrue(!source.cycle(p,source.getUUID(),source.generation()),
                    "An active native attack cannot be canceled by a form switch");
            observe(index,target,0);
        }
        void observe(int index,LivingEntity target,int elapsed){
            var p=fixture.player;
            if(target.getHealth()==1000||!OsteoforgeNativeSwitchWindow.ready(p)){
                h.assertTrue(elapsed<85,"Native "+source.form()+" combo must actually hit and finish; health="+target.getHealth());
                later(2,()->observe(index,target,elapsed+2));return;
            }
            var form=OsteoforgeNativeForms.Form.values()[index];
            String goal="sans_cert_osteoforge_"+form.name().toLowerCase(Locale.ROOT);
            var earned=PowerProgression.get(p).orElseThrow().families().get("sans").evidence().get(goal);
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
            }
            h.assertTrue(source.cycle(p,source.getUUID(),source.generation()),"Finished native attack permits the ordinary safe switch");
            later(18,()->{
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
            var attacker=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,10));targets.add(attacker);
            guardAttacker=attacker;
            attacker.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000);attacker.setHealth(10000);
            attacker.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            attacker.setNoGravity(true);attacker.setPos(p.getX(),p.getY(),p.getZ()+1.7);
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
                h.assertTrue(elapsed<40,"Native block recovery must end before ordinary dismissal");
                later(2,()->finishGuard(elapsed+2));return;
            }
            if(counterProof&&!counterAttacked){counterAttacked=true;counterAttack(0);return;}
            h.assertTrue(source.dismiss(fixture.player,source.getUUID(),source.generation()),"Native idle dismissal succeeds after actual combat");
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
        @Override public void close(){
            if(closed)return;closed=true;
            if(counterProbe!=null)counterProbe.close();
            PowerCombat.clear(fixture.player);OsteoforgeEquipmentEscrow.recover(fixture.player);
            targets.forEach(LivingEntity::discard);fixture.close();
        }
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
