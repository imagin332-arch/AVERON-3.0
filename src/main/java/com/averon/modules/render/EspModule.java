package com.averon.modules.render;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.gui.Theme;
import com.averon.render.Projector;
import com.averon.render.Render2D;
import com.averon.setting.BoolSetting;
import com.averon.setting.ModeSetting;
import com.averon.setting.NumberSetting;
import com.averon.util.EntityUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * ESP: боксы по реальному хитбоксу (с учётом позы и интерполяции), здоровье и скелет.
 * Здоровье и скелет включаются отдельно для игроков и для остальных сущностей.
 */
public class EspModule extends Module {
    private final ModeSetting mode = add(new ModeSetting("Mode", "Box", "Box", "Corners", "Glow", "Box+Glow"));
    private final NumberSetting range = add(new NumberSetting("Range", 64, 8, 128, 1));
    private final NumberSetting maxTargets = add(new NumberSetting("Max targets", 48, 8, 128, 1));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting hostile = add(new BoolSetting("Hostile", true));
    private final BoolSetting passive = add(new BoolSetting("Passive", false));

    private final BoolSetting healthPlayers = add(new BoolSetting("Health: players", true));
    private final BoolSetting healthEntities = add(new BoolSetting("Health: entities", false));
    private final ModeSetting healthStyle = add(new ModeSetting("Health style", "Bar", "Bar", "Text", "Bar+Text"));

    private final BoolSetting skelPlayers = add(new BoolSetting("Skeleton: players", false));
    private final BoolSetting skelEntities = add(new BoolSetting("Skeleton: entities", false));
    private final ModeSetting skelStyle = add(new ModeSetting("Skeleton style", "Thin", "Thin", "Thick"));
    private final ModeSetting skelColor = add(new ModeSetting("Skeleton color", "Entity", "Entity", "White", "Health"));

    private final BoolSetting noBob = add(new BoolSetting("Stabilize camera", true));

    private final Set<Entity> glowing = new HashSet<>();
    private boolean bobSaved, bobOriginal;

    // буферы под скелет (без аллокаций в кадре)
    private final double[] jx = new double[16], jy = new double[16], jz = new double[16];
    private final double[] sx = new double[16], sy = new double[16];
    private final boolean[] sok = new boolean[16];
    private final double[] tmp = new double[2];

    public EspModule() {
        super("ESP", "Boxes, health and skeleton through walls.", Category.RENDER);
    }

    // =====================================================================
    // Тик: свечение и стабилизация камеры
    // =====================================================================
    @Override
    public void onTick() {
        if (noBob.get()) {
            if (!bobSaved) {
                bobOriginal = mc.options.bobView().get();
                bobSaved = true;
            }
            if (mc.options.bobView().get()) mc.options.bobView().set(false);
        } else {
            restoreBob();
        }

        boolean glow = mode.is("Glow") || mode.is("Box+Glow");
        if (!glow) {
            clearGlow();
            return;
        }
        Set<Entity> now = new HashSet<>();
        for (Entity e : EntityUtil.nearby(range.d())) {
            if (!EntityUtil.valid(e, players.get(), hostile.get(), passive.get())) continue;
            EntityUtil.setGlow(e, true);
            now.add(e);
        }
        for (Entity old : glowing) if (!now.contains(old)) EntityUtil.setGlow(old, false);
        glowing.clear();
        glowing.addAll(now);
    }

    private void restoreBob() {
        if (bobSaved) {
            mc.options.bobView().set(bobOriginal);
            bobSaved = false;
        }
    }

