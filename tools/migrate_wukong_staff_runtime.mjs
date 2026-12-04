// Final, pinned staff-only dependency closure for the native NeoForge port.
// Original staff animation arrays, timing, damage, Focus and combo bodies stay
// upstream-owned. Spell-only code is excluded, not replaced with dummy skills.
import {readFileSync, writeFileSync, readdirSync, unlinkSync} from 'node:fs';
import {join, relative} from 'node:path';
import {createHash} from 'node:crypto';

const mask = source => source.replace(/"""[\s\S]*?"""|\/\*[\s\S]*?\*\/|\/\/[^\r\n]*|"(?:\\[\s\S]|[^"\\])*"|'(?:\\[\s\S]|[^'\\])*'/g,
    value => value.replace(/[^\r\n]/g, ' '));
const files = root => readdirSync(root, {withFileTypes: true}).flatMap(entry =>
    entry.isDirectory() ? files(join(root, entry.name)) : entry.name.endsWith('.java') ? [join(root, entry.name)] : []);
const hash = source => createHash('sha256').update(source).digest('hex');
function once(source, from, to) {
    if (source.split(from).length !== 2) throw Error('Unexpected native migration anchor: ' + from);
    return source.replace(from, () => to);
}
function method(source, name) {
    const body = mask(source);
    const expression = new RegExp('(?:public|private|protected)\\s+(?:static\\s+)?[^;{}]+?\\b' + name + '\\s*\\([^;{}]*\\)\\s*\\{', 'g');
    const hits = [...body.matchAll(expression)];
    if (hits.length !== 1) throw Error('Unexpected native method ' + name);
    const start = hits[0].index;
    let cursor = start + hits[0][0].length, depth = 1;
    while (depth && cursor < body.length) { if (body[cursor] === '{') depth++; else if (body[cursor] === '}') depth--; cursor++; }
    if (depth) throw Error('Unclosed native method ' + name);
    return source.slice(start, cursor);
}

const exclusions = [
        /^epicfight\/skill\/custom\/(?:fashu|guangzhi)\//,
        /^epicfight\/skill\/custom\/avatar\/(?!HeavyAttack\.java$)/,
        /^epicfight\/skill\/lizi\//,
        /^epicfight\/skill\/EntitySpeedData\.java$/,
        /^(?:entity|capability\/entity|effects|client\/particle)\//,
        /^client\/event\/DingEndEvent\.java$/,
        /^item\/(?:DaShengArmorItem|WukongArmorMaterials|RedTide|TestStaff)\.java$/,
        /^item\/client\/DaShengArmorRenderer\.java$/,
        /^listener\/ClientModBusEvent\.java$/,
        /^mixin\/(?:BattleModeGuiMixin|PatchedLivingEntityRendererMixin)\.java$/,
        /^mixin\/animation_types_mixin\//,
        /^network\/packet\/client\/AddEntityAfterImageWithTextureParticle\.java$/,
];

// Native Windows relative paths use backslashes; the reviewed source inventory
// and exclusion rules use repository separators on every host.
export function canonicalStaffSourcePath(name) {
    return name.replaceAll('\\', '/');
}

export function isExcludedStaffSource(name) {
    const path = canonicalStaffSourcePath(name);
    return exclusions.some(pattern => pattern.test(path));
}

