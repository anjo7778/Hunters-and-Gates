package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.client.SansControlScreen;
import com.huntersandgates.families.sans.clienttest.mixin.JudgmentHallClientTestAccess;
import com.huntersandgates.families.sans.clienttest.mixin.JudgmentStoreClientTestAccess;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.client.extensions.FamilyClientProbe.Host;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.solocraft.api.HunterMana;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.client.gui.ResponsiveGuiScale;
import net.solocraft.client.gui.system.VesselSelectionScreen;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;
import net.solocraft.util.VesselManager;

/** A disclosed prior-checkpoint fixture follows the original native choice and
 * preparation controls into the real Hall. It never earns a trial certificate
 * or replaces its hostile boss with a spawned visual proxy. */
final class JudgmentBossClientFixture {
    private static final String SOURCE="sans_judgment_trial",CAPTURE=ColossusMenuClientProbe.PREFIX+"hostile_boss";
    private static final String PREFIX=ColossusMenuClientProbe.PREFIX;
    private static final int NATIVE_REOPEN_TICKS=40;
    private static final List<String> NATIVE_FIELDS=List.of("Player","Level","prevLevel","jobtimer","jobadvpoint","Mana","MP");
    private final Map<String,Object> nativeState=new LinkedHashMap<>();
    private boolean hadTrial;private String originalTrial;private CompoundTag progression;private ListTag inventory;
    private float health;private UUID owner,boss;private CameraType camera;private long drawnFrame;
    private ServerPlayer originalOwner;private Custody prepared;
    private int ordinaryStart=-1,ordinaryEnd=-1,ordinaryFrames,choiceCount,scrolls,lastScrollTick=-1;
    private long selectionOpenedTick;
    private boolean observeOrdinary;private long firstOrdinaryFrame,lastOrdinaryFrame;
    private final List<Long> choiceFrames=new ArrayList<>();
    private volatile Map<String,Object> route=Map.of();
    private volatile Map<String,Object> receipt=Map.of();

