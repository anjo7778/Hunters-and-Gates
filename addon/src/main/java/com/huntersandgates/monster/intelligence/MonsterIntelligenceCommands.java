package com.huntersandgates.monster.intelligence;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.Comparator;
import java.util.Locale;
import net.minecraft.commands.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** World-owner configuration and explicitly private diagnostics; no progression or combat mutation commands. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class MonsterIntelligenceCommands {
    private MonsterIntelligenceCommands() {}
    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        var root=Commands.literal("hunterintelligence").requires(MonsterIntelligenceCommands::owner)
                .executes(context->status(context.getSource()));
        root.then(Commands.literal("status").executes(context->status(context.getSource())));
        root.then(Commands.literal("enabled").then(Commands.argument("value",BoolArgumentType.bool()).executes(context->{
            var data=editable(context.getSource());if(data==null)return 0;
            data.enabled(BoolArgumentType.getBool(context,"value"));return status(context.getSource());
        })));
        var sophistication=Commands.literal("sophistication");
        for(var value:IntelligenceSettings.Sophistication.values())sophistication.then(Commands.literal(value.name().toLowerCase(Locale.ROOT)).executes(context->{
            var data=editable(context.getSource());if(data==null)return 0;data.settings(data.settings().withSophistication(value));return status(context.getSource());
        }));
        root.then(sophistication);
        var retention=Commands.literal("memory");
        for(var value:IntelligenceSettings.Retention.values())retention.then(Commands.literal(value.name().toLowerCase(Locale.ROOT)).executes(context->{
            var data=editable(context.getSource());if(data==null)return 0;data.settings(data.settings().withRetention(value));return status(context.getSource());
        }));
        root.then(retention);
        root.then(Commands.literal("budget").then(Commands.argument("decisions",IntegerArgumentType.integer(1,128)).executes(context->{
            var data=editable(context.getSource());if(data==null)return 0;var s=data.settings();
            data.settings(new IntelligenceSettings(s.sophistication(),s.retention(),s.maxOpponents(),s.maxCuesPerOpponent(),s.maxReceipts(),
                    IntegerArgumentType.getInteger(context,"decisions"),s.decisionIntervalTicks(),s.maxMinds(),s.maxReports()));return status(context.getSource());
        })));
        root.then(Commands.literal("inspect").executes(context->{
            var source=context.getSource();var player=source.getPlayer();if(player==null)return 0;
            var mob=source.getLevel().getEntitiesOfClass(Mob.class,player.getBoundingBox().inflate(12),candidate->
                    candidate.isAlive()&&MonsterIntelligenceRuntime.supported(candidate)&&com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(player,candidate))
                    .stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
            if(mob==null){source.sendFailure(Component.literal("No visible supported monster within 12 blocks."));return 0;}
            var brain=MonsterIntelligenceRuntime.mind(mob).orElse(null);
            if(brain==null){source.sendFailure(Component.literal("Intelligence is disabled or its storage budget is full."));return 0;}
            String decision=MonsterIntelligenceRuntime.lastDecision(mob).map(d->d.action()+" ("+d.reason()+")").orElse("No observed decision yet");
            source.sendSuccess(()->Component.literal(mob.getName().getString()+": "+brain.traits().profile()+", "+brain.traits().personality()
                    +"; remembered opponents "+brain.opponentCount()+", observed experiences "+brain.learnedExposures()+"; "+decision),false);return 1;
        }));
        event.getDispatcher().register(root);
    }
    private static boolean owner(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer player?CountryServer.canEdit(player):source.hasPermission(4);
    }
    private static MonsterIntelligenceSavedData editable(CommandSourceStack source) {
        var data=MonsterIntelligenceRuntime.data(source.getLevel());
        if(!data.healthy(source.getServer().overworld().getSeed())) {
            source.sendFailure(Component.literal("The intelligence checkpoint is preserved read-only; native AI remains active."));return null;
        }
        return data;
    }
    private static int status(CommandSourceStack source) {
        var data=editable(source);if(data==null)return 0;var s=data.settings();var status=MonsterIntelligenceRuntime.diagnostics(source.getLevel());
        source.sendSuccess(()->Component.literal("Monster intelligence: "+(data.enabled()?"enabled":"disabled")+"; "+s.sophistication()
                +"; memory "+s.retention()+"; "+status.active()+" active / "+status.stored()+" remembered; "
                +status.lastDecisions()+" of "+s.decisionsPerTick()+" decisions last tick; "+status.bytes()+" saved cognition bytes; "
                +status.rejectedAdmissions()+" capacity rejections; last cognition update "
                +String.format(java.util.Locale.ROOT,"%.3f",status.lastNanos()/1_000_000.0)+" ms."),false);return 1;
    }
}
