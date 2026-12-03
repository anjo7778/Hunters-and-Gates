package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerFormationEntity;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Original native root buttons still cast; these commands select future profiles or control a paid source. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansRefinementCommands {
    private SansRefinementCommands(){}
    private static List<PowerFormationEntity> sources(ServerPlayer owner,SansSustainedProfiles.Mode mode){
        return owner.serverLevel().getEntitiesOfClass(PowerFormationEntity.class,owner.getBoundingBox().inflate(8),source->source.ownedBy(owner)&&source.refinementMode()==mode);
    }
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        var refinements=Commands.literal("refinement");
        refinements.then(Commands.literal("release").executes(context->{
            var owner=context.getSource().getPlayerOrException();int released=0;
            for(var source:owner.serverLevel().getEntitiesOfClass(PowerFormationEntity.class,owner.getBoundingBox().inflate(8),
                    value->value.ownedBy(owner)&&value.refinementMode()!=SansSustainedProfiles.Mode.NONE))
                if(source.releaseRefinement(owner))released++;
            int count=released;context.getSource().sendSuccess(()->Component.literal("Release requested for "+count+" owned refinement source(s). Committed stances finish their native safe exit."),false);
            return released;
        }));
        for(var mode:SansSustainedProfiles.Mode.values())if(mode!=SansSustainedProfiles.Mode.NONE){
            var branch=Commands.literal(mode.id());
            for(boolean enabled:new boolean[]{true,false})branch.then(Commands.literal(enabled?"on":"off").executes(context->{
                var owner=context.getSource().getPlayerOrException();boolean selected=SansSustainedProfiles.select(owner,mode,enabled);
                if(selected)context.getSource().sendSuccess(()->Component.literal("Future "+mode.root+" casts use the "+(enabled?mode.id():"original finite")+" profile."),false);
                else context.getSource().sendFailure(Component.literal("This refinement requires its original learned skill and separate earned qualification."));
                return selected?1:0;
            }));
            branch.then(Commands.literal("release").executes(context->{var owner=context.getSource().getPlayerOrException();return sources(owner,mode).stream().anyMatch(source->source.releaseRefinement(owner))?1:0;}));
            if(mode==SansSustainedProfiles.Mode.ORBIT||mode==SansSustainedProfiles.Mode.LEGION||mode==SansSustainedProfiles.Mode.BONE_BARRAGE)
                branch.then(Commands.literal("volley").executes(context->{var owner=context.getSource().getPlayerOrException();return sources(owner,mode).stream().anyMatch(source->source.refinementVolley(owner))?1:0;}));
            refinements.then(branch);
        }
        var bones=Commands.literal("bones");var offense=Commands.literal("offense");
        for(boolean enabled:new boolean[]{true,false})offense.then(Commands.literal(enabled?"on":"off").executes(context->SansAutomaticControls.configureBones(context.getSource().getPlayerOrException(),enabled)?1:0));
        event.getDispatcher().register(Commands.literal("huntersans").then(refinements).then(bones.then(offense)));
    }
}
