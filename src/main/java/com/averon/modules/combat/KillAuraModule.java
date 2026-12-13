package com.averon.modules.combat;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.setting.BoolSetting;
import com.averon.setting.ModeSetting;
import com.averon.setting.NumberSetting;
import com.averon.util.EntityUtil;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ThreadLocalRandom;

/**
 * KillAura с пресетами:
 *  - Legit: малая дальность, плавное наведение с погрешностью, ограниченный FOV,
 *           атака только когда прицел реально на цели, случайные задержки.
 *  - Rage:  большая дальность, мгновенное наведение, любой угол, через стены.
 *  - Custom: ручная настройка всех параметров.
 *
 * Наведение видно на клиенте (поворачивается камера игрока). Ни один пресет
 * не гарантирует, что сервер/античит это не заметит.
 */
public class KillAuraModule extends Module {
    private final ModeSetting preset = add(new ModeSetting("Preset", "Custom", "Custom", "Legit", "Rage"));

    // ---- цели ----
    private final NumberSetting range = add(new NumberSetting("Range", 3.0, 2.0, 7.0, 0.1));
    private final ModeSetting priority = add(new ModeSetting("Priority", "Distance", "Distance", "Health", "Angle"));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting hostile = add(new BoolSetting("Hostile", true));
    private final BoolSetting passive = add(new BoolSetting("Passive", false));
    private final BoolSetting invisible = add(new BoolSetting("Invisible", false));
    private final BoolSetting teammates = add(new BoolSetting("Ignore teammates", true));
    private final BoolSetting keepTarget = add(new BoolSetting("Keep target", true));
    private final BoolSetting walls = add(new BoolSetting("Through walls", false));
    private final NumberSetting fov = add(new NumberSetting("FOV", 120, 30, 360, 5));

    // ---- наведение ----
    private final ModeSetting rotation = add(new ModeSetting("Rotation", "Smooth", "None", "Smooth", "Snap"));
    private final NumberSetting rotSpeed = add(new NumberSetting("Rotation speed", 25, 3, 180, 1));
    private final NumberSetting jitter = add(new NumberSetting("Aim jitter", 0.6, 0.0, 3.0, 0.1));
    private final ModeSetting aim = add(new ModeSetting("Aim point", "Chest", "Head", "Chest", "Feet", "Nearest"));
    private final BoolSetting requireAim = add(new BoolSetting("Require aim", true));

    // ---- атака ----
    private final ModeSetting timing = add(new ModeSetting("Timing", "Cooldown", "Cooldown", "CPS"));
    private final NumberSetting cooldown = add(new NumberSetting("Cooldown", 0.95, 0.5, 1.0, 0.01));
    private final NumberSetting extraDelay = add(new NumberSetting("Random delay", 1, 0, 4, 1));
    private final NumberSetting minCps = add(new NumberSetting("Min CPS", 8, 1, 20, 1));
    private final NumberSetting maxCps = add(new NumberSetting("Max CPS", 12, 1, 20, 1));
    private final NumberSetting hitChance = add(new NumberSetting("Hit chance", 96, 50, 100, 1));
    private final BoolSetting onlyCrit = add(new BoolSetting("Only crits", false));
    private final BoolSetting weaponOnly = add(new BoolSetting("Weapon only", false));
    private final BoolSetting pauseUsing = add(new BoolSetting("Pause when eating", true));

    private String lastPreset = "Custom";
    private LivingEntity target;
    private int ticks;
    private int nextDelay = 1;

    public KillAuraModule() {
        super("KillAura", "Auto-attack with Legit / Rage presets.", Category.COMBAT);
    }

    // =====================================================================
    // Пресеты
    // =====================================================================
    private void applyPreset() {
        String now = preset.get();
        if (now.equals(lastPreset)) return;
        lastPreset = now;
        if (now.equals("Legit")) {
            range.set(3.0);
            priority.set("Angle");
            invisible.set(false);
            teammates.set(true);
            keepTarget.set(true);
            walls.set(false);
            fov.set(110);
            rotation.set("Smooth");
            rotSpeed.set(22);
            jitter.set(0.8);
            aim.set("Chest");
            requireAim.set(true);
            timing.set("Cooldown");
            cooldown.set(0.95);
            extraDelay.set(1);
            hitChance.set(95);
            onlyCrit.set(false);
            pauseUsing.set(true);
        } else if (now.equals("Rage")) {
            range.set(6.0);
            priority.set("Distance");
            invisible.set(true);
            teammates.set(false);
            keepTarget.set(false);
            walls.set(true);
            fov.set(360);
            rotation.set("Snap");
            rotSpeed.set(180);
            jitter.set(0.0);
            aim.set("Head");
            requireAim.set(false);
            timing.set("Cooldown");
            cooldown.set(1.0);
            extraDelay.set(0);
            hitChance.set(100);
            onlyCrit.set(false);
            pauseUsing.set(false);
        }
    }

