package com.huntersandgates.test.city;

import com.google.gson.GsonBuilder;
import com.huntersandgates.worldgen.provider.CityGenerationProviders;
import com.huntersandgates.worldgen.provider.CityProviderBinding;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Visible native generator audition. Never shipped; deliberately not full city acceptance. */
@Mod(value="huntersgates_city_preview", dist=Dist.CLIENT)
public final class CityProviderPreview {
    private final Minecraft mc=Minecraft.getInstance();
    private final Path output=mc.gameDirectory.toPath().resolve("provider-evidence");
    private final List<Map<String,Object>> checks=new java.util.concurrent.CopyOnWriteArrayList<>(), frames=new java.util.concurrent.CopyOnWriteArrayList<>();
    private final long started=System.nanoTime();
    private final long seed=Long.getLong("huntersgates.cityPreviewSeed",9L);
    private int stage, worldFrames, captureAfter;
    private long stepStart=started;
    private long betaWarningSeen;
    private String phase="native title screen", capture;
    private String lastScreen="";
    private boolean finished;
    private CompletableFuture<?> operation;
    private BlockPos city;
    private List<LotInfo> lots=List.of();
    private String folder;
    private CityProviderBinding initialBinding;
    private Object firstServer;
    private String initialLotId;
    private Map<String,Integer> furniture=Map.of();
    private volatile Throwable asynchronousFailure;

