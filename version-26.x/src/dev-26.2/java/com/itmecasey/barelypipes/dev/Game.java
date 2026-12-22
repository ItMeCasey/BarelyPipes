package com.itmecasey.barelypipes.dev;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

/** The few client calls of the camera tour that changed name between game versions. */
final class Game {
    private Game() {
    }

    static boolean loading() {
        return Minecraft.getInstance().gui.overlay() != null;
    }

    static @Nullable Screen screen() {
        return Minecraft.getInstance().gui.screen();
    }

    static void show(@Nullable Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }

    static void clearMessages() {
        Minecraft.getInstance().gui.hud.getChat().clearMessages(false);
        Minecraft.getInstance().gui.toastManager().clear();
    }

    static RenderTarget target() {
        return Minecraft.getInstance().gameRenderer.mainRenderTarget();
    }
}
