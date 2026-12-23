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

import net.ccbluex.liquidbounce.config.types.group.ToggleableValueGroup
import net.ccbluex.liquidbounce.event.events.DisconnectEvent
import net.ccbluex.liquidbounce.event.events.PacketEvent
import net.ccbluex.liquidbounce.event.events.PlayerMoveEvent
import net.ccbluex.liquidbounce.event.events.PlayerPostTickEvent
import net.ccbluex.liquidbounce.event.events.ServerConnectEvent
import net.ccbluex.liquidbounce.event.events.TransferOrigin
import net.ccbluex.liquidbounce.event.events.WorldChangeEvent
import net.ccbluex.liquidbounce.event.handler
import net.ccbluex.liquidbounce.features.module.modules.movement.elytrafly.ModuleElytraFly
import net.ccbluex.liquidbounce.utils.entity.moving
import net.ccbluex.liquidbounce.utils.entity.withStrafe
import net.ccbluex.liquidbounce.utils.math.copy
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket
import net.minecraft.world.phys.Vec3

internal object ElytraFlyModeStatic : ElytraFlyMode("Static") {

    /**
     * Only runs the exploit while the player isn't moving.
     * This might save some durability points
     * while not moving as some anti-cheats just detect this exploit when you move.
     */
    val durabilityExploitNotWhileMove by boolean("DurabilityExploitNotWhileNoMove", false)

    /**
     * Allows you to add a glide effect when you're not moving.
     * This can prevent you from getting kicked for "flying is not enabled on this server" when you're not moving.
     */
    object Glide : ToggleableValueGroup(this, "Glide", false) {

        private val adaptiveController = ElytraFlyAdaptiveHorizontal(0.0)
        private var previousPosition: Vec3? = null

        /**
         * How fast the static glide should be.
         */
        val verticalGlide by float("Vertical", 0.01f, 0f..1f)
        private val horizontalGlideValue = float("Horizontal", 0f, 0f..10f).onChanged {
            if (adaptiveHorizontal) {
                resetAdaptiveState()
            }
        }
        private val horizontalGlide by horizontalGlideValue
        private val adaptiveHorizontal by boolean("AdaptiveHorizontal", false).onChanged {
            resetAdaptiveState()
        }

        val horizontalSpeed: Double
            get() = if (adaptiveHorizontal) adaptiveController.speed else horizontalGlide.toDouble()

        override fun onEnabled() {
            resetAdaptiveState()
        }

        override fun onDisabled() {
            resetAdaptiveState()
        }

        private fun resetAdaptiveState() {
            adaptiveController.reset(horizontalGlide.toDouble())
            previousPosition = null
        }

        @Suppress("unused")
        private val adaptiveSpeedHandler = handler<PlayerPostTickEvent> {
            val position = player.position()
            val previousPosition = previousPosition
            this.previousPosition = position

            if (!adaptiveHorizontal || !player.isFallFlying || ModuleElytraFly.shouldNotOperate()) {
                adaptiveController.update(null, false, false)
                return@handler
            }

            val input = player.input.keyPresses
            if (ModuleElytraFly.Speed.enabled &&
                (input.forward || input.backward || input.left || input.right)
            ) {
                adaptiveController.update(null, false, false)
                return@handler
            }

            if (previousPosition == null) {
                adaptiveController.update(null, false, false)
                return@handler
            }

            val sampleSpeed = position.subtract(previousPosition).horizontalDistance()
            val hasMovement = player.moving || sampleSpeed > MIN_MOVEMENT_SPEED
            adaptiveController.update(sampleSpeed, hasMovement, player.horizontalCollision)
        }

        @Suppress("unused")
        private val correctionHandler = handler<PacketEvent> { event ->
            if (adaptiveHorizontal && player.isFallFlying &&
                event.origin == TransferOrigin.INCOMING &&
                event.packet is ClientboundPlayerPositionPacket
            ) {
                adaptiveController.onCorrection()
                previousPosition = null
            }
        }

        @Suppress("unused")
        private val connectionHandler = handler<ServerConnectEvent> {
            resetAdaptiveState()
        }

        @Suppress("unused")
        private val disconnectHandler = handler<DisconnectEvent> {
            resetAdaptiveState()
        }

        @Suppress("unused")
        private val worldChangeHandler = handler<WorldChangeEvent> {
            resetAdaptiveState()
        }

        private const val MIN_MOVEMENT_SPEED = 0.001

    }

    init {
        tree(Glide)
    }

    @Suppress("unused")
    private val moveHandler = handler<PlayerMoveEvent> { event ->
        if (ModuleElytraFly.shouldNotOperate() || !player.isFallFlying) {
            return@handler
        }

        val speed = ModuleElytraFly.Speed.enabled
        val input = player.input.keyPresses
        val isMoving = input.forward || input.backward || input.left || input.right
        if (speed && isMoving) {
            event.movement = event.movement.withStrafe(speed = ModuleElytraFly.Speed.horizontal.toDouble())
        } else {
            var glideX = 0.0
            var glideZ = 0.0
            if (Glide.running) {
                val normalized = event.movement.normalize()
                glideX = normalized.x * Glide.horizontalSpeed
                glideZ = normalized.z * Glide.horizontalSpeed
            }

            event.movement = event.movement.copy(x = glideX, z = glideZ)
        }

        event.movement.y = when {
            mc.options.keyJump.isDown && speed -> ModuleElytraFly.Speed.vertical.toDouble()
            mc.options.keyShift.isDown && speed -> -ModuleElytraFly.Speed.vertical.toDouble()
            else -> if (Glide.running) -Glide.verticalGlide.toDouble() else 0.0
        }
    }

}
