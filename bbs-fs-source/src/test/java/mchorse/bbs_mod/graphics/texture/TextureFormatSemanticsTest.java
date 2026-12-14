package mchorse.bbs_mod.graphics.texture;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** Semantic format contract and raw OpenGL mapping checks; does not allocate a GPU texture. */
public final class TextureFormatSemanticsTest
{
    public static void main(String[] args)
    {
        assertFormat(TextureFormat.RGBA_U8, TextureFormat.ChannelOrder.RGBA, TextureFormat.SampleType.UNORM8, false);
        assertFormat(TextureFormat.RGB_U8, TextureFormat.ChannelOrder.RGB, TextureFormat.SampleType.UNORM8, false);
        assertFormat(TextureFormat.RGBA_F16, TextureFormat.ChannelOrder.RGBA, TextureFormat.SampleType.FLOAT16, false);
        assertFormat(TextureFormat.DEPTH_F24, TextureFormat.ChannelOrder.DEPTH, TextureFormat.SampleType.DEPTH24, true);
        checkLegacyGlMapping(TextureFormat.RGBA_U8, GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE);
        checkLegacyGlMapping(TextureFormat.RGBA_F16, GL30.GL_RGBA16F, GL11.GL_RGBA, GL11.GL_FLOAT);
        System.out.println("PASS: texture semantics and legacy raw-OpenGL RGBA8/RGBA16F mappings; no GPU allocation tested");
    }

    private static void checkLegacyGlMapping(TextureFormat format, int internal, int external, int dataType)
    {
        GlTextureFormat mapping = GlTextureFormat.of(format);

        if (mapping.internal != internal || mapping.external != external || mapping.dataType != dataType
            || mapping.attachment != GL30.GL_COLOR_ATTACHMENT0)
        {
            throw new AssertionError("Unexpected raw OpenGL mapping for " + format);
        }
    }

    private static void assertFormat(TextureFormat format, TextureFormat.ChannelOrder channels,
                                     TextureFormat.SampleType sampleType, boolean depth)
    {
        if (format.channels != channels || format.sampleType != sampleType
            || format.isDepth() != depth || format.isColor() == depth)
        {
            throw new AssertionError("Unexpected semantic description for " + format);
        }
    }
}
