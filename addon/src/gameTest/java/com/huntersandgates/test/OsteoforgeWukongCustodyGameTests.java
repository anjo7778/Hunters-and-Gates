package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import java.util.Arrays;
import java.util.Map;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import yesman.epicfight.network.EpicFightServerBoundPayloadHandler;
import yesman.epicfight.network.client.CPHandleSkillData;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.SkillDataKey;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.gamerule.EpicFightGameRules;

/** Paid item custody against actual optional native containers. The stance
 * matrix seeds restoration state; the charged-release case earns its own Focus
 * through the original native input and skill lifecycle. Each case owns a
 * separate batch because its actual Judgment claim is exclusive; independent
 * bookkeeping fixtures must not compete for one world's same native identity. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class OsteoforgeWukongCustodyGameTests {
    @GameTest(template="formation_arena",batch="class_job_osteoforge_wukong_stances",setupTicks=4,timeoutTicks=420)
    public static void everyNativeStaffStanceReturnsWithElapsedFocusAndOriginalDodge(GameTestHelper h){new Trial(h,false).start();}

    @GameTest(template="formation_arena",batch="class_job_osteoforge_wukong_rollback",setupTicks=4,timeoutTicks=230)
    public static void changedExternalDodgeRollsBackNativeEquipmentWithoutResourceGain(GameTestHelper h){new Trial(h,true).start();}

    @GameTest(template="formation_arena",batch="class_job_osteoforge_wukong_charged",setupTicks=4,timeoutTicks=650)
    public static void chargedGreatSageReturnsWithOriginalNativeBookkeeping(GameTestHelper h){new Trial(h,false,true).start();}

    private static final class Trial implements AutoCloseable {
        final GameTestHelper h;
        final TestHunters fixture;
        final boolean rollbackProof,chargedProof;
        final ItemStack original=new ItemStack(Items.DIAMOND_SWORD);
        OsteoforgeManifestation source;
        double paidMana;
        boolean closed,chargedAnimationSeen;
        Trial(GameTestHelper h,boolean rollbackProof){this(h,rollbackProof,false);}
        Trial(GameTestHelper h,boolean rollbackProof,boolean chargedProof){
            this.h=h;this.rollbackProof=rollbackProof;this.chargedProof=chargedProof;
            fixture=FormationGameTests.prepare(h,PowerMastery.BEGINNER);
        }
        void start(){
            try{
                var p=fixture.player;var patch=patch();
                fixture.qualifyJob(h,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_MANIFESTATION);
                fixture.loadEmptyArchivedJobResearch(h);
                fixture.state().Level=40;fixture.state().prevLevel=40;PowerProfiles.ensureAwakening(p);
                net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
                patch.toEpicFightMode(false);patch.getSkill(SkillSlots.DODGE).setSkill(EpicFightSkills.ROLL.get());
                h.setBlock(new BlockPos(8,1,8),Blocks.STONE);p.setNoGravity(false);p.setOnGround(true);
                original.setDamageValue(37);p.getInventory().setItem(p.getInventory().selected,original.copy());p.doTick();
                h.onEachTick(()->{if(!closed&&!p.isRemoved())p.doTick();});
                if(chargedProof)later(630,()->{
                    if(!closed){close();h.fail("The actual charged-release custody scenario exceeded its finite tick budget");}
                });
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
                    cycle(()->{
                        check(OsteoforgeNativeForms.Form.STAFF,2);
                        if(chargedProof)chargeGreatSage();else exercise(0);
                    });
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
        void chargeGreatSage(){
            var p=fixture.player;
            select(p,OsteoforgeWukongState.Stance.GREATSAGE);
            var slot=patch().getSkill(SkillSlots.WEAPON_INNATE);
            h.assertTrue(slot.getSkill().getRegistryName().toString().equals("wukong:greatsage_heavy_attack")
                            &&slot.getStack()==0&&slot.getResource()==0&&!flag(slot,"wukong:protect_next_fall"),
                    "A fresh original Great Sage innate starts with no Focus or release bookkeeping");
            // Only the physical hold bit enters through Epic Fight's real wire
            // codec/handler. Never grant Focus, force charge or set protection.
            heavyInput(h,p,true);
            h.assertTrue(slot.requestCasting(patch(),new CompoundTag()),
                    "The original native Great Sage request must admit the held heavy input");
            later(1,()->awaitEarnedFocus(0));
        }
        void awaitEarnedFocus(int elapsed){
            check(OsteoforgeNativeForms.Form.STAFF,2);
            var slot=patch().getSkill(SkillSlots.WEAPON_INNATE);
            if(slot.getStack()<4){
                h.assertTrue(elapsed<400,"Original native charge must earn four Focus within its configured budget; "
                        +"stack="+slot.getStack()+", resource="+slot.getResource()
                        +", pressing="+flag(slot,"wukong:key_pressing")+", charging="+flag(slot,"wukong:is_charging"));
                later(1,()->awaitEarnedFocus(elapsed+1));return;
            }
            h.assertTrue(flag(slot,"wukong:key_pressing")&&flag(slot,"wukong:is_charging"),
                    "Four Focus must be earned while the original held-input charge remains active");
            heavyInput(h,fixture.player,false);
            later(1,()->awaitChargedIdle(0));
        }
        void awaitChargedIdle(int elapsed){
            check(OsteoforgeNativeForms.Form.STAFF,2);
            var p=fixture.player;var slot=patch().getSkill(SkillSlots.WEAPON_INNATE);
            var animation=patch().getServerAnimator().animationPlayer.getRealAnimation().registryName();
            chargedAnimationSeen|=animation!=null&&animation.toString().equals("wukong:biped/greatsage/xuli4");
            var custom=p.getMainHandItem().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
            var inspection=OsteoforgeWukongSnapshot.capture(p);
            if(!OsteoforgeNativeSwitchWindow.ready(p)||inspection.state().isEmpty()
                    ||custom.getInt("wukong_has_effect_timer")!=0||custom.getBoolean("playing_wk_charged")){
                h.assertTrue(elapsed<150,"Original charged animation must reach its genuine idle handoff: "
                        +inspection.reason()+", animation="+animation+", item="+custom);
                later(1,()->awaitChargedIdle(elapsed+1));return;
            }
            var released=inspection.state().orElseThrow();
            h.assertTrue(chargedAnimationSeen&&slot.getStack()==0&&slot.getResource()>0&&slot.getResource()<=1
                            &&flag(slot,"wukong:protect_next_fall"),
                    "The actual four-Focus charged attack spends its Focus and leaves the original inert Great Sage byte true");
            h.assertTrue(OsteoforgeWukongProjection.project(released,released.capturedTick(),rules())
                            .filter(released::equals).isPresent(),
                    "The genuine released native state must admit byte-identical custody without clearing its bookkeeping");
            cycle(()->{
                check(OsteoforgeNativeForms.Form.ECLIPSE,3);
                h.assertTrue(patch().getSkill(SkillSlots.DODGE).getSkill()==EpicFightSkills.ROLL.get(),
                        "Charged staff departure returns the original dodge");
                var saved=dormantStaff(source);
                var captured=OsteoforgeWukongState.decode(saved.payload(),p.getUUID()).orElseThrow();
                h.assertTrue(captured.stance()==OsteoforgeWukongState.Stance.GREATSAGE
                                &&captured.innate().key("wukong:protect_next_fall").orElseThrow().data()[0]==1,
                        "The actual handoff stores the unchanged Great Sage release byte");
                cycle(()->{
                    check(OsteoforgeNativeForms.Form.SPEAR,4);
                    cycle(()->{
                        check(OsteoforgeNativeForms.Form.STAFF,5);
                        var actual=OsteoforgeWukongSnapshot.capture(p).state().orElseThrow();
                        var projected=OsteoforgeWukongProjection.project(captured,p.serverLevel().getGameTime(),rules()).orElseThrow();
                        h.assertTrue(actual.capturedTick()>captured.capturedTick()&&actual.equals(projected)
                                        &&actual.innate().key("wukong:protect_next_fall").orElseThrow().data()[0]==1
                                        &&actual.innate().stack()==captured.innate().stack()
                                        &&actual.innate().resource()<=captured.innate().resource(),
                                "Returning after real elapsed time restores all original native slots and the inert byte without gaining Focus");
                        var before=patch().getSkill(SkillSlots.WEAPON_INNATE);
                        int stack=before.getStack();float resource=before.getResource();
                        select(p,OsteoforgeWukongState.Stance.SMASH);
                        var smash=patch().getSkill(SkillSlots.WEAPON_INNATE);
                        h.assertTrue(smash.getSkill().getRegistryName().toString().equals("wukong:smash_heavy_attack")
                                        &&!flag(smash,"wukong:protect_next_fall")
                                        &&smash.getStack()==stack&&Float.compare(smash.getResource(),resource)==0,
                                "The native stance switch keeps Focus but cannot transfer Great Sage bookkeeping into Smash fall protection");
                        finish();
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
    private static boolean flag(SkillContainer slot,String id){
        return slot.getDataManager().keySet().stream()
                .filter(key->key.unwrapKey().orElseThrow().location().toString().equals(id))
                .anyMatch(key->Boolean.TRUE.equals(slot.getDataManager().getRawDataValue(key)));
    }
    @SuppressWarnings("unchecked")
    private static void heavyInput(GameTestHelper h,ServerPlayer player,boolean pressing){
        var slot=EpicFightCapabilities.getServerPlayerPatch(player).getSkill(SkillSlots.WEAPON_INNATE);
        var key=slot.getDataManager().keySet().stream()
                .filter(value->value.unwrapKey().orElseThrow().location().toString().equals("wukong:key_pressing"))
                .findFirst().orElseThrow();
        var context=(IPayloadContext)java.lang.reflect.Proxy.newProxyInstance(
                OsteoforgeWukongCustodyGameTests.class.getClassLoader(),new Class<?>[]{IPayloadContext.class},
                (proxy,method,args)->{
                    if(method.getName().equals("player"))return player;
                    throw new AssertionError("Unexpected original input fixture method: "+method.getName());
                });
        var packet=new CPHandleSkillData(SkillSlots.WEAPON_INNATE,key);
        var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),player.registryAccess());
        CPHandleSkillData decoded=null;
        try{
            ((SkillDataKey<Boolean>)key.value()).encode(packet.buffer(),pressing);
            CPHandleSkillData.STREAM_CODEC.encode(wire,packet);
            decoded=CPHandleSkillData.STREAM_CODEC.decode(wire);
            h.assertTrue(!wire.isReadable()&&decoded.buffer().readableBytes()==256,
                    "The original physical input must use the pinned native codec and its actual padded buffer");
            EpicFightServerBoundPayloadHandler.handleSkillData(decoded,context);
            h.assertTrue(decoded.buffer().readerIndex()==1&&flag(slot,"wukong:key_pressing")==pressing,
                    "The actual native input guard and handler must consume the original hold/release");
        }finally{
            if(decoded!=null)decoded.buffer().release();
            wire.release();packet.buffer().release();
        }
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
