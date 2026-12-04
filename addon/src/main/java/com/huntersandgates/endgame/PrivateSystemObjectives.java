package com.huntersandgates.endgame;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.monster.GateEmergencyAdvisory;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import static com.huntersandgates.endgame.SystemObjectiveState.*;

/** Optional private tasks sourced only from observed native events. Completion is
 * a journal achievement, not another reward or native SLR quest/progression engine. */
public final class PrivateSystemObjectives {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS=
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,HuntersGates.ID);
    public static final Supplier<AttachmentType<CompoundTag>> DATA=ATTACHMENTS.register("private_system_objectives",
        ()->AttachmentType.builder(() -> new CompoundTag()).serialize(CompoundTag.CODEC).copyOnDeath().build());
    private static final String HIDDEN_DUNGEON="huntersgates:buried_annex";
    private PrivateSystemObjectives(){}
    private static long now(ServerPlayer player){return player.getServer().overworld().getGameTime();}
    public static Optional<SystemObjectiveState> own(ServerPlayer player){
        if(!PrivateSystemArchive.eligible(player))return Optional.empty();
        return player.hasData(DATA)?SystemObjectiveState.load(player.getUUID(),player.getData(DATA))
            :Optional.of(new SystemObjectiveState());
    }
    private static void save(ServerPlayer player,SystemObjectiveState state){
        player.setData(DATA,state.save(player.getUUID()));
    }
    private static Optional<Key> hiddenOffer(ServerPlayer player){
        var level=player.serverLevel();
        if(level.dimension().equals(Level.OVERWORLD)||level.dimension().equals(Level.NETHER)
                ||level.dimension().equals(Level.END))return Optional.empty();
        try{
            UUID id=UUID.fromString(player.getPersistentData().getString("slr_dungeon_instance"));
            var instance=DungeonInstanceSavedData.get(level).getInstance(id).orElse(null);
            if(instance==null||instance.completed()||!HIDDEN_DUNGEON.equals(instance.dungeonId().toString())
                    ||!instance.dimension().equals(level.dimension())||!instance.participants().contains(player.getUUID())
                    ||instance.rooms().size()!=1
                    ||!instance.rooms().getFirst().bounds().contains(player.blockPosition())
                    ||level.getChunkSource().getChunkNow(player.blockPosition().getX()>>4,player.blockPosition().getZ()>>4)==null
                    ||instance.encounter("r0:outer:warden").filter(e->e.boss()&&e.completed()).isEmpty()
                    ||instance.encounter("r0:inner:keeper").filter(e->e.boss()&&!e.completed()).isEmpty())
                return Optional.empty();
            // No ahead-of-time revelation: require the physical authored seal to be open.
            var room=instance.rooms().getFirst();
            if(!HIDDEN_DUNGEON.equals(room.structureId().toString())
                    ||room.rotation()!=net.minecraft.world.level.block.Rotation.NONE
                    ||room.bounds().sizeX()!=29||room.bounds().sizeY()!=9||room.bounds().sizeZ()!=47)return Optional.empty();
            for(int x=13;x<=15;x++)for(int y=1;y<=4;y++){
                var cell=room.bounds().min().offset(x,y,19);
                if(level.getChunkSource().getChunkNow(cell.getX()>>4,cell.getZ()>>4)==null
                    ||!level.getBlockState(cell).isAir())return Optional.empty();
            }
            return Optional.of(new Key(Kind.HIDDEN,id,0));
        }catch(IllegalArgumentException invalid){return Optional.empty();}
    }
    private static Optional<Key> emergencyOffer(ServerPlayer player){
        if(!ModList.get().isLoaded("hunter_society")||!player.serverLevel().dimension().equals(Level.OVERWORLD))
            return Optional.empty();
        var saved=MonsterSocietyServer.existingData(player.getServer());
        if(saved==null)return Optional.empty();
        var state=saved.state();
        return GateEmergencyAdvisory.nearest(GateEmergencyAdvisory.activeReports(state),player.getX(),player.getZ(),GateEmergencyAdvisory.RADIUS)
            .filter(r->state.disasters().incident(r.id()).filter(i->i.detected()&&i.tracked()>0).isPresent())
            .map(r->new Key(Kind.EMERGENCY,r.id(),r.episode()));
    }
    private static Optional<Key> offer(ServerPlayer player,Kind kind){
        return kind==Kind.HIDDEN?hiddenOffer(player):emergencyOffer(player);
    }
    public static boolean accept(ServerPlayer player,Kind kind){
        var state=own(player).orElse(null);
        if(state==null||kind==null)return false;
        var key=offer(player,kind).orElse(null);
        if(key==null)return false;
        var next=state.accept(key,now(player)).orElse(null);
        if(next==null)return false;
        save(player,next);
        player.sendSystemMessage(Component.literal("[System] Optional objective accepted: "+title(kind)));
        return true;
    }
    private static boolean finish(ServerPlayer player,SystemObjectiveState state,Key key,Status status){
        var next=state.finish(key,status,now(player)).orElse(null);
        if(next==null)return false;
        save(player,next);
        player.sendSystemMessage(Component.literal("[System] "+title(key.kind())+" — "+status.name().toLowerCase(Locale.ROOT)));
        return true;
    }
    public static boolean abandon(ServerPlayer player,Kind kind){
        var state=own(player).orElse(null);
        var active=state==null?null:state.active(kind).orElse(null);
        return active!=null&&finish(player,state,active.key(),Status.ABANDONED);
    }
    /** Observe the same actual native archive record; never credit an unobserved or earlier clear. */
    static void observeHiddenCompletion(ServerPlayer player){
        if(!player.hasData(DATA))return;
        var state=own(player).orElse(null);
        var active=state==null?null:state.active(Kind.HIDDEN).orElse(null);
        if(active==null)return;
        var archive=PrivateSystemArchive.ownEntries(player).orElse(List.of());
        if(archive.stream().anyMatch(e->e.instance().equals(active.key().target())
                &&HIDDEN_DUNGEON.equals(e.dungeon())&&e.completedBosses()>=2&&e.observedAt()>=active.acceptedAt()))
            finish(player,state,active.key(),Status.COMPLETED);
    }
    /** Called by the existing native bridge only after a new tracked-to-dead transition
     * with final actual player attribution, not on a generic or cancelled death. */
    public static void confirmEscape(ServerPlayer player,UUID incident,int episode,UUID creature){
        if(!ModList.get().isLoaded("hunter_society")||incident==null||creature==null||episode<0)return;
        var state=own(player).orElse(null);
        var active=state==null?null:state.active(Kind.EMERGENCY).orElse(null);
        if(active==null||!player.serverLevel().dimension().equals(Level.OVERWORLD)
                ||!active.key().equals(new Key(Kind.EMERGENCY,incident,episode)))return;
        var saved=MonsterSocietyServer.existingData(player.getServer());
        var current=saved==null?null:saved.state().disasters().incident(incident).orElse(null);
        if(current!=null&&current.detected()&&current.civilEpisode()==episode
                &&current.members().stream().anyMatch(m->m.id().equals(creature)&&m.status()==MonsterDisasters.MemberStatus.DEAD))
            finish(player,state,active.key(),Status.COMPLETED);
    }
    private static String title(Kind kind){
        return kind==Kind.HIDDEN?"Beyond the fallen seal":"Emergency response — defeat one tracked escaped monster";
    }
    static LiteralArgumentBuilder<CommandSourceStack> commands(){
        var root=Commands.literal("objectives").executes(c->show(c.getSource().getPlayerOrException()));
        var accept=Commands.literal("accept");var abandon=Commands.literal("abandon");
        for(var kind:Kind.values()){
            String name=kind.name().toLowerCase(Locale.ROOT);
            accept.then(Commands.literal(name).executes(c->action(c.getSource().getPlayerOrException(),kind,true)));
            abandon.then(Commands.literal(name).executes(c->action(c.getSource().getPlayerOrException(),kind,false)));
        }
        return root.then(accept).then(abandon);
    }
    private static int action(ServerPlayer player,Kind kind,boolean accepting){
        boolean ok=accepting?accept(player,kind):abandon(player,kind);
        if(!ok)player.sendSystemMessage(Component.literal("[System] Objective unavailable or already recorded."));
        return ok?1:0;
    }
    private static int show(ServerPlayer player){
        observeHiddenCompletion(player);
        var state=own(player).orElse(null);
        if(state==null){
            player.sendSystemMessage(Component.literal("[System] Private objectives unavailable."));return 0;
        }
        player.sendSystemMessage(Component.literal("[System] Optional objectives • "+state.entries().size()+"/"+MAX_ENTRIES+" history"));
        for(var kind:Kind.values()){
            var active=state.active(kind).orElse(null);
            if(active!=null)player.sendSystemMessage(Component.literal(title(kind)+" — active; /huntersystem objectives abandon "+kind.name().toLowerCase(Locale.ROOT)));
            else if(offer(player,kind).filter(state::canAccept).isPresent())
                player.sendSystemMessage(Component.literal(title(kind)+" — available; /huntersystem objectives accept "+kind.name().toLowerCase(Locale.ROOT)));
        }
        state.entries().stream().filter(e->e.status()!=Status.ACTIVE)
            .sorted(Comparator.comparingLong(Entry::finishedAt).reversed()).limit(8).forEach(e->
                player.sendSystemMessage(Component.literal(title(e.key().kind())+" — "+e.status().name().toLowerCase(Locale.ROOT))));
        return 1;
    }
}
