package com.huntersandgates.families.destruction.gametest;

import com.huntersandgates.bestiary.YoungDragonEntity;
import com.huntersandgates.families.destruction.DestructionBreath;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Native paid casts must create real breath damage or the earned finite dragon bodies. */
public final class DestructionNativeProbe implements FamilyGameTestProbe {
    public String familyId() { return "destruction"; }
    public boolean supports(PowerCatalog.Ability ability) {
        return ability.id().equals("monarch_destruction_breath") || ability.id().equals("monarch_destruction_manifestation");
    }
    private static final class BreathEvidence {
        final float health;final java.util.List<DestructionBreath> sources=new java.util.ArrayList<>();
        final java.util.List<Object> samples=new java.util.ArrayList<>();
        BreathEvidence(float health){this.health=health;}
    }
    public Object capture(Context context) { return context.ability().id().endsWith("breath")?new BreathEvidence(context.target().getHealth()):context.target().getHealth(); }
    public void afterCast(Context context,Object before){
        if(!(before instanceof BreathEvidence evidence))return;
        evidence.sources.addAll(context.helper().getLevel().getEntitiesOfClass(DestructionBreath.class,context.actor().getBoundingBox().inflate(30),
                source->source.ownedBy(context.actor())&&source.sourceAbility().equals(context.ability().id())));
        sample(context,evidence,"after_cast");
        for(int delay:new int[]{1,24,44,64,69})context.helper().runAfterDelay(delay,()->{if(!context.helper().testInfo.isDone())sample(context,evidence,"ordinary_"+delay);});
    }
    private static void sample(Context context,BreathEvidence evidence,String phase){
        try{
            var row=new java.util.LinkedHashMap<String,Object>();row.put("phase",phase);row.put("tick",context.helper().getLevel().getGameTime());
            row.put("actor",java.util.List.of(context.actor().getX(),context.actor().getY(),context.actor().getZ()));row.put("actor_alive",context.actor().isAlive());
            row.put("target",java.util.List.of(context.target().getX(),context.target().getY(),context.target().getZ()));row.put("target_health",context.target().getHealth());
            row.put("target_alive",context.target().isAlive());row.put("before_health",evidence.health);
            row.put("line_of_sight",com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(context.actor(),context.target()));
            var sources=new java.util.ArrayList<Object>();
            for(var source:evidence.sources){
                var item=new java.util.LinkedHashMap<String,Object>();item.put("uuid",source.getUUID().toString());item.put("age",source.controllerAge());
                item.put("volleys",source.volleys());item.put("hits",source.hits());item.put("lease_valid",source.leaseValid());item.put("removed",source.isRemoved());
                item.put("position",java.util.List.of(source.getX(),source.getY(),source.getZ()));
                var field=DestructionBreath.class.getDeclaredField("direction");field.setAccessible(true);var direction=(net.minecraft.world.phys.Vec3)field.get(source);
                var displacement=context.target().getEyePosition().subtract(context.actor().getEyePosition());
                item.put("locked_direction",java.util.List.of(direction.x,direction.y,direction.z));item.put("distance_squared",displacement.lengthSqr());item.put("dot",displacement.dot(direction));
                item.put("within_original_cone",com.huntersandgates.families.destruction.DestructionBreathRules.covered(displacement.lengthSqr(),displacement.dot(direction)));sources.add(item);
            }
            row.put("sources",sources);evidence.samples.add(row);
            var report=new java.util.LinkedHashMap<String,Object>();report.put("scope","Passive original native breath observations only; no geometry, cost, AI, clock or damage mutation");report.put("npc",context.npc());report.put("samples",evidence.samples);
            var folder=java.nio.file.Path.of("native-family-evidence");java.nio.file.Files.createDirectories(folder);
            var json=new com.google.gson.GsonBuilder().serializeNulls().create().toJson(report);
            java.nio.file.Files.writeString(folder.resolve("destruction-breath-"+(context.npc()?"npc":"player")+".json"),json+"\n");
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_BREATH_OBSERVATION {}",new com.google.gson.GsonBuilder().serializeNulls().create().toJson(row));
        }catch(Exception problem){com.mojang.logging.LogUtils.getLogger().error("Passive native breath observation failed",problem);}
    }
    public int maximumObservationTicks(PowerCatalog.Ability ability) { return ability.id().endsWith("breath") ? 70 : 65; }
    public void verify(Context context, Object before) {
        if (context.ability().id().endsWith("breath")) {
            var sources = context.helper().getLevel().getEntitiesOfClass(DestructionBreath.class, context.actor().getBoundingBox().inflate(30),
                    source -> source.ownedBy(context.actor()) && source.sourceAbility().equals(context.ability().id()));
            var evidence=(BreathEvidence)before;sample(context,evidence,"before_original_assertion");
            context.helper().assertTrue(sources.size() == 1 && sources.getFirst().leaseValid()
                            && sources.getFirst().volleys() == 3 && sources.getFirst().hits() > 0
                            && context.target().getHealth() < evidence.health,
                    "One genuinely paid native sovereign breath releases its three finite volleys and causes real damage: "+new com.google.gson.Gson().toJson(evidence.samples));
        } else {
            var bodies = PowerRuntime.liveOwnedSummons(context.actor());
            context.helper().assertTrue(bodies.size() == 3 && bodies.stream().allMatch(body -> body instanceof YoungDragonEntity && ((YoungDragonEntity) body).isNoAi()),
                    "The three synthetic earned cohort certificates deploy exactly three real supervised native dragon bodies");
            var armor = context.actor().getAttribute(Attributes.ARMOR).getModifier(ResourceLocation.fromNamespaceAndPath("huntersgates", context.ability().id()));
            context.helper().assertTrue(armor != null && armor.amount() == 10 && context.target().getHealth() < (Float) before,
                    "The earned heart changes a real native form attribute and the finite dragon cohort performs useful combat");
        }
    }
}
