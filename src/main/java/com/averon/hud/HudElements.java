package com.averon.hud;

import com.averon.core.Module;
import com.averon.core.ModuleManager;
import com.averon.gui.Theme;
import com.averon.render.Render2D;
import com.averon.setting.BoolSetting;
import com.averon.setting.ModeSetting;
import com.averon.setting.NumberSetting;
import com.averon.util.Cps;
import com.averon.util.InvUtil;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Все HUD-элементы клиента. Каждый — модуль категории HUD со своими настройками. */
public final class HudElements {
    private HudElements() {}

    /** Создаёт все элементы в порядке отрисовки. Вызывается из ModuleManager. */
    public static List<Module> createAll() {
        List<Module> l = new ArrayList<>();
        l.add(new Watermark());
        l.add(new ModuleList());
        l.add(new Fps());
        l.add(new Ping());
        l.add(new CpsCounter());
        l.add(new Coordinates());
        l.add(new Keystrokes());
        l.add(new Effects());
        l.add(new Armor());
        l.add(new TotemCounter());
        l.add(new ItemCounter());
        l.add(new Cooldown("Ender Pearl Cooldown", "ender_pearl", Items.ENDER_PEARL, 1.0, 0.50, 0.78));
        l.add(new Cooldown("Shield Cooldown", "shield", Items.SHIELD, 5.0, 0.50, 0.72));
        l.add(new ItemCooldowns());
        l.add(new ContainerHud());
        return l;
    }

    // ================================================================ общий «текстовый блок»
    abstract static class TextBlock extends HudElementModule {
        protected final BoolSetting icons = add(new BoolSetting("Show icon", true));
        private List<String> lines = List.of();
        private ItemStack iconStack = ItemStack.EMPTY;
        private int iconW;

        TextBlock(String name, String desc, String id, boolean right, double x, double y, boolean on) {
            super(name, desc, id, right, x, y, on);
        }

        protected abstract List<String> collect(boolean preview);

        protected ItemStack icon() { return ItemStack.EMPTY; }

        @Override
        public boolean layout(Render2D r, boolean preview) {
            List<String> l = collect(preview);
            if (l == null || l.isEmpty()) return false;
            lines = l;
            ItemStack ic = icon();
            iconStack = ic == null ? ItemStack.EMPTY : ic;
            iconW = (icons.get() && !iconStack.isEmpty()) ? 18 : 0;
            int tw = 0;
            for (String s : lines) tw = Math.max(tw, r.textWidth(s));
            int fh = r.fontHeight();
            cw = PAD * 2 + iconW + tw;
            ch = Math.max(PAD * 2 + lines.size() * (fh + 1) - 1, iconW > 0 ? 16 + PAD * 2 : 0);
            return true;
        }

        @Override
        public void draw(Render2D r) {
            panel(r, cw, ch);
            int fh = r.fontHeight();
            if (iconW > 0) r.item(iconStack, PAD, (ch - 16) / 2);
            int textH = lines.size() * (fh + 1) - 1;
            int y0 = (ch - textH) / 2;
            for (int i = 0; i < lines.size(); i++) {
                text(r, lines.get(i), PAD + iconW, y0 + i * (fh + 1), mainColor(i * 20));
            }
        }
    }

    // ================================================================ Watermark
    public static final class Watermark extends TextBlock {
        private final ModeSetting text = add(new ModeSetting("Text", "AVERON", "AVERON", "AVERON Client", "averon", "A V E R O N"));
        private final BoolSetting version = add(new BoolSetting("Show version", true));
        private final BoolSetting bar = add(new BoolSetting("Accent bar", true));

        Watermark() {
            super("Watermark", "Brand label with style options.", "watermark", false, 0.0, 0.0, true);
        }

        @Override
        protected List<String> collect(boolean preview) {
            return List.of(text.get() + (version.get() ? " 26.1.2" : ""));
        }

        @Override
        public void draw(Render2D r) {
            super.draw(r);
            if (bar.get()) r.rect(0, 0, 2, ch, mainColor(0));
        }
    }

