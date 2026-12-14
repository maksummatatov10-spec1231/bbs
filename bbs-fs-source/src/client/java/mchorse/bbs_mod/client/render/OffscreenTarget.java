package mchorse.bbs_mod.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import mchorse.bbs_mod.graphics.texture.GpuTextureBridge;
import net.minecraft.util.Identifier;

/**
 * A reusable device-owned colour target for custom-shader GUI effects (marching ants, pixelate/
 * erase, subtitle blur). The two-phase GUI composites recorded elements at the END of the frame,
 * so an immediate custom pass drawn mid-record would be overpainted; the working pattern (proven
 * by the stencil hover highlight) is: render the effect into an off-screen texture with a manual
 * pass, then blit that texture back through the RECORDED identifier-based GUI texture path,
 * which composites at the right spot in the element order without exposing a backend-specific texture name.
 *
 * <p>Extracted from {@code StencilFormFramebuffer.ensureHighlightTarget} so every effect doesn't
 * re-spell the ensure/release dance. One instance per viewport/effect — a shared static target
 * breaks as soon as two live viewports record blits of it in the same frame (the second write
 * wins for both, composite happens later).
 */
public class OffscreenTarget
{
    private static final java.util.concurrent.atomic.AtomicInteger NEXT_ID = new java.util.concurrent.atomic.AtomicInteger();

    private final String label;

    private GpuTexture texture;
    private GpuTextureView view;
    private final Identifier identifier;
    private GpuTexture registeredTexture;
    private GpuTextureView registeredView;
    private int width = -1;
    private int height = -1;

    public OffscreenTarget(String label)
    {
        this.label = label;
        String path = "offscreen/" + label.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_") + "_" + NEXT_ID.getAndIncrement();
        this.identifier = Identifier.of("bbs", path);
    }

    /** (Re)build the target at {@code w}x{@code h}. Cheap no-op while the size is unchanged. */
    public GpuTextureView ensure(int w, int h)
    {
        if (this.view != null && this.width == w && this.height == h)
        {
            return this.view;
        }

        this.release();

        this.texture = RenderSystem.getDevice().createTexture(this.label,
            GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_COPY_DST,
            TextureFormat.RGBA8, w, h, 1, 1);
        this.view = RenderSystem.getDevice().createTextureView(this.texture);

        this.width = w;
        this.height = h;

        return this.view;
    }

    public GpuTextureView getView()
    {
        return this.view;
    }

    /**
     * Texture-manager handle for deferred GUI sampling. No GL name escapes this target; the render
     * target stays alive until the GUI command queue has consumed the registered view.
     */
    public Identifier getIdentifier()
    {
        if (this.texture == null || this.view == null)
        {
            return null;
        }

        if (this.texture != this.registeredTexture || this.view != this.registeredView)
        {
            GpuTextureBridge.register(this.identifier, this.texture, this.view, false);
            this.registeredTexture = this.texture;
            this.registeredView = this.view;
        }

        return this.identifier;
    }

    public int getWidth()
    {
        return this.width;
    }

    public int getHeight()
    {
        return this.height;
    }

    public void release()
    {
        GpuTextureBridge.unregister(this.identifier, this.texture, this.view);

        if (this.view != null)
        {
            this.view.close();
            this.view = null;
        }

        if (this.texture != null)
        {
            this.texture.close();
            this.texture = null;
        }

        this.width = -1;
        this.height = -1;
        this.registeredTexture = null;
        this.registeredView = null;
    }
}
