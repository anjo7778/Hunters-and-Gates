package com.huntersandgates.immersion;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * Initial wearable palette prototypes using the native leather models.
 * Never overwrites an NPC's equipment or issues gameplay items automatically.
 */
public final class ProfessionUniforms {
    public enum Outfit {
        ASSOCIATION("Association", 0x252B36, 0x242731, 0x242731, 0x171B20, false),
        POLICE("Police", 0x172C4E, 0x1B3454, 0x1A273B, 0x171B20, true),
        MILITARY("Military", 0x4B5940, 0x59634A, 0x424D39, 0x34382C, true),
        GATE_MINER("Gate miner", 0xE8B23D, 0xBB8332, 0x3B4145, 0x303339, true),
        COLLECTOR("Material collector", 0x386B70, 0x4A7779, 0x353D40, 0x282D31, true),
        PORTER("Porter", 0x505963, 0x626F7A, 0x424A50, 0x383D43, false),
        MEDICAL("Medical", 0xE8F1F2, 0xE6EEF0, 0x56878F, 0xE2E7E8, false),
        PRESS("Press", 0x887764, 0x53677B, 0x42464C, 0x302D29, false);

        public final String label;
        final int head, chest, legs, feet;
        final boolean helmet;
        Outfit(String label, int head, int chest, int legs, int feet, boolean helmet) {
            this.label = label;
            this.head = head; this.chest = chest; this.legs = legs; this.feet = feet; this.helmet = helmet;
        }
    }
    private ProfessionUniforms() {}

    /** Wardrobe selection only; does not grant or overwrite real equipment. */
    public static Outfit forCareer(com.huntersandgates.society.life.LifeState.Career career) {
        if (career == null) return null;
        return switch (career) {
            case ASSOCIATION -> Outfit.ASSOCIATION;
            case POLICE_OFFICER -> Outfit.POLICE;
            case SOLDIER -> Outfit.MILITARY;
            case GATE_MINER -> Outfit.GATE_MINER;
            case MATERIAL_COLLECTOR -> Outfit.COLLECTOR;
            case PORTER -> Outfit.PORTER;
            case MEDICAL_WORKER -> Outfit.MEDICAL;
            case REPORTER -> Outfit.PRESS;
            default -> null;
        };
    }

    public static List<ItemStack> preview(Outfit outfit) {
        var top = piece(Items.LEATHER_CHESTPLATE, outfit.label + " uniform jacket (preview)", outfit.chest);
        var legs = piece(Items.LEATHER_LEGGINGS, outfit.label + " uniform trousers (preview)", outfit.legs);
        var feet = piece(Items.LEATHER_BOOTS, outfit.label + " uniform shoes (preview)", outfit.feet);
        if (!outfit.helmet) return List.of(top, legs, feet);
        return List.of(piece(Items.LEATHER_HELMET, outfit.label + " headgear (preview)", outfit.head), top, legs, feet);
    }

    private static ItemStack piece(Item item, String name, int rgb) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb, false));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }
}