    // ================================================================ список модулей
    public static final class ModuleList extends HudElementModule {
        private final ModeSetting sort = add(new ModeSetting("Sort", "Length", "Length", "Alphabetical"));
        private final BoolSetting bar = add(new BoolSetting("Accent bar", true));
        private List<String> names = List.of();

        ModuleList() {
            super("ModuleList", "Enabled modules, right aligned.", "modules", true, 1.0, 0.0, true);
        }

        @Override
        public boolean layout(Render2D r, boolean preview) {
            List<String> n = new ArrayList<>();
            ModuleManager mm = ModuleManager.get();
            if (mm != null) {
                for (Module m : mm.all()) {
                    if (m.isEnabled() && m.category != com.averon.core.Category.HUD) n.add(m.name);
                }
            }
            if (n.isEmpty()) {
                if (!preview) return false;
                n.add("Module list");
            }
            if (sort.is("Alphabetical")) n.sort(String::compareToIgnoreCase);
            else n.sort(Comparator.comparingInt((String s) -> r.textWidth(s)).reversed());
            names = n;
            int mw = 0;
            for (String s : n) mw = Math.max(mw, r.textWidth(s));
            cw = mw + 10;
            ch = n.size() * (r.fontHeight() + 2);
            return true;
        }

        @Override
        public void draw(Render2D r) {
            int fh = r.fontHeight();
            int a = (int) Math.round(bg.d() * 2.55) << 24;
            int y = 0;
            int i = 0;
            for (String s : names) {
                int rowW = r.textWidth(s) + 10;
                if (a != 0) r.rect(cw - rowW, y, cw, y + fh + 2, a);
                if (bar.get()) r.rect(cw - 2, y, cw, y + fh + 2, mainColor(i * 10));
                text(r, s, cw - rowW + 4, y + 1, mainColor(i * 10));
                y += fh + 2;
                i++;
            }
        }
    }

    // ================================================================ FPS
    public static final class Fps extends TextBlock {
        private long windowStart = System.nanoTime();
        private int frames, fps;

        Fps() {
            super("FPS Counter", "Frames per second.", "fps", false, 0.0, 0.07, true);
        }

        @Override
        protected List<String> collect(boolean preview) {
            frames++;
            long now = System.nanoTime();
            if (now - windowStart >= 500_000_000L) {
                fps = (int) Math.round(frames * 1_000_000_000.0 / (now - windowStart));
                frames = 0;
                windowStart = now;
            }
            return List.of("FPS: " + fps);
        }
    }

    // ================================================================ Ping
    public static final class Ping extends TextBlock {
        Ping() {
            super("Ping Display", "Connection latency to the server.", "ping", false, 0.0, 0.11, true);
        }

        @Override
        protected List<String> collect(boolean preview) {
            if (mc.player == null || mc.getConnection() == null) return List.of("Ping: --");
            var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (info == null || mc.hasSingleplayerServer()) return List.of("Ping: --");
            return List.of("Ping: " + info.getLatency() + " ms");
        }
    }

    // ================================================================ CPS
    public static final class CpsCounter extends TextBlock {
        private final BoolSetting right = add(new BoolSetting("Show right button", true));

        CpsCounter() {
            super("CPS Counter", "Clicks per second.", "cps", false, 0.0, 0.15, true);
        }

        @Override
        protected List<String> collect(boolean preview) {
            return List.of("CPS: " + Cps.left() + (right.get() ? " | " + Cps.right() : ""));
        }
    }

    // ================================================================ Coordinates
    public static final class Coordinates extends TextBlock {
        private final NumberSetting decimals = add(new NumberSetting("Decimals", 1, 0, 2, 1));
        private final BoolSetting facing = add(new BoolSetting("Show facing", true));

        Coordinates() {
            super("Coordinates HUD", "Player coordinates.", "coords", false, 0.0, 0.19, true);
        }

        @Override
        protected List<String> collect(boolean preview) {
            if (mc.player == null) return null;
            String f = "%." + decimals.i() + "f";
            String xyz = "XYZ: " + String.format(Locale.ROOT, f + " " + f + " " + f,
                    mc.player.getX(), mc.player.getY(), mc.player.getZ());
            if (!facing.get()) return List.of(xyz);
            String d = mc.player.getDirection().getSerializedName();
            d = d.substring(0, 1).toUpperCase(Locale.ROOT) + d.substring(1);
            return List.of(xyz, "Facing: " + d);
        }
    }

