package com.huntersandgates.equipment;

import com.huntersandgates.monarch.AuthorityFragmentRules;
import com.huntersandgates.monarch.MonarchRoster;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

/** A real, nonstackable discovery. Its data identifies an existing world record and grants nothing. */
public final class AuthorityFragmentItem extends Item {
    public static final String KEY = "huntersgates:authority_fragment";
    private static final Set<String> FIELDS = Set.of("schema", "fragment", "event", "monarch", "revision", "transaction", "receipt");
    public record Mark(UUID fragment, UUID event, String monarch, long revision, UUID transaction, UUID receipt) {
        public Mark {
            var nil = new UUID(0, 0);
            if (fragment == null || event == null || transaction == null || receipt == null
                    || nil.equals(fragment) || nil.equals(event) || nil.equals(transaction) || nil.equals(receipt)
                    || !AuthorityFragmentRules.MONARCHS.contains(monarch) || revision < 1)
                throw new IllegalArgumentException("Invalid Authority Fragment identity");
        }
    }
    public AuthorityFragmentItem(Properties properties) { super(properties); }

    public static Optional<Mark> read(ItemStack stack) {
        if (stack == null || !stack.is(ArtifactContent.AUTHORITY_FRAGMENT.get()) || stack.getCount() != 1)
            return Optional.empty();
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null) return Optional.empty();
        var root = custom.copyTag();
        if (!root.contains(KEY, Tag.TAG_COMPOUND)) return Optional.empty();
        var tag = root.getCompound(KEY);
        if (!tag.getAllKeys().equals(FIELDS) || !tag.contains("schema", Tag.TAG_INT) || tag.getInt("schema") != 1
                || !tag.contains("monarch", Tag.TAG_STRING) || !tag.contains("revision", Tag.TAG_LONG)
                || !tag.hasUUID("fragment") || !tag.hasUUID("event") || !tag.hasUUID("transaction") || !tag.hasUUID("receipt"))
            return Optional.empty();
        try {
            return Optional.of(new Mark(tag.getUUID("fragment"), tag.getUUID("event"), tag.getString("monarch"),
                    tag.getLong("revision"), tag.getUUID("transaction"), tag.getUUID("receipt")));
        } catch (IllegalArgumentException malformed) { return Optional.empty(); }
    }

    /** Used only after the shared owner has durably prepared the exact issuance or transfer. */
    public static ItemStack marked(Mark mark) {
        return withMark(new ItemStack(ArtifactContent.AUTHORITY_FRAGMENT.get()), mark);
    }
    /** Keep the exact original components and condition when custody changes. */
    public static ItemStack withMark(ItemStack original, Mark mark) {
        if (original == null || !original.is(ArtifactContent.AUTHORITY_FRAGMENT.get()) || original.getCount() != 1)
            throw new IllegalArgumentException("A single original Fragment is required");
        var stack = original.copy();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, root -> {
            var tag = new CompoundTag(); tag.putInt("schema", 1);
            tag.putUUID("fragment", mark.fragment()); tag.putUUID("event", mark.event());
            tag.putString("monarch", mark.monarch()); tag.putLong("revision", mark.revision());
            tag.putUUID("transaction", mark.transaction()); tag.putUUID("receipt", mark.receipt()); root.put(KEY, tag);
        });
        return stack;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        var mark = read(stack).orElse(null);
        if (mark == null) {
            lines.add(Component.literal("No authenticated discovery record.").withStyle(ChatFormatting.RED));
            return;
        }
        var name = MonarchRoster.byId(mark.monarch()).map(MonarchRoster.Definition::name).orElse(mark.monarch());
        lines.add(Component.literal(name + " compatibility").withStyle(ChatFormatting.LIGHT_PURPLE));
        lines.add(Component.literal("Attunement requires its earned Authority trial.").withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Trade the original through Hunter auctions.").withStyle(ChatFormatting.DARK_AQUA));
    }
}
