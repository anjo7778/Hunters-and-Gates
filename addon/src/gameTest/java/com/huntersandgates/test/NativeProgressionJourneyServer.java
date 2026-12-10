package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.huntersandgates.progression.UncappedProgressionRules;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.UnconfiguredPipelineHandler;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.LevelUpProcedure;
import net.solocraft.procedures.MaxXPProcedure;

/** Disposable, ordinary dedicated-server disk/rejoin qualification. Starting XP
 * is a controlled fixture, not an earned combat or Sans trial playthrough. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class NativeProgressionJourneyServer {
    private static final int[] LEVELS={10,50,100,250,1000,10000,100000,1000000};
    private static Scenario active;
    private NativeProgressionJourneyServer(){}
    @SubscribeEvent public static void started(ServerStartedEvent e){
        if(!Boolean.getBoolean("huntersgates.progressionJourney"))return;
        try{active=new Scenario(e.getServer());}catch(Throwable t){fail(e.getServer(),t);}
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        if(active==null||active.finished||active.server!=e.getServer())return;
        try{active.tick();}catch(Throwable t){fail(e.getServer(),t);}
    }
    private static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
    private static void fail(MinecraftServer server,Throwable t){
        t.printStackTrace();
        try{
            var result=active==null?new LinkedHashMap<String,Object>():active.report;
            result.put("status","failed");result.put("failure",t.toString());
            String stage=System.getProperty("huntersgates.progressionJourneyStage","startup");
            Files.writeString(FMLPaths.GAMEDIR.get().resolve(stage+"-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));
        }catch(Exception failure){t.addSuppressed(failure);}
        if(active!=null)active.finished=true;
        server.halt(false);
    }
    private static SololevelingModVariables.PlayerVariables state(ServerPlayer p){
        return p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
    }
    private static PlayerDataStorage storage(MinecraftServer server)throws Exception{
        var field=net.minecraft.server.players.PlayerList.class.getDeclaredField("playerIo");field.setAccessible(true);
        return (PlayerDataStorage)field.get(server.getPlayerList());
    }
    private static UUID identity(int level){return UUID.nameUUIDFromBytes(("HG-native-progression-"+level).getBytes(StandardCharsets.UTF_8));}
    private static final class Player implements AutoCloseable{
        ServerPlayer p;final EmbeddedChannel channel;final Connection transport;final CommonListenerCookie cookie;
        boolean joined;
        Player(MinecraftServer server,int level,int index){
            var profile=new GameProfile(identity(level),"HG_Number_"+index);
            var initial=CommonListenerCookie.createInitial(profile,false);
            cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);
            p=new ServerPlayer(server,server.overworld(),profile,cookie.clientInformation());
            transport=new Connection(PacketFlow.SERVERBOUND);
            channel=new EmbeddedChannel(new UnconfiguredPipelineHandler.Inbound(),transport);
            NetworkRegistry.configureMockConnection(transport);
            p.connection=new ServerGamePacketListenerImpl(server,transport,p,cookie);
            p.setGameMode(GameType.SURVIVAL);p.getAbilities().instabuild=false;p.getAbilities().invulnerable=false;
            p.setPos(.5,-59,.5);
        }
        void join(){p.server.getPlayerList().placeNewPlayer(transport,p,cookie);joined=true;acknowledge();}
        void acknowledge(){
            channel.runPendingTasks();channel.checkException();
            Object next;
            while((next=channel.readOutbound())!=null){
                if(next instanceof net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket move)
                    p.connection.handleAcceptTeleportPacket(new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket(move.getId()));
                if(next instanceof net.minecraft.network.protocol.common.ClientboundKeepAlivePacket keep)
                    p.connection.handleKeepAlive(new net.minecraft.network.protocol.common.ServerboundKeepAlivePacket(keep.getId()));
            }
        }
        @Override public void close(){if(joined){p.server.getPlayerList().remove(p);joined=false;}p.discard();channel.finishAndReleaseAll();}
    }
    private static Map<String,Object> progression(ServerPlayer p){
        var s=state(p);var r=new LinkedHashMap<String,Object>();
        r.put("level",s.Level);r.put("previous",s.prevLevel);r.put("xp",s.Xp);r.put("max_xp",s.MaxXP);r.put("points",s.SkillPoints);
        r.put("strength",s.Strength);r.put("agility",s.Speed);r.put("perception",s.perception);r.put("vitality",s.Vitality);
        r.put("intelligence",s.Intelligence);r.put("durability",s.Durability);r.put("job",s.JOB);r.put("rank",s.HunterRank);r.put("system",s.Player);
        return r;
    }
    private static void verifyNumerical(ServerPlayer p,int n){
        var s=state(p);
        check(s.Level==n&&s.Xp==.125&&s.MaxXP==16L*n+8&&s.SkillPoints==7+3L*n,"Exact native level/XP/point checkpoint "+n);
        check(s.Strength==10+n&&s.Speed==20+n&&s.perception==30+n&&s.Vitality==40+n&&s.Intelligence==50+n&&s.Durability==60+n,
                "All six native automatic rewards survived "+n);
        check(s.Player&&s.JOB==0&&s.HunterRank==0,"Numerical fixture must not grant native job or rank");
        var original=p.getInventory().getItem(0);var marker=original.get(DataComponents.CUSTOM_DATA);
        check(original.is(Items.IRON_SWORD)&&original.getCount()==1&&original.getDamageValue()==37&&marker!=null
                &&marker.copyTag().getUUID("original").equals(identity(n)),"Native original equipment custody survives "+n);
    }
    private static final class Scenario{
        final MinecraftServer server;final Path directory,world;final String stage,run,source;
        final Map<String,Object> report=new LinkedHashMap<>();final List<Player> players=new ArrayList<>();
        final Map<String,Object> rows=new LinkedHashMap<>();int ticks;boolean finished;
        Scenario(MinecraftServer server)throws Exception{
            this.server=server;directory=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            stage=System.getProperty("huntersgates.progressionJourneyStage","");run=System.getProperty("huntersgates.progressionJourneyRun","");
            source=System.getProperty("huntersgates.progressionJourneySource","");
            check(List.of("seed","adopted","reopened").contains(stage)&&UUID.fromString(run).toString().equals(run)&&source.matches("[0-9a-f]{40}"),"Exact stage/run/source required");
            check(world.getParent().equals(directory)&&world.getFileName().toString().equals("native-world")
                    &&Files.readString(directory.resolve("progression-journey.marker")).trim().equals(run),"Only the explicitly marked disposable world is in scope");
            check(!Boolean.getBoolean("huntersgates.workshopRestart"),"Existing restart scenario must be inactive");
            report.put("schema",1);report.put("stage",stage);report.put("run",run);report.put("source",source);
            report.put("pid",ProcessHandle.current().pid());report.put("process_started",ProcessHandle.current().info().startInstant().orElseThrow().toString());
            report.put("world",world.toString());report.put("boot_time",server.overworld().getGameTime());report.put("os",System.getProperty("os.name"));
            report.put("scope","controlled native XP checkpoints; actual disk, offline adoption, login and death; not earned combat or Sans trials");
            report.put("policy",PowerPolicyServer.sharedProgressionVersion(server));
            check(PowerPolicyServer.sharedProgressionVersion(server)==(stage.equals("seed")?0:1),"Actual offline-adopted native policy required");
            server.overworld().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
        }
        void tick()throws Exception{
            ticks++;
            if(ticks==1){
                if(!stage.equals("seed"))check(NativeStatProjectionConfig.enabled(),"Native startup policy must work without the experimental switch");
                boolean prior=NativeStatProjectionConfig.ENABLED.get();
                int oldCap=server.overworld().getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP);
                try{
                    if(stage.equals("seed")){
                        NativeStatProjectionConfig.ENABLED.set(true);
                        server.overworld().getGameRules().getRule(SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP).set(0,server);
                    }
                    for(int index=0;index<LEVELS.length;index++){
                        int n=LEVELS[index];var f=new Player(server,n,index);players.add(f);
                        var file=world.resolve("playerdata").resolve(identity(n)+".dat");
                        if(stage.equals("seed")){
                            check(!Files.exists(file),"Never reseed existing numerical playerdata");
                            check(HunterClassRegistry.assign(f.p,HunterClassRegistry.FIGHTER),"Actual native class fixture assignment");
                            var s=state(f.p);s.Player=true;s.Level=0;s.prevLevel=0;s.Xp=UncappedProgressionRules.requiredBetween(0,n).doubleValue()+.125;
                            s.Strength=10;s.Speed=20;s.perception=30;s.Vitality=40;s.Intelligence=50;s.Durability=60;s.SkillPoints=7;s.JOB=0;s.HunterRank=0;
                            LevelUpProcedure.execute(f.p.level(),f.p.getX(),f.p.getY(),f.p.getZ(),f.p);
                            MaxXPProcedure.execute(f.p.level(),f.p);
                            s.Mana=HunterMana.maximum(f.p);s.MP=123;
                            var original=new ItemStack(Items.IRON_SWORD);original.setDamageValue(37);var mark=new CompoundTag();mark.putUUID("original",identity(n));
                            original.set(DataComponents.CUSTOM_DATA,CustomData.of(mark));f.p.getInventory().setItem(0,original);
                            verifyNumerical(f.p,n);storage(server).save(f.p);
                            check(Files.isRegularFile(file),"Native PlayerDataStorage must write the actual file");
                        }else{
                            check(Files.isRegularFile(file)&&server.getPlayerList().load(f.p).isPresent(),"Only original native playerdata may load");
                            verifyNumerical(f.p,n);
                            check(state(f.p).MP==123||stage.equals("reopened"),"Offline adoption itself must not refill native MP");
                        }
                        var row=new LinkedHashMap<String,Object>();row.put("uuid",identity(n).toString());row.put("raw_loaded",progression(f.p));row.put("raw_mp",state(f.p).MP);
                        rows.put(Integer.toString(n),row);
                        if(!stage.equals("seed"))f.join();
                    }
                }finally{
                    NativeStatProjectionConfig.ENABLED.set(prior);
                    server.overworld().getGameRules().getRule(SololevelingModGameRules.SOLO_LEVELING_LEVEL_CAP).set(oldCap,server);
                }
                if(stage.equals("seed")){finish();return;}
            }
            for(var p:players)p.acknowledge();
            if(ticks==35){
                for(int i=0;i<LEVELS.length;i++){
                    int n=LEVELS[i];var f=players.get(i);verifyNumerical(f.p,n);double mp=state(f.p).MP,max=HunterMana.maximum(f.p);
                    check(Double.isFinite(mp)&&mp>=0&&mp<=max&&Double.isFinite(max),"Actual native post-login MP remains finite and bounded");
                    row(n).put("after_login",progression(f.p));row(n).put("after_login_mp",mp);row(n).put("native_maximum_mp",max);
                }
                if(stage.equals("adopted")){finish();return;}
                server.overworld().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(true,server);
                for(var f:players){
                    f.p.hurt(f.p.damageSources().genericKill(),Float.MAX_VALUE);
                    check(!f.p.isAlive(),"Actual native damage must cause death before respawn");
                    f.p=server.getPlayerList().respawn(f.p,false,Entity.RemovalReason.KILLED);f.acknowledge();
                }
            }
            if(ticks==70){
                for(int i=0;i<LEVELS.length;i++){
                    int n=LEVELS[i];var f=players.get(i);verifyNumerical(f.p,n);
                    check(f.p.isAlive()&&Float.isFinite(f.p.getHealth())&&f.p.getHealth()>0,"Native death/respawn returns a live body");
                    double mp=state(f.p).MP;check(Double.isFinite(mp)&&mp>=0&&mp<=HunterMana.maximum(f.p),"Native death/rejoin MP remains bounded");
                    row(n).put("after_death",progression(f.p));row(n).put("after_death_mp",mp);
                }
                finish();
            }
            check(ticks<120,"Bounded native fixture must complete");
        }
        @SuppressWarnings("unchecked") Map<String,Object> row(int n){return (Map<String,Object>)rows.get(Integer.toString(n));}
        void finish()throws Exception{
            for(var f:players){storage(server).save(f.p);f.close();}
            server.saveEverything(true,true,true);IOUtilities.waitUntilIOWorkerComplete();
            report.put("status","passed");report.put("checkpoints",rows);report.put("finished_tick",server.overworld().getGameTime());
            Files.writeString(directory.resolve(stage+"-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report)+"\n");
            finished=true;server.halt(false);
        }
    }
}
