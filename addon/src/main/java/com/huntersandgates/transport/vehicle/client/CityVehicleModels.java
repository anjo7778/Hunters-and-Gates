package com.huntersandgates.transport.vehicle.client;

import com.huntersandgates.HuntersGates;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Original city fleet bodies. Native Automobility supplies wheels, engine, riding and rendering. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class CityVehicleModels {
    private static final int WHITE=0,INK=1,BLUE=2,TEAL=3,GLASS=4,AMBER=5,RED=6,
            METAL=7,LIGHT=8,SEAT=9,YELLOW=10,GREEN=11,ORANGE=12;
    private CityVehicleModels(){}
    @SubscribeEvent public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event){
        if(!ModList.get().isLoaded("automobility"))return;
        for(String type:new String[]{"city_bus","ambulance","delivery_van","city_taxi","city_car","freight_truck"}){
            event.registerLayerDefinition(new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"automobile/frame/"+type),"main"),()->body(type));
        }
    }
    public static LayerDefinition body(String type){
        MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot().addOrReplaceChild("main",CubeListBuilder.create(),PartPose.ZERO);
        if(type.equals("city_bus"))bus(root);else if(type.equals("city_taxi")||type.equals("city_car"))car(root,type.equals("city_taxi"));
        else van(root,type.equals("ambulance"),type.equals("freight_truck"));
        return LayerDefinition.create(mesh,256,2048);
    }
    private static void box(PartDefinition root,String name,int color,float x,float y,float z,float w,float h,float d){
        root.addOrReplaceChild(name,CubeListBuilder.create().texOffs(0,color*128).addBox(x,y,z,w,h,d),PartPose.ZERO);
    }
    private static void bus(PartDefinition p){
        box(p,"chassis",INK,-17,-3,-44,34,4,88);box(p,"floor",METAL,-16,-6,-42,32,3,84);
        box(p,"roof",WHITE,-17,-39,-44,34,3,88);box(p,"roof_hvac",INK,-10,-42,-7,20,3,24);
        for(int side:new int[]{-1,1}){
            float x=side<0?-17:15;
            box(p,"lower_"+side,TEAL,x,-20,-43,2,14,86);box(p,"belt_"+side,WHITE,x,-22,-43,2,2,86);
            box(p,"upper_"+side,BLUE,x,-36,-43,2,2,86);
            for(int row=0;row<5;row++){
                float z=-34+row*15;
                box(p,"window_"+side+"_"+row,GLASS,x+.25f,-34,z,1.5f,12,13);
                box(p,"pillar_"+side+"_"+row,WHITE,x,-36,z-2,2,16,2);
                seat(p,"passenger_"+side+"_"+row,side<0?-13:5,z+3);
            }
        }
        box(p,"front_lower",TEAL,-17,-21,-44,34,15,2);
        box(p,"windshield",GLASS,-15,-35,-44.1f,30,14,1);
        box(p,"windshield_bar",WHITE,-1,-35,-44.4f,2,14,1);
        box(p,"destination_display",INK,-12,-38,-44.3f,24,3,1);
        box(p,"destination_number",AMBER,-9,-37.8f,-44.5f,18,2,1);
        box(p,"back",WHITE,-17,-36,42,34,30,2);box(p,"rear_window",GLASS,-12,-34,44,24,12,.5f);
        box(p,"door_outline",INK,16.8f,-35,-39,1,29,12);box(p,"door_glass",GLASS,17.1f,-33,-38,.5f,25,10);
        box(p,"door_seam",METAL,17.5f,-34,-33,.4f,27,1);box(p,"step",METAL,16,-7,-40,2,2,14);
        seat(p,"driver",-13,-42);box(p,"dashboard",INK,-15,-15,-44,15,3,4);
        box(p,"steering",INK,-10,-19,-36,7,2,1);
        box(p,"handrail",AMBER,2,-34,-27,1,28,60);
        lights(p,17,44);box(p,"bumper_front",INK,-17,-7,-45,34,3,2);box(p,"bumper_back",INK,-17,-7,43,34,3,2);
        mirrors(p,17,-37,-28);
    }
    private static void van(PartDefinition p,boolean ambulance,boolean truck){
        int body=ambulance?WHITE:truck?INK:WHITE,accent=ambulance?ORANGE:truck?AMBER:BLUE;
        int rear=truck?38:32;
        box(p,"chassis",INK,-16,-3,-33,32,4,rear+33);box(p,"floor",METAL,-15,-6,-31,30,3,rear+29);
        box(p,"hood",body,-16,-16,-33,32,10,13);box(p,"roof",body,-16,-34,-21,32,3,rear+21);
        box(p,"windshield",GLASS,-14,-31,-22,28,14,1);
        for(int side:new int[]{-1,1}){
            float x=side<0?-16:14;
            box(p,"cab_lower_"+side,body,x,-18,-21,2,12,19);box(p,"cab_window_"+side,GLASS,x+.3f,-31,-20,1.4f,13,16);
            box(p,"cab_pillar_"+side,body,x,-31,-4,2,25,2);box(p,"cargo_side_"+side,body,x,-31,-2,2,25,rear+2);
            box(p,"stripe_"+side,accent,x-.1f,-18,-32,2.2f,4,rear+32);
            box(p,"handle_"+side,INK,x-.25f,-17,-7,2.5f,1,4);
            box(p,"cargo_seam_"+side,METAL,x-.15f,-29,1,2.3f,22,1);
            if(ambulance){box(p,"star_vertical_"+side,BLUE,x-.25f,-28,10,2.5f,12,4);box(p,"star_horizontal_"+side,BLUE,x-.3f,-24,6,2.6f,4,12);}
        }
        box(p,"back",body,-16,-31,rear-2,32,25,2);box(p,"back_seam",METAL,-.5f,-29,rear,1,22,.5f);
        box(p,"rear_window_left",GLASS,-12,-28,rear+.1f,10,9,.5f);box(p,"rear_window_right",GLASS,2,-28,rear+.1f,10,9,.5f);
        seat(p,"driver",-12,-18);seat(p,"front_passenger",4,-18);box(p,"dashboard",INK,-14,-17,-25,28,2,4);
        if(ambulance){
            box(p,"lightbar_mount",INK,-13,-36,-14,26,2,5);box(p,"lightbar_left",BLUE,-13,-39,-14,10,3,5);box(p,"lightbar_right",RED,3,-39,-14,10,3,5);
            box(p,"stretcher",LIGHT,-11,-10,4,12,3,23);box(p,"stretcher_base",METAL,-9,-7,7,8,2,17);
            seat(p,"medic",4,8);seat(p,"companion",4,23);
            box(p,"cabinet",WHITE,-14,-26,22,4,15,7);box(p,"medical_pack",GREEN,-10,-17,24,6,6,5);
        }else if(truck){
            box(p,"cargo_roof_raised",accent,-16,-37,-2,32,3,rear+2);
            box(p,"cargo_marker_left",AMBER,-15,-36,rear+.2f,3,2,.5f);box(p,"cargo_marker_right",AMBER,12,-36,rear+.2f,3,2,.5f);
        }else{box(p,"parcel_one",ORANGE,-12,-12,7,10,6,11);box(p,"parcel_two",TEAL,2,-13,19,11,7,10);}
        lights(p,16,33,rear);box(p,"grille",INK,-9,-12,-33.5f,18,4,1);mirrors(p,16,-26,-17);
    }
    private static void car(PartDefinition p,boolean taxi){
        int paint=taxi?YELLOW:TEAL;
        box(p,"chassis",INK,-14,-2,-30,28,3,60);box(p,"body",paint,-14,-12,-30,28,10,60);
        box(p,"hood",paint,-13,-14,-30,26,2,15);box(p,"trunk",paint,-13,-14,16,26,2,14);
        box(p,"roof",paint,-12,-29,-11,24,2,25);box(p,"windshield",GLASS,-11,-27,-12,22,13,1);box(p,"rear_window",GLASS,-11,-27,14,22,13,1);
        for(int side:new int[]{-1,1}){
            float x=side<0?-13:12;
            box(p,"side_glass_"+side,GLASS,x,-27,-11,1,13,25);box(p,"pillar_"+side,INK,x,-28,1,1,16,2);
            box(p,"handle_"+side,METAL,x-.3f,-12,-1,1.6f,1,3);box(p,"rear_handle_"+side,METAL,x-.3f,-12,11,1.6f,1,3);
            seat(p,"front_"+side,side<0?-11:3,-9);seat(p,"back_"+side,side<0?-11:3,8);
            if(taxi){for(int i=0;i<10;i++)box(p,"check_"+side+"_"+i,i%2==0?INK:WHITE,x-.4f,-10,-28+i*5,1.8f,3,5);}
        }
        if(taxi){box(p,"taxi_sign",LIGHT,-6,-34,-3,12,5,6);box(p,"taxi_label",INK,-4,-33,-3.2f,8,2,.5f);}
        box(p,"dashboard",INK,-12,-15,-14,24,2,3);box(p,"grille",INK,-7,-10,-30.5f,14,4,1);
        lights(p,14,30);mirrors(p,14,-20,-9);
    }
    private static void seat(PartDefinition p,String name,float x,float z){
        box(p,name+"_base",SEAT,x,-10,z,8,3,8);box(p,name+"_back",SEAT,x,-21,z+6,8,11,2);
        box(p,name+"_leg",METAL,x+3,-7,z+2,2,3,4);
    }
    private static void mirrors(PartDefinition p,int half,float y,float z){
        for(int side:new int[]{-1,1})box(p,"mirror_"+side,METAL,side<0?-half-2:half,y,z,2,4,3);
    }
    private static void lights(PartDefinition p,int half,int front){
        lights(p,half,front,front);
    }
    private static void lights(PartDefinition p,int half,int front,int back){
        for(int side:new int[]{-1,1}){
            float x=side<0?-half+2:half-6;
            box(p,"headlight_"+side,LIGHT,x,-13,-front-.3f,4,3,1);
            box(p,"tail_"+side,RED,x,-13,back-.5f,4,4,1);
        }
    }
}
