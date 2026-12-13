package mchorse.bbs_mod.graphics.texture;

/** Small backend-independent regression test for the semantic texture-format contract. */
public final class TextureFormatSemanticsTest
{
    public static void main(String[] args)
    {
        assertFormat(TextureFormat.RGBA_U8, TextureFormat.ChannelOrder.RGBA, TextureFormat.SampleType.UNORM8, false);
        assertFormat(TextureFormat.RGB_U8, TextureFormat.ChannelOrder.RGB, TextureFormat.SampleType.UNORM8, false);
        assertFormat(TextureFormat.RGBA_F16, TextureFormat.ChannelOrder.RGBA, TextureFormat.SampleType.FLOAT16, false);
        assertFormat(TextureFormat.DEPTH_F24, TextureFormat.ChannelOrder.DEPTH, TextureFormat.SampleType.DEPTH24, true);
        System.out.println("PASS: texture format semantics are backend-independent and preserve color/depth classification");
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
