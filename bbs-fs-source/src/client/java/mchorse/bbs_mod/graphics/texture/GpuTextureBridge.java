package mchorse.bbs_mod.graphics.texture;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.gl.GpuSampler;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Registers device-owned GPU textures with the deferred vanilla GUI without exposing a GL name. */
public final class GpuTextureBridge
{
    private static final Map<Identifier, BorrowedTexture> REGISTRATIONS = new HashMap<>();

    private GpuTextureBridge()
    {}

    /**
     * Give a non-owning GPU texture view a stable texture-manager identifier so it can be sampled by
     * {@code DrawContext.drawTexture}. The caller retains ownership and must keep the texture/view alive
     * until all GUI commands recorded with this id have been flushed.
     */
    public static Identifier register(Identifier id, GpuTexture texture, GpuTextureView view, boolean linear)
    {
        if (id == null || texture == null || view == null)
        {
            return null;
        }

        FilterMode filter = linear ? FilterMode.LINEAR : FilterMode.NEAREST;
        GpuSampler sampler = RenderSystem.getSamplerCache().get(
            AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, filter, filter, false);

        BorrowedTexture borrowed = new BorrowedTexture(texture, view, sampler);
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, borrowed);
        REGISTRATIONS.put(id, borrowed);

        return id;
    }

    /**
     * Remove a bridge registration only if it still points at the target being released. This
     * protects a newer resize/replacement that reused the identifier from being unregistered by
     * an older target's cleanup path.
     */
    public static void unregister(Identifier id, GpuTexture texture, GpuTextureView view)
    {
        BorrowedTexture borrowed = REGISTRATIONS.get(id);

        if (borrowed == null || !borrowed.matches(texture, view))
        {
            return;
        }

        var textureManager = MinecraftClient.getInstance().getTextureManager();

        if (textureManager.getTexture(id) != borrowed)
        {
            REGISTRATIONS.remove(id, borrowed);

            return;
        }

        REGISTRATIONS.remove(id, borrowed);
        textureManager.destroyTexture(id);
    }

    /** The render target owns the texture; replacing/closing this registration must not free it. */
    private static final class BorrowedTexture extends AbstractTexture
    {
        private final GpuTexture texture;
        private final GpuTextureView view;

        private BorrowedTexture(GpuTexture texture, GpuTextureView view, GpuSampler sampler)
        {
            this.texture = texture;
            this.view = view;
            this.glTexture = texture;
            this.glTextureView = view;
            this.sampler = sampler;
        }

        private boolean matches(GpuTexture texture, GpuTextureView view)
        {
            return this.texture == texture && this.view == view;
        }

        @Override
        public void close()
        {
            /* The OffscreenTarget remains the sole owner. */
        }
    }
}
