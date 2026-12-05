package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.VisualQuality;
import com.huntersandgates.appearance.CombatFeedbackSettings;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/** Local detail selection is available for every power family, including before awakening. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.GAME,value=Dist.CLIENT)
public final class VisualQualityCommands {
    private VisualQualityCommands() {}
    @SubscribeEvent public static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("huntervisuals")
                .executes(ctx->feedback("Effect quality: "+ClientVisualSettings.quality().label()
                        +". Clash camera shake: "+ClientCombatFeedback.settings().shakePercent()+"%; impact frames: "
                        +ClientCombatFeedback.settings().impactPercent()+"%. Use /huntervisuals quality <low|balanced|high|cinematic>, "
                        +"shake <0–100>, impact <0–100>, or feedback off.",true))
                .then(Commands.literal("feedback").then(Commands.literal("off").executes(ctx->setFeedback(CombatFeedbackSettings.OFF))))
                .then(Commands.literal("shake").then(Commands.argument("percent",IntegerArgumentType.integer(0,100))
                        .executes(ctx->setFeedback(new CombatFeedbackSettings(IntegerArgumentType.getInteger(ctx,"percent"),ClientCombatFeedback.settings().impactPercent())))))
                .then(Commands.literal("impact").then(Commands.argument("percent",IntegerArgumentType.integer(0,100))
                        .executes(ctx->setFeedback(new CombatFeedbackSettings(ClientCombatFeedback.settings().shakePercent(),IntegerArgumentType.getInteger(ctx,"percent"))))))
                .then(Commands.literal("quality").then(Commands.argument("preset",StringArgumentType.word())
                        .suggests((ctx,builder)->SharedSuggestionProvider.suggest(
                                Arrays.stream(VisualQuality.values()).map(VisualQuality::id),builder))
                        .executes(ctx->{
                            try {
                                VisualQuality next=VisualQuality.fromId(StringArgumentType.getString(ctx,"preset"));
                                if(!ClientVisualSettings.set(next))return feedback("Unable to save local visual setting.",false);
                                return feedback("Effect quality: "+next.label()+" (shared renderer only).",true);
                            } catch(IllegalArgumentException invalid) {return feedback(invalid.getMessage(),false);}
                        }))));
    }
    private static int setFeedback(CombatFeedbackSettings next) {
        if (!ClientCombatFeedback.settings(next)) return feedback("Combat feedback changed for this session, but the local preference could not be saved.",false);
        return feedback("Clash camera shake: "+next.shakePercent()+"%; impact frames: "+next.impactPercent()+"%.",true);
    }
    private static int feedback(String message,boolean success) {
        if(Minecraft.getInstance().player!=null)
            Minecraft.getInstance().player.displayClientMessage(Component.literal(message),false);
        return success?1:0;
    }
}
