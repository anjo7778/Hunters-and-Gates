package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.worldgen.provider.CityGenerationProvider;
import com.huntersandgates.worldgen.provider.CityGenerationProviders;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Genuine generated furniture and native interactions. No city service/economy or furniture implementation. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class CityFurnitureNativeProbe {
    private static final boolean REOPEN=Boolean.getBoolean("huntersgates.cityFurnishingsReopen");
    private static final List<Map<String,Object>> checks=new ArrayList<>(),attempts=new ArrayList<>();
    private static final List<ChunkPos> ownedTickets=new ArrayList<>();
    private static MinecraftServer server;private static ServerLevel level;private static CityGenerationProvider provider;
    private static CompletableFuture<?> pending;private static List<LotInfo> candidates=List.of();
    private static com.google.gson.JsonObject previous;private static String previousHash,configuration;
    private static TestHunters fixture;private static BlockPos storage,chair,storageStand,chairStand;
    private static Map<String,Integer> materials;private static LotInfo selected;
    private static UUID seat;private static long began;private static int phase,candidateIndex,seatTicks,settlementTicks;private static boolean finished,dismounted;
    private static java.util.Map<String,Integer> observeRoomRolePools(ServerLevel level){
        var result=new java.util.TreeMap<String,Integer>();
        if(!net.neoforged.fml.ModList.get().isLoaded("huntersgates_city_furniture_rooms"))return result;
        for(String role:java.util.List.of("living_table","accent_table")){
            var tag=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates_city_furniture_rooms","furniture/"+role));
            int count=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getTag(tag).map(values->(int)values.stream().count()).orElse(0);
            result.put(role,count);
        }
        return result;
    }
    private static String observeRoomRoleAdapter(){
        return net.neoforged.fml.ModList.get().getModContainerById("huntersgates_city_furniture_rooms")
                .map(mod->mod.getModInfo().getVersion().toString()).orElse("");
    }
    private static String observePaletteHash(ServerLevel level)throws Exception{
        var id=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates_city_architecture","furniture-palette.json");
        var selected=level.getServer().getResourceManager().getResource(id);
        if(selected.isEmpty())return "";
        try(var input=selected.orElseThrow().open()){
            byte[] bytes=input.readNBytes(16_385);
            if(bytes.length>16_384)throw new IllegalStateException("Native furniture palette observation exceeds its bound");
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
        }
    }
    private static void require(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    @SubscribeEvent public static void begin(ServerStartedEvent event){
        if(!Boolean.getBoolean("huntersgates.cityFurnishingsProof"))return;
        server=event.getServer();began=System.nanoTime();
        try{
            require(server.isDedicatedServer()&&Files.isRegularFile(FMLPaths.GAMEDIR.get().resolve("city-provider-native.marker")),"Only the isolated marked dedicated fixture is admitted");
            require(net.neoforged.fml.ModList.get().isLoaded("mcwfurnitures")&&net.neoforged.fml.ModList.get().isLoaded("huntersgates_city_architecture"),"The selected original native furniture and architecture modules must actually load");
            level=server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath("huntersgates","city_architecture_native_test")));
            require(level!=null,"The original native architecture dimension must exist");provider=CityGenerationProviders.forWorld(level).orElseThrow();configuration=provider.configurationHash(level);
            var info=net.neoforged.fml.ModList.get().getModContainerById("mcwfurnitures").orElseThrow().getModInfo();
            var file=info.getOwningFile().getFile().getFilePath();String binary=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
            var pools=new TreeMap<String,Integer>();BuiltInRegistries.BLOCK.getTags().forEach(pair->{
                var key=pair.getFirst().location();if(key.getNamespace().equals("cityworld")&&key.getPath().startsWith("furniture/")){
                    int count=0;for(var block:pair.getSecond())if(BuiltInRegistries.BLOCK.getKey(block.value()).getNamespace().equals("mcwfurnitures")||(net.neoforged.fml.ModList.get().isLoaded("huntersgates_city_furniture_rooms")&&key.getPath().equals("furniture/lamp")))count++;
                    if(count>0)pools.put(key.toString(),count);
                }
            });require(pools.size()>=8,"Native CityWorld must resolve the actual furniture pools, not fall back to vanilla");
            checks.add(Map.of("name","actual_pinned_native_furniture_and_resolved_pools","mod_version",info.getVersion().toString(),"binary_sha256",binary,"configuration",configuration,"pools",pools,"furniture_palette",System.getProperty("huntersgates.cityFurnishingsPalette","original"),"palette_resource_sha256",observePaletteHash(level),"room_role_pools",observeRoomRolePools(level),"room_role_adapter",observeRoomRoleAdapter()));
            if(REOPEN){
                byte[] original=Files.readAllBytes(FMLPaths.GAMEDIR.get().resolve("city-furniture-native-result.json"));previousHash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(original));
                previous=com.google.gson.JsonParser.parseString(new String(original,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                require(previous.get("status").getAsString().equals("passed")&&previous.get("native_stop_completed").getAsBoolean()&&previous.get("source").getAsString().equals(System.getProperty("huntersgates.cityProviderNativeSource","local")),"Reopen needs the source-matched actual completed original native world");
                var identity=previous.getAsJsonArray("checks").get(0).getAsJsonObject();require(identity.get("configuration").getAsString().equals(configuration),"Native furniture/provider configuration changed across actual reopen");
                var chunk=previous.getAsJsonArray("selected_chunk");var at=new ChunkPos(chunk.get(0).getAsInt(),chunk.get(1).getAsInt());pending=provider.planLot(level,at);phase=1;
            }else{pending=CompletableFuture.supplyAsync(()->CityWorldAPI.findLots(level,BlockPos.ZERO,lot->!lot.isSchematic()&&lot.lotClass().contains("House"),512,8,30_000));phase=1;}
            write("running",null);
        }catch(Throwable failure){finish(failure);}
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        if(server==null||event.getServer()!=server||finished)return;
        try{
            require(System.nanoTime()-began<180_000_000_000L,"Native furniture component exceeded the original 180-second provider bound");
            if(phase==1){
                if(!pending.isDone())return;
                if(REOPEN){pending.join();var old=previous.getAsJsonArray("selected_chunk");var at=new ChunkPos(old.get(0).getAsInt(),old.get(1).getAsInt());candidates=List.of(CityWorldAPI.lotAtIfPlanned(level,at.getMiddleBlockPosition(64)).orElseThrow());}
                else{@SuppressWarnings("unchecked") var list=(List<LotInfo>)pending.join();candidates=list;}
                require(!candidates.isEmpty(),"No actual native house planned inside the original bounded search");phase=2;
            }
            if(phase==2){
                require(candidateIndex<candidates.size(),"No actual generated house has usable native storage and seating: "+attempts);
                if(!select(candidates.get(candidateIndex++))){if(REOPEN)throw new IllegalStateException("Original saved furniture is no longer usable");return;}
                fixture=TestHunters.observerInLevel(level,storageStand);fixture.player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                require(!fixture.player.isCreative()&&!fixture.player.isSpectator(),"Furniture interactions use an ordinary native survival player");
                phase=4;return;
            }
            if(phase==4){
                require(++settlementTicks<=200,"The actual furniture chunk did not become entity-ticking within its original fixture settlement bound");
                if(!level.areEntitiesLoaded(selected.chunk().toLong())||!level.isPositionEntityTicking(storage))return;
                if(REOPEN){var oldSeat=previous.getAsJsonArray("checks").get(3).getAsJsonObject().get("seat_uuid").getAsString();require(level.getEntity(UUID.fromString(oldSeat))==null,"A previously retired native seat reappeared from the actual saved world");}
                interactStorage();fixture.player.closeContainer();fixture.player.teleportTo(level,chairStand.getX()+.5,chairStand.getY(),chairStand.getZ()+.5,Set.of(),0,0);emptyHand();
                var result=fixture.player.gameMode.useItemOn(fixture.player,level,fixture.player.getMainHandItem(),InteractionHand.MAIN_HAND,hit(chair,chairStand));
                require(result.consumesAction()&&fixture.player.getVehicle()!=null,"Actual native chair use must mount its real seat");seat=fixture.player.getVehicle().getUUID();phase=3;return;
            }
            if(phase==3){
                if(!dismounted){
                    require(fixture.player.getVehicle()!=null&&fixture.player.getVehicle().getUUID().equals(seat),"The native chair must retain the same actual seated player");
                    if(++seatTicks<5)return;fixture.player.stopRiding();dismounted=true;seatTicks=0;return;
                }
                require(++seatTicks<=40,"Native seating did not retire its actual empty seat through ordinary ticks");
                if(level.getEntity(seat)!=null)return;
                checks.add(Map.of("name","actual_native_seating_and_ordinary_dismount_cleanup","chair",position(chair),"seat_uuid",seat.toString(),"empty_seat_removed",true,"observed_seated_ticks",5,"cleanup_ticks",seatTicks));
                finish(null);
            }
        }catch(Throwable failure){finish(failure);}
    }
    private static boolean select(LotInfo lot){
        var chunk=lot.chunk();for(int z=chunk.z-1;z<=chunk.z+1;z++)for(int x=chunk.x-1;x<=chunk.x+1;x++){
            var at=new ChunkPos(x,z);if(!level.getForcedChunks().contains(at.toLong())){level.setChunkForced(x,z,true);ownedTickets.add(at);}level.getChunk(x,z,ChunkStatus.FULL,true);
        }
        storage=null;chair=null;materials=new TreeMap<>();
        for(int y=lot.streetLevel()-2;y<=lot.streetLevel()+24;y++)for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++)for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++){
            var at=new BlockPos(x,y,z);var state=level.getBlockState(at);String id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();if(!id.startsWith("mcwfurnitures:"))continue;
            materials.merge(id,1,Integer::sum);var stand=standingBeside(at);if(stand==null)continue;
            if(storage==null&&level.getBlockEntity(at) instanceof Container){storage=at;storageStand=stand;}
            if(chair==null&&state.is(net.minecraft.tags.TagKey.create(Registries.BLOCK,ResourceLocation.fromNamespaceAndPath("cityworld","furniture/chair")))){chair=at;chairStand=stand;}
        }
        attempts.add(Map.of("chunk",List.of(chunk.x,chunk.z),"native_type",lot.lotClass(),"materials",materials,"has_storage",storage!=null,"has_chair",chair!=null));
        if(storage==null||chair==null||materials.size()<3)return false;
        selected=lot;checks.add(Map.of("name","actual_generated_native_house_furniture","chunk",List.of(chunk.x,chunk.z),"native_type",lot.lotClass(),"materials",materials,"storage",position(storage),"chair",position(chair)));
        if(REOPEN){
            var old=previous.getAsJsonArray("checks").get(1).getAsJsonObject();require(old.get("materials").toString().equals(new GsonBuilder().create().toJsonTree(materials).toString()),"Actual native furniture placements changed across saved-world reopen");
            require(old.get("storage").toString().equals(new GsonBuilder().create().toJsonTree(position(storage)).toString())&&old.get("chair").toString().equals(new GsonBuilder().create().toJsonTree(position(chair)).toString()),"Original native furniture positions changed across reopen");
        }
        return true;
    }
    private static BlockPos standingBeside(BlockPos at){
        for(var direction:Direction.Plane.HORIZONTAL){var p=at.relative(direction);if(level.hasChunkAt(p)&&level.getBlockState(p).getCollisionShape(level,p).isEmpty()&&level.getBlockState(p.above()).getCollisionShape(level,p.above()).isEmpty()&&!level.getBlockState(p.below()).getCollisionShape(level,p.below()).isEmpty())return p;}
        return null;
    }
    private static BlockHitResult hit(BlockPos at,BlockPos stand){
        var actual=level.clip(new net.minecraft.world.level.ClipContext(fixture.player.getEyePosition(),Vec3.atCenterOf(at),net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,fixture.player));
        require(actual.getType()==HitResult.Type.BLOCK&&actual.getBlockPos().equals(at),"The production interaction needs actual unobstructed native line of sight: "+at+" from "+stand);return actual;
    }
    private static List<Integer> position(BlockPos at){return List.of(at.getX(),at.getY(),at.getZ());}
    private static int bread(Container container){int result=0;for(int i=0;i<container.getContainerSize();i++)if(container.getItem(i).is(Items.BREAD))result+=container.getItem(i).getCount();return result;}
    private static Map<String,Integer> inventory(Container... containers){
        var result=new TreeMap<String,Integer>();for(var container:containers)for(int i=0;i<container.getContainerSize();i++){
            var item=container.getItem(i);if(item.isEmpty())continue;var one=item.copy();one.setCount(1);String key=one.saveOptional(level.registryAccess()).toString();result.merge(key,item.getCount(),Integer::sum);
        }return result;
    }
    private static void emptyHand(){for(int i=0;i<9;i++)if(fixture.player.getInventory().getItem(i).isEmpty()){fixture.player.getInventory().selected=i;return;}throw new IllegalStateException("Native fixture needs an actually empty hand; no original item is deleted");}
    private static void interactStorage(){
        if(!REOPEN)require(fixture.player.getInventory().add(new ItemStack(Items.BREAD,6)),"Initial fixture bread must enter the actual native inventory");emptyHand();
        var result=fixture.player.gameMode.useItemOn(fixture.player,level,fixture.player.getMainHandItem(),InteractionHand.MAIN_HAND,hit(storage,storageStand));
        require(result.consumesAction()&&fixture.player.containerMenu!=fixture.player.inventoryMenu,"Real native furniture use must open its own production menu");
        var container=(Container)level.getBlockEntity(storage);require(container!=null,"The native storage block entity must remain present");int before=bread(container);var original=inventory(container,fixture.player.getInventory());
        require(fixture.player.containerMenu.getCarried().isEmpty(),"No unobserved cursor escrow may enter the inventory trial");
        if(REOPEN){
            var old=previous.getAsJsonArray("checks").get(2).getAsJsonObject();require(before==old.get("stored_bread_after").getAsInt(),"Actual native block-entity inventory did not survive save/new-server load");
            require(bread(fixture.player.getInventory())==0,"The new observation player cannot manufacture another original deposit");
        }else{
            require(bread(fixture.player.getInventory())==6,"Only six initial fixture bread items fund this transfer");
            var source=fixture.player.containerMenu.slots.stream().filter(slot->slot.container==fixture.player.getInventory()&&slot.getItem().is(Items.BREAD)).findFirst().orElseThrow();
            fixture.player.containerMenu.clicked(source.index,0,ClickType.QUICK_MOVE,fixture.player);
            require(bread(fixture.player.getInventory())==0&&bread(container)==before+6,"Native production menu must conserve and actually transfer the initial six items");
        }
        require(original.equals(inventory(container,fixture.player.getInventory()))&&fixture.player.containerMenu.getCarried().isEmpty(),"Actual complete native items/components must be conserved");
        checks.add(Map.of("name",REOPEN?"actual_native_storage_inventory_survives_reopen":"actual_native_storage_menu_conserves_items","storage",position(storage),"stored_bread_before",before,"stored_bread_after",bread(container),"player_bread_after",bread(fixture.player.getInventory()),"complete_items_and_components_conserved",true,"native_menu",fixture.player.containerMenu.getClass().getName()));
    }
    private static void finish(Throwable failure){
        if(finished)return;finished=true;
        if(fixture!=null){fixture.player.closeContainer();fixture.player.stopRiding();fixture.close();fixture=null;}
        if(seat!=null){var own=level.getEntity(seat);if(own!=null)own.discard();}
        for(var at:ownedTickets)level.setChunkForced(at.x,at.z,false);
        try{
            if(failure==null)NativeStopEvidence.observe(server,()->{try{net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();write("passed",null);}catch(Exception error){throw new IllegalStateException(error);}});
            write(failure==null?"awaiting_native_stop":"failed",failure);if(failure!=null)failure.printStackTrace();
        }catch(Exception error){throw new IllegalStateException(error);}finally{server.halt(false);}
    }
    private static void write(String status,Throwable failure)throws java.io.IOException{
        var data=new LinkedHashMap<String,Object>();data.put("schema",1);data.put("status",status);data.put("mode",REOPEN?"reopen":"fresh");data.put("source",System.getProperty("huntersgates.cityProviderNativeSource","local"));
        data.put("scope","native furniture geometry/storage/seating component; no full city, employment, public property, economy, utility or transport acceptance");data.put("elapsed_ms",(System.nanoTime()-began)/1_000_000);data.put("checks",checks);data.put("attempts",attempts);data.put("native_stop_completed",status.equals("passed"));
        if(selected!=null)data.put("selected_chunk",List.of(selected.chunk().x,selected.chunk().z));if(previousHash!=null)data.put("previous_result_sha256",previousHash);if(failure!=null)data.put("error",failure.toString());
        Files.writeString(FMLPaths.GAMEDIR.get().resolve(REOPEN?"city-furniture-reopen-result.json":"city-furniture-native-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(data));
    }
}
