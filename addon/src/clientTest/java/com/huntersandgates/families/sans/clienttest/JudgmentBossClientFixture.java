package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.clienttest.mixin.JudgmentHallClientTestAccess;
import com.huntersandgates.families.sans.clienttest.mixin.JudgmentStoreClientTestAccess;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.client.extensions.FamilyClientProbe.Host;
import java.util.*;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.solocraft.api.HunterMana;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.JobChangeQuestManager;

/** A disclosed prior-checkpoint fixture enters the real Hall. It never earns a
 * trial certificate or replaces its hostile boss with a spawned visual proxy. */
final class JudgmentBossClientFixture {
    private static final String SOURCE="sans_judgment_trial",CAPTURE=ColossusMenuClientProbe.PREFIX+"hostile_boss";
    private static final List<String> NATIVE_FIELDS=List.of("Player","Level","prevLevel","jobtimer","jobadvpoint","Mana","MP");
    private final Map<String,Object> nativeState=new LinkedHashMap<>();
    private boolean hadTrial;private String originalTrial;private CompoundTag progression;private ListTag inventory;
    private float health;private UUID owner,boss;private CameraType camera;private long drawnFrame;
    private volatile Map<String,Object> receipt=Map.of();

    void plan(Host host){
        host.action("retain ordinary camera for actual hostile Judgment rig",()->{
            var mc=Minecraft.getInstance();camera=mc.options.getCameraType();mc.options.setCameraType(CameraType.FIRST_PERSON);
            FamilyRenderAudit.reset(SOURCE);
        });
        host.serverAction("enter actual hostile Judgment session from disclosed checkpoint fixture",p->{
            require(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&!HunterMana.isFree(p)&&p.level().dimension().equals(Level.OVERWORLD),"Hostile rig requires ordinary survival entry");
            owner=p.getUUID();var vars=vars(p);for(String field:NATIVE_FIELDS)nativeState.put(field,read(vars,field));
            var attachment=JudgmentStoreClientTestAccess.state();hadTrial=p.hasData(attachment);originalTrial=hadTrial?p.getData(attachment):"";
            progression=p.getData(PowerProfiles.PROGRESSION).copy();inventory=p.getInventory().save(new ListTag());health=p.getHealth();
            require(vars.JOB==0&&vars.vesselIdentity.isBlank()&&net.solocraft.api.vessel.VesselRegistry.of(p).isEmpty(),"Hostile rig fixture must not replace an earned native job");
            vars.Player=true;vars.Level=vars.prevLevel=40;vars.jobtimer=JobChangeQuestManager.STATE_SELECTION;
            vars.jobadvpoint=JobChangeQuestManager.requiredPoints(p);vars.syncPlayerVariables(p);
            for(String id:List.of("bone_barrage","sans_bone_lance","sans_bone_spikes","shortcut","sans_soul_impact"))
                require(NativeHunterAccess.hasLearned(p,PowerCatalog.get().abilities().get(id).name()),"Hostile rig fixture lacks native entry root: "+id);
            p.setData(attachment,new JudgmentTrialProgress(owner,0,JudgmentTrialProgress.Trial.JOB_CHANGE,UUID.randomUUID(),5).encode());
            p.setHealth(p.getMaxHealth());String admitted=JudgmentHallClientTestAccess.enter(p,JudgmentTrialProgress.Trial.JOB_CHANGE);
            require(p.level().dimension().equals(JudgmentHall.DIMENSION),"Actual hostile Hall admission failed: "+admitted);
            var live=p.serverLevel().getEntitiesOfClass(JudgmentColossus.class,p.getBoundingBox().inflate(64),JudgmentHallClientTestAccess::liveBoss);
            require(live.size()==1,"Actual Hall did not own exactly one hostile boss");boss=live.get(0).getUUID();
            require(ColossusMenuClientFixture.noSummons(p),"Hostile encounter admitted a retired player source");
            var row=new LinkedHashMap<String,Object>();row.put("owner_uuid",owner.toString());row.put("boss_uuid",boss.toString());
            row.put("source",SOURCE);row.put("native_session_live",true);row.put("setup","explicit prior JOB_CHANGE checkpoint 5 for shared hostile rig coverage; not earned trial completion");
            row.put("certificate_earned",false);receipt=Map.copyOf(row);
            host.check(true,"A real owned Judgment Hall session supplies the hostile Colossus and shared production rig");
        });
        host.await("actual hostile boss and dimension synchronize to the client",()->clientBoss()!=null&&Minecraft.getInstance().screen==null);
        host.armFrameCapture(CAPTURE,ColossusMenuClientProbe.ID,()->clientBoss()!=null&&FamilyRenderAudit.inFrame(SOURCE,"sans","colossus_body"),()->{
            var entity=Objects.requireNonNull(clientBoss());drawnFrame=FamilyRenderAudit.frame();
            return Map.of("role","hostile_judgment_boss","owner_uuid",owner.toString(),"boss_uuid",boss.toString(),"native_session_live",true,
                    "render_source",entity.renderSource(),"renderer_component","sans:colossus_body","audit_frame",drawnFrame,
                    "dimension",JudgmentHall.DIMENSION.location().toString(),"seeded_checkpoint",5,"certificate_earned",false);
        });
        host.awaitCapture(CAPTURE);
        host.serverAction("leave actual hostile encounter without earning a certificate and restore setup",p->{
            var entity=p.serverLevel().getEntity(boss);require(entity instanceof JudgmentColossus value&&JudgmentHallClientTestAccess.liveBoss(value)&&value.isAlive(),"The actual hostile boss did not survive its rig capture");
            require(!JudgmentTrialStore.read(p).orElseThrow().certified(JudgmentTrialProgress.Trial.JOB_CHANGE),"Rig capture unexpectedly certified a trial");
            String left=JudgmentHallClientTestAccess.leave(p,true);require(p.level().dimension().equals(Level.OVERWORLD),"Actual hostile trial did not return its owner: "+left);
            var attachment=JudgmentStoreClientTestAccess.state();if(hadTrial)p.setData(attachment,originalTrial);else p.removeData(attachment);
            p.setData(PowerProfiles.PROGRESSION,progression.copy());p.getInventory().load(inventory.copy());p.setHealth(health);
            var vars=vars(p);nativeState.forEach((field,value)->write(vars,field,value));vars.syncPlayerVariables(p);p.containerMenu.broadcastChanges();
            require(p.hasData(attachment)==hadTrial&&(!hadTrial||originalTrial.equals(p.getData(attachment)))
                    &&progression.equals(p.getData(PowerProfiles.PROGRESSION))&&inventory.equals(p.getInventory().save(new ListTag()))
                    &&nativeState.entrySet().stream().allMatch(entry->Objects.equals(read(vars,entry.getKey()),entry.getValue())),"Hostile rig fixture did not restore original trial/native owners");
            var row=new LinkedHashMap<>(receipt);row.put("audit_frame",drawnFrame);row.put("boss_survived",true);row.put("trial_abandoned",true);row.put("fixture_restored",true);receipt=Map.copyOf(row);
            host.check(true,"Hostile rig capture earns no certificate and restores original native state and trial save");
        });
        host.await("real return transfer completes after hostile rig capture",()->Minecraft.getInstance().level!=null&&Minecraft.getInstance().level.dimension().equals(Level.OVERWORLD)&&Minecraft.getInstance().screen==null);
        host.action("restore camera after real hostile boss capture",()->Minecraft.getInstance().options.setCameraType(camera));
    }
    private JudgmentColossus clientBoss(){
        var mc=Minecraft.getInstance();if(mc.level==null||!mc.level.dimension().equals(JudgmentHall.DIMENSION)||boss==null)return null;
        for(var entity:mc.level.entitiesForRendering())if(entity instanceof JudgmentColossus value&&boss.equals(value.getUUID())&&value.isAlive())return value;return null;
    }
    Map<String,Object> evidence(){return receipt;}
    private static SololevelingModVariables.PlayerVariables vars(ServerPlayer p){return p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();}
    private static Object read(Object value,String name){try{return value.getClass().getField(name).get(value);}catch(ReflectiveOperationException e){throw new IllegalStateException("Cannot observe native fixture field "+name,e);}}
    private static void write(Object value,String name,Object original){try{value.getClass().getField(name).set(value,original);}catch(ReflectiveOperationException e){throw new IllegalStateException("Cannot restore native fixture field "+name,e);}}
    private static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
}
