package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.*;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Three separate endpoint controls: paid-prefix copper inspection, current
 * write rollback after real waxing, and current write final acceptance after
 * real waxing. Finite prefix stock, source attendance positions and NoAI views
 * are explicit fixtures; these are not walking or natural aging-speed tests. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCopperDevelopmentGameTests {
    private static final String BATCH="huntersgates_city_development_copper";
    private NativeSocietyCopperDevelopmentGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void paidCopperPrefixAcceptsAgingAndWaxWithoutReplacementDemand(GameTestHelper h)throws Exception{
        try(var f=new Fixture(h);var actor=TestHunters.unawakened(h)){
            var copper=f.copperIndices();f.extendPrefix(copper.getLast()+1,0);
            var first=f.steps.get(copper.getFirst());var second=f.steps.get(copper.getLast());
            var before=f.snapshot();
            h.assertTrue(f.cargo()==0&&f.stock.isEmpty()&&f.intake("minecraft:copper_block")==0
                    &&InfrastructureGeneration.developmentClear(f.level,f.target,f.steps,f.project.cursor()),
                    "Both actual original copper steps belong to an exact paid prefix with no remaining original copper demand");

            // Declared surface-age inputs, not a native random-tick speed claim.
            // Both paid copper materials already exist from finite stock.
            f.level.setBlock(first.position(),Blocks.OXIDIZED_COPPER.defaultBlockState(),18);
            f.level.setBlock(second.position(),Blocks.WEATHERED_COPPER.defaultBlockState(),18);
            f.advance();
            h.assertTrue(InfrastructureGeneration.developmentClear(f.level,f.target,f.steps,f.project.cursor())
                    &&f.snapshot().equals(before)&&f.project.repairIndex()==-1&&f.intake("minecraft:copper_block")==0&&f.state.repairs().isEmpty(),
                    "Full aged surfaces preserve paid-prefix acceptance without changing cursor, escrow, cargo, native source stock, provider cash or wages");

            actor.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.HONEYCOMB,2));
            f.playerAt(actor.player,first.position());var firstWax=wax(actor.player,first.position());
            f.playerAt(actor.player,second.position());var secondWax=wax(actor.player,second.position());
            f.advance();
            h.assertTrue(firstWax.consumesAction()&&secondWax.consumesAction()&&actor.player.getMainHandItem().isEmpty()
                    &&f.level.getBlockState(first.position()).is(Blocks.WAXED_OXIDIZED_COPPER)
                    &&f.level.getBlockState(second.position()).is(Blocks.WAXED_WEATHERED_COPPER)
                    &&InfrastructureGeneration.developmentClear(f.level,f.target,f.steps,f.project.cursor())
                    &&f.snapshot().equals(before)&&f.project.repairIndex()==-1&&f.intake("minecraft:copper_block")==0&&f.state.repairs().isEmpty(),
                    "Two actual native honeycomb uses preserve the already-paid copper prefix without any construction input, fee, wage or replacement receipt");

            // A declared foreign block is not a copper surface change. Removing
            // that obstruction later leaves the real paid cell missing; no
            // original copper is restored for free during this control.
            f.level.setBlock(first.position(),Blocks.CUT_COPPER.defaultBlockState(),18);f.advance();
            h.assertTrue(!InfrastructureGeneration.developmentClear(f.level,f.target,f.steps,f.project.cursor())
                    &&f.level.getBlockState(first.position()).is(Blocks.CUT_COPPER)&&f.snapshot().equals(before)
                    &&f.project.repairIndex()==-1&&f.intake("minecraft:copper_block")==0
                    &&CityDevelopment.status(f.level,f.state,f.source).stream().anyMatch(s->s.contains("Construction held")),
                    "Foreign cut copper remains an unpaid inspection hold and cannot be interpreted as an aged original full block");
            f.level.setBlock(first.position(),Blocks.AIR.defaultBlockState(),18);f.advance();f.advance();
            var saved=CityLifeCodec.decode(CityLifeCodec.encode(f.state)).development();
            f.record("paid-prefix",Map.of("first_copper",copper.getFirst(),"second_copper",copper.getLast(),"honeycomb_used",2));
            h.assertTrue(f.project.repairIndex()==copper.getFirst()&&saved.repairIndex()==copper.getFirst()
                    &&f.samePaidValues(before)&&f.cargo()==0&&f.stock.isEmpty()&&f.intake("minecraft:copper_block")==1
                    &&f.intake("minecraft:oxidized_copper")==0&&f.intake("minecraft:waxed_oxidized_copper")==0
                    &&f.level.getBlockState(first.position()).isAir()&&f.state.repairs().isEmpty(),
                    "A genuinely missing paid copper cell creates one original plain-copper replacement demand under the same project, without replaying paid work or material");
        }h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void throwingNativeWaxCallbackRetainsItsCopperAndHoneycomb(GameTestHelper h)throws Exception{
        currentWrite(h,true);h.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=160)
    public static void nonthrowingNativeWaxCallbackCannotReceiveWorkCredit(GameTestHelper h)throws Exception{
        currentWrite(h,false);h.succeed();
    }

    private static void currentWrite(GameTestHelper h,boolean throwAfterWax)throws Exception{
        try(var f=new Fixture(h);var actor=TestHunters.unawakened(h)){
            int index=f.copperIndices().getFirst();f.extendPrefix(index,2);var step=f.steps.get(index);
            h.assertTrue(f.cargo()==0&&count(f.stock,Items.COPPER_BLOCK)==2&&f.level.getBlockState(step.position()).isAir(),
                    "Exactly two declared plain copper items remain after every preceding native prefix placement is materially settled");
            // One real item enters existing carried custody in explicit setup;
            // the other actual item stays in the original supplier barrel.
            var input=f.take(Items.COPPER_BLOCK);h.assertTrue(input.getCount()==1&&input.is(Items.COPPER_BLOCK),"The pending write receives one actual source item");
            field(f.project,"cargoItem","minecraft:copper_block");field(f.project,"cargoCount",1);
            f.workAt(step.position());f.playerAt(actor.player,step.position());
            actor.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.HONEYCOMB));
            h.assertTrue(!actor.player.isCreative()&&!actor.player.isSpectator()&&Items.HONEYCOMB instanceof HoneycombItem
                    &&f.intake("minecraft:copper_block")==1&&count(f.stock,Items.COPPER_BLOCK)==1,
                    "A real survival player holds one native honeycomb before the attended one-item write; one additional copper remains in actual source stock");
            var before=f.snapshot();var bodyPosition=f.body.position();long changes=f.state.changes();f.original.data.setDirty(false);
            boolean[] fired={false};InteractionResult[] used={InteractionResult.PASS};Throwable caught=null;
            Consumer<BlockEvent.NeighborNotifyEvent> callback=event->{
                if(!fired[0]&&event.getLevel()==f.level&&event.getPos().equals(step.position())&&f.level.getBlockState(step.position()).is(Blocks.COPPER_BLOCK)){
                    fired[0]=true;used[0]=wax(actor.player,step.position());
                    if(throwAfterWax)throw new IllegalStateException("Declared failure after actual native copper waxing");
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class,callback);
            try{f.work();}catch(InvocationTargetException failure){caught=failure.getCause();}
            finally{NeoForge.EVENT_BUS.unregister(callback);}
            String label=throwAfterWax?"throwing-current-write":"nonthrowing-current-write";
            f.record(label,Map.of("callback",fired[0],"native_wax_result",used[0].name(),"caught",caught==null?"":caught.toString()));
            h.assertTrue(fired[0]&&used[0].consumesAction()&&(throwAfterWax?caught!=null:caught==null)
                    &&actor.player.getMainHandItem().isEmpty()&&f.level.getBlockState(step.position()).is(Blocks.WAXED_COPPER_BLOCK)
                    &&f.cargo()==0&&read(f.project,"cargoItem").equals("")&&count(f.stock,Items.COPPER_BLOCK)==1
                    &&f.project.repairIndex()==-1&&f.samePaidValues(before)&&!f.guarded()
                    &&f.state.changes()>changes&&f.original.data.isDirty()&&f.body.position().equals(bodyPosition),
                    "A current write cannot delete or accept a different native waxed block: its actual copper and honeycomb stay consumed with no cursor, escrow, work fee or wage");

            f.work();f.work();f.advance();
            var saved=CityLifeCodec.decode(CityLifeCodec.encode(f.state)).development();
            h.assertTrue(f.project.cursor()==index&&saved.cursor()==index&&saved.escrow()==before.escrow()
                    &&number(saved,"cargoCount")==0&&f.cargo()==0&&f.project.repairIndex()==-1
                    &&f.level.getBlockState(step.position()).is(Blocks.WAXED_COPPER_BLOCK)&&count(f.stock,Items.COPPER_BLOCK)==1
                    &&f.samePaidValues(before)&&f.intake("minecraft:copper_block")==0&&!f.guarded()
                    &&f.body.position().equals(bodyPosition)&&actor.player.getMainHandItem().isEmpty()
                    &&CityDevelopment.status(f.level,f.state,f.source).stream().anyMatch(s->s.contains("Construction held")),
                    "The preserved unpaid waxed cell blocks further funded intake and work without moving the fixture worker, consuming the retained source item or recreating carried copper on save decoding");
        }
    }

    /** Pinned 1.21.1/NeoForge HoneycombItem reads this actual hand, shrinks it
     * once, performs setBlock(...,11) and emits the native block-change event.
     * No expected waxed block is assigned by these tests. */
    private static InteractionResult wax(ServerPlayer player,BlockPos point){
        var hit=new BlockHitResult(Vec3.atCenterOf(point),Direction.UP,point,false);
        return ((HoneycombItem)Items.HONEYCOMB).useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
    }

    private record Snapshot(int cursor,int repair,long escrow,int cargo,String item,long tick,long treasury,long money,
                            long cash,long sales,long wages,long workerGold,UUID worker,List<String> source){}
    /** The original four-probe fixture's paid six-step prefix and real carried
     * door are retained. Every additional setup step consumes native stock and
     * transfers exactly its original committed escrow into provider cash. */
    private static final class Fixture implements AutoCloseable{
        final AutoCloseable owner;final NativeSocietyCityLifeGameTests.Fixture original;final GameTestHelper helper;
        final ServerLevel level;final CityLifeState state;final InfrastructurePlan.Facility source,target;
        final CityLifeState.DevelopmentProject project;final CityLifeState.Civilian worker;final CityLifeState.Business company;
        final BarrelBlockEntity stock;final Villager body;final Method physical;final List<DevelopmentBlueprint.Step> steps;
        final int originalPrefix;final Map<String,Integer> declared=new LinkedHashMap<>();
        Fixture(GameTestHelper h)throws Exception{
            helper=h;var type=Class.forName(NativeSocietyDevelopmentWriteGameTests.class.getName()+"$Fixture");
            var constructor=type.getDeclaredConstructor(GameTestHelper.class);constructor.setAccessible(true);var fixture=constructor.newInstance(h);
            owner=(AutoCloseable)fixture;original=(NativeSocietyCityLifeGameTests.Fixture)read(fixture,"original");
            level=(ServerLevel)read(fixture,"level");state=(CityLifeState)read(fixture,"state");
            source=(InfrastructurePlan.Facility)read(fixture,"source");target=(InfrastructurePlan.Facility)read(fixture,"target");
            project=(CityLifeState.DevelopmentProject)read(fixture,"project");worker=(CityLifeState.Civilian)read(fixture,"worker");
            company=(CityLifeState.Business)read(fixture,"company");stock=(BarrelBlockEntity)read(fixture,"stock");
            body=(Villager)read(fixture,"body");physical=(Method)read(fixture,"physical");originalPrefix=((Number)read(fixture,"prefix")).intValue();
            steps=DevelopmentBlueprint.steps(target);
        }
        List<Integer> copperIndices(){
            var result=new ArrayList<Integer>();for(int i=0;i<steps.size();i++)if(steps.get(i).item()==Items.COPPER_BLOCK)result.add(i);
            helper.assertTrue(result.size()==2&&result.getFirst()>originalPrefix,"The original shop has two distinct copper steps after its carried-door prefix");
            return List.copyOf(result);
        }
        void extendPrefix(int end,int spareCopper)throws Exception{
            helper.assertTrue(project.cursor()==originalPrefix&&originalPrefix==6&&cargo()==1&&read(project,"cargoItem").equals("minecraft:iron_door")
                    &&steps.get(originalPrefix).item()==Items.IRON_DOOR&&stock.isEmpty()&&end>originalPrefix&&end<=steps.size(),
                    "Setup starts from the unchanged original six paid placements and its one actual carried door");
            atSource();long money=state.totalGold(),escrow=project.escrow(),cash=company.cash(),wages=company.totalWages(),gold=worker.gold();
            var need=new LinkedHashMap<Item,Integer>();
            for(int i=originalPrefix+1;i<end;i++)need.merge(steps.get(i).item(),1,Integer::sum);
            if(spareCopper>0)need.merge(Items.COPPER_BLOCK,spareCopper,Integer::sum);
            int slot=0;
            for(var entry:need.entrySet()){
                int remaining=entry.getValue();declared.put(BuiltInRegistries.ITEM.getKey(entry.getKey()).toString(),remaining);
                while(remaining>0){
                    helper.assertTrue(slot<stock.getContainerSize()&&stock.getItem(slot).isEmpty(),"The finite declared prefix stock must fit without erasing another native item");
                    int amount=Math.min(remaining,new ItemStack(entry.getKey()).getMaxStackSize());
                    stock.setItem(slot++,new ItemStack(entry.getKey(),amount));remaining-=amount;
                }
            }
            for(int i=originalPrefix;i<end;i++){
                var step=steps.get(i);
                if(i==originalPrefix){field(project,"cargoCount",0);field(project,"cargoItem","");}
                else{var input=take(step.item());helper.assertTrue(input.getCount()==1&&input.is(step.item()),"Each declared prefix placement removes exactly its real native block item first");}
                helper.assertTrue(InfrastructureGeneration.placeDevelopmentStep(level,target,step),"The original native writer must actually place each materially supplied prefix step");
                field(project,"cursor",i+1);field(project,"escrow",project.escrow()-1);field(company,"cash",company.cash()+1);
            }
            int settled=end-originalPrefix;
            helper.assertTrue(project.cursor()==end&&project.escrow()==escrow-settled&&company.cash()==cash+settled
                    &&company.totalWages()==wages&&worker.gold()==gold&&state.totalGold()==money&&cargo()==0
                    &&totalStock()==spareCopper&&count(stock,Items.COPPER_BLOCK)==spareCopper
                    &&steps.get(originalPrefix).cells().stream().allMatch(c->DevelopmentBlueprint.matches(level.getBlockState(c.position()),c.state())),
                    "Finite prefix setup consumes the original carried door into its actual native pair, consumes every declared item once and transfers only original escrow without wages or invented funds");
        }
        ItemStack take(Item wanted){
            for(int slot=0;slot<stock.getContainerSize();slot++)if(ItemStack.isSameItemSameComponents(stock.getItem(slot),new ItemStack(wanted))){
                var actual=stock.removeItem(slot,1);stock.setChanged();return actual;
            }
            throw new AssertionError("No declared native prefix input remains for "+BuiltInRegistries.ITEM.getKey(wanted));
        }
        int totalStock(){int total=0;for(int i=0;i<stock.getContainerSize();i++)total+=stock.getItem(i).getCount();return total;}
        void atSource()throws Exception{
            helper.assertTrue(worker.trip()==null,"Prefix setup cannot discard an original route");
            field(worker,"location",source.id());field(worker,"destination","");field(worker,"routine",CityLifeState.Routine.WORKING);
            var present=Class.forName("com.huntersandgates.citylife.CityRepairCrew").getDeclaredMethod("present",ServerLevel.class,Villager.class,InfrastructurePlan.Facility.class,BlockPos.class);present.setAccessible(true);
            position(body,source,MunicipalRepairSupply.locker(source),36,p->(boolean)present.invoke(null,level,body,source,p));
        }
        void workAt(BlockPos point)throws Exception{
            helper.assertTrue(worker.trip()==null,"Work endpoint setup cannot discard an original route");
            field(worker,"location",project.anchor());field(worker,"destination","");field(worker,"routine",CityLifeState.Routine.WORKING);
            var present=CityDevelopment.class.getDeclaredMethod("present",ServerLevel.class,Villager.class,BlockPos.class);present.setAccessible(true);
            position(body,target,point,36,p->(boolean)present.invoke(null,level,body,p));
        }
        void playerAt(ServerPlayer player,BlockPos point)throws Exception{
            helper.assertTrue(!player.isCreative()&&!player.isSpectator(),"The wax actor remains an actual survival player");
            position(player,target,point,16,p->{
                var hit=level.clip(new ClipContext(player.getEyePosition(),Vec3.atCenterOf(p),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));
                return hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(p);
            });
        }
        private interface Attendance{boolean present(BlockPos point)throws Exception;}
        void position(Entity view,InfrastructurePlan.Facility facility,BlockPos point,double reach,Attendance attendance)throws Exception{
            var safe=CityLifeService.class.getDeclaredMethod("safeSpawn",ServerLevel.class,BlockPos.class,Entity.class);safe.setAccessible(true);
            boolean found=false;var box=facility.footprint();
            for(int z=box.minZ();z<=box.maxZ()&&!found;z++)for(int x=box.minX();x<=box.maxX()&&!found;x++){
                var feet=new BlockPos(x,facility.groundY()+1,z);if(!(boolean)safe.invoke(null,level,feet,view))continue;
                view.setPos(Vec3.atBottomCenterOf(feet));view.setDeltaMovement(Vec3.ZERO);
                if(new AABB(point).intersects(view.getBoundingBox())||view.distanceToSqr(Vec3.atCenterOf(point))>reach)continue;
                found=attendance.present(point);
            }
            helper.assertTrue(found,"A declared endpoint must have actual original supported native space and visible reach without adding terrain");
        }
        int cargo()throws Exception{return number(project,"cargoCount");}
        boolean guarded()throws Exception{return (boolean)read(state,"reconstructionCommit");}
        void work()throws Exception{physical.invoke(null,level,state,worker,body);}
        void advance(){CityDevelopment.advance(level,state,CityLifeService.cycle(level.getServer()));}
        int intake(String item)throws Exception{
            return (int)invoke(CityDevelopment.class,"intakeDemand",new Class<?>[]{ServerLevel.class,CityLifeState.class,InfrastructurePlan.Facility.class,String.class},level,state,source,item);
        }
        List<String> sourceContents(){
            var result=new ArrayList<String>();for(int i=0;i<stock.getContainerSize();i++){
                var item=stock.getItem(i);result.add(item.isEmpty()?"empty":BuiltInRegistries.ITEM.getKey(item.getItem())+"x"+item.getCount()+" "+item.getComponentsPatch());
            }return List.copyOf(result);
        }
        Snapshot snapshot()throws Exception{return new Snapshot(project.cursor(),project.repairIndex(),project.escrow(),cargo(),(String)read(project,"cargoItem"),
                ((Number)read(project,"lastBuildTick")).longValue(),state.publicBalance(0),state.totalGold(),company.cash(),company.totalSales(),company.totalWages(),worker.gold(),project.worker(),sourceContents());}
        boolean samePaidValues(Snapshot before)throws Exception{
            var after=snapshot();return after.cursor()==before.cursor()&&after.escrow()==before.escrow()&&after.tick()==before.tick()
                    &&after.treasury()==before.treasury()&&after.money()==before.money()&&after.cash()==before.cash()&&after.sales()==before.sales()
                    &&after.wages()==before.wages()&&after.workerGold()==before.workerGold()&&java.util.Objects.equals(after.worker(),before.worker())&&after.source().equals(before.source());
        }
        void record(String label,Map<String,?> details)throws Exception{
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("scope","Finite native endpoint prefix/callback component; no walking or natural aging-speed claim");
            row.put("case",label);row.put("details",details);row.put("state",snapshot());row.put("declared_prefix_source",declared);
            row.put("original_carried_door_consumed",1);row.put("native_tick",level.getGameTime());row.put("native_cycle",CityLifeService.cycle(level.getServer()));
            var surfaces=new LinkedHashMap<String,String>();for(int index:copperIndices())surfaces.put(Integer.toString(index),level.getBlockState(steps.get(index).position()).toString());row.put("native_copper_cells",surfaces);
            var path=level.getServer().getWorldPath(LevelResource.ROOT).resolve("copper-development-evidence").resolve(label+".json");
            Files.createDirectories(path.getParent());if(Files.exists(path))throw new IllegalStateException("A copper-development receipt cannot overwrite prior evidence");
            Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n");
        }
        @Override public void close()throws Exception{owner.close();}
    }
    private static int count(BarrelBlockEntity stock,Item wanted){int total=0;for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(wanted))total+=stock.getItem(i).getCount();return total;}
    private static int number(Object target,String name)throws Exception{return ((Number)read(target,name)).intValue();}
    private static Object read(Object target,String name)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(target);}
    private static void field(Object target,String name,Object value)throws Exception{var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);}
    private static Object invoke(Class<?> owner,String name,Class<?>[] parameters,Object...arguments)throws Exception{
        var method=owner.getDeclaredMethod(name,parameters);method.setAccessible(true);return method.invoke(null,arguments);
    }
}
