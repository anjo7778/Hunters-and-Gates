package com.huntersandgates.client.mixin;

import com.huntersandgates.society.NpcHubProgressionText;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Pinned SLHS NPC views consume server labels while their functional level data remains intact. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.client.HunterSocietyHubScreen", remap = false)
public abstract class NativeSocietyNpcProgressionMixin {
    @Shadow private CompoundTag view() { throw new AssertionError(); }
    @Shadow private int col(int designOffset) { throw new AssertionError(); }
    @Shadow private String fitTextToWidth(String text, int maxWidth) { throw new AssertionError(); }

    @ModifyArgs(method = "renderHunterProfile(Lnet/minecraft/client/gui/GuiGraphics;II)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/client/HunterSocietyHubScreen;"
                    + "drawKVAt(Lnet/minecraft/client/gui/GuiGraphics;IIILjava/lang/String;Ljava/lang/String;)V", ordinal = 0), require = 1)
    private void huntersgates$dossierExperience(Args args) {
        String label = view().getString(NpcHubProgressionText.LABEL_KEY);
        if (!NpcHubProgressionText.shortLabel(label).isEmpty()) {
            args.set(4, "Progression");
            args.set(5, label);
        }
    }

    @ModifyArg(method = "renderHunterProfile(Lnet/minecraft/client/gui/GuiGraphics;II)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/client/HunterSocietyHubScreen;"
                    + "fitTextToWidth(Ljava/lang/String;I)Ljava/lang/String;"), index = 0, require = 1)
    private String huntersgates$compactDossierExperience(String original) {
        CompoundTag row = view();
        return NpcHubProgressionText.dossierSummary(original, row.getInt("level"),
                row.getString(NpcHubProgressionText.LABEL_KEY));
    }

    @ModifyExpressionValue(method = "renderMyGuild(Lnet/minecraft/client/gui/GuiGraphics;II)V",
            at = @At(value = "INVOKE", target = "Ljava/lang/Integer;toString(I)Ljava/lang/String;"), require = 1)
    private String huntersgates$rosterExperience(String original, @Local(ordinal = 1) CompoundTag row) {
        return huntersgates$fitExperience(original, row, col(380) - col(340) - 6);
    }

    @ModifyExpressionValue(method = "renderRecruitment(Lnet/minecraft/client/gui/GuiGraphics;II)V",
            at = @At(value = "INVOKE", target = "Ljava/lang/Integer;toString(I)Ljava/lang/String;"), require = 1)
    private String huntersgates$recruitExperience(String original, @Local(ordinal = 1) CompoundTag row) {
        return huntersgates$fitExperience(original, row, col(415) - col(365) - 6);
    }

    @ModifyConstant(method = {"renderMyGuild(Lnet/minecraft/client/gui/GuiGraphics;II)V",
            "renderRecruitment(Lnet/minecraft/client/gui/GuiGraphics;II)V"},
            constant = @Constant(stringValue = "Lv"), require = 2)
    private String huntersgates$experienceHeading(String original) {
        CompoundTag view = view();
        for (String key : new String[]{"hunters", "rows"}) {
            var rows = view.getList(key, Tag.TAG_COMPOUND);
            for (int i = 0; i < Math.min(rows.size(), 4096); i++) {
                if (!rows.getCompound(i).getString(NpcHubProgressionText.SHORT_KEY).isEmpty()) return "Exp.";
            }
        }
        return original;
    }

    private String huntersgates$fitExperience(String original, CompoundTag row, int width) {
        String label = row.getString(NpcHubProgressionText.LABEL_KEY);
        String shortLabel = NpcHubProgressionText.shortLabel(label);
        if (shortLabel.isEmpty() || !shortLabel.equals(row.getString(NpcHubProgressionText.SHORT_KEY))) return original;
        return fitTextToWidth(shortLabel, Math.max(12, width));
    }
}
