package com.minisword;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public final class MiniSwordClient implements ClientModInitializer {
    public static final String MOD_ID = "minisword";

    private static final double MAX_DISTANCE = 2.80;
    private static final double MAX_DISTANCE_SQ = MAX_DISTANCE * MAX_DISTANCE;

    private static final int DOT_SIZE = 8;
    private static final int MARGIN = 12;
    private static final int COLOR_ON = 0xFF2ECC40;
    private static final int COLOR_OFF = 0xFFE03030;

    private static boolean enabled = false;

    private static KeyMapping toggleKey;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(MOD_ID, "main"));

        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.minisword.toggle",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                category));

        ClientTickEvents.START_CLIENT_TICK.register(MiniSwordClient::onTick);

        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath(MOD_ID, "indicator"),
                (graphics, deltaTracker) -> {
                    Minecraft mc = Minecraft.getInstance();
                    int x = mc.getWindow().getGuiScaledWidth() - MARGIN - DOT_SIZE;
                    int y = mc.getWindow().getGuiScaledHeight() - MARGIN - DOT_SIZE;
                    graphics.fill(x, y, x + DOT_SIZE, y + DOT_SIZE, enabled ? COLOR_ON : COLOR_OFF);
                });
    }

    private static void onTick(Minecraft mc) {
        while (toggleKey.consumeClick()) {
            enabled = !enabled;
        }

        if (!enabled) return;

        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gameMode == null) return;
        if (mc.screen != null || mc.isPaused()) return;
        if (!player.isAlive() || player.isSpectator() || player.isUsingItem()) return;

        // Respect the vanilla attack cooldown.
        if (player.getAttackStrengthScale(0.0f) < 1.0f) return;

        // Vanilla crosshair target: stops at blocks, so no attacks through walls.
        HitResult hit = mc.hitResult;
        if (hit == null || hit.getType() != HitResult.Type.ENTITY) return;

        Entity target = ((EntityHitResult) hit).getEntity();
        if (!isValidTarget(target)) return;

        Vec3 eye = player.getEyePosition();
        if (eye.distanceToSqr(hit.getLocation()) > MAX_DISTANCE_SQ) return;

        // Hit only with a critical: wait until the player is falling.
        boolean critReady = !player.onGround()
                && player.fallDistance > 0.0
                && player.getDeltaMovement().y < 0.0
                && !player.isInWater()
                && !player.onClimbable()
                && !player.isPassenger()
                && !player.hasEffect(MobEffects.BLINDNESS);

        if (!critReady) return;

        // Vanilla gives no critical hit while sprinting.
        player.setSprinting(false);

        mc.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
    }

    private static boolean isValidTarget(Entity e) {
        return e instanceof LivingEntity
                && !(e instanceof ArmorStand)
                && !e.isSpectator()
                && e.isAlive()
                && e.isAttackable();
    }
}
