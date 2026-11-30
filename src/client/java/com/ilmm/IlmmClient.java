package com.ilmm;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;

public class IlmmClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        WorldRenderEvents.START.register(ctx -> {
            MinecraftClient c = MinecraftClient.getInstance();
            if (c.world == null || c.player == null || c.world.getTimeOfDay() < 24000) return;
            float end = Math.max(18.0f, 80.0f - (((c.world.getTimeOfDay() - 24000) / 24000.0f) * 12.0f));
            RenderSystem.setShaderFogStart(end * 0.25f); RenderSystem.setShaderFogEnd(end); RenderSystem.setShaderFogColor(0.06f, 0.06f, 0.08f, 1.0f);
        });
    }
}