    void plan(Host host){
        host.action("retain ordinary camera for actual hostile Judgment rig",()->{
            var mc=Minecraft.getInstance();camera=mc.options.getCameraType();mc.options.setCameraType(CameraType.FIRST_PERSON);
            FamilyRenderAudit.reset(SOURCE);
        });
        host.serverAction("prepare actual native selection and disclosed hostile checkpoint",p->{
            require(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&!HunterMana.isFree(p)&&p.level().dimension().equals(Level.OVERWORLD),"Hostile rig requires ordinary survival entry");
            originalOwner=p;owner=p.getUUID();var vars=vars(p);for(String field:NATIVE_FIELDS)nativeState.put(field,read(vars,field));
            var attachment=JudgmentStoreClientTestAccess.state();hadTrial=p.hasData(attachment);originalTrial=hadTrial?p.getData(attachment):"";
            progression=p.getData(PowerProfiles.PROGRESSION).copy();inventory=p.getInventory().save(new ListTag());health=p.getHealth();
            require(vars.JOB==0&&vars.vesselIdentity.isBlank()&&VesselRegistry.of(p).isEmpty(),"Hostile rig fixture must not replace an earned native job");
            vars.Player=true;vars.Level=vars.prevLevel=40;vars.jobtimer=JobChangeQuestManager.STATE_SELECTION;
            vars.jobadvpoint=JobChangeQuestManager.requiredPoints(p);vars.syncPlayerVariables(p);
            for(String id:List.of("bone_barrage","sans_bone_lance","sans_bone_spikes","shortcut","sans_soul_impact"))
                require(NativeHunterAccess.hasLearned(p,PowerCatalog.get().abilities().get(id).name()),"Hostile rig fixture lacks native entry root: "+id);
            p.setData(attachment,new JudgmentTrialProgress(owner,0,JudgmentTrialProgress.Trial.JOB_CHANGE,UUID.randomUUID(),5).encode());
            p.setHealth(p.getMaxHealth());prepared=custody(p);unawarded(p);
            record(Map.of("owner_uuid",owner.toString(),"native_points_before",prepared.points(),"native_job_before",prepared.job(),
                    "native_claims_before",prepared.claims(),"progression_before_sha256",hash(prepared.progression().toString()),
                    "trial_before_sha256",hash(prepared.trial()),"native_reopen_interval_ticks",NATIVE_REOPEN_TICKS));
            JobChangeQuestManager.requestSelectionScreen(p);selectionOpenedTick=p.level().getGameTime();
        });
        host.observeFrames(event->{
            if(!observeOrdinary)return;
            var mc=Minecraft.getInstance();require(mc.screen==null&&mc.player!=null&&owner.equals(mc.player.getUUID())
                    &&mc.level!=null&&mc.level.dimension().equals(Level.OVERWORLD),"Native selection interrupted ordinary preparation play");
            long frame=FamilyRenderAudit.frame();if(ordinaryFrames++==0)firstOrdinaryFrame=frame;lastOrdinaryFrame=frame;
        });
        host.await("actual native Soul Warden selection is ready for pointer input",this::nativeChoiceReady);
        host.captureScreen(PREFIX+"native_selection",ColossusMenuClientProbe.ID,this::nativeChoiceVisible,()->nativeScreenDetails("initial_native_selection"));
        host.serverAwait("first native preparation input respects original menu request cadence",p->p.level().getGameTime()-selectionOpenedTick>=4);
        host.action("choose unearned Soul Warden through actual native screen input",this::chooseSoulWarden);
        host.await("actual native choice opens existing Sans preparation controls",this::ownedControls);
        host.serverAction("native preparation choice preserves actual job points and certificate",p->{
            unawarded(p);require(JudgmentVesselClaim.preparing(p),"Actual native choice did not enter bounded preparation presentation");
            record(Map.of("first_preparation_observed",true,"native_selection_pending",JobChangeQuestManager.isSelectionPending(p),
                    "native_finished",JobChangeQuestManager.isFinished(p),"certificate_earned",false));
        });
        host.action("navigate actual preparation progression controls",()->clickControl("Progression"));
        host.await("actual preparation progression page is visible",this::progressionPage);
        host.captureScreen(PREFIX+"trial_preparation",ColossusMenuClientProbe.ID,this::progressionPage,this::preparationScreenDetails);
        host.action("close actual preparation controls for ordinary play",()->clickControl("Close"));
        host.await("preparation controls close to the original native world",()->Minecraft.getInstance().screen==null);
        host.action("observe every ordinary preparation frame",()->observeOrdinary=true);
        host.serverAction("retain original native preparation player clock",p->{unawarded(p);ordinaryStart=p.tickCount;});
        host.serverAwait("ordinary preparation survives a complete native selection reopen interval",p->{
            unawarded(p);require(JudgmentVesselClaim.preparing(p),"Native preparation presentation expired while still eligible");
            if(p.tickCount-ordinaryStart<=NATIVE_REOPEN_TICKS)return false;
            ordinaryEnd=p.tickCount;return true;
        });
        host.await("ordinary preparation retains rendered screen-free frames",()->ordinaryFrames>=3&&Minecraft.getInstance().screen==null);
        host.action("retain actual preparation interval and reopen owner controls",()->{
            observeOrdinary=false;
            record(Map.of("ordinary_player_tick_start",ordinaryStart,"ordinary_player_tick_end",ordinaryEnd,
                    "ordinary_world_frames",ordinaryFrames,"ordinary_first_audit_frame",firstOrdinaryFrame,"ordinary_last_audit_frame",lastOrdinaryFrame,
                    "ordinary_screen_free",true));
            Minecraft.getInstance().player.connection.sendCommand("huntersans menu");
        });
        host.await("preparation owner controls reopen through their ordinary command",this::ownedControls);
        host.action("navigate existing preparation return controls",()->clickControl("Progression"));
        host.await("preparation return control belongs to the original page",this::progressionPage);
        host.action("return through actual Vessel selection control",()->{
            clickControl("Vessel selection");record(Map.of("return_control_input",true));scrolls=0;lastScrollTick=-1;
        });
        host.await("actual native selection returns after preparation",this::nativeChoiceReady);
        host.serverAction("native selection return releases only the presentation deferral",p->{
            unawarded(p);require(!JudgmentVesselClaim.preparing(p),"Explicit native selection return retained preparation deferral");
            record(Map.of("native_selection_returned",true));selectionOpenedTick=p.level().getGameTime();
        });
        host.captureScreen(PREFIX+"native_selection_return",ColossusMenuClientProbe.ID,this::nativeChoiceVisible,()->nativeScreenDetails("returned_native_selection"));
        host.serverAwait("second native preparation input respects original menu request cadence",p->p.level().getGameTime()-selectionOpenedTick>=4);
        host.action("choose preparation again through actual native Soul Warden input",this::chooseSoulWarden);
        host.await("second native choice restores genuine preparation controls",this::ownedControls);
        host.serverAction("second native preparation choice preserves the original pending owner",p->{
            unawarded(p);require(JudgmentVesselClaim.preparing(p),"Second native choice did not restore ordinary preparation");
            record(Map.of("second_preparation_observed",true,"same_server_player",p==originalOwner,
                    "native_points_after",vars(p).jobadvpoint,"native_job_after",vars(p).JOB,
                    "native_claims_after",custody(p).claims(),"progression_after_sha256",hash(p.getData(PowerProfiles.PROGRESSION).toString()),
                    "trial_after_sha256",hash(p.getData(JudgmentStoreClientTestAccess.state()))));
        });
        host.action("navigate the original Job trial control",()->clickControl("Progression"));
        host.await("original Job trial control is available",this::progressionPage);
        host.action("enter the actual Hall through Job trial pointer input",()->{
            require(choiceCount==2,"Actual native preparation choices were omitted or duplicated");clickControl("Job trial");
            record(Map.of("native_choice_count",choiceCount,"native_choice_audit_frames",List.copyOf(choiceFrames),
                    "choice_input","native VesselSelectionScreen mouse input","hall_entry_input","SansControlScreen Job trial mouse input",
                    "hall_control_input",true));
        });
        host.serverAwait("enter actual hostile Judgment session from disclosed checkpoint fixture",p->{
            require(p==originalOwner,"Hall entry replaced the original native player");
            if(p.level().dimension().equals(Level.OVERWORLD))return false;
            require(p.level().dimension().equals(JudgmentHall.DIMENSION)&&JudgmentHall.ownsLiveSession(p),"Actual Job trial input did not admit its real owner");
            unawarded(p);
            var live=p.serverLevel().getEntitiesOfClass(JudgmentColossus.class,p.getBoundingBox().inflate(64),JudgmentHallClientTestAccess::liveBoss);
            require(live.size()==1,"Actual Hall did not own exactly one hostile boss");boss=live.get(0).getUUID();
            require(ColossusMenuClientFixture.noSummons(p),"Hostile encounter admitted a retired player source");
            var row=new LinkedHashMap<String,Object>();row.put("owner_uuid",owner.toString());row.put("boss_uuid",boss.toString());
            row.put("source",SOURCE);row.put("native_session_live",true);row.put("setup","explicit prior JOB_CHANGE checkpoint 5 for shared hostile rig coverage; not earned trial completion");
            row.put("certificate_earned",false);receipt=Map.copyOf(row);
            host.check(true,"A real owned Judgment Hall session supplies the hostile Colossus and shared production rig");
            return true;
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
            originalOwner=null;
            host.check(true,"Hostile rig capture earns no certificate and restores original native state and trial save");
        });
        host.await("real return transfer completes after hostile rig capture",()->Minecraft.getInstance().level!=null&&Minecraft.getInstance().level.dimension().equals(Level.OVERWORLD)&&Minecraft.getInstance().screen==null);
        host.action("restore camera after real hostile boss capture",()->Minecraft.getInstance().options.setCameraType(camera));
    }
    private JudgmentColossus clientBoss(){
        var mc=Minecraft.getInstance();if(mc.level==null||!mc.level.dimension().equals(JudgmentHall.DIMENSION)||boss==null)return null;
        for(var entity:mc.level.entitiesForRendering())if(entity instanceof JudgmentColossus value&&boss.equals(value.getUUID())&&value.isAlive())return value;return null;
    }
    Map<String,Object> evidence(){var row=new LinkedHashMap<>(receipt);row.put("preparation_path",route);return Map.copyOf(row);}
    private boolean ownedControls(){
        return Minecraft.getInstance().screen instanceof SansControlScreen screen&&screen.observedState().owner().equals(owner)
                &&screen.observedState().world().equals(Level.OVERWORLD.location());
    }
    private boolean progressionPage(){return ownedControls()&&((SansControlScreen)Minecraft.getInstance().screen).page()==SansControlScreen.Page.PROGRESSION;}
    private static VesselSelectionScreen nativeScreen(){return Minecraft.getInstance().screen instanceof VesselSelectionScreen screen?screen:null;}
    private Button nativeChoice(){
        var screen=Objects.requireNonNull(nativeScreen());
        return screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button->button.getClass().getName().equals("net.solocraft.client.gui.system.VesselSelectionScreen$VesselButton"))
                .filter(button->JudgmentVesselClaim.isSoulWarden(((VesselManager.VesselDefinition)privateField(button,"definition")).identity()))
                .findFirst().orElseThrow(()->new IllegalStateException("Original native screen has no contributed Soul Warden choice"));
    }
    private boolean nativeChoiceVisible(){
        var screen=nativeScreen();if(screen==null||!Boolean.TRUE.equals(invoke(screen,"isFullyOpen",new Class<?>[0])))return false;
        var button=nativeChoice();return button.visible&&button.active&&(int)privateField(screen,"selectingIndex")==-1
                &&Boolean.TRUE.equals(invoke(screen,"isAvailable",new Class<?>[]{int.class},privateField(button,"index")));
    }
    private boolean nativeChoiceReady(){
        if(nativeScreen()==null)return false;if(nativeChoiceVisible())return true;
        var screen=nativeScreen();if(!Boolean.TRUE.equals(invoke(screen,"isFullyOpen",new Class<?>[0])))return false;
        var button=nativeChoice();if(button.visible)return false;
        var mc=Minecraft.getInstance();if(mc.player==null||mc.player.tickCount==lastScrollTick)return false;
        lastScrollTick=mc.player.tickCount;require(++scrolls<=screen.children().size(),"Native Soul Warden choice did not become visible through its ordinary scroll input");
        var transform=transform(screen);double x=transform.screenX(button.getX()+button.getWidth()/2.0),y=transform.screenY((int)privateField(screen,"panelY")+85);
        require(screen.mouseScrolled(x,y,0,-1),"Native Vessel screen rejected ordinary choice-list scrolling");return false;
    }
    private void chooseSoulWarden(){
        require(nativeChoiceVisible(),"Original native Soul Warden button is not ready");
        var screen=nativeScreen();var button=nativeChoice();var definition=(VesselManager.VesselDefinition)privateField(button,"definition");
        require(definition.type().equalsIgnoreCase(net.solocraft.api.vessel.Vessel.Kind.MONARCH.legacyType()),"Native Soul Warden has a substituted choice kind");
        var t=transform(screen);double x=t.screenX(button.getX()+button.getWidth()/2.0),y=t.screenY(button.getY()+button.getHeight()/2.0);
        require(screen.mouseClicked(x,y,0),"Original native choice rejected its actual pointer input");screen.mouseReleased(x,y,0);
        require(Objects.equals(privateField(screen,"selectingIndex"),privateField(button,"index")),"Native Soul Warden input did not submit its original selection handler");
        choiceCount++;choiceFrames.add(FamilyRenderAudit.frame());
    }
    private static ResponsiveGuiScale.Transform transform(Screen screen){
        // Observe the pinned native screen's own panel dimensions and use its
        // public input transform. No widget, selection or animation field is set.
        return ResponsiveGuiScale.fit(screen.width,screen.height,(int)privateField(screen,"panelW")+6,(int)privateField(screen,"panelH")+6);
    }
    private void clickControl(String label){
        require(ownedControls(),"Preparation control does not belong to the original owner");var screen=Minecraft.getInstance().screen;
        var button=screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(value->value.visible&&value.active&&value.getMessage().getString().equals(label)).findFirst().orElseThrow();
        double x=button.getX()+button.getWidth()/2.0,y=button.getY()+button.getHeight()/2.0;
        require(screen.mouseClicked(x,y,0),"Original preparation control rejected pointer input: "+label);screen.mouseReleased(x,y,0);
    }
    private Map<String,Object> nativeScreenDetails(String role){
        require(nativeChoiceVisible(),"Actual native selection changed before capture");var button=nativeChoice();
        var definition=(VesselManager.VesselDefinition)privateField(button,"definition");
        return Map.of("role",role,"native_owner",owner.toString(),"choice_identity",definition.identity(),"choice_type",definition.type(),
                "choice_visible",button.visible,"choice_active",button.active,"native_choice_count",choiceCount,"certificate_earned",false);
    }
    private Map<String,Object> preparationScreenDetails(){
        require(progressionPage(),"Actual preparation page changed before capture");var screen=(SansControlScreen)Minecraft.getInstance().screen;
        return Map.of("role","native_selection_preparation","native_owner",screen.observedState().owner().toString(),"production_page",screen.page().name(),
                "widget_labels",screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast).filter(w->w.visible).map(w->w.getMessage().getString()).toList(),
                "native_choice_count",choiceCount,"certificate_earned",false);
    }
    private record Custody(double points,double job,double timer,double level,String vessel,int claims,boolean finished,
            String abilities,CompoundTag progression,String trial){}
    private static Custody custody(ServerPlayer p){
        var vars=vars(p);return new Custody(vars.jobadvpoint,vars.JOB,vars.jobtimer,vars.Level,vars.vesselIdentity,
                VesselClaimSavedData.get(p.serverLevel()).count("vessel:"+JudgmentNativeAccess.SOUL_WARDEN),JobChangeQuestManager.isFinished(p),
                vars.abilities,p.getData(PowerProfiles.PROGRESSION).copy(),p.getData(JudgmentStoreClientTestAccess.state()));
    }
    private void unawarded(ServerPlayer p){
        require(p==originalOwner&&owner.equals(p.getUUID())&&prepared.equals(custody(p))&&VesselRegistry.of(p).isEmpty()
                &&JobChangeQuestManager.isSelectionPending(p)&&!JobChangeQuestManager.isFinished(p)
                &&!JudgmentTrialStore.read(p).orElseThrow().certified(JudgmentTrialProgress.Trial.JOB_CHANGE),
                "Native preparation changed the original pending job, points, claims, learned roots, progression or trial checkpoint");
    }
    private void record(Map<String,Object> values){var next=new LinkedHashMap<>(route);next.putAll(values);route=Map.copyOf(next);}
    private static Object privateField(Object value,String name){
        for(Class<?> type=value.getClass();type!=null;type=type.getSuperclass())try{var field=type.getDeclaredField(name);field.setAccessible(true);return field.get(value);}
        catch(NoSuchFieldException missing){}catch(ReflectiveOperationException failure){throw new IllegalStateException("Cannot observe native UI field "+name,failure);}
        throw new IllegalStateException("Missing original native UI field "+name);
    }
    private static Object invoke(Object value,String name,Class<?>[] types,Object...arguments){
        for(Class<?> type=value.getClass();type!=null;type=type.getSuperclass())try{var method=type.getDeclaredMethod(name,types);method.setAccessible(true);return method.invoke(value,arguments);}
        catch(NoSuchMethodException missing){}catch(ReflectiveOperationException failure){throw new IllegalStateException("Cannot observe native UI method "+name,failure);}
        throw new IllegalStateException("Missing original native UI observer "+name);
    }
    private static String hash(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}}
    private static SololevelingModVariables.PlayerVariables vars(ServerPlayer p){return p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();}
    private static Object read(Object value,String name){try{return value.getClass().getField(name).get(value);}catch(ReflectiveOperationException e){throw new IllegalStateException("Cannot observe native fixture field "+name,e);}}
    private static void write(Object value,String name,Object original){try{value.getClass().getField(name).set(value,original);}catch(ReflectiveOperationException e){throw new IllegalStateException("Cannot restore native fixture field "+name,e);}}
    private static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
}
