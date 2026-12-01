package com.huntersandgates.families.soul_manipulation.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;

public final class SoulClientProbe implements FamilyClientProbe {
    private java.util.UUID imageOwner;
    @Override public String familyId() { return "soul_manipulation"; }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(step->step.text("handler","").equals("soul_manipulation:soul_links")); }
    @Override public void beforeCast(Host host,PowerCatalog.Ability ability) {
        if(!ability.id().equals("soul_manipulation_soul_reading"))return;
        host.serverAction("Prepare separately cast native images for Soul Reading",player->{
            var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("sololeveling:hunter"));
            var caster=(net.solocraft.entity.HunterEntity)type.create(player.serverLevel());
            host.check(caster!=null,"A real native image caster can be created");
            caster.setPos(player.position().add(0,0,12));caster.setNoGravity(true);caster.setNoAi(false);
            caster.finalizeSpawn(player.serverLevel(),player.serverLevel().getCurrentDifficultyAt(caster.blockPosition()),
                    net.minecraft.world.entity.MobSpawnType.COMMAND,null);
            caster.getPersistentData().putString("huntersgates_family_v1","illusions");
            com.huntersandgates.platform.NpcPowerProfiles.ensure(caster);
            host.check(player.serverLevel().addFreshEntity(caster),"The image caster enters the actual native world");imageOwner=caster.getUUID();
        });
        host.serverAwait("Observe initialized native image caster",player->{
            var entity=imageOwner==null?null:player.serverLevel().getEntity(imageOwner);
            host.check(entity instanceof net.solocraft.entity.HunterEntity&&entity.isAlive(),"The spawned native image caster remains present");
            var caster=(net.solocraft.entity.HunterEntity)entity;
            return caster.tickCount>=3&&com.huntersandgates.power.PowerCombat.canUseAbility(caster,"illusions_1")
                    &&!net.solocraft.api.AbilityCooldowns.isOnCooldown(caster,"huntersgates","illusions_1")
                    &&!net.solocraft.api.AbilityCooldowns.isOnCooldown(caster,"huntersgates","npc_cast_interval");
        });
        host.serverAction("Pay native image cast after ordinary caster initialization",player->{
            var caster=(net.solocraft.entity.HunterEntity)player.serverLevel().getEntity(imageOwner);
            var imagesAbility=PowerCatalog.get().abilities().get("illusions_1");
            host.check(com.huntersandgates.platform.PowerEngine.castNpc(caster,imagesAbility)
                            &&net.solocraft.api.AbilityCooldowns.isOnCooldown(caster,"huntersgates","illusions_1"),
                    "A Beginner native NPC casts its eligible images through the existing cooldown-only contract");
            var images=player.serverLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerDecoyEntity.class,
                    caster.getBoundingBox().inflate(8),image->image.ownerId().equals(imageOwner));
            host.check(images.size()==3,"The native caster actually admits three fragile image bodies");
            int slot=0;for(var image:images){image.teleportTo(player.getX()+slot++*.5,player.getY(),player.getZ()+2.5);
                host.check(com.huntersandgates.integration.NativeHunterAccess.isValidTarget(player,image),"The observed native image is an eligible visible hostile body");}
        });
    }
    @Override public void plan(Host host,PowerCatalog.Ability ability) {
        boolean reading=ability.id().equals("soul_manipulation_soul_reading");
        if(reading) {
            host.serverAction("Observe actual hollow image classification",player->{var fields=player.serverLevel().getEntitiesOfClass(
                    com.huntersandgates.families.soul_manipulation.SoulLinks.class,player.getBoundingBox().inflate(24),
                    links->links.ownedBy(player)&&links.sourceAbility().equals(ability.id()));
                var images=player.serverLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerDecoyEntity.class,
                        player.getBoundingBox().inflate(16),image->image.ownerId().equals(imageOwner));
                var caster=imageOwner==null?null:player.serverLevel().getEntity(imageOwner);
                host.check(fields.stream().anyMatch(links->links.hollow(0)&&links.subject(0) instanceof com.huntersandgates.entity.PowerDecoyEntity),
                        "Actual paid Reading must select a native hollow body: subjects="+fields.stream().map(links->String.valueOf(links.subject(0))).toList()
                                +" images="+images.stream().map(image->image.position()+" valid="+com.huntersandgates.integration.NativeHunterAccess.isValidTarget(player,image)
                                +" sight="+com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(player,image)).toList()
                                +" caster="+caster+" player_alive="+player.isAlive());
            });
            host.await("Observe hollow image production geometry",()->FamilyRenderAudit.inFrame(ability.id(),"soul_hollow_image"));
        }
        host.await("Observe actual soul identity geometry",()->FamilyRenderAudit.inFrame(ability.id(),"soul_identity_links"));
        host.action("Check source-owned soul geometry",()->host.check(FamilyRenderAudit.inFrame(ability.id(),"soul_identity_links"),"The production soul link renderer drew native synchronized subjects"));
        host.capture("probe_"+ability.id()+"_links",ability.id(),-1,0);
        if(reading)host.serverAction("Retire only the created image-caster fixture",player->{
            var caster=imageOwner==null?null:player.serverLevel().getEntity(imageOwner);
            if(caster instanceof net.minecraft.world.entity.LivingEntity living)com.huntersandgates.power.PowerCombat.clear(living);
            if(caster!=null)caster.discard();imageOwner=null;
        });
    }
}
