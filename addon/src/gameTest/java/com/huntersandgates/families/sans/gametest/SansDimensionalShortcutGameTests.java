package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.families.sans.SansDimensionalRoutes;
import com.huntersandgates.families.sans.SansDimensionalShortcut;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.util.ShadowExchangeManager;

/** Native vessel/shadow inventory is fixture setup. Runestone learning, anchor creation, payment and travel are actual runtime operations. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansDimensionalShortcutGameTests {
    private static final org.slf4j.Logger LOGGER=com.mojang.logging.LogUtils.getLogger();
    private static FamilyTestFixture prepare(GameTestHelper h){
        var fixture=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER);var owner=fixture.player;
        fixture.state().Level=100;fixture.state().prevLevel=100;PowerProfiles.ensureAwakening(owner);
        var feet=h.absolutePos(new BlockPos(8,2,8));h.getLevel().setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
        owner.setNoGravity(false);owner.connection.teleport(feet.getX()+.5,feet.getY(),feet.getZ()+.5,0,0);
        NativeHunterAccess.learn(owner,PowerAbilities.byId(SansDimensionalRoutes.ID).name());
        fixture.state().MP=HunterMana.maximum(owner);fixture.state().syncPlayerVariables(owner);
        return fixture;
    }
    private static Vec3 nativeRoute(GameTestHelper h,FamilyTestFixture fixture,BlockPos destination){
        var owner=fixture.player;var source=owner.position();
        fixture.qualifyNativeJobIdentity(h,"shadow");
        h.assertTrue(com.huntersandgates.classes.HunterAdvancements.definition(owner).filter(j->j.id().equals("shadow")).isPresent()
                        &&com.huntersandgates.classes.HunterAdvancements.supports(com.huntersandgates.monarch.MonarchRoster.byId("shadow").orElseThrow(),
                                com.huntersandgates.platform.PowerCatalog.get().abilities().get(SansDimensionalRoutes.ID))
                        &&!com.huntersandgates.classes.HunterAdvancements.supports(com.huntersandgates.monarch.MonarchRoster.byId("judgment").orElseThrow(),
                                com.huntersandgates.platform.PowerCatalog.get().abilities().get(SansDimensionalRoutes.ID)),
                "The actual selector and exclusive claim assign this native route only to Shadow, never to an incompatible second job");
        var stone=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("sololeveling:runestone_shadow_exchange")));
        h.assertTrue(!stone.isEmpty(),"The pinned native runestone must exist");owner.setItemInHand(InteractionHand.MAIN_HAND,stone);
        stone.getItem().use(h.getLevel(),owner,InteractionHand.MAIN_HAND);
        h.assertTrue(SansDimensionalRoutes.nativeAuthorized(owner),"Only the actual native runestone unlocks this fixture's exchange permission");
        PowerProfiles.ensureAwakening(owner);NativeHunterAccess.learn(owner,PowerAbilities.byId(SansDimensionalRoutes.ID).name());
        h.assertTrue(NativeHunterAccess.hasLearned(owner,PowerAbilities.byId(SansDimensionalRoutes.ID).name()),"The native-compatible owner has actually learned Dimensional Shortcut");
        fixture.state().ordshadowmax=1; // One already-owned ordinary shadow, supplied as inventory fixture data.
        owner.connection.teleport(destination.getX()+.5,destination.getY(),destination.getZ()+.5,0,0);
        fixture.acknowledgeNativeTeleports();
        h.assertTrue(ShadowExchangeManager.saveAnchor(h.getLevel(),owner,"knight","Native route fixture"),"Native anchor is discovered by standing at a real safe location");
        h.assertTrue(SansDimensionalRoutes.select(owner,1),"Select only the caller's actual native anchor slot");
        owner.connection.teleport(source.x,source.y,source.z,0,0);
        fixture.acknowledgeNativeTeleports();
        return Vec3.atBottomCenterOf(destination);
    }
    @GameTest(template="formation_arena",batch="sans_dimensional_permission",setupTicks=4,timeoutTicks=100)
    public static void dimensionalShortcutCannotFabricateNativeJobOrRoute(GameTestHelper h){
        try(var fixture=prepare(h)){
            var owner=fixture.player;double mana=HunterMana.current(owner);var at=owner.position();
            var job=VesselRegistry.of(owner);
            h.assertTrue(!SansDimensionalRoutes.nativeAuthorized(owner)&&!SansDimensionalRoutes.select(owner,1),"An ordinary native class cannot create Shadow advancement permission or a waypoint");
            var receipts=new java.util.ArrayList<com.huntersandgates.power.NativeCastCommits.Receipt>();
            h.assertTrue(HunterAbilityRegistry.byName(PowerAbilities.byId(SansDimensionalRoutes.ID).name()).isPresent(),"The actual native registry retains the route root");
            try(var watch=com.huntersandgates.power.NativeCastCommits.observe(owner,20,()->true,receipts::add).orElseThrow()){
                HunterAbilityRegistry.cast(owner,PowerAbilities.byId(SansDimensionalRoutes.ID).name());
            }
            h.assertTrue(receipts.isEmpty(),"A route without actual native permission cannot commit a paid cast");
            h.assertTrue(HunterMana.current(owner)==mana&&!AbilityCooldowns.isOnCooldown(owner,"huntersgates",SansDimensionalRoutes.ID)
                    &&owner.position().equals(at)&&VesselRegistry.of(owner).equals(job),"Denied route preserves mana, cooldown, location and native job");
        }h.succeed();
    }
    @GameTest(template="formation_arena",batch="sans_dimensional_actual_route",setupTicks=4,timeoutTicks=400)
    public static void dimensionalShortcutPaysAndCompletesActualNativeAnchorAfterSixtyTicks(GameTestHelper h){
        var fixture=new RouteFixture(h);var owner=fixture.owner;
        Vec3 destination=nativeRoute(h,fixture.nativeFixture,fixture.anchor),origin=owner.position();
        double[] paid={0};
        h.startSequence().thenWaitUntil(fixture::awaitLoaded).thenExecute(fixture::provePressureRefusal)
                .thenWaitUntil(fixture::awaitQuiet).thenExecute(()->{
            fixture.channelStarted=true;fixture.reportQuiet();
            paid[0]=HunterMana.current(owner);int price=(int)Math.ceil(HunterMana.maximum(owner)*.18);
            h.assertTrue(HunterAbilityRegistry.cast(owner,PowerAbilities.byId(SansDimensionalRoutes.ID).name()),"Actual paid native Dimensional Shortcut admits the discovered route");
            h.assertTrue(HunterMana.current(owner)==paid[0]-price,"One real 18-percent native entry payment: before="+paid[0]+" now="+HunterMana.current(owner)+" price="+price+" reason="+SansDimensionalRoutes.unavailableReason(owner)+" evolution="+com.huntersandgates.platform.PowerEvolution.canUse(owner,com.huntersandgates.platform.PowerCatalog.get().abilities().get(SansDimensionalRoutes.ID))+" controllers="+owner.serverLevel().getEntitiesOfClass(SansDimensionalShortcut.class,owner.getBoundingBox().inflate(8),s->s.ownedBy(owner)).size());
            h.assertTrue(fixture.controllers()==1,"Exactly one funded native route controller owns this channel");
            h.assertTrue(AbilityCooldowns.isOnCooldown(owner,"huntersgates",SansDimensionalRoutes.ID),"The real root starts its 60-second native cooldown");
        }).thenExecuteAfter(40,()->{
            h.assertTrue(owner.position().distanceToSqr(origin)<.01&&ShadowExchangeManager.hasAnchor(owner,1),"Channel cannot teleport or consume the native anchor early");
        }).thenWaitUntil(()->{
            h.assertTrue(owner.position().distanceToSqr(destination)<.01,"Sixty native controller ticks must complete the real native exchange");
        }).thenExecute(()->{
            try{
                h.assertTrue(!ShadowExchangeManager.hasAnchor(owner,1),"The native owner consumes its one-use anchor exactly once");
                h.assertTrue(net.solocraft.util.CooldownManager.isOnCooldown(owner,"shadow_exchange"),"Native Shadow Exchange recovery is retained");
                h.assertTrue(SansDimensionalRoutes.nativeAuthorized(owner),"Travel preserves the existing compatible native job and permission");
            }finally{fixture.close();}
        }).thenSucceed();
    }
    @GameTest(template="formation_arena",batch="sans_dimensional_interruption",setupTicks=4,timeoutTicks=350)
    public static void dimensionalShortcutMovementCancelsPaidChannelWithoutConsumingAnchor(GameTestHelper h){
        var fixture=new RouteFixture(h);var owner=fixture.owner;
        Vec3 destination=nativeRoute(h,fixture.nativeFixture,fixture.anchor);
        h.startSequence().thenWaitUntil(fixture::awaitQuiet).thenExecute(()->{
            fixture.channelStarted=true;fixture.reportQuiet();
            h.assertTrue(HunterAbilityRegistry.cast(owner,PowerAbilities.byId(SansDimensionalRoutes.ID).name()),"Actual native route starts its paid channel");
            h.assertTrue(AbilityCooldowns.isOnCooldown(owner,"huntersgates",SansDimensionalRoutes.ID),"Admission must commit a real native root clock: "+SansDimensionalRoutes.unavailableReason(owner));
        }).thenExecuteAfter(5,()->owner.connection.teleport(owner.getX()+.3,owner.getY(),owner.getZ(),0,0)).thenExecuteAfter(65,()->{
            try{
                h.assertTrue(owner.position().distanceToSqr(destination)>1&&ShadowExchangeManager.hasAnchor(owner,1),"Stationary-channel interruption preserves the unconsumed native anchor");
                h.assertTrue(AbilityCooldowns.isOnCooldown(owner,"huntersgates",SansDimensionalRoutes.ID),"Interruption never rewinds the paid root cooldown");
                h.assertTrue(owner.serverLevel().getEntitiesOfClass(SansDimensionalShortcut.class,owner.getBoundingBox().inflate(8),s->s.ownedBy(owner)).isEmpty(),"Interrupted source cleans up its actual native controller");
            }finally{fixture.close();}
        }).thenSucceed();
    }

    /** Only this test's elevated floor and acquired forcing are owned here.
     * Previous GameTest arenas remain in the same world; a fixed sleep does not
     * establish the production route's actual 24-block pressure precondition. */
    private static final class RouteFixture implements AutoCloseable {
        private record BlockChange(BlockState original,BlockState placed){}
        final GameTestHelper h;final FamilyTestFixture nativeFixture;final ServerPlayer owner;
        final BlockPos source,anchor;
        final Map<BlockPos,BlockChange> original=new LinkedHashMap<>();
        final Set<ChunkPos> acquired=new LinkedHashSet<>();
        final List<ChunkPos> occupied=new ArrayList<>();
        final Consumer<LivingIncomingDamageEvent> damage=this::observeDamage;
        boolean closed,observing,channelStarted;Husk pressureTarget;
        long quietSince=-1,lastObserved=-1,lastDamage=-1;
        String lastHostiles="none",lastDamageSource="none",blocked="initial preparation";

        RouteFixture(GameTestHelper h){
            this.h=h;nativeFixture=prepare(h);owner=nativeFixture.player;
            source=h.absolutePos(new BlockPos(8,98,8));anchor=h.absolutePos(new BlockPos(13,98,8));
            h.testInfo.addListener(new GameTestListener(){
                @Override public void testStructureLoaded(GameTestInfo test){}
                @Override public void testPassed(GameTestInfo test,GameTestRunner runner){close();}
                @Override public void testFailed(GameTestInfo test,GameTestRunner runner){close();}
                @Override public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){close();}
            });
            try{
                int minX=Math.min(source.getX(),anchor.getX())-4,maxX=Math.max(source.getX(),anchor.getX())+4;
                int minZ=Math.min(source.getZ(),anchor.getZ())-4,maxZ=Math.max(source.getZ(),anchor.getZ())+4;
                int minChunkX=Math.floorDiv(minX,16),maxChunkX=Math.floorDiv(maxX,16);
                int minChunkZ=Math.floorDiv(minZ,16),maxChunkZ=Math.floorDiv(maxZ,16);
                for(int x=minChunkX;x<=maxChunkX;x++)for(int z=minChunkZ;z<=maxChunkZ;z++){
                    var chunk=new ChunkPos(x,z);occupied.add(chunk);
                    if(h.getLevel().setChunkForced(x,z,true))acquired.add(chunk);
                }
                // Complete the finite radius-two FULL dependencies before waiting
                // for real native entity ticking. No gameplay code loads chunks.
                for(int x=minChunkX-2;x<=maxChunkX+2;x++)for(int z=minChunkZ-2;z<=maxChunkZ+2;z++)h.getLevel().getChunk(x,z);
                for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)for(int y=source.getY()-1;y<=source.getY()+3;y++){
                    var pos=new BlockPos(x,y,z);
                    h.assertTrue(h.getLevel().getBlockEntity(pos)==null,"The finite route fixture must not overwrite another block entity");
                    var placed=y==source.getY()-1?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState();
                    original.put(pos,new BlockChange(h.getLevel().getBlockState(pos),placed));
                    h.getLevel().setBlockAndUpdate(pos,placed);
                }
                owner.connection.teleport(source.getX()+.5,source.getY(),source.getZ()+.5,0,0);
                nativeFixture.acknowledgeNativeTeleports();
                NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class,damage);observing=true;
                h.onEachTick(()->{if(!closed){nativeFixture.acknowledgeNativeTeleports();if(!channelStarted)sampleQuiet();}});
            }catch(RuntimeException|Error failure){close();throw failure;}
        }

        boolean loaded(){
            return occupied.stream().allMatch(chunk->h.getLevel().areEntitiesLoaded(chunk.toLong())
                    &&h.getLevel().isPositionEntityTicking(new BlockPos(chunk.getMinBlockX()+8,source.getY(),chunk.getMinBlockZ()+8)));
        }
        void awaitLoaded(){h.assertTrue(loaded(),"The finite native route platform is genuinely entity-ticking: "+diagnostics());}
        void sampleQuiet(){
            long now=owner.server.getTickCount();lastObserved=now;
            var threats=PowerTargets.hostiles(owner,24,16);
            if(!threats.isEmpty())lastHostiles=threats.stream().map(RouteFixture::describe).toList().toString();
            boolean footing=owner.position().distanceToSqr(Vec3.atBottomCenterOf(source))<.01
                    &&PowerTargets.standable(owner,Vec3.atBottomCenterOf(source))&&!owner.isChangingDimension();
            if(!loaded()||!footing||!threats.isEmpty()||lastDamage==now){
                quietSince=-1;blocked="tick="+now+", loaded="+loaded()+", footing="+footing+", hostiles="+threats.stream().map(RouteFixture::describe).toList();
            }else if(quietSince<0)quietSince=now;
        }
        void awaitQuiet(){
            sampleQuiet();long now=owner.server.getTickCount();
            h.assertTrue(quietSince>=0&&lastObserved==now&&now-quietSince>=200,
                    "Route admission requires 200 observed native server ticks without hostile actors or damage: "+diagnostics());
        }
        void reportQuiet(){LOGGER.info("SANS_ROUTE_NATIVE quiet: {}",diagnostics());}
        void observeDamage(LivingIncomingDamageEvent event){
            if(closed||event.isCanceled()||event.getAmount()<=0)return;
            if(event.getEntity()!=owner&&(event.getSource().getEntity()!=owner||!NativeHunterAccess.isValidTarget(owner,event.getEntity())))return;
            lastDamage=owner.server.getTickCount();quietSince=-1;
            lastDamageSource="tick="+lastDamage+", type="+event.getSource().getMsgId()+", amount="+event.getAmount()
                    +", victim="+describe(event.getEntity())+", source="+describe(event.getSource().getEntity());
        }
        void provePressureRefusal(){
            pressureTarget=EntityType.HUSK.create(h.getLevel());
            h.assertTrue(pressureTarget!=null,"The native pressure witness exists");
            try{
                pressureTarget.setPos(Vec3.atBottomCenterOf(source).add(0,0,3));pressureTarget.setNoAi(true);pressureTarget.setPersistenceRequired();
                h.assertTrue(h.getLevel().addFreshEntity(pressureTarget),"The fixture admits its own real hostile pressure witness");
                h.assertTrue(PowerTargets.hostiles(owner,24,16).contains(pressureTarget),"The production hostile query observes the native witness");
                sampleQuiet();
                double mana=HunterMana.current(owner);var at=owner.position();
                HunterAbilityRegistry.cast(owner,PowerAbilities.byId(SansDimensionalRoutes.ID).name());
                h.assertTrue(HunterMana.current(owner)==mana&&!AbilityCooldowns.isOnCooldown(owner,"huntersgates",SansDimensionalRoutes.ID)
                                &&controllers()==0&&owner.position().equals(at)&&ShadowExchangeManager.hasAnchor(owner,1)
                                &&SansDimensionalRoutes.unavailableReason(owner).contains("ten seconds without hostile pressure"),
                        "Actual hostile pressure denies the native route without payment, cooldown, travel or anchor consumption: "+diagnostics());
            }finally{pressureTarget.discard();pressureTarget=null;quietSince=-1;}
        }
        int controllers(){return owner.serverLevel().getEntitiesOfClass(SansDimensionalShortcut.class,owner.getBoundingBox().inflate(8),s->s.ownedBy(owner)).size();}
        String diagnostics(){
            return "tick="+owner.server.getTickCount()+", quietSince="+quietSince+", owner="+owner.position()+", hp="+owner.getHealth()
                    +", loaded="+loaded()+", blocked="+blocked+", lastHostiles="+lastHostiles+", lastDamage="+lastDamageSource;
        }
        static String describe(Entity entity){return entity==null?"none":BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())+"/"+entity.getUUID()+"@"+entity.position();}
        @Override public void close(){
            if(closed)return;closed=true;
            try{
                try{if(observing){NeoForge.EVENT_BUS.unregister(damage);observing=false;}}
                finally{
                    try{if(pressureTarget!=null){pressureTarget.discard();pressureTarget=null;}}
                    finally{nativeFixture.close();}
                }
            }finally{
                try{for(var entry:original.entrySet())if(h.getLevel().getBlockState(entry.getKey()).equals(entry.getValue().placed()))
                    h.getLevel().setBlockAndUpdate(entry.getKey(),entry.getValue().original());}
                finally{for(var chunk:acquired)h.getLevel().setChunkForced(chunk.x,chunk.z,false);}
            }
        }
    }
}
