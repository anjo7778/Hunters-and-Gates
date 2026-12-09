package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import java.lang.reflect.Constructor;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Runs the production asset transaction on native chunks and tests native collision shapes. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class InfrastructureConstructionGameTests {
    @GameTest(template="empty",timeoutTicks=1200)
    public static void everyOriginalAssetHasNativeFurnishingsAndReachableReservedRooms(GameTestHelper helper)throws Exception{
        int assets=0,rooms=0;
        for(var kind:FacilityKind.values()){
            // Rail platform accessibility is checked with the matching native rail
            // writer; this test covers the furnished building transaction itself.
            var f=facility(kind,Direction.NORTH,71);var world=build(helper,f,false);assets++;
            if(kind==FacilityKind.FOOD_DISTRICT){
                var food=FoodDistrictTemplate.plan(f);var reached=walk(world,f);
                helper.assertTrue(food.sites().size()==19,"The composite food asset retains all original premises");
                for(var site:food.sites()){
                    helper.assertTrue(canStand(world,site.entrance())&&canStand(world,site.counter())&&canStand(world,site.loadingDock())
                            &&reached.contains(site.counter()),"Composite food entrance, counter and dock must have original native collision access: "+site.id());
                    helper.assertTrue(world.getBlockEntity(site.floorOrigin().offset(3,1,15)) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity
                            &&world.getBlockEntity(site.floorOrigin().offset(13,1,14)) instanceof net.minecraft.world.level.block.entity.SmokerBlockEntity
                            &&world.getBlockEntity(site.floorOrigin().offset(8,2,5)) instanceof net.minecraft.world.level.block.entity.SignBlockEntity,
                            "The food compound uses its original native storage, kitchen and menu anchor instead of a generic civic lectern");
                }
                continue;
            }
            helper.assertTrue(world.getBlockState(f.terminal()).is(Blocks.LECTERN),"Actual original terminal is missing for "+kind);
            helper.assertTrue(canStand(world,f.entrance()),"Original entrance is not physically usable: "+kind);
            if(kind==FacilityKind.RAIL_STATION||kind==FacilityKind.METRO_STATION||kind==FacilityKind.RAIL_DEPOT)continue;
            Set<BlockPos> reached=walk(world,f);
            for(var room:f.rooms()){
                helper.assertTrue(reached.stream().anyMatch(p->p.getX()>=room.minX()&&p.getX()<=room.maxX()&&p.getY()>=room.minY()&&p.getY()<=room.maxY()&&p.getZ()>=room.minZ()&&p.getZ()<=room.maxZ()),
                        "Generated "+kind+" has an inaccessible "+room.kind()+" room at Y"+room.minY());rooms++;
            }
            if(kind.residential()){
                int beds=0,storage=0;for(var chunk:world.chunks.values())for(BlockEntity entity:chunk.getBlockEntities().values()){
                    if(entity instanceof net.minecraft.world.level.block.entity.BedBlockEntity)beds++;
                    if(entity instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity)storage++;
                }
                long inhabited=f.rooms().stream().filter(r->r.kind().equals("residence")).count();
                helper.assertTrue(beds>=2*inhabited&&storage>=inhabited,"Furnished "+kind+" lacks usable native beds/storage on its inhabited floors");
                if(kind==FacilityKind.PENTHOUSE)for(var chunk:world.chunks.values())for(BlockEntity entity:chunk.getBlockEntities().values())
                    if(entity instanceof net.minecraft.world.level.block.entity.BedBlockEntity||entity instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity)
                        helper.assertTrue(entity.getBlockPos().getY()>=f.privateFloorY(),"A penthouse deed must cover furnished upper floors, with a shared lower lobby and staircase");
            }
        }
        helper.assertTrue(assets==FacilityKind.values().length&&rooms>60,"The native template portfolio was not fully covered");helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=300)
    public static void surveyedIslandKeepsRealWaterRingDockAndClearHelicopterApronAcrossNativeReload(GameTestHelper helper)throws Exception {
        var f=facility(FacilityKind.ISLAND_ESTATE,Direction.NORTH,64);var world=build(helper,f,false);var box=f.footprint();
        for(int edge=0;edge<64;edge++)for(var point:List.of(new BlockPos(edge,62,0),new BlockPos(edge,62,63),new BlockPos(0,62,edge),new BlockPos(63,62,edge))){
            helper.assertTrue(world.getBlockState(point).is(Blocks.WATER),"Island moat must contain actual water at the surveyed sea surface");
            if(point.getZ()!=63||point.getX()<29||point.getX()>33)helper.assertTrue(world.getBlockState(point.above()).isAir(),"The surveyed water ring must not be raised above its native sea level");
        }
        for(int x=27;x<=37;x++)for(int z=45;z<=55;z++)for(int y=65;y<=80;y++)
            helper.assertTrue(world.getBlockState(new BlockPos(x,y,z)).isAir(),"The private helicopter apron must have real clear rotor and takeoff volume");
        var reachable=walk(world,f);helper.assertTrue(reachable.contains(new BlockPos(31,64,62))&&reachable.contains(new BlockPos(32,65,50)),
                "Actual stairs and paths must join the island home, helicopter apron and physical dock");
        var publicRoute=walk(world,f,f::publicPassage);
        helper.assertTrue(publicRoute.contains(new BlockPos(31,64,62))&&!publicRoute.contains(new BlockPos(32,65,50))
                &&!publicRoute.contains(new BlockPos(31,65,10)),"Visitors must reach the actual ferry pier from the public counter without crossing the private home or helicopter apron");
        var negativeBox=new InfrastructurePlan.Footprint(-128,-64,-65,-1);
        var negativeIsland=new InfrastructurePlan.Facility(f.id(),f.site(),f.kind(),negativeBox,f.groundY(),f.facing(),f.templateId(),InfrastructurePlan.rooms(f.kind(),negativeBox,f.groundY()));
        var terminal=negativeIsland.terminal();
        helper.assertTrue(ModernFacilityTemplates.block(negativeIsland,terminal.getX(),terminal.getY(),terminal.getZ()).is(Blocks.LECTERN),
                "The real island terminal must remain aligned west of the origin; Java's signed integer division must not shift its service anchor");
        var samples=new ArrayList<com.huntersandgates.worldgen.CityTerrainSurvey.Sample>();
        for(int z:new int[]{0,31,63})for(int x:new int[]{0,31,63})samples.add(new com.huntersandgates.worldgen.CityTerrainSurvey.Sample(x,z,54,63));
        var site=new IslandSurvey.Site(new SiteKey(0,0),box,63,samples);
        var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);constructor.setAccessible(true);
        var empty=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),List.of(),List.of(),List.of());
        var planned=empty.withIslands(List.of(site),List.of());var saved=InfrastructureSavedData.create(planned);
        for(int z=0;z<4;z++)for(int x=0;x<4;x++)saved.markComplete(x,z);
        var tag=saved.save(new CompoundTag(),helper.getLevel().registryAccess());var loaded=InfrastructureSavedData.load(tag,helper.getLevel().registryAccess());
        helper.assertTrue(loaded.healthy()&&loaded.ready(f.id())&&loaded.plan().islands().equals(List.of(site))&&tag.equals(loaded.save(new CompoundTag(),helper.getLevel().registryAccess())),
                "The exact pre-generation island water survey and all sixteen completion receipts survive native save and load");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=600)
    public static void multiChunkBuildingsAreIdenticalInReverseOrderAndEveryEntranceRotationWorks(GameTestHelper helper)throws Exception{
        for(var kind:List.of(FacilityKind.PENTHOUSE,FacilityKind.TRAINING_CENTER,FacilityKind.AIRPORT,FacilityKind.GARAGE))for(Direction direction:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST)){
            var f=facility(kind,direction,71);var forward=build(helper,f,false);var reverse=build(helper,f,true);
            helper.assertTrue(forward.hash()==reverse.hash(),"Whole native asset changed with reversed chunk order: "+kind+" "+direction);
            helper.assertTrue(canStand(forward,f.entrance())&&forward.getBlockState(f.terminal()).is(Blocks.LECTERN),"Rotated doorway or public terminal is not usable");
            var reached=walk(forward,f);for(var room:f.rooms())helper.assertTrue(reached.stream().anyMatch(p->room.bounds().contains(p.getX()+.5,p.getY(),p.getZ()+.5)),"Rotated facility disconnects a reserved room: "+kind+" "+direction+" "+room.kind());
        }helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=300)
    public static void finiteMunicipalOreSupplierAuthorsPhysicalStockAndDoesNotRefillOnReplay(GameTestHelper helper)throws Exception{
        var old=facility(FacilityKind.WORKSHOP,Direction.NORTH,71);
        var workshop=new InfrastructurePlan.Facility(old.id(),old.site(),old.kind(),old.footprint(),old.groundY(),old.facing(),
                InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY,old.rooms());
        var civicBox=new InfrastructurePlan.Footprint(64,0,95,31);
        var retailBox=new InfrastructurePlan.Footprint(112,0,127,15);
        var civic=new InfrastructurePlan.Facility("f/0/0/government/0",old.site(),FacilityKind.GOVERNMENT,civicBox,71,Direction.NORTH,
                InfrastructurePlan.PROCUREMENT_TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.GOVERNMENT,civicBox,71));
        var retail=new InfrastructurePlan.Facility("f/0/0/shop/0",old.site(),FacilityKind.SHOP,retailBox,71,Direction.NORTH,
                InfrastructurePlan.PROCUREMENT_TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.SHOP,retailBox,71));
        var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
        constructor.setAccessible(true);
        var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),List.of(workshop,civic,retail),List.of(),List.of());
        Map<Long,ProtoChunk> chunks=new LinkedHashMap<>();
        for(int x=0;x<2;x++)for(int z=0;z<2;z++){
            var pos=new ChunkPos(x,z);var chunk=chunk(helper,pos,60);InfrastructureGeneration.build(chunk,plan);chunks.put(pos.toLong(),chunk);
        }
        var cells=MunicipalOreYard.cells(workshop);
        helper.assertTrue(cells.size()==48&&MunicipalOreYard.cells(old).isEmpty(),"Only the fresh explicit ore supplier has its finite authored stockpile");
        for(var cell:cells){
            var pos=cell.position();var chunk=chunks.get(new ChunkPos(pos).toLong());
            helper.assertTrue(chunk.getBlockState(pos).is(cell.resource().block),"Native writer authors actual finite ore cell "+cell.index());
        }
        var stock=MunicipalOreYard.stock(workshop);var machine=MunicipalOreYard.furnace(workshop);
        var chunk=chunks.get(new ChunkPos(stock).toLong());
        var barrel=(net.minecraft.world.level.block.entity.BarrelBlockEntity)chunk.getBlockEntities().get(stock);
        helper.assertTrue(barrel!=null&&barrel.getItem(0).is(net.minecraft.world.item.Items.IRON_PICKAXE)&&barrel.getItem(0).getCount()==1,
                "The fresh commissioned public stock contains one actual initial tool, not raw or finished material items");
        for(int slot=1;slot<barrel.getContainerSize();slot++)helper.assertTrue(barrel.getItem(slot).isEmpty(),"No hidden material grants");
        helper.assertTrue(chunk.getBlockEntities().get(machine) instanceof net.minecraft.world.level.block.entity.FurnaceBlockEntity,
                "Original reserved stockpile has an actual native furnace");
        var consumed=cells.getFirst().position();var source=chunks.get(new ChunkPos(consumed).toLong());
        source.setBlockState(consumed,Blocks.AIR.defaultBlockState(),false);barrel.clearContent();
        for(var generated:chunks.values())InfrastructureGeneration.build(generated,plan);
        helper.assertTrue(source.getBlockState(consumed).isAir()&&barrel.isEmpty(),
                "Repeating the exact native generation transaction cannot replenish the removed cell or initial tool");
        var saved=InfrastructureSavedData.create(plan);var tag=saved.save(new CompoundTag(),helper.getLevel().registryAccess());
        var loaded=InfrastructureSavedData.load(tag,helper.getLevel().registryAccess());
        helper.assertTrue(loaded.healthy()&&loaded.plan().repairSupplier().filter(workshop::equals).isPresent(),
                "Versioned supplier identity and finite source geometry survive original plan save decoding");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=300)
    public static void finiteMunicipalWaterSupplierPreservesFrozenReservoirAndNativeStock(GameTestHelper helper)throws Exception{
        var old=facility(FacilityKind.WORKSHOP,Direction.NORTH,71);
        var workshop=new InfrastructurePlan.Facility(old.id(),old.site(),old.kind(),old.footprint(),old.groundY(),old.facing(),
                InfrastructurePlan.WATER_SUPPLIER_TEMPLATE_POLICY,old.rooms());
        var legacy=new InfrastructurePlan.Facility(old.id(),old.site(),old.kind(),old.footprint(),old.groundY(),old.facing(),
                InfrastructurePlan.ORE_SUPPLIER_TEMPLATE_POLICY,old.rooms());
        var civicBox=new InfrastructurePlan.Footprint(64,0,95,31);
        var retailBox=new InfrastructurePlan.Footprint(112,0,127,15);
        var civic=new InfrastructurePlan.Facility("f/0/0/government/0",old.site(),FacilityKind.GOVERNMENT,civicBox,71,Direction.NORTH,
                InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.GOVERNMENT,civicBox,71));
        var retail=new InfrastructurePlan.Facility("f/0/0/shop/0",old.site(),FacilityKind.SHOP,retailBox,71,Direction.NORTH,
                InfrastructurePlan.STRUCTURAL_REPAIR_TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.SHOP,retailBox,71));
        var constructor=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);
        constructor.setAccessible(true);
        var plan=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),List.of(workshop,civic,retail),List.of(),List.of());
        var previous=(InfrastructurePlan)constructor.newInstance(7L,"a".repeat(64),"b".repeat(64),List.of(legacy,civic,retail),List.of(),List.of());
        helper.assertTrue(plan.withSavedTemplatePolicies(previous).fingerprint().equals(previous.fingerprint()),"Old supplier policy remains frozen on reopen");
        var cells=com.huntersandgates.city.infrastructure.MunicipalWaterReservoir.cells(workshop);
        helper.assertTrue(cells.size()==2&&com.huntersandgates.city.infrastructure.MunicipalWaterReservoir.cells(legacy).isEmpty()
                &&MunicipalOreYard.cells(workshop).size()==48,"Only new supplier owns finite water cells; original ore yard remains intact");
        Map<Long,ProtoChunk> chunks=new LinkedHashMap<>();
        for(int x=0;x<2;x++)for(int z=0;z<2;z++){
            var pos=new ChunkPos(x,z);var chunk=chunk(helper,pos,60);InfrastructureGeneration.build(chunk,plan);chunks.put(pos.toLong(),chunk);
        }
        for(var pos:cells)helper.assertTrue(com.huntersandgates.city.infrastructure.MunicipalWaterFixtures.waterLevel(chunks.get(new ChunkPos(pos).toLong()).getBlockState(pos))==3,
                "Fresh original writer authors a real full native reservoir");
        var drained=cells.getFirst();var chunk=chunks.get(new ChunkPos(drained).toLong());
        chunk.setBlockState(drained,Blocks.CAULDRON.defaultBlockState(),false);
        for(var generated:chunks.values())InfrastructureGeneration.build(generated,plan);
        helper.assertTrue(chunk.getBlockState(drained).is(Blocks.CAULDRON),"Generation replay cannot replenish drained water");
        var saved=InfrastructureSavedData.create(plan);
        var loaded=InfrastructureSavedData.load(saved.save(new CompoundTag(),helper.getLevel().registryAccess()),helper.getLevel().registryAccess());
        helper.assertTrue(loaded.healthy()&&loaded.plan().repairSupplier().filter(workshop::equals).isPresent(),"Native saved plan retains new supplier identity");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void nativeFacilityPreflightPreservesExistingChunksAndInventoriesAndRejectsVoid(GameTestHelper helper)throws Exception{
        var f=facility(FacilityKind.HOUSE,Direction.NORTH,71);var plan=plan(f);var old=chunk(helper,new ChunkPos(0,0),60);old.setPersistedStatus(ChunkStatus.FEATURES);long before=hash(old);
        refuse(helper,()->InfrastructureGeneration.build(old,plan));helper.assertTrue(hash(old)==before,"Existing player chunk was modified");
        var inventory=chunk(helper,new ChunkPos(0,0),60);inventory.setBlockState(new BlockPos(14,73,14),Blocks.CHEST.defaultBlockState(),false);before=hash(inventory);
        refuse(helper,()->InfrastructureGeneration.build(inventory,plan));helper.assertTrue(hash(inventory)==before,"Late inventory conflict left a partially written asset");
        var voidChunk=chunk(helper,new ChunkPos(0,0),-65);before=hash(voidChunk);refuse(helper,()->InfrastructureGeneration.build(voidChunk,plan));helper.assertTrue(hash(voidChunk)==before,"Unsupported void left an isolated foundation");
        var deep=chunk(helper,new ChunkPos(0,0),-60);InfrastructureGeneration.build(deep,plan);
        helper.assertTrue(deep.getBlockState(f.entrance().below()).is(Blocks.SMOOTH_STONE)&&deep.getBlockState(new BlockPos(8,-59,8)).is(Blocks.STONE),"Legal deep terrain did not receive its bounded foundation");helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=200)
    public static void fullActivationBindsEveryPhysicalComponentAndUnknownFieldsRemainPreserved(GameTestHelper helper)throws Exception{
        var registries=helper.getLevel().registryAccess();String a="a".repeat(64),b="b".repeat(64),c="c".repeat(64),d="d".repeat(64),e="e".repeat(64);
        var original=ModernWorldSavedData.create(true,a,b,c,d,e).save(new CompoundTag(),registries);
        var restored=ModernWorldSavedData.load(original,registries);
        helper.assertTrue(restored.healthy()&&restored.matches(a,b,c,d,e)&&!restored.matches(a,b,c,d,a)&&original.equals(restored.save(new CompoundTag(),registries)),"Activation failed to bind exact native rail geometry");
        helper.assertTrue(original.getInt("schema")==3&&restored.usesCanonicalFeatures()&&restored.usesCanonicalFeatureLight(),"Only a fresh modern activation selects canonical FEATURES ordering and stage-correct native light inputs");
        var orderOnlyTag=original.copy();orderOnlyTag.putInt("schema",2);orderOnlyTag.putString("policy","modern_world_v2_ordered_features");
        var orderOnly=ModernWorldSavedData.load(orderOnlyTag,registries);
        helper.assertTrue(orderOnly.healthy()&&orderOnly.enabled()&&orderOnly.usesCanonicalFeatures()&&!orderOnly.usesCanonicalFeatureLight()
                        &&orderOnlyTag.equals(orderOnly.save(new CompoundTag(),registries)),
                "An existing order-only world retains its original light input policy without retrofit");
        var legacyTag=original.copy();legacyTag.putInt("schema",1);legacyTag.putString("policy","modern_world_v1");
        var legacy=ModernWorldSavedData.load(legacyTag,registries);
        helper.assertTrue(legacy.healthy()&&legacy.enabled()&&!legacy.usesCanonicalFeatures()&&!legacy.usesCanonicalFeatureLight()&&legacyTag.equals(legacy.save(new CompoundTag(),registries)),
                "An existing modern world retains its original generation policy without retrofit");
        var mismatched=legacyTag.copy();mismatched.putString("policy",ModernWorldSavedData.POLICY);
        var unknownPolicy=ModernWorldSavedData.load(mismatched,registries);
        helper.assertTrue(!unknownPolicy.healthy()&&mismatched.equals(unknownPolicy.save(new CompoundTag(),registries)),"A mismatched schema/policy must be preserved and paused");
        for(String key:List.of("schema","rail","future")){var bad=original.copy();if(key.equals("schema"))bad.putInt(key,99);else if(key.equals("rail"))bad.remove(key);else bad.putString(key,"unreviewed");var saved=ModernWorldSavedData.load(bad,registries);helper.assertTrue(!saved.healthy()&&bad.equals(saved.save(new CompoundTag(),registries)),"Unknown activation was lost or activated");}
        var f=facility(FacilityKind.PENTHOUSE,Direction.SOUTH,71);var planned=plan(f);var checkpoint=InfrastructureSavedData.create(planned);checkpoint.markComplete(0,0);
        var nbt=checkpoint.save(new CompoundTag(),registries);var loaded=InfrastructureSavedData.load(nbt,registries);
        helper.assertTrue(loaded.healthy()&&loaded.complete(0,0)&&!loaded.ready(f.id())&&nbt.equals(loaded.save(new CompoundTag(),registries)),"Incomplete physical facility was falsely commissioned after native reload");
        var bad=nbt.copy();bad.putLongArray("completed",new long[]{0,0});loaded=InfrastructureSavedData.load(bad,registries);helper.assertTrue(!loaded.healthy()&&bad.equals(loaded.save(new CompoundTag(),registries)),"Duplicate completion receipt was accepted");
        var priorTemplate=nbt.copy();priorTemplate.getList("facilities",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).putString("template","modern_furnished_v3");
        loaded=InfrastructureSavedData.load(priorTemplate,registries);
        helper.assertTrue(!loaded.healthy()&&priorTemplate.equals(loaded.save(new CompoundTag(),registries)),"The previous template must be preserved and paused, never interpreted with expanded penthouse or island geometry");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=100)
    public static void explicitDisabledGenerationPolicySurvivesNativeCodecWithoutAuthorizingConstruction(GameTestHelper helper){
        var registries=helper.getLevel().registryAccess();
        var original=ModernWorldSavedData.disabled().save(new CompoundTag(),registries);
        var loaded=ModernWorldSavedData.load(original,registries);
        helper.assertTrue(loaded.healthy()&&!loaded.enabled()&&!loaded.usesCanonicalFeatures()&&!loaded.usesCanonicalFeatureLight()
                        &&original.equals(loaded.save(new CompoundTag(),registries)),
                "The existing explicit disabled policy survives native save/load without authorizing modern construction");
        for(String key:List.of("schema","policy","rail","enabled","future")){
            var bad=original.copy();
            if(key.equals("schema"))bad.putInt(key,99);
            else if(key.equals("policy"))bad.putString(key,"unreviewed");
            else if(key.equals("rail"))bad.remove(key);
            else if(key.equals("enabled"))bad.putBoolean(key,true);
            else bad.putString(key,"unreviewed");
            var preserved=ModernWorldSavedData.load(bad,registries);
            helper.assertTrue(!preserved.healthy()&&!preserved.enabled()&&bad.equals(preserved.save(new CompoundTag(),registries)),
                    "Missing, corrupt or unbound enabled policy remains preserved and unavailable: "+key);
        }
        var absent=ModernWorldSavedData.load(new CompoundTag(),registries);
        helper.assertTrue(!absent.healthy()&&!absent.enabled(),"An absent policy cannot decode as an explicit disabled owner");
        refuse(helper,()->ModernWorldSavedData.unreadableFile().save(new CompoundTag(),registries));
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=100)
    public static void constructionFailureKeepsItsFirstReceiptAndRejectsReloadedOrUnknownQuarantine(GameTestHelper helper)throws Exception{
        var registries=helper.getLevel().registryAccess();var clean=new CompoundTag();clean.putInt("schema",1);clean.putBoolean("failed",false);clean.putInt("x",0);clean.putInt("z",0);clean.putString("reason","");
        var quarantine=ModernGenerationQuarantine.load(clean,registries);
        var folder=java.nio.file.Files.createTempDirectory("huntersgates-quarantine-proof-");
        var marker=folder.resolve(ModernGenerationQuarantine.FAILURE_MARKER);
        var markerField=ModernGenerationQuarantine.class.getDeclaredField("failureMarker");markerField.setAccessible(true);markerField.set(quarantine,marker);
        var usable=ModernGenerationQuarantine.class.getDeclaredMethod("requireUsable");usable.setAccessible(true);usable.invoke(quarantine);
        var record=ModernGenerationQuarantine.class.getDeclaredMethod("record",ChunkPos.class,Throwable.class);record.setAccessible(true);
        record.invoke(quarantine,new ChunkPos(-7,19),new IllegalStateException("Physical asset conflict "+"x".repeat(900)));
        var first=quarantine.save(new CompoundTag(),registries);
        byte[] durable=java.nio.file.Files.readAllBytes(marker);
        helper.assertTrue(durable.length>0&&durable.length<2200&&new String(durable,java.nio.charset.StandardCharsets.UTF_8).contains("-7,19"),"A first-generation failure was not preserved before normal autosave");
        helper.assertTrue(first.getBoolean("failed")&&first.getInt("x")==-7&&first.getInt("z")==19&&first.getString("reason").length()==512,"The first construction failure was not bounded and preserved");
        record.invoke(quarantine,new ChunkPos(55,-12),new IllegalArgumentException("Later worker failure"));
        helper.assertTrue(first.equals(quarantine.save(new CompoundTag(),registries)),"A later failed worker replaced the original quarantined chunk");
        helper.assertTrue(Arrays.equals(durable,java.nio.file.Files.readAllBytes(marker)),"A later worker overwrote the durable first-failure receipt");
        var restored=ModernGenerationQuarantine.load(first,registries);boolean stopped=false;
        try{usable.invoke(restored);}catch(java.lang.reflect.InvocationTargetException expected){stopped=expected.getCause() instanceof IllegalStateException;}
        helper.assertTrue(stopped&&first.equals(restored.save(new CompoundTag(),registries)),"A saved partial construction was silently retried or changed");
        var future=first.copy();future.putInt("schema",2);future.putString("future_payload","retain exactly");var unknown=ModernGenerationQuarantine.load(future,registries);stopped=false;
        try{usable.invoke(unknown);}catch(java.lang.reflect.InvocationTargetException expected){stopped=expected.getCause() instanceof IllegalStateException;}
        helper.assertTrue(stopped&&future.equals(unknown.save(new CompoundTag(),registries)),"Unknown quarantine data was replaced or allowed generation");
        java.nio.file.Files.delete(marker);java.nio.file.Files.delete(folder);helper.succeed();
    }
    private static InfrastructurePlan.Facility facility(FacilityKind kind,Direction facing,int ground){var f=new InfrastructurePlan.Footprint(0,0,kind.width()-1,kind.depth()-1);return new InfrastructurePlan.Facility("f/0/0/"+kind.name().toLowerCase(Locale.ROOT)+"/0",new SiteKey(0,0),kind,f,ground,facing,kind==FacilityKind.FOOD_DISTRICT?InfrastructurePlan.FOOD_TEMPLATE_POLICY:InfrastructurePlan.TEMPLATE_POLICY,InfrastructurePlan.rooms(kind,f,ground));}
    @SuppressWarnings("unchecked") private static InfrastructurePlan plan(InfrastructurePlan.Facility f)throws Exception{
        var facilities=new ArrayList<InfrastructurePlan.Facility>();facilities.add(f);
        if(f.foodDistrict()){
            var box=new InfrastructurePlan.Footprint(f.footprint().minX()+3,f.footprint().minZ()-16,f.footprint().minX()+18,f.footprint().minZ()-1);
            facilities.add(new InfrastructurePlan.Facility(FoodDistrictReservations.retailId(f.site()),f.site(),FacilityKind.SHOP,box,f.groundY(),Direction.WEST,
                    InfrastructurePlan.FOOD_RETAIL_TEMPLATE_POLICY,InfrastructurePlan.rooms(FacilityKind.SHOP,box,f.groundY())));
        }
        Constructor<InfrastructurePlan> c=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);c.setAccessible(true);return c.newInstance(7L,"a".repeat(64),"b".repeat(64),facilities,List.of(),List.of());
    }
    private static NativeBuilding build(GameTestHelper helper,InfrastructurePlan.Facility f,boolean reverse)throws Exception{
        var plan=plan(f);var chunks=new LinkedHashMap<Long,ProtoChunk>();var order=new ArrayList<ChunkPos>();
        for(int z=Math.floorDiv(f.footprint().minZ(),16);z<=Math.floorDiv(f.footprint().maxZ(),16);z++)
            for(int x=Math.floorDiv(f.footprint().minX(),16);x<=Math.floorDiv(f.footprint().maxX(),16);x++)order.add(new ChunkPos(x,z));if(reverse)Collections.reverse(order);
        for(var position:order){var chunk=chunk(helper,position,60);InfrastructureGeneration.build(chunk,plan);chunks.put(position.toLong(),chunk);}return new NativeBuilding(chunks);
    }
    private static ProtoChunk chunk(GameTestHelper helper,ChunkPos position,int top){
        var level=helper.getLevel();var chunk=new ProtoChunk(position,UpgradeData.EMPTY,level,level.registryAccess().registryOrThrow(Registries.BIOME),null);chunk.setPersistedStatus(ChunkStatus.CARVERS);
        var p=new BlockPos.MutableBlockPos();for(int y=-64;y<=top;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){p.set(position.getMinBlockX()+x,y,position.getMinBlockZ()+z);chunk.setBlockState(p,Blocks.STONE.defaultBlockState(),false);}return chunk;
    }
    private static Set<BlockPos> walk(NativeBuilding world,InfrastructurePlan.Facility f){
        return walk(world,f,p->true);
    }
    private static Set<BlockPos> walk(NativeBuilding world,InfrastructurePlan.Facility f,java.util.function.Predicate<BlockPos> permitted){
        Set<BlockPos> visited=new HashSet<>();Queue<BlockPos> pending=new ArrayDeque<>();visited.add(f.entrance());pending.add(f.entrance());
        while(!pending.isEmpty()){
            var here=pending.remove();for(Direction direction:List.of(Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST))for(int rise:new int[]{0,1,-1}){
                BlockPos next=here.relative(direction).offset(0,rise,0);if(!f.footprint().contains(next.getX(),next.getZ())||next.getY()<f.minimumY()||next.getY()>f.maximumY()||visited.contains(next))continue;
                if(rise!=0&&!(world.getBlockState(here.below()).getBlock() instanceof StairBlock)&&!(world.getBlockState(next.below()).getBlock() instanceof StairBlock))continue;
                if(permitted.test(next)&&canStand(world,next)){visited.add(next);pending.add(next);if(visited.size()>250_000)throw new IllegalStateException("Asset walkability search exceeded its fixed volume budget");}
            }
        }return visited;
    }
    private static boolean canStand(BlockGetter world,BlockPos feet){
        var support=world.getBlockState(feet.below()).getCollisionShape(world,feet.below());
        if(support.toAabbs().stream().noneMatch(b->b.maxY>=.999&&b.minX<.8&&b.maxX>.2&&b.minZ<.8&&b.maxZ>.2))return false;
        AABB body=new AABB(feet.getX()+.2,feet.getY()+.001,feet.getZ()+.2,feet.getX()+.8,feet.getY()+1.8,feet.getZ()+.8);
        for(int y=feet.getY();y<=feet.getY()+1;y++){BlockPos at=new BlockPos(feet.getX(),y,feet.getZ());for(var box:world.getBlockState(at).getCollisionShape(world,at).toAabbs())if(box.move(at).intersects(body))return false;}
        return true;
    }
    private static final class NativeBuilding implements BlockGetter{
        final Map<Long,ProtoChunk> chunks;NativeBuilding(Map<Long,ProtoChunk> chunks){this.chunks=chunks;}
        public BlockState getBlockState(BlockPos p){var c=chunks.get(ChunkPos.asLong(p.getX()>>4,p.getZ()>>4));return c==null?Blocks.AIR.defaultBlockState():c.getBlockState(p);}
        public FluidState getFluidState(BlockPos p){return getBlockState(p).getFluidState();}public BlockEntity getBlockEntity(BlockPos p){var c=chunks.get(ChunkPos.asLong(p.getX()>>4,p.getZ()>>4));return c==null?null:c.getBlockEntity(p);}
        public int getHeight(){return 384;}public int getMinBuildHeight(){return -64;}
        long hash(){long result=0;for(var entry:chunks.entrySet())result^=entry.getKey()*31+InfrastructureConstructionGameTests.hash(entry.getValue());return result;}
    }
    private static long hash(ProtoChunk chunk){long h=0xcbf29ce484222325L;var p=new BlockPos.MutableBlockPos();for(int y=-64;y<128;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){p.set(chunk.getPos().getMinBlockX()+x,y,chunk.getPos().getMinBlockZ()+z);h=(h^Block.getId(chunk.getBlockState(p)))*0x100000001b3L;}return h;}
    private static void refuse(GameTestHelper helper,Runnable action){boolean failed=false;try{action.run();}catch(IllegalArgumentException|IllegalStateException expected){failed=true;}helper.assertTrue(failed,"Unsafe construction was accepted");}
}
