package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.families.sans.ranged.JudgmentAwakening;
import com.huntersandgates.families.sans.ranged.RangedPlayerSessions;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.PowerProgression;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.skill.HunterSkills;
import net.solocraft.util.HunterEvaluationRules;
import net.solocraft.util.HunterEvaluationManager;
import net.solocraft.util.JobChangeQuestManager;

/** Separate dedicated-server check. No migration helper, synthetic character or quest prerequisite. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class JudgmentRegistrationServer {
    private static final String RUN=System.getProperty("huntersgates.associationCheck","");
    private static final String PHASE=System.getProperty("huntersgates.associationPhase","");
    private static final List<String> STARTERS=List.of("gaster_blaster","bone_barrage","shortcut",
            "sans_emergency_shortcut","sans_soul_grip");
    private static final Map<String,Object> report=new LinkedHashMap<>();
    private static NativeSansRangedJourneyServer.Player body;
    private static int age,awakened;
    private static boolean finished;
    private static void require(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}

    @SubscribeEvent public static void tick(ServerTickEvent.Post event)throws Exception{
        if(RUN.isBlank()||finished)return;
        var server=event.getServer();
        Path dir=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
        Path world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        require(List.of("first","reopen").contains(PHASE)&&UUID.fromString(RUN).toString().equals(RUN)
                &&world.equals(dir.resolve("native-world"))&&dir.getFileName().toString().equals(RUN)
                &&Files.readString(dir.resolve("alpha1-association.marker")).trim().equals(RUN)
                &&!Files.exists(dir.resolve(PHASE+".json")),"Fresh disposable Association run only");
        try{
            if(!step(server,world))return;
            Path profile=dir.resolve("config/huntersgates-release.toml");
            require(!Files.isSymbolicLink(profile)&&Files.readAllLines(profile).stream()
                    .filter(line->!line.isBlank()&&!line.startsWith("#")).toList()
                    .equals(List.of("profile = \"alpha2-age-of-monarchs-v1\"")),"Exact release configuration");
            String digest=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(profile)));
            report.put("release_sha256",digest);
            if(PHASE.equals("reopen")){
                var prior=com.google.gson.JsonParser.parseString(Files.readString(dir.resolve("first.json"))).getAsJsonObject();
                require(digest.equals(prior.get("release_sha256").getAsString()),"Same native release file after restart");
            }
            report.put("status","passed");
        }catch(Throwable error){
            error.printStackTrace();report.put("status","failed");report.put("failure",error.toString());
            if(body!=null)report.put("messages",body.feedback);
        }
        finished=true;
        report.put("age",age);report.put("run",RUN);report.put("stage",PHASE);
        report.put("pid",ProcessHandle.current().pid());
        report.put("source",System.getProperty("huntersgates.associationSource"));
        try{
            Files.writeString(dir.resolve(PHASE+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(report),
                    java.nio.file.StandardOpenOption.CREATE_NEW);
        }finally{server.halt(false);}
    }

    private static boolean step(MinecraftServer server,Path world)throws Exception{
        require(++age<=600,"Bounded native evaluation or starter readiness timed out");
        boolean first=PHASE.equals("first");
        if(age==1){
            var id=UUID.fromString(System.getProperty("huntersgates.judgment.player"));
            require(server.isDedicatedServer()&&PowerPolicyServer.healthy(server)
                    &&PowerPolicyServer.sharedProgressionVersion(server)==1&&PowerPolicyServer.sansRangedVersion(server)==1
                    &&com.huntersandgates.release.Alpha1Profile.monarchsDevelopment()
                    &&com.huntersandgates.release.Alpha1Profile.newMonarchsWorld()==first,"Authenticated world and lifecycle");
            require(Files.exists(world.resolve("playerdata").resolve(id+".dat"))!=first,"Expected player file lifecycle");
            // Keep the mandatory generated settlement. A small test platform above
            // spawn provides stable contact without replacing any terrain.
            if(first){
                var level=server.overworld();
                var start=level.getSharedSpawnPos();
                for(int x=-2;x<=3;x++)for(int z=-2;z<=2;z++){
                    var floor=new net.minecraft.core.BlockPos(start.getX()+x,279,start.getZ()+z);
                    for(int y=0;y<=3;y++)require(level.isEmptyBlock(floor.above(y)),"Clear test platform required");
                    level.setBlockAndUpdate(floor,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                }
            }
            body=new NativeSansRangedJourneyServer.Player(server,id);
            body.join();
            if(first){
                var start=server.overworld().getSharedSpawnPos();
                body.p.teleportTo(start.getX()+.5,280,start.getZ()+.5);
            }
            report.put("owner",id);
        }
        body.acknowledge();
        var p=body.p;
        if(age<8)return false;
        if(age==8&&first){
            require(!HunterClassRegistry.isAwakened(p)&&JudgmentAwakening.selected(p)&&JudgmentAwakening.available(p)
                    &&PowerPolicyServer.judgmentReceipt(p)==null&&!JudgmentAwakening.awakened(p),"Selection alone cannot awaken");
            var pos=p.blockPosition().offset(2,0,0);
            p.serverLevel().setBlockAndUpdate(pos,net.solocraft.init.SololevelingModBlocks.HUNTER_RANK_EVALUATOR.get().defaultBlockState());
            net.solocraft.procedures.RankEvaluatorOnBlockRightClickedProcedure.execute(p.level(),pos.getX(),pos.getY(),pos.getZ(),p);
        }
        var root=p.getPersistentData().getCompound("PlayerPersisted").getCompound("slr_evaluation");
        var session=root.getCompound("Session");
        if(first&&!root.getBoolean("InitialComplete")){
            require(session.hasUUID("Id"),"Original evaluation session");
            var phase=HunterEvaluationRules.Phase.fromId(session.getInt("Phase"));
            report.put("last_phase",phase.name());
            if(phase==HunterEvaluationRules.Phase.CONTACT&&session.getLong("Deadline")<=0)
                HunterEvaluationManager.handleAction(p,session.getUUID("Id"),HunterEvaluationRules.Action.BEGIN_CONTACT);
            if(phase==HunterEvaluationRules.Phase.DECISION)
                HunterEvaluationManager.handleAction(p,session.getUUID("Id"),HunterEvaluationRules.Action.ACCEPT_RESULT);
            return false;
        }
        require(root.getBoolean("InitialComplete")&&JudgmentAwakening.awakened(p)
                &&!PowerPolicyServer.canRegisterJudgment(p),"Exact owner, receipt and claim without re-enrollment");
        if(awakened==0){
            awakened=age;
            if(first){
                require(body.feedback.contains(JudgmentAwakening.REPORT),"Original Association report");
                HunterEvaluationManager.handleAction(p,session.getUUID("Id"),HunterEvaluationRules.Action.ACKNOWLEDGE);
            }
        }
        var vars=p.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
        report.put("rank",vars.HunterRank);report.put("level",vars.Level);report.put("job",vars.JOB);
        report.put("receipt",PowerPolicyServer.judgmentReceipt(p).toString());
        require(vars.HunterRank==1&&vars.Level==0&&!vars.Player&&vars.JOB>0&&JobChangeQuestManager.advancementPoints(p)==0
                &&!JobChangeQuestManager.isFinished(p)&&PowerProgression.earned(p,"sans")==PowerMastery.BEGINNER
                &&!HunterSkills.hasLearned(p,PowerCatalog.get().abilities().get("sans_authority").name()),
                "No Job Change, System, levels, advanced mastery or Authority granted");
        var learned=STARTERS.stream().filter(id->HunterSkills.hasLearned(p,PowerCatalog.get().abilities().get(id).name())).toList();
        report.put("learned",learned);
        if(age-awakened<45||RangedPlayerSessions.ready(p).isEmpty()||!learned.equals(STARTERS))return false;
        if(!first){
            var prior=com.google.gson.JsonParser.parseString(Files.readString(world.getParent().resolve("first.json"))).getAsJsonObject();
            for(String field:List.of("run","source","receipt","owner")){
                Object value=switch(field){case "run"->RUN;case "source"->System.getProperty("huntersgates.associationSource");default->report.get(field);};
                require(prior.get(field).getAsString().equals(value.toString()),"Original "+field+" retained");
            }
            require(prior.get("status").getAsString().equals("passed")&&prior.get("pid").getAsLong()!=ProcessHandle.current().pid(),
                    "Original successful process exited before restart");
        }
        body.close();server.saveEverything(true,true,true);
        net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
        return true;
    }
}
