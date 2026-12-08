package com.p1nero.wukong.clienttest;

import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.p1nero.wukong.client.keymapping.MyKeyMapping;
import com.p1nero.wukong.client.keymapping.WukongKeyMappings;
import com.p1nero.wukong.epicfight.WukongSkillSlots;
import com.p1nero.wukong.epicfight.skill.WukongSkills;
import com.p1nero.wukong.epicfight.skill.WukongSkillDataKeys;
import com.p1nero.wukong.epicfight.skill.custom.wukong.StaffPassive;
import com.p1nero.wukong.epicfight.skill.custom.wukong.UpdateWeaponInnatePacket;
import com.p1nero.wukong.item.StaffItemState;
import com.p1nero.wukong.item.WukongItems;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.*;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import yesman.epicfight.client.events.engine.ControlEngine;
import yesman.epicfight.client.input.EpicFightKeyMappings;
import yesman.epicfight.registry.entries.EpicFightSkillDataKeys;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** A real disposable integrated world; original skills execute through native client requests. */
@Mod(value="wukong_client_test",dist=Dist.CLIENT)
public final class WukongClientSmoke {
    private static WukongClientSmoke self;
    private final Minecraft mc=Minecraft.getInstance();
    private final Path output=mc.gameDirectory.toPath().resolve("client-evidence");
    private final List<Step> steps=new ArrayList<>();
    private final Map<String,Object> captures=new LinkedHashMap<>(),stanceProof=new LinkedHashMap<>(),attackProof=new LinkedHashMap<>();
    private volatile Map<String,Object> dodgeProof=Map.of(),heavyProof=Map.of();
    private volatile Map<String,Object> nativeDiagnostic=Map.of();
    private volatile Map<String,Object> focusComparison=Map.of();
    private record ServerComboObservation(long sampledNanos,int serverTick,int playerTick,int idleTicks,
            int comboCounter,String animation,boolean canBasicAttack,boolean onGround,Vec3 position,double verticalMotion){}
    private volatile ServerComboObservation serverComboObservation;
    private final List<Map<String,Object>> comboRequests=new ArrayList<>();
    private final java.util.concurrent.atomic.AtomicReference<String> comboObservationFailure=new java.util.concurrent.atomic.AtomicReference<>("");
    private final Set<String> checks=new java.util.concurrent.ConcurrentSkipListSet<>();
    private record Step(String name,BooleanSupplier ready,boolean continueWhenReady){}
    private int index,ticks,started,frame;private boolean done;
    private UUID owner;private Husk target;private float initialTargetHealth;
    private volatile String wantedAnimation="",serverAnimation="";
    private String clientAnimation="",captureName,texture="";
    private long drawFrame=-1;private Map<String,Object> draw=Map.of();
    private List<String> neutral=List.of();
    private volatile double maximumEarnedFocus;private volatile float minimumTargetHealth=10000;
    private double focusBefore,focusAfter,heavyFocusBefore;private float staminaBefore;private Vec3 dodgeStart;
    private int focusBeforeServerTick;
    private boolean heavyWasFull,holdHeavy;
    private CompletableFuture<Boolean> serverPending;

