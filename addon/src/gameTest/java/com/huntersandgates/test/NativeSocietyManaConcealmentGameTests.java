package com.huntersandgates.test;

import com.huntersandgates.evolution.combat.ManaConcealmentRules;
import com.huntersandgates.phone.*;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import java.util.ArrayList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import static com.huntersandgates.test.NativeManaConcealmentGameTests.*;
import static com.huntersandgates.test.NativeSupernaturalCombatGameTests.PolicyScope;

/** Optional native Society owns public registrations and managed NPC fatigue. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyManaConcealmentGameTests {
    private NativeSocietyManaConcealmentGameTests() {}

    @GameTest(template="formation_arena",batch="huntersgates_mana_concealment_scanner",setupTicks=4,timeoutTicks=70)
    public static void paidConcealmentChangesOnlyConsentedPhysicalReadingsAndPreservesPublicRegistration(GameTestHelper h) {
        var data=SocietyServices.nativeData(h.getLevel().getServer());var carrier=(SocietyServicesCarrier)(Object)data;
        var previous=carrier.hg$getServices();var quarantine=carrier.hg$getQuarantinedServices();var services=new SocietyServicesState();
        try(var scope=new PolicyScope(h,true);var actor=prepare(h,"nen",PowerMastery.INTERMEDIATE,8,8);
            var viewer=prepare(h,"telepathy",PowerMastery.BEGINNER,8,12)) {
            carrier.hg$setServices(services);carrier.hg$setQuarantinedServices(null);actor.state().combatmode=true;
            long cycle=Math.max(0,data.getSimulationCycle());
            services.civic().observe(actor.player.getUUID(),true,"Public Nen Hunter",0,"E",CivicState.LicenseStatus.ACTIVE,cycle);
            String noConsent=DeviceSociety.scan(viewer.player,actor.player);
            h.assertTrue(noConsent.contains("Registered E (ACTIVE)")&&noConsent.contains("mana unmeasured"),
                    "An actual public registration alone grants no private mana disclosure");
            var phone=new ItemStack(PhoneItems.SMARTPHONE.get());actor.player.setItemSlot(EquipmentSlot.MAINHAND,phone);
            phone.getItem().use(actor.player.level(),actor.player,InteractionHand.MAIN_HAND);
            h.assertTrue(SmartphoneItem.ownedBy(phone,actor.player),"Actual first held-item use binds the phone to its original player");
            var settings=PhonePreferencesService.open(actor.player);
            var changed=PhonePreferencesService.apply(actor.player,new PhoneNetwork.PreferencesRequest(settings.token(),false,PhonePreferences.DEFAULT_MASK|PhonePreferences.SHARE_MANA));
            h.assertTrue(changed.preferences().available()&&changed.preferences().settings().sharesMana(),"The original owner-bound one-use preference request explicitly permits physical measurement");
            var registration=services.civic().registration(actor.player.getUUID());double maximum=HunterMana.maximum(actor.player);
            String before=DeviceSociety.scan(viewer.player,actor.player);
            h.assertTrue(before.contains("Mana signal saturated"),"The actual consenting native mana exceeds its disclosed E-rank calibration before concealment");
            var receipts=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(actor.player,40,receipts::add).orElseThrow()) {
                paid(h,actor,receipts);double mana=HunterMana.current(actor.player);String veiled=DeviceSociety.scan(viewer.player,actor.player);
                h.assertTrue(veiled.contains("Mana signal faint")&&veiled.contains("Registered E (ACTIVE)")
                        &&services.civic().registration(actor.player.getUUID()).equals(registration)
                        &&HunterMana.current(actor.player)==mana&&HunterMana.maximum(actor.player)==maximum,
                        "The paid veil reduces only the consenting physical signal, preserving exact original resources, maximum and public registration");
                settings=PhonePreferencesService.open(actor.player);
                PhonePreferencesService.apply(actor.player,new PhoneNetwork.PreferencesRequest(settings.token(),false,PhonePreferences.DEFAULT_MASK));
                h.assertTrue(DeviceSociety.scan(viewer.player,actor.player).contains("mana unmeasured")&&PowerRuntime.manaVeiled(actor.player),
                        "Revoking disclosure closes the private measurement while the separately paid veil retains its original lifetime");
                services.civic().conceal(actor.player.getUUID(),true);
                h.assertTrue(DeviceSociety.scan(viewer.player,actor.player).equals("Hunter scanner · No readable public registration."),
                        "The original concealed registration denies both identity and mana disclosure without inspecting a hidden ceiling");
            }finally{PowerCombat.clear(actor.player);PowerCombat.clear(viewer.player);}
        }finally{carrier.hg$setServices(previous);carrier.hg$setQuarantinedServices(quarantine);data.setDirty();}
        h.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_mana_concealment_native_npc",timeoutTicks=70)
    public static void originalManagedAiPaysFatigueForAnObservedThreatAndCannotBorrowItsOldConcealment(GameTestHelper h) {
        try(var scope=new PolicyScope(h,true);var f=new ManagedFamilyFixture(h,PowerFamily.fromId("nen").orElseThrow())) {
            // Controlled initial observable mark, not a claimed outcome of the new skill.
            // This test qualifies the original AI reaction and payment; the separate
            // opposing-player trial qualifies actual sensing and its counters.
            f.hunter.addEffect(new MobEffectInstance(MobEffects.GLOWING,80));
            h.assertTrue(f.hunter.hasEffect(MobEffects.GLOWING)&&f.hunter.distanceToSqr(f.target)>4,
                    "The native Hunter faces a real visible mark outside the close-contact counter distance");
            var receipts=new ArrayList<NativeCastCommits.Receipt>();int before=f.fatigue();
            try(var watch=NativeCastCommits.observe(f.hunter,40,receipts::add).orElseThrow()) {
                f.allowNativeDecisions();HunterCombatAIManager.tickEntity(f.hunter);
                h.assertTrue(receipts.size()==1&&receipts.getFirst().abilityId().equals(ManaConcealmentRules.ID)
                        &&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.MANAGED_FATIGUE&&receipts.getFirst().paidAmount()>0
                        &&f.fatigue()==before+receipts.getFirst().paidAmount()
                        &&f.hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE)==f.fatigue()
                        &&f.cooldown(ManaConcealmentRules.ID)&&PowerRuntime.manaVeiled(f.hunter)
                        &&f.hunter.hasEffect(MobEffects.GLOWING),
                        "The actual managed AI pays its original fatigue once, starts native cooldown and cannot erase an already observed mark"+f.diagnostic(ManaConcealmentRules.ID));
                var unproven=PowerEngine.lease(f.hunter,ManaConcealmentRules.ID,ability(ManaConcealmentRules.ID).steps().getFirst());
                h.assertTrue(!NativeCastCommits.paidLease(f.hunter,unproven),"An outside lease cannot borrow the earlier managed native cast identity");
                PowerCombat.clear(f.hunter);
                h.assertTrue(!PowerRuntime.manaVeiled(f.hunter)&&!PowerEngine.execute(f.hunter,ability(ManaConcealmentRules.ID))
                        &&f.fatigue()==before+receipts.getFirst().paidAmount()&&receipts.size()==1,
                        "Original session retirement removes concealment and a direct helper cannot resurrect an already spent payment");
            }
        }h.succeed();
    }
}
