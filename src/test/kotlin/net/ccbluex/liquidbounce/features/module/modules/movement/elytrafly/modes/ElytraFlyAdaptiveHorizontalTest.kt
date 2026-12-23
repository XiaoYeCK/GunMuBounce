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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ElytraFlyAdaptiveHorizontalTest {

    @Test
    fun `starts from the configured glide speed`() {
        val adaptiveHorizontal = ElytraFlyAdaptiveHorizontal(2.5)

        assertEquals(2.5, adaptiveHorizontal.speed)
    }

    @Test
    fun `increases speed after a stable interval`() {
        val adaptiveHorizontal = ElytraFlyAdaptiveHorizontal(1.0)

        repeat(50) {
            adaptiveHorizontal.update(1.0, hasMovement = true, horizontalCollision = false)
        }

        assertTrue(adaptiveHorizontal.speed > 1.0)
    }

    @Test
    fun `slows down after repeated observed speed drops`() {
        val adaptiveHorizontal = ElytraFlyAdaptiveHorizontal(1.0)
        repeat(3) {
            adaptiveHorizontal.update(1.0, hasMovement = true, horizontalCollision = false)
        }

        repeat(2) {
            adaptiveHorizontal.update(0.5, hasMovement = true, horizontalCollision = false)
        }

        assertTrue(adaptiveHorizontal.speed < 1.0)
    }

    @Test
    fun `backs off after repeated corrections during a speed probe`() {
        val adaptiveHorizontal = ElytraFlyAdaptiveHorizontal(1.0)
        repeat(50) {
            adaptiveHorizontal.update(1.0, hasMovement = true, horizontalCollision = false)
        }
        val probedSpeed = adaptiveHorizontal.speed

        adaptiveHorizontal.onCorrection()
        assertEquals(probedSpeed, adaptiveHorizontal.speed)

        adaptiveHorizontal.onCorrection()

        assertTrue(adaptiveHorizontal.speed < probedSpeed)
    }

    @Test
    fun `reset starts a fresh learning session`() {
        val adaptiveHorizontal = ElytraFlyAdaptiveHorizontal(1.0)
        repeat(50) {
            adaptiveHorizontal.update(1.0, hasMovement = true, horizontalCollision = false)
        }
        adaptiveHorizontal.onCorrection()

        adaptiveHorizontal.reset(2.0)

        assertEquals(2.0, adaptiveHorizontal.speed)
        adaptiveHorizontal.onCorrection()
        assertEquals(2.0, adaptiveHorizontal.speed)
    }
}
