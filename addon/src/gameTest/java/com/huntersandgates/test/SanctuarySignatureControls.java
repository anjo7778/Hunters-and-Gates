package com.huntersandgates.test;

import com.huntersandgates.endgame.PrivateSanctuary;
import com.huntersandgates.endgame.PrivateSystemVault;
import com.huntersandgates.endgame.SanctuaryCombatPractice;
import com.huntersandgates.endgame.SanctuaryFacilities;
import com.huntersandgates.endgame.SanctuaryLayout;
import com.huntersandgates.endgame.SanctuaryLedger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Synchronous component controls on real native partial chunks and real native
 * player/capability/ledger objects. Setup constructs a secondary-level player,
 * explicitly loads only each reviewed fixture chunk, and writes its own layout.
 * It does not claim natural entry, reconnect timing, or ordinary clock ticks:
 * those remain the original travel case and unchanged rendered reconnect lane.
 * No fake chunk provider, production chunk ticket, or authority substitute. */
final class SanctuarySignatureControls {
    private SanctuarySignatureControls(){}

    static void run(GameTestHelper h,ServerLevel level,BlockPos origin)throws Exception{
        var home=h.getLevel();var spawn=home.getSharedSpawnPos();float angle=home.getSharedSpawnAngle();
        h.assertTrue(home==home.getServer().overworld(),"Signature recovery controls use the actual native Overworld");
        home.setDefaultSpawnPos(origin,0);
        try{
            try(var f=new Owner(h,level,origin)){
                var p=f.player();var position=p.position();var checkpoint=p.getData(PrivateSanctuary.RETURN).copy();
                f.tick(true);
                h.assertTrue(p.serverLevel()==level&&p.position().equals(position)
                    &&p.getData(PrivateSanctuary.RETURN).equals(checkpoint),
                    "An actual due guard poll with a valid native owner and partial signature preserves exact location and RETURN");
                f.assertPartial("The due owner poll does not acquire the three missing native chunks");
                f.assertCustody();

                p.setPos(f.plot.x()+13.5,64,f.plot.z()+6.5);f.tick(false);
                h.assertTrue(p.serverLevel()==level
                    &&p.position().distanceToSqr(Vec3.atBottomCenterOf(SanctuaryLayout.landing(f.plot)))<1
                    &&p.getData(PrivateSanctuary.RETURN).equals(checkpoint),
                    "Unavailable signature does not bypass original out-of-plot recovery to an already loaded safe landing");
                SanctuaryRecoveryControls.acknowledgeTravel(h,p);f.assertPartial("Safe containment recovery acquires no signature chunks");

                // Bit127 is in the one loaded southeast chunk; bits0 onward
                // start in unavailable northern chunks. This catches an early
                // UNAVAILABLE return that would hide a later known mismatch.
                var foreign=new SanctuaryLedger.Plot(new UUID(f.plot.owner().getMostSignificantBits(),
                    f.plot.owner().getLeastSignificantBits()^Long.MIN_VALUE),f.plot.index());
                h.assertTrue(signature(level,foreign).equals("MISMATCH"),
                    "A known different native owner bit wins even after earlier unavailable chunks");
                f.wrongMarker();
                h.assertTrue(signature(level,f.plot).equals("MISMATCH")&&f.loaded()==1,
                    "A real later loaded wrong marker dominates the three genuinely absent chunks");
                f.tick(true);f.assertReturned();f.assertCustody();
            }

            // NeoForge Entity.setPosRaw loads the destination chunk for an
            // added entity. Use a different actual owner for each station, so
            // fixture navigation cannot populate the intentionally absent
            // signature chunks before the real facility admission call.
            for(String facility:List.of("gallery","laboratory","practice")){
                double x=facility.equals("gallery")?-9.5:facility.equals("laboratory")?8.5:3.5;
                double z=facility.equals("gallery")?-5.5:facility.equals("laboratory")?-6.5:-1.5;
                try(var f=new Owner(h,level,origin,x,z)){
                    var p=f.player();var position=p.position();var checkpoint=p.getData(PrivateSanctuary.RETURN).copy();
                    f.tick(true);
                    h.assertTrue(p.serverLevel()==level&&p.position().equals(position)
                        &&p.getData(PrivateSanctuary.RETURN).equals(checkpoint),
                        "A due unavailable-signature poll preserves the actual owner at its loaded physical station: "+facility);
                    switch(facility){
                        case "gallery"->h.assertTrue(!SanctuaryFacilities.refreshGallery(p),
                            "Unavailable signature refuses actual gallery admission at its native station");
                        case "laboratory"->h.assertTrue(!SanctuaryFacilities.atLaboratory(p)&&SanctuaryFacilities.labReport(p).isEmpty()
                            &&p.getServer().getCommands().getDispatcher().execute(
                                "huntersystem sanctuary facilities lab research",p.createCommandSourceStack())==0,
                            "Unavailable signature refuses native laboratory inspection and paid research admission");
                        case "practice"->{
                            h.assertTrue(!SanctuaryFacilities.beginCourse(p),
                                "Unavailable signature refuses movement-course admission at its real start");
                            p.setPos(f.plot.x()+4.5,64,f.plot.z()-1.5);p.setOnGround(true);
                            h.assertTrue(!SanctuaryCombatPractice.start(p,SanctuaryCombatPractice.Mode.TARGET)
                                &&SanctuaryCombatPractice.report(p).isEmpty(),
                                "Unavailable signature refuses combat-practice admission and private reports");
                        }
                        default->throw new IllegalStateException(facility);
                    }
                    f.assertPartial("The actual facility call acquires no absent native signature chunk: "+facility);f.assertCustody();
                }
            }

            try(var f=new Owner(h,level,origin)){
                f.write(SanctuaryLayout.landing(f.plot).below(),Blocks.AIR.defaultBlockState());
                f.player().setPos(f.plot.x()+13.5,64,f.plot.z()+6.5);
                f.assertPartial("The unsafe-landing control has only unavailable or matching signature cells");
                f.tick(true);f.assertReturned();f.assertCustody();
                h.assertTrue(f.loaded()==1,"Original unsafe out-of-plot recovery does not load missing sanctuary chunks");
            }

            for(String denial:List.of("missing_checkpoint","foreign_checkpoint","wrong_plot","locked_system","below_unlock")){
                try(var f=new Owner(h,level,origin)){
                    var p=f.player();CompoundTag foreign=null;
                    switch(denial){
                        case "missing_checkpoint"->p.removeData(PrivateSanctuary.RETURN);
                        case "foreign_checkpoint"->{foreign=p.getData(PrivateSanctuary.RETURN).copy();
                            foreign.putUUID("owner",UUID.randomUUID());p.setData(PrivateSanctuary.RETURN,foreign.copy());}
                        case "wrong_plot"->{var wrong=p.getData(PrivateSanctuary.RETURN).copy();
                            wrong.putInt("plot",f.plot.index()+1);p.setData(PrivateSanctuary.RETURN,wrong);}
                        case "locked_system"->f.hunter.state().Player=false;
                        case "below_unlock"->f.hunter.state().Level=PrivateSanctuary.UNLOCK_LEVEL-1;
                        default->throw new IllegalStateException(denial);
                    }
                    f.tick(true);
                    h.assertTrue(p.serverLevel()==home&&p.position().distanceToSqr(Vec3.atBottomCenterOf(origin))<1,
                        "Unavailable marker chunks never excuse actual missing native owner authority: "+denial);
                    h.assertTrue(foreign==null?!p.hasData(PrivateSanctuary.RETURN):p.getData(PrivateSanctuary.RETURN).equals(foreign),
                        "Ordinary recovery consumes only a readable own checkpoint and preserves foreign bytes: "+denial);
                    f.assertCustody();h.assertTrue(f.loaded()==1,"Authority denial does not acquire sanctuary chunks: "+denial);
                }
            }

            try(var f=new Owner(h,level,origin)){
                f.complete();var p=f.player();
                h.assertTrue(signature(level,f.plot).equals("MATCH")&&f.loaded()==4,"All128 real loaded owner markers admit facilities");
                p.setPos(f.plot.x()-9.5,64,f.plot.z()-5.5);
                h.assertTrue(SanctuaryFacilities.refreshGallery(p),"The fully verified native owner starts actual gallery displays");
                var room=new AABB(f.plot.x()-12,60,f.plot.z()-12,f.plot.x()+13,70,f.plot.z()+13);
                var displays=originalGalleryBodies(h,level,p,room);
                p.setPos(f.plot.x()+3.5,64,f.plot.z()-1.5);p.setOnGround(true);
                boolean started=SanctuaryFacilities.beginCourse(p);
                h.assertTrue(started,"Actual verified movement-course admission succeeds before signature rejection"
                    +" signature="+signature(level,f.plot)+" position="+p.position());
                h.assertTrue(((Map<?,?>)field(null,SanctuaryFacilities.class,"COURSES")).containsKey(p),
                    "The actual successful movement admission retains its original native owner lease");
                var checkpoint=p.getData(PrivateSanctuary.RETURN).copy();f.wrongMarker();f.tick(false);
                h.assertTrue(p.serverLevel()==level&&p.getData(PrivateSanctuary.RETURN).equals(checkpoint)
                    &&displays.stream().allMatch(e->e.isRemoved()&&!nativeEntities(level).isLoaded(e.getUUID()))
                    &&!((Map<?,?>)field(null,SanctuaryFacilities.class,"COURSES")).containsKey(p)
                    &&!p.hasData(SanctuaryFacilities.PRACTICE),
                    "A non-matching tick immediately closes actual displays and the live course without advancing or saving practice");
                f.write(f.marker(),SanctuaryLayout.plan(f.plot).get(f.marker()));
                h.assertTrue(SanctuaryFacilities.beginCourse(p),"After all original markers match, ordinary explicit facility admission resumes");
                SanctuaryFacilities.close(p);f.assertCustody();
            }
        }finally{home.setDefaultSpawnPos(spawn,angle);}
    }

