package com.averon.modules.player;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.setting.BoolSetting;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class AutoToolModule extends Module {
    private final BoolSetting switchBack = add(new BoolSetting("Switch back", true));
    private int previousSlot = -1;

    public AutoToolModule() {
        super("AutoTool", "Selects the fastest hotbar tool for the block you mine.", Category.PLAYER);
    }

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null || mc.level == null || mc.screen != null) return;
        var inv = p.getInventory();

        boolean mining = mc.options.keyAttack.isDown()
                && mc.hitResult instanceof BlockHitResult bhr
                && bhr.getType() == HitResult.Type.BLOCK;

        if (!mining) {
            if (previousSlot != -1 && switchBack.get()) inv.setSelectedSlot(previousSlot);
            previousSlot = -1;
            return;
        }

        BlockHitResult hit = (BlockHitResult) mc.hitResult;
        BlockState state = mc.level.getBlockState(hit.getBlockPos());
        int current = inv.getSelectedSlot();
        int best = current;
        float bestSpeed = inv.getItem(current).getDestroySpeed(state);

        for (int i = 0; i < 9; i++) {
            ItemStack stack = inv.getItem(i);
            float speed = stack.getDestroySpeed(state);
            if (speed > bestSpeed) {
                bestSpeed = speed;
                best = i;
            }
        }
        if (best != current) {
            if (previousSlot == -1) previousSlot = current;
            inv.setSelectedSlot(best);
        }
    }

    @Override
    public void onDisable() {
        if (mc.player != null && previousSlot != -1 && switchBack.get()) {
            mc.player.getInventory().setSelectedSlot(previousSlot);
        }
        previousSlot = -1;
    }
}
