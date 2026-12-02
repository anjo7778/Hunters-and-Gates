package com.huntersandgates.client;

import java.util.*;
import com.huntersandgates.monster.MonsterSocietyState.Species;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

/** Original native cube rigs, shared by colony guards and their living cores. No imported models or textures. */
final class MonsterSpeciesModels {
    record Rig(ModelPart root,List<ModelPart> legs,List<ModelPart> arms,ModelPart head,List<ModelPart> wings,ModelPart tail) {
        void pose(float walk,float amount,float age,boolean retreating,float attack) {
            root.getAllParts().forEach(ModelPart::resetPose);
            for (int i=0;i<legs.size();i++) legs.get(i).xRot+=(float)Math.sin(walk*.8F+(i%2)*Math.PI)*amount*.85F;
            for (int i=0;i<arms.size();i++) arms.get(i).xRot+=(float)Math.sin(walk*.8F+(1-i%2)*Math.PI)*amount*.55F-attack*.8F;
            if(head!=null) head.xRot+=(retreating ? .2F:0)-attack*.25F;
            for (int i=0;i<wings.size();i++) wings.get(i).zRot+=(i%2==0?1:-1)*(.15F+(float)Math.sin(age*.22F)*.2F);
            if(tail!=null) tail.yRot+=(float)Math.sin(age*.12F)*.15F;
        }
    }
    static int color(Species species) {
        return switch(species) {
            case INSECTOID -> 0xff765f92; case GOBLIN -> 0xff80a35b; case ORC -> 0xff596c54; case UNDEAD -> 0xffd4d0b9;
            case DRAGON -> 0xff648caa; case FUNGAL -> 0xffba788b; case DEMON -> 0xffa94948; case BEAST -> 0xffa78d68;
        };
    }
    static Rig guard(Species species) {
        var mesh=new MeshDefinition(); var root=mesh.getRoot();
        List<String> legs=new ArrayList<>(), arms=new ArrayList<>(), wings=new ArrayList<>();
        String head="head", tail=null;
        switch(species) {
            case INSECTOID -> {
                box(root,"body",-5,-10,-6,10,7,12); box(root,"abdomen",-6,-11,4,12,8,12);
                part(root,head,-5,-4,-6,10,7,8,0,-8,-9);
                for(int i=0;i<6;i++) { String name="leg"+i; legs.add(name);
                    part(root,name,i%2==0?0:-10,-1,-1,10,2,2,i%2==0?5:-5,-6,(i/2-1)*5); }
                part(root,"jawL",-1,-1,-5,2,2,6,3,-7,-14); part(root,"jawR",-1,-1,-5,2,2,6,-3,-7,-14);
            }
            case GOBLIN -> {
                box(root,"body",-3,-15,-2,6,9,4); part(root,head,-5,-5,-4,10,7,7,0,-16,0);
                box(root,"earL",-8,-20,-1,4,3,2); box(root,"earR",4,-20,-1,4,3,2);
                limbs(root,legs,arms,3,-6,6,2,-14,8,2);
            }
            case ORC -> {
                box(root,"body",-6,-25,-4,12,14,8); part(root,head,-5,-7,-4,10,8,8,0,-25,0);
                box(root,"tuskL",-4,-27,-6,2,5,2); box(root,"tuskR",2,-27,-6,2,5,2);
                limbs(root,legs,arms,4,-11,11,4,-25,14,4);
                box(root,"pauldronL",-11,-26,-4,5,5,8); box(root,"pauldronR",6,-26,-4,5,5,8);
            }
            case UNDEAD -> {
                box(root,"spine",-1,-24,-1,2,13,2); box(root,"ribs",-4,-24,-2,8,7,4);
                part(root,head,-4,-7,-4,8,7,7,0,-24,0); limbs(root,legs,arms,3,-11,11,2,-24,14,2);
                box(root,"eyeL",-3,-28,-5,2,2,1); box(root,"eyeR",1,-28,-5,2,2,1);
            }
            case DRAGON -> {
                box(root,"body",-8,-16,-10,16,10,24); part(root,head,-5,-4,-12,10,8,14,0,-13,-13);
                box(root,"hornL",-5,-22,-17,2,8,2); box(root,"hornR",3,-22,-17,2,8,2);
                quadruped(root,legs,7,-6,6,4,8);
                for(int i=0;i<2;i++){String name="wing"+i; wings.add(name);part(root,name,i==0?0:-23,-1,-8,23,2,18,i==0?7:-7,-14,1);}
                tail="tail"; part(root,tail,-3,-3,0,6,6,20,0,-10,14);
            }
            case FUNGAL -> {
                box(root,"stalk",-4,-21,-4,8,17,8); part(root,head,-10,-4,-9,20,6,18,0,-23,0);
                box(root,"cap",-7,-30,-7,14,4,14); limbs(root,legs,arms,4,-4,4,3,-17,10,3);
                box(root,"sporeL",-8,-27,-7,3,3,3); box(root,"sporeR",4,-27,3,4,3,4);
            }
            case DEMON -> {
                box(root,"body",-5,-25,-3,10,14,6); part(root,head,-4,-6,-4,8,7,8,0,-25,0);
                box(root,"hornL",-7,-37,-1,3,9,3); box(root,"hornR",4,-37,-1,3,9,3);
                limbs(root,legs,arms,3,-11,11,3,-25,14,3);
                for(int i=0;i<2;i++){String name="wing"+i; wings.add(name);part(root,name,i==0?0:-14,-9,0,14,19,2,i==0?4:-4,-22,3);}
                tail="tail";part(root,tail,-1,-1,0,2,2,15,0,-12,4);
            }
            case BEAST -> {
                box(root,"body",-6,-14,-8,12,8,20); part(root,head,-5,-4,-8,10,8,10,0,-13,-10);
                box(root,"earL",-6,-23,-13,3,7,3); box(root,"earR",3,-23,-13,3,7,3);
                quadruped(root,legs,5,-6,6,3,7); tail="tail";part(root,tail,-2,-2,0,4,4,13,0,-11,11);
            }
        }
        var baked=LayerDefinition.create(mesh,16,16).bakeRoot();
        return new Rig(baked,parts(baked,legs),parts(baked,arms),baked.getChild(head),parts(baked,wings),tail==null?null:baked.getChild(tail));
    }
    static ModelPart nest(Species species) {
        var mesh=new MeshDefinition(); var root=mesh.getRoot();
        switch(species) {
            case INSECTOID,FUNGAL -> {
                box(root,"mound",-20,-7,-20,40,7,40); box(root,"tier",-15,-13,-15,30,6,30);
                for(int i=0;i<4;i++)box(root,"brood"+i,-18+(i%2)*24,-13,-18+(i/2)*24,12,9,12);
            }
            case GOBLIN,ORC -> {
                box(root,"floor",-21,-3,-21,42,3,42);
                // The scaled Orc core reaches 2.1 blocks; leave its head clear below the 2.25-block roof underside.
                for(int i=0;i<4;i++)box(root,"post"+i,-20+(i%2)*37,-37,-20+(i/2)*37,3,34,3);
                box(root,"canopy",-22,-39,-22,44,3,44); box(root,"back",-20,-18,18,40,15,3);
            }
            case UNDEAD,DEMON -> {
                box(root,"dais",-21,-5,-21,42,5,42); box(root,"altar",-14,-10,-14,28,5,28);
                for(int i=0;i<4;i++)box(root,"obelisk"+i,-20+(i%2)*35,-24,-20+(i/2)*35,5,19,5);
            }
            case DRAGON,BEAST -> {
                box(root,"bed",-22,-4,-22,44,4,44);
                box(root,"bankL",-23,-12,-23,7,8,46); box(root,"bankR",16,-12,-23,7,8,46);
                box(root,"bankBack",-16,-12,16,32,8,7);
            }
        }
        return LayerDefinition.create(mesh,16,16).bakeRoot();
    }
    private static List<ModelPart> parts(ModelPart root,List<String> names){return names.stream().map(root::getChild).toList();}
    private static void box(PartDefinition root,String name,float x,float y,float z,float w,float h,float d){part(root,name,x,y,z,w,h,d,0,0,0);}
    private static PartDefinition part(PartDefinition root,String name,float x,float y,float z,float w,float h,float d,float px,float py,float pz){
        return root.addOrReplaceChild(name,CubeListBuilder.create().texOffs(0,0).addBox(x,y,z,w,h,d),PartPose.offset(px,py,pz));
    }
    private static void limbs(PartDefinition root,List<String> legs,List<String> arms,int spread,int legY,int legH,int legW,int armY,int armH,int armW){
        for(int i=0;i<2;i++){
            String leg="leg"+i,arm="arm"+i;legs.add(leg);arms.add(arm);
            part(root,leg,-legW/2F,0,-legW/2F,legW,legH,legW,i==0?-spread:spread,legY,0);
            part(root,arm,-armW/2F,0,-armW/2F,armW,armH,armW,i==0?-spread-3:spread+3,armY,0);
        }
    }
    private static void quadruped(PartDefinition root,List<String> legs,int spread,int y,int h,int w,int front){
        for(int i=0;i<4;i++){String leg="leg"+i;legs.add(leg);part(root,leg,-w/2F,0,-w/2F,w,h,w,i%2==0?-spread:spread,y,i/2==0?-front:front);}
    }
    private MonsterSpeciesModels() {}
}
