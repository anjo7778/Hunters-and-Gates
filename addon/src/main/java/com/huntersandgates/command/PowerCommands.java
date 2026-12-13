package com.huntersandgates.command;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.integration.EpicFightGuardBridge;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Class skill diagnostics; normal play uses the native assessment, class skills and hotbar. */
public final class PowerCommands {
    private PowerCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        var root=event.getDispatcher().register(Commands.literal("hunterclasses")
                .executes(c->help(c.getSource()))
                .then(Commands.literal("help").executes(c->help(c.getSource())))
                .then(Commands.literal("status").executes(c->status(c.getSource())))
                .then(PowerControlCommands.tree())
                .then(Commands.literal("cast").then(Commands.argument("ability",StringArgumentType.word())
                        .suggests((c,b)->SharedSuggestionProvider.suggest(HunterClassAccess.skills(c.getSource().getPlayerOrException())
                                .stream().map(a->a.id()),b))
                        .executes(c->cast(c.getSource(),StringArgumentType.getString(c,"ability")))))
                .then(Commands.literal("equip").then(Commands.argument("slot",IntegerArgumentType.integer(1,16))
                        .then(Commands.argument("ability",StringArgumentType.word())
                                .suggests((c,b)->SharedSuggestionProvider.suggest(HunterClassAccess.skills(c.getSource().getPlayerOrException())
                                        .stream().map(a->a.id()),b))
                                .executes(c->{
                                    var player=c.getSource().getPlayerOrException();
                                    var ability=PowerAbilities.byId(StringArgumentType.getString(c,"ability"));
                                    if(ability==null||!PowerCombat.canUseAbility(player,ability.id()))
                                        return fail(c.getSource(),"That skill is not available to your native class.");
                                    int slot=IntegerArgumentType.getInteger(c,"slot");
                                    if(!NativeHunterAccess.equip(player,ability.name(),slot))
                                        return fail(c.getSource(),"Complete the native assessment and learn this class skill first.");
                                    return success(c.getSource(),ability.name()+" equipped in native slot "+slot+".");
                                })))));
        event.getDispatcher().register(Commands.literal("hunterpowers").executes(c->help(c.getSource())).redirect(root));
    }

    private static int help(CommandSourceStack source) {
        success(source,"Hunter classes: Tank, Fighter, Mage, Assassin, Ranger and Healer.");
        success(source,"Complete SLR's Hunter Rank Evaluator assessment. Your class determines your skills; rank is separate.");
        success(source,"Use native hunter combat controls and skill pages. /hunterclasses status shows your class, rank and slots.");
        success(source,"Use Toggle Combat Mode and the native equipped skill pages before casting with normal controls.");
        if(source.hasPermission(2))success(source,"Operator locator: /locate structure sololeveling:evaluator finds the native assessment building.");
        success(source,com.huntersandgates.release.Alpha1Profile.reducedRuntime()
                ?"Available class advancements keep the native Job Change quest and claim rules. View the release's available route in Hunters & Gates Settings."
                :"Rare class advancements keep the native Job Change quest and claim rules. Class advancement world rules are in Hunters & Gates Settings.");
        success(source,"/hunterclasses equip <1-16> <ability> changes a learned class-skill slot; /hunterclasses cast <ability> uses native payment and cooldowns.");
        return 1;
    }

    static String jobPhase(boolean dungeon,boolean advancement,boolean selection,boolean presentation,int points,int goal) {
        if (presentation) return "Job Change · Shadow presentation in progress.";
        if (selection) return "Job Change · Your job selection is ready.";
        if (advancement) return "Job Change · Advancement "+points+"/"+goal
                +". Only marked knights in this attempt count.";
        if (dungeon) return "Job Change · Defeat Igris to start earning advancement points.";
        return "";
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        var player=source.getPlayerOrException();
        success(source,"Awakened: "+(NativeHunterAccess.isAwakened(player)?"Yes":"No")
                +" | System unlocked: "+(NativeHunterAccess.isSystemPlayer(player)?"Yes":"No"));
        success(source,"Native class: "+HunterClassAccess.role(player).map(r->r.displayName())
                .orElseGet(()->NativeHunterAccess.hunterClass(player).toString())
                +" | Rank: "+NativeHunterAccess.rank(player));
        boolean advancement=JobChangeQuestManager.isAdvancementActive(player);
        String phase=jobPhase(JobChangeQuestManager.isDungeonActive(player),advancement,
                JobChangeQuestManager.isSelectionPending(player),JobChangeQuestManager.isShadowPresentation(player),
                advancement?JobChangeQuestManager.advancementPoints(player):0,
                advancement?JobChangeQuestManager.requiredPoints(player):0);
        if(!phase.isEmpty())success(source,phase);
        com.huntersandgates.classes.HunterAdvancements.definition(player)
                .ifPresent(job->success(source,"Class advancement: "+job.name()));
        success(source,"Mana: "+Math.round(NativeHunterAccess.mana(player))+"/"+Math.round(NativeHunterAccess.maxMana(player))
                +" | Skill page: "+NativeHunterAccess.skillPage(player));
        success(source,"Native combat mode: "+(NativeHunterAccess.isCombatMode(player)?"On":"Off"));
        if(!NativeHunterAccess.isAwakened(player))
            success(source,"Complete the native Hunter Rank Evaluator assessment first.");
        for(int slot=1;slot<=NativeHunterAccess.SKILL_SLOTS;slot++){
            String skill=NativeHunterAccess.equipped(player,slot);
            if(!skill.isBlank()&&!skill.equals("empty"))success(source,"Slot "+slot+": "+skill);
        }
        boolean unslotted=false;
        for(var ability:HunterClassAccess.skills(player)){
            if(!NativeHunterAccess.hasLearned(player,ability.name()))continue;
            var slots=new java.util.ArrayList<String>();
            for(int slot=1;slot<=NativeHunterAccess.SKILL_SLOTS;slot++)
                if(ability.name().equals(NativeHunterAccess.equipped(player,slot)))slots.add(Integer.toString(slot));
            if(slots.isEmpty())unslotted=true;
            long remaining=Math.max(0L,AbilityCooldowns.remainingTicks(player,HuntersGates.ID,ability.id()));
            success(source,ability.id()+" | Slots: "+(slots.isEmpty()?"Not equipped":String.join(", ",slots))
                    +" | Cooldown: "+((remaining+19)/20)+" s");
        }
        if(unslotted)success(source,"An ability has no slot. Choose it in the native skill pages or use /hunterclasses equip.");
        if(player.hasData(com.huntersandgates.power.PowerProfiles.FAMILY)){
            String raw=player.getData(com.huntersandgates.power.PowerProfiles.FAMILY);
            if(!raw.isBlank()&&(!raw.startsWith("1:")||com.huntersandgates.power.PowerFamily.fromId(raw.substring(2)).isEmpty()))
                success(source,"Unrecognized saved family (preserved) is archived; active skills follow the native class.");
        }
        return 1;
    }

    private static int cast(CommandSourceStack source,String id) throws CommandSyntaxException {
        var player=source.getPlayerOrException();
        if(!NativeHunterAccess.isAwakened(player))
            return fail(source,"Complete native awakening at the Hunter Rank Evaluator first.");
        var ability=PowerAbilities.byId(id);
        if(ability==null||!PowerCombat.canUseAbility(player,id)||!NativeHunterAccess.hasLearned(player,ability.name()))
            return fail(source,"That learned skill is not available to your native hunter class.");
        if(EpicFightGuardBridge.isActionLocked(player))return fail(source,"Finish your current combat action first.");
        if(AbilityCooldowns.isOnCooldown(player,HuntersGates.ID,id))return fail(source,"This class skill is still on cooldown.");
        int cost=com.huntersandgates.power.NativeCastCommits.previewPlayerMana(player,
                com.huntersandgates.platform.PowerCatalog.get().abilities().get(id));
        if(cost<0||!HunterMana.canAfford(player,cost))return fail(source,"Not enough native mana for this class skill.");
        // A handled registry invocation can still be a no-effect cast. Its
        // original target/resource pipeline owns feedback and actual payment.
        HunterAbilityRegistry.cast(player,ability.name());
        return 1;
    }

    private static int success(CommandSourceStack source,String text){source.sendSuccess(()->Component.literal(text),false);return 1;}
    private static int fail(CommandSourceStack source,String text){source.sendFailure(Component.literal(text));return 0;}
}
