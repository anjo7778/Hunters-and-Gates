package com.huntersandgates.bestiary;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.DeflaterOutputStream;
import java.io.ByteArrayOutputStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LargeMonsterRigTest {
    private static String sha(byte[] b)throws Exception{
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
    }
    @Test void reviewedSpecsMatchTheirSourceTiming(){
        assertEquals(7344,LargeMonsterRig.ORC.triangles());
        assertEquals(4562,LargeMonsterRig.DRAGON.triangles());
        for(var spec:List.of(LargeMonsterRig.ORC,LargeMonsterRig.DRAGON)){
            assertEquals(MonsterPilotProfiles.ALL.get(spec.id()).sourceAttackTicks(),
                spec.length(LargeMonsterRig.Clip.ATTACK));
            assertThrows(IOException.class,()->LargeMonsterRig.decode(spec,new byte[spec.rawBytes()]));
        }
    }
    @Test void multipleJointIndicesAndInterpolatedPosesUseFourWeights()throws Exception{
        var frames=List.of(2,2,2,2,2);
        byte[] raw=new byte[4+3*21+6+5*(2+2*5*24)];
        var b=ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        b.putShort((short)3).putShort((short)3);
        for(int i=0;i<3;i++){
            b.putShort((short)(i*4096)).putShort((short)0).putShort((short)0);
            b.put((byte)0).put((byte)127).put((byte)0);
            b.putShort((short)0).putShort((short)0);
            b.put((byte)4).put((byte)0).put((byte)0).put((byte)0);
            b.put((byte)255).put((byte)0).put((byte)0).put((byte)0);
        }
        b.putShort((short)0).putShort((short)1).putShort((short)2);
        for(int clip=0;clip<5;clip++){
            b.putShort((short)2);
            for(int f=0;f<2;f++)for(int j=0;j<5;j++)for(int row=0;row<3;row++)for(int col=0;col<4;col++){
                b.putShort((short)(row==col?4096:col==3&&row==0&&j==4?4096*f:0));
            }
        }
        assertFalse(b.hasRemaining());
        byte[] atlas={1,2,3};
        var spec=new LargeMonsterRig.Spec("fixture",3,1,5,frames,raw.length,sha(raw),sha(atlas));
        var compressed=new ByteArrayOutputStream();
        try(var z=new DeflaterOutputStream(compressed)){z.write(raw);}
        var rig=LargeMonsterRig.load(spec,new ByteArrayInputStream(compressed.toByteArray()),new ByteArrayInputStream(atlas));
        assertEquals(2,rig.index(2));
        var pose=rig.sample(LargeMonsterRig.Clip.ATTACK,.5F);
        assertEquals(.5F,pose.positions()[0],.0001F);
        assertEquals(2.5F,pose.positions()[6],.0001F);
        assertEquals(1F,pose.normals()[1],.0001F);
        assertEquals(1F,rig.sample(LargeMonsterRig.Clip.ATTACK,99).positions()[0],.0001F);
        assertEquals(0F,rig.sample(LargeMonsterRig.Clip.IDLE,1).positions()[0],.0001F);
        assertThrows(IOException.class,()->LargeMonsterRig.load(spec,new ByteArrayInputStream(compressed.toByteArray()),new ByteArrayInputStream(new byte[]{9})));
        assertThrows(IllegalArgumentException.class,()->rig.sample(LargeMonsterRig.Clip.IDLE,Float.NaN));
    }
}
