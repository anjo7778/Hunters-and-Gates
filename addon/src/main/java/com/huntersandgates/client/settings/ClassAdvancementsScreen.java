package com.huntersandgates.client.settings;

import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchRoster;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.network.PowerPolicyNetwork;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Edits only later job rules through the existing owner/revision-checked world policy protocol. */
public final class ClassAdvancementsScreen extends Screen {
    private static final AtomicLong REQUESTS=new AtomicLong(1_000_000);
    private final Screen parent;
    private final Consumer<PowerPolicy> creationCommit;
    private PowerPolicy baseline,draft;
    private long revision=-1,request,started;
    private boolean editable,pending,conflict;
    private String resultStatus="loading",chanceText;
    private String message="Loading current world rules...";
    private Button mode,apply,reload;
    private EditBox chance;

    public ClassAdvancementsScreen(Screen parent,PowerPolicy initial,Consumer<PowerPolicy> creationCommit){
        super(Component.literal("Class Advancements"));this.parent=parent;this.creationCommit=creationCommit;
        baseline=initial;draft=initial;editable=creationCommit!=null;
        if(initial!=null)chanceText=Integer.toString(initial.monarchs().candidateChancePerMillion());
        if(editable){message="Apply these rules to the new world.";resultStatus="draft";}
    }

    public boolean readyForEditing(){return editable&&!pending&&baseline!=null;}
    public String resultStatus(){return resultStatus;}
    public long revision(){return revision;}
    public PowerPolicy draft(){return draft;}

