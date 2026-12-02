package com.huntersandgates.families.sans;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Locale;
import java.util.function.UnaryOperator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static com.huntersandgates.families.sans.ColossusRenewal.*;

/** Survival owner-only settings; no command creates a summon or grants mana. */
public final class ColossusRenewalCommands {
    private ColossusRenewalCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        var command=Commands.literal("huntercolossus").executes(c->status(c.getSource()));
        command.then(Commands.literal("status").executes(c->status(c.getSource())));
        command.then(Commands.literal("repair").then(Commands.argument("enabled",BoolArgumentType.bool()).executes(c->
                edit(c.getSource(),s->new Settings(BoolArgumentType.getBool(c,"enabled"),s.rebuild(),s.reserve(),s.priority(),s.beam())))));
        command.then(Commands.literal("reconstruct").then(Commands.argument("enabled",BoolArgumentType.bool()).executes(c->
                edit(c.getSource(),s->new Settings(s.repair(),BoolArgumentType.getBool(c,"enabled"),s.reserve(),s.priority(),s.beam())))));
        command.then(Commands.literal("reserve").then(Commands.argument("percent",IntegerArgumentType.integer(0,90)).executes(c->
                edit(c.getSource(),s->new Settings(s.repair(),s.rebuild(),IntegerArgumentType.getInteger(c,"percent"),s.priority(),s.beam())))));
        command.then(Commands.literal("priority").then(Commands.argument("mode",StringArgumentType.word())
                .suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(new String[]{"low","normal","high"},b))
                .executes(c->edit(c.getSource(),s->new Settings(s.repair(),s.rebuild(),s.reserve(),
                        Priority.valueOf(StringArgumentType.getString(c,"mode").toUpperCase(Locale.ROOT)),s.beam())))));
        command.then(Commands.literal("beam").then(Commands.argument("mode",StringArgumentType.word())
                .suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(new String[]{"automatic","manual","disabled"},b))
                .executes(c->edit(c.getSource(),s->new Settings(s.repair(),s.rebuild(),s.reserve(),s.priority(),
                        Beam.valueOf(StringArgumentType.getString(c,"mode").toUpperCase(Locale.ROOT)))))));
        event.getDispatcher().register(command);
    }
    private static int status(CommandSourceStack source)throws CommandSyntaxException{
        var owner=source.getPlayerOrException();
        if(!PowerCombat.eligible(owner,PowerFamily.SANS)){source.sendFailure(Component.literal("An awakened Sans owner is required."));return 0;}
        var result=ColossusRecoveryStore.settings(owner);
        if(result.isEmpty()){source.sendFailure(Component.literal("Unknown saved settings; original preserved."));return 0;}
        var s=result.get();source.sendSuccess(()->Component.literal("Colossus: repair="+s.repair()+"; reconstruct="+s.rebuild()
                +"; reserve="+s.reserve()+"%; priority="+s.priority()+"; beam="+s.beam()),false);return 1;
    }
    private static int edit(CommandSourceStack source,UnaryOperator<Settings> update)throws CommandSyntaxException{
        var owner=source.getPlayerOrException();
        try{if(ColossusRecoveryStore.configure(owner,update))return status(source);}
        catch(IllegalArgumentException invalid){source.sendFailure(Component.literal("Invalid Colossus setting."));return 0;}
        source.sendFailure(Component.literal("Sans ownership and recognized settings are required."));return 0;
    }
}
