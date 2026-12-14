package mchorse.bbs_mod.graphics.texture;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.Locale;

/** Semantic format contract and raw OpenGL mapping checks; does not allocate a GPU texture. */
public final class TextureFormatSemanticsTest
{
    public static void main(String[] args)
    {
        assertFormat(TextureFormat.RGBA_U8, TextureFormat.ChannelOrder.RGBA, TextureFormat.SampleType.UNORM8, false);
        assertFormat(TextureFormat.RGB_U8, TextureFormat.ChannelOrder.RGB, TextureFormat.SampleType.UNORM8, false);
        assertFormat(TextureFormat.RGBA_F16, TextureFormat.ChannelOrder.RGBA, TextureFormat.SampleType.FLOAT16, false);
        assertFormat(TextureFormat.DEPTH_F24, TextureFormat.ChannelOrder.DEPTH, TextureFormat.SampleType.DEPTH24, true);
        checkLegacyGlMapping(TextureFormat.RGBA_U8, GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE,
            GL30.GL_COLOR_ATTACHMENT0);
        checkLegacyGlMapping(TextureFormat.RGB_U8, GL11.GL_RGB8, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE,
            GL30.GL_COLOR_ATTACHMENT0);
        checkLegacyGlMapping(TextureFormat.RGBA_F16, GL30.GL_RGBA16F, GL11.GL_RGBA, GL11.GL_FLOAT,
            GL30.GL_COLOR_ATTACHMENT0);
        checkLegacyGlMapping(TextureFormat.DEPTH_F24, GL30.GL_DEPTH_COMPONENT24, GL30.GL_DEPTH_COMPONENT,
            GL11.GL_FLOAT, GL30.GL_DEPTH_ATTACHMENT);
        checkLocaleIndependentNameParsing();
        System.out.println("PASS: texture semantics, legacy raw-OpenGL mappings, and locale-independent format names; no GPU allocation tested");
    }

    private static void checkLegacyGlMapping(TextureFormat format, int internal, int external, int dataType, int attachment)
    {
        GlTextureFormat mapping = GlTextureFormat.of(format);

        if (mapping.internal != internal || mapping.external != external || mapping.dataType != dataType
            || mapping.attachment != attachment)
        {
            throw new AssertionError("Unexpected raw OpenGL mapping for " + format);
        }
    }

    private static void checkLocaleIndependentNameParsing()
    {
        Locale original = Locale.getDefault();

        try
        {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));

            if (TextureFormat.getByName("rgb_u8") != TextureFormat.RGB_U8
                || TextureFormat.getByName("unknown") != TextureFormat.RGBA_U8)
            {
                throw new AssertionError("Texture format parsing depends on the default locale or changed fallback semantics");
            }
        }
        finally
        {
            Locale.setDefault(original);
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