    @Override protected void init(){
        int span=Math.min(460,width-32),left=(width-span)/2;
        if (com.huntersandgates.release.Alpha1Profile.scopedAcquisitions()) {
            addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                    .bounds(width/2-70,height-28,140,20).build());
            return;
        }
        mode=addRenderableWidget(Button.builder(Component.literal("Loading..."),b->{
            var modes=MonarchRules.Mode.values();
            draft=draft.withMonarchs(draft.monarchs().withMode(modes[(draft.monarchs().mode().ordinal()+1)%modes.length]));refresh();
        }).bounds(left,47,span,20).build());
        chance=addRenderableWidget(new EditBox(font,left,91,span,20,Component.literal("NPC candidates per million")));
        chance.setMaxLength(7);chance.setFilter(s->s.matches("[0-9]{0,7}"));
        if(chanceText!=null)chance.setValue(chanceText);
        chance.setResponder(s->{
            chanceText=s;
            int value=chance();
            if(draft!=null&&value>=0&&value<=1_000_000)draft=draft.withMonarchs(draft.monarchs().withCandidateChance(value));
            refresh();
        });
        int y=height-52;
        apply=addRenderableWidget(Button.builder(Component.literal(creationCommit!=null?"Use for this world":"Apply"),b->apply())
                .bounds(left,y,(span-6)/2,20).build());
        reload=addRenderableWidget(Button.builder(Component.literal("Reload"),b->load())
                .bounds(left+(span+6)/2,y,(span-6)/2,20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"),b->onClose()).bounds(width/2-70,height-28,140,20).build());
        if(creationCommit==null&&!pending&&baseline==null)load();
        refresh();
    }

    private void load(){
        if(creationCommit!=null)return;
        request=REQUESTS.incrementAndGet();started=System.nanoTime();pending=true;editable=false;
        message="Loading current world rules...";resultStatus="loading";
        PowerPolicyNetwork.setClientReceiver(this::received);
        PacketDistributor.sendToServer(new PowerPolicyNetwork.Read(request));refresh();
    }

    private void received(PowerPolicyNetwork.Reply reply){
        if(minecraft.screen!=this||reply.requestId()!=request)return;
        pending=false;editable=reply.canEdit();resultStatus=reply.status();message=reply.message();
        if(resultStatus.equals("loaded")||resultStatus.equals("applied")){
            baseline=reply.policy();draft=baseline;revision=reply.revision();conflict=false;
            chanceText=Integer.toString(draft.monarchs().candidateChancePerMillion());chance.setValue(chanceText);
        }else if(resultStatus.equals("conflict")){
            conflict=true;
            message="World rules changed. Your draft is kept; reload before applying.";
        }
        refresh();
    }

    private int chance(){
        try{return Integer.parseInt(chance.getValue());}catch(NumberFormatException invalid){return -1;}
    }

    private void refresh(){
        if(mode==null||chance==null||apply==null)return;
        mode.setMessage(Component.literal(draft==null?"Loading...":"Monarch jobs: "+draft.monarchs().mode().label()));
        mode.active=editable&&!pending;chance.setEditable(editable&&!pending);
        apply.active=editable&&!pending&&!conflict&&draft!=null&&chance()>=0&&chance()<=1_000_000;
        reload.active=creationCommit==null&&!pending;
    }

    private void apply(){
        if(!apply.active)return;
        var next=draft.withMonarchs(draft.monarchs().withCandidateChance(chance()));
        if(creationCommit!=null){creationCommit.accept(next);baseline=next;draft=next;resultStatus="draft_applied";message="Rules saved for this new world.";return;}
        request=REQUESTS.incrementAndGet();started=System.nanoTime();pending=true;resultStatus="applying";message="Applying world rules...";
        PacketDistributor.sendToServer(new PowerPolicyNetwork.Apply(request,revision,next));refresh();
    }

    @Override public void tick(){
        if(pending&&System.nanoTime()-started>10_000_000_000L){pending=false;editable=false;conflict=true;resultStatus="timeout";message="No response. Reload the current world rules.";refresh();}
    }

    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partialTick){
        renderBackground(graphics,mouseX,mouseY,partialTick);super.render(graphics,mouseX,mouseY,partialTick);
        int span=Math.min(460,width-32),left=(width-span)/2;
        graphics.drawCenteredString(font,title,width/2,16,CivicTheme.TEXT);
        if (com.huntersandgates.release.Alpha1Profile.scopedAcquisitions()) {
            String routes=String.join(", ",MonarchRoster.definitions().stream()
                    .filter(job->com.huntersandgates.release.Alpha1Profile.permitsNewAdvancement(job.id()))
                    .map(MonarchRoster.Definition::name).toList());
            String description=(routes.isEmpty()?"No new advanced class route is enabled in this release."
                    :"Available route: "+routes+". Complete the native Job Change quest, trial and advancement requirements to select it.")
                    +(com.huntersandgates.release.Alpha1Profile.monarchsDevelopment()
                            ?" The other Alpha 2 campaigns remain closed while their progression is being completed."
                            :" Additional campaigns belong to later releases.")
                    +" Existing earned jobs and research remain preserved.";
            int y=48;
            for(var line:font.split(Component.literal(description),span)){
                if(y+font.lineHeight>height-40)break;
                graphics.drawString(font,line,left,y,CivicTheme.MUTED,false);y+=font.lineHeight+3;
            }
            return;
        }
        graphics.drawString(font,"NPC candidates per million (0 to 1000000)",left,77,CivicTheme.MUTED,false);
        int y=121;
        var text="Rare job routes: "+String.join(", ",MonarchRoster.definitions().stream().map(MonarchRoster.Definition::name).toList())
                +". Players must earn native Job Change eligibility; NPCs must complete their career trials. Native claims and limits still apply.";
        for(var line:font.split(Component.literal(text),span)){
            if(y+font.lineHeight>height-78)break;
            graphics.drawString(font,line,left,y,CivicTheme.MUTED,false);y+=font.lineHeight;
        }
        graphics.drawCenteredString(font,Component.literal(font.plainSubstrByWidth(message,span)),width/2,height-68,CivicTheme.MUTED);
    }

    @Override public void onClose(){PowerPolicyNetwork.setClientReceiver(null);minecraft.setScreen(parent);}
}