    public WukongClientSmoke(){
        if(!Boolean.getBoolean("wukong.clientSmoke"))throw new IllegalStateException("Select isolated Wukong client smoke");
        self=this;NeoForge.EVENT_BUS.addListener(this::tick);NeoForge.EVENT_BUS.addListener(this::serverTick);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre e)->{
            if(holdHeavy)EpicFightKeyMappings.WEAPON_INNATE_SKILL.setDown(true);
        });
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e)->{frame++;drawFrame=-1;draw=Map.of();texture="";});
        NeoForge.EVENT_BUS.addListener(this::frame);
        NeoForge.EVENT_BUS.addListener((ViewportEvent.ComputeCameraAngles e)->{
            if(mc.player!=null&&mc.level!=null&&mc.screen==null){e.setYaw(mc.player.getYRot()-35);e.setPitch(13);e.setRoll(0);}
        });
        plan();report("running",null);
    }
    private void plan(){
        await("title ready",()->mc.screen instanceof TitleScreen&&mc.getOverlay()==null);
        action("open disposable native world creation",()->{mc.options.pauseOnLostFocus=false;mc.options.framerateLimit().set(30);
            mc.options.renderDistance().set(3);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);CreateWorldScreen.openFresh(mc,new TitleScreen());});
        await("native creation ready",()->mc.screen instanceof CreateWorldScreen);
        action("configure original flat survival world",()->{
            var ui=((CreateWorldScreen)mc.screen).getUiState();ui.setName("wukong-native-staff-acceptance");
            ui.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);ui.setDifficulty(Difficulty.NORMAL);ui.setAllowCommands(true);
            ui.setSeed("4781901");ui.setGenerateStructures(false);ui.setBonusChest(false);
            ui.setWorldType(ui.getNormalPresetList().stream().filter(t->t.preset()!=null&&t.preset().is(WorldPresets.FLAT)).findFirst().orElseThrow());
            ui.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,null);ui.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,null);
            click(Component.translatable("selectWorld.create").getString());
        });
        await("real integrated player joined",()->mc.player!=null&&mc.level!=null&&mc.screen==null&&mc.getSingleplayerServer()!=null);
        action("remember actual client actor",()->owner=mc.player.getUUID());
        server("prepare survival native staff and stationary damage target",p->{
            // Preserve the complete original root motion: a pillar chain can leave
            // the old 33-block floor before its final native input. No mid-combo
            // relocation, motion override, combo reset or permission bypass.
            for(int x=-48;x<=48;x++)for(int z=-48;z<=48;z++)p.serverLevel().setBlockAndUpdate(new BlockPos(x,80,z),Blocks.STONE.defaultBlockState());
            p.teleportTo(.5,81,.5);p.setYRot(0);p.setXRot(0);p.setYHeadRot(0);p.getFoodData().setFoodLevel(20);
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);patch.getSkill(SkillSlots.DODGE).setSkill(EpicFightSkills.ROLL.get());
            patch.toEpicFightMode(true);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(WukongItems.JIN_GU_BANG.get()));p.containerMenu.broadcastChanges();
            target=new Husk(net.minecraft.world.entity.EntityType.HUSK,p.serverLevel());target.setNoAi(true);target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000);target.setHealth(10000);initialTargetHealth=target.getHealth();
            target.setPos(.5,81,3);p.serverLevel().addFreshEntity(target);return true;
        });
        await("native item, stance, passive and dodge synchronize",()->mc.player!=null&&mc.player.getMainHandItem().is(WukongItems.JIN_GU_BANG.get())
                &&StaffPassive.activeStaff(EpicFightCapabilities.getLocalPlayerPatch(mc.player))
                &&EpicFightCapabilities.getLocalPlayerPatch(mc.player).getSkill(SkillSlots.DODGE).getSkill()==WukongSkills.WUKONG_DODGE);
        action("frame original held staff",()->arm("staff_idle",""));awaitCapture("staff_idle");
        for(int style=0;style<4;style++)planStance(style);
        server("observe native Focus earned by actual damage",p->{
            check(minimumTargetHealth<initialTargetHealth,"Native original staff attacks damage the real target");
            check(maximumEarnedFocus>0,"Native original attack outcomes earn Focus");return true;
        });
        serverReady("original heavy action ready",p->{var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            var data=patch.getSkill(SkillSlots.WEAPON_INNATE).getDataManager();
            // A heavy press inside an original combo's derive window selects
            // a different native action. Observe expiry; never clear its keys.
            return p.onGround()&&!patch.getEntityState().inaction()
                    &&data.getDataValue(WukongSkillDataKeys.CAN_FIRST_TIMER)<=0
                    &&data.getDataValue(WukongSkillDataKeys.CAN_SECOND_TIMER)<=0;
        });
        await("client original heavy action ready",()->mc.player.onGround()&&!EpicFightCapabilities.getLocalPlayerPatch(mc.player).getEntityState().inaction());
        server("record actual Focus before native heavy request",p->{heavyFocusBefore=focus(p);return true;});
        action("hold original heavy key",()->{holdHeavy=true;EpicFightKeyMappings.WEAPON_INNATE_SKILL.setDown(true);});
        serverReady("server receives original heavy key hold",p->{
            var data=EpicFightCapabilities.getServerPlayerPatch(p).getSkill(SkillSlots.WEAPON_INNATE).getDataManager();
            return data.hasData(WukongSkillDataKeys.KEY_PRESSING)&&data.getDataValue(WukongSkillDataKeys.KEY_PRESSING);
        });
        action("request original native charged attack",()->{
            var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
            heavyWasFull=innate.getStack()>=4;serverAnimation="";clientAnimation="";
            arm("staff_heavy_scaled","wukong:biped/greatsage/xuli4");
            check(innate.sendCastRequest(patch,ControlEngine.getInstance()).isExecutable(),"Native client admits original heavy request");
        });
        serverReady("original native charge reaches four Focus",p->{
            var innate=EpicFightCapabilities.getServerPlayerPatch(p).getSkill(SkillSlots.WEAPON_INNATE);
            if(heavyWasFull)return serverAnimation.equals(wantedAnimation);
            if(innate.getStack()<4)return false;heavyFocusBefore=focus(p);return true;
        });
        action("release original heavy key",()->{holdHeavy=false;EpicFightKeyMappings.WEAPON_INNATE_SKILL.setDown(false);});
        awaitCapture("staff_heavy_scaled");
        serverReady("original heavy action finishes",p->!EpicFightCapabilities.getServerPlayerPatch(p).getEntityState().inaction());
        server("verify original heavy Focus consumption",p->{
            check(serverAnimation.equals("wukong:biped/greatsage/xuli4"),"Original native charged animation executes on server");
            check(focus(p)<heavyFocusBefore,"Original native charged attack spends earned Focus");
            heavyProof=Map.of("focus_before",heavyFocusBefore,"focus_after",focus(p),"server_animation",serverAnimation,
                    "request","native client skill request and actual heavy KeyMapping hold/release");return true;
        });
        action("frame original staff after heavy animation",()->arm("staff_after_heavy",""));awaitCapture("staff_after_heavy");
        serverReady("dodge native state ready",p->!EpicFightCapabilities.getServerPlayerPatch(p).getEntityState().inaction());
        server("record native dodge stamina",p->{var patch=EpicFightCapabilities.getServerPlayerPatch(p);staminaBefore=patch.getStamina();dodgeStart=p.position();return true;});
        action("request original native Wukong dodge",()->{
            wantedAnimation="dodge";serverAnimation="";clientAnimation="";arm("staff_dodge","dodge");
            var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
            check(patch.getSkill(SkillSlots.DODGE).sendCastRequest(patch,ControlEngine.getInstance()).isExecutable(),"Native client admits original dodge request");
        });
        awaitCapture("staff_dodge");
        server("verify native dodge movement and stamina",p->{var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            if(!serverAnimation.contains("dodge"))return false;
            check(patch.getStamina()<staminaBefore,"Original dodge consumes native stamina");
            check(p.position().distanceToSqr(dodgeStart)>.01,"Original dodge produces native movement");
            dodgeProof=Map.of("stamina_before",staminaBefore,"stamina_after",patch.getStamina(),"distance_squared",p.position().distanceToSqr(dodgeStart),
                    "server_animation",serverAnimation,"request","native client dodge skill request");return true;
        });
        serverReady("native action safely finishes",p->!EpicFightCapabilities.getServerPlayerPatch(p).getEntityState().inaction());
        server("leave staff through ordinary equipment",p->{p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));p.containerMenu.broadcastChanges();return true;});
        serverReady("native original dodge restored",p->EpicFightCapabilities.getServerPlayerPatch(p).getSkill(SkillSlots.DODGE).getSkill()==EpicFightSkills.ROLL.get());
        action("verify captured original stance coverage",()->{
            check(stanceProof.size()==4,"Four actual original stances are captured");
            check(captures.size()==29,"Native held models, original combo chains, charged scale and dodge have actual framebuffer evidence");
            report("passed",null);done=true;mc.stop();
        });
    }
    private void planStance(int style){
        String name=new String[]{"smash","thrust","pillar","greatsage"}[style];
        MyKeyMapping key=new MyKeyMapping[]{WukongKeyMappings.SMASH_STYLE,WukongKeyMappings.THRUST_STYLE,WukongKeyMappings.PILLAR_STYLE,WukongKeyMappings.GREATSAGE_STYLE}[style];
        serverReady("native stance change safe "+name,p->!EpicFightCapabilities.getServerPlayerPatch(p).getEntityState().inaction()&&nativeFocusSettled(p));
        server("record native Focus before "+name,p->{focusBefore=focus(p);focusBeforeServerTick=p.getServer().getTickCount();
            focusComparison=Map.of("stance",name,"focus_before",focusBefore,"server_tick_before",focusBeforeServerTick);
            p.teleportTo(.5,81,.5);p.setYRot(0);p.setXRot(0);p.setYHeadRot(0);return true;});
        action("press real stance mapping "+name,()->key.setDown(true));
        action("release real stance mapping "+name,()->key.setDown(false));
        serverReady("server accepts native stance "+name,p->EpicFightCapabilities.getServerPlayerPatch(p).getSkill(SkillSlots.WEAPON_INNATE).getSkill().getRegistryName().getPath().equals(name+"_heavy_attack"));
        await("client receives native stance "+name,()->EpicFightCapabilities.getLocalPlayerPatch(mc.player).getSkill(SkillSlots.WEAPON_INNATE).getSkill().getRegistryName().getPath().equals(name+"_heavy_attack"));
        server("native Focus preserved by stance "+name,p->{focusAfter=focus(p);
            focusComparison=Map.of("stance",name,"focus_before",focusBefore,"focus_after",focusAfter,
                    "server_tick_before",focusBeforeServerTick,"server_tick_after",p.getServer().getTickCount());
            check(Math.abs(focusAfter-focusBefore)<.01,"Native Focus retained across "+name+" stance input");return true;});
        action("read original native combo mapping "+name,()->{
            var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);var cap=EpicFightCapabilities.getItemStackCapability(mc.player.getMainHandItem());
            var motions=cap.getAutoAttackMotion(patch);neutral=motions.subList(0,motions.size()-2).stream().map(a->a.registryName().toString()).toList();
            check(neutral.size()==(style==2?6:5),"Exact original neutral chain length "+name);
            stanceProof.put(name,Map.of("native_combo",neutral,"native_innate",patch.getSkill(SkillSlots.WEAPON_INNATE).getSkill().getRegistryName().toString(),
                    "focus_before",focusBefore,"focus_after",focusAfter,"input","actual native stance KeyMapping press/release"));
            arm("stance_"+name,"");
        });awaitCapture("stance_"+name);
        for(int combo=0;combo<(style==2?6:5);combo++){
            int attack=combo;String capture="combo_"+name+"_"+(combo+1);
            serverReady("server permits original next attack "+capture,p->{var patch=EpicFightCapabilities.getServerPlayerPatch(p);return p.onGround()&&patch.getEntityState().canBasicAttack();},true);
            await("client permits original next attack "+capture,()->mc.player.onGround()&&EpicFightCapabilities.getLocalPlayerPatch(mc.player).getEntityState().canBasicAttack(),true);
            await("native client combo request "+capture,()->{
                // The asynchronous readiness result can outlive a genuine landing.
                // Reobserve both actual sides at the one-shot input boundary; waiting
                // here retains this step's original deadline and never retries a cast.
                if(!originalComboInputReady())return false;
                wantedAnimation=neutral.get(attack);serverAnimation="";clientAnimation="";arm(capture,wantedAnimation);
                var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
                var before=observeClientCombo();boolean returned=false,executable=false;
                try{
                    executable=patch.getSkill(SkillSlots.COMBO_ATTACKS).sendCastRequest(patch,ControlEngine.getInstance()).isExecutable();returned=true;
                    check(executable,"Original native combo input accepted: "+capture);
                }finally{observeComboRequest(capture,before,returned,executable);}
                return true;
            });awaitCapture(capture);
            await("matching server/client original attack "+capture,()->{
                if(!serverAnimation.equals(wantedAnimation)||!clientAnimation.equals(wantedAnimation))return false;
                attackProof.put(capture,Map.of("server_animation",serverAnimation,"client_animation",clientAnimation,
                        "request","native client combo skill request"));return true;
            });
        }
    }
    private boolean originalComboInputReady(){
        if(mc.player==null)return false;
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        var sample=serverComboObservation;
        if(patch==null||sample==null)return false;
        long age=System.nanoTime()-sample.sampledNanos();
        String animation=String.valueOf(patch.getClientAnimator().getPlayerFor(null).getRealAnimation().registryName());
        // Two ordinary server ticks bound the immutable sample's age. The exact
        // native fall animation was still live in the failed pillar-six request.
        return age>=0&&age<=100_000_000L&&sample.onGround()&&sample.canBasicAttack()
                &&mc.player.onGround()&&patch.getEntityState().canBasicAttack()
                &&!animation.equals("wukong:biped/fall");
    }
    private static boolean nativeFocusSettled(ServerPlayer p){
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
        if(innate==null||innate.isDisabled()||!UpdateWeaponInnatePacket.staffInnate(innate.getSkill())
                ||patch.getEntityState().attacking())return false;
        var data=innate.getDataManager();
        for(var key:List.of(WukongSkillDataKeys.IS_CHARGING,WukongSkillDataKeys.Thrust_IS_CHARGING,
                WukongSkillDataKeys.KEY_PRESSING,WukongSkillDataKeys.Thrust_KEY_PRESSING,WukongSkillDataKeys.IS_ATTACK_KEY_DOWN,
                WukongSkillDataKeys.ADD_BEANS,WukongSkillDataKeys.PILLAR_FASHU_STACK,WukongSkillDataKeys.THRUST_FASHU_STACK))
            if(data.hasData(key)&&Boolean.TRUE.equals(data.getDataValue(key)))return false;
        if(innate.getSkill()==WukongSkills.THRUST_HEAVY_ATTACK
                &&data.getDataValue(WukongSkillDataKeys.CAN_SECOND_TIMER)>0)return false;
        int stack=innate.getStack();float resource=innate.getResource(),maximum=innate.getMaxResource();
        float decay=StaffPassive.custodyChargingSpeed(patch)/5.0F;
        var timerKey=innate.getSkill()==WukongSkills.THRUST_HEAVY_ATTACK
                ?WukongSkillDataKeys.Thrust_CHARGED4_TIMER:WukongSkillDataKeys.CHARGED4_TIMER;
        Integer timer=data.getDataValue(timerKey);
        if(stack<0||stack>3||!Float.isFinite(resource)||resource<0||!Float.isFinite(maximum)||maximum<=0
                ||resource>maximum||!Float.isFinite(decay)||decay<=0||timer==null||timer!=0)return false;
        // The original native update promotes the first three points, then lets
        // the temporary fourth-point fraction decay to its retained floor.
        // Await both native numeric variants before sampling across client and
        // server ticks; never clear a timer or manufacture retained Focus.
        return switch(stack){
            case 0->resource<=Math.min(maximum*.3,(double)(maximum*.3F));
            case 1->resource<=Math.min(maximum*.5,(double)(maximum*.5F));
            case 2->resource<=Math.min(maximum*.7,(double)(maximum*.7F));
            case 3->resource<=Math.min(decay+.1,(double)(decay+.1F));
            default->false;
        };
    }
    private static double focus(ServerPlayer p){var c=EpicFightCapabilities.getServerPlayerPatch(p).getSkill(SkillSlots.WEAPON_INNATE);return c.getStack()+c.getResource()/Math.max(1,c.getMaxResource());}
    private void serverTick(ServerTickEvent.Post event){
        if(done||owner==null)return;var p=event.getServer().getPlayerList().getPlayer(owner);if(p==null)return;
        if(target!=null&&target.isAlive()){target.setDeltaMovement(Vec3.ZERO);target.setPos(p.getX(),81,p.getZ()+2.5);minimumTargetHealth=Math.min(minimumTargetHealth,target.getHealth());}
        var patch=EpicFightCapabilities.getServerPlayerPatch(p);if(patch==null)return;
        if(StaffPassive.activeStaff(patch))maximumEarnedFocus=Math.max(maximumEarnedFocus,focus(p));
        String animation=String.valueOf(patch.getAnimator().getPlayerFor(null).getRealAnimation().registryName());
        if(matchesMotion(animation,wantedAnimation))serverAnimation=animation;
        var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);var data=innate.getDataManager();
        nativeDiagnostic=Map.of("native_animation",animation,"native_focus",focus(p),"native_stacks",innate.getStack(),
                "resource",innate.getResource(),"max_resource",innate.getMaxResource(),"on_ground",p.onGround(),
                "key_pressing",data.hasData(WukongSkillDataKeys.KEY_PRESSING)&&data.getDataValue(WukongSkillDataKeys.KEY_PRESSING),
                "charging",data.hasData(WukongSkillDataKeys.IS_CHARGING)&&data.getDataValue(WukongSkillDataKeys.IS_CHARGING),
                "stamina",patch.getStamina());
        // Observe on the server thread; the client receives only this immutable sample.
        try{serverComboObservation=new ServerComboObservation(System.nanoTime(),event.getServer().getTickCount(),p.tickCount,
                patch.getTickSinceLastAction(),patch.getSkill(SkillSlots.COMBO_ATTACKS).getDataManager().getDataValue(EpicFightSkillDataKeys.COMBO_COUNTER),
                animation,patch.getEntityState().canBasicAttack(),p.onGround(),p.position(),p.getDeltaMovement().y);
        }catch(Throwable failure){comboObservationFailure.compareAndSet("",failure.getClass().getName());}
    }
    private Map<String,Object> observeServerCombo(){
        var sample=serverComboObservation;
        if(sample==null)return Map.of("observed",false);
        var observation=new LinkedHashMap<String,Object>();
        observation.put("observed",true);observation.put("sample_age_nanos",System.nanoTime()-sample.sampledNanos());
        observation.put("server_tick",sample.serverTick());observation.put("player_tick",sample.playerTick());
        observation.put("idle_ticks",sample.idleTicks());observation.put("combo_counter",sample.comboCounter());
        observation.put("animation",sample.animation());observation.put("can_basic_attack",sample.canBasicAttack());
        observation.put("on_ground",sample.onGround());
        observation.put("position",List.of(sample.position().x,sample.position().y,sample.position().z));
        observation.put("vertical_motion",sample.verticalMotion());return Map.copyOf(observation);
    }
    private Map<String,Object> observeClientCombo(){
        try{var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
            var observation=new LinkedHashMap<String,Object>();
            observation.put("client_tick",ticks);observation.put("player_tick",mc.player.tickCount);
            observation.put("idle_ticks",patch.getTickSinceLastAction());
            observation.put("combo_counter",patch.getSkill(SkillSlots.COMBO_ATTACKS).getDataManager().getDataValue(EpicFightSkillDataKeys.COMBO_COUNTER));
            observation.put("animation",String.valueOf(patch.getClientAnimator().getPlayerFor(null).getRealAnimation().registryName()));
            observation.put("can_basic_attack",patch.getEntityState().canBasicAttack());observation.put("on_ground",mc.player.onGround());
            observation.put("position",List.of(mc.player.getX(),mc.player.getY(),mc.player.getZ()));
            observation.put("vertical_motion",mc.player.getDeltaMovement().y);observation.put("server_sample",observeServerCombo());
            return Map.copyOf(observation);
        }catch(Throwable failure){comboObservationFailure.compareAndSet("",failure.getClass().getName());
            return Map.of("observation_failure",failure.getClass().getName());}
    }
    private void observeComboRequest(String capture,Map<String,Object> before,boolean returned,boolean executable){
        try{
            if(comboRequests.size()>=21){comboObservationFailure.compareAndSet("","combo_request_diagnostic_limit");return;}
            comboRequests.add(Map.of("capture",capture,"expected_animation",wantedAnimation,"before",before,"after",observeClientCombo(),
                    "response",returned?Map.of("returned",true,"executable",executable):Map.of("returned",false)));
        }catch(Throwable failure){comboObservationFailure.compareAndSet("",failure.getClass().getName());}
    }
    private static boolean matchesMotion(String actual,String expected){return !expected.isEmpty()&&(expected.equals("dodge")?actual.contains("dodge"):actual.equals(expected));}
    public static void texture(ResourceLocation value){if(self!=null&&value!=null)self.texture=value.toString();}
    public static void rendered(ItemStack item,net.minecraft.world.item.ItemDisplayContext perspective,BakedGeoModel model,PoseStack pose,int light,int colour){
        var s=self;if(s==null||s.mc.player==null||item!=s.mc.player.getMainHandItem()||s.mc.screen!=null)return;
        if(perspective!=net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                &&perspective!=net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                &&perspective!=net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                &&perspective!=net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND)return;
        var state=StaffItemState.readVisual(item);s.drawFrame=s.frame;
        var observation=new LinkedHashMap<String,Object>();
        observation.put("frame",s.frame);observation.put("held_stack_identity",true);observation.put("texture",s.texture);
        observation.put("bones",model.topLevelBones().size());observation.put("light",light);observation.put("colour",colour);
        observation.put("pose",pose.last().pose().get(new float[16]));observation.put("native_visual_transform",state.toString());
        observation.put("perspective",perspective.name());observation.put("scaling",state.getBoolean("WK_shouldScaleItem"));
        observation.put("scale",List.of(state.contains("WK_XScale")?state.getFloat("WK_XScale"):1,
                state.contains("WK_YScale")?state.getFloat("WK_YScale"):1,state.contains("WK_ZScale")?state.getFloat("WK_ZScale"):1));
        s.draw=Map.copyOf(observation);
    }
    private void arm(String name,String motion){check(captureName==null,"No framebuffer request is overwritten");captureName=name;wantedAnimation=motion;}
    private void frame(RenderFrameEvent.Post event){
        if(done||captureName==null||mc.player==null||mc.level==null||mc.screen!=null||mc.getOverlay()!=null||drawFrame!=frame)return;
        String animation=String.valueOf(EpicFightCapabilities.getLocalPlayerPatch(mc.player).getClientAnimator().getPlayerFor(null).getRealAnimation().registryName());
        if(!wantedAnimation.isEmpty()&&!matchesMotion(animation,wantedAnimation))return;
        var scale=(List<?>)draw.get("scale");
        if(captureName.equals("staff_heavy_scaled")&&(!Boolean.TRUE.equals(draw.get("scaling"))||((Number)scale.get(1)).doubleValue()<=1.2))return;
        if(captureName.equals("staff_after_heavy")&&(Boolean.TRUE.equals(draw.get("scaling"))||!scale.stream().allMatch(v->((Number)v).doubleValue()==1)))return;
        try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            var colours=new HashSet<Integer>();for(int y=0;y<image.getHeight();y+=9)for(int x=0;x<image.getWidth();x+=9)colours.add(image.getPixelRGBA(x,y));
            check(image.getWidth()>=640&&image.getHeight()>=360&&colours.size()>32,"Actual original staff framebuffer contains rendered geometry");
            check(String.valueOf(draw.get("texture")).startsWith("wukong:textures/item/jingubang/"),"Actual native renderer selects original staff texture");
            Files.createDirectories(output);Path path=output.resolve(captureName+".png");image.writeToFile(path);
            captures.put(captureName,Map.of("filename",path.getFileName().toString(),"sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))),
                    "width",image.getWidth(),"height",image.getHeight(),"sampled_colours",colours.size(),"native_animation",animation,"draw",draw));
            captureName=null;
        }catch(Throwable failure){fail(failure);}
    }
    private void tick(ClientTickEvent.Post event){
        if(done)return;ticks++;
        try{
            if(mc.player!=null){var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);if(patch!=null){String actual=String.valueOf(patch.getClientAnimator().getPlayerFor(null).getRealAnimation().registryName());if(matchesMotion(actual,wantedAnimation))clientAnimation=actual;}}
            if(index>=steps.size())return;
            boolean handoff=false,checkpoint=false;
            // Only the two combo readiness steps may continue to the original one-shot request.
            for(int drained=0;drained<3&&index<steps.size();drained++){
                Step step=steps.get(index);
                if(started==0){started=ticks;System.out.println("WUKONG_CLIENT_STEP "+step.name());
                    if(step.continueWhenReady()||handoff)checkpoint=true;else report("running",null);}
                if(step.ready().getAsBoolean()){
                    checks.add(step.name());index++;started=0;
                    if(!step.continueWhenReady()){if(checkpoint)report("running",null);return;}
                    handoff=true;
                }else{
                    if(ticks-started>1200)throw new IllegalStateException("Timed out: "+step.name()+"; animation="+clientAnimation+" server="+serverAnimation+"; draw="+draw+"; capture="+captureName);
                    if(checkpoint||(ticks-started)%20==0)report("running",null);
                    return;
                }
            }
            if(checkpoint)report("running",null);
        }catch(Throwable failure){fail(failure);}
    }
    private void action(String name,Runnable action){steps.add(new Step(name,()->{action.run();return true;},false));}
    private void await(String name,BooleanSupplier condition){await(name,condition,false);}
    private void await(String name,BooleanSupplier condition,boolean continueWhenReady){steps.add(new Step(name,condition,continueWhenReady));}
    private void awaitCapture(String name){await("actual original staff frame "+name,()->captures.containsKey(name));}
    private void serverReady(String name,Predicate<ServerPlayer> condition){server(name,condition);}
    private void serverReady(String name,Predicate<ServerPlayer> condition,boolean continueWhenReady){server(name,condition,continueWhenReady);}
    private void server(String name,Predicate<ServerPlayer> task){server(name,task,false);}
    private void server(String name,Predicate<ServerPlayer> task,boolean continueWhenReady){await(name,()->{
        if(serverPending==null){serverPending=new CompletableFuture<>();var promise=serverPending;mc.getSingleplayerServer().execute(()->{
            try{var p=mc.getSingleplayerServer().getPlayerList().getPlayer(owner);promise.complete(p!=null&&task.test(p));}catch(Throwable e){promise.completeExceptionally(e);}
        });return false;}
        if(!serverPending.isDone())return false;boolean result=serverPending.join();serverPending=null;return result;
    },continueWhenReady);}
    private void click(String text){for(var widget:widgets(mc.screen.children()))if(widget.active&&widget.visible&&widget.getMessage().getString().equals(text)){
        check(widget.mouseClicked(widget.getX()+widget.getWidth()/2.,widget.getY()+widget.getHeight()/2.,0),"Native creation button clicked");return;}
        throw new IllegalStateException("Native button absent: "+text);}
    private static List<AbstractWidget> widgets(List<? extends GuiEventListener> children){var result=new ArrayList<AbstractWidget>();for(var child:children){if(child instanceof AbstractWidget w)result.add(w);if(child instanceof ContainerEventHandler c)result.addAll(widgets(c.children()));}return result;}
    private void check(boolean value,String reason){if(!value)throw new IllegalStateException(reason);checks.add(reason);}
    private void fail(Throwable failure){if(done)return;done=true;failure.printStackTrace();
        // Preserve the actual failed input state before releasing test input.
        try{report("failed",failure.toString()+(focusComparison.isEmpty()?"":"; last_stance_focus_comparison="+focusComparison));}
        finally{holdHeavy=false;EpicFightKeyMappings.WEAPON_INNATE_SKILL.setDown(false);mc.stop();}
    }
    private void report(String status,String error){try{
        Files.createDirectories(output);var evidence=new LinkedHashMap<String,Object>();evidence.put("schema",1);evidence.put("status",status);
        evidence.put("source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"));evidence.put("scope","original native staff client/server acceptance; no Sans provider admission");
        evidence.put("current_step",index<steps.size()?steps.get(index).name():"complete");evidence.put("error",error);evidence.put("checks",checks);evidence.put("screenshots",captures);
        evidence.put("stances",stanceProof);evidence.put("maximum_earned_focus",maximumEarnedFocus);evidence.put("target_health_before",initialTargetHealth);evidence.put("target_health_after",minimumTargetHealth);
        evidence.put("attacks",attackProof);evidence.put("heavy",heavyProof);evidence.put("dodge",dodgeProof);
        evidence.put("native_diagnostic",nativeDiagnostic);evidence.put("heavy_key_down",EpicFightKeyMappings.WEAPON_INNATE_SKILL.isDown());
        evidence.put("combo_diagnostic",Map.of("requests",comboRequests,"latest_server_sample",observeServerCombo(),
                "observation_failure",comboObservationFailure.get()));
        if(mc.player!=null){var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
            if(patch!=null){
                evidence.put("current_client_animation",String.valueOf(patch.getClientAnimator().getPlayerFor(null).getRealAnimation().registryName()));
                var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);var data=innate.getDataManager();
                evidence.put("client_native_input",Map.of("innate",innate.getSkill()==null?"":innate.getSkill().getRegistryName().toString(),
                        "key_pressing",data.hasData(WukongSkillDataKeys.KEY_PRESSING)&&data.getDataValue(WukongSkillDataKeys.KEY_PRESSING),
                        "charging",data.hasData(WukongSkillDataKeys.IS_CHARGING)&&data.getDataValue(WukongSkillDataKeys.IS_CHARGING),
                        "first_derive_timer",data.hasData(WukongSkillDataKeys.CAN_FIRST_TIMER)?data.getDataValue(WukongSkillDataKeys.CAN_FIRST_TIMER):0,
                        "second_derive_timer",data.hasData(WukongSkillDataKeys.CAN_SECOND_TIMER)?data.getDataValue(WukongSkillDataKeys.CAN_SECOND_TIMER):0));
            }}
        evidence.put("camera","oblique native third-person rear camera; original actor aim unchanged");
        evidence.put("last_draw",draw);evidence.put("server_animation",serverAnimation);evidence.put("client_animation",clientAnimation);
        Files.writeString(output.resolve("result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(evidence));
    }catch(Exception e){throw new IllegalStateException("Cannot write native staff evidence",e);}}
}
