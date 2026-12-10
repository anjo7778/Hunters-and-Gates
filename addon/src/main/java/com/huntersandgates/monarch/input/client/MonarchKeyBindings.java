package com.huntersandgates.monarch.input.client;

import com.huntersandgates.monarch.input.MonarchInputArbiter.Action;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** Generic normally rebindable Minecraft mappings, shared by future Monarch
 * profiles. The server's actual current profile supplies their behavior.
 * Register on the native client mod bus only after ranged adoption integration.
 * No hardware macro, Epic Fight R mapping or gameplay permission is created. */
public final class MonarchKeyBindings {
    private static final String CATEGORY="key.categories.huntersgates.monarch";
    private static final EnumMap<Action,KeyMapping> MAPPINGS=new EnumMap<>(Action.class);
    static {
        for(var action:Action.values())MAPPINGS.put(action,new KeyMapping(
                "key.huntersgates.monarch.position_"+action.position,KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_F13+action.position-1,CATEGORY));
    }
    private MonarchKeyBindings() {}
    public static KeyMapping mapping(Action action){return MAPPINGS.get(action);}
    public static Map<Action,KeyMapping> mappings(){return Collections.unmodifiableMap(MAPPINGS);}
    public static void register(RegisterKeyMappingsEvent event){MAPPINGS.values().forEach(event::register);}
}