    public CityProviderPreview() {
        if(!Boolean.getBoolean("huntersgates.cityProviderPreview"))
            throw new IllegalStateException("The generator audition requires its isolated launch profile");
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::render);
        report("RUNNING",null);
    }
    private boolean joined(){return mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null&&mc.screen==null;}
    private void next(String name){
        checks.add(Map.of("step",phase,"elapsed_ms",(System.nanoTime()-stepStart)/1_000_000));
        phase=name;stepStart=System.nanoTime();stage++;report("RUNNING",null);
        LogUtils.getLogger().info("HG CITY PREVIEW [{}] {}",stage,name);
    }
    private void tick(ClientTickEvent.Post event){
        if(finished)return;
        try {
            String screenClass=mc.screen==null?"none":mc.screen.getClass().getName();
            if(!lastScreen.equals(screenClass)){lastScreen=screenClass;LogUtils.getLogger().info("HG CITY PREVIEW screen {}",screenClass);}
            if(asynchronousFailure!=null)throw new IllegalStateException("Native server observation failed",asynchronousFailure);
            if(System.nanoTime()-started>900_000_000_000L||System.nanoTime()-stepStart>240_000_000_000L)
                throw new IllegalStateException("Preview deadline: "+phase);
            if(screenClass.equals("org.mtr.screen.BetaWarningScreen")){
                // Same pinned MTR acknowledgement as the existing full modern client fixture.
                // Its ordinary Escape handler only permits closing after the displayed 20 seconds.
                if(betaWarningSeen==0)betaWarningSeen=System.nanoTime();
                if(System.nanoTime()-betaWarningSeen>=21_000_000_000L){
                    var warning=mc.screen;warning.keyPressed(256,0,0);
                    if(mc.screen!=warning)checks.add(Map.of("step","acknowledged native MTR beta warning after its required display"));
                }
                return;
            }
            if(dismissKnownTutorial())return;
            if(mc.screen instanceof ConfirmScreen screen &&
                    (screen.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))||
                     screen.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))) {
                click(Component.translatable("gui.yes").getString());return;
            }
            if(stage>=12&&mc.screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen){
                click(Component.translatable("selectWorld.backupJoinSkipButton").getString());return;
            }
            if(stage==0&&mc.screen instanceof TitleScreen&&mc.getOverlay()==null){
                mc.getWindow().setTitle("HG CityWorld furnished-city TEST - separate disposable world");
                CreateWorldScreen.openFresh(mc,new TitleScreen());next("select native finite-city preset");
            }else if(stage==1&&mc.screen instanceof CreateWorldScreen screen){
                var state=screen.getUiState();
                state.setName("HG-CityWorld-Preview-"+seed);folder=state.getTargetFolder();
                state.setSeed(Long.toString(seed));state.setAllowCommands(true);
                state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
                var key=ResourceKey.create(net.minecraft.core.registries.Registries.WORLD_PRESET,
                        ResourceLocation.fromNamespaceAndPath("huntersgates_city_preview","furnished"));
                state.setWorldType(state.getNormalPresetList().stream().filter(t->t.preset()!=null&&t.preset().is(key)).findFirst().orElseThrow());
                click(Component.translatable("selectWorld.create").getString());next("native city world generation");
            }else if(stage==2&&joined()){
                var level=mc.getSingleplayerServer().overworld();
                if(!CityWorldAPI.isCityWorld(level))throw new IllegalStateException("Wrong actual chunk generator");
                initialBinding=CityProviderServer.bindingFor(level).orElseThrow(()->new IllegalStateException("Native generator has no saved provider binding"));
                if(!initialBinding.provider().equals("huntersgates:cityworld"))throw new IllegalStateException("Wrong selected provider");
                operation=CompletableFuture.supplyAsync(()->CityWorldAPI.nearestCity(level,BlockPos.ZERO,4096,120_000L).orElseThrow());
                next("bounded off-thread native city search");
            }else if(stage==3&&operation.isDone()){
                city=(BlockPos)operation.join();
                operation=onServer(()->{
                    var p=player();var level=p.serverLevel();
                    p.getAbilities().flying=true;p.onUpdateAbilities();
                    p.teleportTo(city.getX()+.5,Math.min(300,city.getY()+130),city.getZ()+140.5);
                    p.setYRot(180);p.setXRot(29);p.connection.teleport(p.getX(),p.getY(),p.getZ(),180,29);
                });next("native downtown chunks and framebuffer");
            }else if(stage==4&&operation.isDone()&&joined()&&worldFrames>100){
                operation.join();arm("downtown");next("capture downtown");
            }else if(stage==5&&capture==null){
                var level=mc.getSingleplayerServer().overworld();
                operation=CompletableFuture.supplyAsync(()->CityWorldAPI.findLots(level,city,
                        lot->lot.lotClass().contains("House")||lot.lotClass().contains("Apartment")||
                            "Apartments".equals(lot.interior()),768,1,90_000L));
                next("find actual residential interior plan");
            }else if(stage==6&&operation.isDone()){
                @SuppressWarnings("unchecked") var found=(List<LotInfo>)operation.join();lots=List.copyOf(found);
                if(lots.isEmpty())throw new IllegalStateException("No actual residence found within bounded preview area");
                operation=onServer(()->positionAtResidence(lots.getFirst()));
                next("native residence and furniture blocks");
            }else if(stage==7&&operation.isDone()&&joined()){
                operation.join();arm("residential-interior");next("capture actual furnished residence");
            }else if(stage==8&&capture==null){
                operation=onServer(()->{
                    var lot=lots.getFirst();var p=player();
                    p.connection.teleport(lot.chunk().getMinBlockX()+35.5,lot.streetLevel()+18,lot.chunk().getMinBlockZ()+35.5,135,21);
                });next("residential street view");
            }else if(stage==9&&operation.isDone()&&joined()){
                operation.join();arm("residential-street");next("capture street");
            }else if(stage==10&&capture==null){
                operation=onServer(()->{
                    var lot=lots.getFirst();var level=player().serverLevel();
                    if(CityWorldAPI.lotAtIfPlanned(level,lot.chunk().getMiddleBlockPosition(lot.streetLevel())).isEmpty())
                        throw new IllegalStateException("Generated lot lost its native plan");
                    initialLotId=CityGenerationProviders.forWorld(level).orElseThrow().peekLot(level,lot.chunk()).orElseThrow().id();
                });next("final native metadata consistency");
            }else if(stage==11&&operation.isDone()){
                operation.join();firstServer=mc.getSingleplayerServer();
                mc.level.disconnect();mc.disconnect(new TitleScreen());next("save and stop actual native server");
            }else if(stage==12&&mc.player==null&&mc.level==null&&mc.getSingleplayerServer()==null){
                mc.createWorldOpenFlows().openWorld(folder,()->{asynchronousFailure=new IllegalStateException("Actual saved preview could not reopen");});
                next("rejoin exact saved city world");
            }else if(stage==13&&joined()){
                if(firstServer==mc.getSingleplayerServer())throw new IllegalStateException("Rejoin did not create a fresh native server");
                var level=mc.getSingleplayerServer().overworld();
                operation=CityGenerationProviders.forWorld(level).orElseThrow().planLot(level,lots.getFirst().chunk());
                next("rebuild exact native lot metadata off thread after reopen");
            }else if(stage==14&&operation.isDone()){
                @SuppressWarnings("unchecked") var restored=(java.util.Optional<com.huntersandgates.worldgen.provider.CityGenerationProvider.Lot>)operation.join();
                if(restored.isEmpty()||!restored.orElseThrow().id().equals(initialLotId))throw new IllegalStateException("Saved native lot identity changed after reopen");
                operation=onServer(()->{
                    var level=player().serverLevel();
                    initialBinding.requireSame(CityProviderServer.bindingFor(level).orElseThrow());
                    var file=level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data").resolve(CityProviderServer.CHECKPOINT+".dat");
                    if(!Files.isRegularFile(file))throw new IllegalStateException("Provider checkpoint was not saved on disk");
                    var nativeLot=CityGenerationProviders.forWorld(level).orElseThrow().peekLot(level,lots.getFirst().chunk());
                    if(nativeLot.isEmpty())throw new IllegalStateException("Rejoined generated lot lost planned metadata");
                    positionAtResidence(lots.getFirst());
                    checks.add(Map.of("step","same-provider real disk-save and fresh native server rejoin","binding",initialBinding.toString(),"lot",nativeLot.orElseThrow().id(),"checkpoint",file.getFileName().toString()));
                });next("verify actual reopened provider and furniture");
            }else if(stage==15&&operation.isDone()){
                operation.join();finished=true;report("PREVIEW_COMPLETE",null);
                mc.getWindow().setTitle("HG furnished-city PREVIEW complete - visual review, not full acceptance");
                if(!Boolean.getBoolean("huntersgates.cityPreviewKeepOpen"))mc.stop();
            }
        }catch(Throwable error){
            finished=true;
            try(NativeImage failure=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
                Files.createDirectories(output);failure.writeToFile(output.resolve("failure.png"));
            }catch(Exception captureFailure){error.addSuppressed(captureFailure);}
            report("FAILED",error);LogUtils.getLogger().error("HG city preview failed",error);
            if(!Boolean.getBoolean("huntersgates.cityPreviewKeepOpen"))mc.stop();
        }
    }
    private boolean dismissKnownTutorial(){
        String name=mc.screen==null?"":mc.screen.getClass().getName();
        boolean society=name.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen");
        boolean system=name.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen");
        if(!society&&!system)return false;
        // Existing pinned full-client fixture: session-only native LATER, never disable prompts.
        var screen=mc.screen;int width=Math.min(society?560:590,screen.width-36),height=Math.min(society?300:318,screen.height-36);
        int left=(screen.width-width)/2,top=(screen.height-height)/2,bw=(width-44-16)/3;
        if(!screen.mouseClicked(left+14+bw+8+bw/2.0,top+height-29,0)||mc.screen==screen)
            throw new IllegalStateException("Pinned tutorial Later handler failed: "+name);
        checks.add(Map.of("step","postponed known native tutorial in disposable session","screen",name));
        return true;
    }
    private ServerPlayer player(){
        return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
    }
    private CompletableFuture<Void> onServer(Runnable task){
        return CompletableFuture.runAsync(task,mc.getSingleplayerServer());
    }
    private void positionAtResidence(LotInfo lot){
        var level=player().serverLevel();int x=lot.chunk().getMinBlockX(),z=lot.chunk().getMinBlockZ(),y=lot.streetLevel();
        var counts=new LinkedHashMap<String,Integer>();BlockPos eye=null;
        // Read the original generated room. No furnishing, carving, or block injection by this fixture.
        for(int yy=y+1;yy<=Math.min(y+14,level.getMaxBuildHeight()-3);yy++)for(int zz=z;zz<z+16;zz++)for(int xx=x;xx<x+16;xx++){
            var pos=new BlockPos(xx,yy,zz);var state=level.getBlockState(pos);
            String id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            if(id.contains("bed")||id.contains("chest")||id.contains("barrel")||id.contains("furnace")||id.contains("crafting_table")||id.contains("bookshelf"))
                counts.merge(id,1,Integer::sum);
            if(eye==null&&yy<=y+7&&xx>=x+3&&xx<=x+12&&zz>=z+3&&zz<=z+12&&state.isAir()&&level.getBlockState(pos.above()).isAir()
                    &&level.getBlockState(pos.below()).isSolidRender(level,pos.below()))eye=pos;
        }
        if(counts.isEmpty()||eye==null)throw new IllegalStateException("Residence has no observed furniture/safe room: "+lot+" "+counts);
        if(furniture.isEmpty()){
            furniture=Map.copyOf(counts);
            checks.add(Map.of("step","observed original residence furniture","blocks",furniture,"lot",lot.toString(),"eye",eye.toShortString()));
        }else if(!furniture.equals(counts))throw new IllegalStateException("Actual residence furniture changed across save/rejoin");
        player().connection.teleport(eye.getX()+.5,eye.getY(),eye.getZ()+.5,45,5);
    }
    private void arm(String name){capture=name;captureAfter=worldFrames+60;}
    private void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
        worldFrames++;
        if(finished||capture==null||worldFrames<captureAfter||mc.screen!=null||mc.level==null)return;
        try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            Files.createDirectories(output);var name=capture;var path=output.resolve(name+".png");image.writeToFile(path);
            var colors=new java.util.HashSet<Integer>();for(int y=0;y<image.getHeight();y+=13)for(int x=0;x<image.getWidth();x+=13)colors.add(image.getPixelRGBA(x,y));
            if(colors.size()<40)throw new IllegalStateException("Framebuffer lacks scene detail: "+name);
            frames.add(Map.of("name",name,"file",path.getFileName().toString(),"sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))),"colors",colors.size(),"frame",worldFrames));
            capture=null;report("RUNNING",null);
        }catch(Throwable error){asynchronousFailure=error;}
    }
    private List<AbstractWidget> widgets(List<? extends GuiEventListener> roots){
        var result=new ArrayList<AbstractWidget>();for(var root:roots){if(root instanceof AbstractWidget widget)result.add(widget);if(root instanceof ContainerEventHandler container)result.addAll(widgets(container.children()));}return result;
    }
    private void click(String label){
        var widget=widgets(mc.screen.children()).stream().filter(w->w.active&&w.visible&&w.getMessage().getString().equals(label)).findFirst().orElseThrow(()->new IllegalStateException("Missing native widget: "+label));
        double x=widget.getX()+widget.getWidth()/2.0,y=widget.getY()+widget.getHeight()/2.0;
        if(!mc.screen.mouseClicked(x,y,0))throw new IllegalStateException("Rejected native widget: "+label);mc.screen.mouseReleased(x,y,0);
    }
    private synchronized void report(String status,Throwable error){
        try{Files.createDirectories(output);var data=new LinkedHashMap<String,Object>();
            data.put("schema",2);data.put("status",status);data.put("scope","GENERATOR AND PROVIDER SAVE/REJOIN PREVIEW ONLY; no full Tellus/country/transport/growth acceptance");
            data.put("source",System.getProperty("huntersgates.cityPreviewSource","local"));data.put("seed",seed);data.put("world",folder);data.put("phase",phase);data.put("elapsed_ms",(System.nanoTime()-started)/1_000_000);
            data.put("screen_class",mc.screen==null?"none":mc.screen.getClass().getName());data.put("screen_title",mc.screen==null?"":mc.screen.getTitle().getString());data.put("updated_utc",Instant.now().toString());data.put("checks",List.copyOf(checks));data.put("frames",List.copyOf(frames));if(error!=null)data.put("error",error.toString());
            Files.writeString(output.resolve("result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(data));
        }catch(Exception failed){LogUtils.getLogger().error("Cannot record city preview evidence",failed);}
    }
}
