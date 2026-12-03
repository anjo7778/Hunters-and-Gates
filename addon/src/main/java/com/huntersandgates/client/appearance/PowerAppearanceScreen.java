package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.AppearanceNetwork;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.appearance.PowerIconCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Cosmetic-only editor. All changes remain local until an explicit server-validated Apply. */
public final class PowerAppearanceScreen extends Screen {
    private SansAppearance baseline;
    private SansAppearance draft;
    private SansAppearance.Channel channel = SansAppearance.Channel.EYE;
    private AppearancePreview.Stage stage = AppearancePreview.Stage.FIRE;
    private String status;
    private boolean pending, refreshing, validHex = true, compact;
    private int waitingTicks, left, top, panelWidth, previewWidth, right, rightWidth;
    private EditBox hex;
    private Button apply;
    private ColorSlider red, green, blue, intensity;
    private final List<AbstractWidget> editable = new ArrayList<>();

    public PowerAppearanceScreen(SansAppearance profile, String status) {
        super(Component.literal("Power Appearance Studio"));
        baseline = draft = profile;
        this.status = status;
    }

    @Override protected void init() {
        editable.clear();
        compact = width < 290 || height < 216;
        if (compact) {
            addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose())
                    .bounds(width/2-45, Math.max(4,height-25), 90, 20).build());
            return;
        }
        panelWidth = Math.min(480, width-16);
        left = (width-panelWidth)/2;
        top = (height-204)/2;
        previewWidth = Math.max(100, panelWidth*42/100);
        right = left+previewWidth+16;
        rightWidth = left+panelWidth-right-8;
        int pWidth = (panelWidth-20)/5;
        List<String> presets = SansAppearance.presetIds();
        for (int i=0;i<presets.size();i++) {
            String id=presets.get(i);
            String name=id.substring(0,1).toUpperCase(Locale.ROOT)+id.substring(1);
            button(name,left+8+i*pWidth,top+23,pWidth-3,18,() -> {
                draft=SansAppearance.preset(id); refresh(); status="Preset loaded. Apply to save.";
            });
        }
        button("Idle",left+8,top+48,(previewWidth-14)/3,18,() -> stage=AppearancePreview.Stage.IDLE);
        button("Charge",left+8+(previewWidth-14)/3,top+48,(previewWidth-14)/3,18,() -> stage=AppearancePreview.Stage.CHARGE);
        button("Fire",left+8+2*((previewWidth-14)/3),top+48,(previewWidth-14)/3,18,() -> stage=AppearancePreview.Stage.FIRE);
        button("<",right,top+47,20,18,() -> cycle(-1));
        button(">",right+rightWidth-20,top+47,20,18,() -> cycle(1));
        hex = new EditBox(font,right+1,top+70,rightWidth-2,18,Component.literal("RGB hex color"));
        hex.setMaxLength(7);
        hex.setResponder(this::hexChanged);
        editable.add(addRenderableWidget(hex));
        red=slider(16,top+92);
        green=slider(8,top+112);
        blue=slider(0,top+132);
        intensity=slider(-1,top+152);
        int half=(rightWidth-4)/2;
        apply=Button.builder(Component.literal("Apply"),b->save())
                .bounds(right,top+176,half,20).build();
        addRenderableWidget(apply);
        button("Revert",right+half+4,top+176,half,20,() -> {
            draft=baseline; refresh(); status="Unsaved changes reverted.";
        });
        addRenderableWidget(Button.builder(Component.literal("FX: "+ClientVisualSettings.quality().label()),b->{
            var next=ClientVisualSettings.quality().next();
            if(ClientVisualSettings.set(next)) {
                b.setMessage(Component.literal("FX: "+next.label()));
                status="Local FX quality saved. Core warnings unchanged.";
            } else status="Unable to save local FX quality.";
        }).bounds(left+8,top+154,previewWidth-12,18).build());
        addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose())
                .bounds(left+8,top+176,previewWidth-12,20).build());
        refresh();
    }

    private void button(String name, int x,int y,int w,int h,Runnable action) {
        Button button=Button.builder(Component.literal(name),b->action.run()).bounds(x,y,w,h).build();
        editable.add(addRenderableWidget(button));
    }

    private ColorSlider slider(int shift,int y) {
        ColorSlider slider=new ColorSlider(right,y,rightWidth,18,shift);
        editable.add(addRenderableWidget(slider));
        return slider;
    }

    private void cycle(int direction) {
        var channels=SansAppearance.Channel.values();
        channel=channels[Math.floorMod(channel.ordinal()+direction,channels.length)];
        refresh();
    }

    private void hexChanged(String value) {
        if (refreshing || pending) return;
        validHex=value.matches("#?[0-9a-fA-F]{6}");
        if (validHex) {
            draft=draft.withColor(channel,SansAppearance.parseRgb(value));
            refreshSliders();
            status="Unsaved changes.";
        } else status="Enter six RGB hex digits.";
        updateButtons();
    }

    private void refreshSliders() {
        red.sync(); green.sync(); blue.sync(); intensity.sync();
    }

    private void refresh() {
        if (compact || hex==null) return;
        refreshing=true;
        try {
            hex.setValue(SansAppearance.hex(draft.rgb(channel)));
            validHex=true;
            refreshSliders();
        } finally { refreshing=false; }
        updateButtons();
    }

    private void updateButtons() {
        if (compact || apply==null) return;
        for (AbstractWidget widget:editable) widget.active=!pending;
        hex.setEditable(!pending);
        apply.active=!pending && validHex && !draft.equals(baseline);
    }

    private void save() {
        if (pending || !validHex || draft.equals(baseline)) return;
        if (minecraft==null || minecraft.getConnection()==null
                || !minecraft.getConnection().hasChannel(AppearanceNetwork.Save.TYPE.id())) {
            status="Server does not support the appearance editor.";
            return;
        }
        pending=true;
        waitingTicks=0;
        status="Saving...";
        updateButtons();
        try {
            PacketDistributor.sendToServer(new AppearanceNetwork.Save(baseline.encode(),draft.encode()));
        } catch (RuntimeException unavailable) {
            pending=false;
            status="Connection unavailable. Changes not confirmed.";
            updateButtons();
        }
    }

    public void receive(AppearanceNetwork.State state) {
        if (!pending) return;
        pending=false;
        var authoritative=SansAppearance.decode(state.encoded());
        if (authoritative.isPresent()) {
            SansAppearance received=authoritative.get();
            // On a stale edit, the server returns the newer profile; require a
            // deliberate new edit rather than silently overwriting that profile.
            if (state.success() || !received.equals(baseline)) {
                baseline=draft=received;
            }
        }
        status=state.message();
        refresh();
    }

    @Override public void tick() {
        if (pending && ++waitingTicks>120) {
            pending=false;
            status="No confirmation. Reopen editor to refresh.";
            updateButtons();
        }
    }

    // These screens draw their own backdrop. Screen.render invokes the
    // vanilla background/blur before its widgets; do not blur our own art.
    @Override public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float partialTick) {}

    @Override public boolean isPauseScreen() { return false; }

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick) {
        g.fill(0,0,width,height,0xDD080B12);
        if (compact) {
            g.drawCenteredString(font,"Power Appearance Studio",width/2,Math.max(6,height/3-10),0xFFF1F5FF);
            g.drawCenteredString(font,"Reduce GUI scale to open the editor.",width/2,height/3+7,0xFFC1CBDA);
            super.render(g,mouseX,mouseY,partialTick);
            return;
        }
        g.fill(left,top,left+panelWidth,top+204,0xFF111826);
        g.renderOutline(left,top,panelWidth,204,0xFF4D5F77);
        g.fill(left+1,top+1,left+panelWidth-1,top+3,draft.opaqueArgb(SansAppearance.Channel.EYE));
        SystemIcons.draw(g,PowerIconCatalog.Icon.SANS,left+8,top+5,15,draft.opaqueArgb(SansAppearance.Channel.EYE));
        g.drawString(font,"POWER APPEARANCE / SANS",left+27,top+9,0xFFF2F5FA,false);
        String state=draft.equals(baseline)?"Saved":"Draft";
        g.drawString(font,state,left+panelWidth-font.width(state)-9,top+9,0xFFB9C7DB,false);
        AppearancePreview.scene(g,draft,stage,left+8,top+69,previewWidth-12,83);
        g.drawString(font,"Mask preview",left+10,top+72,0xFFBAC9DD,false);
        String name=channel.id().replace('_',' ');
        name=name.substring(0,1).toUpperCase(Locale.ROOT)+name.substring(1);
        g.drawCenteredString(font,name,right+rightWidth/2,top+52,0xFFE7EFFD);
        String msg=font.plainSubstrByWidth(status==null?"":status,panelWidth-18);
        // The status sits above the panel, outside controls.
        g.drawString(font,msg,left+8,Math.max(0,top-10),0xFFE3E9F5,false);
        super.render(g,mouseX,mouseY,partialTick);
    }

    private final class ColorSlider extends AbstractSliderButton {
        private final int shift;
        ColorSlider(int x,int y,int w,int h,int shift) {
            super(x,y,w,h,Component.empty(),0);
            this.shift=shift;
        }
        void sync() {
            value=shift==-1?(draft.intensity()-.1)/.9:((draft.rgb(channel)>>shift)&255)/255.0;
            value=Math.max(0,Math.min(1,value));
            updateMessage();
        }
        @Override protected void updateMessage() {
            String label=switch(shift){case 16->"Red";case 8->"Green";case 0->"Blue";default->"Glow";};
            int number=shift==-1?10+(int)Math.round(value*90):(int)Math.round(value*255);
            setMessage(Component.literal(label+" "+number+(shift==-1?"%":"")));
        }
        @Override protected void applyValue() {
            if (refreshing || pending) return;
            if (shift==-1) draft=draft.withIntensity((10+Math.round(value*90))/100.0);
            else {
                int rgb=draft.rgb(channel);
                rgb=(rgb & ~(255<<shift)) | ((int)Math.round(value*255)<<shift);
                draft=draft.withColor(channel,rgb);
            }
            refreshing=true;
            try { hex.setValue(SansAppearance.hex(draft.rgb(channel)));validHex=true; }
            finally {refreshing=false;}
            status="Unsaved changes.";
            updateButtons();
        }
    }
}
