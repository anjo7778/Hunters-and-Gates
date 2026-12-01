package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.EyeAnchor;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.GAME,value=Dist.CLIENT)
public final class EyePlacementCommands {
    private EyePlacementCommands(){}
    @SubscribeEvent public static void register(RegisterClientCommandsEvent event){
        // Build the command tree explicitly rather than deeply nested parentheses.
        var size=Commands.argument("size",DoubleArgumentType.doubleArg(.35,1.6))
                .executes(ctx->save(new EyeAnchor(DoubleArgumentType.getDouble(ctx,"x"),
                        DoubleArgumentType.getDouble(ctx,"y"),DoubleArgumentType.getDouble(ctx,"size"))));
        var y=Commands.argument("y",DoubleArgumentType.doubleArg(.1,.9)).then(size);
        var x=Commands.argument("x",DoubleArgumentType.doubleArg(.1,.9)).then(y);
        var set=Commands.literal("set").then(x);
        var root=Commands.literal("huntereye")
                .executes(ctx->feedback("Eye placement: "+ClientEyePlacement.current().encode()
                        +". /huntereye set <x> <y> <size> (face fractions 0.1–0.9, size 0.35–1.6), or reset.",true))
                .then(Commands.literal("reset").executes(ctx->save(EyeAnchor.DEFAULT)))
                .then(set);
        event.getDispatcher().register(root);
    }
    private static int save(EyeAnchor value){
        try{
            return ClientEyePlacement.set(value)?feedback("Eye placement saved: "+value.encode(),true)
                    :feedback("Unable to save eye placement.",false);
        }catch(IllegalArgumentException invalid){return feedback(invalid.getMessage(),false);}
    }
    private static int feedback(String text,boolean success){
        if(Minecraft.getInstance().player!=null)
            Minecraft.getInstance().player.displayClientMessage(Component.literal(text),false);
        return success?1:0;
    }
}