    // =====================================================================
    // Кадр
    // =====================================================================
    @Override
    public void onRender2D(Render2D r, float pt) {
        boolean boxes = mode.is("Box") || mode.is("Corners") || mode.is("Box+Glow");
        boolean anyHealth = healthPlayers.get() || healthEntities.get();
        boolean anySkel = skelPlayers.get() || skelEntities.get();
        if (!boxes && !anyHealth && !anySkel) return;
        if (!Projector.begin(pt, r.width(), r.height())) return;

        boolean corners = mode.is("Corners");
        int limit = maxTargets.i();
        int count = 0;

        for (Entity e : EntityUtil.nearby(range.d())) {
            if (!EntityUtil.valid(e, players.get(), hostile.get(), passive.get())) continue;
            if (count++ >= limit) break;

            // интерполированная позиция и реальный хитбокс (учитывает присед, плавание и т.д.)
            double x = Mth.lerp(pt, e.xo, e.getX());
            double y = Mth.lerp(pt, e.yo, e.getY());
            double z = Mth.lerp(pt, e.zo, e.getZ());
            double ox = x - e.getX(), oy = y - e.getY(), oz = z - e.getZ();
            AABB bb = e.getBoundingBox();
            double[] b = Projector.projectBox(bb.minX + ox, bb.minY + oy, bb.minZ + oz,
                    bb.maxX + ox, bb.maxY + oy, bb.maxZ + oz);
            if (b == null) continue;

            int x1 = (int) Math.round(b[0]), y1 = (int) Math.round(b[1]);
            int x2 = (int) Math.round(b[2]), y2 = (int) Math.round(b[3]);
            if (x2 < -20 || y2 < -20 || x1 > r.width() + 20 || y1 > r.height() + 20) continue;

            boolean isPlayer = e instanceof Player;
            int color = colorFor(e);
            LivingEntity le = (LivingEntity) e;
            double frac = le.getMaxHealth() <= 0 ? 1 : Mth.clamp(le.getHealth() / le.getMaxHealth(), 0.0, 1.0);
            int hpColor = Render2D.lerpColor(0xFFFF3B3B, 0xFF3BFF6A, frac);

            if (boxes) {
                if (corners) drawCorners(r, x1, y1, x2, y2, color);
                else drawBox(r, x1, y1, x2, y2, color);
            }
            if (isPlayer ? healthPlayers.get() : healthEntities.get()) {
                drawHealth(r, x1, y1, x2, y2, le, frac, hpColor);
            }
            if (isPlayer ? skelPlayers.get() : skelEntities.get()) {
                int sc = skelColor.is("White") ? 0xFFFFFFFF : skelColor.is("Health") ? hpColor : color;
                drawSkeleton(r, le, x, y, z, pt, sc, skelStyle.is("Thick") ? 2f : 1f, isPlayer);
            }
        }
    }

    private void drawBox(Render2D r, int x1, int y1, int x2, int y2, int color) {
        r.outline(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xA0000000);
        r.outline(x1, y1, x2, y2, color);
        r.outline(x1 + 1, y1 + 1, x2 - 1, y2 - 1, 0xA0000000);
    }

    private void drawCorners(Render2D r, int x1, int y1, int x2, int y2, int color) {
        int len = Math.max(3, Math.min((x2 - x1), (y2 - y1)) / 4);
        int sh = 0xA0000000;
        // тень
        r.rect(x1 - 1, y1 - 1, x1 + len + 1, y1 + 2, sh);
        r.rect(x1 - 1, y1 - 1, x1 + 2, y1 + len + 1, sh);
        r.rect(x2 - len - 1, y1 - 1, x2 + 1, y1 + 2, sh);
        r.rect(x2 - 2, y1 - 1, x2 + 1, y1 + len + 1, sh);
        r.rect(x1 - 1, y2 - 2, x1 + len + 1, y2 + 1, sh);
        r.rect(x1 - 1, y2 - len - 1, x1 + 2, y2 + 1, sh);
        r.rect(x2 - len - 1, y2 - 2, x2 + 1, y2 + 1, sh);
        r.rect(x2 - 2, y2 - len - 1, x2 + 1, y2 + 1, sh);
        // цвет
        r.rect(x1, y1, x1 + len, y1 + 1, color);
        r.rect(x1, y1, x1 + 1, y1 + len, color);
        r.rect(x2 - len, y1, x2, y1 + 1, color);
        r.rect(x2 - 1, y1, x2, y1 + len, color);
        r.rect(x1, y2 - 1, x1 + len, y2, color);
        r.rect(x1, y2 - len, x1 + 1, y2, color);
        r.rect(x2 - len, y2 - 1, x2, y2, color);
        r.rect(x2 - 1, y2 - len, x2, y2, color);
    }

    private void drawHealth(Render2D r, int x1, int y1, int x2, int y2, LivingEntity le, double frac, int hpColor) {
        boolean bar = healthStyle.is("Bar") || healthStyle.is("Bar+Text");
        boolean text = healthStyle.is("Text") || healthStyle.is("Bar+Text");
        if (bar && y2 - y1 >= 6) {
            int bx2 = x1 - 3, bx1 = bx2 - 2;
            r.rect(bx1 - 1, y1 - 1, bx2 + 1, y2 + 1, 0xA0000000);
            int h = y2 - y1;
            int fill = (int) Math.round(h * frac);
            r.rect(bx1, y2 - fill, bx2, y2, hpColor);
        }
        if (text) {
            String s = String.format(Locale.ROOT, "%.1f", le.getHealth());
            r.textCentered(s, (x1 + x2) / 2, y1 - r.fontHeight() - 2, hpColor);
        }
    }

