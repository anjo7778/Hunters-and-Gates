package com.huntersandgates.phone;

import java.util.Comparator;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.solocraft.guild.GuildGateHelper;

/** On-demand, local, server-side instruments. No world scanning, power changes or entry privileges. */
final class PhoneDeviceItem extends Item {
    enum Kind{WATCH,HUNTER_SCANNER,GATE_DETECTOR}
    private final Kind kind;
    PhoneDeviceItem(Properties properties,Kind kind){super(properties);this.kind=kind;}

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack stack=player.getItemInHand(hand);
        if(!player.isAlive()||player.isSpectator()||player.getCooldowns().isOnCooldown(this))return InteractionResultHolder.fail(stack);
        if(player instanceof ServerPlayer viewer){
            if(kind==Kind.WATCH&&viewer.isShiftKeyDown()){
                PhoneWatch.toggle(viewer);
                viewer.getCooldowns().addCooldown(this,20);
                return InteractionResultHolder.sidedSuccess(stack,false);
            }
            String message=switch(kind){
                case WATCH->watch(viewer);
                case HUNTER_SCANNER->scan(viewer);
                case GATE_DETECTOR->gate(viewer);
            };
            viewer.displayClientMessage(Component.literal(message),true);
            viewer.getCooldowns().addCooldown(this,kind==Kind.WATCH?20:60);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
    private static String watch(ServerPlayer viewer){
        return PhoneWatch.read(viewer).summary()+" · Sneak-use to toggle HUD";
    }
    private static String scan(ServerPlayer viewer){
        // Select the first actual visible living body along the look ray, including non-Hunters as obstructions.
        Vec3 from=viewer.getEyePosition(),end=from.add(viewer.getLookAngle().scale(DeviceReadings.HUNTER_RANGE));
        LivingEntity selected=null;double best=Double.POSITIVE_INFINITY;
        for(var target:viewer.serverLevel().getEntitiesOfClass(LivingEntity.class,
                viewer.getBoundingBox().expandTowards(end.subtract(from)).inflate(1),
                e->e!=viewer&&e.isAlive()&&!e.isRemoved()&&!e.isSpectator())){
            var hit=target.getBoundingBox().clip(from,end);
            if(hit.isEmpty())continue;
            double distance=from.distanceToSqr(hit.get());
            if(distance<best){best=distance;selected=target;}
        }
        if(selected==null||selected.isInvisibleTo(viewer)||!viewer.hasLineOfSight(selected)
                ||!ModList.get().isLoaded("hunter_society"))
            return "Hunter scanner · No readable public registration.";
        return DeviceSociety.scan(viewer,selected);
    }
    private static String gate(ServerPlayer viewer){
        if(!viewer.level().dimension().equals(Level.OVERWORLD))
            return "Gate detector · Overworld gate signals only.";
        boolean survey=viewer.isShiftKeyDown();
        int range=survey?DeviceReadings.SURVEY_RANGE:DeviceReadings.GATE_RANGE;
        var gate=viewer.serverLevel().getEntitiesOfClass(Entity.class,viewer.getBoundingBox().inflate(range),
                e->!e.isRemoved()&&GuildGateHelper.isDeployableGate(e)
                        &&viewer.distanceToSqr(e)<=range*range&&(survey||viewer.hasLineOfSight(e)))
                .stream().min(Comparator.comparingDouble((Entity e)->viewer.distanceToSqr(e)).thenComparing(Entity::getUUID)).orElse(null);
        if(gate==null)return survey?"Survey · No loaded deployable gate signal within 64 blocks.":"Gate detector · No visible deployable gate within 32 blocks.";
        if(survey)return DeviceReadings.surveySignal(gate.getX()-viewer.getX(),gate.getY()-viewer.getY(),gate.getZ()-viewer.getZ())
                .map(s->"Survey · "+s.distanceBand()+" blocks · "+s.direction()+" · "+s.strength()+" signal")
                .orElse("Survey · Signal outside range.");
        String rank=ModList.get().isLoaded("hunter_society")?DeviceSociety.publicGateEstimate(viewer,gate):"rank unmeasured";
        return DeviceReadings.gateSignal(gate.getX()-viewer.getX(),gate.getY()-viewer.getY(),gate.getZ()-viewer.getZ())
                .map(s->"Gate detector · "+s.strength()+" signal · "+s.distance()+" blocks "+s.direction()+" · "+rank)
                .orElse("Gate detector · Signal outside range.");
    }
}
