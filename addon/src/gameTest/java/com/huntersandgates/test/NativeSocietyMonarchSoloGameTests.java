package com.huntersandgates.test;

import com.huntersandgates.monarch.*;
import com.huntersandgates.policy.*;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.*;
import com.huntersandgates.test.equipment.MonarchAuthorityRuntimeFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.solocraft.entity.HunterEntity;
import net.neoforged.neoforge.gametest.*;

/** Earned identity/mastery are explicit prerequisites; admission and body return use production owners. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchSoloGameTests {
    /** Long real-combat journeys run only in their fresh audited campaign,
     * independently of the ordinary native safety/control suite. */
    @GameTestGenerator public static java.util.Collection<TestFunction> preparedPersonalCampaigns(){
        if(!Boolean.getBoolean("huntersgates.monarchSoloCampaigns"))return java.util.List.of();
        return java.util.List.of(
                new TestFunction("monarch_solo_paid_plague","plaguenpcearnspartialinitsownnativetrialwithoutpartyassistance","huntersgates:empty",3600,0,true,NativeSocietyMonarchSoloGameTests::plagueNpcEarnsPartialInItsOwnNativeTrialWithoutPartyAssistance),
                new TestFunction("monarch_solo_paid_plague_complete","sameplaguenpcearnspartialandcompleteacrossdistinctsolotrials","huntersgates:empty",67000,0,true,NativeSocietyMonarchSoloGameTests::samePlagueNpcEarnsPartialAndCompleteAcrossDistinctSoloTrials),
                new TestFunction("monarch_solo_paid_shadow","sameshadownpcearnsbothstagesalone","huntersgates:empty",67000,0,true,NativeSocietyMonarchSoloGameTests::sameShadowNpcEarnsBothStagesAlone),
                new TestFunction("monarch_solo_paid_destruction","samedestructionnpcearnsbothstagesalone","huntersgates:empty",67000,0,true,NativeSocietyMonarchSoloGameTests::sameDestructionNpcEarnsBothStagesAlone),
                new TestFunction("monarch_solo_paid_judgment","samejudgmentnpcearnsbothstagesalone","huntersgates:empty",67000,0,true,NativeSocietyMonarchSoloGameTests::sameJudgmentNpcEarnsBothStagesAlone),
                new TestFunction("monarch_solo_paid_frost","samefrostnpcearnsbothstagesalone","huntersgates:empty",67000,0,true,NativeSocietyMonarchSoloGameTests::sameFrostNpcEarnsBothStagesAlone),
                new TestFunction("monarch_solo_paid_evolution","sameevolutionnpcearnsbothstagesalone","huntersgates:empty",67000,0,true,NativeSocietyMonarchSoloGameTests::sameEvolutionNpcEarnsBothStagesAlone),
                new TestFunction("monarch_solo_paid_iron_body","sameironbodynpcearnsbothstagesalone","huntersgates:empty",67000,0,true,NativeSocietyMonarchSoloGameTests::sameIronBodyNpcEarnsBothStagesAlone),
                new TestFunction("monarch_solo_paid_creation","samecreationnpcearnsbothstagesalone","huntersgates:empty",67000,0,true,NativeSocietyMonarchSoloGameTests::sameCreationNpcEarnsBothStagesAlone),
                new TestFunction("monarch_solo_paid_void","samevoidnpcearnsbothstagesalone","huntersgates:empty",67000,0,true,NativeSocietyMonarchSoloGameTests::sameVoidNpcEarnsBothStagesAlone)
        );
    }
    @GameTest(template="empty",batch="monarch_solo_native_withdrawal",timeoutTicks=160)
    public static void woundedOriginalNpcFollowsNativeRetreatWithoutAwardOrResourceReset(GameTestHelper helper){
        var probe=new SoloProbe(helper,"shadow",false,"withdrawal_control");
        PvpBatchFixture.observe(helper,false,probe::close);
        int[] phase={0};float[] wound={0};int[] charges={0};
        var originalVisit=MonarchSoloTrialSavedData.get(probe.server).state().active(probe.holder).orElseThrow();
        helper.onEachTick(()->{
            if(probe.closed)return;
            try{
                if(phase[0]==0){
                    var actor=probe.actor;var target=actor.getTarget();if(target==null)return;
                    // Explicit injury for a negative lifecycle control only;
                    // no later-stage Authority fact or successful trial is supplied.
                    actor.setHealth(actor.getMaxHealth()*.1f);wound[0]=actor.getHealth();
                    // A lone frontline Hunter's native retreat policy also
                    // requires exhaustion. This setup only worsens resources.
                    probe.profile().combatFatigue=80;
                    actor.getPersistentData().putInt(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_FATIGUE,80);
                    charges[0]=probe.originalRecoveryCharges();
                    // The original native movement owner chooses the intent.
                    // This does not write a tag, force a random roll or mark a fact.
                    com.nexshey.huntersociety.combat.HunterCombatMovementManager.begin(actor);
                    com.nexshey.huntersociety.combat.HunterCombatMovementManager.tick(actor);
                    helper.assertTrue(NativeSocietyMonarchAccess.withdrawingFromSolo(actor),
                            "A critically wounded original candidate has a fresh authentic native retreat decision: "+actor.getPersistentData());
                    phase[0]=1;return;
                }
                var visit=MonarchSoloTrialSavedData.get(probe.server).state().visits().get(originalVisit.instance());
                if(visit.status()!=MonarchSoloTrialState.Status.CLOSED)return;
                var returned=helper.getLevel().getEntity(probe.body);
                helper.assertTrue(returned instanceof HunterEntity&&returned.isAlive(),"The same original living body actually returns after choosing withdrawal");
                probe.actor=(HunterEntity)returned;
                helper.assertTrue(!visit.victory()&&!MonarchAuthorityTrials.observing(probe.actor)
                        &&!MonarchAuthorityTrials.partialQualified(probe.actor)&&!MonarchAuthorityTrials.completeQualified(probe.actor)
                        &&probe.actor.getHealth()<=wound[0]+1&&probe.originalRecoveryCharges()<=charges[0]
                        &&!MonarchDisclosure.displayed(probe.server,probe.holder,"shadow"),
                        "Withdrawal retains wounds and finite owned charges without awarding or revealing Authority");
                probe.close();helper.succeed();
            }catch(Throwable failure){probe.close();throw failure;}
        });
    }
    @GameTest(template="empty",batch="monarch_solo_recovery_gear",timeoutTicks=6000)
    public static void attunedNpcSpendsOnlyOriginalRecoveryChargesBeforeAnotherPermittedTrial(GameTestHelper helper){
        ownedRecoveryControl(helper,false);
    }
    @GameTest(template="empty",batch="monarch_solo_healing_recovery",timeoutTicks=6000)
    public static void attunedNpcSpendsOnlyItsOriginalHealingPendantBeforeAnotherPermittedTrial(GameTestHelper helper){
        ownedRecoveryControl(helper,true);
    }
    private static void ownedRecoveryControl(GameTestHelper helper,boolean healing){
        var probe=new SoloProbe(helper,"judgment",false,healing?"owned_healing_control":"owned_recovery_control");
        int initialCharges=healing?5:6;
        java.util.function.IntSupplier charges=healing?probe::originalHealingCharges:probe::originalRecoveryCharges;
        PvpBatchFixture.observe(helper,false,probe::close);
        try{
            var original=PowerPolicyServer.authorityLedger(probe.server).settings();
            var ledger=PowerPolicyServer.authorityLedger(probe.server);
            var disabled=new AuthoritySettings(original.npcFragmentOwnership(),original.npcTrading(),false,
                    original.npcComplete(),original.discoveryChancePerMillion(),original.npcAccess());
            helper.assertTrue(PowerPolicyServer.updateAuthorityLedger(probe.server,PowerPolicyServer.revision(probe.server),ledger,ledger.withSettings(disabled)),
                    "The explicit native recovery control disables the next NPC trial through its real policy owner");
            MonarchAuthorityTrials.abandon(probe.actor);
            int[] phase={0};long[] started={0};
            var attempts=new java.util.concurrent.atomic.AtomicReference<java.util.Map<java.util.UUID,AuthorityLedger.Attempt>>();
            helper.onEachTick(()->{
                if(probe.closed)return;
                try{
                    if(phase[0]==0){
                        if(!(helper.getLevel().getEntity(probe.body) instanceof HunterEntity returned))return;
                        probe.actor=returned;
                        helper.assertTrue(!MonarchAuthorityTrials.observing(returned)&&!MonarchSoloTrials.active(returned),
                                "The original abandoned candidate is outside every trial before the controlled earlier-wound setup");
                        // Explicit pre-existing injury in a recovery-only control.
                        // No in-trial health/resource edit or victory is supplied.
                        returned.setHealth(returned.getMaxHealth()*.87f);
                        attempts.set(PowerPolicyServer.authorityLedger(probe.server).attempts());
                        started[0]=probe.server.overworld().getGameTime();phase[0]=1;
                    }
                    var actor=probe.actor;long now=probe.server.overworld().getGameTime();
                    helper.assertTrue(PowerPolicyServer.authorityLedger(probe.server).attempts().equals(attempts.get())
                            &&!MonarchAuthorityTrials.partialQualified(actor)&&!MonarchAuthorityTrials.completeQualified(actor),
                            "Original recovery cannot create a trial fact or later Authority award");
                    if(phase[0]==1){
                        helper.assertTrue(!NativeSocietyMonarchAccess.recoveringForSolo(actor)&&charges.getAsInt()==initialCharges,
                                "A disabled next trial cannot spend the original recovery stock above the ordinary injury threshold");
                        if(now-started[0]<40)return;
                        var current=PowerPolicyServer.authorityLedger(probe.server);
                        helper.assertTrue(PowerPolicyServer.updateAuthorityLedger(probe.server,PowerPolicyServer.revision(probe.server),current,current.withSettings(original)),
                                "The native policy owner restores permission without changing original progress");
                        helper.assertTrue(NativeSocietyMonarchAccess.recoveringForSolo(actor),
                                "The authenticated attuned original candidate may prepare with its owned item at 87 percent health");
                        phase[0]=2;
                    }
                    if(actor.getHealth()<actor.getMaxHealth()*.9f)return;
                    int remaining=charges.getAsInt();
                    helper.assertTrue(remaining<initialCharges&&remaining>=0&&NativeSocietyMonarchAccess.readyForSolo(actor)
                            &&PowerPolicyServer.authorityLedger(probe.server).progress(probe.holder,"judgment").orElseThrow().stage()==AuthorityLedger.Stage.ATTUNED,
                            "Actual native recovery spends finite original charges and reaches production readiness without an award");
                    helper.assertTrue(!MonarchDisclosure.displayed(probe.server,probe.holder,"judgment"),
                            "Ordinary recovery gear does not reveal the concealed Monarch identity");
                    com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_NATIVE_RECOVERY_CONTROL artifact={} original_charges={} remaining={} elapsed_native_ticks={} health={}/{} authority=ATTUNED",
                            healing?"lifeweaver_pendant":"regeneration_ring",initialCharges,remaining,now-started[0],actor.getHealth(),actor.getMaxHealth());
                    probe.close();helper.succeed();
                }catch(Throwable failure){probe.close();throw failure;}
            });
        }catch(Throwable failure){probe.close();throw failure;}
    }
    @GameTest(template="empty",batch="monarch_solo_original_armor_wear",timeoutTicks=340)
    public static void originalGuardianWoundsWearOwnedNpcArmorAndReturnPreservesIt(GameTestHelper helper){
        var probe=new SoloProbe(helper,"creation",false,"guardian_wear");
        try{
        var actor=probe.actor;
        actor.getPersistentData().putLong(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_LAST_DECISION,Long.MAX_VALUE);
        // Negative wear/return control: hold the subject's ordinary basic
        // attack as well as skill decisions so it cannot kill its original
        // damage sources before the observer runs. Earning campaigns retain
        // every native attack, cost and defensive roll.
        actor.getPersistentData().putLong(com.nexshey.huntersociety.combat.HunterCombatMovementManager.TAG_NEXT_BASIC_ATTACK,Long.MAX_VALUE);
        var slots=java.util.List.of(net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.FEET);
        var instance=MonarchSoloTrials.instance(actor);
        var realm=(net.minecraft.server.level.ServerLevel)actor.level();
        var admitted=net.solocraft.dungeon.runtime.DungeonInstanceSavedData.get(realm).getInstance(instance).orElseThrow();
        var originals=java.util.Set.copyOf(admitted.encounter("vanguard").orElseThrow().trackedMobs());
        helper.assertTrue(originals.size()==4,"The actual native encounter owns four original opponents");
        boolean[] finished={false};long started=helper.getTick();long[] nextHit={Long.MIN_VALUE};
        helper.onEachTick(()->{
            if(finished[0])return;
            try{
                // This damage/return control needs one living original source,
                // not all four simultaneously indexed before ordinary combat.
                // Polling callbacks can also be delivered together after a time
                // advance; never repeat the probe after its successful return.
                var enemies=originals.stream().map(realm::getEntity)
                        .filter(e->e instanceof net.minecraft.world.entity.monster.Vindicator &&e.isAlive())
                        .map(e->(net.minecraft.world.entity.monster.Vindicator)e).toList();
                if(enemies.isEmpty()){if(helper.getTick()-started>40)helper.fail("A living original native trial opponent must join the loaded UUID index");return;}
                enemies.forEach(e->e.setNoAi(true));
                long now=realm.getGameTime();if(now<nextHit[0])return;nextHit[0]=now+20;
                int before=slots.stream().mapToInt(s->actor.getItemBySlot(s).getDamageValue()).sum();
                float health=actor.getHealth(),absorption=actor.getAbsorptionAmount();
                boolean accepted=actor.hurt(actor.damageSources().mobAttack(enemies.getFirst()),40);
                if(!accepted)helper.assertTrue(slots.stream().mapToInt(s->actor.getItemBySlot(s).getDamageValue()).sum()==before,
                        "A refused original hit cannot debit owned armor");
                // Native Tanker defenses may absorb real harm before health falls.
                // Observe that actual resource loss without changing the defenses.
                if(actor.getHealth()+actor.getAbsorptionAmount()>=health+absorption){if(helper.getTick()-started>300)helper.fail("An original guardian must actually harm the controlled native candidate"
                        + " accepted="+accepted+" health="+actor.getHealth()+" absorption="+actor.getAbsorptionAmount()
                        +" immunity="+actor.invulnerableTime+" effects="+actor.getActiveEffects()
                        +" removed="+actor.isRemoved()+" indexed="+(realm.getEntity(actor.getUUID())==actor));return;}
                helper.assertTrue(slots.stream().mapToInt(s->actor.getItemBySlot(s).getDamageValue()).sum()>before,
                        "Real guardian harm creates actual owned armor wear rather than a supplied repair target");
                com.mojang.logging.LogUtils.getLogger().info("HG_MONARCH_ARMOR_WEAR_CONTROL instance={} opponent={} original_vanguard={} actual_health_damage={} actual_absorption_damage={} before_wear={} after_wear={}",
                        instance,enemies.getFirst().getUUID(),originals.size(),health-actor.getHealth(),absorption-actor.getAbsorptionAmount(),before,
                        slots.stream().mapToInt(s->actor.getItemBySlot(s).getDamageValue()).sum());
                var worn=new java.util.EnumMap<net.minecraft.world.entity.EquipmentSlot,net.minecraft.world.item.ItemStack>(net.minecraft.world.entity.EquipmentSlot.class);
                for(var slot:slots)worn.put(slot,actor.getItemBySlot(slot).copy());
                MonarchAuthorityTrials.abandon(actor);var returned=(HunterEntity)helper.getLevel().getEntity(probe.body);
                helper.assertTrue(returned!=null,"The original actually harmed body returns");probe.actor=returned;
                for(var slot:slots)helper.assertTrue(net.minecraft.world.item.ItemStack.matches(worn.get(slot),returned.getItemBySlot(slot)),
                        "Return preserves the native combat wear and original owned token in "+slot);
                helper.assertTrue(!MonarchAuthorityTrials.partialQualified(returned),"Armor wear alone grants no Authority award");
                finished[0]=true;probe.close();helper.succeed();
            }catch(Throwable failure){finished[0]=true;probe.close();throw failure;}
        });
        }catch(Throwable failure){probe.close();throw failure;}
    }
    @GameTest(template="empty",batch="monarch_solo_support_reserve",timeoutTicks=40)
    public static void healthyNativeSupportReservesTrialCostButWoundedDefenseWins(GameTestHelper helper){
        var probe=new SoloProbe(helper,"creation",false,"support_reserve");
        try{
            var actor=probe.actor;
            var skill=com.nexshey.huntersociety.combat.HunterSkillLibrary.skillsFor(probe.profile()).stream()
                    .filter(s->s.kind()==com.nexshey.huntersociety.combat.HunterSkillLibrary.Kind.DEFENSE).findFirst().orElseThrow();
            actor.getPersistentData().putInt(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_FATIGUE,90);
            probe.profile().combatFatigue=90;
            actor.removeEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
            actor.removeEffect(net.minecraft.world.effect.MobEffects.ABSORPTION);
            helper.assertTrue(!com.huntersandgates.society.NativeSocietyPowerBridge.allowsNativeSkill(actor,skill,10),
                    "A healthy character keeps enough capacity for its paid lesson before optional class protection");
            int amplifier=skill.major()?1:0;
            actor.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,200,amplifier));
            actor.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.ABSORPTION,200,amplifier));
            var power=NativePowerStorage.state(actor).orElseThrow();int fatigue=probe.profile().combatFatigue;
            helper.assertTrue(!com.huntersandgates.society.NativeSocietyPowerBridge.allowsNativeSkill(actor,skill,10)
                            &&power.equals(NativePowerStorage.state(actor).orElseThrow())&&fatigue==probe.profile().combatFatigue,
                    "A redundant refresh leaves the actual resources and paid trial action untouched");
            actor.setHealth(actor.getMaxHealth()*.5f);
            helper.assertTrue(com.huntersandgates.society.NativeSocietyPowerBridge.allowsNativeSkill(actor,skill,10),
                    "Wounded native defense always retains its original priority");
            actor.setAbsorptionAmount(0);
            helper.assertTrue(com.huntersandgates.society.NativeSocietyPowerBridge.allowsNativeSkill(actor,skill,10),
                    "A depleted real absorption reserve needs protection even with the effect still present");
            probe.close();helper.succeed();
        }catch(Throwable failure){probe.close();throw failure;}
    }
    @GameTest(template="empty",batch="monarch_solo_owned_equipment_return",timeoutTicks=100)
    public static void originalOwnedArmorAndWeaponKeepTheirWearAcrossActualSoloReturns(GameTestHelper helper){
        var probe=new SoloProbe(helper,"creation",false,"owned_return");
        var before=new java.util.EnumMap<net.minecraft.world.entity.EquipmentSlot,net.minecraft.world.item.ItemStack>(net.minecraft.world.entity.EquipmentSlot.class);
        for(var slot:java.util.List.of(net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.FEET))before.put(slot,probe.actor.getItemBySlot(slot).copy());
        try{
            MonarchAuthorityTrials.abandon(probe.actor);
            helper.runAfterDelay(60,()->{
                try{
                    var returned=(HunterEntity)helper.getLevel().getEntity(probe.body);
                    helper.assertTrue(returned!=null,"The canonical equipped original body returns");probe.actor=returned;
                    for(var entry:before.entrySet())helper.assertTrue(net.minecraft.world.item.ItemStack.matches(entry.getValue(),returned.getItemBySlot(entry.getKey())),
                            "Return preserves the exact owned "+entry.getKey()+" item, token and actual wear");
                    var state=SocietyServices.state(probe.server).commerce();
                    var field=com.huntersandgates.society.commerce.CommerceState.class.getDeclaredField("lots");field.setAccessible(true);
                    @SuppressWarnings("unchecked") var lots=(java.util.Map<java.util.UUID,com.huntersandgates.society.commerce.CommerceState.Lot>)field.get(state);
                    var original=new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                            net.minecraft.resources.ResourceLocation.parse("huntersgates:aetherium_blade")));original.setDamageValue(17);
                    var lot=new com.huntersandgates.society.commerce.CommerceState.Lot(java.util.UUID.randomUUID(),
                            com.huntersandgates.society.commerce.CommerceState.Owner.hunter(probe.holder.id()),
                            (net.minecraft.nbt.CompoundTag)original.save(probe.server.registryAccess()),"HG TEST ONLY - original worn return-test weapon",0);
                    lot.equipped=true;lots.put(lot.id,lot);probe.initialGear.add(lot.id);probe.profile().mainWeaponId="huntersgates:aetherium_blade";
                    helper.assertTrue(com.huntersandgates.society.commerce.CommerceService.equipOwned(returned,net.minecraft.world.entity.EquipmentSlot.MAINHAND,"huntersgates:aetherium_blade"),
                            "The native owned-equipment owner equips the original worn weapon outside the trial");
                    var weapon=returned.getMainHandItem().copy();
                    String message=MonarchAuthorityTrials.begin(returned,AuthorityLedger.Stage.PARTIAL);
                    var realm=probe.server.getLevel(MonarchSoloTrials.DIMENSION);var entered=(HunterEntity)realm.getEntity(probe.body);
                    helper.assertTrue(entered!=null&&MonarchSoloTrials.active(entered),"The same actual equipped NPC enters a distinct trial: "+message);probe.actor=entered;
                    helper.assertTrue(net.minecraft.world.item.ItemStack.matches(weapon,entered.getMainHandItem()),"Entry preserves original weapon wear");
                    MonarchAuthorityTrials.abandon(entered);var home=(HunterEntity)helper.getLevel().getEntity(probe.body);
                    helper.assertTrue(home!=null&&net.minecraft.world.item.ItemStack.matches(weapon,home.getMainHandItem())
                            &&lot.status==com.huntersandgates.society.commerce.CommerceState.LotStatus.STORED&&lot.equipped,
                            "Actual return neither erases, repairs, consumes nor duplicates the original equipped weapon");
                    probe.actor=home;for(var entry:before.entrySet())helper.assertTrue(net.minecraft.world.item.ItemStack.matches(entry.getValue(),home.getItemBySlot(entry.getKey())),
                            "Repeated real transfers preserve the exact original armor item and wear");
                    helper.assertTrue(!MonarchAuthorityTrials.partialQualified(home),"Lifecycle return creates no later Authority award");
                    probe.close();helper.succeed();
                }catch(Throwable failure){probe.close();throw failure instanceof RuntimeException r?r:new IllegalStateException(failure);}
            });
        }catch(Throwable failure){probe.close();throw failure;}
    }
    @GameTest(template="empty",batch="monarch_solo_actual_death",timeoutTicks=100)
    public static void actualCandidateDeathClosesItsPersonalReservationWithoutAwardOrReplacement(GameTestHelper helper){
        var probe=new SoloProbe(helper,"creation",false,"actual_death");
        try{
            var instance=MonarchSoloTrials.instance(probe.actor);
            probe.actor.hurt(probe.actor.damageSources().genericKill(),Float.MAX_VALUE);
            helper.assertTrue(probe.actor.isDeadOrDying(),"The original disposable candidate actually dies through native damage");
            helper.runAfterDelay(10,()->{
                try{
                    var visit=MonarchSoloTrialSavedData.get(probe.server).state().visits().get(instance);
                    var profile=com.nexshey.huntersociety.data.HunterSocietySavedData.get(probe.server.overworld()).getHunterProfile(probe.holder.id());
                    helper.assertTrue(visit.status()==MonarchSoloTrialState.Status.CLOSED&&!visit.victory()
                            &&profile!=null&&!NativeSocietyMonarchAccess.soloHeld(profile),"Actual death closes and releases only the original reservation");
                    helper.assertTrue(PowerPolicyServer.authorityLedger(probe.server).progress(probe.holder,"creation").orElseThrow().stage()==AuthorityLedger.Stage.ATTUNED,
                            "Actual death cannot turn unfinished paid actions into an Authority award");
                    for(var level:probe.server.getAllLevels())helper.assertTrue(!(level.getEntity(probe.body) instanceof HunterEntity body)||!body.isAlive(),
                            "The private trial does not replace or revive the dead character at home");
                    probe.close();helper.succeed();
                }catch(Throwable failure){probe.close();throw failure instanceof RuntimeException r?r:new IllegalStateException(failure);}
            });
        }catch(Throwable failure){probe.close();throw failure;}
    }
    public static void plagueNpcEarnsPartialInItsOwnNativeTrialWithoutPartyAssistance(GameTestHelper helper){
        var probe=new SoloProbe(helper,"plague",false);
        helper.onEachTick(probe::tick);
    }
    public static void samePlagueNpcEarnsPartialAndCompleteAcrossDistinctSoloTrials(GameTestHelper helper){
        var probe=new SoloProbe(helper,"plague",true);helper.onEachTick(probe::tick);
    }
    public static void sameShadowNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"shadow",true);helper.onEachTick(probe::tick);
    }
    public static void sameDestructionNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"destruction",true);helper.onEachTick(probe::tick);
    }
    public static void sameJudgmentNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"judgment",true);helper.onEachTick(probe::tick);
    }
    public static void sameFrostNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"frost",true);helper.onEachTick(probe::tick);
    }
    public static void sameEvolutionNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"evolution",true);helper.onEachTick(probe::tick);
    }
    public static void sameIronBodyNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"iron_body",true);helper.onEachTick(probe::tick);
    }
    public static void sameCreationNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"creation",true);helper.onEachTick(probe::tick);
    }
    public static void sameVoidNpcEarnsBothStagesAlone(GameTestHelper helper){
        var probe=new SoloProbe(helper,"void",true);helper.onEachTick(probe::tick);
    }
    private static final class SoloProbe {
        final GameTestHelper helper;final net.minecraft.server.MinecraftServer server;final PowerPolicy original;
        final ManagedFamilyFixture fixture;final java.util.UUID body;final PowerHolder holder;
        final String monarch,family,scenario;final java.util.List<com.huntersandgates.test.monarch.MonarchMaterialFixture.Scope> stock=new java.util.ArrayList<>();
        final java.util.List<java.util.UUID> initialGear=new java.util.ArrayList<>();
        final boolean completeJourney;final AuthoritySettings originalAuthority;
        HunterEntity actor;boolean closed;long started,partialFinished=-1,returnedAt=-1;java.util.UUID partialInstance;
        long lastBudgetTick,combatTicks,recoveryTicks;boolean budgetWasActive=true;
        final java.util.List<java.util.UUID> regenerationLots=new java.util.ArrayList<>(),manaHeartLots=new java.util.ArrayList<>(),healingLots=new java.util.ArrayList<>();
        final java.util.Map<java.util.UUID,com.huntersandgates.society.commerce.CommerceState.Lot> originalRecoveryLots=new java.util.HashMap<>();
        final java.util.Set<java.util.UUID> observedPrunedSpentLots=new java.util.HashSet<>();
        int lastRegenerationCharges,lastManaHeartCharges,lastHealingCharges;
        com.huntersandgates.power.NativeCastCommits.Subscription watch;HunterEntity watched;long refreshWatch;
        final java.util.Map<java.util.UUID,com.huntersandgates.power.NativeCastCommits.Receipt> payments=new java.util.LinkedHashMap<>();
        SoloProbe(GameTestHelper helper,String monarch,boolean completeJourney){this(helper,monarch,completeJourney,"");}
        SoloProbe(GameTestHelper helper,String monarch,boolean completeJourney,String scenario){
            this.helper=helper;this.monarch=monarch;this.scenario=scenario;this.family=MonarchRoster.byId(monarch).orElseThrow().npcFamilyId();this.completeJourney=completeJourney;server=helper.getLevel().getServer();original=PowerPolicyServer.policy(server);
            originalAuthority=PowerPolicyServer.authorityLedger(server).settings();
            if(completeJourney){var ledger=PowerPolicyServer.authorityLedger(server);PowerPolicyServer.updateAuthorityLedger(server,PowerPolicyServer.revision(server),ledger,
                    ledger.withSettings(new AuthoritySettings(originalAuthority.npcFragmentOwnership(),originalAuthority.npcTrading(),originalAuthority.npcPartial(),true,
                            originalAuthority.discoveryChancePerMillion(),originalAuthority.npcAccess())));}
            var families=new java.util.LinkedHashMap<>(original.families());var rule=families.get(family);
            families.put(family,new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED,rule.rarity(),rule.playerWeight(),rule.npcWeight(),true,false,
                    new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED,PowerMastery.TRANSCENDENT)));
            PowerPolicyServer.update(server,PowerPolicyServer.revision(server),new PowerPolicy(families,original.playerPools(),original.npcPools(),original.npcMastery(),original.playerStart(),
                    new MonarchRules(MonarchRules.Mode.LIVING_WORLD,false,0)));
            String role=switch(monarch){case "iron_body","creation"->"Tanker";default->"Fighter";};
            // Native personality, skill selection and awakening investment derive from this
            // stable test-character ID. Re-running a case must not silently test another build.
            var characterId=java.util.UUID.nameUUIDFromBytes(("huntersgates:solo_fixture:"+monarch+":"+completeJourney+(scenario.isEmpty()?"":":"+scenario)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            fixture=new ManagedFamilyFixture(helper,PowerFamily.fromId(family).orElseThrow(),"S",role,characterId);actor=fixture.hunter;body=actor.getUUID();holder=MonarchDisclosure.holder(actor);
            try{
                // An explicit earlier frontline build, not a forced movement
                // intent or successful combat roll. Production NPC personalities
                // remain individual; every decision and defensive reaction here
                // still belongs to the original native combat owner.
                profile().combatPersonality="AGGRESSIVE";
                profile().combatStrategy=role.equals("Tanker")?"ANCHOR":"PRESSURE";
                com.nexshey.huntersociety.combat.HunterCombatAIManager.applyProfile(actor,profile());
                NativeSocietyMonarchFixtures.qualify(helper,actor,monarch);prepareEarlierKit();actor.setNoGravity(false);actor.setHealth(actor.getMaxHealth());
                helper.getLevel().setBlock(actor.blockPosition().below(),Blocks.STONE.defaultBlockState(),3);
                MonarchAuthorityRuntimeFixture.attuned(helper,actor);fixture.target.discard();actor.setTarget(null);fixture.allowNativeDecisions();
                if(monarch.equals("iron_body"))IronGuardObservation.open(actor);
                String result=MonarchAuthorityTrials.begin(actor,AuthorityLedger.Stage.PARTIAL);
                var realm=server.getLevel(MonarchSoloTrials.DIMENSION);
                if(realm!=null&&realm.getEntity(body) instanceof HunterEntity moved)actor=moved;
                helper.assertTrue(MonarchAuthorityTrials.observing(actor),"The actual attuned "+monarch+" holder enters alone: "+result);
                helper.assertTrue(java.util.List.of(net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.entity.EquipmentSlot.CHEST,
                        net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.FEET).stream()
                        .allMatch(slot->com.huntersandgates.society.commerce.OwnedArmor.hasViewToken(actor.getItemBySlot(slot))),
                        "The actual original owned armor survives the canonical body dimension transfer");
                started=helper.getTick();lastBudgetTick=server.overworld().getGameTime();observePayments();
                com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_PREPARED_BUILD holder={} role={} personality={} strategy={}",
                        holder.key(),role,profile().combatPersonality,profile().combatStrategy);
                com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_PLAGUE_BEGIN holder={} body={} health={}/{} nativePower={}",holder.key(),body,actor.getHealth(),actor.getMaxHealth(),NativePowerStorage.state(actor));
            }catch(Throwable failure){close();throw failure;}
        }
        /** Explicit earlier training and finite initial supplies, never Authority facts or in-trial refills. */
        void prepareEarlierKit(){
            var portfolio=com.huntersandgates.progression.PowerProgression.get(actor).orElseThrow();
            var progress=portfolio.families().get(family);var certificates=new java.util.HashSet<>(progress.completed());
            if(monarch.equals("frost"))MonarchFrostDevelopment.challenges().forEach(c->certificates.add(c.id()));
            if(monarch.equals("iron_body"))MonarchIronDevelopment.challenges().forEach(c->certificates.add(c.id()));
            MonarchLineages.certificates().stream().filter(c->c.monarch().equals(monarch)).forEach(c->certificates.add(c.challenge().id()));
            if(monarch.equals("judgment"))certificates.add(MonarchResearch.JUDGMENT_AID);
            helper.assertTrue(certificates.equals(progress.completed())||SocietyPowerAccess.updatePortfolio(actor,portfolio.revision(),portfolio.progress(family,
                    new com.huntersandgates.progression.FamilyProgress(progress.earned(),certificates,progress.evidence(),progress.legacyAbilities(),progress.lastOutcomeTick()))),
                    "Earlier learned kit is an explicit fixture prerequisite, not an earned Authority stage");
            // The same disclosed S-rank expedition investment for every identity.
            // Each actual original item has finite encoded charges and native cooldowns;
            // its normal NPC decision owner may spend it, including between distinct trials.
            try{
                var commerce=SocietyServices.state(server).commerce();
                var field=com.huntersandgates.society.commerce.CommerceState.class.getDeclaredField("lots");field.setAccessible(true);
                @SuppressWarnings("unchecked") var lots=(java.util.Map<java.util.UUID,com.huntersandgates.society.commerce.CommerceState.Lot>)field.get(commerce);
                var supplies=new java.util.ArrayList<>(java.util.List.of("huntersgates:regeneration_ring","huntersgates:lifeweaver_pendant","huntersgates:mana_heart",
                        "huntersgates:aetherium_vanguard_helmet","huntersgates:aetherium_vanguard_chestplate",
                        "huntersgates:aetherium_vanguard_leggings","huntersgates:aetherium_vanguard_boots"));
                // Two separate boss trials need a disclosed finite recovery
                // stock. The native owner selects and spends these originals;
                // no supply is added or refilled after the first admission.
                if(completeJourney)for(int n=0;n<3;n++){
                    supplies.add("huntersgates:regeneration_ring");supplies.add("huntersgates:mana_heart");
                }
                if(scenario.equals("owned_healing_control"))supplies.removeIf("huntersgates:regeneration_ring"::equals);
                for(String id:supplies){
                    var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id));
                    var original=new net.minecraft.world.item.ItemStack(item);
                    if(monarch.equals("creation")&&item instanceof net.minecraft.world.item.ArmorItem)original.setDamageValue(64);
                    helper.assertTrue(!original.isEmpty(),"An actual registered finite earlier expedition item exists: "+id);
                    var lot=new com.huntersandgates.society.commerce.CommerceState.Lot(java.util.UUID.randomUUID(),
                            com.huntersandgates.society.commerce.CommerceState.Owner.hunter(holder.id()),
                            (net.minecraft.nbt.CompoundTag)original.save(server.registryAccess()),"HG TEST ONLY - disclosed finite S-rank expedition supplies",0);
                    helper.assertTrue(lots.putIfAbsent(lot.id,lot)==null,"One original finite gear lot is allocated before the first trial");initialGear.add(lot.id);
                    originalRecoveryLots.put(lot.id,lot);
                    if(id.equals("huntersgates:regeneration_ring")){
                        regenerationLots.add(lot.id);lastRegenerationCharges+=com.huntersandgates.equipment.RegenerationRingItem.CHARGES;
                    }
                    if(id.equals("huntersgates:lifeweaver_pendant")){healingLots.add(lot.id);lastHealingCharges+=com.huntersandgates.equipment.CatalogArtifactContent.find(original).orElseThrow().remaining(original);}
                    if(id.equals("huntersgates:mana_heart")){
                        manaHeartLots.add(lot.id);lastManaHeartCharges+=com.huntersandgates.equipment.ManaHeartItem.CHARGES;
                    }
                }
                if(completeJourney){
                    var original=new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                            net.minecraft.resources.ResourceLocation.parse("huntersgates:aetherium_blade")));
                    if(monarch.equals("creation"))original.setDamageValue(512); // An original used item, never re-damaged between attempts.
                    var weapon=new com.huntersandgates.society.commerce.CommerceState.Lot(java.util.UUID.randomUUID(),
                            com.huntersandgates.society.commerce.CommerceState.Owner.hunter(holder.id()),
                            (net.minecraft.nbt.CompoundTag)original.save(server.registryAccess()),"HG TEST ONLY - original S-rank expedition weapon",0);
                    weapon.equipped=true;lots.put(weapon.id,weapon);initialGear.add(weapon.id);
                    profile().mainWeaponId="huntersgates:aetherium_blade";
                    helper.assertTrue(com.huntersandgates.society.commerce.CommerceService.equipOwned(actor,
                            net.minecraft.world.entity.EquipmentSlot.MAINHAND,"huntersgates:aetherium_blade"),
                            "The prepared S-rank candidate equips one original owned weapon before its first trial");
                }
                var saved=com.nexshey.huntersociety.data.HunterSocietySavedData.get(server.overworld());
                var maintain=com.huntersandgates.society.commerce.OwnedArmor.class.getDeclaredMethod("maintain",
                        net.minecraft.server.MinecraftServer.class,com.nexshey.huntersociety.data.HunterSocietySavedData.class,
                        com.huntersandgates.society.commerce.CommerceState.class,com.nexshey.huntersociety.data.SocietyHunterProfile.class,
                        com.huntersandgates.society.commerce.CommerceState.Lot.class,long.class);maintain.setAccessible(true);
                for(var id:initialGear){var lot=lots.get(id);var stack=net.minecraft.world.item.ItemStack.parseOptional(server.registryAccess(),lot.stack);
                    if(stack.getItem() instanceof net.minecraft.world.item.ArmorItem armor)
                        helper.assertTrue(Boolean.TRUE.equals(maintain.invoke(null,server,saved,commerce,profile(),lot,0L)),
                                "The original native owned-armor service equips the actual earlier S-rank item: slot="+armor.getEquipmentSlot()
                                +" original="+actor.getItemBySlot(armor.getEquipmentSlot())+" registered="+(((net.minecraft.server.level.ServerLevel)actor.level()).getEntity(actor.getUUID())==actor));
                }
                saved.setDirty();
            }catch(ReflectiveOperationException error){throw new AssertionError("Cannot prepare original finite expedition items",error);}
            if(monarch.equals("shadow")){
                for(int n=0;n<2;n++){
                    var hostile=net.minecraft.world.entity.EntityType.HUSK.create(helper.getLevel());helper.assertTrue(hostile!=null,"An actual earlier Shadow hostile exists");
                    try{
                        hostile.setPos(actor.position().add(2,0,n));hostile.setNoAi(true);hostile.setNoGravity(true);
                        helper.assertTrue(helper.getLevel().addFreshEntity(hostile),"The original earlier hostile joins the native level");actor.setTarget(hostile);
                        helper.assertTrue(com.huntersandgates.integration.NativeHunterAccess.hurt(actor,hostile,2048)&&hostile.isDeadOrDying(),
                                "Earlier retainer investment requires a real original hostile defeat");
                        NativeSocietyShadowRetainers.tick(server);
                        helper.assertTrue(((NativeGrowthCarrier)(Object)profile()).hg$getMonarch().retainers().stream().anyMatch(r->r.id().equals(hostile.getUUID())),
                                "The native original-death owner, not a supplied retainer record, saves the earlier soul");
                    }finally{hostile.discard();actor.setTarget(null);}
                }
            }
            if(monarch.equals("creation")){
                var supplier=((NativeSocietyCombatGameTests.Fixture)fixture.nativeFixture).observer().player;
                for(int n=0;n<(completeJourney?21:8);n++)stock.add(com.huntersandgates.test.monarch.MonarchMaterialFixture.prepare(actor,supplier,MonarchTechniques.CREATION_WORKSHOP));
            }
        }
        com.huntersandgates.society.commerce.CommerceState.Lot originalOwnedRecoveryLot(java.util.UUID id){
            var original=originalRecoveryLots.get(id);
            var current=SocietyServices.state(server).commerce().lot(id);
            var expected=com.huntersandgates.society.commerce.CommerceState.Owner.hunter(holder.id());
            helper.assertTrue(original!=null&&original.owner.equals(expected),
                    "The original recovery record retains its exact owner: lot="+id+" expected="+expected
                    +" actual="+(original==null?"missing":original.owner));
            if(current==null){
                // Native artifact use empties the exact original on its last
                // paid charge; ordinary warehouse pruning may then retire it.
                // Missing live, traded or unexplained originals still fail.
                helper.assertTrue(original.status==com.huntersandgates.society.commerce.CommerceState.LotStatus.CLAIMED
                                &&original.stack.isEmpty(),
                        "Only the exhausted original can disappear through native pruning: lot="+id
                        +" status="+original.status+" empty="+original.stack.isEmpty());
                if(observedPrunedSpentLots.add(id))com.mojang.logging.LogUtils.getLogger().info(
                        "HG_SOLO_ORIGINAL_RECOVERY_SPENT holder={} lot={} status={} empty=true remaining=0",
                        holder.key(),id,original.status);
                return original;
            }
            helper.assertTrue(current==original&&current.owner.equals(expected),
                    "Every live original recovery lot retains canonical identity and owner: lot="+id
                    +" actual="+current.owner+" status="+current.status+" same_original="+(current==original));
            return current;
        }
        int originalHealingCharges(){
            int remaining=0;
            for(var id:healingLots){
                var lot=originalOwnedRecoveryLot(id);
                var stack=net.minecraft.world.item.ItemStack.parseOptional(server.registryAccess(),lot.stack);
                if(!stack.isEmpty()){
                    var definition=com.huntersandgates.equipment.CatalogArtifactContent.find(stack).orElseThrow();
                    helper.assertTrue(definition.id().equals("lifeweaver_pendant"),"The original finite healing item cannot change identity");
                    remaining+=definition.remaining(stack);
                }
            }
            helper.assertTrue(remaining<=lastHealingCharges,"No trial or recovery refills the original healing item");
            lastHealingCharges=remaining;return remaining;
        }
        int originalRecoveryCharges(){
            int remaining=0,mana=0;
            for(var id:regenerationLots){
                var lot=originalOwnedRecoveryLot(id);
                var stack=net.minecraft.world.item.ItemStack.parseOptional(server.registryAccess(),lot.stack);
                helper.assertTrue(stack.isEmpty()||stack.getItem() instanceof com.huntersandgates.equipment.RegenerationRingItem,
                        "The original recovery lot cannot become a different supplied item");
                remaining+=com.huntersandgates.equipment.RegenerationRingItem.remaining(stack);
            }
            for(var id:manaHeartLots){
                var lot=originalOwnedRecoveryLot(id);
                mana+=com.huntersandgates.equipment.ManaHeartItem.remaining(net.minecraft.world.item.ItemStack.parseOptional(server.registryAccess(),lot.stack));
            }
            helper.assertTrue(remaining<=lastRegenerationCharges,"No native recovery or trial may refill the original finite item");
            helper.assertTrue(mana<=lastManaHeartCharges,"No trial may refill original native-resource items");
            originalHealingCharges();lastRegenerationCharges=remaining;lastManaHeartCharges=mana;return remaining;
        }
        void tick(){
            if(closed)return;
            try{
                for(var level:server.getAllLevels())if(level.getEntity(body) instanceof HunterEntity current){actor=current;break;}
                long budgetNow=server.overworld().getGameTime(),elapsed=budgetNow-lastBudgetTick;
                helper.assertTrue(elapsed>=0,"The diagnostic observes the unchanged native world clock");
                if(budgetWasActive)combatTicks+=elapsed;else recoveryTicks+=elapsed;
                lastBudgetTick=budgetNow;budgetWasActive=MonarchAuthorityTrials.observing(actor);
                helper.assertTrue(combatTicks<=(completeJourney?17000:3400)&&recoveryTicks<=48000,
                        "The original NPC has a finite combat budget and two separately bounded native recovery days; combat="+combatTicks+" recovery="+recoveryTicks);
                var ledger=PowerPolicyServer.authorityLedger(server);var progress=ledger.progress(holder,monarch).orElseThrow();
                if(helper.getTick()%100==0)com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_NATIVE_PROGRESS monarch={} elapsed={} health={}/{} target={} status={} liveFacts={}",
                        monarch,helper.getTick()-started,actor.getHealth(),actor.getMaxHealth(),actor.getTarget(),MonarchAuthorityTrials.describe(actor),
                        ledger.attempts().values().stream().filter(a->a.holder().equals(holder)&&a.status()==AuthorityLedger.AttemptStatus.ACTIVE)
                            .map(a->a.facts().values().stream().map(AuthorityLedger.Fact::objective).toList()).toList());
                observePayments();
                if(monarch.equals("iron_body")&&MonarchSoloTrials.active(actor))IronGuardObservation.frame(actor);
                if(monarch.equals("creation")&&MonarchSoloTrials.active(actor))
                    helper.assertTrue(profile().combatFatigue==actor.getPersistentData().getInt(
                                    com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_FATIGUE),
                            "Ordinary native recovery keeps the original Creation character's saved and live resource coherent for finite owned item decisions: saved="
                                    +profile().combatFatigue+" live="+actor.getPersistentData().getInt(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_FATIGUE)
                                    +" tick="+server.overworld().getGameTime());
                if(monarch.equals("creation")&&helper.getTick()%100==0)com.mojang.logging.LogUtils.getLogger().info(
                        "HG_SOLO_CREATION_INPUTS elapsed={} equipment={} repairTarget={} ironQuote={} fatigue={} power={}",helper.getTick()-started,
                        java.util.List.of(net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.entity.EquipmentSlot.CHEST,
                            net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.FEET).stream()
                            .map(slot->slot+":"+actor.getItemBySlot(slot)+":wear="+actor.getItemBySlot(slot).getDamageValue()
                                +":owned="+com.huntersandgates.society.commerce.OwnedArmor.hasViewToken(actor.getItemBySlot(slot))).toList(),
                        MonarchFields.hasRepairTarget(actor,6),MonarchMaterials.quote(actor,1).isPresent(),profile().combatFatigue,NativePowerStorage.state(actor));
                helper.assertTrue(ledger.attempts().values().stream().filter(a->a.holder().equals(holder)&&a.stage()!=AuthorityLedger.Stage.ATTUNED).count()<=12,
                        "The diagnostic campaign has a finite twelve-attempt budget; repeated admission failures must be fixed");
                if(progress.stage()==AuthorityLedger.Stage.COMPLETE){
                    helper.assertTrue(completeJourney&&MonarchAuthorityTrials.completeQualified(actor)&&!actor.level().dimension().equals(MonarchSoloTrials.DIMENSION),
                            "The same original NPC earns Complete and actually returns");
                    var partial=ledger.attempts().get(progress.partial());var complete=ledger.attempts().get(progress.complete());
                    helper.assertTrue(!MonarchAuthorityProof.headerFact(partial).encounter().equals(MonarchAuthorityProof.headerFact(complete).encounter())
                            &&partial.fragment().equals(complete.fragment())&&ledger.transactions().values().stream().filter(t->t.kind()==AuthorityLedger.TxKind.CONSUME&&t.fragment().equals(progress.fragment())).count()==1,
                            "Two genuine solo instances consume only the one original attunement fragment");
                    assertPayments(partial);assertPayments(complete);originalRecoveryCharges();close();helper.succeed();return;
                }
                if(!MonarchAuthorityTrials.observing(actor)){
                    helper.assertTrue(actor.isAlive()&&!actor.isRemoved(),"Only the original living character can retry a failed personal trial");
                    if(actor.level().dimension().equals(MonarchSoloTrials.DIMENSION))return; // wait for the actual server-owned return
                    if(returnedAt<0)returnedAt=helper.getTick();
                    if(progress.stage()==AuthorityLedger.Stage.PARTIAL){
                        helper.assertTrue(MonarchAuthorityTrials.partialQualified(actor)&&!MonarchAuthorityTrials.completeQualified(actor),"The original earned Partial remains qualified after return");
                        assertPayments(ledger.attempts().get(progress.partial()));
                        if(!completeJourney){close();helper.succeed();return;}
                        if(partialFinished<0){partialFinished=helper.getTick();partialInstance=MonarchAuthorityProof.headerFact(ledger.attempts().get(progress.partial())).encounter();
                            com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_PLAGUE_PARTIAL_RETURN holder={} instance={} health={} fatigue={} power={}",holder.key(),partialInstance,actor.getHealth(),profile().combatFatigue,NativePowerStorage.state(actor));}
                    }else helper.assertTrue(completeJourney,"This exact Partial-only case must complete its first native attempt");
                    var profile=profile();long now=server.overworld().getGameTime();var power=NativePowerStorage.state(actor).orElseThrow();
                    if(helper.getTick()%200==0)com.mojang.logging.LogUtils.getLogger().info(
                            "HG_SOLO_NATIVE_RECOVERY_WAIT holder={} health={}/{} fatigue={} idle={} target={} ready={} combat_ticks={} recovery_ticks={} original_regeneration_charges={} original_mana_heart_uses={} original_healing_uses={} preparing_with_owned_gear={}",
                            holder.key(),actor.getHealth(),actor.getMaxHealth(),profile.combatFatigue,profile.isOperationallyIdle(),actor.getTarget(),
                            NativeSocietyMonarchAccess.readyForSolo(actor),combatTicks,recoveryTicks,originalRecoveryCharges(),lastManaHeartCharges,originalHealingCharges(),NativeSocietyMonarchAccess.recoveringForSolo(actor));
                    if(helper.getTick()-returnedAt>=20&&profile.combatFatigue<=5&&MonarchAuthorityProof.soloGoals(monarch,progress.stage()==AuthorityLedger.Stage.ATTUNED?AuthorityLedger.Stage.PARTIAL:AuthorityLedger.Stage.COMPLETE)
                            .stream().filter(g->!g.incoming()).allMatch(g->power.ready(g.ability(),now))&&NativeSocietyMonarchAccess.readyForSolo(actor)){
                        com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_NATIVE_RECOVERED holder={} health={}/{} fatigue={} combat_ticks={} recovery_ticks={} original_regeneration_charges={}",
                                holder.key(),actor.getHealth(),actor.getMaxHealth(),profile.combatFatigue,combatTicks,recoveryTicks,originalRecoveryCharges());
                        var requested=progress.stage()==AuthorityLedger.Stage.ATTUNED?AuthorityLedger.Stage.PARTIAL:AuthorityLedger.Stage.COMPLETE;
                        if(!MonarchSoloTrials.prepareAvailableRoom(server))return;
                        String result=MonarchAuthorityTrials.begin(actor,requested);
                        var realm=server.getLevel(MonarchSoloTrials.DIMENSION);if(realm.getEntity(body) instanceof HunterEntity moved)actor=moved;
                        helper.assertTrue(MonarchAuthorityTrials.observing(actor),"The naturally recovered original character chooses its own fresh trial: "+result);
                        var active=MonarchSoloTrialSavedData.get(server).state().active(holder).orElseThrow();
                        helper.assertTrue(partialInstance==null||!active.instance().equals(partialInstance),"Every retry and Complete use distinct actual native instances");
                        observePayments();
                        returnedAt=-1;budgetWasActive=true;
                        com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_PLAGUE_FRESH_ENTER holder={} stage={} instance={} elapsed={} health={} fatigue={} power={}",holder.key(),requested,active.instance(),
                                helper.getTick()-started,actor.getHealth(),profile.combatFatigue,NativePowerStorage.state(actor));
                    }
                    return;
                }
                helper.assertTrue(actor.isAlive()&&!actor.isRemoved()&&MonarchAuthorityTrials.observing(actor),"The original unaided "+monarch+" candidate remains in its continuous native trial: "+MonarchAuthorityTrials.describe(actor));
                var personal=MonarchSoloTrials.admitted(actor,MonarchSoloTrials.instance(actor),false);
                if(personal!=null&&personal.encounter("sovereign").orElseThrow().activated())
                    helper.assertTrue(((net.minecraft.server.level.ServerLevel)actor.level()).getEntitiesOfClass(net.minecraft.world.entity.monster.Vindicator.class,
                            actor.getBoundingBox().inflate(48),enemy->enemy.isAlive()&&personal.id().toString().equals(enemy.getPersistentData().getString(
                                net.solocraft.dungeon.runtime.DungeonMobLevelAdapter.INSTANCE_TAG))).isEmpty(),
                            "The original guardian opens only after all four original vanguard enemies die");
                if(java.util.Set.of("creation","evolution","judgment","iron_body","shadow").contains(monarch)&&(helper.getTick()-started)%100==0)
                    com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_CAST_READINESS monarch={} elapsed={} {}",monarch,helper.getTick()-started,readiness());
                if(monarch.equals("void")&&(helper.getTick()-started)%20==0){
                    var tag=actor.getPersistentData();var current=actor.getTarget();
                    com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_VOID_INPUTS elapsed={} health={} fatigue={} physicalFatigue={} nativeApproachAllowed={} intent={} until={} now={} nativeReady={} targetDistance={} target={} power={}",
                            helper.getTick()-started,actor.getHealth()/actor.getMaxHealth(),profile().combatFatigue,
                            tag.getInt(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_FATIGUE),NativeSocietyPowerBridge.mayAdvance(actor),
                            tag.getString(com.nexshey.huntersociety.combat.HunterCombatMovementManager.TAG_INTENT),
                            tag.getLong(com.nexshey.huntersociety.combat.HunterCombatMovementManager.TAG_INTENT_UNTIL),actor.level().getGameTime(),
                            tag.getLong(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_GLOBAL_READY),
                            current==null?-1:actor.distanceTo(current),current==null?null:current.getUUID(),
                            NativePowerStorage.state(actor).map(p->p.globalReadyAt()+":"+p.readyAt()));
                }
            }catch(Throwable failure){close();throw failure;}
        }
        com.nexshey.huntersociety.data.SocietyHunterProfile profile(){
            var data=com.nexshey.huntersociety.data.HunterSocietySavedData.get(server.overworld());
            var profile=data.getHunterProfile(holder.id());
            helper.assertTrue(profile!=null&&com.nexshey.huntersociety.presence.HunterPresenceManager.profileFor(data,actor)==profile,
                    "Rest and reentry read the actual current canonical saved character");return profile;
        }
        void observePayments(){
            long now=server.overworld().getGameTime();
            if(watch!=null&&watched==actor&&now<refreshWatch)return;
            if(watch!=null)watch.close();watched=actor;
            watch=com.huntersandgates.power.NativeCastCommits.observe(actor,200,receipt->{
                helper.assertTrue(payments.size()<128,"Native payment observations remain bounded");
                if(!receipt.holder().equals(holder)||!receipt.actorId().equals(body)||receipt.borrowed()||receipt.paidAmount()<=0
                        ||receipt.paymentKind()!=com.huntersandgates.power.NativeCastCommits.PaymentKind.MANAGED_FATIGUE)return;
                payments.putIfAbsent(receipt.eventId(),receipt);
                if(monarch.equals("iron_body"))IronGuardObservation.payment(actor,receipt);
                com.mojang.logging.LogUtils.getLogger().info("HG_SOLO_NATIVE_PAYMENT holder={} body={} event={} ability={} paid={} tick={} world={} session={} fingerprint={}",
                        holder.key(),body,receipt.eventId(),receipt.abilityId(),receipt.paidAmount(),receipt.tick(),receipt.world().location(),receipt.castSession(),receipt.catalogueFingerprint());
            }).orElseThrow();refreshWatch=now+100;
        }
        String readiness(){
            var plan=MonarchAuthorityTrials.npcCastPlan(actor);String id=plan.preferredAbility().orElse("");
            var a=com.huntersandgates.platform.PowerCatalog.get().abilities().get(id);if(a==null)return "weaponFollowUp="+MonarchAuthorityTrials.paidNativeWeaponAwaitingHit(actor)+" preferred="+id+" plan="+plan;
            try{
                var bridge=com.huntersandgates.society.NativeSocietyPowerBridge.class;
                var useful=bridge.getDeclaredMethod("useful",HunterEntity.class,com.huntersandgates.platform.PowerCatalog.Ability.class);useful.setAccessible(true);
                var budget=bridge.getDeclaredMethod("allowsAuthorityBudget",HunterEntity.class,com.huntersandgates.platform.PowerCatalog.Ability.class,MonarchAuthorityProof.NpcCastPlan.class);budget.setAccessible(true);
                var state=NativePowerStorage.state(actor).orElseThrow();var target=actor.getTarget();var tag=actor.getPersistentData();
                return "weaponFollowUp="+MonarchAuthorityTrials.paidNativeWeaponAwaitingHit(actor)+" paidForm="+MonarchAuthorityTrials.paidManifestationAwaitingHit(actor)+" preferred="+id+" owned="+com.huntersandgates.society.NativeSocietyPowerBridge.canUseAbility(actor,a)
                        +" ready="+state.ready(id,server.overworld().getGameTime())+" budget="+budget.invoke(null,actor,a,plan)
                        +" useful="+(target!=null&&target.isAlive()?useful.invoke(null,actor,a):false)
                        +" fatigue="+profile().combatFatigue+" physicalFatigue="+tag.getInt(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_FATIGUE)
                        +" nativeReady="+tag.getLong(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_GLOBAL_READY)
                        +" local="+actor.level().getGameTime()+" world="+server.overworld().getGameTime()+" power="+state.globalReadyAt()+":"+state.readyAt()
                        +" active="+com.huntersandgates.platform.PowerRuntime.activeCount(actor)+":"+com.huntersandgates.platform.PowerOperations.activeCount(actor)
                        +" formations="+((net.minecraft.server.level.ServerLevel)actor.level()).getEntitiesOfClass(com.huntersandgates.entity.PowerFormationEntity.class,
                            actor.getBoundingBox().inflate(8),f->f.ownedBy(actor)).stream().map(f->f.sourceAbility()+":"+f.nodeCount()).limit(8).toList()
                        +" last="+tag.getString(com.nexshey.huntersociety.combat.HunterCombatAIManager.TAG_LAST_SKILL)+" target="+target+" plan="+plan;
            }catch(ReflectiveOperationException error){throw new AssertionError("Cannot observe the existing native cast gates",error);}
        }
        void assertPayments(AuthorityLedger.Attempt attempt){
            for(var fact:attempt.facts().values())if(fact.nativeCast()!=null){
                var receipt=payments.get(fact.nativeCast());
                helper.assertTrue(receipt!=null&&receipt.holder().equals(holder)&&receipt.actorId().equals(body)&&receipt.paidAmount()>0
                        &&receipt.world().equals(MonarchSoloTrials.DIMENSION),"Each actual proof cast has an independently observed completed native payment");
            }
        }
        void close(){
            if(closed)return;closed=true;if(watch!=null)watch.close();IronGuardObservation.close(body);
            try{MonarchAuthorityTrials.abandon(actor);for(var level:server.getAllLevels())if(level.getEntity(body) instanceof HunterEntity returned){NativeSocietyMonarchFixtures.release(returned);returned.discard();}}
            finally{try{
                for(var supplied:stock)supplied.close();
                try{
                    var commerce=SocietyServices.state(server).commerce();var field=com.huntersandgates.society.commerce.CommerceState.class.getDeclaredField("lots");field.setAccessible(true);
                    var lots=(java.util.Map<?,?>)field.get(commerce);for(var id:initialGear)lots.remove(id);com.nexshey.huntersociety.data.HunterSocietySavedData.get(server.overworld()).setDirty();
                }catch(ReflectiveOperationException error){throw new AssertionError("Cannot retire exact disposable expedition items",error);}
                net.solocraft.util.VesselClaimSavedData.get(server.overworld()).release(holder.id());
                fixture.close();
            }finally{PowerPolicyServer.update(server,PowerPolicyServer.revision(server),original);
                var ledger=PowerPolicyServer.authorityLedger(server);PowerPolicyServer.updateAuthorityLedger(server,PowerPolicyServer.revision(server),ledger,ledger.withSettings(originalAuthority));}}
        }
    }
    @GameTest(template="empty",batch="monarch_solo_npc",timeoutTicks=100)
    public static void npcPersonalTrialTransfersItsCanonicalBodyAndPreventsASecondHomePresence(GameTestHelper helper){
        var server=helper.getLevel().getServer();var policy=PowerPolicyServer.policy(server);
        try(var fixture=new ManagedFamilyFixture(helper,PowerFamily.fromId("adaptation").orElseThrow())){
            NativeSocietyMonarchFixtures.qualify(helper,fixture.hunter,"evolution");
            PowerPolicyServer.update(server,PowerPolicyServer.revision(server),PowerPolicyServer.policy(server).withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD,false,0)));
            var actor=fixture.hunter;var holder=MonarchDisclosure.holder(actor);var id=actor.getUUID();
            helper.getLevel().setBlock(actor.blockPosition().below(),Blocks.STONE.defaultBlockState(),3);
            MonarchAuthorityRuntimeFixture.attuned(helper,actor);
            var before=NativePowerStorage.state(actor).orElseThrow();var home=actor.position();
            String message=MonarchAuthorityTrials.begin(actor,AuthorityLedger.Stage.PARTIAL);
            HunterEntity moved=null,returned=null;
            try{
                var realm=server.getLevel(MonarchSoloTrials.DIMENSION);
                if(realm!=null&&realm.getEntity(id) instanceof HunterEntity body)moved=body;
                helper.assertTrue(moved!=null&&MonarchAuthorityTrials.observing(moved),"The real canonical NPC body enters its own trial without a player: "+message);
                helper.assertTrue(NativePowerStorage.state(moved).orElseThrow().equals(before)
                        &&MonarchDisclosure.holder(moved).equals(holder),"Dimension entry preserves the exact earned native character and payment state");
                var profile=(com.nexshey.huntersociety.data.SocietyHunterProfile)fixture.profile;
                helper.assertTrue(NativeSocietyMonarchAccess.soloHeld(profile)&&!profile.isAvailable(),"The saved canonical profile cannot materialize a second home presence");
                MonarchAuthorityTrials.abandon(moved);
                if(helper.getLevel().getEntity(id) instanceof HunterEntity body)returned=body;
                helper.assertTrue(returned!=null&&returned.position().distanceToSqr(home)<.01
                        &&NativePowerStorage.state(returned).orElseThrow().equals(before)&&!NativeSocietyMonarchAccess.soloHeld(profile)
                        &&MonarchSoloTrialSavedData.get(server).state().active(holder).isEmpty(),"The same NPC returns with its real resources and releases only its own reservation");
            }finally{
                if(moved!=null)MonarchAuthorityTrials.abandon(moved);
                if(returned!=null){NativeSocietyMonarchFixtures.release(returned);returned.discard();}
            }
        }finally{PowerPolicyServer.update(server,PowerPolicyServer.revision(server),policy);}
        helper.succeed();
    }
}
