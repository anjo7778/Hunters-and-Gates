package com.huntersandgates.test;
import com.huntersandgates.cityprovider.NativeClipboardAdmission;
import com.huntersandgates.cityprovider.NativeProceduralAdmission;
import com.huntersandgates.cityprovider.GeographicConstructionPolicy;
import me.daddychurchill.CityWorld.worldgen.ExternalConstructionMask;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.*;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
/** Actual vanilla template/edge writes over real generated chunks. API controls,
 * never a substitute for the full geographic construction and reopening gate. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeClipboardInfluenceGameTests {
 private static final class ActualChunkView extends GenerationChunkHolder {
  private final ChunkAccess actual;
  ActualChunkView(ChunkAccess actual){super(actual.getPos());this.actual=actual;}
  @Override public ChunkAccess getChunkIfPresentUnchecked(ChunkStatus requested){if(!requested.isOrBefore(actual.getPersistedStatus()))throw new IllegalStateException("Requested native status is not actually generated");return actual;}
  @Override public ChunkStatus getPersistedStatus(){return actual.getPersistedStatus();}
  @Override public int getTicketLevel(){throw new UnsupportedOperationException("No scheduling in this native read view");}
  @Override public int getQueueLevel(){throw new UnsupportedOperationException("No scheduling in this native read view");}
 }
 private record TestMask(int westX,int z,boolean reserved,boolean split) implements ExternalConstructionMask,GeographicConstructionPolicy {
  public String fingerprint(){return "0".repeat(64);}public boolean geographic(){return true;}
  public boolean blocksBuildings(int x,int z){return reserved&&x==westX&&z==this.z;}
  public boolean blocksRoads(int x,int z){return false;}public boolean forcedRoad(int x,int z){return false;}
  public int siteKey(int x,int z){return split&&x==westX&&z==this.z?2:1;}
 }
 private record Fixture(ServerLevel level,WorldGenRegion region,ChunkPos cp,BlockPos inside,BlockPos neighbor,BoundingBox outer,StructureTemplate template,StructurePlaceSettings settings){
  TestMask mask(boolean reserved,boolean split){return new TestMask(cp.x-1,cp.z,reserved,split);}
  BoundingBox structural(){return template.getBoundingBox(settings,inside);}
  boolean place(){return template.placeInWorld(region,inside,inside,settings,level.random,Block.UPDATE_CLIENTS);}
  boolean admit(TestMask mask){return NativeClipboardAdmission.placeAdmitted(template,mask,structural(),level.getMinBuildHeight(),level.getMaxBuildHeight(),0,this::place);}
 }
 private static Fixture fixture(GameTestHelper h){
  var level=h.getLevel();var at=h.absolutePos(new BlockPos(16,8,16));var cp=new ChunkPos(at);
  var cache=StaticCache2D.<GenerationChunkHolder>create(cp.x,cp.z,1,(x,z)->new ActualChunkView(level.getChunk(x,z)));
  var region=new WorldGenRegion(level,cache,ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES),level.getChunk(cp.x,cp.z));
  var inside=new BlockPos(cp.getMinBlockX(),at.getY(),cp.getMinBlockZ()+8);var neighbor=inside.west();var source=inside.east(5);
  level.setBlock(source,Blocks.STONE.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
  var template=new StructureTemplate();template.fillFromWorld(level,source,new Vec3i(1,1,1),false,Blocks.STRUCTURE_VOID);
  level.setBlock(inside,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
  level.setBlock(neighbor,Blocks.NETHER_BRICK_FENCE.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
  var outer=new BoundingBox(cp.getMinBlockX(),level.getMinBuildHeight(),cp.getMinBlockZ(),cp.getMaxBlockX(),level.getMaxBuildHeight()-1,cp.getMaxBlockZ());
  h.assertTrue(!level.getBlockState(neighbor).getValue(FenceBlock.EAST),"Actual native neighbor starts disconnected");
  return new Fixture(level,region,cp,inside,neighbor,outer,template,new StructurePlaceSettings().setIgnoreEntities(true));
 }
 private static boolean parentRejects(Fixture f){try{NativeProceduralAdmission.beforeWrite(f.neighbor,Blocks.NETHER_BRICK_FENCE.defaultBlockState());return false;}catch(IllegalStateException expected){return expected.getMessage().contains("escaped its complete admitted world footprint");}}
 @GameTest(template="formation_arena",timeoutTicks=200)
 public static void geographicBuildingClipboardOriginalVanillaEdgeStillCannotEscapeOuterLot(GameTestHelper h){
  var f=fixture(h);f.level.setBlock(f.inside,Blocks.STONE.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);var shape=new BitSetDiscreteVoxelShape(1,1,1);shape.fill(0,0,0);boolean rejected=false;
  try(var outer=NativeProceduralAdmission.enterFootprint(f.mask(false,false),f.outer,f.level.getMinBuildHeight(),f.level.getMaxBuildHeight())){
   try{outer.call(()->StructureTemplate.updateShapeAtEdge(f.region,Block.UPDATE_CLIENTS,shape,f.inside));}catch(IllegalStateException failure){rejected=failure.getMessage().contains("x="+f.neighbor.getX());}
  }
  h.assertTrue(rejected&&!f.level.getBlockState(f.neighbor).getValue(FenceBlock.EAST),"Original strict outer guard still rejects before actual native neighbor mutation");h.succeed();
 }
 @GameTest(template="formation_arena",timeoutTicks=200)
 public static void geographicBuildingClipboardCheckedInfluencePreservesActualOriginalNeighborUpdate(GameTestHelper h){
  var f=fixture(h);boolean actual;
  try(var outer=NativeProceduralAdmission.enterFootprint(f.mask(false,false),f.outer,f.level.getMinBuildHeight(),f.level.getMaxBuildHeight())){actual=f.admit(f.mask(false,false));h.assertTrue(parentRejects(f),"Exact old parent guard must restore after the native template returns");}
  h.assertTrue(actual&&f.level.getBlockState(f.inside).is(Blocks.STONE)&&f.level.getBlockState(f.neighbor).getValue(FenceBlock.EAST),"Actual original native template and its face-neighbor update must both settle");h.succeed();
 }
 @GameTest(template="formation_arena",timeoutTicks=200)
 public static void geographicBuildingClipboardReservedInfluenceDeclinesBeforeAnyOriginalWrite(GameTestHelper h){
  var f=fixture(h);boolean[] called={false};boolean accepted;
  try(var outer=NativeProceduralAdmission.enterFootprint(f.mask(true,false),f.outer,f.level.getMinBuildHeight(),f.level.getMaxBuildHeight())){accepted=NativeClipboardAdmission.placeAdmitted(f.template,f.mask(true,false),f.structural(),f.level.getMinBuildHeight(),f.level.getMaxBuildHeight(),0,()->{called[0]=true;return f.place();});h.assertTrue(parentRejects(f),"Declined child preserves original parent scope");}
  h.assertTrue(!accepted&&!called[0]&&f.level.getBlockState(f.inside).isAir()&&!f.level.getBlockState(f.neighbor).getValue(FenceBlock.EAST),"A road/rail/facility neighbor reservation denies the complete placement before any original call");h.succeed();
 }
 @GameTest(template="formation_arena",timeoutTicks=200)
 public static void geographicBuildingClipboardInfluenceCannotCrossItsOriginalCityIdentity(GameTestHelper h){
  var f=fixture(h);h.assertTrue(!f.admit(f.mask(false,true))&&f.level.getBlockState(f.inside).isAir()&&!f.level.getBlockState(f.neighbor).getValue(FenceBlock.EAST),"Unreserved land in another city cannot authorize native neighbor mutation");h.succeed();
 }
 @GameTest(template="formation_arena",timeoutTicks=200)
 public static void geographicBuildingClipboardActualProcessedEscapeInsideHaloStillFailsBeforeWrite(GameTestHelper h){
  var f=fixture(h);f.settings.addProcessor(new StructureProcessor(){
   @Override public StructureTemplate.StructureBlockInfo process(LevelReader world,BlockPos origin,BlockPos pivot,StructureTemplate.StructureBlockInfo raw,StructureTemplate.StructureBlockInfo current,StructurePlaceSettings settings,StructureTemplate template){return new StructureTemplate.StructureBlockInfo(current.pos().west(),current.state(),current.nbt());}
   @Override protected StructureProcessorType<?> getType(){throw new UnsupportedOperationException("This native processor control is not serialized");}
  });boolean denied=false;
  try{f.admit(f.mask(false,false));}catch(IllegalStateException failure){denied=failure.getMessage().contains("palette/rotation escaped");}
  h.assertTrue(denied&&f.level.getBlockState(f.inside).isAir()&&f.level.getBlockState(f.neighbor).is(Blocks.NETHER_BRICK_FENCE),"Native processed structural rows remain constrained to exact original template bounds, even inside the checked neighbor influence");h.succeed();
 }
 @GameTest(template="formation_arena",timeoutTicks=200)
 public static void geographicBuildingClipboardBeyondInfluenceWriteFailsAndRestoresParent(GameTestHelper h){
  var f=fixture(h);var beyond=f.inside.west(2);f.level.setBlock(beyond,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);boolean denied=false;
  try(var outer=NativeProceduralAdmission.enterFootprint(f.mask(false,false),f.outer,f.level.getMinBuildHeight(),f.level.getMaxBuildHeight())){
   try{NativeClipboardAdmission.placeAdmitted(f.template,f.mask(false,false),f.structural(),f.level.getMinBuildHeight(),f.level.getMaxBuildHeight(),0,()->{f.region.setBlock(beyond,Blocks.GOLD_BLOCK.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);return true;});}catch(IllegalStateException failure){denied=failure.getMessage().contains("escaped its complete admitted world footprint");}
   h.assertTrue(parentRejects(f),"Failure restores exact original outer scope");
  }
  h.assertTrue(denied&&f.level.getBlockState(beyond).isAir(),"Checked one-block influence grants no writes farther away");h.succeed();
 }
 @GameTest(template="formation_arena",timeoutTicks=200)
 public static void geographicBuildingClipboardWorldHeightClampCannotAdmitInvalidStructuralBounds(GameTestHelper h){
  var f=fixture(h);int min=f.level.getMinBuildHeight(),max=f.level.getMaxBuildHeight();var top=new BoundingBox(f.inside.getX(),max-1,f.inside.getZ(),f.inside.getX(),max-1,f.inside.getZ());var influence=NativeClipboardAdmission.placementInfluenceBounds(top,min,max);
  h.assertTrue(influence.maxY()==max-1&&influence.minY()==max-2,"Native neighbor influence remains within actual world height");boolean[] called={false};var invalid=new BoundingBox(f.inside.getX(),max,f.inside.getZ(),f.inside.getX(),max,f.inside.getZ());
  h.assertTrue(!NativeClipboardAdmission.placeAdmitted(f.template,f.mask(false,false),invalid,min,max,0,()->{called[0]=true;return true;})&&!called[0],"Influence clamping cannot rescue an out-of-height structural template");h.succeed();
 }
}
