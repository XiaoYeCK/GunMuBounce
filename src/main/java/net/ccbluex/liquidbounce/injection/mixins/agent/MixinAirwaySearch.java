/*
 * This file is part of LiquidBounce (https://github.com/CCBlueX/LiquidBounce)
 *
 * Copyright (c) 2015 - 2026 CCBlueX
 *
 * LiquidBounce is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * LiquidBounce is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with LiquidBounce. If not, see <https://www.gnu.org/licenses/>.
 */
package net.ccbluex.liquidbounce.injection.mixins.agent;

import net.ccbluex.agent.math.BlockPos;
import net.ccbluex.agent.math.Vec3;
import net.ccbluex.agent.pathfinder.glide.AirwaySearch;
import net.ccbluex.agent.pathfinder.route.Destination;
import net.ccbluex.agent.pathfinder.route.Limits;
import net.ccbluex.agent.pathfinder.route.WeightedEdge;
import net.ccbluex.agent.pathfinder.terrain.Terrain;
import net.ccbluex.liquidbounce.utils.navigation.YLockedLevelBlocks;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;

@NullMarked
@Mixin(value = AirwaySearch.class, remap = false)
public abstract class MixinAirwaySearch {

    @Unique
    private boolean liquidbounce$fixedY;

    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void liquidbounce$lockGoalY(
        Terrain terrain,
        Vec3 start,
        Destination goal,
        double clearance,
        Limits limits,
        CallbackInfo ci
    ) {
        if (terrain.getLevel() instanceof YLockedLevelBlocks) {
            liquidbounce$fixedY = true;
        }
    }

    @Inject(
        method = "neighbors$net_ccbluex_minecraft_agent_common",
        at = @At("RETURN"),
        cancellable = true,
        remap = false
    )
    private void liquidbounce$keepNeighborsOnLayer(
        BlockPos node,
        CallbackInfoReturnable<Iterable<WeightedEdge<BlockPos>>> cir
    ) {
        if (liquidbounce$fixedY) {
            var neighbors = new ArrayList<WeightedEdge<BlockPos>>();
            for (var edge : cir.getReturnValue()) {
                if (edge.getNode().getY() == node.getY()) {
                    neighbors.add(edge);
                }
            }
            cir.setReturnValue(neighbors);
        }
    }

}
