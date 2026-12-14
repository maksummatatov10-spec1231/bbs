package mchorse.bbs_mod.graphics.texture;

import java.util.Locale;

/**
 * Renderer-neutral description of the pixel data and attachment role of a BBS texture.
 *
 * <p>This type deliberately contains no OpenGL enum values. Backend-specific format mapping
 * belongs in an adapter such as {@link GlTextureFormat}; this lets the texture contract be
 * consumed by Minecraft's GPU API or a Vulkan renderer without leaking GL constants into callers.
 */
public enum TextureFormat
{
    RGBA_U8(ChannelOrder.RGBA, SampleType.UNORM8),
    RGB_U8(ChannelOrder.RGB, SampleType.UNORM8),
    RGBA_F16(ChannelOrder.RGBA, SampleType.FLOAT16),
    DEPTH_F24(ChannelOrder.DEPTH, SampleType.DEPTH24);

    public final ChannelOrder channels;
    public final SampleType sampleType;

    public static TextureFormat getByName(String name)
    {
        try
        {
            return valueOf(name.toUpperCase(Locale.ROOT));
        }
        catch (Exception ignored)
        {
            return RGBA_U8;
        }
    }

    TextureFormat(ChannelOrder channels, SampleType sampleType)
    {
        this.channels = channels;
        this.sampleType = sampleType;
    }

    public boolean isDepth()
    {
        return this.channels == ChannelOrder.DEPTH;
    }

    public boolean isColor()
    {
        return !this.isDepth();
    }

    public enum ChannelOrder
    {
        RGB,
        RGBA,
        DEPTH
    }

    public enum SampleType
    {
        UNORM8,
        FLOAT16,
        DEPTH24
    }
}
