package com.huntersandgates.test.client;
import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;

import com.huntersandgates.entity.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Test-only warm-cache production casts. Records actual frames/ticks, never inferred FPS. */
public final class FormationPerformanceProbe {
    public static final Map<String,Integer> CASES;
    static{
        var cases=new LinkedHashMap<String,Integer>();cases.put("gaster_blaster",1);cases.put("sans_quad_blasters",4);
        cases.put("sans_blaster_barrage",8);cases.put("sans_blaster_formation",16);cases.put("sans_blaster_wall",24);
        cases.put("sans_blaster_tunnel",32);cases.put("sans_judgment_rain",64);
        cases.put("arsenal_blade_guard",4);cases.put("arsenal_guided_volley",8);cases.put("arsenal_infinite_blade_dominion",16);
        cases.put("arsenal_thousandfold_phalanx",32);cases.put("arsenal_skyfall",64);CASES=Collections.unmodifiableMap(cases);
    }
    private static final Map<String,Object> RESULTS=new LinkedHashMap<>();
    private static volatile Sample active;
    private static UUID targetId;
    private static com.huntersandgates.test.monarch.MonarchQualificationFixture.Scope nativeJob;
    private static final class Sample {
        final String id;final int expected;final UUID owner;final List<Double> frames=new ArrayList<>(),firingFrames=new ArrayList<>(),ticks=new ArrayList<>();
        final boolean noGravityBefore;
        final long heapBefore=usedMemory();long previousFrame;int casts,maxVisible,maxFiring;long lastTick=-1;long start;double spent;
        Sample(String id,int expected,ServerPlayer actor){this.id=id;this.expected=expected;owner=actor.getUUID();start=actor.level().getGameTime();noGravityBefore=actor.isNoGravity();}
    }
    private FormationPerformanceProbe(){}
    public static void begin(ServerPlayer actor,String id){
        if(active!=null||!CASES.containsKey(id))throw new AssertionError("A bounded benchmark must finish before the next case");
        PowerCombat.clear(actor);actor.serverLevel().getEntitiesOfClass(Husk.class,actor.getBoundingBox().inflate(96)).forEach(Husk::discard);
        var definition=PowerCatalog.get().abilities().get(id);String family=definition.family();
        if(nativeJob!=null)throw new AssertionError("Previous benchmark retained native job ownership");
        String job=family.equals("spirit_arsenal")?"creation":"judgment";
        nativeJob=com.huntersandgates.test.monarch.MonarchQualificationFixture.prepareJob(actor,job);
        PowerProfiles.ensureAwakening(actor);
        if(com.huntersandgates.classes.HunterAdvancements.definition(actor).filter(d->d.id().equals(job)).isEmpty()
                ||actor.hasData(PowerProfiles.FAMILY))throw new AssertionError("Native benchmark requires its actual earned class job and claim");
        var p=PowerProgression.get(actor).orElseThrow();var old=p.families().get(family);
        var next=p.progress(family,old.preserveLegacy(com.huntersandgates.policy.PowerMastery.TRANSCENDENT,old.legacyAbilities()));
        if(!next.equals(p)&&!PowerProgression.updatePlayer(actor,p.revision(),next))throw new AssertionError("Cannot prepare existing family mastery");
        if(family.equals("spirit_arsenal")){
            p=PowerProgression.get(actor).orElseThrow();if(!PowerPreferences.configure(actor,p.revision(),family,AutomationControls.DEFAULT.limits(24,16,25)))throw new AssertionError("Cannot prepare explicit benchmark allocation");
        }
        var sample=new Sample(id,CASES.get(id),actor);
        PowerProfiles.ensureAwakening(actor);actor.setNoGravity(true);actor.connection.teleport(.5,81,.5,0,0);
        var enemy=EntityType.HUSK.create(actor.serverLevel());enemy.setPos(.5,81,family.equals("spirit_arsenal")?20:7);enemy.setNoAi(true);enemy.setNoGravity(true);enemy.setPersistenceRequired();
        enemy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);enemy.setHealth(1000);actor.serverLevel().addFreshEntity(enemy);targetId=enemy.getUUID();
        net.solocraft.util.CooldownManager.set(actor,"mana_refresh",12000);active=sample;cast(actor,active);
    }
    private static void cast(ServerPlayer actor,Sample sample){
        var capability=actor.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
        capability.MP=HunterMana.maximum(actor);AbilityCooldowns.clear(actor,"huntersgates",sample.id);
        if(actor.serverLevel().getEntity(targetId)instanceof Husk enemy){enemy.setHealth(enemy.getMaxHealth());enemy.invulnerableTime=0;}
        double before=HunterMana.current(actor);HunterAbilityRegistry.cast(actor,PowerAbilities.byId(sample.id).name());
        if(!AbilityCooldowns.isOnCooldown(actor,"huntersgates",sample.id)||HunterMana.current(actor)>=before)throw new AssertionError("Benchmark must use a paid native production cast: "+sample.id);
        sample.spent+=before-HunterMana.current(actor);sample.casts++;
    }
    public static boolean poll(ServerPlayer actor){
        var sample=active;if(sample==null)throw new AssertionError("No active benchmark");
        long tick=actor.server.getTickCount();
        synchronized(sample){if(tick!=sample.lastTick){sample.lastTick=tick;long value=actor.server.getTickTimesNanos()[(int)((tick-1+100)%100)];if(value>0)sample.ticks.add(value/1e6);}}
        if(PowerCombat.activeConstructs(actor)>0)return false;
        if(sample.casts<3){cast(actor,sample);return false;}
        // The benchmark suspends gravity only while casts are measured. Leaving
        // that entity flag set prevents a later stationary teleport from ever
        // establishing the ordinary onGround collision state.
        actor.setNoGravity(sample.noGravityBefore);
        synchronized(sample){
            if(sample.frames.size()<15||sample.firingFrames.size()<5||sample.maxVisible!=sample.expected||sample.maxFiring!=sample.expected)
                throw new AssertionError("Insufficient real visible/firing performance samples: "+sample.id+" frames="+sample.frames.size()+" firing="+sample.firingFrames.size()+" max="+sample.maxVisible+"/"+sample.maxFiring);
            var result=new LinkedHashMap<String,Object>();result.put("visible_capacity",sample.expected);result.put("production_casts",sample.casts);result.put("native_mana_spent",sample.spent);
            boolean weapons=PowerCatalog.get().abilities().get(sample.id).family().equals("spirit_arsenal");
            result.put("max_visible",sample.maxVisible);result.put(weapons?"max_active":"max_firing",sample.maxFiring);result.put("frame_ms",stats(sample.frames));result.put(weapons?"active_frame_ms":"firing_frame_ms",stats(sample.firingFrames));result.put("server_tick_ms",stats(sample.ticks));
            if(weapons){result.put("presentation","licensed_projected_weapons");result.put("activity_mode",sample.id.equals("arsenal_blade_guard")?"guard":sample.id.equals("arsenal_infinite_blade_dominion")?"mixed":"flight");}
            result.put("heap_before_bytes",sample.heapBefore);result.put("heap_after_bytes",usedMemory());result.put("heap_max_bytes",Runtime.getRuntime().maxMemory());
            result.put("duration_ticks",actor.level().getGameTime()-sample.start);result.put("controller_leaks",PowerCombat.activeConstructs(actor));
            result.put("no_gravity_before",sample.noGravityBefore);result.put("no_gravity_after",actor.isNoGravity());
            result.put("native_class",com.huntersandgates.integration.NativeHunterAccess.hunterClass(actor).toString());
            result.put("native_job",com.huntersandgates.classes.HunterAdvancements.definition(actor).orElseThrow().id());
            result.put("native_job_fixture",nativeJob.evidence());
            result.put("frame_cap",120);result.put("scope","Warm-cache repeated native production casts; real frames include integrated server contention. Heap values include normal GC variation; no forced collection.");
            RESULTS.put(sample.id,Map.copyOf(result));
        }
        active=null;if(actor.serverLevel().getEntity(targetId)instanceof Husk target)target.discard();targetId=null;
        var scope=nativeJob;nativeJob=null;scope.close();return true;
    }
    public static void rendered(RenderLevelStageEvent event){
        var sample=active;var mc=Minecraft.getInstance();if(sample==null||event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||mc.level==null||mc.screen!=null)return;
        int visible=0,firing=0;
        for(var entity:mc.level.entitiesForRendering()){
            if(entity instanceof PowerFormationEntity f&&f.sourceAbility().equals(sample.id)&&f.visualOwner().orElse(new UUID(0,0)).equals(sample.owner)&&event.getFrustum().isVisible(f.getBoundingBoxForCulling())){
                visible+=(int)f.visualNodes().stream().filter(PowerFormationEntity.Node::enabled).count();firing+=f.firingNodes();
            }else if(entity instanceof PowerArmamentEntity a&&a.sourceAbility().equals(sample.id)&&a.visualOwner().orElse(new UUID(0,0)).equals(sample.owner)
                    &&event.getFrustum().isVisible(a.getBoundingBoxForCulling())&&com.huntersandgates.client.FamilyRenderAudit.inFrame(sample.id)){
                visible+=(int)a.blades().stream().filter(b->b.role()!=PowerArmamentEntity.SPENT).count();
                if(a.visualAge()>=a.chargeTicks())firing+=(int)a.blades().stream().filter(b->b.role()==PowerArmamentEntity.FLYING||b.role()==PowerArmamentEntity.GUARD||b.role()==PowerArmamentEntity.PINNED||b.role()==PowerArmamentEntity.RETURNING).count();
            }else if(entity instanceof PowerConstructEntity c&&c.sourceAbility().equals(sample.id)&&c.visualOwner().orElse(new UUID(0,0)).equals(sample.owner)&&event.getFrustum().isVisible(c.getBoundingBoxForCulling())){
                visible++;if(c.beamLength()>0)firing++;
            }
        }
        long now=System.nanoTime();synchronized(sample){
            sample.maxVisible=Math.max(sample.maxVisible,visible);sample.maxFiring=Math.max(sample.maxFiring,firing);
            if(visible>0&&sample.previousFrame!=0&&sample.frames.size()<12000){double ms=(now-sample.previousFrame)/1e6;sample.frames.add(ms);if(firing>0)sample.firingFrames.add(ms);}
            sample.previousFrame=visible>0?now:0;
        }
    }
    public static Map<String,Object> evidence(){return Map.copyOf(RESULTS);}
    public static boolean active(){return active!=null;}
    /** Called by the existing server-thread failure cleanup; never clears another actor's scope. */
    public static void failureCleanup(){var scope=nativeJob;nativeJob=null;if(scope!=null)scope.close();active=null;}
    private static Map<String,Object> stats(List<Double> values){
        if(values.isEmpty())return Map.of("samples",0);var sorted=values.stream().sorted().toList();
        return Map.of("samples",sorted.size(),"mean",sorted.stream().mapToDouble(Double::doubleValue).average().orElseThrow(),"p50",sorted.get((sorted.size()-1)/2),
                "p95",sorted.get((int)((sorted.size()-1)*.95)),"p99",sorted.get((int)((sorted.size()-1)*.99)),"max",sorted.getLast());
    }
    private static long usedMemory(){return Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory();}
}