    // ================================================================ Totem / Item counter
    public static final class TotemCounter extends TextBlock {
        private final BoolSetting hideZero = add(new BoolSetting("Hide when zero", false));
        private int n;

        TotemCounter() {
            super("Totem Counter", "Totems of Undying in inventory.", "totems", false, 0.62, 0.88, true);
        }

        @Override
        protected List<String> collect(boolean preview) {
            n = InvUtil.count(Items.TOTEM_OF_UNDYING);
            if (n == 0 && hideZero.get() && !preview) return null;
            return List.of("Totems: " + n);
        }

        @Override
        protected ItemStack icon() { return new ItemStack(Items.TOTEM_OF_UNDYING); }
    }

    public static final class ItemCounter extends TextBlock {
        private static final Map<String, Item> ITEMS = new LinkedHashMap<>();

        static {
            ITEMS.put("Golden Apple", Items.GOLDEN_APPLE);
            ITEMS.put("Ender Pearl", Items.ENDER_PEARL);
            ITEMS.put("Arrow", Items.ARROW);
            ITEMS.put("XP Bottle", Items.EXPERIENCE_BOTTLE);
            ITEMS.put("Obsidian", Items.OBSIDIAN);
            ITEMS.put("End Crystal", Items.END_CRYSTAL);
            ITEMS.put("Cobweb", Items.COBWEB);
            ITEMS.put("Firework", Items.FIREWORK_ROCKET);
            ITEMS.put("Water Bucket", Items.WATER_BUCKET);
        }

        private final ModeSetting item = add(new ModeSetting("Item", "Golden Apple", ITEMS.keySet().toArray(new String[0])));
        private final BoolSetting hideZero = add(new BoolSetting("Hide when zero", false));

        ItemCounter() {
            super("Item Counter", "Counts a chosen item in your inventory.", "item_counter", false, 0.62, 0.84, true);
        }

        @Override
        protected List<String> collect(boolean preview) {
            int n = InvUtil.count(ITEMS.get(item.get()));
            if (n == 0 && hideZero.get() && !preview) return null;
            return List.of(item.get() + ": " + n);
        }

        @Override
        protected ItemStack icon() { return new ItemStack(ITEMS.get(item.get())); }
    }

    // ================================================================ Effects (+ Timer + Amplifier)
    public static final class Effects extends HudElementModule {
        private final BoolSetting timer = add(new BoolSetting("Show timer", true));
        private final BoolSetting amplifier = add(new BoolSetting("Show amplifier", true));
        private final BoolSetting warn = add(new BoolSetting("Warn when < 10s", true));
        private final NumberSetting max = add(new NumberSetting("Max effects", 8, 1, 20, 1));

        private record Row(String name, String time, boolean low) {}

        private List<Row> rows = List.of();
        private int nameW, timeW;

        Effects() {
            super("Effects HUD", "Active potion effects with timers and levels.", "effects", false, 0.0, 0.30, true);
        }

        @Override
        public boolean layout(Render2D r, boolean preview) {
            List<Row> out = new ArrayList<>();
            if (mc.player != null) {
                List<MobEffectInstance> list = new ArrayList<>(mc.player.getActiveEffects());
                list.sort(Comparator.comparingInt((MobEffectInstance e) -> e.getDuration() < 0 ? Integer.MAX_VALUE : e.getDuration()).reversed());
                for (MobEffectInstance e : list) {
                    if (out.size() >= max.i()) break;
                    String n = e.getEffect().value().getDisplayName().getString();
                    if (amplifier.get() && e.getAmplifier() > 0) n += " " + roman(e.getAmplifier() + 1);
                    int d = e.getDuration();
                    String t = d < 0 ? "inf" : time(d);
                    out.add(new Row(n, t, warn.get() && d >= 0 && d < 200));
                }
            }
            if (out.isEmpty()) {
                if (!preview) return false;
                out.add(new Row("Speed II", "0:42", false));
                out.add(new Row("Strength", "0:08", warn.get()));
            }
            rows = out;
            nameW = 0;
            timeW = 0;
            for (Row row : rows) {
                nameW = Math.max(nameW, r.textWidth(row.name));
                timeW = Math.max(timeW, r.textWidth(row.time));
            }
            cw = PAD * 2 + 8 + nameW + (timer.get() ? 8 + timeW : 0);
            ch = PAD * 2 + rows.size() * (r.fontHeight() + 1) - 1;
            return true;
        }

