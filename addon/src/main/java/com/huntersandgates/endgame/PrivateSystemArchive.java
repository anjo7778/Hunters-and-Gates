package com.huntersandgates.endgame;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;

/** Player-only private view, gated by the existing native System capability.
 * Records participation in a witnessed clear, not individual kills or a new XP award. */
public final class PrivateSystemArchive {
    private static final int PAGE_SIZE=8;
    private static final String INSTANCE="slr_dungeon_instance";
    private PrivateSystemArchive(){}
    static boolean eligible(ServerPlayer player){
        return player!=null&&player.getServer()!=null&&player.getServer().isSameThread()
            &&player.isAlive()&&!player.isRemoved()&&!player.isSpectator()&&!player.getAbilities().instabuild
            &&NativeHunterAccess.isAwakened(player)&&NativeHunterAccess.isSystemPlayer(player)
            &&!TournamentService.protectedEntity(player)&&!TournamentSuppression.limited(player);
    }
    /** Only this actual player is a query subject. No UUID/target argument is exposed to the command. */
    public static Optional<List<SystemArchiveLedger.Entry>> ownEntries(ServerPlayer player){
        if(!eligible(player))return Optional.empty();
        var ledger=SystemArchiveLedger.get(player.getServer());
        return ledger.healthy()?Optional.of(ledger.own(player.getUUID())):Optional.empty();
    }
    public static Optional<List<com.huntersandgates.equipment.MaterialAssay.Discovery>> ownResearch(ServerPlayer player){
        if(!eligible(player))return Optional.empty();
        var ledger=SystemArchiveLedger.get(player.getServer());
        return ledger.healthy()?Optional.of(ledger.ownResearch(player.getUUID())):Optional.empty();
    }
    public static boolean observe(ServerPlayer player){
        if(!eligible(player))return false;
        ServerLevel level=player.serverLevel();
        if(PrivateSanctuary.isSanctuary(level)||level.dimension().equals(Level.OVERWORLD)||level.dimension().equals(Level.NETHER)
                ||level.dimension().equals(Level.END))return false;
        final UUID id;
        try{id=UUID.fromString(player.getPersistentData().getString(INSTANCE));}
        catch(IllegalArgumentException invalid){return false;}
        var instance=DungeonInstanceSavedData.get(level).getInstance(id).orElse(null);
        if(instance==null||!instance.completed()||!instance.dimension().equals(level.dimension())
                ||!instance.participants().contains(player.getUUID())||instance.rooms().isEmpty()
                ||instance.rooms().size()>256
                ||instance.rooms().stream().noneMatch(room->room.bounds().contains(player.blockPosition()))
                ||level.getChunkSource().getChunkNow(player.blockPosition().getX()>>4,player.blockPosition().getZ()>>4)==null
                ||instance.encounters().size()>SystemArchiveLedger.MAX_ENCOUNTERS)return false;
        var ledger=SystemArchiveLedger.get(player.getServer());
        if(!ledger.healthy()||ledger.contains(player.getUUID(),id))return false;
        int completed=0,bosses=0;
        for(var encounter:instance.encounters())if(encounter.completed()){
            completed++;if(encounter.boss())bosses++;
        }
        if(bosses<1||instance.effectiveLevel()<1)return false;
        var entry=new SystemArchiveLedger.Entry(id,instance.dungeonId().toString(),level.dimension().location().toString(),
            instance.effectiveLevel(),completed,bosses,player.getServer().overworld().getGameTime());
        boolean added=ledger.append(player.getUUID(),entry);
        if(added)PrivateSystemObjectives.observeHiddenCompletion(player);
        return added;
    }
    /** Native completion callback plus low-frequency fallback for a player still in the cleared room. */
    public static void afterNativeDeath(net.minecraft.world.entity.LivingEntity mob){
        if(!(mob.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!mob.isDeadOrDying())return;
        String instance=mob.getPersistentData().getString(INSTANCE);
        if(instance.isBlank())return;
        for(var player:level.players().stream().filter(p->instance.equals(p.getPersistentData().getString(INSTANCE)))
                .limit(64).toList())observe(player);
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(event.getEntity() instanceof ServerPlayer player&&Math.floorMod((long)player.tickCount+player.getId(),20)==0){
            observe(player);
            PrivateSystemObjectives.observeHiddenCompletion(player);
        }
    }
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("huntersystem")
            .then(Commands.literal("vault").executes(c->PrivateSystemVault.open(c.getSource().getPlayerOrException())?1:0))
            .then(PrivateSystemObjectives.commands())
            .then(PrivateSanctuary.commands())
            .then(Commands.literal("archive")
                .executes(c->show(c.getSource().getPlayerOrException(),1))
                .then(Commands.literal("research").executes(c->PrivateMaterialResearch.showArchive(c.getSource().getPlayerOrException())))
                .then(Commands.argument("page",IntegerArgumentType.integer(1,SystemArchiveLedger.MAX_PER_PLAYER/PAGE_SIZE))
                    .executes(c->show(c.getSource().getPlayerOrException(),IntegerArgumentType.getInteger(c,"page"))))));
    }
    private static int show(ServerPlayer player,int page){
        var result=ownEntries(player);
        if(result.isEmpty()){
            player.sendSystemMessage(Component.literal("Private System archive unavailable. Unlock the native System and return to active survival play."));
            return 0;
        }
        var entries=result.orElseThrow();
        int pages=Math.max(1,(entries.size()+PAGE_SIZE-1)/PAGE_SIZE);
        if(page>pages){
            player.sendSystemMessage(Component.literal("No archive page "+page+". Available pages: 1–"+pages+"."));
            return 0;
        }
        player.sendSystemMessage(Component.literal("[System] Private encounter archive • "+entries.size()+"/"+SystemArchiveLedger.MAX_PER_PLAYER
                +" recorded gate clears • Page "+page+"/"+pages));
        if(entries.isEmpty())player.sendSystemMessage(Component.literal("No completed native dungeon has been observed for you yet."));
        for(var entry:entries.subList((page-1)*PAGE_SIZE,Math.min(page*PAGE_SIZE,entries.size())))
            player.sendSystemMessage(Component.literal(entry.dungeon()+" | Native dungeon level "+entry.effectiveLevel()
                +" | Encounters "+entry.completedEncounters()+" | Boss encounters "+entry.completedBosses()
                +" | Observed world day "+entry.observedAt()/24000));
        if(page<pages)player.sendSystemMessage(Component.literal("Next page: /huntersystem archive "+(page+1)));
        return 1;
    }
}
