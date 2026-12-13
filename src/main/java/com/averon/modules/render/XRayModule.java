package com.averon.modules.render;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.render.Projector;
import com.averon.render.Render2D;
import com.averon.setting.BoolSetting;
import com.averon.setting.NumberSetting;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * X-Ray в виде оверлея: сканирует блоки вокруг и рисует рамки вокруг руд
 * сквозь стены. Не трогает рендер чанков, поэтому не зависит от версии рендера.
 */
public class XRayModule extends Module {
    private final NumberSetting radius = add(new NumberSetting("Radius", 16, 4, 32, 1));
    private final BoolSetting coal = add(new BoolSetting("Coal", false));
    private final BoolSetting iron = add(new BoolSetting("Iron", true));
    private final BoolSetting copper = add(new BoolSetting("Copper", false));
    private final BoolSetting gold = add(new BoolSetting("Gold", true));
    private final BoolSetting redstone = add(new BoolSetting("Redstone", false));
    private final BoolSetting lapis = add(new BoolSetting("Lapis", false));
    private final BoolSetting diamond = add(new BoolSetting("Diamond", true));
    private final BoolSetting emerald = add(new BoolSetting("Emerald", true));
    private final BoolSetting debris = add(new BoolSetting("Ancient Debris", true));

    private record Hit(BlockPos pos, int color) {}

    private volatile List<Hit> hits = new ArrayList<>();
    // Инкрементальный скан: несколько слоёв за тик вместо одного огромного скана раз в секунду
    private List<Hit> building = new ArrayList<>();
    private boolean scanning;
    private int scanX, scanRad, cooldown;
    private BlockPos scanCenter;
    private static final int LAYERS_PER_TICK = 2;

    public XRayModule() {
        super("X-Ray", "Highlights ores through walls (overlay).", Category.RENDER);
    }

    @Override
    public void onEnable() {
        scanning = false;
        cooldown = 0;
    }

    @Override
    public void onTick() {
        var p = mc.player;
        var level = mc.level;
        if (p == null || level == null) return;

        if (!scanning) {
            if (cooldown-- > 0) return;
            scanCenter = p.blockPosition();
            scanRad = radius.i();
            scanX = -scanRad;
            building = new ArrayList<>();
            scanning = true;
        }

        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int l = 0; l < LAYERS_PER_TICK && scanX <= scanRad; l++, scanX++) {
            for (int y = -scanRad; y <= scanRad; y++) {
                for (int z = -scanRad; z <= scanRad; z++) {
                    m.set(scanCenter.getX() + scanX, scanCenter.getY() + y, scanCenter.getZ() + z);
                    BlockState s = level.getBlockState(m);
                    if (s.isAir()) continue;
                    int color = colorOf(s);
                    if (color != 0) building.add(new Hit(m.immutable(), color));
                }
            }
        }

        if (scanX > scanRad) {
            final BlockPos c = scanCenter;
            building.sort(Comparator.comparingDouble(h -> h.pos().distSqr(c)));
            hits = building;
            scanning = false;
            cooldown = 10;
        }
    }

    private int colorOf(BlockState s) {
        if (coal.get() && s.is(BlockTags.COAL_ORES)) return 0xFF3B3B3B;
        if (iron.get() && s.is(BlockTags.IRON_ORES)) return 0xFFD8AF93;
        if (copper.get() && s.is(BlockTags.COPPER_ORES)) return 0xFFE07B39;
        if (gold.get() && s.is(BlockTags.GOLD_ORES)) return 0xFFFFD83D;
        if (redstone.get() && s.is(BlockTags.REDSTONE_ORES)) return 0xFFFF2E2E;
        if (lapis.get() && s.is(BlockTags.LAPIS_ORES)) return 0xFF3D5BFF;
        if (diamond.get() && s.is(BlockTags.DIAMOND_ORES)) return 0xFF3DFFF0;
        if (emerald.get() && s.is(BlockTags.EMERALD_ORES)) return 0xFF3DFF6A;
        if (debris.get() && s.is(Blocks.ANCIENT_DEBRIS)) return 0xFFB5651D;
        return 0;
    }

    @Override
    public void onRender2D(Render2D r, float pt) {
        if (!Projector.begin(pt, r.width(), r.height())) return;
        int drawn = 0;
        for (Hit h : hits) {
            if (drawn >= 300) break;
            BlockPos p = h.pos();
            double[] b = Projector.projectBox(p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 1, p.getZ() + 1);
            if (b == null) continue;
            r.outline((int) b[0], (int) b[1], (int) b[2], (int) b[3], h.color());
            drawn++;
        }
    }

    @Override
    public void onDisable() {
        hits = new ArrayList<>();
    }

    @Override
    public void onDisconnect() {
        hits = new ArrayList<>();
    }
}
