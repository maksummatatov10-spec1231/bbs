package mchorse.bbs_mod.graphics;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.logging.LogUtils;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;

import java.nio.ByteBuffer;

/**
 * One pixel of the finished frame, for the interface to look at — what the colour picker's
 * eyedropper takes its colour from.
 *
 * <p>The interface in 1.21.11 is deferred: an element only records its draws, and the whole picture
 * is composited after the screen is done painting. The request is answered after composition using
 * the device command encoder's one-pixel texture-to-buffer copy, so no OpenGL framebuffer id or
 * {@code glReadPixels} is involved and the entire screen is not downloaded for a single sample.</p>
 */
public class ScreenPixelProbe
{
    private static final Logger LOGGER = LogUtils.getLogger();

    private static int requestX = -1;
    private static int requestY = -1;

    private static int sample;
    private static boolean sampled;
    private static boolean readbackPending;

    /** Ask for the pixel at framebuffer coordinates, y counted from the bottom as in GL. */
    public static void request(int x, int y)
    {
        requestX = x;
        requestY = y;
    }

    /** Whether anything has been read yet — false until the first ask has been answered. */
    public static boolean hasSample()
    {
        return sampled;
    }

    /** The last pixel read, opaque ARGB. */
    public static int getSample()
    {
        return sample;
    }

    /** Answer the ask, if there is one: the interface has just been composited into the framebuffer. */
    public static void fulfill()
    {
        if (requestX < 0 || readbackPending)
        {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        net.minecraft.client.gl.Framebuffer framebuffer = client.getFramebuffer();
        GpuTexture color = framebuffer == null ? null : framebuffer.getColorAttachment();

        if (color == null)
        {
            return;
        }

        int x = requestX;
        int y = requestY;
        int width = framebuffer.textureWidth;
        int height = framebuffer.textureHeight;

        if (x < 0 || y < 0 || x >= width || y >= height)
        {
            requestX = -1;
            requestY = -1;

            return;
        }

        requestX = -1;
        requestY = -1;
        readbackPending = true;

        GpuBuffer readback = RenderSystem.getDevice().createBuffer(
            () -> "bbs:eyedropper_pixel_readback",
            GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_MAP_READ,
            256L
        );
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

        try
        {
            encoder.copyTextureToBuffer(color, readback, 0L, () ->
            {
                try (GpuBuffer.MappedView view = encoder.mapBuffer(readback, true, false))
                {
                    ByteBuffer pixel = view.data();
                    int r = pixel.get(0) & 0xFF;
                    int g = pixel.get(1) & 0xFF;
                    int b = pixel.get(2) & 0xFF;

                    sample = 0xFF000000 | (r << 16) | (g << 8) | b;
                    sampled = true;
                }
                catch (RuntimeException e)
                {
                    LOGGER.error("Could not map GPU pixel readback for eyedropper", e);
                }
                finally
                {
                    readback.close();
                    readbackPending = false;
                }
            }, 0, x, height - 1 - y, 1, 1);
        }
        catch (RuntimeException e)
        {
            readback.close();
            readbackPending = false;
            LOGGER.error("Could not queue GPU pixel readback for eyedropper", e);
        }
    }
}
