package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.SansAuthorityQualificationFixture;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.*;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.ChallengeProgress;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.init.SololevelingModItems;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/**
 * Scripted native combat after explicitly seeded prior Authority qualification.
 * The new quest receives only production observations from paid casts, original
 * weapon colliders, an original guard and healing actual hostile damage. No
 * MasteryEvidence, encounter identity, clock or quest state is seeded, and no
 * ability cooldown is cleared. Initial setup suppresses background mana refresh
 * so every later mana increase must come from a consumed original native item.
 * An empty initial main hand receives one neutral stone as fixture equipment;
 * native inventory deliveries continue and ordinary cleanup must return that hand.
 * This is not a natural-world journey through Awakening or either higher Hall.
 * Native SavedData round trips below establish serialization, not a server restart.
 */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansGodQuestGameTests {
    private static final org.slf4j.Logger LOGGER=com.mojang.logging.LogUtils.getLogger();
    private static final int TIMEOUT=3600;
    private static final String PREFIX="sans_god_quest_";
    private static final List<String> BRANCHES=List.of("bone","blaster","soul","spatial","osteoforge","vitality");

    @GameTest(template="formation_arena",batch="sans_god_quest_native",setupTicks=4,timeoutTicks=TIMEOUT)
    public static void godQuestRequiresThreeRealPaidEncountersAndPersistsTheirNativeEvidence(GameTestHelper h){
        new Journey(h).start();
    }

    private static final class Journey implements AutoCloseable {
        private record HandSnapshot(int slot,String stack){}
        final GameTestHelper h;
        final TestHunters f;
        final Arena arena;
        final List<LivingEntity> targets=new ArrayList<>();
        final List<NativeCastCommits.Receipt> receipts=new ArrayList<>();
        final Set<UUID> encounterIds=new LinkedHashSet<>();
        OsteoforgeManifestation weapon;
        LivingEntity target,pressure;
        boolean closed;
        int round,potions;
        double maximum,restored;
        long previousRoundLastTick=-1;
        long preparationTick=Long.MIN_VALUE;
        int stablePreparationTicks;
        Vec3 preparationPosition;
        HandSnapshot originalHand;
        String lastInitialWeaponSnapshot="none";
        String phase="preparation";

        Journey(GameTestHelper h){this.h=h;f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);arena=new Arena(h.getLevel());}

        void start(){
            h.testInfo.addListener(new GameTestListener(){
                @Override public void testStructureLoaded(GameTestInfo test){}
                @Override public void testPassed(GameTestInfo test,GameTestRunner runner){close();}
                @Override public void testFailed(GameTestInfo test,GameTestRunner runner){LOGGER.error("Native God quest failed during "+phase,test.getError());close();}
                @Override public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){close();}
            });
            guard(()->{
                f.state().Level=100;f.state().prevLevel=100;f.state().Player=true;
                SansAuthorityQualificationFixture.qualifyAuthority(f.player);
                PowerProfiles.ensureAwakening(f.player);
                h.assertTrue(SansQualification.trueAuthority(f.player)&&!SansGodQualification.qualified(f.player),
                        "Only the disclosed prior earned-Authority fixture is established");
                for(String id:List.of("bone_barrage","gaster_blaster","sans_blue_soul","shortcut","sans_soul_restoration",OsteoforgeSkillRules.ID)){
                    var ability=PowerCatalog.get().abilities().get(id);
                    h.assertTrue(ability!=null&&NativeHunterAccess.hasLearned(f.player,ability.name()),
                            "The qualified owner must actually own the native quest skill "+id);
                }
                arena.prepare();placePlayer();
                var patch=EpicFightCapabilities.getServerPlayerPatch(f.player);
                patch.toEpicFightMode(false);patch.setModelYRot(0,true);
                // Explicit pre-existing native Guard ownership is initial equipment,
                // not a production grant from Sans or from the God quest.
                patch.getSkill(SkillSlots.GUARD).setSkill(EpicFightSkills.GUARD.get());
                patch.setStamina(patch.getMaxStamina());
                maximum=HunterMana.maximum(f.player);f.state().Mana=maximum;f.state().MP=maximum;
                f.player.setHealth(f.player.getMaxHealth());
                net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
                // Initial neutral equipment keeps ordinary native inventory
                // deliveries in free slots instead of changing the empty hand
                // captured by Osteoforge. Preserve any already delivered item.
                if(f.player.getMainHandItem().isEmpty())f.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.STONE));
                f.player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(SololevelingModItems.LARGE_MANA_POTION.get(),4));
                h.onEachTick(()->{if(!closed)guard(()->{
                    f.player.doTick();f.acknowledgeNativeTeleports();
                    if(weapon==null)observeNativePreparation();
                });});
                later(TIMEOUT-5,()->h.fail("God quest native journey exceeded its bounded fixture budget: "+diagnostics()));
                waitFor("settled native combat arena",()->stablePreparationTicks>=2&&nativePreparationReady(),100,()->{
                    originalHand=handSnapshot();
                    paidCast(OsteoforgeSkillRules.ID);
                    weapon=OsteoforgeManifestation.current(f.player).orElseThrow();
                    waitFor("paid native weapon handoff",this::initialWeaponReady,80,()->{
                        LOGGER.info("SANS_GOD_QUEST_NATIVE paid handoff at tick {}, original hand {}, inventory {}",
                                clock(),originalHand,inventorySnapshot());
                        String started=SansGodQualification.start(f.player);
                        h.assertTrue(quest().started()&&quest().evidence().isEmpty(),"Real God quest starts with no historical certificate credit: "+started);
                        assertUnclaimed("A just-started quest");
                        beginRound();
                    });
                });
            });
        }

        void beginRound(){
            phase="encounter "+(round+1);
            LOGGER.info("SANS_GOD_QUEST_NATIVE starting {} at tick {}, mana {}",phase,clock(),HunterMana.current(f.player));
            placePlayer();
            pressure=enemy(f.player.position().add(6,0,0),true);
            if(round>0)h.assertTrue(clock()-previousRoundLastTick>600,
                    "A new encounter waits more than 600 ordinary useful-outcome-free ticks");
            castGoal("bone_barrage","bone",6,true,()->
                castGoal("gaster_blaster","blaster",8,true,()->
                    castGoal("sans_blue_soul","soul",5,false,()->spatial())));
        }

        void castGoal(String id,String branch,double distance,boolean resist,Runnable next){
            phase="round "+(round+1)+" "+branch;
            stageTarget(distance,resist);
            ready(()->{
                h.assertTrue(!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id),
                        "Only naturally expired native root cooldowns admit the next encounter: "+id);
                paidCast(id);
                waitFor("native "+branch+" quest observation",()->outcomes(branch)==round+1,120,next);
            });
        }

        void spatial(){
            phase="round "+(round+1)+" spatial";stageTarget(4,true);
            ready(()->{
                Vec3 before=f.player.position();paidCast("shortcut");
                h.assertTrue(f.player.position().distanceToSqr(before)>=4,"Actual paid Shortcut must move the real owner");
                f.acknowledgeNativeTeleports();
                waitFor("native travel quest observation",()->outcomes("spatial")==round+1,40,this::weaponForm);
            });
        }

        void weaponForm(){
            phase="round "+(round+1)+" native weapon";
            var wanted=OsteoforgeNativeForms.Form.values()[round];
            ready(()->{
                if(weapon.form().orElse(null)!=wanted){
                    var previous=weapon.form().orElseThrow();long generation=weapon.generation();
                    var next=OsteoforgeNativeForms.Form.values()[(previous.ordinal()+1)%OsteoforgeNativeForms.Form.values().length];
                    h.assertTrue(weapon.cycle(f.player,weapon.getUUID(),generation),"Idle paid source admits its original next native form: "+weaponStatus());
                    // The outgoing item remains legitimately manifested during
                    // the twelve-tick morph. Readiness alone is not completion:
                    // wait for the real new form and generation, never a second
                    // cycle request against an already active native handoff.
                    waitFor("native form handoff",()->weapon.manifested()&&weapon.form().orElse(null)==next
                            &&weapon.generation()==generation+1&&OsteoforgeNativeSwitchWindow.ready(f.player),70,this::weaponForm);
                    return;
                }
                stageTarget(1.7,true);
                later(2,()->{
                    var patch=EpicFightCapabilities.getServerPlayerPatch(f.player);
                    Vec3 previous=new Vec3(patch.getXOld(),patch.getYOld(),patch.getZOld());
                    h.assertTrue(previous.distanceToSqr(f.player.position())<.000001,"Original native collider history settles before the strike");
                    patch.setAttackTarget(target);float before=target.getHealth();
                    var combo=patch.getSkill(SkillSlots.COMBO_ATTACKS);
                    h.assertTrue(combo!=null&&combo.hasSkill()&&combo.requestCasting(patch,new CompoundTag()),
                            "Original "+wanted+" combo accepts its ordinary native request");
                    String form=wanted.name().toLowerCase(Locale.ROOT);
                    waitFor("real "+wanted+" collider hit and recovery",()->target.getHealth()<before
                                    &&outcomes("osteoforge")==round+1&&outcomes(form)==1&&OsteoforgeNativeSwitchWindow.ready(f.player),110,()->{
                        var hit=quest().evidence().get(PREFIX+form);
                        h.assertTrue(hit.targets().contains(target.getUUID()),"The original native weapon's actual victim owns the form witness");
                        heal();
                    });
                });
            });
        }

        void heal(){
            phase="round "+(round+1)+" hostile wound";stageTarget(1.7,true);
            ready(()->{
                h.assertTrue(!AbilityCooldowns.isOnCooldown(f.player,"huntersgates","sans_soul_restoration"),
                        "Restoration waits through its ordinary 600-tick native cooldown");
                float before=f.player.getHealth();
                f.player.hurt(f.player.damageSources().mobAttack(target),Math.max(4,f.player.getMaxHealth()*.10f));
                float wounded=f.player.getHealth();
                h.assertTrue(before-wounded>=1&&f.player.isAlive(),"A real hostile damage event must precede useful healing");
                ready(()->{
                    float beforeHeal=f.player.getHealth();paidCast("sans_soul_restoration");
                    h.assertTrue(f.player.getHealth()>beforeHeal,"The native paid heal restores actual missing health");
                    waitFor("native hostile-wound healing observation",()->outcomes("vitality")==round+1,40,()->{
                        if(round==2)defend();else finishRound();
                    });
                });
            });
        }

        void defend(){
            phase="original native Eclipse defense";stageTarget(1.7,true);
            // Preserve native damage recovery from the preceding real wound.
            later(25,()->ready(()->{
                var patch=EpicFightCapabilities.getServerPlayerPatch(f.player);
                h.assertTrue(weapon.form().orElseThrow()==OsteoforgeNativeForms.Form.ECLIPSE,"Native basic Guard uses its supported Eclipse category");
                var guardSkill=patch.getSkill(SkillSlots.GUARD);
                h.assertTrue(guardSkill.requestHold(patch,new CompoundTag())&&patch.isHoldingSkill(guardSkill.getSkill()),
                        "The actually learned native Guard enters its normal hold");
                later(2,()->{
                    float health=f.player.getHealth(),stamina=patch.getStamina();
                    f.player.hurt(f.player.damageSources().mobAttack(target),4);
                    h.assertTrue(f.player.getHealth()==health&&patch.getStamina()<stamina,
                            "Native Guard prevents a real incoming wound and consumes original stamina");
                    h.assertTrue(outcomes("defense")==1&&quest().evidence().get(PREFIX+"defense").targets().contains(target.getUUID()),
                            "Only the original paid weapon guard supplies the retained God-quest defense witness");
                    patch.resetHolding();ready(this::finishRound);
                });
            }));
        }

        void finishRound(){
            var earned=quest();
            LOGGER.info("SANS_GOD_QUEST_NATIVE completed encounter {} at tick {}: {}",round+1,clock(),earned.evidence());
            for(String branch:BRANCHES)h.assertTrue(outcomes(branch)==round+1,
                    "Each branch has exactly one useful outcome per real encounter: "+branch+" / "+diagnostics());
            Set<UUID> encounters=earned.evidence().get(PREFIX+"bone").encounters();
            for(String branch:BRANCHES)h.assertTrue(earned.evidence().get(PREFIX+branch).encounters().equals(encounters),
                    "All six branches share the native encounter owner's same identities: "+branch);
            h.assertTrue(encounters.size()==round+1&&encounters.containsAll(encounterIds),"Real quiet intervals create one new shared encounter each");
            encounterIds.clear();encounterIds.addAll(encounters);
            assertSavedDataRoundTrip();
            previousRoundLastTick=earned.lastTick();
            clearTargets();
            if(round<2){
                assertUnclaimed("Partial real quest evidence");
                var snapshot=earned.encode();
                later(650,()->{
                    h.assertTrue(quest().encode().equals(snapshot),"Ordinary quiet time cannot fabricate another quest outcome");
                    round++;beginRound();
                });
                return;
            }
            phase="earned quest claim";
            h.assertTrue(earned.complete()&&!earned.claimed()&&earned.evidence().size()==10,
                    "All ten authored goals complete only after three real encounters, three forms and native defense");
            int retained=earned.evidence().values().stream().mapToInt(ChallengeProgress::outcomes).sum();
            long distinct=earned.evidence().values().stream().flatMap(p->p.events().stream()).distinct().count();
            h.assertTrue(retained==22&&distinct==19,"Nineteen actual useful events retain exactly 22 bounded goal receipts");
            String before=earned.encode();String claimed=SansGodQualification.claim(f.player);
            h.assertTrue(SansGodQualification.qualified(f.player)&&quest().claimed(),"Normal production quest claim accepts the actually earned journal: "+claimed);
            h.assertTrue(!SansQualification.godQualified(f.player)&&!SansAuthorityProgression.hasClaimedAscension(f.player),
                    "Even genuine God qualification leaves the independent Ascension trial unfinished");
            var armageddon=SansMenuNetwork.snapshot(f.player,false).abilities().stream().filter(a->a.id().equals("sans_gaster_armageddon")).findFirst().orElseThrow();
            h.assertTrue(!armageddon.lock().isBlank(),"Armageddon stays locked before actual independent Ascension completion");
            String completed=quest().encode();SansGodQualification.claim(f.player);
            h.assertTrue(quest().encode().equals(completed)&&!before.equals(completed),"The real earned claim is a single immutable transition");
            assertSavedDataRoundTrip();
            double spent=receipts.stream().mapToDouble(NativeCastCommits.Receipt::paidAmount).sum();
            h.assertTrue(HunterMana.maximum(f.player)==maximum&&Math.abs(maximum+restored-HunterMana.current(f.player)-spent)<.001,
                    "Every consumed mana unit has an original paid cast receipt; replenishment comes only from consumed native items");
            h.assertTrue(receipts.size()==16&&receipts.stream().map(NativeCastCommits.Receipt::eventId).distinct().count()==16,
                    "One manifestation and fifteen actual family casts retain distinct original native payments");
            h.assertTrue(potionCount()==4-potions,"Native mana replenishment consumes its actual finite supplied inventory");
            phase="native equipment cleanup";
            PowerCombat.clear(f.player);
            h.assertTrue(weapon.isRemoved()&&OsteoforgeManifestation.current(f.player).isEmpty()
                            &&!f.player.hasData(OsteoforgeEquipmentEscrow.STATE)&&handSnapshot().equals(originalHand),
                    "Ordinary production cleanup restores the exact pre-cast hand and selected slot before fixture recovery: expected "
                            +originalHand+", actual "+handSnapshot());
            close();h.succeed();
        }

        void assertUnclaimed(String label){
            String before=quest().encode();double mana=HunterMana.current(f.player);
            SansGodQualification.claim(f.player);
            h.assertTrue(!SansGodQualification.qualified(f.player)&&!SansQualification.godQualified(f.player)
                            &&quest().encode().equals(before)&&HunterMana.current(f.player)==mana,
                    label+" cannot claim God qualification, alter evidence or mint resources");
        }

        void paidCast(String id){
            replenishIfNeeded(id);
            double before=HunterMana.current(f.player);int count=receipts.size();
            try(var observation=NativeCastCommits.observe(f.player,80,receipts::add).orElseThrow()){
                h.assertTrue(HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get(id).name()),
                        "The ordinary native registry admits the learned paid action: "+id+" / "+diagnostics());
            }
            h.assertTrue(receipts.size()==count+1&&receipts.getLast().abilityId().equals(id)
                            &&receipts.getLast().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                            &&receipts.getLast().paidAmount()>0&&HunterMana.current(f.player)==before-receipts.getLast().paidAmount()
                            &&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id),
                    "A single original native payment and cooldown fund "+id);
        }

        void replenishIfNeeded(String id){
            double before=HunterMana.current(f.player);
            double cost=id.equals(OsteoforgeSkillRules.ID)?OsteoforgeSkillRules.price(maximum)
                    :HunterMana.cost(f.player,com.huntersandgates.power.PowerAbilities.byId(id).cost());
            if(before>=cost)return;
            var stack=f.player.getOffhandItem();int count=stack.getCount();
            h.assertTrue(stack.is(SololevelingModItems.LARGE_MANA_POTION.get())&&count>0,"The finite initial native mana potions must cover this scripted journey");
            h.assertTrue(before+10000<=maximum,"Use the original large potion only within a genuine non-overfilling native mana window");
            var held=f.player.getMainHandItem();
            f.player.gameMode.useItem(f.player,f.player.serverLevel(),stack,InteractionHand.OFF_HAND);
            double after=HunterMana.current(f.player);
            h.assertTrue(potionCount()==count-1&&after==before+10000&&after<=maximum&&f.player.getMainHandItem()==held,
                    "Original native offhand item use consumes one potion and restores only its real bounded mana effect");
            potions++;restored+=after-before;
            h.assertTrue(after>=cost,"The actual native consumable must fund the next paid action");
        }

        void assertSavedDataRoundTrip(){
            var factory=new SavedData.Factory<PowerPolicySavedData>(()->new PowerPolicySavedData(PowerPolicy.defaults(),false),PowerPolicySavedData::load,null);
            var saved=f.player.server.overworld().getDataStorage().get(factory,PowerPolicySavedData.NAME);
            h.assertTrue(saved!=null&&saved.healthy(),"The existing native world owner stores the earned quest");
            var tag=saved.save(new CompoundTag(),f.player.registryAccess());
            var loaded=PowerPolicySavedData.load(tag.copy(),f.player.registryAccess());
            var roundTrip=loaded.save(new CompoundTag(),f.player.registryAccess());
            h.assertTrue(loaded.healthy()&&roundTrip.equals(tag),"Native world SavedData serialization preserves all prior ownership and newly earned quest witnesses");
            var ledger=AuthorityLedger.decode(roundTrip.getList("authority_fragments",Tag.TAG_STRING).stream().map(Tag::getAsString).toList(),
                    roundTrip.getList("authority_quests",Tag.TAG_STRING).stream().map(Tag::getAsString).toList());
            var holder=PowerHolder.player(f.player.getUUID());
            h.assertTrue(ledger.quest(holder).equals(quest().encode())&&ledger.attuned(holder).filter(v->v.authority()!=null&&v.ascension()==null).isPresent(),
                    "Partial/completed quest evidence survives native save/load alongside consumed fragment and Authority, without manufacturing Ascension");
        }

        SansGodQualificationQuest quest(){return SansAuthorityProgression.godQuest(f.player).flatMap(v->SansGodQualificationQuest.decode(f.player.getUUID(),v)).orElseThrow();}
        int outcomes(String name){return quest().evidence().getOrDefault(PREFIX+name,ChallengeProgress.EMPTY).outcomes();}
        long clock(){return f.player.server.overworld().getGameTime();}
        int potionCount(){var stack=f.player.getOffhandItem();return stack.is(SololevelingModItems.LARGE_MANA_POTION.get())?stack.getCount():0;}
        HandSnapshot handSnapshot(){return new HandSnapshot(f.player.getInventory().selected,
                f.player.getMainHandItem().saveOptional(f.player.registryAccess()).toString());}
        String inventorySnapshot(){
            var inventory=f.player.getInventory();var entries=new ArrayList<String>();
            for(int slot=0;slot<inventory.getContainerSize()&&entries.size()<8;slot++){
                var stack=inventory.getItem(slot);if(!stack.isEmpty())entries.add(slot+"="+stack);
            }
            return entries.toString();
        }
        String diagnostics(){return "phase="+phase+", round="+round+", gameTime="+clock()+", mana="+HunterMana.current(f.player)
                +", action="+NativeActionCastGate.reason(f.player)+", player="+f.player.position()+", target="+(target==null?"none":target.position()+" hp="+target.getHealth())
                +", originalHand="+originalHand+", weapon="+weaponStatus()+", evidence="+quest().evidence();}
        String weaponStatus(){return weapon==null?"none":"form="+weapon.form()+", generation="+weapon.generation()
                +", manifested="+weapon.manifested()+", funded="+weapon.fundedActive()+", lease="+weapon.leaseValid()
                +", removed="+weapon.isRemoved()+", age="+weapon.controllerAge()+", sourcePos="+weapon.position()+", visual="+weapon.visualFrame();}
        boolean nativePreparationReady(){
            var p=f.player;var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            return patch!=null&&p.serverLevel().isPositionEntityTicking(p.blockPosition())
                    &&PowerCombat.isLoadedAndUnobstructed(p.serverLevel(),p,p.getBoundingBox())
                    &&new Vec3(patch.getXOld(),patch.getYOld(),patch.getZOld()).distanceToSqr(p.position())<.000001
                    &&NativeActionCastGate.reason(p)==null&&OsteoforgeNativeSwitchWindow.ready(p);
        }
        void observeNativePreparation(){
            // Relocation and mode/equipment setup must settle through original
            // player updates on two distinct server ticks before the first paid
            // source. This shares the existing preparation budget; no native
            // history, action state, controller or resource is advanced here.
            long now=clock();if(preparationTick==now)return;
            boolean stable=preparationTick==now-1&&preparationPosition!=null
                    &&preparationPosition.distanceToSqr(f.player.position())<.000001;
            stablePreparationTicks=nativePreparationReady()?(stable?Math.min(2,stablePreparationTicks+1):1):0;
            preparationTick=now;preparationPosition=f.player.position();
        }
        boolean initialWeaponReady(){
            // Retain only the latest live observation. Retirement clears the
            // production visual/funding state, so a later timeout loses useful
            // evidence; it must not trigger a replacement cast or extra ticks.
            h.assertTrue(!weapon.isRemoved(),"Initial paid native source retired: "+weaponStatus()
                    +"; original hand: "+originalHand+"; last live observation: "+lastInitialWeaponSnapshot);
            var p=f.player;var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            boolean switchReady=OsteoforgeNativeSwitchWindow.ready(p);
            lastInitialWeaponSnapshot="tick="+clock()+", playerTick="+p.tickCount+", player="+p.position()
                    +", previousNative="+(patch==null?"none":new Vec3(patch.getXOld(),patch.getYOld(),patch.getZOld()))
                    +", action="+NativeActionCastGate.reason(p)+", switchReady="+switchReady
                    +", bodyReady="+PowerCombat.isLoadedAndUnobstructed(p.serverLevel(),p,p.getBoundingBox())
                    +", slot="+p.getInventory().selected+", held="+p.getMainHandItem()+", inventory="+inventorySnapshot()+", source="+weaponStatus();
            return weapon.manifested()&&switchReady;
        }
        void ready(Runnable action){waitFor("native action recovery",()->NativeActionCastGate.reason(f.player)==null
                &&OsteoforgeNativeSwitchWindow.ready(f.player),100,action);}
        void waitFor(String label,BooleanSupplier condition,int remaining,Runnable next){
            if(condition.getAsBoolean()){later(1,next);return;}
            h.assertTrue(remaining>0,label+" did not complete using ordinary server ticks: "+diagnostics());
            later(1,()->waitFor(label,condition,remaining-1,next));
        }
        void stageTarget(double distance,boolean resist){
            if(target!=null){target.discard();targets.remove(target);target=null;}
            placePlayer();target=enemy(f.player.position().add(0,0,distance),resist);
            if(pressure!=null&&!pressure.isRemoved())pressure.setPos(f.player.position().add(6,0,0));
        }
        void placePlayer(){
            var at=arena.origin.offset(8,2,8);f.player.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
            f.player.setDeltaMovement(Vec3.ZERO);f.player.fallDistance=0;f.player.setNoGravity(false);f.player.setOnGround(true);
            f.player.setYRot(0);f.player.setXRot(0);f.player.setYHeadRot(0);
            var patch=EpicFightCapabilities.getServerPlayerPatch(f.player);if(patch!=null)patch.setModelYRot(0,true);
        }
        LivingEntity enemy(Vec3 at,boolean resist){
            var mob=EntityType.HUSK.create(f.player.serverLevel());h.assertTrue(mob!=null,"The native hostile type must exist");
            mob.setPos(at);mob.setNoAi(true);mob.setNoGravity(true);mob.setPersistenceRequired();
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);mob.setHealth(1000);
            mob.getAttribute(Attributes.ARMOR).setBaseValue(0);mob.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
            mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(resist?1:0);
            h.assertTrue(f.player.serverLevel().addFreshEntity(mob),"The real native hostile is admitted in the loaded encounter arena");
            targets.add(mob);return mob;
        }
        void clearTargets(){targets.forEach(LivingEntity::discard);targets.clear();target=null;pressure=null;}
        void later(int ticks,Runnable action){h.runAfterDelay(ticks,()->{if(!closed)guard(action);});}
        void guard(Runnable action){try{action.run();}catch(RuntimeException|Error error){
            LOGGER.error("SANS_GOD_QUEST_NATIVE failed during "+phase+" at tick "+clock()+", owner="+f.player.position()+", mana="+HunterMana.current(f.player),error);
            close();throw error;
        }}
        @Override public void close(){
            if(closed)return;closed=true;
            try{PowerCombat.clear(f.player);OsteoforgeEquipmentEscrow.recover(f.player);clearTargets();SansAuthorityQualificationFixture.releaseNativeClaim(f.player);f.close();}
            finally{arena.close();}
        }
    }

    /** Original Epic Fight colliders use float world transforms. Keep this
     * one scripted fixture at precise isolated coordinates, preserving terrain
     * and the original entity-ticking/chunk admission requirements. */
    private static final class Arena implements AutoCloseable {
        private record Changed(BlockState before,BlockState placed){}
        final ServerLevel level;
        final BlockPos origin=new BlockPos(1024,-60,1024);
        final Map<BlockPos,Changed> changed=new LinkedHashMap<>();
        final Set<Long> forced=new LinkedHashSet<>();
        Arena(ServerLevel level){this.level=level;}
        void prepare(){
            var center=new ChunkPos(origin.offset(8,2,8));
            for(int x=center.x-1;x<=center.x+1;x++)for(int z=center.z-1;z<=center.z+1;z++){
                long key=ChunkPos.asLong(x,z);if(!level.getForcedChunks().contains(key)){level.setChunkForced(x,z,true);forced.add(key);}
            }
            for(int x=center.x-2;x<=center.x+2;x++)for(int z=center.z-2;z<=center.z+2;z++)level.getChunk(x,z,ChunkStatus.FULL,true);
            for(int x=2;x<=26;x++)for(int z=2;z<=26;z++)for(int y=1;y<=5;y++){
                var pos=origin.offset(x,y,z);var before=level.getBlockState(pos);var placed=(y==1?Blocks.STONE:Blocks.AIR).defaultBlockState();
                if(!before.equals(placed)){
                    if(level.getBlockEntity(pos)!=null)throw new AssertionError("Native quest fixture cannot overwrite a block entity");
                    changed.put(pos,new Changed(before,placed));level.setBlock(pos,placed,2);
                }
            }
        }
        @Override public void close(){
            changed.forEach((pos,value)->{if(level.getBlockState(pos).equals(value.placed()))level.setBlock(pos,value.before(),2);});changed.clear();
            for(long key:forced)level.setChunkForced(ChunkPos.getX(key),ChunkPos.getZ(key),false);forced.clear();
        }
    }
}
