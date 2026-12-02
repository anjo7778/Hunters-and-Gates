package com.huntersandgates.test.client;

import com.huntersandgates.client.appearance.AppearanceScreen;
import com.huntersandgates.client.controls.ControlPlan;
import com.huntersandgates.client.controls.ControlReviewScreen;
import com.huntersandgates.client.controls.NativeControlReview;
import com.huntersandgates.client.settings.PowerSettingsClient;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.neoforged.neoforge.client.settings.KeyModifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;

/** Disposable actual native-widget/options proof. No physical hardware input is claimed. */
public final class ControlReviewProbe {
    private static final Set<String> RUN=Set.of("key.sprint","key.parcool.FastRun");
    private static final Map<String,Object> evidence=new LinkedHashMap<>();
    private static final Map<String,Object> screenshots=new LinkedHashMap<>();
    private static ControlPlan.Snapshot original;
    private static ControlPlan.Review reviewed;
    private static Screen parent;
    private static int oldScale;
    private static boolean restored;
    private ControlReviewProbe() {}
    private static void require(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    private static ControlReviewScreen screen(Minecraft mc){
        if(!(mc.screen instanceof ControlReviewScreen value))throw new IllegalStateException("Control review screen absent");return value;
    }
    private static KeyMapping mapping(Minecraft mc,String id){
        return Arrays.stream(mc.options.keyMappings).filter(k->k.getName().equals(id)).findFirst().orElseThrow();
    }
    private static void set(Minecraft mc,String id,ControlPlan.Chord value){
        var key=mapping(mc,id);key.setDown(false);while(key.consumeClick()){}
        key.setKeyModifierAndCode(KeyModifier.valueOf(value.modifier()),InputConstants.getKey(value.key()));KeyMapping.resetMapping();
    }
    private static void click(Minecraft mc,String label){
        var button=mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b->b.getMessage().getString().equals(label)).findFirst().orElseThrow(()->new IllegalStateException("Missing native button: "+label));
        require(button.active&&button.visible,"Native control button disabled: "+label);
        require(mc.screen.mouseClicked(button.getX()+button.getWidth()/2.0,button.getY()+button.getHeight()/2.0,0),"Native button did not accept mouse event: "+label);
        if(mc.screen!=null)mc.screen.mouseReleased(button.getX()+button.getWidth()/2.0,button.getY()+button.getHeight()/2.0,0);
    }
    private static void requireRunningChords(ControlPlan.Snapshot current,String stage){
        for(String id:RUN)require(current.get(id).chord().equals(original.get(id).chord()),stage+" split the shared Sprint / Fast Run input: "+id);
    }
    public static void begin(Minecraft mc){
        require(original==null,"Control fixture already started");
        original=NativeControlReview.snapshot(mc);parent=mc.screen;oldScale=mc.options.guiScale().get();
        var run=original.get("key.sprint").chord();
        require(run.equals(original.get("key.parcool.FastRun").chord())&&run.modifier().equals("NONE")
                &&original.modifierKeys().get("CONTROL").contains(run.key()),"Native fixture lost the shared control carrier");
        require(mapping(mc,"key.parcool.FastRun").hasKeyModifierConflict(mapping(mc,"key.parcool.Enable")),
                "Native fixture no longer exercises the Enable ParCool modifier-carrier diagnostic");
        evidence.put("original_snapshot",original);PowerSettingsClient.openWorld(parent);
    }
    public static void enter(Minecraft mc){
        click(mc,"Controls");reviewed=screen(mc).review();
        require(reviewed.changes().size()>1,"Combined native control fixture needs real overlapping actions");
        require(reviewed.changes().stream().noneMatch(c->c.ids().stream().anyMatch(RUN::contains)),
                "Review proposed splitting the intentional Sprint / Fast Run input");
        require(NativeControlReview.snapshot(mc).equals(original),"Opening the review changed controls");
        evidence.put("review_changes",reviewed.changes());
    }
    /** A duplicate mod registration must leave manual recovery links usable.
     * Duplicate only the disposable options inventory; restore the exact array.
     */
    public static void duplicateInventory(Minecraft mc){
        var real=mc.options.keyMappings;Screen previous=mc.screen;
        var duplicated=Arrays.copyOf(real,real.length+1);duplicated[real.length]=real[0];
        try{
            mc.options.keyMappings=duplicated;
            var unavailable=new ControlReviewScreen(previous);mc.setScreen(unavailable);
            require(unavailable.review()==null&&unavailable.status().contains("Duplicate native mapping names"),"Duplicate mapping did not become a recoverable review diagnostic");
            var apply=unavailable.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(b->b.getMessage().getString().startsWith("Apply ")).findFirst().orElseThrow();
            require(!apply.active,"Duplicate inventory retained Apply");
            click(mc,"Key Binds...");require(mc.screen instanceof KeyBindsScreen,"Duplicate diagnostic lost native editor access");
            mc.screen.onClose();require(mc.screen==unavailable,"Native editor did not return to duplicate diagnostic");
            click(mc,"Appearance...");require(mc.screen instanceof AppearanceScreen,"Duplicate diagnostic lost appearance access");
            mc.screen.onClose();require(mc.screen==unavailable,"Appearance did not return to duplicate diagnostic");
            click(mc,"Done");require(mc.screen==previous,"Duplicate diagnostic lost Done");
            evidence.put("duplicate_inventory_recovery",Map.of("review_unavailable",true,"apply_disabled",true,
                    "native_editor_accessible",true,"appearance_accessible",true,"done_returned",true));
        }finally{
            mc.options.keyMappings=real;mc.setScreen(previous);
            // Native Key Binds saves on close; restore its real inventory on disk.
            mc.options.save();
        }
        require(NativeControlReview.snapshot(mc).equals(original),"Duplicate inventory probe altered actual bindings");
        try{NativeControlReview.requirePersisted(mc,List.of(),true);}catch(Exception ex){throw new IllegalStateException("Duplicate inventory disk cleanup failed",ex);}
        evidence.put("duplicate_inventory_restored",true);
    }
    public static void scale(Minecraft mc,int scale){
        mc.options.guiScale().set(scale);mc.resizeDisplay();
        require(screen(mc).fits(),"Control review does not fit native GUI scale "+scale);
    }
    /** Call after at least one real render following open/scale/page. */
    public static void capture(Minecraft mc,Path output,String name){
        var ui=screen(mc);require(ui.fits(),"Control rows overlap navigation or footer");
        try{
            String filename="phase2_controls_"+name+".png";Path file=output.resolve(filename);
            try(NativeImage frame=Screenshot.takeScreenshot(mc.getMainRenderTarget())){frame.writeToFile(file);}
            screenshots.put(name,Map.of("file",filename,"sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))),
                    "gui_width",ui.width,"gui_height",ui.height,"gui_scale",mc.options.guiScale().get(),
                    "page",ui.page(),"pages",ui.pages(),"visible_rows",ui.visibleRows(),"fits",ui.fits()));
            evidence.put("screenshots",screenshots);
        }catch(Exception ex){throw new IllegalStateException("Control review framebuffer",ex);}
    }
    public static void nextPage(Minecraft mc){
        int page=screen(mc).page();click(mc,"Next");require(screen(mc).page()==page+1,"Native next-page widget did not advance");
    }
    public static void previousPage(Minecraft mc){
        int page=screen(mc).page();click(mc,"Previous");require(screen(mc).page()==page-1,"Native previous-page widget did not return");
    }
    public static void rejectStale(Minecraft mc){
        var ui=screen(mc);var untouched=original.bindings().stream().filter(b->b.id().equals("key.huntersgates.appearance")).findFirst().orElseThrow();
        // One personal edit after preview must invalidate the entire pending review.
        set(mc,untouched.id(),reviewed.changes().getFirst().after());
        var edited=NativeControlReview.snapshot(mc);evidence.put("stale_before_snapshot",edited);
        try{
            click(mc,"Apply "+reviewed.changes().size());
            evidence.put("stale_after_snapshot",NativeControlReview.snapshot(mc));evidence.put("stale_rejection",ui.status());
            require(ui.status().startsWith("Bindings changed."),"Stale native proposal was not rejected");
            require(edited.equals(NativeControlReview.snapshot(mc)),"Rejected review changed native controls");
        }finally{set(mc,untouched.id(),untouched.chord());}
        click(mc,"Refresh");require(screen(mc).review().equals(reviewed),"Refresh did not recover unchanged proposal");
    }
    public static void apply(Minecraft mc){
        click(mc,"Apply "+reviewed.changes().size());
        require(screen(mc).receipt()!=null,"Native Apply did not create an undo receipt: "+screen(mc).status());
        var current=NativeControlReview.snapshot(mc);var expected=new HashMap<String,ControlPlan.Chord>();
        requireRunningChords(current,"Apply");
        for(var change:reviewed.changes())for(String id:change.ids())expected.put(id,change.after());
        for(var binding:original.bindings())require(current.get(binding.id()).chord().equals(expected.getOrDefault(binding.id(),binding.chord())),"Apply modified an unrelated key or missed a selected key: "+binding.id());
        evidence.put("applied_snapshot",current);evidence.put("applied_saved_bindings",savedBindings(mc));
        try{NativeControlReview.requirePersisted(mc,reviewed.changes(),true);}catch(Exception ex){throw new IllegalStateException(ex);}
    }
    public static void undoWithPersonalEdit(Minecraft mc){
        var group=reviewed.changes().getFirst();String edited=group.ids().getFirst();
        var unbound=new ControlPlan.Chord("key.keyboard.unknown","NONE");
        set(mc,edited,unbound);mc.options.save();
        evidence.put("personal_edit_id",edited);evidence.put("personal_edit_chord",unbound);evidence.put("skipped_personal_group",group.ids());
        evidence.put("after_personal_edit_snapshot",NativeControlReview.snapshot(mc));
        click(mc,"Undo");
        var current=NativeControlReview.snapshot(mc);
        requireRunningChords(current,"Undo");
        for(var binding:original.bindings()){
            var expected=edited.equals(binding.id())?unbound:group.ids().contains(binding.id())?group.after():binding.chord();
            require(current.get(binding.id()).chord().equals(expected),"Undo lost later personal edit or changed unrelated key: "+binding.id());
        }
        evidence.put("undone_snapshot",current);evidence.put("undone_saved_bindings",savedBindings(mc));
    }
    public static void nativeLinks(Minecraft mc){
        var ui=screen(mc);click(mc,"Key Binds...");require(mc.screen instanceof KeyBindsScreen,"Native Key Binds link failed");
        mc.screen.onClose();require(mc.screen==ui,"Native Key Binds did not return to review");evidence.put("native_editor_returned",true);
        click(mc,"Appearance...");require(mc.screen instanceof AppearanceScreen,"Appearance link failed");
        mc.screen.onClose();require(mc.screen==ui,"Appearance did not return to review");evidence.put("appearance_returned",true);
    }
    private static Map<String,String> savedBindings(Minecraft mc){
        try{
            var values=new TreeMap<String,String>();
            for(String line:Files.readAllLines(mc.gameDirectory.toPath().resolve("options.txt"))){
                int colon=line.indexOf(':');if(colon>0&&line.startsWith("key_"))values.put(line.substring(0,colon),line.substring(colon+1));
            }return Map.copyOf(values);
        }catch(Exception ex){throw new IllegalStateException("Cannot inspect actual saved native options",ex);}
    }
    public static void finish(Minecraft mc){
        cleanup(mc);require(NativeControlReview.snapshot(mc).equals(original),"Disposable control fixture did not restore native bindings");
        evidence.put("restored_snapshot",NativeControlReview.snapshot(mc));evidence.put("restored_saved_bindings",savedBindings(mc));
    }
    public static void cleanup(Minecraft mc){
        if(original==null||restored)return;
        var current=NativeControlReview.snapshot(mc);
        for(var binding:original.bindings())if(!current.get(binding.id()).chord().equals(binding.chord()))set(mc,binding.id(),binding.chord());
        mc.options.guiScale().set(oldScale);mc.options.save();mc.setScreen(parent);mc.resizeDisplay();restored=true;
    }
    public static Map<String,Object> evidence(){return Map.copyOf(evidence);}
}
