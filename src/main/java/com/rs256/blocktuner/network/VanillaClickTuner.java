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
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Queue;

/**
 * Tunes note blocks with ordinary right click packets, for servers without BlockTuner.
 */
@Environment(EnvType.CLIENT)
public final class VanillaClickTuner {

    private static final int NOTE_COUNT = 25;
    // One entry per click. Can be spread over ticks, as Paper may drop use packets that arrive in a burst.
    private static final Queue<BlockPos> pendingClicks = new ArrayDeque<>();

    private VanillaClickTuner() {
    }

    public static void tune(BlockPos pos, int note) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return;
        }
        BlockState state = client.level.getBlockState(pos);
        if (state.getBlock() != Blocks.NOTE_BLOCK) {
            return;
        }
        pendingClicks.removeIf(pos::equals);
        int clicks = Math.floorMod(note - state.getValue(NoteBlock.NOTE), NOTE_COUNT);
        for (int i = 0; i < clicks; i++) {
            pendingClicks.add(pos);
        }
    }

    public static void tick(Minecraft client) {
        // Clicking while sneaking would use the held item instead of tuning, so wait.
        if (client.level == null || client.player == null || client.gameMode == null || client.player.isSecondaryUseActive()) {
            return;
        }
        for (int i = 0; i < BlockTunerConfig.getVanillaClicksPerTick() && !pendingClicks.isEmpty(); i++) {
            click(client, pendingClicks.remove());
        }
    }

    private static void click(Minecraft client, BlockPos pos) {
        BlockState state = client.level.getBlockState(pos);
        if (state.getBlock() != Blocks.NOTE_BLOCK) {
            return;
        }
        // Clicking the top face with a mob head would place it, so click the bottom face.
        BlockHitResult hitResult = new BlockHitResult(Vec3.atCenterOf(pos), Direction.DOWN, pos, false);
        client.gameMode.startPrediction(client.level, sequence -> {
            // Predict the new note so the next click count is right before the server responds.
            client.level.setBlock(pos, state.cycle(NoteBlock.NOTE), 2 | 16);
            return new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, hitResult, sequence);
        });
    }

    public static void clear() {
        pendingClicks.clear();
    }
}