    /** FULL block availability and native entity-section query visibility are
     * different states. Observe the original admitted service bodies and the
     * native section owner; do not promote visibility or manufacture ticks. */
    @SuppressWarnings("unchecked")
    private static List<Display.TextDisplay> originalGalleryBodies(GameTestHelper h,ServerLevel level,ServerPlayer player,AABB room)
            throws ReflectiveOperationException{
        var gallery=((Map<?,?>)field(null,SanctuaryFacilities.class,"GALLERIES")).get(player);
        h.assertTrue(gallery!=null,"Actual gallery admission stores its original owner record");
        var bodies=List.copyOf((List<Display.TextDisplay>)field(gallery,gallery.getClass(),"bodies"));
        h.assertTrue(bodies.size()==3&&bodies.stream().map(Entity::getUUID).distinct().count()==3,
            "Exactly three distinct original native gallery bodies are retained by their owning service: count="+bodies.size());
        var manager=nativeEntities(level);
        var sections=(EntitySectionStorage<Entity>)field(manager,PersistentEntitySectionManager.class,"sectionStorage");
        var queried=level.getEntitiesOfClass(Display.TextDisplay.class,room,e->e.getPersistentData().hasUUID("huntersgates:sanctuary_display_owner")
            &&player.getUUID().equals(e.getPersistentData().getUUID("huntersgates:sanctuary_display_owner")));
        var visible=new ArrayList<Display.TextDisplay>();var observations=new ArrayList<String>();
        for(var body:bodies){
            var section=sections.getSection(SectionPos.asLong(body.blockPosition()));
            h.assertTrue(body.isAlive()&&!body.isRemoved()&&body.isAddedToLevel()&&body.level()==level&&!body.isAlwaysTicking()
                &&manager.isLoaded(body.getUUID())&&section!=null&&section.getEntities().anyMatch(e->e==body)
                &&body.getBoundingBox().intersects(room)&&body.getPersistentData().hasUUID("huntersgates:sanctuary_display_owner")
                &&player.getUUID().equals(body.getPersistentData().getUUID("huntersgates:sanctuary_display_owner")),
                "Every retained gallery original is actually admitted, live and owned by its real native entity section"
                    +" id="+body.getUUID()+" alive="+body.isAlive()+" added="+body.isAddedToLevel()
                    +" known="+manager.isLoaded(body.getUUID())+" section="+(section==null?"missing":section.getStatus())
                    +" in_section="+(section!=null&&section.getEntities().anyMatch(e->e==body))
                    +" in_room="+body.getBoundingBox().intersects(room));
            boolean accessible=section.getStatus().isAccessible();if(accessible)visible.add(body);
            h.assertTrue(accessible?level.getEntity(body.getUUID())==body:level.getEntity(body.getUUID())==null,
                "Native UUID query visibility agrees with the original body's actual section status"
                    +" id="+body.getUUID()+" status="+section.getStatus()+" actual_original="+(level.getEntity(body.getUUID())==body));
            observations.add(body.getUUID()+":"+section.getStatus());
        }
        com.mojang.logging.LogUtils.getLogger().info(
            "HG_SANCTUARY_SIGNATURE_COMPONENT_GALLERY: original_bodies={} queried_bodies={} section_visibility={}",
            bodies.size(),queried.size(),observations);
        h.assertTrue(queried.size()==visible.size()&&visible.stream().allMatch(body->queried.stream().anyMatch(e->e==body)),
            "The real world query exposes exactly the original bodies in accessible sections; no normal ticking is implied"
                +" expected_visible="+visible.size()+" queried="+queried.size());
        return bodies;
    }
    @SuppressWarnings("unchecked")
    private static PersistentEntitySectionManager<Entity> nativeEntities(ServerLevel level){
        try{return (PersistentEntitySectionManager<Entity>)field(level,ServerLevel.class,"entityManager");}
        catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
    }

