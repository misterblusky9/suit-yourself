package com.misterblusky9.suityourself.compat.simulated.live.client;

import foundry.veil.api.client.render.framebuffer.AdvancedFbo;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.server.packs.resources.ResourceManager;

final class CanvasTexture extends AbstractTexture {
    private final AdvancedFbo picture;

    CanvasTexture(AdvancedFbo picture) {
        this.picture = picture;
    }

    @Override
    public int getId() {
        return this.picture.getColorTextureAttachment(0).getId();
    }

    @Override
    public void load(ResourceManager resources) {
    }

    @Override
    public void releaseId() {
    }
}