    // =====================================================================
    // Скелет
    // =====================================================================
    private void drawSkeleton(Render2D r, LivingEntity e, double px, double py, double pz,
                              float pt, int color, float thick, boolean isPlayer) {
        float h = e.getBbHeight(), w = e.getBbWidth();
        boolean humanoid = isPlayer || (h > w * 1.6f && h > 1.2f);

        double sp = Math.hypot(e.getX() - e.xo, e.getZ() - e.zo);
        double amp = Math.min(1.0, sp * 3.2) * 0.45;
        double time = (mc.level.getGameTime() + pt) * 0.6662 + e.getId() * 1.3;
        double swing = Math.sin(time) * amp;

        int n;
        // (right, up, forward) в системе тела
        if (humanoid) {
            double s = h / 1.8;
            double lean = (isPlayer && e.isCrouching()) ? 0.28 : 0.0;
            double eye = e.getEyeHeight();
            set(0, 0, eye + 0.08, lean);                // голова
            set(1, 0, 1.42 * s, lean);                  // шея
            set(2, 0, 0.75 * s, 0);                     // таз
            set(3, -0.3, 1.38 * s, lean);               // плечо L
            set(4, 0.3, 1.38 * s, lean);                // плечо R
            set(5, -0.3, 0.72 * s, swing * s);          // кисть L
            set(6, 0.3, 0.72 * s, -swing * s);          // кисть R
            set(7, -0.13, 0.75 * s, 0);                 // бедро L
            set(8, 0.13, 0.75 * s, 0);                  // бедро R
            set(9, -0.13, 0, -swing * s);               // стопа L
            set(10, 0.13, 0, swing * s);                // стопа R
            n = 11;
        } else {
            double len = Math.max(0.5, Math.max(w, h * 0.8));
            double sw = Math.max(0.2, w * 0.35);
            double bh = 0.6 * h;
            set(0, 0, 0.9 * h, len * 0.65);             // голова
            set(1, 0, bh, len * 0.4);                   // перёд туловища
            set(2, 0, bh, -len * 0.4);                  // зад туловища
            set(3, -sw, 0, len * 0.35 + swing * 0.5);   // лапы
            set(4, sw, 0, len * 0.35 - swing * 0.5);
            set(5, -sw, 0, -len * 0.35 - swing * 0.5);
            set(6, sw, 0, -len * 0.35 + swing * 0.5);
            set(7, -sw, bh, len * 0.4);                 // крепления лап
            set(8, sw, bh, len * 0.4);
            set(9, -sw, bh, -len * 0.4);
            set(10, sw, bh, -len * 0.4);
            n = 11;
        }

        float yaw = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
        double rad = Math.toRadians(yaw);
        double fxw = -Math.sin(rad), fzw = Math.cos(rad);
        double rxw = -Math.cos(rad), rzw = -Math.sin(rad);

        for (int i = 0; i < n; i++) {
            double rr = jx[i], uu = jy[i], ff = jz[i];
            double wx = px + rxw * rr + fxw * ff;
            double wy = py + uu;
            double wz = pz + rzw * rr + fzw * ff;
            sok[i] = Projector.project(wx, wy, wz, tmp);
            sx[i] = tmp[0];
            sy[i] = tmp[1];
        }

        if (humanoid) {
            seg(r, 0, 1, color, thick);   // голова-шея
            seg(r, 1, 2, color, thick);   // позвоночник
            seg(r, 3, 4, color, thick);   // плечи
            seg(r, 3, 5, color, thick);   // рука L
            seg(r, 4, 6, color, thick);   // рука R
            seg(r, 7, 8, color, thick);   // таз
            seg(r, 7, 9, color, thick);   // нога L
            seg(r, 8, 10, color, thick);  // нога R
        } else {
            seg(r, 0, 1, color, thick);
            seg(r, 1, 2, color, thick);
            seg(r, 7, 3, color, thick);
            seg(r, 8, 4, color, thick);
            seg(r, 9, 5, color, thick);
            seg(r, 10, 6, color, thick);
        }
    }

    private void set(int i, double right, double up, double fwd) {
        jx[i] = right;
        jy[i] = up;
        jz[i] = fwd;
    }

    private void seg(Render2D r, int a, int b, int color, float thick) {
        if (!sok[a] || !sok[b]) return;
        r.line(sx[a], sy[a], sx[b], sy[b], color, thick);
    }

    public static int colorFor(Entity e) {
        if (e instanceof Player) return Theme.ESP_PLAYER;
        if (e instanceof Enemy) return Theme.ESP_HOSTILE;
        return Theme.ESP_PASSIVE;
    }

    private void clearGlow() {
        for (Entity e : glowing) EntityUtil.setGlow(e, false);
        glowing.clear();
    }

    @Override
    public void onDisable() {
        clearGlow();
        restoreBob();
    }

    @Override
    public void onDisconnect() {
        glowing.clear();
        bobSaved = false;
    }
}
