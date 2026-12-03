package com.huntersandgates.test.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.huntersandgates.endgame.PrivateSanctuary;
import com.huntersandgates.endgame.SanctuaryLedger;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Read-only disposable-client diagnosis. Captured plot references never authorize anything. */
final class SanctuaryRejoinObserver {
    private static final int LIMIT=80,FIRST=8;
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private static volatile Map<String,Object> receipt=Map.of();
    private static Observation active;
    private SanctuaryRejoinObserver(){}
    static Map<String,Object> evidence(){return receipt;}

    static void arm(ServerPlayer original,SanctuaryLedger.Plot plot,CompoundTag checkpoint,Vec3 inside){
        if(active!=null)NeoForge.EVENT_BUS.unregister(active);
        active=new Observation(original,plot,checkpoint,inside);
        active.publish(false,null);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,PlayerTickEvent.Pre.class,active);
    }

    private static final class Observation implements Consumer<PlayerTickEvent.Pre>{
        final ServerPlayer original;
        final SanctuaryLedger.Plot plot;
        final CompoundTag checkpoint;
        final Vec3 inside;
        final BlockPos[] markers=new BlockPos[128];
        final Block[] expected=new Block[128];
        final List<ChunkPos> chunks=new ArrayList<>();
        final List<Map<String,Object>> rows=new ArrayList<>();
        Map<String,Object> previous=Map.of();
        ServerPlayer reopened;
        int observations;
        Observation(ServerPlayer original,SanctuaryLedger.Plot plot,CompoundTag checkpoint,Vec3 inside){
            this.original=original;this.plot=plot;this.checkpoint=checkpoint.copy();this.inside=inside;
            // Compute only coordinates/expected blocks while the old session is still open.
            // No world, SavedData or chunk lookup happens here.
            for(int bit=0;bit<128;bit++){
                long word=bit<64?plot.owner().getMostSignificantBits():plot.owner().getLeastSignificantBits();
                markers[bit]=new BlockPos(plot.x()-8+bit%16,61,plot.z()-4+bit/16);
                expected[bit]=((word>>>(bit%64))&1L)==0?Blocks.BLACK_CONCRETE:Blocks.WHITE_CONCRETE;
            }
            for(int x=(plot.x()-8)>>4;x<=(plot.x()+7)>>4;x++)
                for(int z=(plot.z()-4)>>4;z<=(plot.z()+3)>>4;z++)chunks.add(new ChunkPos(x,z));
        }
        @Override public void accept(PlayerTickEvent.Pre event){
            if(!(event.getEntity() instanceof ServerPlayer p)||p==original||!p.getUUID().equals(plot.owner())
                    ||p.getServer()==null||!p.getServer().isSameThread())return;
            if(reopened==null)reopened=p;
            if(p!=reopened||observations>=LIMIT)return;
            observations++;
            try{
                var state=read(p);
                boolean changed=!state.equals(previous);
                if(observations<=FIRST||changed||observations==LIMIT){
                    var row=new LinkedHashMap<String,Object>(state);
                    row.put("observation",observations);row.put("player_tick_count",p.tickCount);
                    row.put("tick_plus_entity_id_mod40",Math.floorMod((long)p.tickCount+p.getId(),40));
                    row.put("record_reason",observations<=FIRST?"first_ticks":changed?"state_change":"window_end");
                    rows.add(Map.copyOf(row));
                }
                previous=state;
                publish(observations==LIMIT,null);
                if(observations==LIMIT)finish();
            }catch(RuntimeException failure){
                String message=String.valueOf(failure.getMessage());
                publish(false,failure.getClass().getSimpleName()+": "+message.substring(0,Math.min(256,message.length())));
                finish(); // Stop only this observer; never alter the player or suppress a production guard.
            }
        }
        Map<String,Object> read(ServerPlayer p){
            var row=new LinkedHashMap<String,Object>();
            row.put("new_player_object",p!=original);row.put("new_server_object",p.getServer()!=original.getServer());
            row.put("actual_player_list_body",p.getServer().getPlayerList().getPlayer(plot.owner())==p);
            row.put("entity_id",p.getId());row.put("owner_uuid",p.getUUID().toString());
            row.put("dimension",p.serverLevel().dimension().location().toString());
            row.put("position",List.of(p.getX(),p.getY(),p.getZ()));
            row.put("distance_from_saved_inside_squared",p.position().distanceToSqr(inside));
            row.put("inside_original_plot",plot.contains(p.getX(),p.getY(),p.getZ()));
            row.put("alive",p.isAlive());row.put("removed",p.isRemoved());row.put("spectator",p.isSpectator());
            row.put("instabuild",p.getAbilities().instabuild);
            row.put("native_available",NativeHunterAccess.isAvailable(p));row.put("native_awakened",NativeHunterAccess.isAwakened(p));
            row.put("native_system",NativeHunterAccess.isSystemPlayer(p));row.put("native_level",NativeHunterAccess.level(p));
            // These queries inspect existing live maps/actor tags, without loading a saved ledger.
            row.put("tournament_protected",TournamentService.protectedEntity(p));
            row.put("tournament_limited",TournamentSuppression.limited(p));
            boolean present=p.hasData(PrivateSanctuary.RETURN);
            var saved=present?p.getData(PrivateSanctuary.RETURN):null;
            var point=PrivateSanctuary.ReturnPoint.load(saved,p.getUUID()).orElse(null);
            row.put("return_present",present);row.put("return_equals_disconnected",present&&checkpoint.equals(saved));
            row.put("return_schema_and_owner_valid",point!=null);
            row.put("return_original_plot",point!=null&&point.plot()==plot.index());
            var level=p.getServer().getLevel(PrivateSanctuary.DIMENSION);
            int loaded=0,checked=0,matching=0;
            var chunkRows=new ArrayList<Map<String,Object>>();
            for(var position:chunks){
                var chunk=level==null?null:level.getChunkSource().getChunkNow(position.x,position.z);
                int chunkChecked=0,chunkMatching=0;
                if(chunk!=null){
                    loaded++;
                    for(int bit=0;bit<128;bit++)if((markers[bit].getX()>>4)==position.x&&(markers[bit].getZ()>>4)==position.z){
                        chunkChecked++;
                        if(chunk.getBlockState(markers[bit]).is(expected[bit]))chunkMatching++;
                    }
                }
                checked+=chunkChecked;matching+=chunkMatching;
                chunkRows.add(Map.of("x",position.x,"z",position.z,"loaded",chunk!=null,
                    "checked_bits",chunkChecked,"matching_bits",chunkMatching,"mismatching_bits",chunkChecked-chunkMatching));
            }
            row.put("signature_level_present",level!=null);row.put("signature_expected_chunks",chunks.size());
            row.put("signature_loaded_chunks",loaded);row.put("signature_expected_bits",128);
            row.put("signature_loaded_bits",checked);row.put("signature_matching_loaded_bits",matching);
            row.put("signature_mismatching_loaded_bits",checked-matching);row.put("signature_chunks",List.copyOf(chunkRows));
            return Map.copyOf(row);
        }
        void publish(boolean complete,String error){
            var result=new LinkedHashMap<String,Object>();
            result.put("scope","read_only_original_owner_rejoin_observation");
            result.put("saved_ledger_read",false);result.put("chunks_loaded_or_forced",false);
            result.put("original_plot_index",plot.index());result.put("original_entity_id",original.getId());
            result.put("max_observations",LIMIT);result.put("initial_rows",FIRST);
            result.put("observed_pre_ticks",observations);result.put("window_complete",complete);
            result.put("rows",List.copyOf(rows));if(error!=null)result.put("observer_error",error);
            receipt=Map.copyOf(result);
        }
        void finish(){
            NeoForge.EVENT_BUS.unregister(this);if(active==this)active=null;
            // Delay JSON/log work until after the bounded observation window.
            // The latest immutable partial receipt is already available to failure evidence.
            LogUtils.getLogger().info("HG_SANCTUARY_REJOIN_OBSERVATIONS {}",JSON.toJson(receipt));
        }
    }
}
