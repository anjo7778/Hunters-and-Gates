package com.huntersandgates.client.controls;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;
import java.util.*;

/** Native options adapter. Preview is read-only; Apply is checked again immediately before mutation. */
public final class NativeControlReview {
    private NativeControlReview() {}
    public static ControlPlan.Snapshot snapshot(Minecraft mc) {
        var contexts=new LinkedHashMap<String,IKeyConflictContext>();var bindings=new ArrayList<ControlPlan.Binding>();
        for(var key:mc.options.keyMappings){
            var context=key.getKeyConflictContext();
            String id=context.getClass().getName()+":"+context;
            contexts.put(id,context);
            bindings.add(new ControlPlan.Binding(key.getName(),key.getDisplayName().getString(),
                    new ControlPlan.Chord(key.getKey().getName(),key.getKeyModifier().name()),id));
        }
        bindings.sort(Comparator.comparing(ControlPlan.Binding::id));
        var overlaps=new HashSet<ControlPlan.ContextPair>();var inGame=new HashSet<String>();
        contexts.forEach((a,x)->{
            if(x.conflicts(KeyConflictContext.IN_GAME)||KeyConflictContext.IN_GAME.conflicts(x))inGame.add(a);
            contexts.forEach((b,y)->{if(x.conflicts(y)||y.conflicts(x))overlaps.add(ControlPlan.ContextPair.of(a,b));});
        });
        var modifierKeys=new HashMap<String,Set<String>>();
        for(var modifier:KeyModifier.values()){
            var names=new HashSet<String>();for(var key:modifier.codes())names.add(key.getName());
            modifierKeys.put(modifier.name(),names);
        }
        return new ControlPlan.Snapshot(bindings,overlaps,inGame,modifierKeys);
    }
    public static ControlPlan.Review review(Minecraft mc) {
        // Suggestions use only real native key codes, then check ALL current mappings.
        // No F10 (mouse skill-wheel preference), reserved Minecraft keys or extra mouse hardware assumption.
        int[] codes={GLFW.GLFW_KEY_GRAVE_ACCENT,GLFW.GLFW_KEY_LEFT_BRACKET,GLFW.GLFW_KEY_RIGHT_BRACKET,
                GLFW.GLFW_KEY_COMMA,GLFW.GLFW_KEY_PERIOD,GLFW.GLFW_KEY_SEMICOLON,GLFW.GLFW_KEY_APOSTROPHE,
                GLFW.GLFW_KEY_BACKSLASH,GLFW.GLFW_KEY_MINUS,GLFW.GLFW_KEY_EQUAL,
                GLFW.GLFW_KEY_F6,GLFW.GLFW_KEY_F7,GLFW.GLFW_KEY_F8,GLFW.GLFW_KEY_F9,
                GLFW.GLFW_KEY_HOME,GLFW.GLFW_KEY_END,GLFW.GLFW_KEY_PAGE_UP,GLFW.GLFW_KEY_PAGE_DOWN,
                GLFW.GLFW_KEY_INSERT,GLFW.GLFW_KEY_DELETE,
                GLFW.GLFW_KEY_KP_0,GLFW.GLFW_KEY_KP_1,GLFW.GLFW_KEY_KP_2,GLFW.GLFW_KEY_KP_3,
                GLFW.GLFW_KEY_KP_4,GLFW.GLFW_KEY_KP_5,GLFW.GLFW_KEY_KP_6,GLFW.GLFW_KEY_KP_7,
                GLFW.GLFW_KEY_KP_8,GLFW.GLFW_KEY_KP_9};
        var candidates=Arrays.stream(codes).mapToObj(code->InputConstants.Type.KEYSYM.getOrCreate(code).getName()).toList();
        return ControlPlan.suggest(snapshot(mc),candidates);
    }
    public static ControlPlan.Receipt apply(Minecraft mc,ControlPlan.Review review,List<ControlPlan.Change> selected) {
        ControlPlan.validate(review,selected,snapshot(mc));
        write(mc,selected);
        return new ControlPlan.Receipt(review.source(),selected);
    }
    public static ControlPlan.Undo undo(Minecraft mc,ControlPlan.Receipt receipt) {
        var source=snapshot(mc);var undo=ControlPlan.safeUndo(receipt,source);
        if(!source.equals(snapshot(mc)))throw new IllegalStateException("Bindings changed. Review Undo again.");
        if(!undo.changes().isEmpty())write(mc,undo.changes());
        return undo;
    }
    private static KeyMapping mapping(Minecraft mc,String id){
        return Arrays.stream(mc.options.keyMappings).filter(k->k.getName().equals(id)).findFirst().orElseThrow();
    }
    private static void set(Minecraft mc,ControlPlan.Change change,boolean after){
        var chord=after?change.after():change.before();
        for(String id:change.ids()){
            var key=mapping(mc,id);key.setDown(false);while(key.consumeClick()){}
            key.setKeyModifierAndCode(KeyModifier.valueOf(chord.modifier()),InputConstants.getKey(chord.key()));
        }
    }
    private static void write(Minecraft mc,List<ControlPlan.Change> changes){
        NativeOptionsFile.save(mc.gameDirectory.toPath().resolve("options.txt"),nativeRows(mc),expectedBindings(mc,changes,true),
                ()->{changes.forEach(change->set(mc,change,true));KeyMapping.resetMapping();},
                ()->{changes.forEach(change->set(mc,change,false));KeyMapping.resetMapping();
                    for(var change:changes)for(String id:change.ids()){
                        var key=mapping(mc,id);
                        if(!key.getKey().getName().equals(change.before().key())||!key.getKeyModifier().name().equals(change.before().modifier()))
                            throw new IllegalStateException("Native binding restoration was not retained");
                    }
                },mc.options::save);
    }
    private static Map<String,String> expectedBindings(Minecraft mc,List<ControlPlan.Change> changes,boolean after){
        var bindings=new HashMap<String,String>();
        for(var key:mc.options.keyMappings)bindings.put("key_"+key.getName(),key.saveString()
                +(key.getKeyModifier()==KeyModifier.NONE?"":":"+key.getKeyModifier().name()));
        for(var change:changes){
            var chord=after?change.after():change.before();
            String value=chord.key()+(chord.modifier().equals("NONE")?"":":"+chord.modifier());
            for(String id:change.ids())bindings.put("key_"+id,value);
        }
        return Map.copyOf(bindings);
    }
    /** Exact tail sections written by pinned Options.processOptionsForge/save.
     * Read native enum identities; do not invent a marker or serialize options.
     */
    private static Set<String> nativeRows(Minecraft mc){
        var rows=new HashSet<String>();rows.add("version");
        for(var source:net.minecraft.sounds.SoundSource.values())rows.add("soundCategory_"+source.getName());
        for(var part:net.minecraft.world.entity.player.PlayerModelPart.values())rows.add("modelPart_"+part.getId());
        if(mc.getWindow().getPreferredFullscreenVideoMode().isPresent())rows.add("fullscreenResolution");
        return Set.copyOf(rows);
    }
    /** Read all native bindings and tail sections because Options.save suppresses I/O failures. */
    public static void requirePersisted(Minecraft mc,List<ControlPlan.Change> changes,boolean after)throws java.io.IOException{
        NativeOptionsFile.verify(mc.gameDirectory.toPath().resolve("options.txt"),nativeRows(mc),expectedBindings(mc,changes,after));
    }
    public static String display(ControlPlan.Chord chord){
        var key=InputConstants.getKey(chord.key());
        return KeyModifier.valueOf(chord.modifier()).getCombinedName(key,key::getDisplayName).getString();
    }
}