    // =====================================================================
    // Тик
    // =====================================================================
    @Override
    public void onTick() {
        applyPreset();
        var p = mc.player;
        if (p == null || mc.gameMode == null || mc.screen != null || p.isSpectator()) return;
        ticks++;

        if (pauseUsing.get() && p.isUsingItem()) return;
        if (weaponOnly.get() && !holdingWeapon(p.getMainHandItem())) return;

        target = chooseTarget();
        if (target == null) return;

        // 1) наведение
        double[] want = anglesTo(target);
        float yaw = p.getYRot(), pitch = p.getXRot();
        if (!rotation.is("None")) {
            double dyaw = Mth.wrapDegrees(want[0] - yaw);
            double dpitch = want[1] - pitch;
            if (rotation.is("Smooth")) {
                ThreadLocalRandom rnd = ThreadLocalRandom.current();
                double speed = rotSpeed.d() * (0.8 + rnd.nextDouble() * 0.4);
                dyaw = Mth.clamp(dyaw, -speed, speed);
                dpitch = Mth.clamp(dpitch, -speed * 0.7, speed * 0.7);
                double j = jitter.d();
                if (j > 0) {
                    dyaw += (rnd.nextDouble() - 0.5) * j;
                    dpitch += (rnd.nextDouble() - 0.5) * j * 0.6;
                }
            }
            p.setYRot((float) (yaw + dyaw));
            p.setXRot((float) Mth.clamp(pitch + dpitch, -90.0, 90.0));
        }

        // 2) готовность к удару
        if (timing.is("Cooldown")) {
            if (p.getAttackStrengthScale(0.5f) < cooldown.f()) return;
            if (ticks < nextDelay) return;
        } else {
            if (ticks < nextDelay) return;
        }
        if (onlyCrit.get() && !(p.fallDistance > 0.0 && !p.onGround() && !p.isInWater())) return;
        if (requireAim.get() && !aimingAt(target)) return;
        if (hitChance.d() < 100 && ThreadLocalRandom.current().nextDouble(100) >= hitChance.d()) {
            scheduleNext(); // "промах": пропускаем этот удар
            return;
        }

        mc.gameMode.attack(p, target);
        p.swing(InteractionHand.MAIN_HAND);
        scheduleNext();
    }

    private void scheduleNext() {
        ticks = 0;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        if (timing.is("CPS")) {
            double lo = Math.min(minCps.d(), maxCps.d());
            double hi = Math.max(minCps.d(), maxCps.d());
            double cps = lo == hi ? lo : rnd.nextDouble(lo, hi);
            nextDelay = Math.max(1, (int) Math.round(20.0 / cps));
        } else {
            int extra = extraDelay.i();
            nextDelay = extra <= 0 ? 0 : rnd.nextInt(extra + 1);
        }
    }

    // =====================================================================
    // Выбор цели
    // =====================================================================
    private LivingEntity chooseTarget() {
        var p = mc.player;
        double rng = range.d();

        if (keepTarget.get() && target != null && usable(target, rng)) return target;

        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity e : EntityUtil.nearby(rng + 0.5)) {
            if (!(e instanceof LivingEntity le)) continue;
            if (!usable(le, rng)) continue;
            double score;
            switch (priority.get()) {
                case "Health" -> score = le.getHealth();
                case "Angle" -> {
                    double[] a = anglesTo(le);
                    score = Math.abs(Mth.wrapDegrees(a[0] - p.getYRot())) + Math.abs(a[1] - p.getXRot());
                }
                default -> score = p.distanceTo(le);
            }
            if (score < bestScore) {
                bestScore = score;
                best = le;
            }
        }
        return best;
    }

    private boolean usable(LivingEntity e, double rng) {
        var p = mc.player;
        if (!EntityUtil.valid(e, players.get(), hostile.get(), passive.get())) return false;
        if (e.isRemoved() || e.getHealth() <= 0) return false;
        if (!invisible.get() && e.isInvisible()) return false;
        if (teammates.get() && p.isAlliedTo(e)) return false;
        if (p.distanceTo(e) > rng) return false;
        if (!walls.get() && !p.hasLineOfSight(e)) return false;
        if (fov.d() < 360) {
            double[] a = anglesTo(e);
            double diff = Math.abs(Mth.wrapDegrees(a[0] - p.getYRot()));
            if (diff > fov.d() / 2.0) return false;
        }
        return true;
    }

    private boolean holdingWeapon(ItemStack s) {
        return s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES);
    }

    // =====================================================================
    // Геометрия
    // =====================================================================
    private Vec3 aimPoint(LivingEntity e) {
        AABB bb = e.getBoundingBox();
        double cx = (bb.minX + bb.maxX) / 2.0, cz = (bb.minZ + bb.maxZ) / 2.0;
        Vec3 eye = mc.player.getEyePosition();
        return switch (aim.get()) {
            case "Head" -> new Vec3(cx, e.getEyeY() - 0.1, cz);
            case "Feet" -> new Vec3(cx, bb.minY + 0.2, cz);
            case "Nearest" -> new Vec3(
                    Mth.clamp(eye.x, bb.minX, bb.maxX),
                    Mth.clamp(eye.y, bb.minY, bb.maxY),
                    Mth.clamp(eye.z, bb.minZ, bb.maxZ));
            default -> new Vec3(cx, bb.minY + (bb.maxY - bb.minY) * 0.65, cz);
        };
    }

    /** {yaw, pitch} в градусах от глаз игрока к точке прицеливания. */
    private double[] anglesTo(LivingEntity e) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 t = aimPoint(e);
        double dx = t.x - eye.x, dy = t.y - eye.y, dz = t.z - eye.z;
        double yaw = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
        double pitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        return new double[]{yaw, pitch};
    }

    /** Луч из глаз по текущему взгляду пересекает хитбокс цели в пределах Range. */
    private boolean aimingAt(LivingEntity e) {
        var p = mc.player;
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getViewVector(1.0f).scale(range.d()));
        AABB bb = e.getBoundingBox().inflate(e.getPickRadius());
        return bb.contains(eye) || bb.clip(eye, end).isPresent();
    }

    @Override
    public void onEnable() {
        applyPreset();
        ticks = 0;
    }

    @Override
    public void onDisable() {
        target = null;
    }
}
