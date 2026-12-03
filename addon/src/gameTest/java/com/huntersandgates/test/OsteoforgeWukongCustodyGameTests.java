package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.gamerule.EpicFightGameRules;

/** Paid item custody against actual optional native containers. Seeded Focus is
 * a restoration fixture; the combat suite independently proves earning charge. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class OsteoforgeWukongCustodyGameTests {
    @GameTest(template="formation_arena",batch="osteoforge_wukong",setupTicks=4,timeoutTicks=420)
    public static void everyNativeStaffStanceReturnsWithElapsedFocusAndOriginalDodge(GameTestHelper h){new Trial(h,false).start();}

    @GameTest(template="formation_arena",batch="osteoforge_wukong",setupTicks=4,timeoutTicks=230)
    public static void changedExternalDodgeRollsBackNativeEquipmentWithoutResourceGain(GameTestHelper h){new Trial(h,true).start();}

    private static final class Trial implements AutoCloseable {
        final GameTestHelper h;
        final TestHunters fixture;
        final boolean rollbackProof;
        final ItemStack original=new ItemStack(Items.DIAMOND_SWORD);
        OsteoforgeManifestation source;
        double paidMana;
        boolean closed;
        Trial(GameTestHelper h,boolean rollbackProof){
            this.h=h;this.rollbackProof=rollbackProof;fixture=FormationGameTests.prepare(h,PowerMastery.BEGINNER);
        }
        void start(){
            try{
                var p=fixture.player;var patch=patch();
                fixture.state().Level=5;fixture.state().prevLevel=5;PowerProfiles.ensureAwakening(p);
                net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
                patch.toEpicFightMode(false);patch.getSkill(SkillSlots.DODGE).setSkill(EpicFightSkills.ROLL.get());
                h.setBlock(new BlockPos(8,1,8),Blocks.STONE);p.setNoGravity(false);p.setOnGround(true);
                original.setDamageValue(37);p.getInventory().setItem(p.getInventory().selected,original.copy());p.doTick();
                h.onEachTick(()->{if(!closed&&!p.isRemoved())p.doTick();});
                fixture.state().Mana=HunterMana.maximum(p);fixture.state().MP=fixture.state().Mana;
                paidMana=HunterMana.current(p)-OsteoforgeSkillRules.price(HunterMana.maximum(p));
                HunterAbilityRegistry.cast(p,PowerCatalog.get().abilities().get(OsteoforgeSkillRules.ID).name());
                source=OsteoforgeManifestation.current(p).orElseThrow();
                h.assertTrue(HunterMana.current(p)==paidMana,"Actual native cast pays once before any provider handoff");
                later(26,()->{
                    check(OsteoforgeNativeForms.Form.SPEAR,1);
                    boolean present=ModList.get().getModContainerById("wukong").filter(mod->
                            OsteoforgeNativeForms.WUKONG_STAFF_VERSION.equals(mod.getModInfo().getVersion().toString())).isPresent();
                    h.assertTrue(source.staffProvider()==(present?OsteoforgeSwitchLedger.StaffProvider.JINGUBANG:
                            OsteoforgeSwitchLedger.StaffProvider.WOM),"Admission pins only the reviewed version, with absent-provider fallback");
                    if(!present){cycle(()->{check(OsteoforgeNativeForms.Form.STAFF,2);finish();});return;}
                    cycle(()->{check(OsteoforgeNativeForms.Form.STAFF,2);exercise(0);});
                });
            }catch(RuntimeException|Error failure){close();throw failure;}
        }
        void exercise(int index){
            var p=fixture.player;
            OsteoforgeWukongState.Stance stance=OsteoforgeWukongState.Stance.values()[index];
            select(p,stance);
            var inspected=OsteoforgeWukongCandidate.inspectHeld(p);
            h.assertTrue(inspected.matchesNativeProvider(),"Original stance/category/combo must match after native request: "+inspected.reason());
            h.assertTrue(patch().getSkill(SkillSlots.DODGE).getSkill().getRegistryName().toString().equals("wukong:dodge"),
                    "The provider temporarily owns its native staff dodge");
            var slot=patch().getSkill(SkillSlots.WEAPON_INNATE);
            slot.setStack(4);slot.setResource(slot.getMaxResource()*.25F);slot.setReplaceCooldown(0);
            key(slot,stance.decayKey(),index==3?18:120);
            key(slot,"wukong:last_stack",4);
            if(stance==OsteoforgeWukongState.Stance.THRUST)key(slot,"wukong:thrust_last_stack",4);
            var dodge=patch().getSkill(SkillSlots.DODGE);
            key(dodge,"wukong:count",2);key(dodge,"wukong:reset_timer",40);
            var state=OsteoforgeWukongSnapshot.capture(p);
            h.assertTrue(state.state().isPresent()&&state.state().get().stance()==stance
                            &&state.state().get().previousDodge().equals("epicfight:roll"),
                    "Actual four-slot native state includes original dodge lease: "+state.reason());
            if(index==0){
                var actual=p.getMainHandItem();var data=actual.get(DataComponents.CUSTOM_DATA).copyTag();
                var originalData=data.copy();data.putInt("wukong_has_effect_timer",2);data.putBoolean("playing_wk_charged",true);
                actual.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
                h.assertTrue(source.manifested(),"Original transient staff rendering fields do not invalidate exact paid item custody");
                actual.set(DataComponents.CUSTOM_DATA,CustomData.of(originalData));
            }
            cycle(()->{
                check(OsteoforgeNativeForms.Form.ECLIPSE,source.generation());
                h.assertTrue(patch().getSkill(SkillSlots.DODGE).getSkill()==EpicFightSkills.ROLL.get(),
                        "Leaving JinGuBang synchronously restores the original learned native dodge");
                var saved=dormantStaff(source);
                var captured=OsteoforgeWukongState.decode(saved.payload(),p.getUUID()).orElseThrow();
                h.assertTrue(captured.stance()==stance,"Dormant ledger stores the actual selected native stance");
                cycle(()->{
                    check(OsteoforgeNativeForms.Form.SPEAR,source.generation());
                    if(rollbackProof){failReturn(saved);return;}
                    cycle(()->{
                        check(OsteoforgeNativeForms.Form.STAFF,source.generation());
                        var actual=OsteoforgeWukongSnapshot.capture(p).state().orElseThrow();
                        var projected=OsteoforgeWukongProjection.project(captured,p.serverLevel().getGameTime(),rules()).orElseThrow();
                        h.assertTrue(actual.equals(projected),"Actual native return must exactly equal elapsed four-slot projection for "+stance
                                +"; actual="+actual+", projected="+projected);
                        h.assertTrue(actual.innate().stack()<=captured.innate().stack()
                                        &&actual.previousDodge().equals(captured.previousDodge()),
                                "Dormant staff cannot gain Focus or replace the player's original dodge identity");
                        if(index==3)finish();else exercise(index+1);
                    });
                });
            });
        }
        void failReturn(OsteoforgeSwitchLedger.Snapshot saved){
            var p=fixture.player;var innate=patch().getSkill(SkillSlots.WEAPON_INNATE);
            innate.setStack(1);innate.setResource(innate.getMaxResource()*.25F);
            var wanted=OsteoforgeNativeSnapshot.capture(p,OsteoforgeNativeForms.Form.SPEAR).orElseThrow().snapshot();
            // The player legitimately changes their learned ordinary dodge while Staff is dormant.
            patch().getSkill(SkillSlots.DODGE).setSkill(EpicFightSkills.STEP.get());
            long generation=source.generation();var item=p.getMainHandItem().copy();
            h.assertTrue(source.cycle(p,source.getUUID(),generation),"Request enters the ordinary paid morph window");
            later(20,()->{
                check(OsteoforgeNativeForms.Form.SPEAR,generation);
                var restored=OsteoforgeNativeSnapshot.capture(p,OsteoforgeNativeForms.Form.SPEAR).orElseThrow().snapshot();
                h.assertTrue(ItemStack.matches(item,p.getMainHandItem())&&Arrays.equals(wanted.payload(),restored.payload())
                                &&patch().getSkill(SkillSlots.DODGE).getSkill()==EpicFightSkills.STEP.get()
                                &&dormantStaff(source).equals(saved),
                        "A changed external dodge rejects saved staff custody and exactly rolls back Agony, its charge, generation and the external dodge");
                patch().getSkill(SkillSlots.DODGE).setSkill(EpicFightSkills.ROLL.get());
                cycle(()->{
                    check(OsteoforgeNativeForms.Form.STAFF,generation+1);
                    // A different provider takes the slot while Staff is active,
                    // before Wukong's next native tick can reconcile its lease.
                    patch().getSkill(SkillSlots.DODGE).setSkill(EpicFightSkills.STEP.get());
                    PowerCombat.clear(p);
                    h.assertTrue(source.isRemoved()&&ItemStack.matches(original,p.getMainHandItem())
                                    &&!p.hasData(OsteoforgeEquipmentEscrow.STATE)
                                    &&patch().getSkill(SkillSlots.DODGE).getSkill()==EpicFightSkills.STEP.get()
                                    &&HunterMana.current(p)==paidMana,
                            "Forced active-staff cleanup preserves the external dodge owner while returning the exact displaced item");
                    close();h.succeed();
                });
            });
        }
        void check(OsteoforgeNativeForms.Form form,long generation){
            h.assertTrue(source.manifested()&&source.form().orElse(null)==form&&source.generation()==generation,
                    "Paid native source must hold "+form+" at generation "+generation+"; actual="+source.form()+"/"+source.generation());
            h.assertTrue(HunterMana.current(fixture.player)==paidMana,"Neither native form changes, rollback nor idle time alter paid SLR mana");
        }
        void cycle(Runnable next){
            long generation=source.generation();
            h.assertTrue(source.cycle(fixture.player,source.getUUID(),generation),"Idle native form admits the next paid handoff");
            later(20,()->{
                h.assertTrue(source.generation()==generation+1,"Native handoff must actually commit a new generation; form="+source.form());
                next.run();
            });
        }
        void finish(){
            var p=fixture.player;
            h.assertTrue(source.dismiss(p,source.getUUID(),source.generation()),"Safe native dismissal retires the paid source");
            h.assertTrue(ItemStack.matches(original,p.getMainHandItem())&&!p.hasData(OsteoforgeEquipmentEscrow.STATE)
                            &&patch().getSkill(SkillSlots.DODGE).getSkill()==EpicFightSkills.ROLL.get()
                            &&HunterMana.current(p)==paidMana,
                    "Dismissal returns the exact displaced item and original dodge with no resource refund");
            close();h.succeed();
        }
        ServerPlayerPatch patch(){return EpicFightCapabilities.getServerPlayerPatch(fixture.player);}
        OsteoforgeWukongProjection.Rules rules(){
            try{
                var method=Class.forName("com.p1nero.wukong.epicfight.skill.custom.wukong.StaffPassive")
                        .getMethod("custodyChargingSpeed",ServerPlayerPatch.class);
                return new OsteoforgeWukongProjection.Rules((Float)method.invoke(null,patch()),
                        patch().getSkill(SkillSlots.WEAPON_INNATE).getSkill().getMaxStack(),
                        EpicFightGameRules.SKILL_REPLACE_COOLDOWN.getRuleValue(fixture.player.serverLevel()));
            }catch(ReflectiveOperationException error){throw new AssertionError(error);}
        }
        void later(int ticks,Runnable action){h.runAfterDelay(ticks,()->{try{action.run();}catch(RuntimeException|Error failure){close();throw failure;}});}
        @Override public void close(){
            if(closed)return;closed=true;PowerCombat.clear(fixture.player);OsteoforgeEquipmentEscrow.recover(fixture.player);fixture.close();
        }
    }
    private static void select(ServerPlayer player,OsteoforgeWukongState.Stance stance){
        int index=switch(stance){case SMASH->0;case THRUST->1;case PILLAR->2;case GREATSAGE->3;};
        try{
            var type=Class.forName("com.p1nero.wukong.epicfight.skill.custom.wukong.UpdateWeaponInnatePacket");
            type.getMethod("execute",Player.class).invoke(type.getConstructor(int.class).newInstance(index),player);
        }catch(ReflectiveOperationException error){throw new AssertionError(error);}
    }
    private static void key(SkillContainer slot,String id,Object value){
        var holder=slot.getDataManager().keySet().stream().filter(key->key.unwrapKey().orElseThrow().location().toString().equals(id))
                .findFirst().orElseThrow();slot.getDataManager().setDataRawtype(holder,value);
    }
    /** Read-only observation of the immutable envelope at the actual handoff tick,
     * avoiding test estimates about entity-update ordering. No ledger state is changed. */
    @SuppressWarnings("unchecked")
    private static OsteoforgeSwitchLedger.Snapshot dormantStaff(OsteoforgeManifestation source){
        try{
            var ledger=OsteoforgeManifestation.class.getDeclaredField("ledger");ledger.setAccessible(true);
            var dormant=OsteoforgeSwitchLedger.class.getDeclaredField("dormant");dormant.setAccessible(true);
            return ((Map<OsteoforgeSwitchLedger.Form,OsteoforgeSwitchLedger.Snapshot>)dormant.get(ledger.get(source)))
                    .get(OsteoforgeSwitchLedger.Form.STAFF);
        }catch(ReflectiveOperationException error){throw new AssertionError(error);}
    }
}
