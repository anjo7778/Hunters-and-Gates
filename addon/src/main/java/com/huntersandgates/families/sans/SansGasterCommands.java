package com.huntersandgates.families.sans;
import com.huntersandgates.HuntersGates;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansGasterCommands {
    private SansGasterCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        var root=Commands.literal("huntersans");var blasters=Commands.literal("blasters");
        blasters.then(Commands.literal("volley").executes(c->{
            var p=c.getSource().getPlayerOrException();boolean changed=p.serverLevel().getEntitiesOfClass(SansGasterController.class,p.getBoundingBox().inflate(6),s->s.ownedBy(p))
                    .stream().anyMatch(s->s.volley(p));
            if(!changed)c.getSource().sendFailure(Component.literal("A funded Constellation, observed hostile, safe muzzle and ready affordable volley are required."));return changed?1:0;
        }));
        blasters.then(Commands.literal("dismiss").executes(c->{var p=c.getSource().getPlayerOrException();var sources=p.serverLevel().getEntitiesOfClass(SansGasterController.class,p.getBoundingBox().inflate(6),s->s.ownedBy(p));sources.forEach(SansGasterController::discard);return sources.size();}));
        var offense=Commands.literal("offense");
        for(boolean enabled:new boolean[]{true,false})offense.then(Commands.literal(enabled?"on":"off").executes(c->{
            var p=c.getSource().getPlayerOrException();boolean changed=SansAutomaticControls.configure(p,null,enabled);
            if(changed)c.getSource().sendSuccess(()->Component.literal("Independent paid blaster offense "+(enabled?"enabled":"disabled")+"."),false);return changed?1:0;
        }));
        blasters.then(offense);root.then(blasters);
        root.then(Commands.literal("reserve").then(Commands.argument("percent",IntegerArgumentType.integer(0,90)).executes(c->{
            int reserve=IntegerArgumentType.getInteger(c,"percent");boolean changed=SansAutomaticControls.configure(c.getSource().getPlayerOrException(),reserve,null);
            if(changed)c.getSource().sendSuccess(()->Component.literal("New automatic actions preserve "+reserve+"% native mana."),false);return changed?1:0;
        })));
        event.getDispatcher().register(root);
    }
}
