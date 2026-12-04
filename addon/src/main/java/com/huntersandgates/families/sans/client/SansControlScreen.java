package com.huntersandgates.families.sans.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Server-observed native state and existing survival controls, with no client-side entitlement or cost calculation. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class SansControlScreen extends Screen {
    public enum Page { LOADOUT, BLASTERS, AUTOMATION, REFINEMENTS, APPEARANCE, PROGRESSION }
    private static final int INK=0xFFE8F0F8,MUTED=0xFFB1C2D3,ACCENT=0xFF67D6F3;
    private SansMenuNetwork.State state;
    private Page page=Page.LOADOUT;
    private int left,top,panel,listing,slot=1,age,refreshDelay,presetSlot=1,options;
    private boolean matrixPage;
    private String selected="gaster_blaster",notice="Server state loaded.";
    private SansV2Powers selectedPower=SansV2Powers.GASTER_BLASTER_MANIPULATION;
    private boolean pending,compact;
    public SansControlScreen(SansMenuNetwork.State state){super(Component.literal("Sans controls"));this.state=state;}
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){event.enqueueWork(()->SansMenuNetwork.installClient(SansControlScreen::receive));}
    private static void receive(SansMenuNetwork.State state){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||!mc.player.getUUID().equals(state.owner())||!mc.level.dimension().location().equals(state.world()))return;
        if(mc.screen instanceof SansControlScreen screen){
            if(state.tick()<screen.state.tick())return;screen.state=state;screen.age=0;screen.pending=false;
            screen.notice="Native state refreshed.";screen.rebuild();
        }else if(state.open())mc.setScreen(new SansControlScreen(state));
    }
    public Page page(){return page;}
    public SansMenuNetwork.State observedState(){return state;}
    public void selectPage(Page next){page=Objects.requireNonNull(next);options=0;rebuild();}
    private void rebuild(){if(minecraft!=null){clearWidgets();init();}}
    @Override protected void init(){
        compact=width<330||height<236;
        if(compact){button("Close",width/2-42,Math.max(1,height-24),84,this::onClose);return;}
        panel=Math.min(580,width-16);left=(width-panel)/2;top=(height-228)/2;
        int gap=4,tab=(panel-16-5*gap)/6;
        for(var value:Page.values()){
            var b=button(label(value.name()),left+8+value.ordinal()*(tab+gap),top+42,tab,()->selectPage(value));b.active=value!=page;
        }
        switch(page){
            case LOADOUT->loadout();case BLASTERS->blasters();case AUTOMATION->automation();
            case REFINEMENTS->refinements();case APPEARANCE->appearance();case PROGRESSION->progression();
        }
        button("Refresh",left+8,top+203,80,()->refresh());
        button("Close",left+panel-88,top+203,80,this::onClose);
    }
    private Button button(String text,int x,int y,int width,Runnable action){
        return addRenderableWidget(Button.builder(Component.literal(text),b->action.run()).bounds(x,y,width,18).build());
    }
    private Button control(String text,int column,int row,int columns,Runnable action){
        int w=(panel-16-4*(columns-1))/columns;
        var b=button(text,left+8+column*(w+4),top+70+row*23,w,action);b.active=!pending&&age<100;return b;
    }
    private void hint(Button b,String text){b.setTooltip(Tooltip.create(Component.literal(text)));}
    private static String label(String text){String value=text.toLowerCase(Locale.ROOT).replace('_',' ');return Character.toUpperCase(value.charAt(0))+value.substring(1);}
    private void send(String command,boolean close){
        if(minecraft==null||minecraft.player==null||pending)return;
        minecraft.player.connection.sendCommand(command);
        if(close){onClose();return;}
        pending=true;refreshDelay=5;notice="Waiting for native server state…";rebuild();
    }
    private void refresh(){
        if(minecraft!=null&&minecraft.player!=null){minecraft.player.connection.sendCommand("huntersans menu refresh");refreshDelay=0;}
    }
    private SansMenuNetwork.Ability selected(){
        var ability=state.abilities().stream().filter(a->selectedPower.techniques().contains(a.id())).findFirst().orElse(null);
        if(ability!=null)selected=ability.id();return ability;
    }
    private void loadout(){
        int listWidth=Math.min(225,(panel-24)/2),right=left+listWidth+16,rw=panel-listWidth-24;
        int pages=(SansV2Powers.values().length+3)/4;listing=Math.floorMod(listing,pages);
        for(int i=0;i<4;i++){
            int index=listing*4+i;if(index>=SansV2Powers.values().length)break;var power=SansV2Powers.values()[index];
            var b=button(font.plainSubstrByWidth(power.title(),listWidth-10),left+8,top+70+i*24,listWidth,()->{selectedPower=power;options=0;rebuild();});
            b.active=power!=selectedPower;hint(b,power.title()+"\nSelect techniques with the arrows. Each retains its earned qualification and native cost.");
        }
        button("<",left+8,top+169,24,()->{listing--;rebuild();});button(">",left+listWidth-16,top+169,24,()->{listing++;rebuild();});
        var ability=selected();
        if(options!=0){powerOptions(right,rw);return;}
        button("< technique",right,top+121,rw/2-2,()->send("huntersans power "+selectedPower.id()+" previous",false));
        button("technique >",right+rw/2+2,top+121,rw/2-2,()->send("huntersans power "+selectedPower.id()+" next",false));
        button("< slot",right,top+143,rw/3-2,()->{slot=Math.floorMod(slot-2,16)+1;rebuild();});
        var configure=button("Options",right+rw/3+1,top+143,rw/3-2,()->{
            if(selectedPower==SansV2Powers.GASTER_BLASTER_MANIPULATION){page=Page.BLASTERS;matrixPage=true;}else options=1;rebuild();});
        configure.active=selectedPower==SansV2Powers.BONE_MANIPULATION||selectedPower==SansV2Powers.GASTER_BLASTER_MANIPULATION||selectedPower==SansV2Powers.SOUL_RESTORATION;
        button("slot >",right+2*rw/3+2,top+143,rw/3-2,()->{slot=slot%16+1;rebuild();});
        var equip=button("Equip "+slot,right,top+169,rw/2-2,()->send("hunterpowers equip "+slot+" "+selected,false));
        var cast=button("Cast",right+rw/2+2,top+169,rw/2-2,()->send("hunterpowers cast "+selected,true));
        boolean ready=ability!=null&&ability.learned()&&ability.lock().isEmpty()&&!pending&&age<100;
        equip.active=ready;cast.active=ready&&ability.cooldown()==0&&ability.mana()>=0&&state.mana()>=ability.mana();
        hint(equip,"Equip the learned ability in native slot "+slot+" (page "+(slot<=8?1:2)+").");
        hint(cast,"Closes this panel and requests the original native cast. All combat checks still apply.");
    }
    private void powerOptions(int x,int w){
        var c=state.controls();
        if(selectedPower==SansV2Powers.BONE_MANIPULATION){
            button("−",x,top+90,24,()->send("huntersans bones quantity "+Math.max(0,c.boneQuantity()-1),false));
            button(c.boneQuantity()==0?"Authored":c.boneQuantity()+" bones",x+27,top+90,w-54,()->{}).active=false;
            button("+",x+w-24,top+90,24,()->send("huntersans bones quantity "+Math.min(16,c.boneQuantity()+1),false));
            button("−",x,top+113,24,()->send("huntersans bones size "+String.format(Locale.ROOT,"%.1f",Math.max(.5,c.boneSize()-.1)),false));
            button(String.format(Locale.ROOT,"Size %.1f",c.boneSize()),x+27,top+113,w-54,()->{}).active=false;
            button("+",x+w-24,top+113,24,()->send("huntersans bones size "+String.format(Locale.ROOT,"%.1f",Math.min(2,c.boneSize()+.1)),false));
            button(font.plainSubstrByWidth(label(c.boneTrajectory()),w/2-10),x,top+136,w/2-2,()->send("huntersans bones trajectory "+next(SansV2BoneProfiles.Trajectory.class,c.boneTrajectory()),false));
            button(font.plainSubstrByWidth(label(c.boneTargeting()),w/2-10),x+w/2+2,top+136,w/2-2,()->send("huntersans bones targeting "+next(SansV2BoneProfiles.Targeting.class,c.boneTargeting()),false));
            button("Authored",x,top+159,w/2-2,()->send("huntersans bones authored",false));
        }else{
            int i=0;for(String profile:List.of("instant","sustained","advanced"))button(label(profile),x,top+90+i++*23,w,()->send("huntersans restoration "+profile,false));
        }
        button("Back",x+w/2+2,top+181,w/2-2,()->{options=0;rebuild();});
    }
    private static <E extends Enum<E>> String next(Class<E> type,String current){
        var values=type.getEnumConstants();int index=SansV2BlasterMatrix.parse(type,current).map(Enum::ordinal).orElse(-1);
        return values[Math.floorMod(index+1,values.length)].name().toLowerCase(Locale.ROOT);
    }
    private static <E extends Enum<E>> String next(Class<E> type,String current,int available){
        var values=type.getEnumConstants();int index=SansV2BlasterMatrix.parse(type,current).map(Enum::ordinal).orElse(-1);
        for(int i=1;i<=values.length;i++){var value=values[Math.floorMod(index+i,values.length)];if((available&(1<<value.ordinal()))!=0)return value.name().toLowerCase(Locale.ROOT);}
        return current.toLowerCase(Locale.ROOT);
    }
    private void blasters(){
        button(matrixPage?"Variants / placement":"Formation / firing",left+panel-155,top+6,147,()->{matrixPage=!matrixPage;rebuild();});
        if(matrixPage){
            var c=state.controls();
            var formation=control("Formation: "+(c.authored()?"authored":label(c.formation())),0,0,1,()->send("huntersans blasters formation "+next(SansV2BlasterMatrix.Formation.class,c.formation(),c.formations()),false));
            hint(formation,c.authored()?"Authored technique geometry is selected. Click to choose independent settings.":"This formation retains its own learned prerequisite. Quantity and firing settings remain separate.");
            control("Fire: "+(c.authored()?"authored":label(c.firing())),0,1,2,()->send("huntersans blasters firing "+next(SansV2BlasterMatrix.Firing.class,c.firing(),c.firingModes()),false));
            control("Aim: "+(c.authored()?"authored":label(c.targeting())),1,1,2,()->send("huntersans blasters targeting "+next(SansV2BlasterMatrix.Targeting.class,c.targeting(),c.targetingModes()),false));
            control("Quantity −",0,2,3,()->send("huntersans blasters quantity "+Math.max(0,c.blasterQuantity()-1),false));
            control(c.blasterQuantity()==0?"Authored count":c.blasterQuantity()+" skulls",1,2,3,()->{}).active=false;
            control("Quantity +",2,2,3,()->send("huntersans blasters quantity "+Math.min(24,c.blasterQuantity()+1),false));
            control("Preset "+presetSlot,0,3,3,()->{presetSlot=presetSlot%4+1;rebuild();});
            control("Save preset",1,3,3,()->send("huntersans preset save "+presetSlot,false));
            control("Load preset",2,3,3,()->send("huntersans preset load "+presetSlot,false));
            control("Authored settings",0,4,2,()->send("huntersans blasters authored",false));
            control("Variants / placement",1,4,2,()->{matrixPage=false;rebuild();});return;
        }
        int i=0;for(var variant:SansBlasterProfiles.Profile.values()){
            String id=variant.id();var b=control((state.variant().equals(id)?"● ":"")+label(id),i++,0,4,()->send("huntersans blasters variant "+id,false));
            b.active=b.active&&(state.availableVariants()&(1<<variant.ordinal()))!=0;
            if(variant==SansBlasterProfiles.Profile.JUDGMENT&&!b.active)hint(b,"Requires earned True Authority and the learned Judgment variant. Check Progression for the current prerequisite.");
            else hint(b,"Select the earned variant for future compatible casts. Current paid sources retain their quote.");
        }
        i=0;for(var mode:SansBlasterPlacement.Mode.values()){
            String id=mode.id();var b=control((state.placement().equals(id)?"● ":"")+label(id),i%4,1+i/4,4,()->send("huntersans blasters position "+id,false));
            hint(b,"Uses observed loaded terrain and the selected shot's own range.");i++;
        }
        control(state.extended()?"Range: extended":"Range: local",0,3,3,()->send("huntersans blasters range "+(state.extended()?"local":"extended"),false));
        control("Mark aimed point",1,3,3,()->send("huntersans blasters mark",false));
        control("Constellation volley",2,3,3,()->send("huntersans blasters volley",true));
        control("Dismiss formations",0,4,2,()->send("huntersans blasters dismiss",false));
        control("Reset selected mix",1,4,2,()->send("huntersans blasters reset "+selected,false));
    }
    private void automation(){
        String[] ids={"blasters offense","bones offense","reactions survival","reactions counter","reactions reversal","reactions spatial"};
        String[] names={"Blaster offense","Bone offense","Survival","Counter","Reversal","Spatial counter"};
        for(int i=0;i<ids.length;i++){
            String command=ids[i];boolean enabled=(state.automation()&(1<<i))!=0;
            control(names[i]+": "+(enabled?"ON":"OFF"),i%2,i/2,2,()->send("huntersans "+command+(enabled?" off":" on"),false));
        }
        control("Reserve −5%",0,3,3,()->send("huntersans reserve "+Math.max(0,state.reserve()-5),false));
        var reserve=control("Reserve "+state.reserve()+"%",1,3,3,()->{});reserve.active=false;
        control("Reserve +5%",2,3,3,()->send("huntersans reserve "+Math.min(90,state.reserve()+5),false));
        control("End combat stance",0,4,2,()->send("huntersans stance off",false));
        control("Release Soul channel",1,4,2,()->send("huntersans release",false));
    }
    private void refinements(){
        button("Release refinements",left+panel-155,top+6,147,()->send("huntersans refinement release",false));
        control("Preset "+presetSlot,0,0,3,()->{presetSlot=presetSlot%4+1;rebuild();});
        control("Save",1,0,3,()->send("huntersans preset save "+presetSlot,false));
        control("Load",2,0,3,()->send("huntersans preset load "+presetSlot,false));
        int i=0;for(var mode:SansSustainedProfiles.Mode.values())if(mode!=SansSustainedProfiles.Mode.NONE){
            boolean selected=(state.selectedProfiles()&(1<<mode.ordinal()))!=0,available=(state.availableProfiles()&(1<<mode.ordinal()))!=0;
            var b=control(label(mode.id())+": "+(selected?"ON":"OFF"),i%2,1+i/2,2,()->send("huntersans refinement "+mode.id()+(selected?" off":" on"),false));
            b.active=b.active&&(selected||available);hint(b,mode==SansSustainedProfiles.Mode.AUTHORITY?"Future Authority casts require claimed True Authority and the learned native root. Use the original skill slot to enter the stance.":
                    "Future "+mode.root+" casts. Requires its learned skill and "+(mode==SansSustainedProfiles.Mode.LEGION?"new Transcendent qualification":"earned "+mode.mastery.displayName()+" / native milestone "+mode.level)+". Use the original skill slot to deploy.");i++;
        }
        control("Orbit volley",0,4,3,()->send("huntersans refinement orbit volley",true));
        control("Bone volley",1,4,3,()->send("huntersans refinement bone_barrage volley",true));
        control("Legion volley",2,4,3,()->send("huntersans refinement legion volley",true));
    }
    private void appearance(){
        control("Power effects editor",0,0,2,()->send("hunterappearance edit",false));
        control("Player appearance",1,0,2,()->minecraft.setScreen(new com.huntersandgates.client.appearance.AppearanceScreen(this)));
        String[] ids={"classic","crimson","void","divine","frost"};for(int i=0;i<ids.length;i++){
            String id=ids[i];control(label(id),i%3,1+i/3,3,()->send("hunterappearance preset "+id,false));
        }
        control("Left judgment eye",0,3,2,()->send("hunterappearance eye side left",false));
        control("Right judgment eye",1,3,2,()->send("hunterappearance eye side right",false));
        control("Progressive eye",0,4,2,()->send("hunterappearance eye mode progressive",false));
        control("Eye off",1,4,2,()->send("hunterappearance eye mode off",false));
    }
    private void progression(){
        control("Job trial",0,3,3,()->send("hunterjudgment enter job",true));
        control("Transcendence trial",1,3,3,()->send("hunterjudgment enter transcendent",true));
        control("Full progress in chat",2,3,3,()->send("hunterjudgment status",true));
        control("Practice job trial",0,4,3,()->send("hunterjudgment practice job",true));
        control("Practice Transcendence",1,4,3,()->send("hunterjudgment practice transcendent",true));
        control("Leave trial",2,4,3,()->send("hunterjudgment leave",true));
    }
    @Override public void tick(){
        age++;if(minecraft==null||minecraft.player==null||minecraft.level==null||!minecraft.player.getUUID().equals(state.owner())
                ||!minecraft.level.dimension().location().equals(state.world())){onClose();return;}
        if(refreshDelay>0){if(--refreshDelay==0)refresh();}else if(age>0&&age%20==0)refresh();
        if(age==100){notice="Server state is stale. Refresh or reopen the panel.";rebuild();}
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float partial){}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        g.fill(0,0,width,height,0xE8070C13);
        if(compact){g.drawCenteredString(font,"Reduce GUI scale to use Sans controls.",width/2,Math.max(8,height/2),INK);super.render(g,mouseX,mouseY,partial);return;}
        g.fill(left,top,left+panel,top+228,0xFF101C29);g.renderOutline(left,top,panel,228,0xFF3C6279);g.fill(left+1,top+1,left+panel-1,top+3,ACCENT);
        g.drawString(font,"SANS / "+page.name(),left+8,top+9,INK,false);
        String summary="Level "+state.level()+" · "+state.mastery()+" · Native mana "+state.mana()+" / "+state.maximum();
        g.drawString(font,font.plainSubstrByWidth(summary,panel-16),left+8,top+25,MUTED,false);
        if(page==Page.LOADOUT&&options==0){
            int listWidth=Math.min(225,(panel-24)/2),x=left+listWidth+16,w=panel-listWidth-24;var a=selected();
            if(a!=null){
                g.drawString(font,font.plainSubstrByWidth(a.name(),w),x,top+70,ACCENT,false);
                g.drawString(font,"Mana "+(a.mana()<0?"unavailable":a.mana())+" · CD "+a.cooldown()+"s",x,top+84,INK,false);
                var occupied=new ArrayList<String>();for(int i=0;i<16;i++)if((a.slots()&(1<<i))!=0)occupied.add(String.valueOf(i+1));
                g.drawString(font,font.plainSubstrByWidth("Slots: "+(occupied.isEmpty()?"not equipped":String.join(", ",occupied)),w),x,top+97,MUTED,false);
                lines(g,a.lock().isEmpty()?"Learned · ready after native combat checks":a.lock(),x,top+110,w,1,a.lock().isEmpty()?0xFF90D9A0:0xFFF4BC77);
            }
            g.drawCenteredString(font,(listing+1)+" / "+((SansV2Powers.values().length+3)/4),left+8+listWidth/2,top+174,MUTED);
        }else if(page==Page.LOADOUT){
            int listWidth=Math.min(225,(panel-24)/2),x=left+listWidth+16,w=panel-listWidth-24;
            g.drawString(font,font.plainSubstrByWidth(selectedPower==SansV2Powers.BONE_MANIPULATION?"Bone projectile profiles":"Recovery profiles",w),x,top+70,ACCENT,false);
            if(!state.controls().valid())g.drawString(font,font.plainSubstrByWidth("Invalid saved profile: reset",w),x,top+177,0xFFF4BC77,false);
        }else if(page==Page.PROGRESSION){
            g.drawString(font,"Branch certificates: "+Integer.bitCount(state.certificates())+" / 6",left+8,top+70,ACCENT,false);
            lines(g,state.progression(),left+8,top+85,panel-16,5,MUTED);
        }
        int footerWidth=panel-200;
        g.drawString(font,font.plainSubstrByWidth(notice,Math.max(0,footerWidth)),left+98,top+208,MUTED,false);
        super.render(g,mouseX,mouseY,partial);
    }
    private void lines(GuiGraphics g,String text,int x,int y,int width,int maximum,int color){
        var lines=font.split(Component.literal(text),width);for(int i=0;i<Math.min(maximum,lines.size());i++)g.drawString(font,lines.get(i),x,y+i*10,color,false);
    }
}