        @Override
        public void draw(Render2D r) {
            panel(r, cw, ch);
            int fh = r.fontHeight();
            int y = PAD;
            int i = 0;
            for (Row row : rows) {
                int col = mainColor(i * 15);
                r.rect(PAD, y + fh / 2 - 1, PAD + 3, y + fh / 2 + 2, col);
                text(r, row.name, PAD + 8, y, col);
                if (timer.get()) {
                    text(r, row.time, cw - PAD - r.textWidth(row.time), y, row.low ? 0xFFFF5566 : 0xFFFFFFFF);
                }
                y += fh + 1;
                i++;
            }
        }
    }

    // ================================================================ Armor HUD
    public static final class Armor extends HudElementModule {
        private final ModeSetting layoutMode = add(new ModeSetting("Layout", "Vertical", "Vertical", "Horizontal"));
        private final ModeSetting dur = add(new ModeSetting("Durability", "Percent", "Percent", "Value", "None"));
        private final BoolSetting bar = add(new BoolSetting("Durability bar", true));

        private final ItemStack[] stacks = new ItemStack[4];
        private final String[] texts = new String[4];
        private final double[] frac = new double[4];
        private int textW;

        private static final EquipmentSlot[] SLOTS = {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

        Armor() {
            super("Armor HUD", "Armor pieces and their durability.", "armor", false, 0.28, 0.80, true);
            for (int i = 0; i < 4; i++) {
                stacks[i] = ItemStack.EMPTY;
                texts[i] = "";
                frac[i] = 1;
            }
        }

        @Override
        public boolean layout(Render2D r, boolean preview) {
            boolean any = false;
            ItemStack[] fresh = new ItemStack[4];
            for (int i = 0; i < 4; i++) {
                fresh[i] = mc.player == null ? ItemStack.EMPTY : mc.player.getItemBySlot(SLOTS[i]);
                if (!fresh[i].isEmpty()) any = true;
            }
            if (!any) {
                if (!preview) return false;
                fresh[0] = new ItemStack(Items.DIAMOND_HELMET);
                fresh[1] = new ItemStack(Items.DIAMOND_CHESTPLATE);
                fresh[2] = new ItemStack(Items.DIAMOND_LEGGINGS);
                fresh[3] = new ItemStack(Items.DIAMOND_BOOTS);
            }
            textW = 0;
            for (int i = 0; i < 4; i++) {
                ItemStack s = fresh[i];
                stacks[i] = s;
                frac[i] = 1;
                texts[i] = "";
                if (!s.isEmpty() && s.isDamageableItem()) {
                    int maxD = s.getMaxDamage();
                    int left = maxD - s.getDamageValue();
                    frac[i] = maxD <= 0 ? 1 : Math.max(0, Math.min(1, (double) left / maxD));
                    if (dur.is("Percent")) texts[i] = Math.round(frac[i] * 100) + "%";
                    else if (dur.is("Value")) texts[i] = String.valueOf(left);
                }
                textW = Math.max(textW, r.textWidth(texts[i]));
            }
            int fh = r.fontHeight();
            if (layoutMode.is("Vertical")) {
                cw = PAD * 2 + 16 + (textW > 0 ? 3 + textW : 0);
                ch = PAD * 2 + 4 * 18 - 2;
            } else {
                int cell = Math.max(16, textW) + 2;
                cw = PAD * 2 + 4 * cell - 2;
                ch = PAD * 2 + 16 + (textW > 0 ? fh + 1 : 0) + (bar.get() ? 3 : 0);
            }
            return true;
        }

        private int durColor(double f) {
            return Render2D.lerpColor(0xFFFF5566, 0xFF55FF88, f);
        }

        @Override
        public void draw(Render2D r) {
            panel(r, cw, ch);
            int fh = r.fontHeight();
            boolean vertical = layoutMode.is("Vertical");
            int cell = Math.max(16, textW) + 2;
            for (int i = 0; i < 4; i++) {
                ItemStack s = stacks[i];
                if (s.isEmpty()) continue;
                int x = vertical ? PAD : PAD + i * cell + (cell - 2 - 16) / 2;
                int y = vertical ? PAD + i * 18 : PAD;
                r.item(s, x, y);
                int col = durColor(frac[i]);
                if (vertical) {
                    if (!texts[i].isEmpty()) text(r, texts[i], x + 19, y + (16 - fh) / 2, col);
                    if (bar.get() && s.isDamageableItem()) {
                        r.rect(x, y + 15, x + 16, y + 16, 0x80000000);
                        r.rect(x, y + 15, x + (int) Math.round(16 * frac[i]), y + 16, col);
                    }
                } else {
                    int by = y + 17;
                    if (bar.get() && s.isDamageableItem()) {
                        r.rect(x, by, x + 16, by + 2, 0x80000000);
                        r.rect(x, by, x + (int) Math.round(16 * frac[i]), by + 2, col);
                        by += 3;
                    }
                    if (!texts[i].isEmpty()) {
                        text(r, texts[i], PAD + i * cell + (cell - 2 - r.textWidth(texts[i])) / 2, by, col);
                    }
                }
            }
        }
    }

