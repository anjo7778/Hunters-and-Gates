package com.huntersandgates.endgame;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Small fixed residence, gallery and future laboratory/training room.
 * Fixed decorations are not usable inventories or harvestable material sources. */
public final class SanctuaryLayout {
    private static final ThreadLocal<ServerLevel> WRITING=new ThreadLocal<>();
    private SanctuaryLayout(){}
    public static boolean writing(ServerLevel level){return WRITING.get()==level;}
    public static BlockPos landing(SanctuaryLedger.Plot plot){return new BlockPos(plot.x(),64,plot.z()+6);}
    public static Map<BlockPos,BlockState> plan(SanctuaryLedger.Plot plot){
        var result=new LinkedHashMap<BlockPos,BlockState>();
        // Physical immutable 128-bit owner signature is written first below the floor.
        // A stale, differently owned plot cannot be admitted after ledger/chunk divergence.
        for(int bit=0;bit<128;bit++){
            long word=bit<64?plot.owner().getMostSignificantBits():plot.owner().getLeastSignificantBits();
            put(result,plot,-8+bit%16,61,-4+bit/16,((word>>>(bit%64))&1L)==0?Blocks.BLACK_CONCRETE:Blocks.WHITE_CONCRETE);
        }
        // The plot spans exactly four chunks. No block entities or native resource spawners.
        for(int x=-12;x<=12;x++)for(int z=-12;z<=12;z++){
            boolean walk=x>=-1&&x<=1;
            Block floor=walk?Blocks.POLISHED_ANDESITE:z>=2?Blocks.SMOOTH_STONE:Blocks.DARK_OAK_PLANKS;
            put(result,plot,x,63,z,floor);
            if(Math.abs(x)==12||Math.abs(z)==12){
                for(int y=64;y<=68;y++)put(result,plot,x,y,z,y==65||y==66?Blocks.GLASS:Blocks.POLISHED_DEEPSLATE);
            }
            // Protected transparent roof, closed to flight or outsider access.
            put(result,plot,x,69,z,(Math.abs(x)==12||Math.abs(z)==12)?Blocks.POLISHED_DEEPSLATE:Blocks.GLASS);
            if(z<0&&Math.abs(x)==0&&z!=-1){
                for(int y=64;y<=68;y++)put(result,plot,x,y,z,y==66?Blocks.GLASS:Blocks.SMOOTH_QUARTZ);
            }
        }
        // Residence / gallery (left), laboratory and reserved training hall (right).
        for(int x=-10;x<=-6;x++)put(result,plot,x,64,-10,Blocks.DARK_OAK_PLANKS);
        for(int x=-9;x<=-7;x++)put(result,plot,x,65,-10,Blocks.CYAN_WOOL);
        for(int z=-8;z<=-4;z+=2)put(result,plot,-11,64,z,Blocks.SMOOTH_QUARTZ);
        for(int z=-9;z<=-5;z+=2)put(result,plot,10,64,z,Blocks.POLISHED_ANDESITE);
        for(int z=-9;z<=-5;z+=2)put(result,plot,10,65,z,Blocks.BLUE_STAINED_GLASS);
        for(int x=3;x<=9;x++)for(int z=-3;z<=-1;z++)
            put(result,plot,x,63,z,Blocks.POLISHED_DEEPSLATE);
        for(int x:new int[]{-10,10})for(int z:new int[]{-10,0,10})
            put(result,plot,x,68,z,Blocks.SEA_LANTERN);
        for(int x:new int[]{-8,8})for(int z:new int[]{5,10}){
            put(result,plot,x,64,z,Blocks.SMOOTH_QUARTZ);
            put(result,plot,x,65,z,Blocks.GREEN_WOOL);
        }
        return java.util.Collections.unmodifiableMap(result);
    }
    private static void put(Map<BlockPos,BlockState> map,SanctuaryLedger.Plot p,int dx,int y,int dz,Block block){
        map.put(new BlockPos(p.x()+dx,y,p.z()+dz),block.defaultBlockState());
    }
    enum Signature { MATCH, UNAVAILABLE, MISMATCH }
    /** Observe only already loaded chunks. A missing chunk is not evidence of
     * another owner, but any available wrong marker rejects the whole signature. */
    static Signature signature(ServerLevel level,SanctuaryLedger.Plot plot){
        if(!PrivateSanctuary.isSanctuary(level)||!level.getServer().isSameThread())return Signature.MISMATCH;
        boolean unavailable=false;
        for(int bit=0;bit<128;bit++){
            long word=bit<64?plot.owner().getMostSignificantBits():plot.owner().getLeastSignificantBits();
            var pos=new BlockPos(plot.x()-8+bit%16,61,plot.z()-4+bit/16);
            var expected=((word>>>(bit%64))&1L)==0?Blocks.BLACK_CONCRETE:Blocks.WHITE_CONCRETE;
            var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
            if(chunk==null)unavailable=true;
            else if(!chunk.getBlockState(pos).is(expected))return Signature.MISMATCH;
        }
        return unavailable?Signature.UNAVAILABLE:Signature.MATCH;
    }
    static boolean signatureMatches(ServerLevel level,SanctuaryLedger.Plot plot){
        return signature(level,plot)==Signature.MATCH;
    }
    /** Explicit command only: prepare the four owned chunks, no permanent force tickets.
     * Preflight all expected writes before mutation. Only air or identical expected blocks
     * are accepted; an incompatible or foreign saved owner signature fails closed. */
    static boolean prepare(ServerLevel level,SanctuaryLedger.Plot plot){
        if(!PrivateSanctuary.isSanctuary(level)||!level.getServer().isSameThread()||WRITING.get()!=null)return false;
        var plan=plan(plot);
        for(var pos:plan.keySet())if(level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos))return false;
        for(int x=(plot.x()-12)>>4;x<=(plot.x()+12)>>4;x++)
            for(int z=(plot.z()-12)>>4;z<=(plot.z()+12)>>4;z++)level.getChunk(x,z);
        for(var row:plan.entrySet()){
            var current=level.getBlockState(row.getKey());
            if(level.getBlockEntity(row.getKey())!=null||!current.isAir()&&!current.equals(row.getValue()))return false;
        }
        WRITING.set(level);
        try{
            for(var row:plan.entrySet()){
                if(level.getBlockState(row.getKey()).equals(row.getValue()))continue;
                if(!level.setBlock(row.getKey(),row.getValue(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))return false;
            }
            for(var row:plan.entrySet())if(!level.getBlockState(row.getKey()).equals(row.getValue()))return false;
            return true;
        }finally{WRITING.remove();}
    }
}
