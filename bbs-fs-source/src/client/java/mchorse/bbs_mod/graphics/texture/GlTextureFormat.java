package mchorse.bbs_mod.graphics.texture;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** OpenGL-specific mapping for the renderer-neutral {@link TextureFormat} contract. */
final class GlTextureFormat
{
    final int internal;
    final int external;
    final int dataType;
    final int attachment;

    private GlTextureFormat(int internal, int external, int dataType, int attachment)
    {
        this.internal = internal;
        this.external = external;
        this.dataType = dataType;
        this.attachment = attachment;
    }

    static GlTextureFormat of(TextureFormat format)
    {
        return switch (format)
        {
            case RGBA_U8 -> new GlTextureFormat(GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, GL30.GL_COLOR_ATTACHMENT0);
            case RGB_U8 -> new GlTextureFormat(GL11.GL_RGB8, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, GL30.GL_COLOR_ATTACHMENT0);
            case RGBA_F16 -> new GlTextureFormat(GL30.GL_RGBA16F, GL11.GL_RGBA, GL11.GL_FLOAT, GL30.GL_COLOR_ATTACHMENT0);
            case DEPTH_F24 -> new GlTextureFormat(GL30.GL_DEPTH_COMPONENT24, GL30.GL_DEPTH_COMPONENT, GL30.GL_FLOAT, GL30.GL_DEPTH_ATTACHMENT);
        };
    }
}
