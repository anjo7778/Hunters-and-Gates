package com.huntersandgates.test;

import com.huntersandgates.monster.MonsterSocietyState;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Explicit historical schema-4 archive. It restores one already earned champion;
 * it is not a production spawn, an accelerated native clock or new roster setter. */
public final class ExceptionalObjectiveFixture {
    public static MonsterSocietyState mature(long seed,MonsterSocietyState.Region home){
        var origin=new MonsterSocietyState(seed,0);
        var c=origin.found(home,MonsterSocietyState.Species.UNDEAD,0);
        UUID elite=UUID.nameUUIDFromBytes(("hg-elite-1:"+c.id()+":56").getBytes(StandardCharsets.UTF_8));
        try{
            var bytes=new ByteArrayOutputStream();
            try(var out=new DataOutputStream(bytes)){
                out.writeInt(4);out.writeLong(seed);out.writeLong(62);out.writeBoolean(false);out.writeInt(1);
                out.writeInt(home.x());out.writeInt(home.z());out.writeUTF(c.species().name());uuid(out,c.id());
                out.writeLong(0);out.writeLong(62);out.writeInt(1);out.writeInt(16);out.writeInt(1);out.writeInt(0);
                out.writeInt(500);out.writeInt(c.species().habitatCapacity());out.writeInt(120);
                uuid(out,c.id());out.writeInt(0);out.writeLong(0);out.writeLong(0);out.writeLong(-1);out.writeBoolean(false);
                out.writeByte(1);uuid(out,elite);out.writeUTF(MonsterSocietyState.EliteTrait.DEATH_WARDEN.name());out.writeLong(56);out.writeLong(-1);
            }
            var state=MonsterSocietyState.decode(bytes.toByteArray());
            while(state.completedDay()<63)state.advance(63,32);
            return state;
        }catch(IOException impossible){throw new UncheckedIOException(impossible);}
    }
    private static void uuid(DataOutputStream out,UUID id)throws IOException{out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());}
    private ExceptionalObjectiveFixture(){}
}