    // ================================================================ Keystrokes
    public static final class Keystrokes extends HudElementModule {
        private final BoolSetting space = add(new BoolSetting("Show space", true));
        private final BoolSetting mouse = add(new BoolSetting("Show mouse", true));
        private final BoolSetting showCps = add(new BoolSetting("Show CPS on mouse", true));

        private static final int K = 18, G = 2;
        private final float[] anim = new float[7];
        private int cps1, cps2;

        Keystrokes() {
            super("Keystrokes", "Pressed keys and mouse buttons.", "keystrokes", false, 0.0, 0.62, true);
        }

        @Override
        public boolean layout(Render2D r, boolean preview) {
            cw = 3 * K + 2 * G;
            ch = K + G + K + (space.get() ? G + 14 : 0) + (mouse.get() ? G + 16 : 0);
            cps1 = Cps.left();
            cps2 = Cps.right();
            return true;
        }

        private void key(Render2D r, int i, boolean down, int x, int y, int w, int h, String label) {
            anim[i] += ((down ? 1f : 0f) - anim[i]) * 0.35f;
            int base = ((int) Math.round(bg.d() * 2.55) << 24);
            int col = Render2D.lerpColor(base == 0 ? 0x30000000 : base, Render2D.alpha(mainColor(i * 25), 0.75), anim[i]);
            r.roundRect(x, y, x + w, y + h, rounded.get() ? 3 : 0, col);
            if (border.get()) r.outline(x, y, x + w, y + h, mainColor(i * 25));
            int tc = Render2D.lerpColor(0xFFFFFFFF, 0xFF101018, anim[i]);
            int fh = r.fontHeight();
            text(r, label, x + (w - r.textWidth(label)) / 2, y + (h - fh) / 2, tc);
        }

        @Override
        public void draw(Render2D r) {
            var o = mc.options;
            int x1 = K + G;
            key(r, 0, o.keyUp.isDown(), x1, 0, K, K, "W");
            key(r, 1, o.keyLeft.isDown(), 0, K + G, K, K, "A");
            key(r, 2, o.keyDown.isDown(), K + G, K + G, K, K, "S");
            key(r, 3, o.keyRight.isDown(), 2 * (K + G), K + G, K, K, "D");
            int y = 2 * K + G;
            if (space.get()) {
                y += G;
                key(r, 4, o.keyJump.isDown(), 0, y, cw, 14, "SPACE");
                y += 14;
            }
            if (mouse.get()) {
                y += G;
                int w = (cw - G) / 2;
                key(r, 5, Cps.leftDown(), 0, y, w, 16, showCps.get() ? "L " + cps1 : "LMB");
                key(r, 6, Cps.rightDown(), w + G, y, cw - w - G, 16, showCps.get() ? "R " + cps2 : "RMB");
            }
        }
    }

