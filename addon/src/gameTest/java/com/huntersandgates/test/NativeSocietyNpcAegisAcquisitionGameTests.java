package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.equipment.ArtifactContent;
import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.equipment.UniqueAegisLedger;
import com.huntersandgates.equipment.UniqueAegisService;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.NpcAegisEscrow;
import com.huntersandgates.society.commerce.NpcArtifactUse;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import fr.saruki.slrdungeons.config.SlrGameRules;
import fr.saruki.slrdungeons.dungeon.DivineAltars;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import fr.saruki.slrdungeons.progress.GodDominion;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.SharedConstants;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.entity.Portal12Entity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/**
 * Separate fresh-world first discovery. A genuinely admitted native party
 * creates the NPC body; actual player altar strikes open the original divine
 * window; real NPC melee kills the untouched boss. No reward event, party tag,
 * participant, boss health, unique token or access privilege is manufactured.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyNpcAegisAcquisitionGameTests {
    public static final String PROPERTY="huntersgates.npcAegisAcquisition";
    public static final String TEST="huntersgates:npc_aegis_native_acquisition";
    private static final String BATCH="huntersgates_npc_aegis_native_acquisition";
    private static final Path EVIDENCE=Path.of("npc-aegis-acquisition-evidence.json");

    @GameTestGenerator public static Collection<TestFunction> actualNpcAcquisition(){
        return Boolean.getBoolean(PROPERTY)?List.of(new TestFunction(BATCH,TEST,"huntersgates:empty",16_000,0,true,
            NativeSocietyNpcAegisAcquisitionGameTests::run)):List.of();
    }
    @BeforeBatch(batch=BATCH) public static void prepareCapital(ServerLevel level){
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }
    @AfterBatch(batch=BATCH) public static void restoreCapital(ServerLevel level){
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }
    private static void run(GameTestHelper helper){
        Fixture[] current={null};boolean[] closed={false};long started=System.nanoTime();
        Runnable close=()->{if(!closed[0]){closed[0]=true;if(current[0]!=null)current[0].close();}};
        helper.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo info){}
            public void testPassed(GameTestInfo info,GameTestRunner runner){close.run();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){close.run();}
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){close.run();}
        });
        helper.onEachTick(()->{
            if(closed[0])return;
            try{
                helper.assertTrue(System.nanoTime()-started<TimeUnit.SECONDS.toNanos(240),
                    "Real NPC acquisition stays within its finite wall-clock bound: "+(current[0]==null?"capital":current[0].status()));
                if(current[0]==null){
                    if(!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel()))return;
                    current[0]=new Fixture(helper);current[0].prepare();
                }else if(current[0].tick()){close.run();helper.succeed();}
            }catch(Throwable failure){
                try{close.run();}catch(Throwable cleanup){failure.addSuppressed(cleanup);}
                if(failure instanceof RuntimeException runtime)throw runtime;
                throw new IllegalStateException("Native NPC first discovery failed",failure);
            }
        });
    }

    static final class Fixture extends NativeSocietyGodAcquisitionGameTests.Fixture {
        final List<SocietyHunterProfile> profiles=new ArrayList<>();
        final Set<HunterEntity> nativeHelpers=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        Consumer<EntityJoinLevelEvent> helperObserver;
        Consumer<EntityLeaveLevelEvent> helperRemovalObserver;
        SocietyHunterProfile finderProfile;
        HunterEntity raidBody,homeBody;
        NativeAegisDiscovery.NpcParty admittedParty;
        Mob threat;
        CommerceState commerce;
        Lot frame,core,alternative;
        UUID originalDrop;
        long openingCycle,framePaid,npcGoldBeforeBid,usedAt,readyAt,uniqueRevision;
        int afterPhase,altarStrikes,npcRefusals,navigationSteps;
        long lastNavigationTick=Long.MIN_VALUE;
        double largestNavigationStep;
        boolean copiedDropDenied,missingRosterDenied,nativeReturn,wardObserved,staleBearerDenied,tradeObserved;
        ItemStack usedBearer;

        Fixture(GameTestHelper helper){super(helper);}
        @Override String runProperty(){return PROPERTY;}
        @Override String runDirectory(){return "gametest-npc-aegis-acquisition";}
        @Override Path evidenceFile(){return EVIDENCE;}
        @Override LivingEntity damageActor(){return raidBody;}
        @Override UUID finder(){return finderProfile.hunterId;}
        @Override ResourceKey<DamageType> attackType(){return DamageTypes.MOB_ATTACK;}
        @Override boolean nativeAttackFrame(StackWalker.StackFrame frame){
            return frame.getClassName().equals(Mob.class.getName())&&frame.getMethodName().equals("doHurtTarget");
        }
        @Override void beforeEntry(){
            commerce=SocietyServices.state(server).commerce();openingCycle=civic.data.getSimulationCycle();
            for(int i=0;i<8;i++){
                var p=new SocietyHunterProfile(UUID.randomUUID(),null,"Native Aegis party "+i,"S","Fighter");
                p.markIndependent();p.level=HunterProgressionRules.naturalMaxLevel(p.rank);p.potential=100;
                HunterProgressionRules.ensureAwakeningPowerModel(p);HunterProgressionRules.recalculatePower(p);
                p.marketGold=100_000;p.greed=20;p.aggression=0;
                civic.data.putHunterProfile(p);profiles.add(p);
                civic.countries.enroll(p.hunterId,false,"",hunter.player.getX(),hunter.player.getZ(),true,null,openingCycle);
                helper.assertTrue(p.isAvailableForPublicContract(home.getGameTime())&&HunterProgressionRules.rankScore(p.rank)==6,
                    "Each controlled helper stays within the real human S licence and native public-contract policy");
            }
            // Ordinary prerequisite stock only, explicitly provisioned before
            // any encounter. Actual escrow/payment transfers these originals.
            hunter.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ArtifactContent.AEGIS_FRAME.get()));
            var listed=CommerceService.openAuction(hunter.player,civic.data,commerce,20,7);
            helper.assertTrue(listed.ok()&&hunter.player.getMainHandItem().isEmpty(),"The original prerequisite frame enters the real auction");
            frame=commerce.lot(listed.id());
            hunter.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ArtifactContent.GUARDIAN_PENDANT.get()));
            helperObserver=event->{
                if(event.getLevel()==dungeon&&event.getEntity() instanceof HunterEntity body
                    &&StackWalker.getInstance().walk(frames->frames.anyMatch(f->f.getClassName().equals(GateEntryManager.class.getName())
                        &&f.getMethodName().equals("spawnRaidHelpers"))))nativeHelpers.add(body);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,EntityJoinLevelEvent.class,helperObserver);
            helperRemovalObserver=event->{
                if(event.getEntity()==raidBody)LogUtils.getLogger().info("HG_NPC_ORIGINAL_HELPER_REMOVED {} caller={}",status(),
                    StackWalker.getInstance().walk(frames->frames.limit(32).map(Object::toString).toList()));
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,EntityLeaveLevelEvent.class,helperRemovalObserver);
        }
        @Override void confirmEntry(){
            GateEntryManager.handleAction(hunter.player,gate.getStringUUID(),"public_team");
            var pending=hunter.player.getPersistentData().getList("hs_gate_pending_helpers",Tag.TAG_COMPOUND);
            helper.assertTrue(pending.size()>=8,"The actual God public-party assessment selects its required native helpers");
            GateEntryManager.handleAction(hunter.player,gate.getStringUUID(),"confirm_public_team");
            helper.assertTrue(hunter.player.getPersistentData().getString("hs_active_gate_party_type").equals("PUBLIC_PARTY"),
                "The admitted native party is a real public roster, never a fabricated NPC God entrant");
        }
        @Override boolean readyForBoss(){
            var rows=hunter.player.getPersistentData().getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
            if(rows.size()<8)return false;
            if(raidBody!=null)return true;
            for(int i=0;i<rows.size();i++){
                var row=rows.getCompound(i);
                if(!row.hasUUID("id")||!row.hasUUID("profile")||!(dungeon.getEntity(row.getUUID("id")) instanceof HunterEntity body))return false;
                helper.assertTrue(nativeHelpers.contains(body),"Only the donor's observed actual helper spawn supplies raid bodies");
                var p=civic.data.getHunterProfile(row.getUUID("profile"));
                if(raidBody==null&&profiles.contains(p)){raidBody=body;finderProfile=p;}
                // The fixture moves directly to the original boss room. Keep
                // these same native bodies loaded until their own combat move;
                // never recreate a helper after chunk unload or native removal.
                force(body.chunkPosition().x,body.chunkPosition().z);
                body.setInvulnerable(true); // Controlled helper survival, never boss state or damage.
            }
            helper.assertTrue(raidBody!=null,"A controlled naturally bounded S helper was selected by native matchmaking");
            for(var body:nativeHelpers)if(body!=raidBody)body.setNoAi(true);
            admittedParty=NativeAegisDiscovery.npcParty(raidBody,instance.id());
            helper.assertTrue(admittedParty!=null
                    &&!instance.participants().contains(finderProfile.hunterId),
                "The exact helper is authorized through the actual player participant and native roster, without adding an NPC participant");
            return true;
        }
        @Override boolean moveToEncounter(Vec3 position)throws Exception{return moveWithinOriginalParty(position);}
        boolean moveWithinOriginalParty(Vec3 position)throws Exception{
            // Native entry transition tracking intentionally retires helpers
            // after a large player teleport. Exercise controlled navigation in
            // small per-tick steps, without rewriting that native tracking or
            // selecting a replacement body after a transition.
            helper.assertTrue(raidBody!=null&&raidBody.isAlive()&&!raidBody.isRemoved()
                    &&dungeon.getEntity(raidBody.getUUID())==raidBody&&admittedParty.body().equals(raidBody.getUUID())
                    &&hunter.player.getPersistentData().hasUUID("hs_active_gate_party_id")
                    &&admittedParty.party().equals(hunter.player.getPersistentData().getUUID("hs_active_gate_party_id")),
                "Controlled navigation retains the exact original live native helper and admitted party: "+status());
            var delta=position.subtract(hunter.player.position());double distance=delta.length();
            if(distance<.001)return true;
            long now=home.getGameTime();if(lastNavigationTick==now)return false;
            double step=Math.min(4,distance);
            super.move(hunter.player.position().add(delta.scale(step/distance)));
            lastNavigationTick=now;navigationSteps++;largestNavigationStep=Math.max(largestNavigationStep,step);
            return distance<=4;
        }
        @Override void fight(long now)throws Exception{
            helper.assertTrue(now-stageTick<10_000&&attacks<400&&raidBody.isAlive(),"Real native NPC combat is finite: "+status());
            var god=(DungeonMobEntity)boss;
            if(!ordinaryMeleeRefused){
                if(!GodDominion.refuses(god,raidBody.damageSources().mobAttack(raidBody)))return;
                raidBody.teleportTo(boss.getX()+2.2,boss.getY(),boss.getZ());raidBody.setDeltaMovement(Vec3.ZERO);
                helper.assertTrue(raidBody.hasLineOfSight(boss)&&raidBody.distanceToSqr(boss)<9,"The refused NPC attack has ordinary reach");
                raidBody.doHurtTarget(boss);npcRefusals++;
                helper.assertTrue(boss.getHealth()==initialBossHealth&&nativeHits==0
                    &&dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE),
                    "The real native God protection refuses NPC melee; no divine licence or weapon exception is granted");
                ordinaryMeleeRefused=true;return;
            }
            if(!DivineAltars.isOpen(god)){
                if(now%2!=0)return;
                for(int i=0;i<DivineAltars.altarCount(god);i++){
                    var altar=DivineAltars.interaction(god,i);if(altar==null||altar.isRemoved())continue;
                    if(!moveWithinOriginalParty(altar.position().add(0,0,1.2)))return;
                    helper.assertTrue(hunter.player.canInteractWithEntity(altar,0)&&hunter.player.hasLineOfSight(altar),
                        "Every native altar strike comes from a real player in reach of the original interaction body");
                    hunter.player.attack(altar);altarStrikes++;return;
                }
                return;
            }
            if(lastAttack!=Long.MIN_VALUE&&now-lastAttack<20)return;
            var approach=attackPosition();if(!moveWithinOriginalParty(approach.add(0,0,1)))return;
            raidBody.teleportTo(approach.x,approach.y,approach.z);raidBody.setDeltaMovement(Vec3.ZERO);
            helper.assertTrue(lair.bounds().contains(raidBody.blockPosition())&&raidBody.hasLineOfSight(boss)
                    &&raidBody.distanceToSqr(boss)<9&&admittedParty.equals(NativeAegisDiscovery.npcParty(raidBody,instance.id()))
                    &&!GodDominion.refuses(god,raidBody.damageSources().mobAttack(raidBody)),
                "Real NPC melee is permitted only by the untouched native altar window and original admitted helper body");
            lastAttack=now;attacks++;raidBody.doHurtTarget(boss);
        }
        @Override boolean afterDrops(long now)throws Exception{
            helper.assertTrue(now-stageTick<4000,"Native post-discovery custody completes within its bounded journey: "+status());
            if(afterPhase==0){
                var drop=originalDrops.stream().filter(value->value.getUUID().equals(originalDrop)
                    ||value.getItem().is(ArtifactContent.AEGIS_CORE.get())).findFirst().orElseThrow();
                if(originalDrop==null){
                    originalDrop=drop.getUUID();
                    helper.assertTrue(dungeon.getEntity(originalDrop)==drop,"The witnessed original core joined the native level");
                    nativeDropJoined=true;
                    var copied=new ItemEntity(dungeon,drop.getX(),drop.getY(),drop.getZ(),drop.getItem().copy());
                    copied.getPersistentData().merge(drop.getPersistentData().copy());copied.setNoPickUpDelay();
                    helper.assertTrue(dungeon.addFreshEntity(copied),"Negative duplicate has its own physical entity identity");
                    copiedDropDenied=NativeAegisDiscovery.npcCoreOwner(raidBody,copied)==null&&!NpcAegisEscrow.collectCore(raidBody,copied);
                    copied.discard();
                    var active=hunter.player.getPersistentData();var exact=active.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND).copy();
                    active.remove("hs_active_gate_npcs");
                    missingRosterDenied=NativeAegisDiscovery.npcParty(raidBody,instance.id())==null
                        &&!NpcAegisEscrow.collectCore(raidBody,drop);
                    active.put("hs_active_gate_npcs",exact);
                    helper.assertTrue(copiedDropDenied&&missingRosterDenied&&NativeAegisDiscovery.npcParty(raidBody,instance.id())!=null,
                        "Copied drop identity and absent original body membership fail closed; restoring the exact native record restores only existing authority");
                }
                raidBody.setTarget(null);raidBody.teleportTo(drop.getX(),drop.getY(),drop.getZ());
                core=commerce.lot(originalDrop);
                if(core==null)return false; // The production native entity tick performs collection.
                helper.assertTrue(drop.isRemoved()&&drop.getItem().isEmpty()&&core.owner.equals(Owner.hunter(finder()))
                    &&ItemStack.matches(originalCore,read(core))&&hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get())==0
                    &&!UniqueAegisLedger.get(server).issued(),
                    "The NPC physically collects the sole original before the player; the raid body cannot restore it from a nonexistent home lease");
                var portals=dungeon.getEntitiesOfClass(Portal12Entity.class,hunter.player.getBoundingBox().inflate(192),
                    value->value.getPersistentData().getString("slr_dungeon_instance").equals(instance.id().toString()));
                if(portals.isEmpty())return false;
                helper.assertTrue(portals.size()==1,"Native boss completion creates one original scoped return portal");
                if(!moveWithinOriginalParty(portals.getFirst().position()))return false;
                portals.getFirst().mobInteract(hunter.player,InteractionHand.MAIN_HAND);
                afterPhase=1;return false;
            }
            if(afterPhase==1){
                if(hunter.player.serverLevel()!=home||hunter.player.getPersistentData().hasUUID("hs_active_gate"))return false;
                if(hunter.player.isChangingDimension())SanctuaryRecoveryControls.acknowledgeTravel(helper,hunter.player);
                nativeReturn=true;
                if(homeBody==null){
                    HunterPresenceManager.materializeNearPlayer(hunter.player,finderProfile);
                    if(finderProfile.presenceEntityId!=null&&home.getEntity(finderProfile.presenceEntityId) instanceof HunterEntity body)homeBody=body;
                    if(homeBody==null)return false;
                    helper.assertTrue(homeBody!=raidBody&&raidBody.isRemoved()&&HunterPresenceManager.profileFor(civic.data,homeBody)==finderProfile,
                        "The native return retires the raid body and the donor materializes the same profile's canonical presence");
                    homeBody.setInvulnerable(true);npcGoldBeforeBid=finderProfile.marketGold;
                    civic.data.nextSimulationCycle();
                }
                if(!Owner.hunter(finder()).equals(frame.bidder))return false;
                framePaid=frame.bid;
                helper.assertTrue(framePaid>=20&&finderProfile.marketGold==npcGoldBeforeBid-framePaid
                    &&frame.owner.equals(Owner.player(hunter.player.getUUID()))&&!UniqueAegisLedger.get(server).issued(),
                    "The production NPC decision debits its native funds for the original frame, without granting an unpaid item");
                // Also acquire an actual replacement reserve for the later
                // existing seven-day resale preference; no replacement is minted.
                helper.assertTrue(hunter.player.getMainHandItem().is(ArtifactContent.GUARDIAN_PENDANT.get()),
                    "The original pre-encounter replacement prerequisite is still held by its real seller");
                var necklace=CommerceService.openAuction(hunter.player,civic.data,commerce,10,1);
                helper.assertTrue(necklace.ok()&&hunter.player.getMainHandItem().isEmpty(),"The replacement original enters native escrow once");
                alternative=commerce.lot(necklace.id());
                helper.assertTrue(CommerceService.bidHunter(server,civic.data,commerce,finder(),alternative.id,10).ok(),
                    "The same native wallet funds the existing original alternative necklace");
                while(civic.data.getSimulationCycle()<frame.endsCycle)civic.data.nextSimulationCycle();
                drain();afterPhase=2;return false;
            }
            if(afterPhase==2){
                if(!UniqueAegisLedger.get(server).issued())return false;
                var claim=UniqueAegisLedger.get(server).current().orElseThrow();
                helper.assertTrue(claim.owner().equals(finder())&&claim.revision()==0&&claim.identity().equals(UniqueAegisLedger.get(server).discovery().orElseThrow().identity())
                    &&frame.uniqueAegis&&frame.owner.equals(Owner.hunter(finder()))&&frame.reserve==framePaid
                    &&core.status==LotStatus.CLAIMED&&core.stack.isEmpty()&&alternative.owner.equals(Owner.hunter(finder()))
                    &&UniqueAegisService.authorized(claim,finder(),read(frame))&&soleUnique()==1,
                    "One original core plus the funded original frame becomes the same globally unique NPC-owned relic; the actual input cost is retained");
                threat=EntityType.ZOMBIE.create(home);helper.assertTrue(threat!=null,"Native hostile fixture exists");
                threat.setPos(homeBody.getX()+2,homeBody.getY(),homeBody.getZ());threat.setNoAi(true);
                helper.assertTrue(home.addFreshEntity(threat),"Real hostile body joins the same level");
                homeBody.setHealth(homeBody.getMaxHealth()*.4F);homeBody.setTarget(threat);
                helper.assertTrue(NpcArtifactUse.tick(homeBody),"The real NPC decision uses its own original first-discovered relic");
                var used=UniqueAegisLedger.get(server).current().orElseThrow();usedBearer=read(frame).copy();
                usedAt=home.getGameTime();readyAt=used.readyAt();uniqueRevision=used.revision();
                wardObserved=homeBody.hasEffect(MobEffects.ABSORPTION)&&homeBody.getAbsorptionAmount()>0;
                helper.assertTrue(wardObserved&&used.revision()==1&&readyAt==usedAt+UniqueAegisService.COOLDOWN
                    &&frame.accessorySlot.equals("necklace")&&UniqueAegisService.authorized(used,finder(),usedBearer),
                    "Actual NPC ward application rotates the sole bearer token and establishes the full world cooldown");
                threat.discard();homeBody.setTarget(null);homeBody.setHealth(homeBody.getMaxHealth());
                afterPhase=3;return false;
            }
            if(afterPhase==3){
                if(home.getGameTime()-usedAt<=220||homeBody.hasEffect(MobEffects.ABSORPTION))return false;
                helper.assertTrue(homeBody.getAbsorptionAmount()==0&&homeBody.getTarget()==null,"The original finite ward expires normally before idle resale");
                while(civic.data.getSimulationCycle()<Math.max(frame.ownedSinceCycle,frame.endsCycle)+7)civic.data.nextSimulationCycle();
                drain();
                if(frame.status!=LotStatus.AUCTION)return false;
                var listed=UniqueAegisLedger.get(server).current().orElseThrow();
                helper.assertTrue(frame.accessorySlot.isEmpty()&&alternative.status==LotStatus.STORED
                    &&frame.reserve==framePaid&&listed.readyAt()==readyAt&&listed.revision()==uniqueRevision+1,
                    "The existing seven-day native decision lists the exact used relic only with an actual replacement and preserves cooldown/input price floor");
                staleBearerDenied=!UniqueAegisService.authorized(listed,finder(),usedBearer);
                helper.assertTrue(staleBearerDenied&&CommerceService.bid(hunter.player,civic.data,commerce,frame.id,frame.reserve).ok(),
                    "An actual funded buyer can bid on the NPC's first-discovered original while the stale held token is rejected");
                while(civic.data.getSimulationCycle()<frame.endsCycle)civic.data.nextSimulationCycle();
                drain();
                helper.assertTrue(frame.owner.equals(Owner.player(hunter.player.getUUID()))
                    &&CommerceService.claimLot(hunter.player,civic.data,commerce,frame.id).ok(),
                    "Normal native settlement and inventory claim transfers the same original to the player after NPC discovery, use and sale");
                tradeObserved=true;reloadAndVerify();writeNpcEvidence();return true;
            }
            throw new IllegalStateException("Unexpected NPC custody phase "+afterPhase);
        }
        void drain(){for(int i=0;i<64;i++)CommerceService.advance(server,civic.data,commerce,civic.data.getSimulationCycle(),32);}
        ItemStack read(Lot lot){return ItemStack.parseOptional(server.registryAccess(),lot.stack);}
        long soleUnique(){return commerce.lots().stream().filter(l->l.uniqueAegis&&l.status!=LotStatus.CLAIMED).count();}
        void reloadAndVerify()throws Exception{
            var before=UniqueAegisLedger.get(server);var claim=before.current().orElseThrow();var discovery=before.discovery().orElseThrow();
            var original=hunter.player.getInventory().items.stream().filter(s->s.is(ArtifactContent.ETERNAL_AEGIS.get())).findFirst().orElseThrow().copy();
            helper.assertTrue(claim.owner().equals(hunter.player.getUUID())&&claim.identity().equals(discovery.identity())
                &&claim.readyAt()==readyAt&&UniqueAegisService.authorized(claim,hunter.player.getUUID(),original)
                &&!UniqueAegisService.authorized(claim,finder(),usedBearer)&&soleUnique()==0,
                "Final owner has the only valid original; NPC-held and auction tokens are stale and the world cooldown never shortened");
            var inventory=new CompoundTag();inventory.put("inventory",hunter.player.getInventory().save(new net.minecraft.nbt.ListTag()));
            Path inventoryFile=Path.of("npc-aegis-acquired-inventory.nbt");NbtIo.writeCompressed(inventory,inventoryFile);
            hunter.player.getInventory().load(NbtIo.readCompressed(inventoryFile,NbtAccounter.create(1_048_576)).getList("inventory",Tag.TAG_COMPOUND));
            var storage=home.getDataStorage();storage.save();IOUtilities.waitUntilIOWorkerComplete();
            int version=SharedConstants.getCurrentVersion().getDataVersion().getVersion();
            var loaded=UniqueAegisLedger.load(storage.readTagFromDisk(UniqueAegisLedger.NAME,null,version).getCompound("data"),server.registryAccess());
            helper.assertTrue(loaded.healthy()&&loaded.current().filter(claim::equals).isPresent()
                &&loaded.discovery().filter(discovery::equals).isPresent(),"Production disk reload retains the exact NPC discovery and final bearer/cooldown");
            storage.set(UniqueAegisLedger.NAME,loaded);
            int count=observedDrops.getDrops().size();
            NativeAegisDiscovery.beforeDeath(observedDeath);NativeAegisDiscovery.drops(observedDrops);NativeAegisDiscovery.drops(observedDrops);
            NpcAegisEscrow.tick(homeBody);
            helper.assertTrue(realDeaths==1&&realDrops==1&&observedDrops.getDrops().size()==count
                &&loaded.current().filter(claim::equals).isPresent()&&loaded.discovery().filter(discovery::equals).isPresent()
                &&hunter.player.getInventory().countItem(ArtifactContent.ETERNAL_AEGIS.get())==1
                &&hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get())==0&&core.stack.isEmpty()
                &&UniqueAegisService.authorized(claim,hunter.player.getUUID(),hunter.player.getInventory().items.stream()
                    .filter(s->s.is(ArtifactContent.ETERNAL_AEGIS.get())).findFirst().orElseThrow()),
                "Original-event redelivery after native disk reload cannot rediscover, restore, copy or reclaim the transferred lineage");
        }
        void writeNpcEvidence()throws Exception{
            var claim=UniqueAegisLedger.get(server).current().orElseThrow();var discovery=UniqueAegisLedger.get(server).discovery().orElseThrow();
            var row=new LinkedHashMap<String,Object>();
            row.put("schema",1);row.put("test",TEST);row.put("scope","native_npc_first_aegis_acquisition");row.put("status","pass");
            row.put("fresh_world_run",runId.toString());row.put("world_directory",runDirectory());
            row.put("native_public_party_admission",true);row.put("native_helper_spawn_observed",nativeHelpers.contains(raidBody));
            row.put("native_player_participant",hunter.player.getStringUUID());row.put("npc_profile",finder().toString());row.put("npc_raid_body",raidBody.getStringUUID());
            row.put("npc_rank",finderProfile.rank);row.put("npc_power",finderProfile.power);row.put("npc_system_or_god_access_granted",false);
            row.put("controlled_entrant_and_helpers",true);row.put("nonwinning_helpers_ai_paused",true);
            row.put("fixture_loaded_chunks",tickets.size());
            row.put("original_helper_preserved_during_navigation",admittedParty.body().equals(raidBody.getUUID()));
            row.put("controlled_navigation_steps",navigationSteps);row.put("maximum_player_navigation_step",largestNavigationStep);
            row.put("boss_health_unmodified",true);row.put("boss_ai_unmodified",true);row.put("boss_initial_health",initialBossHealth);
            row.put("native_god_protection_unchanged",dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE));
            row.put("native_npc_refusals",npcRefusals);row.put("actual_player_altar_strikes",altarStrikes);row.put("native_npc_attacks",attacks);
            row.put("native_npc_damage_hits",nativeHits);row.put("native_npc_damage",damage);row.put("actual_death_events",realDeaths);row.put("actual_drop_events",realDrops);
            row.put("instance",instance.id().toString());row.put("boss",boss.getStringUUID());row.put("encounter",encounter.key());row.put("marker",marker.id());
            row.put("original_core_drop",originalDrop.toString());row.put("core_collected_before_player",true);row.put("copied_drop_denied",copiedDropDenied);
            row.put("missing_native_body_membership_denied",missingRosterDenied);row.put("native_return",nativeReturn);row.put("native_returning_presence",homeBody.getStringUUID());
            row.put("prerequisite_stock_preprovisioned",true);row.put("actual_funded_frame_price",framePaid);row.put("original_frame_lot",frame.id.toString());
            row.put("original_core_and_frame_consumed",true);row.put("npc_first_owner",true);row.put("actual_npc_ward",wardObserved);
            row.put("actual_replacement_original",alternative.id.toString());row.put("native_seven_day_resale",tradeObserved);
            row.put("controlled_native_simulation_cycles",true);row.put("seven_elapsed_gameplay_days",false);
            row.put("native_resale_cycle_threshold",7);row.put("native_cycle_before",openingCycle);
            row.put("native_cycle_after",civic.data.getSimulationCycle());
            row.put("cycle_control","HunterSocietySavedData.nextSimulationCycle + existing CommerceService.advance");
            row.put("stale_bearer_denied",staleBearerDenied);row.put("cooldown_preserved",claim.readyAt()==readyAt);row.put("final_owner",claim.owner().toString());
            row.put("unique_identity",claim.identity().toString());row.put("discovery_finder",discovery.finder().toString());row.put("final_revision",claim.revision());
            row.put("production_ledger_reloaded_from_disk",true);row.put("inventory_reloaded_from_disk",true);row.put("original_event_replay_denied",true);
            row.put("sole_final_original",true);row.put("native_elapsed_ticks",home.getGameTime()-startedTick);
            row.put("inventory_sha256",sha256(Path.of("npc-aegis-acquired-inventory.nbt")));
            row.put("unique_ledger_sha256",sha256(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                .resolve("data").resolve(UniqueAegisLedger.NAME+".dat")));
            Files.writeString(EVIDENCE,new GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n");
            LogUtils.getLogger().info("HG_NPC_AEGIS_ACQUISITION_PASS {}",row);
        }
        @Override String status(){return super.status()+" npcPhase="+afterPhase+" altarStrikes="+altarStrikes+" helpers="+nativeHelpers.size()
            +" raidBody="+(raidBody==null?"none":raidBody.getStringUUID()+" health="+raidBody.getHealth()+" removed="+raidBody.getRemovalReason())
            +" nativeBodyLoaded="+(raidBody!=null&&dungeon!=null&&dungeon.getEntity(raidBody.getUUID())==raidBody);}
        @Override public void close(){
            if(helperObserver!=null)NeoForge.EVENT_BUS.unregister(helperObserver);
            if(helperRemovalObserver!=null)NeoForge.EVENT_BUS.unregister(helperRemovalObserver);
            if(threat!=null&&!threat.isRemoved())threat.discard();
            for(var p:profiles){HunterPresenceManager.clearProfile(server,p);civic.data.allHunterProfiles().remove(p);}
            super.close();
        }
        private static String sha256(Path file)throws Exception{
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
        }
    }
    private NativeSocietyNpcAegisAcquisitionGameTests(){}
}
