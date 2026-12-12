package com.huntersandgates.classes;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.society.SocietyPowerAccess;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Native class is the only source of ordinary contributed skills. Owns no class, rank or resources. */
public final class HunterClassAccess {
    private static final Map<ServerPlayer, String> OBSERVED_CLASS = new WeakHashMap<>();
    private HunterClassAccess() {}

    public static Optional<HunterRole> role(LivingEntity actor) {
        if (actor instanceof HunterEntity hunter)
            return HunterRole.fromSocietyClass(SocietyPowerAccess.isManaged(hunter)
                    ?SocietyPowerAccess.hunterClass(hunter)
                    :hunter.getEntityData().get(HunterEntity.DATA_HunterClass));
        return actor == null ? Optional.empty()
                : HunterRole.fromNativeId(NativeHunterAccess.hunterClass(actor).toString());
    }

    public static boolean permits(LivingEntity actor, String ability) {
        var definition=PowerCatalog.get().abilities().get(ability);
        return definition!=null&&(role(actor).filter(r -> r.permits(ability)).isPresent()
                ||HunterAdvancements.permits(actor,definition)
                ||actor instanceof ServerPlayer p&&(com.huntersandgates.families.sans.JudgmentHall.trialSkills(p).contains(ability)
                    ||com.huntersandgates.families.sans.ranged.RangedJobTrial.trialSkills(p).contains(ability)));
    }

    public static boolean permitsFamily(LivingEntity actor, String family) {
        return skills(actor).stream()
                .anyMatch(a -> a != null && a.family().equals(family));
    }

    /** Internal effect/cooldown compatibility key, derived from class without a family draw or claim. */
    public static Optional<String> primaryFamily(HunterRole role) {
        return role.skills().stream().map(id -> PowerCatalog.get().abilities().get(id))
                .filter(java.util.Objects::nonNull).map(PowerCatalog.Ability::family).findFirst();
    }

    public static Optional<String> primaryFamily(LivingEntity actor) {
        var advanced=HunterAdvancements.presentationDefinition(actor).map(d->d.npcFamilyId()).filter(s->!s.isBlank());
        return advanced.isPresent()?advanced:role(actor).flatMap(HunterClassAccess::primaryFamily);
    }

    public static java.util.List<PowerCatalog.Ability> skills(LivingEntity actor) {
        var result=new java.util.LinkedHashMap<String,PowerCatalog.Ability>();
        role(actor).stream().flatMap(r -> r.skills().stream())
                .map(id -> PowerCatalog.get().abilities().get(id))
                .filter(java.util.Objects::nonNull).forEach(a->result.put(a.id(),a));
        HunterAdvancements.definition(actor).ifPresent(job->PowerCatalog.get().abilities().values().stream()
                .filter(a->HunterAdvancements.supports(job,a)&&(!(actor instanceof ServerPlayer)
                        ||!com.huntersandgates.monarch.MonarchTechniques.npcOnly(a.id())))
                .forEach(a->result.put(a.id(),a)));
        if(actor instanceof ServerPlayer player){
            var temporary=new LinkedHashSet<>(com.huntersandgates.families.sans.JudgmentHall.trialSkills(player));
            temporary.addAll(com.huntersandgates.families.sans.ranged.RangedJobTrial.trialSkills(player));
            for(String id:temporary){
                var ability=PowerCatalog.get().abilities().get(id);if(ability!=null)result.put(id,ability);
            }
        }
        return java.util.List.copyOf(result.values());
    }