    // ================================================================ Ender Pearl / Shield cooldown
    public static final class Cooldown extends HudElementModule {
        private final Item item;
        private final NumberSetting seconds;
        private final BoolSetting always = add(new BoolSetting("Always show", false));
        private final BoolSetting barOn = add(new BoolSetting("Bar", true));
        private ItemStack stack = ItemStack.EMPTY;
        private double pct;
        private String label = "";

        Cooldown(String name, String id, Item item, double defSeconds, double x, double y) {
            super(name, "Cooldown indicator for " + name.replace(" Cooldown", "") + ".", id, false, x, y, true);
            this.item = item;
            this.seconds = add(new NumberSetting("Cooldown (s)", defSeconds, 0.5, 60, 0.5));
        }

        @Override
        public boolean layout(Render2D r, boolean preview) {
            if (mc.player == null) return false;
            ItemStack s = InvUtil.find(item);
            double p = mc.player.getCooldowns().getCooldownPercent(s, pt);
            if (p <= 0 && !always.get() && !preview) return false;
            stack = s;
            pct = p;
            if (preview && p <= 0) pct = 0.6;
            label = pct > 0 ? String.format(Locale.ROOT, "%.1fs", pct * seconds.d()) : "Ready";
            cw = PAD * 2 + 18 + Math.max(r.textWidth(label), barOn.get() ? 36 : 0);
            ch = PAD * 2 + 16;
            return true;
        }

        @Override
        public void draw(Render2D r) {
            panel(r, cw, ch);
            r.item(stack, PAD, PAD);
            int fh = r.fontHeight();
            int tx = PAD + 18;
            int col = pct > 0 ? mainColor(0) : 0xFF55FF88;
            int ty = barOn.get() ? PAD + 1 : PAD + (16 - fh) / 2;
            text(r, label, tx, ty, col);
            if (barOn.get()) {
                int bw = cw - tx - PAD;
                int by = PAD + 16 - 4;
                r.rect(tx, by, tx + bw, by + 3, 0x80000000);
                r.rect(tx, by, tx + (int) Math.round(bw * (1.0 - pct)), by + 3, col);
            }
        }
    }

    // ================================================================ Item Cooldown HUD + Tracker
    public static final class ItemCooldowns extends HudElementModule {
        private final ModeSetting scope = add(new ModeSetting("Scan", "Inventory", "Hotbar", "Inventory"));
        private final NumberSetting maxRows = add(new NumberSetting("Max rows", 6, 1, 12, 1));

        private final List<ItemStack> stacks = new ArrayList<>();
        private final List<Double> pcts = new ArrayList<>();

        ItemCooldowns() {
            super("Item Cooldowns", "All your items that are on cooldown (hotbar or full inventory).",
                    "item_cooldowns", true, 1.0, 0.45, true);
        }

        @Override
        public boolean layout(Render2D r, boolean preview) {
            List<ItemStack> ns = new ArrayList<>();
            List<Double> np = new ArrayList<>();
            if (mc.player != null) {
                Set<Item> seen = new HashSet<>();
                int limit = scope.is("Hotbar") ? 9 : 36;
                for (int i = 0; i < limit && ns.size() < maxRows.i(); i++) {
                    ItemStack s = mc.player.getInventory().getItem(i);
                    if (s.isEmpty() || !seen.add(s.getItem())) continue;
                    double p = mc.player.getCooldowns().getCooldownPercent(s, pt);
                    if (p > 0) {
                        ns.add(s);
                        np.add(p);
                    }
                }
                ItemStack off = mc.player.getOffhandItem();
                if (!off.isEmpty() && seen.add(off.getItem()) && ns.size() < maxRows.i()) {
                    double p = mc.player.getCooldowns().getCooldownPercent(off, pt);
                    if (p > 0) {
                        ns.add(off);
                        np.add(p);
                    }
                }
            }
            if (ns.isEmpty()) {
                if (!preview) return false;
                ns.add(new ItemStack(Items.ENDER_PEARL));
                np.add(0.6);
                ns.add(new ItemStack(Items.GOLDEN_APPLE));
                np.add(0.3);
            }
            stacks.clear();
            stacks.addAll(ns);
            pcts.clear();
            pcts.addAll(np);
            cw = PAD * 2 + 18 + 44;
            ch = PAD * 2 + ns.size() * 18 - 2;
            return true;
        }

