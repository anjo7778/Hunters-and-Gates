package com.huntersandgates.families.beast_transformation;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.Set;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;

/** Beast techniques use the current native actor and control owner. */
public final class BeastTransformationModule implements FamilyModule {
    public String familyId() { return "beast_transformation"; }
    public void register(Registrar registrar) { registrar.handler("territorial_roar", new TerritorialRoar()); }

    public static final class TerritorialRoar implements Handler {
        public Set<String> parameters() { return Set.of("range", "duration_ticks"); }
        public Limits limits() { return new Limits(0, 0, 30, 6); }
        public Set<String> controls() { return Set.of("root"); }
        public void validate(PowerCatalog.Step step) {
            if (step.number("range", 0) != 6 || step.number("duration_ticks", 0) != 30)
                throw new IllegalArgumentException("Territorial Roar has one fixed six-block, finite control budget");
        }
        private static boolean inFront(LivingEntity actor, LivingEntity target) {
            if (target == null || !target.isAlive() || actor.distanceToSqr(target) > 36
                    || Math.abs(actor.getY() - target.getY()) > 3 || !PowerCombat.hasLoadedLineOfSight(actor, target)) return false;
            Vec3 facing = actor.getLookAngle().multiply(1, 0, 1), delta = target.position().subtract(actor.position()).multiply(1, 0, 1);
            return facing.lengthSqr() > .001 && delta.lengthSqr() > .001
                    && facing.normalize().dot(delta.normalize()) >= Math.cos(Math.toRadians(70));
        }
        public boolean execute(FamilyExecution execution) {
            if (!execution.valid()) return false;
            int accepted = 0;
            for (var target : execution.hostiles(6, 8)) {
                if (execution.actor() instanceof HunterEntity hunter && hunter.getTarget() != target) continue;
                if (inFront(execution.actor(), target) && !PowerOperations.controlled(target, "root")
                        && execution.control(target, "root", 30) && ++accepted == 4) break;
            }
            if (accepted == 0) return false;
            var actor = execution.actor(); var direction = actor.getLookAngle().multiply(1, 0, 1).normalize();
            execution.effect(PowerEffectEntity.WAVE, actor.position().add(0, .08, 0), actor.position().add(direction.scale(6)), 6, 24);
            execution.level().playSound(null, actor.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.PLAYERS, .8f, .75f);
            return true;
        }
        public boolean npcUseful(HunterEntity hunter, PowerCatalog.Step step) {
            return hunter != null && inFront(hunter, hunter.getTarget()) && !PowerOperations.controlled(hunter.getTarget(), "root");
        }
    }
}
