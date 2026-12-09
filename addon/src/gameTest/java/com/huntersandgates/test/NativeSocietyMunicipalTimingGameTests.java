package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalOreYard;
import com.huntersandgates.city.infrastructure.MunicipalPowerFixtures;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityReconstruction;
import com.huntersandgates.citylife.MunicipalRepairSupply;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real tick and within-workshop movement coverage supplements the original
 * endpoint component cases. The authored disposable source and funded damage
 * demand are fixture inputs. This is neither natural city generation nor an
 * inter-facility commute, process restart or whole-district acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyMunicipalTimingGameTests {
    private NativeSocietyMunicipalTimingGameTests() {}

    @GameTest(template="empty",batch="huntersgates_municipal_mining",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+1_201)
    public static void municipalMiningWalksAndObservesNativeElapsedWork(GameTestHelper helper)throws Exception{
        var run=new Work(helper,false);
        run.start();
    }

    @GameTest(template="empty",batch="huntersgates_municipal_smelting",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+1_201)
    public static void municipalFurnaceTicksBeforeWorkerCraftsAndCollects(GameTestHelper helper)throws Exception{
        var run=new Work(helper,true);
        run.start();
    }

    @GameTest(template="empty",batch="huntersgates_material_smelting_stone",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+1_201)
    public static void finiteStoneReallySmeltsBeforeNativeSlabCraftingAndPickup(GameTestHelper helper)throws Exception{
        new Work(helper,true,Material.STONE_SLAB).start();
    }
    @GameTest(template="empty",batch="huntersgates_material_smelting_quartz",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+1_201)
    public static void finiteQuartzReallySmeltsBeforeOriginalRepairPickup(GameTestHelper helper)throws Exception{
        new Work(helper,true,Material.QUARTZ).start();
    }
    private enum Material {
        STONE_SLAB(Items.STONE,Items.SMOOTH_STONE,Items.SMOOTH_STONE_SLAB,2,5),
        QUARTZ(Items.QUARTZ_BLOCK,Items.SMOOTH_QUARTZ,Items.SMOOTH_QUARTZ,0,0);
        final Item raw,cooked,product;final int initialCooked,remaining;
        Material(Item raw,Item cooked,Item product,int initialCooked,int remaining){
            this.raw=raw;this.cooked=cooked;this.product=product;this.initialCooked=initialCooked;this.remaining=remaining;
        }
    }

    private static final class Work implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyCityLifeGameTests.Fixture fixture;
        final ServerLevel level;
        final InfrastructurePlan.Facility source;
        final CityLifeState.Civilian worker;
        final CityLifeState.RepairJob job;
        final BarrelBlockEntity stock;
        final FurnaceBlockEntity furnace;
        final Method request,duty,physical,approach;
        final List<Long> chunks=new ArrayList<>();
        final List<ChunkPos> forced=new ArrayList<>();
        final boolean smelt,griefing;
        final Material material;
        final long money,setupStarted=System.nanoTime();
        TestHunters observer;
        Villager body;
        Vec3 initial;
        long started=-1,firstOre=-1,firstLoaded=-1,firstOutput=-1;
        boolean closed;

        Work(GameTestHelper helper,boolean smelt)throws Exception{
            this(helper,smelt,null);
        }
        Work(GameTestHelper helper,boolean smelt,Material material)throws Exception{
            this.helper=helper;this.smelt=smelt;
            this.material=material;
            fixture=material==null?new NativeSocietyCityLifeGameTests.Fixture(helper,true,
                    InfrastructurePlan.PROCUREMENT_TEMPLATE_POLICY,true,FacilityKind.GOVERNMENT)
                    :new NativeSocietyCityLifeGameTests.Fixture(helper,true,InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,
                            InfrastructurePlan.MATERIAL_PROCESSING_TEMPLATE_POLICY,FacilityKind.GOVERNMENT);
            level=fixture.level;
            griefing=level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
            source=InfrastructureServer.planFor(level).orElseThrow().repairSupplier().orElseThrow();
            var state=fixture.state;
            try{
                state.density(0); // Hold fixture views only during asynchronous chunk preparation.
                for(var person:state.civilians())field(person,"routine",CityLifeState.Routine.SHELTERED);
                var box=source.footprint();
                for(int x=box.minX();x<=box.maxX();x++)for(int z=box.minZ();z<=box.maxZ();z++)
                    for(int y=source.minimumY();y<=source.maximumY();y++){
                        var block=ModernFacilityTemplates.block(source,x,y,z);
                        if(block!=null)level.setBlock(new BlockPos(x,y,z),block,3);
                    }
                for(int cx=Math.floorDiv(box.minX(),16)-1;cx<=Math.floorDiv(box.maxX(),16)+1;cx++)
                    for(int cz=Math.floorDiv(box.minZ(),16)-1;cz<=Math.floorDiv(box.maxZ(),16)+1;cz++){
                        var chunk=new ChunkPos(cx,cz);chunks.add(chunk.toLong());
                        if(!level.getForcedChunks().contains(chunk.toLong())){
                            level.setChunkForced(cx,cz,true);forced.add(chunk);
                        }
                    }
                stock=(BarrelBlockEntity)level.getBlockEntity(MunicipalRepairSupply.locker(source));
                furnace=(FurnaceBlockEntity)level.getBlockEntity(MunicipalOreYard.furnace(source));
                helper.assertTrue(stock!=null&&furnace!=null,"Actual authored workshop stock and furnace exist");
                stock.clearContent();furnace.clearContent();
                stock.setItem(0,new ItemStack(Items.IRON_PICKAXE));
                if(material!=null){
                    if(material.initialCooked>0)stock.setItem(1,new ItemStack(material.cooked,material.initialCooked));
                    stock.setItem(2,new ItemStack(material.raw));stock.setItem(3,new ItemStack(Items.COAL));
                }else if(smelt){
                    // Five real ingots plus one real raw ore require exactly one
                    // native cook cycle before the ordinary six-ingot bars recipe.
                    stock.setItem(1,new ItemStack(Items.IRON_INGOT,5));
                    stock.setItem(2,new ItemStack(Items.RAW_IRON));
                    stock.setItem(3,new ItemStack(Items.COAL));
                }
                var target=material==Material.STONE_SLAB?InfrastructureServer.planFor(level).orElseThrow()
                        .powerFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow()
                        :smelt?fixture.shop:InfrastructureServer.planFor(level).orElseThrow()
                        .powerFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElseThrow();
                var block=material==null?smelt?Blocks.IRON_BARS:Blocks.REDSTONE_BLOCK
                        :net.minecraft.world.level.block.Block.byItem(material.product);
                var damaged=material!=null?originalMaterial(target,block):smelt?MunicipalWaterFixtures.cells(target).stream()
                        .filter(c->c.block()==block).findFirst().orElseThrow().position()
                        :MunicipalPowerFixtures.cells(target).stream()
                            .filter(c->c.block()==block).findFirst().orElseThrow().position();
                var destinationLocker=MunicipalRepairSupply.locker(target);
                // Source-stage work requires observed outstanding damage and
                // the original destination inventory. Keep both disposable
                // fixture endpoints loaded; production never adds tickets.
                keepLoaded(damaged);keepLoaded(destinationLocker);
                level.setBlock(destinationLocker,ModernFacilityTemplates.block(target,
                        destinationLocker.getX(),destinationLocker.getY(),destinationLocker.getZ()),3);
                ((BarrelBlockEntity)level.getBlockEntity(destinationLocker)).clearContent();
                level.setBlock(damaged,material==null?block.defaultBlockState():ModernFacilityTemplates.block(target,
                        damaged.getX(),damaged.getY(),damaged.getZ()),3);
                CityReconstruction.observe(level,List.of(damaged));
                level.setBlock(damaged,Blocks.AIR.defaultBlockState(),3);
                job=state.repairs().stream().filter(j->j.facility().equals(target.id())&&!j.complete()).findFirst().orElseThrow();
                worker=state.civilians().stream().filter(c->c.workplace().isEmpty()
                        &&c.job()!=CityLifeState.Job.STUDENT&&c.job()!=CityLifeState.Job.RETIRED).findFirst().orElseThrow();
                helper.assertTrue(state.employ(worker.id(),source.id()),"One existing household member takes the existing workshop job");
                field(worker,"location",source.id());field(worker,"routine",CityLifeState.Routine.WORKING);
                field(worker,"lastRoutineSlot",level.getGameTime()/6_000);
                var crew=Class.forName("com.huntersandgates.citylife.CityRepairCrew");
                var procurement=Class.forName("com.huntersandgates.citylife.CityRepairProcurement");
                request=procurement.getDeclaredMethod("request",ServerLevel.class,CityLifeState.class,CityLifeState.RepairJob.class);
                duty=crew.getDeclaredMethod("duty",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class);
                physical=crew.getDeclaredMethod("physicalResponse",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,Villager.class);
                approach=procurement.getDeclaredMethod("approach",ServerLevel.class,CityLifeState.class,CityLifeState.Civilian.class,CityLifeState.RepairJob.class);
                request.setAccessible(true);duty.setAccessible(true);physical.setAccessible(true);approach.setAccessible(true);
                level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true,level.getServer());
                helper.assertTrue((boolean)request.invoke(null,level,state,job),"Funded real inputs admit the original production assignment");
                observer=TestHunters.unawakened(helper);
                observer.player.setPos(Vec3.atBottomCenterOf(source.entrance().offset(3,0,0)));
                level.addNewPlayer(observer.player);
                money=state.totalGold();
            }catch(Exception|Error failure){close();throw failure;}
        }

        void start(){
            NativeFixtureReadiness.run(helper,material!=null?"municipal_native_material_"+material.name():smelt?"municipal_native_smelting":"municipal_native_mining",
                    ()->NativeFixtureReadiness.ready(level,chunks,source.groundY()+1),1_200,()->{
                        try{step();}catch(ReflectiveOperationException error){throw new IllegalStateException(error);}
                    },this::close,this::diagnostics);
        }

        void step()throws ReflectiveOperationException{
            if(closed)return;
            long now=level.getGameTime();
            if(body==null){
                fixture.state.density(24);
                body=EntityType.VILLAGER.create(level);
                helper.assertTrue(body!=null,"Native worker entity is available");
                body.setUUID(worker.id());body.setPersistenceRequired();
                body.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                initial=Vec3.atBottomCenterOf(source.entrance());body.setPos(initial);
                helper.assertTrue(level.addFreshEntity(body),"Original engineer begins only at the actual workshop entrance");
                started=now;
            }
            helper.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isPassenger(),"Native worker remains alive and independently mobile");
            if((now-started)%10==0){
                physical.invoke(null,level,fixture.state,worker,body);
                duty.invoke(null,level,fixture.state,worker);
            }
            if((now-started)%200==0)System.out.println("Municipal native work: "+diagnostics());
            if(fixture.state.municipalOreMask(source.id())!=0&&firstOre<0){
                firstOre=now;
                helper.assertTrue(firstOre-started>=60,"No original ore settles before sixty actually elapsed native ticks");
            }
            if(!furnace.getItem(0).isEmpty()&&firstLoaded<0)firstLoaded=now;
            if((!furnace.getItem(2).isEmpty()||(material==null?count(Items.IRON_INGOT)>5:count(material.cooked)>material.initialCooked)
                    ||job.repairCargo()!=null)&&smelt&&firstOutput<0){
                firstOutput=now;
                helper.assertTrue(firstLoaded>=0&&firstOutput-firstLoaded>=199,
                        "Actual native furnace output follows its ordinary two-hundred-tick recipe, without setting cook time");
            }
            if(job.repairCargo()==null)return;
            String product=material!=null?net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(material.product).toString()
                    :smelt?"minecraft:iron_bars":"minecraft:redstone_block";
            helper.assertTrue(job.repairCargo().item().equals(product)&&job.repairCargo().carrier().equals(worker.id()),
                    "The original courier collects one actual manufactured product after walking through the workshop");
            helper.assertTrue(body.position().distanceToSqr(initial)>36&&fixture.state.totalGold()==money,
                    "Worker physically left the entrance; extraction, processing and unpaid collection mint no money");
            if(material!=null){
                helper.assertTrue(firstOutput>=0&&count(material.product)==material.remaining&&count(material.raw)==0
                                &&(material.product==material.cooked||count(material.cooked)==0)
                                &&furnace.getItem(0).isEmpty()&&furnace.getItem(2).isEmpty()
                                &&fixture.state.municipalOreMask(source.id())==0&&stock.getItem(0).getDamageValue()==0,
                        "The one original raw block cooks natively; exact native output and crafting yield remain once in stock/cargo without mining or synthetic material grants");
            }else if(smelt){
                helper.assertTrue(firstOutput>=0&&count(Items.IRON_BARS)==15&&count(Items.IRON_INGOT)==0
                                &&count(Items.RAW_IRON)==0&&furnace.getItem(0).isEmpty()&&furnace.getItem(2).isEmpty(),
                        "Six actual ingots produce sixteen bars: one in original custody and fifteen in native stock");
            }else helper.assertTrue(firstOre>=0&&stock.getItem(0).getDamageValue()>=2
                            &&Long.bitCount(fixture.state.municipalOreMask(source.id()))==stock.getItem(0).getDamageValue(),
                    "Every mined original ore cell has one finite receipt and exact tool wear");
            close();helper.succeed();
        }

        int count(Item item){int count=0;for(int i=0;i<stock.getContainerSize();i++)if(stock.getItem(i).is(item))count+=stock.getItem(i).getCount();return count;}
        BlockPos originalMaterial(InfrastructurePlan.Facility facility,net.minecraft.world.level.block.Block block){
            var box=facility.footprint();
            for(int y=facility.minimumY();y<=facility.maximumY();y++)for(int z=box.minZ();z<=box.maxZ();z++)for(int x=box.minX();x<=box.maxX();x++){
                var original=ModernFacilityTemplates.block(facility,x,y,z);
                if(original!=null&&original.is(block))return new BlockPos(x,y,z);
            }
            throw new IllegalStateException("Original material is absent from this declared template: "+block);
        }
        void keepLoaded(BlockPos position){
            var chunk=new ChunkPos(position);
            if(!chunks.contains(chunk.toLong()))chunks.add(chunk.toLong());
            if(!level.getForcedChunks().contains(chunk.toLong())){
                level.setChunkForced(chunk.x,chunk.z,true);forced.add(chunk);
            }
        }
        String diagnostics(){
            String action;
            try{action=String.valueOf(approach.invoke(null,level,fixture.state,worker,job));}
            catch(ReflectiveOperationException error){action=error.toString();}
            var path=body==null?null:body.getNavigation().getPath();
            var damage=job.blocks().getFirst().position();
            var target=new BlockPos(damage.x(),damage.y(),damage.z());
            boolean loaded=level.hasChunkAt(target);
            return NativeFixtureReadiness.describe(level,chunks,source.groundY()+1,setupStarted)
                    +"/worker="+(body==null?"absent":body.position())+"/entrance="+source.entrance()
                    +"/routine="+worker.routine()+"/location="+worker.location()+"/destination="+worker.destination()
                    +"/trip="+worker.trip()+"/assigned="+job.repairWorker()+"/approach="+action
                    +"/path="+(path==null?"none":path.getTarget()+" reached="+path.canReach()+" done="+path.isDone())
                    +"/damage="+target+" loaded="+loaded+" state="+(loaded?level.getBlockState(target):"unobserved")
                    +"/nativeBody="+(CityLifeService.transitBody(level,worker.id())==body)
                    +"/ore="+firstOre+"/loaded="+firstLoaded+"/output="+firstOutput;
        }
        @Override public void close(){
            if(closed)return;closed=true;
            if(body!=null)body.discard();
            level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(griefing,level.getServer());
            for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);
            if(observer!=null)observer.close();
            fixture.close();
        }
    }
    private static void field(Object target,String name,Object value)throws ReflectiveOperationException{
        var field=target.getClass().getDeclaredField(name);field.setAccessible(true);field.set(target,value);
    }
}
