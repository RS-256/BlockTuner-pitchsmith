/*
 *     Copyright (c) 2026, rs256.
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU Lesser General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU Lesser General Public License for more details.
 *
 *     You should have received a copy of the GNU Lesser General Public License
 *     along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.rs256.blocktuner.network;

import com.rs256.blocktuner.BlockTunerConfig;
import com.rs256.blocktuner.display.TuningScreen;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayDeque;
import java.util.Queue;

/**
 * Tunes freshly placed note blocks to the last note selected in the tuning GUI.
 */
@Environment(EnvType.CLIENT)
public final class ContinuousTuner {

    private static final Queue<BlockPos> placedBlocks = new ArrayDeque<>();
    private static boolean useKeyHeldSincePlacement = false;

    private ContinuousTuner() {
    }

    /**
     * Without a recorded note or a way to tune on this server, placing a note block behaves as if the mode was off.
     */
    public static boolean canTune() {
        return BlockTunerConfig.isContinuousTuning()
            && BlockTunerConfig.getLastTunedNote() != BlockTunerConfig.NO_NOTE
            && (BlockTunerConfig.onBlockTunerServer || BlockTunerConfig.shouldUseVanillaClicks());
    }

    // The client places the block before it sends the use packet, so tuning has to wait until the end of the tick.
    public static void onPlaced(BlockPos pos) {
        placedBlocks.add(pos.immutable());
    }

    public static void markPlacement() {
        useKeyHeldSincePlacement = true;
    }

    /**
     * Holding the use key repeats the click, which would open the GUI of the note block that was just placed.
     */
    public static boolean shouldIgnoreHeldClick() {
        return BlockTunerConfig.isContinuousTuning() && useKeyHeldSincePlacement;
    }

    public static void tick(Minecraft client) {
        if (!client.options.keyUse.isDown()) {
            useKeyHeldSincePlacement = false;
        }
        if (client.level == null) {
            return;
        }
        while (!placedBlocks.isEmpty()) {
            BlockPos pos = placedBlocks.remove();
            if (client.level.getBlockState(pos).getBlock() == Blocks.NOTE_BLOCK) {
                TuningScreen.sendTuningPacket(pos, BlockTunerConfig.getLastTunedNote());
            }
        }
    }

    public static void clear() {
        placedBlocks.clear();
        useKeyHeldSincePlacement = false;
    }
}
