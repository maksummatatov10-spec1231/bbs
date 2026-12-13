package mchorse.bbs_mod.graphics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;

/**
 * One pixel of the finished frame, for the interface to look at — what the colour picker's
 * eyedropper takes its colour from.
 *
 * <p>The interface in 1.21.11 is deferred: an element only records its draws, and the whole picture
 * is composited after the screen is done painting. The request is therefore answered after
 * composition using Minecraft's renderer-neutral framebuffer screenshot/readback API. This keeps
 * the picker independent of OpenGL framebuffer ids and {@code glReadPixels}.</p>
 */
public class ScreenPixelProbe
{
    private static int requestX = -1;
    private static int requestY = -1;

    private static final long MIN_READBACK_INTERVAL_NANOS = 80_000_000L;

    private static int sample;
    private static boolean sampled;
    private static boolean readbackPending;
    private static long lastReadbackNanos;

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
        long now = System.nanoTime();

        if (requestX < 0 || readbackPending || now - lastReadbackNanos < MIN_READBACK_INTERVAL_NANOS)
        {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        net.minecraft.client.gl.Framebuffer framebuffer = client.getFramebuffer();

        if (framebuffer == null || framebuffer.getColorAttachment() == null)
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
        lastReadbackNanos = now;

        ScreenshotRecorder.takeScreenshot(framebuffer, (NativeImage image) ->
        {
            try
            {
                if (x < image.getWidth() && y < image.getHeight())
                {
                    /* Screenshot images use top-left origin; the UI request uses GL bottom-left. */
                    sample = image.getColorArgb(x, image.getHeight() - 1 - y) | 0xFF000000;
                    sampled = true;
                }
            }
            finally
            {
                image.close();
                readbackPending = false;
            }
        });
    }
}
