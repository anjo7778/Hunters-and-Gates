package com.huntersandgates.test;

import com.huntersandgates.destruction.DestructionBlockStates;
import com.huntersandgates.destruction.DestructionFunding;
import com.huntersandgates.destruction.DestructionGeometry;
import com.huntersandgates.destruction.DestructionLedger;
import com.huntersandgates.destruction.DestructionPolicy;
import com.huntersandgates.destruction.DestructionProfile;
import com.huntersandgates.destruction.DestructionSavedData;
import com.huntersandgates.destruction.DestructionService;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real loaded actors, native chunk writes, saved NBT and one paid native cast. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class DestructionGameTests {
    private static final String BATCH="huntersgates_destruction";
    private DestructionGameTests() {}

    @GameTest(template="empty",timeoutTicks=100,batch="huntersgates_unknown_hunter_identity")
    public static void unknownNativeHunterCannotGrantAnIdleSocietyRepairExemption(GameTestHelper h){
        var level=h.getLevel();var body=net.solocraft.init.SololevelingModEntities.HUNTER.get().create(level);
        h.assertTrue(body!=null,"The required native Hunter type exists independently of optional Society");
        try{
            body.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2,2,2))));
            h.assertTrue(level.addFreshEntity(body),"One original unmanaged native body is published");
            h.assertTrue(!com.huntersandgates.destruction.DestructionCityBridge.idleKnownHunter(body),
                    "An unmanaged actor cannot acquire Society identity or bypass a repair hold, including when Society is absent");
        }finally{body.discard();}
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40,batch=BATCH)
    public static void defaultOffPreservesBlocksAndCreatesNoDamage(GameTestHelper h){
        h.assertTrue(DestructionPolicy.defaults().mode()==DestructionPolicy.Mode.OFF,"New worlds default to no destruction");
        try(var f=new Fixture(h,DestructionPolicy.Mode.OFF)){
            BlockPos wall=f.wall();int before=f.saved.ledger().entries().size();
            f.impact(wall);DestructionService.process(f.server);
            h.assertTrue(f.level.getBlockState(wall).is(Blocks.STONE),"OFF leaves the actual wall intact");
            h.assertTrue(f.saved.ledger().entries().size()==before,"OFF creates no repair debt");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40,batch=BATCH)
    public static void visualModeDoesNotMutateOrJournalBlocks(GameTestHelper h){
        try(var f=new Fixture(h,DestructionPolicy.Mode.VISUAL)){
            BlockPos wall=f.wall();int before=f.saved.ledger().entries().size();
            f.impact(wall);DestructionService.process(f.server);
            h.assertTrue(f.level.getBlockState(wall).is(Blocks.STONE),"Visual mode leaves physical collision unchanged");
            h.assertTrue(f.saved.ledger().entries().size()==before,"Visual effects do not create a reconstruction invoice");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40,batch=BATCH)
    public static void actualClippedBeamQueuesOneJournaledWallMutation(GameTestHelper h){
        try(var f=new Fixture(h,DestructionPolicy.Mode.LIMITED)){
            BlockPos wall=f.wall(),behind=wall.south();
            f.level.setBlock(behind,Blocks.STONE.defaultBlockState(),3);
            Vec3 start=Vec3.atCenterOf(wall.north(2));
            Vec3 clipped=PowerCombat.blockedEnd(f.level,f.actor,start,start.add(0,0,5));
            h.assertTrue(clipped.z<wall.getZ()+.01,"Native collision clips at the wall face");
            UUID attack=UUID.randomUUID();int before=f.saved.ledger().entries().size();
            DestructionService.beam(f.actor,attack,start,clipped,DestructionProfile.BEAM,.35,1024);
            DestructionService.beam(f.actor,attack,start,clipped,DestructionProfile.BEAM,.35,1024);
            h.assertTrue(f.level.getBlockState(wall).is(Blocks.STONE),"A hit queues terrain work until after combat");
            DestructionService.process(f.server);
            h.assertTrue(f.level.getBlockState(wall).isAir(),"A paid-strength clipped beam breaches ordinary stone");
            h.assertTrue(f.level.getBlockState(behind).is(Blocks.STONE),"A clipped beam does not tunnel into the next wall cell");
            var entry=f.saved.ledger().activeEntry(key(f.level,wall)).orElse(null);
            h.assertTrue(entry!=null&&entry.status()==DestructionLedger.Status.DAMAGED,"The actual write has an active journal receipt");
            h.assertTrue(f.saved.ledger().entries().size()==before+1,"Repeated observation of one attack cannot create duplicate debt");
            DestructionService.process(f.server);
            h.assertTrue(f.saved.ledger().entries().size()==before+1,"Processing a completed shot is idempotent");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40,batch=BATCH)
    public static void negativeBeamFaceTargetsTheStruckCellWithoutExtendingBehindIt(GameTestHelper h){
        var cells=DestructionGeometry.beam(new Vec3(-7.5,80.5,-8.5),new Vec3(-11,80.5,-8.5),.3);
        h.assertTrue(cells.contains(new BlockPos(-12,80,-9))&&!cells.contains(new BlockPos(-13,80,-9)),
                "Negative integer faces select the struck cell and stop before the next cell");
        try(var f=new Fixture(h,DestructionPolicy.Mode.LIMITED)){
            BlockPos wall=f.wall(),behind=wall.west();
            f.level.setBlock(behind,Blocks.STONE.defaultBlockState(),3);
            Vec3 start=Vec3.atCenterOf(wall.east(2));
            Vec3 end=PowerCombat.blockedEnd(f.level,f.actor,start,start.add(-4,0,0));
            DestructionService.beam(f.actor,UUID.randomUUID(),start,end,DestructionProfile.BEAM,.35,1024);
            DestructionService.process(f.server);
            h.assertTrue(f.level.getBlockState(wall).isAir()&&f.level.getBlockState(behind).is(Blocks.STONE),
                    "An actual negative-direction collision breaches exactly its contacted layer");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40,batch=BATCH)
    public static void destructiveAttackPreservesContainersBedrockAndFluids(GameTestHelper h){
        try(var f=new Fixture(h,DestructionPolicy.Mode.REALISTIC)){
            BlockPos chest=f.pos(3,3,3),bedrock=f.pos(4,3,3),water=f.pos(3,3,4),wetSlab=f.pos(4,3,4),ordinary=f.pos(5,3,5);
            f.level.setBlock(chest,Blocks.CHEST.defaultBlockState(),3);
            h.assertTrue(f.level.getBlockEntity(chest) instanceof ChestBlockEntity,"Fixture has a real inventory block entity");
            ((ChestBlockEntity)f.level.getBlockEntity(chest)).setItem(0,new ItemStack(Items.DIAMOND,11));
            f.level.setBlock(bedrock,Blocks.BEDROCK.defaultBlockState(),3);
            f.level.setBlock(water,Blocks.WATER.defaultBlockState(),3);
            var waterlogged=Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED,true);
            f.level.setBlock(wetSlab,waterlogged,3);
            f.level.setBlock(ordinary.below(),Blocks.AIR.defaultBlockState(),3);
            f.level.setBlock(ordinary,Blocks.STONE.defaultBlockState(),3);
            for(var position:new BlockPos[]{chest,bedrock,water,wetSlab,ordinary})f.impact(position);
            DestructionService.process(f.server);
            h.assertTrue(f.level.getBlockState(ordinary).isAir(),"A positive control proves destruction was admitted");
            h.assertTrue(f.level.getBlockState(chest).is(Blocks.CHEST)
                    &&((ChestBlockEntity)f.level.getBlockEntity(chest)).getItem(0).getCount()==11,"Containers and contents survive");
            h.assertTrue(f.level.getBlockState(bedrock).is(Blocks.BEDROCK),"Unbreakable blocks survive");
            h.assertTrue(f.level.getBlockState(water).is(Blocks.WATER)&&f.level.getBlockState(wetSlab).equals(waterlogged),"Fluids and waterlogged blocks survive");
            for(var position:new BlockPos[]{chest,bedrock,water,wetSlab})
                h.assertTrue(f.saved.ledger().activeEntry(key(f.level,position)).isEmpty(),"Protected cells create no repair claim");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40,batch=BATCH)
    public static void deadSourceCancelsItsPendingTerrainWork(GameTestHelper h){
        try(var f=new Fixture(h,DestructionPolicy.Mode.LIMITED)){
            BlockPos wall=f.wall();int before=f.saved.ledger().entries().size();
            f.impact(wall);f.actor.discard();DestructionService.process(f.server);
            h.assertTrue(f.level.getBlockState(wall).is(Blocks.STONE)&&f.saved.ledger().entries().size()==before,
                    "An actor removed before the processing boundary cannot mutate terrain");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40,batch=BATCH)
    public static void unloadedBoundaryCannotAcquireAChunkOrDamageClaim(GameTestHelper h){
        try(var f=new Fixture(h,DestructionPolicy.Mode.LIMITED)){
            ChunkPos edge=loadedWestOfUnloaded(f.level,f.actor.chunkPosition());
            h.assertTrue(edge!=null,"Fixture must find a loaded chunk next to an unloaded east neighbor");
            int y=f.pos(0,3,0).getY(),x=edge.getMaxBlockX(),z=edge.getMinBlockZ()+8;
            BlockPos unloaded=new BlockPos(x+1,y,z);
            f.actor.setPos(x-.5,y,z+.5);
            h.assertTrue(f.level.getChunkSource().getChunkNow(edge.x+1,edge.z)==null,"Target chunk starts absent");
            int chunks=f.level.getChunkSource().getLoadedChunksCount();
            Vec3 start=new Vec3(x-.5,y+.5,z+.5),end=start.add(3,0,0);
            DestructionService.beam(f.actor,UUID.randomUUID(),start,end,DestructionProfile.BEAM,.25,1024);
            f.impact(unloaded);DestructionService.process(f.server);
            h.assertTrue(f.level.getChunkSource().getChunkNow(edge.x+1,edge.z)==null
                    &&f.level.getChunkSource().getLoadedChunksCount()==chunks,"Attack inspection does not load its missing boundary chunk");
            h.assertTrue(f.saved.ledger().activeEntry(key(f.level,unloaded)).isEmpty(),"An unobserved cell has no damage or repair receipt");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40,batch=BATCH)
    public static void placingThenRemovingABlockInvalidatesAutomaticRestoration(GameTestHelper h){
        try(var f=new Fixture(h,DestructionPolicy.Mode.LIMITED)){
            BlockPos wall=f.wall();f.impact(wall);DestructionService.process(f.server);
            var entry=f.saved.ledger().activeEntry(key(f.level,wall)).orElse(null);
            h.assertTrue(entry!=null&&entry.status()==DestructionLedger.Status.DAMAGED,"The real write starts repairable");
            f.level.setBlock(wall,Blocks.OAK_PLANKS.defaultBlockState(),3);
            f.level.setBlock(wall,Blocks.AIR.defaultBlockState(),3);
            h.assertTrue(f.saved.ledger().entry(entry.id()).orElseThrow().status()==DestructionLedger.Status.CONFLICT,
                    "Native LevelChunk writes remember a player's intervening edit even after the cell becomes air again");
            DestructionService.process(f.server);
            h.assertTrue(f.level.getBlockState(wall).isAir(),"The edit cannot be overwritten by delayed damage work");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40,batch=BATCH)
    public static void actualDamageJournalSurvivesNativeNbtRoundTrip(GameTestHelper h){
        try(var f=new Fixture(h,DestructionPolicy.Mode.LIMITED)){
            BlockPos wall=f.wall();f.impact(wall);DestructionService.process(f.server);
            var entry=f.saved.ledger().activeEntry(key(f.level,wall)).orElse(null);
            h.assertTrue(entry!=null,"Only a completed world mutation is persisted");
            var encoded=f.saved.save(new CompoundTag(),f.level.registryAccess());
            var decoded=DestructionSavedData.load(encoded,f.level.registryAccess());
            h.assertTrue(decoded.healthy(f.server.overworld().getSeed()),"Native NBT retains matching world identity");
            h.assertTrue(entry.equals(decoded.ledger().entry(entry.id()).orElse(null))&&decoded.ledger().policy().equals(f.saved.ledger().policy()),
                    "Policy, actor attribution, block states and journal status survive a save/reload");
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40,batch=BATCH)
    public static void unknownSavedSchemaIsPreservedReadOnly(GameTestHelper h){
        var level=h.getLevel();long seed=level.getServer().overworld().getSeed();
        var future=new DestructionSavedData(seed).save(new CompoundTag(),level.registryAccess());
        future.putInt("schema",Integer.MAX_VALUE);future.putString("future_extension","opaque");
        future.putByteArray("future_bytes",new byte[]{9,3,1,7});
        var decoded=DestructionSavedData.load(future,level.registryAccess());
        h.assertTrue(!decoded.healthy(seed),"Unknown future schema disables writes");
        boolean refused=false;
        try{decoded.ledger();}catch(IllegalStateException expected){refused=true;}
        h.assertTrue(refused,"Quarantined data cannot expose a writable ledger");
        h.assertTrue(decoded.save(new CompoundTag(),level.registryAccess()).equals(future),"Unknown data is preserved byte-for-byte in NBT values");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40,batch=BATCH)
    public static void publicRefundOriginSurvivesNativeNbtUntilItsReceiptIsSettled(GameTestHelper h){
        var f=publicOriginFixture(h);var registries=h.getLevel().registryAccess();
        long seed=h.getLevel().getServer().overworld().getSeed();
        var reserved=DestructionSavedData.load(f.saved().save(new CompoundTag(),registries),registries);
        h.assertTrue(reserved.healthy(seed)&&reserved.publicRefundOrigin(f.jobId()).orElseThrow().equals(f.quote()),
                "An open zero-credit reservation preserves its exact public origin");
        h.assertTrue(f.saved().ledger().recordCredit(f.jobId(),UUID.randomUUID(),1),"The isolated journal fixture records its pending unit");
        var replacement=new DestructionFunding.PublicQuote(f.quote().journalId(),f.quote().dimension(),f.quote().position(),
                f.quote().facilityId(),"different-workshop",f.quote().country()+1,f.quote().propertyVersion(),1,f.quote().quotedTick());
        h.assertTrue(!f.saved().clearPublicRefundOrigin(f.jobId())&&!f.saved().putPublicRefundOrigin(f.jobId(),replacement)
                &&f.saved().publicRefundOrigin(f.jobId()).orElseThrow().equals(f.quote()),
                "Unreturned public credit cannot lose or replace its originating workshop and country");
        h.assertTrue(f.saved().ledger().advanceRepairCursor(f.jobId(),f.entryId())&&f.saved().ledger().closeRepair(f.jobId()),
                "The refundable journal points to the exact damaged entry and is closed");
        var encoded=f.saved().save(new CompoundTag(),registries);
        h.assertTrue(encoded.getInt("schema")==2,"Public origins use the current schema");
        var decoded=DestructionSavedData.load(encoded,registries);
        h.assertTrue(decoded.healthy(seed)&&decoded.publicRefundOrigin(f.jobId()).orElseThrow().equals(f.quote()),
                "A valid pending public refund reloads with every immutable quote field intact");
        var job=decoded.ledger().job(f.jobId()).orElseThrow();
        h.assertTrue(job.closed()&&job.cursor()==f.entryId()&&job.available()==1,"Reload retains its exact closed job and unreturned balance");
        h.assertTrue(decoded.ledger().recordRefund(f.jobId(),UUID.randomUUID(),1)&&decoded.clearPublicRefundOrigin(f.jobId()),
                "A recorded refund permits clearing only its now-settled origin");
        var settled=DestructionSavedData.load(decoded.save(new CompoundTag(),registries),registries);
        h.assertTrue(settled.healthy(seed)&&settled.publicRefundOrigin(f.jobId()).isEmpty()
                &&settled.ledger().job(f.jobId()).orElseThrow().available()==0,"Settled origin removal survives native NBT");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40,batch=BATCH)
    public static void missingPublicRefundOriginQuarantinesBothCurrentAndLegacyNbt(GameTestHelper h){
        var missing=closedPublicCreditNbt(h);missing.put("public_refunds",new ListTag());
        missing.putString("preserve_extension","pending public refund");
        assertPreservedReadOnly(h,missing,"Schema 2 refuses public credit with no saved refund origin");
        var legacy=missing.copy();legacy.putInt("schema",1);legacy.remove("public_refunds");
        assertPreservedReadOnly(h,legacy,"Schema 1 cannot fabricate an origin for unresolved public credit");
        var safeLegacy=new DestructionSavedData(h.getLevel().getServer().overworld().getSeed())
                .save(new CompoundTag(),h.getLevel().registryAccess());
        safeLegacy.putInt("schema",1);safeLegacy.remove("public_refunds");
        var migrated=DestructionSavedData.load(safeLegacy,h.getLevel().registryAccess());
        h.assertTrue(migrated.healthy(h.getLevel().getServer().overworld().getSeed())
                &&migrated.save(new CompoundTag(),h.getLevel().registryAccess()).getInt("schema")==2,
                "Legacy data without unresolved public credit still migrates");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40,batch=BATCH)
    public static void mismatchedPublicRefundPositionPreservesTheOriginalNbtReadOnly(GameTestHelper h){
        var mismatched=closedPublicCreditNbt(h);
        var origin=mismatched.getList("public_refunds",Tag.TAG_COMPOUND).getCompound(0);
        origin.putLong("position",BlockPos.of(origin.getLong("position")).east().asLong());
        mismatched.putByteArray("preserve_extension",new byte[]{1,9,7,3});
        assertPreservedReadOnly(h,mismatched,"A public refund origin must match the journal entry selected by its closed job");
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch=BATCH)
    public static void paidNativeBlasterDamagesTerrainOnlyAtItsFireTransition(GameTestHelper h){
        try(var f=new Fixture(h,DestructionPolicy.Mode.LIMITED);var hunter=FormationGameTests.prepare(h,PowerMastery.BEGINNER)){
            var player=hunter.player;BlockPos standing=f.pos(3,2,1);
            player.setPos(standing.getX()+.5,standing.getY(),standing.getZ()+.5);
            player.setYRot(0);player.setXRot(0);player.setNoGravity(true);
            hunter.state().MP=HunterMana.maximum(player);
            var wall=new ArrayList<BlockPos>();
            for(int x=0;x<8;x++)for(int y=2;y<6;y++){
                BlockPos cell=f.pos(x,y,5);f.level.setBlock(cell,Blocks.GLASS.defaultBlockState(),3);wall.add(cell);
            }
            try{
                double before=HunterMana.current(player);
                HunterAbilityRegistry.cast(player,PowerAbilities.byId("gaster_blaster").name());
                var constructs=f.level.getEntitiesOfClass(PowerConstructEntity.class,player.getBoundingBox().inflate(12),
                        e->e.ownedBy(player)&&e.kind()==PowerConstructEntity.BLASTER);
                h.assertTrue(constructs.size()==1&&HunterMana.current(player)<before,"The native registry admits and charges one real blaster");
                var source=constructs.getFirst();
                for(int i=1;i<source.chargeTicks();i++)source.tick();
                DestructionService.process(f.server);
                h.assertTrue(wall.stream().allMatch(p->f.level.getBlockState(p).is(Blocks.GLASS)),"Charging never damages the wall");
                source.tick();
                h.assertTrue(wall.stream().allMatch(p->f.level.getBlockState(p).is(Blocks.GLASS)),"The firing frame still resolves combat before terrain work");
                DestructionService.process(f.server);
                var damaged=wall.stream().filter(p->f.level.getBlockState(p).isAir()).toList();
                h.assertTrue(!damaged.isEmpty(),"The actual paid blaster hook queues a clipped wall breach");
                BlockPos repairedByPlayer=damaged.getFirst();
                long receipts=f.saved.ledger().entries().stream().filter(e->e.key().equals(key(f.level,repairedByPlayer))).count();
                f.level.setBlock(repairedByPlayer,Blocks.GLASS.defaultBlockState(),3);
                for(int i=0;i<30&&!source.isRemoved();i++)source.tick();
                DestructionService.process(f.server);
                h.assertTrue(f.level.getBlockState(repairedByPlayer).is(Blocks.GLASS),"Remaining visual frames cannot damage a newly placed replacement");
                h.assertTrue(f.saved.ledger().entries().stream().filter(e->e.key().equals(key(f.level,repairedByPlayer))).count()==receipts,
                        "One fired shot creates no second repair receipt for the same position");
            }finally{PowerCombat.clear(player);}
        }
        h.succeed();
    }

    private record PublicOriginFixture(DestructionSavedData saved,long entryId,UUID jobId,DestructionFunding.PublicQuote quote) {}
    /** Isolated serialization records only: no city service, world block, or native money is changed. */
    private static PublicOriginFixture publicOriginFixture(GameTestHelper h){
        var level=h.getLevel();var saved=new DestructionSavedData(level.getServer().overworld().getSeed());
        UUID incident=UUID.randomUUID();BlockPos position=h.absolutePos(new BlockPos(4,3,4));
        var entry=saved.ledger().stageDamage(incident,UUID.randomUUID(),key(level,position),
                DestructionBlockStates.encode(Blocks.STONE.defaultBlockState()),DestructionBlockStates.encode(Blocks.AIR.defaultBlockState()),
                level.getGameTime()).orElseThrow();
        h.assertTrue(saved.ledger().confirmDamage(entry.id()),"The serialized origin belongs to a DAMAGED entry");
        var job=saved.ledger().createRepairJob(incident,new UUID(0,0)).orElseThrow();
        var quote=new DestructionFunding.PublicQuote(incident,level.dimension().location().toString(),position.asLong(),
                "serialization-facility","serialization-workshop",17,8,1,level.getGameTime());
        h.assertTrue(saved.putPublicRefundOrigin(job.id(),quote),"A zero-credit public job reserves its exact origin");
        return new PublicOriginFixture(saved,entry.id(),job.id(),quote);
    }
    private static CompoundTag closedPublicCreditNbt(GameTestHelper h){
        var f=publicOriginFixture(h);
        h.assertTrue(f.saved().ledger().recordCredit(f.jobId(),UUID.randomUUID(),1)
                &&f.saved().ledger().advanceRepairCursor(f.jobId(),f.entryId())&&f.saved().ledger().closeRepair(f.jobId()),
                "The isolated pending refund fixture has a closed job with an exact journal cursor");
        return f.saved().save(new CompoundTag(),h.getLevel().registryAccess());
    }
    private static void assertPreservedReadOnly(GameTestHelper h,CompoundTag original,String reason){
        var decoded=DestructionSavedData.load(original,h.getLevel().registryAccess());
        h.assertTrue(!decoded.healthy(h.getLevel().getServer().overworld().getSeed()),reason);
        boolean refused=false;
        try{decoded.ledger();}catch(IllegalStateException expected){refused=true;}
        h.assertTrue(refused&&decoded.save(new CompoundTag(),h.getLevel().registryAccess()).equals(original),
                "Quarantined public refund data keeps its original NBT and cannot expose a writable ledger");
    }

    private static DestructionLedger.Key key(ServerLevel level,BlockPos position){
        return new DestructionLedger.Key(level.dimension().location().toString(),position.asLong());
    }
    private static ChunkPos loadedWestOfUnloaded(ServerLevel level,ChunkPos center){
        for(int radius=0;radius<=32;radius++)for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            if(Math.max(Math.abs(dx),Math.abs(dz))!=radius)continue;
            int x=center.x+dx,z=center.z+dz;
            if(level.getChunkSource().getChunkNow(x,z)!=null&&level.getChunkSource().getChunkNow(x+1,z)==null)return new ChunkPos(x,z);
        }
        return null;
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final ServerLevel level;
        final MinecraftServer server;
        final DestructionOrdinaryWorldScope ordinaryWorld;
        DestructionSavedData saved;
        DestructionPolicy previous;
        Zombie actor;
        boolean closed;
        Fixture(GameTestHelper helper,DestructionPolicy.Mode mode){
            this.helper=helper;level=helper.getLevel();server=level.getServer();
            ordinaryWorld=DestructionOrdinaryWorldScope.enter(helper,pos(4,3,4));
            try{
                saved=DestructionService.data(server);previous=saved.ledger().policy();
                actor=helper.spawnWithNoFreeWill(EntityType.ZOMBIE,new BlockPos(1,2,1));actor.setNoGravity(true);
                helper.assertTrue(level.getEntity(actor.getUUID())==actor&&actor.isAlive(),"Fixture uses a real admitted living source");
                saved.ledger().policy(DestructionPolicy.defaults().withMode(mode).withPlayerProperty(true)
                        .withAutomaticPublicRepairs(false).withBudgets(256,4096));
                saved.setDirty();
            }catch(RuntimeException|Error failure){
                try{close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}
                throw failure;
            }
        }
        BlockPos pos(int x,int y,int z){return helper.absolutePos(new BlockPos(x,y,z));}
        BlockPos wall(){BlockPos position=pos(4,3,4);level.setBlock(position.below(),Blocks.AIR.defaultBlockState(),3);level.setBlock(position,Blocks.STONE.defaultBlockState(),3);return position;}
        void impact(BlockPos position){
            DestructionService.impact(actor,UUID.randomUUID(),Vec3.atCenterOf(position),DestructionProfile.COLOSSUS,.25,1024);
        }
        @Override public void close(){
            if(closed)return;closed=true;
            try{
                try{if(actor!=null)actor.discard();}
                finally{if(saved!=null&&previous!=null){saved.ledger().policy(previous);saved.setDirty();}}
            }finally{ordinaryWorld.close();}
        }
    }
}
