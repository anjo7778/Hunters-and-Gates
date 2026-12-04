package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityReconstruction;
import com.huntersandgates.destruction.DestructionBlockStates;
import com.huntersandgates.destruction.DestructionCityBridge;
import com.huntersandgates.destruction.DestructionFunding;
import com.huntersandgates.destruction.DestructionLedger;
import com.huntersandgates.destruction.DestructionPolicy;
import com.huntersandgates.destruction.DestructionProfile;
import com.huntersandgates.destruction.DestructionSavedData;
import com.huntersandgates.destruction.DestructionService;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.NativeMonsterGateBridge;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native city ownership, explosion-journal exclusion and conserved public reconstruction. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyDestructionCityGameTests {
    private static final String BATCH="huntersgates_destruction_city";
    private NativeSocietyDestructionCityGameTests() {}

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void emptyCityLaneAllowsActualImpactWithPropertyProtection(GameTestHelper h) throws Exception {
        try(var ordinaryWorld=DestructionOrdinaryWorldScope.enter(h,h.absolutePos(new BlockPos(5,3,5)));
            var city=new NativeSocietyCityLifeGameTests.Fixture(h,false);
            var damage=new Damage(h,h.absolutePos(new BlockPos(5,3,5)),false)) {
            h.assertTrue(!damage.saved.ledger().policy().playerProperty(),"Player property remains protected by default");
            h.assertTrue(DestructionCityBridge.propertyAt(city.level,damage.point).kind()==DestructionCityBridge.PropertyKind.OUTSIDE
                    &&DestructionCityBridge.legacyRepairOwnership(city.level,damage.point)==DestructionCityBridge.LegacyOwnership.ABSENT,
                    "A healthy empty city without infrastructure proves this loaded cell is outside the city");
            damage.attack();
            h.assertTrue(city.level.getBlockState(damage.point).isAir()&&damage.entry().status()==DestructionLedger.Status.DAMAGED,
                    "A real supported monster impact still damages ordinary wilderness");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void nativeCityRecordsWithoutPlanStayProtectedUnderBothPropertyModes(GameTestHelper h) throws Exception {
        try(var city=new NativeSocietyCityLifeGameTests.Fixture(h,false);
            var damage=new Damage(h,h.absolutePos(new BlockPos(5,3,5)),false)) {
            city.state.bind("c".repeat(64));
            city.state.registerFacility("f/0/0/workshop/0","WORKSHOP",0,0,"Native missing-plan fixture");
            for(boolean privateDamage:List.of(false,true)) {
                damage.saved.ledger().policy(damage.saved.ledger().policy().withPlayerProperty(privateDamage));
                h.assertTrue(DestructionCityBridge.propertyAt(city.level,damage.point).kind()==DestructionCityBridge.PropertyKind.UNAVAILABLE
                        &&DestructionCityBridge.legacyRepairOwnership(city.level,damage.point)==DestructionCityBridge.LegacyOwnership.UNKNOWN,
                        "Existing native city records cannot become wilderness when their plan is missing");
                damage.attack();
                h.assertTrue(city.level.getBlockState(damage.point).is(Blocks.STONE)
                        &&damage.saved.ledger().activeEntry(DestructionService.key(city.level,damage.point)).isEmpty(),
                        "Unknown ownership blocks the actual impact even when private-property damage is enabled");
            }
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void existingCityRepairExcludesNewImpactAndPublicQuote(GameTestHelper h) throws Exception {
        try(var city=new NativeSocietyCityLifeGameTests.Fixture(h,true);
            var damage=new Damage(h,city.workshop.entrance().relative(Direction.SOUTH,4),false)) {
            CityReconstruction.observe(city.level,List.of(damage.point));
            h.assertTrue(DestructionCityBridge.legacyRepairOwnership(city.level,damage.point)==DestructionCityBridge.LegacyOwnership.OWNED,
                    "Production city observation owns its actual recorded block");
            damage.attack();
            h.assertTrue(city.level.getBlockState(damage.point).is(Blocks.STONE)
                    &&damage.saved.ledger().activeEntry(DestructionService.key(city.level,damage.point)).isEmpty()
                    &&DestructionFunding.quotePublic(city.level,damage.point,UUID.randomUUID()).isEmpty(),
                    "The new journal and public payer cannot acquire an existing city repair");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void nativeExplosionStillBreaksBlockWhileSkippingNewJournalOwner(GameTestHelper h) throws Exception {
        try(var city=new NativeSocietyCityLifeGameTests.Fixture(h,true)) {
            var saved=DestructionService.data(city.level.getServer());
            BlockPos point=city.workshop.entrance().relative(Direction.SOUTH,4);
            BlockState previous=city.level.getBlockState(point);
            city.level.setBlock(point,Blocks.BRICKS.defaultBlockState(),3);
            var staged=saved.ledger().stageDamage(UUID.randomUUID(),UUID.randomUUID(),DestructionService.key(city.level,point),
                    DestructionBlockStates.encode(Blocks.BRICKS.defaultBlockState()),DestructionBlockStates.encode(Blocks.AIR.defaultBlockState()),
                    city.level.getGameTime()).orElseThrow();
            try {
                h.assertTrue(DestructionService.excludesLegacyRepair(city.level,point),"The saved staged mutation owns its cell before the write");
                city.level.explode(null,point.getX()+.5,point.getY()+.5,point.getZ()+.5,4,Level.ExplosionInteraction.BLOCK);
                h.assertTrue(city.level.getBlockState(point).isAir(),"Filtering only the observation copy preserves the actual explosion");
                h.assertTrue(city.state.repairs().stream().flatMap(job->job.blocks().stream()).noneMatch(block->
                        block.position().x()==point.getX()&&block.position().y()==point.getY()&&block.position().z()==point.getZ()),
                        "The native explosion handler does not record a second owner for a staged destruction cell");
            } finally {
                saved.ledger().markConflict(staged.id(),city.level.getGameTime());
                city.level.setBlock(point,previous,3);saved.setDirty();
            }
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void clearedNativeGatePaysExistingWorkshopExactlyOnce(GameTestHelper h) throws Exception {
        try(var city=new NativeSocietyCityLifeGameTests.Fixture(h,true);
            var damage=new Damage(h,city.workshop.entrance().relative(Direction.SOUTH,4),true)) {
            damage.attack();damage.entry();
            long publicBefore=city.state.publicBalance(0),cashBefore=city.state.business(city.workshop.id()).cash(),total=city.state.totalGold();
            damage.repairs();
            h.assertTrue(city.level.getBlockState(damage.point).isAir()&&city.state.publicBalance(0)==publicBefore,
                    "An actual unresolved native gate cannot spend public reconstruction funds");
            damage.clearGate();damage.repairs();
            h.assertTrue(city.level.getBlockState(damage.point).is(Blocks.STONE)&&damage.entry().status()==DestructionLedger.Status.RESTORED,
                    "The native cleared gate permits its real journaled public block to be restored");
            h.assertTrue(city.state.publicBalance(0)==publicBefore-1&&city.state.business(city.workshop.id()).cash()==cashBefore+1
                    &&city.state.totalGold()==total,"One restoration transfers exactly one existing public unit to the existing workshop");
            damage.repairs();
            h.assertTrue(city.state.publicBalance(0)==publicBefore-1&&city.state.business(city.workshop.id()).cash()==cashBefore+1,
                    "A completed public repair cannot bill twice");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void rejectedNativePublicPlacementRefundsThenResumes(GameTestHelper h) throws Exception {
        try(var city=new NativeSocietyCityLifeGameTests.Fixture(h,true);
            var damage=new Damage(h,city.workshop.entrance().relative(Direction.SOUTH,4),true)) {
            damage.attack();damage.entry();damage.clearGate();
            long publicBefore=city.state.publicBalance(0),cashBefore=city.state.business(city.workshop.id()).cash(),total=city.state.totalGold();
            int[] denied={0};
            Consumer<BlockEvent.EntityPlaceEvent> cancel=event->{
                if(event.getLevel()==city.level&&event.getPos().equals(damage.point)){denied[0]++;event.setCanceled(true);}
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class,cancel);
            try {damage.repairs();} finally {NeoForge.EVENT_BUS.unregister(cancel);}
            h.assertTrue(denied[0]>0&&city.level.getBlockState(damage.point).isAir()
                    &&damage.entry().status()==DestructionLedger.Status.DAMAGED,"A real canceled placement keeps the original damage pending");
            h.assertTrue(city.state.publicBalance(0)==publicBefore&&city.state.business(city.workshop.id()).cash()==cashBefore
                    &&city.state.totalGold()==total,"Denied writes return the native public transfer without changing total city money");
            damage.repairs();
            h.assertTrue(city.level.getBlockState(damage.point).is(Blocks.STONE)&&city.state.publicBalance(0)==publicBefore-1
                    &&city.state.business(city.workshop.id()).cash()==cashBefore+1&&city.state.totalGold()==total,
                    "The same pending public repair can later complete and charge exactly once");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=60,batch=BATCH)
    public static void purchasedPrivatePropertyRetainsNativeAlterPermission(GameTestHelper h) throws Exception {
        try(var city=new NativeSocietyCityLifeGameTests.Fixture(h,true);
            var owner=TestHunters.unawakened(h);var stranger=TestHunters.unawakened(h)) {
            var property=city.state.property(city.home.id());
            h.assertTrue(PlayerGuildFunds.add(owner.player,property.price()),"The actual native wallet accepts the purchase fixture's funding");
            h.assertTrue(CityLifeService.purchase(owner.player,city.home.id(),property.version()).ok(),"Production property purchase succeeds");
            BlockPos privateRoom=city.home.entrance().relative(Direction.SOUTH,4).atY(city.home.privateFloorY());
            h.assertTrue(DestructionCityBridge.propertyAt(city.level,privateRoom).kind()==DestructionCityBridge.PropertyKind.PRIVATE
                    &&DestructionCityBridge.mayAlter(owner.player,privateRoom)&&!DestructionCityBridge.mayAlter(stranger.player,privateRoom),
                    "The reconstruction bridge preserves the purchased deed's actual owner permission");
            h.assertTrue(!DestructionCityBridge.mayAlter(owner.player,city.home.entrance())
                    &&DestructionFunding.quotePublic(city.level,privateRoom,UUID.randomUUID()).isEmpty(),
                    "Private rebuilding cannot use public funds or alter the building's shared public passage");
        }
        h.succeed();
    }

    private static final class Damage implements AutoCloseable {
        final GameTestHelper helper;
        final ServerLevel level;
        final BlockPos point;
        final BlockState previous,previousBelow;
        final DestructionSavedData saved;
        final DestructionPolicy previousPolicy;
        final Zombie actor;
        final UUID gate;
        boolean cleared;
        Damage(GameTestHelper helper,BlockPos point,boolean nativeGate) {
            this.helper=helper;this.level=helper.getLevel();this.point=point.immutable();
            saved=DestructionService.data(level.getServer());previousPolicy=saved.ledger().policy();
            previous=level.getBlockState(point);previousBelow=level.getBlockState(point.below());
            level.setBlock(point.below(),Blocks.AIR.defaultBlockState(),3);level.setBlock(point,Blocks.STONE.defaultBlockState(),3);
            saved.ledger().policy(DestructionPolicy.defaults().withMode(DestructionPolicy.Mode.REALISTIC)
                    .withAutomaticPublicRepairs(nativeGate).withRepairDelay(0).withBudgets(256,4096));saved.setDirty();
            actor=EntityType.ZOMBIE.create(level);
            if(actor==null)throw new AssertionError("Native zombie factory unavailable");
            actor.setPos(point.getX()+3.5,point.getY(),point.getZ()+.5);actor.setNoAi(true);actor.setNoGravity(true);
            helper.assertTrue(level.addFreshEntity(actor),"The attack source is a real level-owned zombie");
            gate=nativeGate?UUID.randomUUID():null;
            if(gate!=null) {
                var tag=actor.getPersistentData();tag.putUUID(NativeMonsterGateBridge.INCIDENT,gate);
                tag.putInt("hs_gate_break_rank",5);tag.putString("hs_gate_break_name","Native destruction city fixture");
                tag.putInt("hs_gate_break_origin_x",point.getX());tag.putInt("hs_gate_break_origin_y",point.getY());tag.putInt("hs_gate_break_origin_z",point.getZ());
                NativeMonsterGateBridge.observed(actor,gate,5,"Native destruction city fixture",point);
            }
        }
        void attack() {
            DestructionService.impact(actor,UUID.randomUUID(),Vec3.atCenterOf(point),DestructionProfile.COLOSSUS,.25,1024);
            DestructionService.process(level.getServer());
        }
        DestructionLedger.Entry entry() {
            return saved.ledger().entry(DestructionService.key(level,point)).orElseThrow(()->new AssertionError("Missing real damage journal entry"));
        }
        void clearGate() {
            if(gate==null||cleared)return;
            actor.kill();NativeMonsterGateBridge.tick(level.getServer());actor.discard();
            helper.assertTrue(MonsterSocietyServer.canResolveIncident(level.getServer(),gate),"Actual lethal lifecycle clears the tracked native population");
            MonsterSocietyServer.nativeResponse(level.getServer(),gate,List.of(),true);cleared=true;
            helper.assertTrue(DestructionCityBridge.clearance(level.getServer(),gate).name().equals("CLEARED"),
                    "The real native response and population both confirm clearance");
        }
        void repairs() {
            int passes=(saved.ledger().entries().size()+31)/32+1;
            for(int i=0;i<passes;i++)DestructionService.processRepairs(level.getServer());
        }
        @Override public void close() {
            try {
                if(gate!=null&&!cleared)clearGate();
            } finally {
                actor.discard();
                saved.ledger().activeEntry(DestructionService.key(level,point)).ifPresent(entry->saved.ledger().markConflict(entry.id(),level.getGameTime()));
                level.setBlock(point,previous,3);level.setBlock(point.below(),previousBelow,3);
                saved.ledger().policy(previousPolicy);saved.setDirty();
            }
        }
    }
}
