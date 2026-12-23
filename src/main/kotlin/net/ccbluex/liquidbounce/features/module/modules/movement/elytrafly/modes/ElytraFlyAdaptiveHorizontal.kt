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
package net.ccbluex.liquidbounce.features.module.modules.movement.elytrafly.modes

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal class ElytraFlyAdaptiveHorizontal(initialSpeed: Double) {

    var speed = initialSpeed.coerceAtLeast(0.0)
        private set

    private var confirmedSpeed = speed
    private var filteredObservedSpeed: Double? = null
    private var stableTicks = 0
    private var slowTicks = 0
    private var slowdownCooldown = 0
    private var correctionCooldown = 0
    private var correctionWindowTicks = 0
    private var probeTicksRemaining = 0
    private var correctionsInWindow = 0

    fun reset(initialSpeed: Double) {
        speed = initialSpeed.coerceAtLeast(0.0)
        confirmedSpeed = speed
        filteredObservedSpeed = null
        stableTicks = 0
        slowTicks = 0
        slowdownCooldown = 0
        correctionCooldown = 0
        correctionWindowTicks = 0
        probeTicksRemaining = 0
        correctionsInWindow = 0
    }

    fun onCorrection() {
        if (probeTicksRemaining > 0) {
            correctionsInWindow = if (correctionWindowTicks > 0) correctionsInWindow + 1 else 1
            correctionWindowTicks = CORRECTION_WINDOW_TICKS
        } else {
            correctionsInWindow = 0
            correctionWindowTicks = 0
        }
        correctionCooldown = max(correctionCooldown, CORRECTION_COOLDOWN_TICKS)
        filteredObservedSpeed = null
        stableTicks = 0
        slowTicks = 0

        if (probeTicksRemaining > 0 && correctionsInWindow >= REQUIRED_CORRECTIONS) {
            speed = min(speed, confirmedSpeed) * CORRECTION_BACKOFF
            confirmedSpeed = speed
            correctionsInWindow = 0
            correctionWindowTicks = 0
            correctionCooldown = CORRECTION_BACKOFF_COOLDOWN_TICKS
        }
    }

    fun update(sampleSpeed: Double?, hasMovement: Boolean, horizontalCollision: Boolean) {
        if (correctionWindowTicks > 0 && --correctionWindowTicks == 0) {
            correctionsInWindow = 0
        }
        if (probeTicksRemaining > 0 && --probeTicksRemaining == 0) {
            correctionsInWindow = 0
            correctionWindowTicks = 0
        }
        if (slowdownCooldown > 0) {
            slowdownCooldown--
        }
        if (correctionCooldown > 0) {
            correctionCooldown--
        }

        if (!hasMovement || sampleSpeed == null || !sampleSpeed.isFinite() || sampleSpeed < 0.0) {
            stableTicks = 0
            slowTicks = 0
            filteredObservedSpeed = null
            return
        }

        val previousSpeed = filteredObservedSpeed
        if (previousSpeed != null && sampleSpeed > previousSpeed * MAX_SAMPLE_SPEED_MULTIPLIER &&
            sampleSpeed - previousSpeed > MIN_SAMPLE_SPEED_DIFFERENCE
        ) {
            stableTicks = 0
            slowTicks = 0
            return
        }

        val filteredSpeed = previousSpeed?.let {
            it + (sampleSpeed - it) * SPEED_FILTER_STRENGTH
        } ?: sampleSpeed
        filteredObservedSpeed = filteredSpeed

        if (correctionCooldown > 0) {
            stableTicks = 0
            return
        }

        val isSignificantDrop = previousSpeed != null &&
            previousSpeed > MIN_OBSERVED_SPEED &&
            sampleSpeed < previousSpeed * SIGNIFICANT_DROP_RATIO
        slowTicks = if (isSignificantDrop) slowTicks + 1 else 0

        if (slowdownCooldown == 0 &&
            (horizontalCollision && isSignificantDrop || slowTicks >= REQUIRED_SLOW_TICKS)
        ) {
            speed *= SLOWDOWN_MULTIPLIER
            confirmedSpeed = min(confirmedSpeed, speed)
            stableTicks = 0
            slowTicks = 0
            slowdownCooldown = SLOWDOWN_COOLDOWN_TICKS
            return
        }

        val isStable = previousSpeed != null &&
            abs(sampleSpeed - previousSpeed) <= max(previousSpeed * STABLE_SPEED_VARIANCE, MIN_STABLE_SPEED_VARIANCE)
        stableTicks = if (isStable) stableTicks + 1 else 0

        if (stableTicks >= STABLE_TICKS_TO_INCREASE) {
            confirmedSpeed = speed
            speed = (speed + max(MIN_SPEED_INCREASE, speed * SPEED_INCREASE_RATIO))
                .takeIf(Double::isFinite) ?: Double.MAX_VALUE
            probeTicksRemaining = CORRECTION_PROBE_WINDOW_TICKS
            correctionsInWindow = 0
            correctionWindowTicks = 0
            stableTicks = 0
        }
    }

    private companion object {
        const val CORRECTION_BACKOFF = 0.85
        const val CORRECTION_BACKOFF_COOLDOWN_TICKS = 100
        const val CORRECTION_COOLDOWN_TICKS = 40
        const val CORRECTION_PROBE_WINDOW_TICKS = 100
        const val CORRECTION_WINDOW_TICKS = 200
        const val MAX_SAMPLE_SPEED_MULTIPLIER = 2.5
        const val MIN_OBSERVED_SPEED = 0.02
        const val MIN_SAMPLE_SPEED_DIFFERENCE = 0.25
        const val MIN_SPEED_INCREASE = 0.05
        const val MIN_STABLE_SPEED_VARIANCE = 0.02
        const val REQUIRED_CORRECTIONS = 2
        const val REQUIRED_SLOW_TICKS = 2
        const val SIGNIFICANT_DROP_RATIO = 0.75
        const val SLOWDOWN_COOLDOWN_TICKS = 20
        const val SLOWDOWN_MULTIPLIER = 0.9
        const val SPEED_FILTER_STRENGTH = 0.25
        const val SPEED_INCREASE_RATIO = 0.01
        const val STABLE_SPEED_VARIANCE = 0.15
        const val STABLE_TICKS_TO_INCREASE = 40
    }
}
