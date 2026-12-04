import com.huntersandgates.bestiary.LargeMonsterRig;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.zip.ZipFile;

/** Standalone offline check of the exact production rig loader against the actual licensed test pack. */
public final class Phase6RigCheck {
    public static void main(String[] args)throws Exception {
        if(args.length!=1)throw new IllegalArgumentException("Expected path to original monster rig resource pack");
        int total=0;
        try(ZipFile z=new ZipFile(args[0])) {
            for(var s:List.of(LargeMonsterRig.ORC,LargeMonsterRig.DRAGON)) {
                String mesh="assets/huntersgates/meshes/bestiary/"+s.id()+"/model.bin";
                String atlas="assets/huntersgates/textures/entity/bestiary/"+s.id()+".png";
                LargeMonsterRig rig;
                try(var m=z.getInputStream(z.getEntry(mesh));var t=z.getInputStream(z.getEntry(atlas))) {
                    rig=LargeMonsterRig.load(s,m,t);
                }
                int count=0;
                for(var clip:LargeMonsterRig.Clip.values()) {
                    float[] initial=rig.sample(clip,0).positions();float movement=0;
                    for(float tick=0;tick<=s.length(clip);tick+=.5f){
                        var pose=rig.sample(clip,tick);
                        for(int i=0;i<pose.positions().length;i+=3){
                            float[] n=pose.normals(),p=pose.positions();
                            for(int k=0;k<3;k++) {
                                if(!Float.isFinite(p[i+k])||!Float.isFinite(n[i+k]))throw new AssertionError("Nonfinite");
                                movement=Math.max(movement,Math.abs(p[i+k]-initial[i+k]));
                            }
                            float len=n[i]*n[i]+n[i+1]*n[i+1]+n[i+2]*n[i+2];
                            if(Math.abs(len-1)>1e-4f)throw new AssertionError("Invalid normal");
                        }
                        count++;
                    }
                    if(movement<.001f)throw new AssertionError("No movement "+clip);
                    System.out.printf("%s %-6s max vertex movement %.3f%n",s.id(),clip,movement);
                }
                try(var m=z.getInputStream(z.getEntry(mesh))) {
                    LargeMonsterRig.load(s,m,new ByteArrayInputStream(new byte[]{0}));
                    throw new AssertionError("Accepted corrupted atlas");
                }catch(IOException expected){}
                total+=count;System.out.printf("%s: %d pose samples passed%n",s.id(),count);
            }
        }
        if(total!=360)throw new AssertionError("Unexpected pose coverage");
        System.out.println("Total: "+total+" valid sampled poses; corrupted atlas rejected for each rig.");
    }
}