    private static String signature(ServerLevel level,SanctuaryLedger.Plot plot)throws Exception{
        var method=SanctuaryLayout.class.getDeclaredMethod("signature",ServerLevel.class,SanctuaryLedger.Plot.class);
        method.setAccessible(true);return method.invoke(null,level,plot).toString();
    }
    private static Object field(Object owner,Class<?> type,String name)throws ReflectiveOperationException{
        var f=type.getDeclaredField(name);f.setAccessible(true);return f.get(owner);
    }

    private static final class Owner implements AutoCloseable {
        final GameTestHelper h;final ServerLevel level;final BlockPos origin;final TestHunters hunter;
        final SanctuaryLedger ledger;final SanctuaryLedger.Plot plot;
        final Map<UUID,ServerPlayer> byId;final List<ServerPlayer> players;
        final Map<ChunkPos,LevelChunk> chunks=new LinkedHashMap<>();
        final Map<BlockPos,BlockState> originalBlocks=new LinkedHashMap<>();
        final ThreadLocal<ServerLevel> writing;
        CompoundTag vault,ledgerSnapshot;ListTag inventory;double xp,gold;

        Owner(GameTestHelper h,ServerLevel level,BlockPos origin)throws Exception{this(h,level,origin,.5,6.5);}
        @SuppressWarnings("unchecked") Owner(GameTestHelper h,ServerLevel level,BlockPos origin,double x,double z)throws Exception{
            this.h=h;this.level=level;this.origin=origin;
            hunter=TestHunters.awakenedInLevel(h,level);var p=player();
            var get=SanctuaryLedger.class.getDeclaredMethod("get",net.minecraft.server.MinecraftServer.class);get.setAccessible(true);
            ledger=(SanctuaryLedger)get.invoke(null,level.getServer());
            var allocate=SanctuaryLedger.class.getDeclaredMethod("allocate",UUID.class);allocate.setAccessible(true);
            plot=((java.util.Optional<SanctuaryLedger.Plot>)allocate.invoke(ledger,p.getUUID())).orElseThrow();
            var list=level.getServer().getPlayerList();
            byId=(Map<UUID,ServerPlayer>)field(list,net.minecraft.server.players.PlayerList.class,"playersByUUID");
            players=(List<ServerPlayer>)field(list,net.minecraft.server.players.PlayerList.class,"players");
            writing=(ThreadLocal<ServerLevel>)field(null,SanctuaryLayout.class,"WRITING");
            try{
                h.assertTrue(loaded()==0&&signature(level,plot).equals("UNAVAILABLE")&&loaded()==0,
                    "The actual remote owner plot starts absent and observation acquires no native chunk");
                load(new ChunkPos(BlockPos.containing(plot.x()+x,64,plot.z()+z)));
                hunter.state().Player=true;hunter.state().Level=PrivateSanctuary.UNLOCK_LEVEL;hunter.state().dungeoning=false;
                p.setPos(plot.x()+x,64,plot.z()+z);p.setOnGround(true);
                byId.put(p.getUUID(),p);players.add(p);level.addNewPlayer(p);
                p.setData(PrivateSanctuary.RETURN,new PrivateSanctuary.ReturnPoint(p.getUUID(),plot.index(),
                    origin.getX()+.5,origin.getY(),origin.getZ()+.5,0,0).save());
                var original=new ItemStack(Items.IRON_SWORD);original.setDamageValue(37);
                original.set(DataComponents.CUSTOM_NAME,Component.literal("Original signature-control vault sword"));
                var serial=new CompoundTag();serial.putUUID("original",UUID.randomUUID());original.set(DataComponents.CUSTOM_DATA,CustomData.of(serial));
                h.assertTrue(p.getInventory().getItem(0).isEmpty(),"The controlled native custody slot starts empty");
                p.getInventory().setItem(0,original.copy());
                h.assertTrue(PrivateSystemVault.open(p)&&p.containerMenu instanceof ChestMenu,"The native owner opens its real private vault");
                var menu=(ChestMenu)p.containerMenu;
                h.assertTrue(!menu.quickMoveStack(p,PrivateSystemVault.EXPANDED_SLOTS+27).isEmpty()
                    &&p.getInventory().getItem(0).isEmpty()&&ItemStack.matches(menu.getSlot(0).getItem(),original),
                    "The actual native menu deposits precisely the original worn serialized sword");
                p.closeContainer();vault=p.getData(PrivateSystemVault.DATA).copy();inventory=p.getInventory().save(new ListTag());
                ledgerSnapshot=ledger.save(new CompoundTag(),level.registryAccess());xp=hunter.state().Xp;gold=hunter.state().golds;
                assertPartial("The controlled original native owner has exactly one loaded matching chunk");
            }catch(Exception|AssertionError failure){close();throw failure;}
        }
        ServerPlayer player(){return hunter.player;}
        int loaded(){int count=0;for(int x=(plot.x()-8)>>4;x<=(plot.x()+7)>>4;x++)
            for(int z=(plot.z()-4)>>4;z<=(plot.z()+3)>>4;z++)if(level.getChunkSource().getChunkNow(x,z)!=null)count++;return count;}
        void assertPartial(String message)throws Exception{
            int before=loaded();String observed=signature(level,plot);int after=loaded();
            h.assertTrue(before==1&&observed.equals("UNAVAILABLE")&&after==1,
                message+" loaded="+before+"->"+after+" signature="+observed);
        }
        void load(ChunkPos pos){
            var chunk=level.getChunk(pos.x,pos.z);chunks.put(pos,chunk);
            SanctuaryLayout.plan(plot).forEach((block,state)->{if(new ChunkPos(block).equals(pos))write(block,state);});
        }
        void complete(){for(int x=(plot.x()-8)>>4;x<=(plot.x()+7)>>4;x++)
            for(int z=(plot.z()-4)>>4;z<=(plot.z()+3)>>4;z++){var pos=new ChunkPos(x,z);if(!chunks.containsKey(pos))load(pos);}}
        void write(BlockPos pos,BlockState state){
            var chunk=chunks.get(new ChunkPos(pos));if(chunk==null)throw new IllegalStateException("Fixture write requires its existing native chunk");
            originalBlocks.putIfAbsent(pos.immutable(),chunk.getBlockState(pos));var prior=writing.get();writing.set(level);
            try{chunk.setBlockState(pos,state,false);}finally{if(prior==null)writing.remove();else writing.set(prior);}
            h.assertTrue(chunk.getBlockState(pos).equals(state),"Exact test-only native layout write");
        }
        BlockPos marker(){return new BlockPos(plot.x()+7,61,plot.z()+3);}
        void wrongMarker(){var original=chunks.get(new ChunkPos(marker())).getBlockState(marker());
            write(marker(),(original.is(Blocks.BLACK_CONCRETE)?Blocks.WHITE_CONCRETE:Blocks.BLACK_CONCRETE).defaultBlockState());}
        void tick(boolean due){var p=player();int tick=p.tickCount;
            try{p.tickCount=(int)Math.floorMod(-(long)p.getId(),40)+(due?0:1);PrivateSanctuary.tick(new PlayerTickEvent.Post(p));}
            finally{p.tickCount=tick;}}
        void assertReturned(){var p=player();h.assertTrue(p.serverLevel()==h.getLevel()
            &&p.position().distanceToSqr(Vec3.atBottomCenterOf(origin))<1&&!p.hasData(PrivateSanctuary.RETURN),
            "The original native recovery still returns to the exact safe original point and consumes its readable checkpoint");}
        void assertCustody(){var p=player();h.assertTrue(p.getData(PrivateSystemVault.DATA).equals(vault)
            &&p.getInventory().save(new ListTag()).equals(inventory)&&ledger.save(new CompoundTag(),level.registryAccess()).equals(ledgerSnapshot)
            &&hunter.state().Xp==xp&&hunter.state().golds==gold,
            "Guard/facility observation preserves the complete original vault, carried inventory, native allocation, XP and funds");}
        @Override public void close(){var p=player();SanctuaryFacilities.close(p);p.closeContainer();
            byId.remove(p.getUUID(),p);players.remove(p);hunter.close();
            var prior=writing.get();writing.set(level);
            try{originalBlocks.forEach((pos,state)->chunks.get(new ChunkPos(pos)).setBlockState(pos,state,false));}
            finally{if(prior==null)writing.remove();else writing.set(prior);}}
    }
}
