package mchorse.bbs_mod.utils;

import com.mojang.blaze3d.opengl.GlStateManager;
import mchorse.bbs_mod.graphics.PixelPackState;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.resources.Pixels;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.ClipboardOwner;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.FloatBuffer;

/**
 * Screenshot recorder
 *
 * This class is responsible for taking a screenshot and saving it in
 * the screenshot's directory
 */
public class ScreenshotRecorder implements ClipboardOwner
{
    public File screenshots;

    public boolean take;
    public boolean toBuffer;

    public ScreenshotRecorder(File screenshots)
    {
        this.screenshots = screenshots;
        this.screenshots.mkdirs();
    }

    @Override
    public void lostOwnership(Clipboard clipboard, Transferable contents)
    {}

    public File getScreenshots()
    {
        return this.screenshots;
    }

    public void takeScreenshot(File output, Texture texture)
    {
        this.takeScreenshot(output, texture.id, texture.width, texture.height);
    }

    /**
     * Take a screenshot from a texture and save it to designated file
     */
    public void takeScreenshot(File output, int texture, int width, int height)
    {
        FloatBuffer pixelData = BufferUtils.createFloatBuffer(width * height * 4);

        GlStateManager._bindTexture(texture);

        /* Pinned pack state: a leftover GL_PACK_ROW_LENGTH would stride these rows past the end
         * of the buffer (see PixelPackState). */
        try (PixelPackState pack = PixelPackState.push())
        {
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_FLOAT, pixelData);
        }

        pixelData.rewind();

        this.saveScreenshot(pixelData, output, width, height);
    }

    /**
     * Capture the visible Minecraft framebuffer through the renderer-neutral screenshot API.
     * The callback supplies an owned NativeImage after GPU readback, so this path also works with
     * renderers that do not expose an OpenGL framebuffer or glReadPixels.
     */
    public void takeScreenshot(File output, int width, int height)
    {
        net.minecraft.client.gl.Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();

        if (framebuffer == null || framebuffer.getColorAttachment() == null)
        {
            System.err.println("[BBS screenshot] No Minecraft color framebuffer is available");

            return;
        }

        if (framebuffer.textureWidth != width || framebuffer.textureHeight != height)
        {
            System.err.println("[BBS screenshot] Requested " + width + "x" + height
                + " but current framebuffer is " + framebuffer.textureWidth + "x" + framebuffer.textureHeight
                + "; capturing current framebuffer dimensions");
        }

        net.minecraft.client.util.ScreenshotRecorder.takeScreenshot(framebuffer, (NativeImage image) ->
        {
            try
            {
                if (output != null)
                {
                    File parent = output.getAbsoluteFile().getParentFile();

                    if (parent != null)
                    {
                        parent.mkdirs();
                    }

                    image.writeTo(output);
                }
                else
                {
                    BufferedImage clipboardImage = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);

                    for (int y = 0; y < image.getHeight(); y++)
                    {
                        for (int x = 0; x < image.getWidth(); x++)
                        {
                            clipboardImage.setRGB(x, y, image.getColorArgb(x, y));
                        }
                    }

                    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new TransferableImage(clipboardImage), this);
                }

                UIUtils.playClick();
            }
            catch (IOException | RuntimeException e)
            {
                System.err.println("[BBS screenshot] Could not save captured framebuffer: " + e.getMessage());
                e.printStackTrace();
            }
            finally
            {
                image.close();
            }
        });
    }

    private void saveScreenshot(FloatBuffer pixelData, File output, int width, int height)
    {
        /* Pixel data must be converted first from floats to 32 bit hex */
        int[] pixels = new int[width * height];

        for (int y = 0; y < height; ++y)
        {
            for (int x = 0; x < width; ++x)
            {
                float r = pixelData.get() * 255;
                float g = pixelData.get() * 255;
                float b = pixelData.get() * 255;
                float a = pixelData.get() * 255;
                int i = ((height - 1) - y) * width + x;

                pixels[i] = ((int) a << 24) + ((int) r << 16) + ((int) g << 8) + (int) b;
            }
        }

        ScreenshotRunner runner = new ScreenshotRunner(width, height, pixels, output);

        new Thread(runner).start();
    }

    /**
     * Get screenshot file for a screenshot
     */
    public File getScreenshotFile()
    {
        return new File(this.screenshots, StringUtils.createTimestampFilename() + ".png");
    }

    /**
     * Screenshot runner
     * <p>
     * This dude right here is responsible for saving given RGB data to
     * a PNG file to given designated file.
     */
    public static class ScreenshotRunner implements Runnable, ClipboardOwner
    {
        public int width;
        public int height;

        public int[] data;
        public File destination;

        public ScreenshotRunner(int width, int height, int[] data, File destination)
        {
            this.width = width;
            this.height = height;
            this.data = data;
            this.destination = destination;
        }

        @Override
        public void lostOwnership(Clipboard clipboard, Transferable contents)
        {}

        @Override
        public void run()
        {
            try
            {
                if (this.destination == null)
                {
                    /* Windows only */
                    BufferedImage image = new BufferedImage(this.width, this.height, BufferedImage.TYPE_INT_ARGB);

                    image.setRGB(0, 0, this.width, this.height, this.data, 0, this.width);
                    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new TransferableImage(image), this);
                }
                else
                {
                    Pixels pixels = Pixels.fromIntArray(this.width, this.height, this.data);

                    PNGEncoder.writeToFile(pixels, this.destination);

                    pixels.delete();
                }

                UIUtils.playClick();
            }
            catch (IOException e)
            {
                e.printStackTrace();
            }
        }
    }

    public static class TransferableImage implements Transferable
    {
        private Image image;
        private DataFlavor flavor = DataFlavor.imageFlavor;

        public TransferableImage(Image image)
        {
            this.image = image;
        }

        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException
        {
            if (this.flavor.equals(flavor))
            {
                return this.image;
            }

            throw new UnsupportedFlavorException(flavor);
        }

        public DataFlavor[] getTransferDataFlavors()
        {
            return new DataFlavor[]{this.flavor};
        }

        public boolean isDataFlavorSupported(DataFlavor flavor)
        {
            return this.flavor.equals(flavor);
        }
    }
}