    /**
     * Reconcile through SLR's learned-skill/slot APIs. Archive only this addon's
     * retired skills before removing them. Native and other mods' skills, class,
     * rank, mana and every existing family/progression attachment stay intact.
     */
    public static boolean ensurePlayer(ServerPlayer player) {
        if (!player.server.isSameThread() || !NativeHunterAccess.isAvailable(player)
                || !player.isAlive() || player.isRemoved() || player.isSpectator()) return false;
        String current = NativeHunterAccess.hunterClass(player).toString();
        if (!current.equals(OBSERVED_CLASS.put(player, current))) PowerCombat.refreshClassSkills(player);
        Set<String> allowed = new LinkedHashSet<>();
        for (var ability : skills(player)) allowed.add(ability.name());
        Set<String> retired = new LinkedHashSet<>();
        String selected=NativeHunterAccess.selectedSkill(player);
        Set<String> learned = Set.copyOf(NativeHunterAccess.learned(player));
        Set<String> slotted = new LinkedHashSet<>();
        for (int slot=1;slot<=NativeHunterAccess.SKILL_SLOTS;slot++) slotted.add(NativeHunterAccess.equipped(player,slot));
        for (var ability : PowerCatalog.get().abilities().values()) {
            if (allowed.contains(ability.name())) continue;
            if (learned.contains(ability.name()) || slotted.contains(ability.name())
                    || ability.name().equals(selected)) retired.add(ability.name());
        }
        boolean changed = false;
        if (!retired.isEmpty() && archive(player, retired)) {
            PowerCombat.refreshClassSkills(player);
            for (String name : retired) changed |= NativeHunterAccess.forget(player, name);
        }
        Set<String> offClassRunes=new LinkedHashSet<>();
        for(var rune:com.huntersandgates.equipment.SkillRunestoneContent.all())
            if(!com.huntersandgates.equipment.SkillRunestoneContent.classAllows(player,rune)
                    &&(slotted.contains(rune.name())||rune.name().equals(selected)))offClassRunes.add(rune.name());
        if(!offClassRunes.isEmpty()&&archive(player,offClassRunes))
            for(String name:offClassRunes)changed|=NativeHunterAccess.clearEquippedSkill(player,name);
        if (!player.isAlive() || player.isRemoved() || player.isSpectator() || !NativeHunterAccess.isAwakened(player)) return changed;
        for (var ability : skills(player)) {
            if(!com.huntersandgates.families.sans.ranged.RangedLearningEligibility.automaticLearningAllowed(player,ability))continue;
            if(!com.huntersandgates.platform.PowerEvolution.canUse(player,ability))continue;
            if (NativeHunterAccess.learn(player, ability.name())) {
                NativeHunterAccess.equipFirstFree(player, ability.name());
                changed = true;
            }
        }
        return changed;
    }

    private static boolean archive(ServerPlayer player, Set<String> retired) {
        CompoundTag saved = player.getData(PowerProfiles.CLASS_SKILL_ARCHIVE).copy();
        // Unknown archive versions are preserved. Admission still rejects retired skills.
        if (!saved.isEmpty() && (!saved.contains("schema", Tag.TAG_INT) || saved.getInt("schema") != 1)) return false;
        if (saved.contains("skills") && !saved.contains("skills", Tag.TAG_COMPOUND)) return false;
        CompoundTag entries = saved.getCompound("skills").copy();
        if (entries.size()>512 || entries.getAllKeys().stream().anyMatch(key->!entries.contains(key,Tag.TAG_COMPOUND))) return false;
        for (String name : retired) {
            if (entries.contains(name)) {
                var entry=entries.getCompound(name);
                if(!entry.contains("learned",Tag.TAG_BYTE)||!entry.contains("slots",Tag.TAG_LIST)
                        ||!entry.contains("native_class_at_migration",Tag.TAG_STRING)||!entry.contains("selected",Tag.TAG_BYTE))return false;
                var seen=new java.util.HashSet<Integer>();
                for(Tag slot:(ListTag)entry.get("slots"))
                    if(!(slot instanceof IntTag value)||value.getAsInt()<1||value.getAsInt()>NativeHunterAccess.SKILL_SLOTS
                            ||!seen.add(value.getAsInt()))return false;
                continue; // Preserve the first complete original record.
            }
            CompoundTag entry = new CompoundTag();
            entry.putBoolean("learned", NativeHunterAccess.hasLearned(player, name));
            ListTag slots = new ListTag();
            for (int slot = 1; slot <= NativeHunterAccess.SKILL_SLOTS; slot++)
                if (name.equals(NativeHunterAccess.equipped(player, slot))) slots.add(IntTag.valueOf(slot));
            entry.put("slots", slots);
            entry.putString("native_class_at_migration", NativeHunterAccess.hunterClass(player).toString());
            entry.putBoolean("selected",name.equals(NativeHunterAccess.selectedSkill(player)));
            entries.put(name, entry);
        }
        if(entries.size()>512)return false;
        saved.putInt("schema", 1);
        saved.put("skills", entries);
        player.setData(PowerProfiles.CLASS_SKILL_ARCHIVE, saved);
        return true;
    }
}
