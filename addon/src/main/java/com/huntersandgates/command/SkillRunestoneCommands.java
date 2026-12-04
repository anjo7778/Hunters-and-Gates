package com.huntersandgates.command;

import com.huntersandgates.equipment.SkillRunestoneContent;
import com.huntersandgates.integration.NativeHunterAccess;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Ordinary awakened hunters can equip a genuinely learned technique without requiring the System UI. */
public final class SkillRunestoneCommands{
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("hgtechnique")
            .executes(c->{var player=c.getSource().getPlayerOrException();
                for(var d:SkillRunestoneContent.all())if(NativeHunterAccess.hasLearned(player,d.name()))
                    c.getSource().sendSuccess(()->Component.literal(d.id()+" — "+d.name()),false);
                return 1;})
            .then(Commands.literal("equip").then(Commands.argument("slot",IntegerArgumentType.integer(1,NativeHunterAccess.SKILL_SLOTS))
                .then(Commands.argument("id",StringArgumentType.word())
                    .suggests((c,b)->SharedSuggestionProvider.suggest(SkillRunestoneContent.all().stream().map(SkillRunestoneContent.Definition::id),b))
                    .executes(c->{var player=c.getSource().getPlayerOrException();var d=SkillRunestoneContent.find(StringArgumentType.getString(c,"id")).orElse(null);
                        if(!SkillRunestoneContent.mayEquip(player,d)||!NativeHunterAccess.equip(player,d.name(),IntegerArgumentType.getInteger(c,"slot"))){
                            c.getSource().sendFailure(Component.literal("Learn the technique and its preceding grades first."));return 0;}
                        c.getSource().sendSuccess(()->Component.literal(d.name()+" equipped in native slot."),false);return 1;})))));
    }
    private SkillRunestoneCommands(){}
}
