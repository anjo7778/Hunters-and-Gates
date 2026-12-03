package com.huntersandgates.families.sans;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;

public final class OsteoforgeStateCodecChecks {
    private static int checks;
    private static void check(boolean value){if(!value)throw new AssertionError("Check "+checks);checks++;}
    private static byte[] encode(String item,String skill,float resource,float maximum,int stack,int duration,int cooldown,int activation,String[] keys,int size)throws IOException{
        var bytes=new ByteArrayOutputStream();try(var out=new DataOutputStream(bytes)){
            out.writeInt(1);out.writeUTF(item);out.writeByte(1);out.writeUTF(skill);out.writeFloat(resource);out.writeFloat(maximum);
            out.writeInt(stack);out.writeInt(duration);out.writeInt(cooldown);out.writeByte(activation);out.writeInt(keys.length);
            for(String key:keys){out.writeUTF(key);out.writeInt(size);if(size>=0&&size<=8193)out.write(new byte[size]);}
            out.writeByte(0);
        }return bytes.toByteArray();
    }
    public static void main(String[] args)throws IOException{
        String item="wom:agony",skill="wom:agony_skill";var keys=new String[]{"wom:alpha","wom:timer"};
        byte[] raw=encode(item,skill,1.25f,5,2,0,30,0,keys,4);
        var state=OsteoforgeStateCodec.decode(raw,item).orElseThrow();var slot=state.innate().orElseThrow();
        check(state.idle()&&state.passive().isEmpty());check(slot.resource()==1.25f&&slot.maximum()==5&&slot.stack()==2&&slot.replacementCooldown()==30);
        var copy=slot.keys().getFirst().bytes();copy[0]=9;check(slot.keys().getFirst().bytes()[0]==0);
        for(int i=0;i<raw.length;i++)check(OsteoforgeStateCodec.decode(Arrays.copyOf(raw,i),item).isEmpty());
        check(OsteoforgeStateCodec.decode(Arrays.copyOf(raw,raw.length+1),item).isEmpty());
        check(OsteoforgeStateCodec.decode(raw,"wom:moonless").isEmpty());
        check(OsteoforgeStateCodec.decode(new byte[65537],item).isEmpty());
        for(float bad:new float[]{Float.NaN,Float.POSITIVE_INFINITY,Float.NEGATIVE_INFINITY,-1}){
            check(OsteoforgeStateCodec.decode(encode(item,skill,bad,5,2,0,30,0,keys,4),item).isEmpty());
            check(OsteoforgeStateCodec.decode(encode(item,skill,1,bad,2,0,30,0,keys,4),item).isEmpty());
        }
        check(OsteoforgeStateCodec.decode(encode(item,"epicfight:guard",1,5,2,0,30,0,keys,4),item).isEmpty());
        check(OsteoforgeStateCodec.decode(encode(item,skill,1,5,-1,0,30,0,keys,4),item).isEmpty());
        check(OsteoforgeStateCodec.decode(encode(item,skill,1,5,2,-1,30,0,keys,4),item).isEmpty());
        check(OsteoforgeStateCodec.decode(encode(item,skill,1,5,2,0,-1,0,keys,4),item).isEmpty());
        check(OsteoforgeStateCodec.decode(encode(item,skill,1,5,2,0,30,2,keys,4),item).isEmpty());
        check(!OsteoforgeStateCodec.decode(encode(item,skill,1,5,2,1,30,1,keys,4),item).orElseThrow().idle());
        check(OsteoforgeStateCodec.decode(encode(item,skill,1,5,2,0,30,0,new String[]{"wom:timer","wom:alpha"},4),item).isEmpty());
        check(OsteoforgeStateCodec.decode(encode(item,skill,1,5,2,0,30,0,new String[]{"wom:timer","wom:timer"},4),item).isEmpty());
        for(int size:new int[]{-1,8193,Integer.MAX_VALUE})check(OsteoforgeStateCodec.decode(encode(item,skill,1,5,2,0,30,0,keys,size),item).isEmpty());
        for(int i=0;i<1000;i++){
            var value=OsteoforgeStateCodec.decode(encode(item,skill,i/10f,100,i,0,i,0,keys,i%17),item).orElseThrow().innate().orElseThrow();
            check(value.stack()==i&&value.replacementCooldown()==i&&value.resource()==i/10f&&value.keys().getFirst().bytes().length==i%17);
        }
        System.out.println("Osteoforge snapshot codec: "+checks+" checks passed");
    }
}