export function migrateStaffRuntime(output) {
    const root = join(output, 'src/main/java/com/p1nero/wukong');
    const excluded = [], changed = [];
    for (const path of files(root)) {
        const name = canonicalStaffSourcePath(relative(root, path));
        if (isExcludedStaffSource(name)) {
            excluded.push({path: name, sha256: hash(readFileSync(path)), reason: 'Spell, clone, transformation or armor outside the approved staff moveset'});
            unlinkSync(path);
        }
    }
    const edit = (relativeName, change) => {
        const name = canonicalStaffSourcePath(relativeName);
        const path = join(root, name), before = readFileSync(path, 'utf8'), after = change(before);
        if (before !== after) { writeFileSync(path, after); changed.push(name); }
    };
    edit('WukongMoveset.java', source => source
        .replace(/^import com\.p1nero\.wukong\.(?:entity\.WukongEntities|client\.particle\.(?:WuKongEffect|WuKongParticles));\n/gm, '')
        .replace(/^\s*(?:WukongEntities\.ENTITIES|WuKongEffect\.REGISTRY|WuKongParticles\.PARTICLES)\.register\(bus\);\n/gm, ''));
    edit('item/WukongItems.java', source => source
        .replace(/^\s*public static final DeferredHolder<Item, Item> (?!JIN_GU_BANG\b)[A-Z_]+ = ITEMS\.register\([^\n]+\n/gm, '')
        .replace(/^\s*tabData\.accept\((?!JIN_GU_BANG\b)[A-Z_]+\.get\(\)\);\n/gm, '')
        .replace('public class WukongItems {', `public class WukongItems {
    /** Preserve original equipment gates without registering out-of-scope content. */
    public static boolean isOptional(net.minecraft.world.item.ItemStack stack, String name) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM
                .getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(WukongMoveset.MOD_ID, name))
                .map(stack::is).orElse(false);
    }
`));
    edit('network/PacketHandler.java', source => source
        .replace(/^import com\.p1nero\.wukong\.network\.packet\.client\.AddEntityAfterImageWithTextureParticle;\n/gm, '')
        .replace('value instanceof AddEntityAfterImageWithTextureParticle?1:', '')
        .replace(/^\s*case 1 -> AddEntityAfterImageWithTextureParticle\.decode\(buf\);\n/gm, ''));
    edit('epicfight/skill/custom/wukong/ThrustHeavyAttack.java', source =>
        source.replace(method(source, 'wuKongFengShenZhiLl'), '')
            .replace(/^import com\.p1nero\.wukong\.(?:capability\.entity\.FakeWukongEntityPatch|epicfight\.skill\.custom\.avatar\.FakeWukongEntityRegistry);\n/gm, ''));
    edit('epicfight/skill/WukongSkills.java', source => source.replace(/^import com\.p1nero\.wukong\.epicfight\.skill\.custom\.fashu\.\*;\n/gm, ''));
    edit('epicfight/skill/WukongSkillDataKeys.java', source => source
        .replace(/^import com\.p1nero\.wukong\.epicfight\.skill\.custom\.fashu\.\*;\n/gm, '')
        // Retain all stable key IDs/types, but do not attach inert spell keys to
        // a staff skill or load an excluded spell class to register those keys.
        .replace(/,\s*(?:ShenfaJuxingsanqiSkill|ShenfaTongtoutiebiSkill|FashuAnshenfaSkill|FashuDingshenfaSkill|ShenWaiShenFaSkill)\.class/g, ''));
    edit('epicfight/skill/custom/BattleUnit.java', source => {
        const retained = ['greatSageMode', 'CUNTUI_JIESUO', 'CUNTUI_SHANGSUO'].map(name => method(source, name));
        return `package com.p1nero.wukong.epicfight.skill.custom;
import com.p1nero.wukong.epicfight.skill.WukongSkills;
import com.p1nero.wukong.epicfight.skill.WukongSkillDataKeys;
import com.p1nero.wukong.epicfight.skill.custom.wukong.UpdateWeaponInnatePacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
/** Original staff helpers only; independent spell helpers are excluded. */
public class BattleUnit {
${retained.join('\n\n')}
}
`;
    });
    edit('epicfight/animation/WukongAnimations.java', source => {
        const start = source.indexOf('        HAOMAO_MAGICARTS_FS = builder.nextAccessor(');
        const end = source.indexOf('        PILLAR_START0 = builder.nextAccessor(', start);
        if (start < 0 || end < start) throw Error('Missing exact spell animation boundary');
        return (source.slice(0, start) + source.slice(end))
            .replace(/^import com\.p1nero\.wukong\.entity\.FakeWukongEntity;\n/gm, '')
            .replace(/^\s*public static AnimationManager\.AnimationAccessor (?:FASHU_|SHENFA_|HAOMAO_|EVISCERATE_FIRST)[^;]*;[^\n]*\n/gm, '')
            .replace(/SkillDataKey<T> key/g, 'net.neoforged.neoforge.registries.DeferredHolder<SkillDataKey<?>, SkillDataKey<T>> key')
            .replace('dataManager.setDataSync(key, value, playerPatch.getOriginal())', 'dataManager.setDataSync(key, value)');
    });
    // Great Sage is built by the one Wukong animation builder above. The
    // obsolete empty subscriber is rejected by NeoForge's native event bus.
    edit('epicfight/animation/WukongGreatSageAnimations.java', source => source
        .replace(/^@EventBusSubscriber\(modid = WukongMoveset\.MOD_ID, bus = EventBusSubscriber\.Bus\.MOD\)\n/gm, ''));
    // The original spell slots are deliberately retained as empty save-schema
    // identities. No spell implementation, registration, grant or input remains.
    const replacements = [
        ['yesman.epicfight.gameasset.EpicFightSounds', 'yesman.epicfight.registry.entries.EpicFightSounds'],
        ['yesman.epicfight.particle.EpicFightParticles', 'yesman.epicfight.registry.entries.EpicFightParticles'],
        ['yesman.epicfight.world.entity.ai.attribute.EpicFightAttributes', 'yesman.epicfight.registry.entries.EpicFightAttributes'],
        ['yesman.epicfight.world.entity.eventlistener.ComboCounterHandleEvent', 'yesman.epicfight.api.event.types.player.ModifyComboCounter'],
        ['ComboCounterHandleEvent', 'ModifyComboCounter'],
        ['yesman.epicfight.skill.BasicAttack', 'yesman.epicfight.skill.common.ComboAttacks'],
        ['BasicAttack.setComboCounterWithEvent', 'ComboAttacks.setComboCounterWithEvent'],
        ['BasicAttack.class', 'ComboAttacks.class'],
        ['yesman.epicfight.api.animation.types.BasicAttackAnimation', 'yesman.epicfight.api.animation.types.ComboAttackAnimation'],
        ['BasicAttackAnimation', 'ComboAttackAnimation'],
        ['isBasicAttackAnimation', 'isComboAttackAnimation'],
        ['SkillSlots.BASIC_ATTACK', 'SkillSlots.COMBO_ATTACKS'],
        ['EntityState.CAN_BASIC_ATTACK', 'EntityState.COMBO_ATTACKS_DOABLE'],
        ['EntityState.CAN_SKILL_EXECUTION', 'EntityState.SKILL_EXECUTABLE'],
        ['ClientEngine.getInstance().controlEngine', 'yesman.epicfight.client.events.engine.ControlEngine.getInstance()'],
        ['.setSecondsOnFire(', '.igniteForSeconds('],
        ['net.minecraftforge.event.entity.living.', 'net.neoforged.neoforge.event.entity.living.'],
        ['net.minecraftforge.client.event.ViewportEvent', 'net.neoforged.neoforge.client.event.ViewportEvent'],
    ];
    for (const path of files(root)) {
        edit(relative(root, path).replaceAll('\\', '/'), source => {
            for (const [from, to] of replacements) source = source.split(from).join(to);
            source = source.replace(/new ResourceLocation\(([^,()\n]+),\s*([^()\n]+)\)/g, 'ResourceLocation.fromNamespaceAndPath($1, $2)');
            source = source.replace(/getWeaponInnatePosition\((?:screenWidth, screenHeight|width, height|window\.getGuiScaledWidth\(\), window\.getGuiScaledHeight\(\))\)/g, 'getWeaponInnatePosition()');
            source = source.replace(/^import net\.neoforged\.neoforge\.event\.entity\.living\.LivingAttackEvent;\n/gm, '');
            source = source.replace(/setWeaponInnateData(Sync)?IfRegistered\(([^,]+), (WukongSkillDataKeys\.[A-Z_]+)\.get\(\),/g, 'setWeaponInnateData$1IfRegistered($2, $3,');
            source = source.replace(/(player\.getItemBySlot\(EquipmentSlot\.[A-Z_]+\)|self\.getMainHandItem\(\)|patch\.getOriginal\(\)\.getMainHandItem\(\))\.is\(WukongItems\.(DASHENG_[HCLF]|KANG_JIN)\.get\(\)\)/g,
                (_, stack, name) => `WukongItems.isOptional(${stack}, "${name.toLowerCase()}")`);
            source = source.replace(/(\w+)\.sprintTriggerTime\s*=\s*-1;/g, '((com.p1nero.wukong.mixin.LocalPlayerAccessor) $1).wukong$setSprintTriggerTime(-1);');
            source = source.replace('camera.setPosition(totalX, totalY, totalZ);', '((com.p1nero.wukong.mixin.CameraAccessor) camera).wukong$setPosition(totalX, totalY, totalZ);');
            // AnimationPlayer now returns an accessor. Native provider.get()
            // already returns an accessor, but static registry fields do not.
            source = source.replace(/getAnimation\(\)\.equals\((Wukong(?:GreatSage)?Animations\.[A-Z_0-9]+)\.get\(\)\)/g, 'getAnimation().equals($1)');
            return source;
        });
    }
    edit('client/event/PillarFovController.java', source => source
        .replace('import net.minecraftforge.event.TickEvent;', 'import net.neoforged.neoforge.client.event.ClientTickEvent;')
        .replace('TickEvent.ClientTickEvent event', 'ClientTickEvent.Post event')
        .replace('event.phase != TickEvent.Phase.END || !active', '!active'));
    // The NeoForge parent MouseButton event is abstract and cannot be subscribed
    // directly. This original listener observes edges and never cancels input.
    edit('client/keymapping/WukongKeyMappings.java', source => once(source,
        'onMouseInput(InputEvent.MouseButton event)', 'onMouseInput(InputEvent.MouseButton.Post event)'));
    edit('mixin/BasicAttackMixin.java', source => source
        .replace('import yesman.epicfight.skill.*;', 'import yesman.epicfight.skill.*;\nimport yesman.epicfight.skill.common.ComboAttacks;\nimport yesman.epicfight.registry.entries.EpicFightSkillDataKeys;\nimport com.p1nero.wukong.epicfight.weapon.WukongWeaponCategories;')
        .replace('(SkillDataKey) SkillDataKeys.COMBO_COUNTER.get()', 'EpicFightSkillDataKeys.COMBO_COUNTER')
        .replace('private void modifyExpiredTicks(SkillContainer container, CallbackInfo ci){', 'private void modifyExpiredTicks(SkillContainer container, CallbackInfo ci){\n        if (!WukongWeaponCategories.isWeaponValid(container.getExecutor())) return;'));
    edit('mixin/WukongNativeInputGateMixin.java', source => once(source,
        'public abstract class WukongNativeInputGateMixin {', 'public interface WukongNativeInputGateMixin {'));
    edit('mixin/EntityStateMixin.java', source => once(source,
        `            epicFightDamageSource.getUsedItem().getCapability(EpicFightCapabilities.CAPABILITY_ITEM).ifPresent(capabilityItem -> {
                if(capabilityItem.getWeaponCategory().equals(WukongWeaponCategories.WK_STAFF) && this.knockDown()){
                    cir.setReturnValue(AttackResult.ResultType.SUCCESS);
                }
            });`,
        `            var capabilityItem = EpicFightCapabilities.getItemStackCapability(epicFightDamageSource.getUsedItem());
            if (capabilityItem != null && capabilityItem.getWeaponCategory().equals(WukongWeaponCategories.WK_STAFF) && this.knockDown()) {
                cir.setReturnValue(AttackResult.ResultType.SUCCESS);
            }`));
    // Native Technician now owns two listener hooks. Intercept only its visual
    // callback; leave its stamina recovery and all foreign weapons unchanged.
    edit('mixin/TechnicianSkillMixin.java', () => `package com.p1nero.wukong.mixin;
import com.p1nero.wukong.epicfight.weapon.WukongWeaponCategories;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.api.event.types.animation.AnimationBeginEvent;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.passive.TechnicianSkill;
/** Original staff afterimage suppression, scoped to the exact pinned native visual callback. */
@Mixin(value = TechnicianSkill.class, remap = false)
public abstract class TechnicianSkillMixin {
    @Inject(method = "lambda$onInitiate$1", at = @At("HEAD"), cancellable = true)
    private static void wukong$staffAfterimage(SkillContainer container, AnimationBeginEvent event, CallbackInfo ci) {
        if (WukongWeaponCategories.isWeaponValid(container.getExecutor())) ci.cancel();
    }
}
`);
    writeFileSync(join(root, 'mixin/LocalPlayerAccessor.java'), `package com.p1nero.wukong.mixin;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
/** Preserve the native charging input suppression on the protected 1.21 field. */
@Mixin(LocalPlayer.class)
public interface LocalPlayerAccessor {
    @Accessor("sprintTriggerTime") void wukong$setSprintTriggerTime(int ticks);
}
`);
    writeFileSync(join(root, 'mixin/CameraAccessor.java'), `package com.p1nero.wukong.mixin;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
/** Preserve the original animated camera coordinates on the protected 1.21 API. */
@Mixin(Camera.class)
public interface CameraAccessor {
    @Invoker("setPosition") void wukong$setPosition(double x, double y, double z);
}
`);
    return {excluded, changed: [...new Set(changed)], sourceFiles: files(root).length};
}
