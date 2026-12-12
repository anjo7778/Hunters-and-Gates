package com.huntersandgates.command;

import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.families.fire.PowerFieldEntity;
import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.PowerPreferences;
import com.huntersandgates.progression.PowerProgression;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** A genuine earned job may stop its own retained autonomous constructs. */
final class PowerControlCommands {
    private PowerControlCommands(){}

    static LiteralArgumentBuilder<CommandSourceStack> tree(){
        return Commands.literal("automation")
                .requires(source->source.getEntity() instanceof ServerPlayer player&&!families(player).isEmpty())
                .then(Commands.argument("family",StringArgumentType.word())
                        .suggests((context,builder)->SharedSuggestionProvider.suggest(
                                families(context.getSource().getPlayerOrException()),builder))
                        .then(Commands.literal("dismiss").executes(context->dismiss(
                                context.getSource(),context.getSource().getPlayerOrException(),
                                StringArgumentType.getString(context,"family")))));
    }

    private static Set<String> families(ServerPlayer player){
        if(!PowerPolicyServer.healthy(player.server))return Set.of();
        // PowerProgression requires the real native job and claim. Archived
        // family tags cannot reopen this command for an ordinary class hunter.
        return PowerProgression.get(player).map(portfolio->portfolio.families().keySet().stream()
                .filter(id->PowerPreferences.features(id).contains("dismiss"))
                // Adopted Judgment owns modern input controls, not this retired
                // Sans automation route. Other earned jobs retain their owners.
                .filter(id->!id.equals("sans")||PowerPolicyServer.sansRangedVersion(player.server)==0)
                .collect(Collectors.toUnmodifiableSet())).orElse(Set.of());
    }

    private static int dismiss(CommandSourceStack source,ServerPlayer actor,String family){
        if(!families(actor).contains(family)||PowerPreferences.controls(actor,family).isEmpty()){
            source.sendFailure(Component.literal("That earned job has no retained autonomous controls."));return 0;
        }
        var controllers=actor.serverLevel().getEntitiesOfClass(PowerFormationEntity.class,actor.getBoundingBox().inflate(128),
                e->e.ownedBy(actor)&&e.family().equals(family)&&e.isAutonomous());controllers.forEach(PowerFormationEntity::discard);
        var fields=actor.serverLevel().getEntitiesOfClass(PowerFieldEntity.class,actor.getBoundingBox().inflate(128),
                e->e.ownedBy(actor)&&e.family().equals(family)&&e.mode().equals("primordial"));fields.forEach(PowerFieldEntity::discard);
        var armaments=actor.serverLevel().getEntitiesOfClass(PowerArmamentEntity.class,actor.getBoundingBox().inflate(128),
                e->e.ownedBy(actor)&&e.family().equals(family)&&e.autonomous());armaments.forEach(PowerArmamentEntity::discard);
        int count=controllers.size()+fields.size()+armaments.size();
        source.sendSuccess(()->Component.literal("Dismissed "+count+" autonomous controller(s)."),false);return count;
    }
}