        @Override
        public void draw(Render2D r) {
            panel(r, cw, ch);
            int fh = r.fontHeight();
            for (int i = 0; i < stacks.size(); i++) {
                int y = PAD + i * 18;
                double p = pcts.get(i);
                int col = mainColor(i * 20);
                r.item(stacks.get(i), PAD, y);
                text(r, Math.round(p * 100) + "%", PAD + 18, y, col);
                int bx = PAD + 18, bw = cw - bx - PAD, by = y + fh + 2;
                r.rect(bx, by, bx + bw, by + 3, 0x80000000);
                r.rect(bx, by, bx + (int) Math.round(bw * (1.0 - p)), by + 3, col);
            }
        }
    }

    // ================================================================ Container HUD
    /** Информация о контейнере, который ИГРОК САМ открыл (сундук, шалкер, воронка, раздатчик). Ничего скрытого. */
    public static final class ContainerHud extends HudElementModule {
        private final NumberSetting maxItems = add(new NumberSetting("Max item lines", 5, 1, 10, 1));

        private String title = "";
        private String slotsLine = "";
        private final List<String> items = new ArrayList<>();

        ContainerHud() {
            super("Container HUD", "Shows contents summary of a container you opened.", "container", false, 0.5, 0.03, true);
        }

        @Override
        public boolean layout(Render2D r, boolean preview) {
            List<String> lines = new ArrayList<>();
            String t;
            String sl;
            if (mc.screen instanceof AbstractContainerScreen<?> cs && isSupported(cs.getMenu())) {
                AbstractContainerMenu menu = cs.getMenu();
                int total = menu.slots.size() - 36;
                int used = 0;
                Map<String, Integer> agg = new LinkedHashMap<>();
                for (int i = 0; i < total; i++) {
                    ItemStack s = menu.slots.get(i).getItem();
                    if (s.isEmpty()) continue;
                    used++;
                    agg.merge(s.getHoverName().getString(), s.getCount(), Integer::sum);
                }
                t = cs.getTitle().getString();
                sl = "Slots: " + used + "/" + total;
                agg.entrySet().stream()
                        .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                        .limit(maxItems.i())
                        .forEach(e -> lines.add(e.getKey() + " x" + e.getValue()));
            } else if (preview) {
                t = "Container";
                sl = "Slots: 12/27";
                lines.add("Diamond x24");
                lines.add("Golden Apple x8");
            } else {
                return false;
            }
            title = t;
            slotsLine = sl;
            items.clear();
            items.addAll(lines);
            int w = Math.max(r.textWidth(title), r.textWidth(slotsLine));
            for (String s : items) w = Math.max(w, r.textWidth(s));
            cw = PAD * 2 + w;
            ch = PAD * 2 + (2 + items.size()) * (r.fontHeight() + 1) - 1;
            return true;
        }

        private static boolean isSupported(AbstractContainerMenu m) {
            return m instanceof ChestMenu || m instanceof ShulkerBoxMenu
                    || m instanceof HopperMenu || m instanceof DispenserMenu;
        }

        @Override
        public void draw(Render2D r) {
            panel(r, cw, ch);
            int fh = r.fontHeight();
            int y = PAD;
            text(r, title, PAD, y, mainColor(0));
            y += fh + 1;
            text(r, slotsLine, PAD, y, 0xFFFFFFFF);
            y += fh + 1;
            for (String s : items) {
                text(r, s, PAD, y, 0xFFDDDDDD);
                y += fh + 1;
            }
        }
    }
}
