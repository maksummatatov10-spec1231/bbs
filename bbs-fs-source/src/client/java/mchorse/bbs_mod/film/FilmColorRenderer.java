package mchorse.bbs_mod.film;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.misc.Filter;
import mchorse.bbs_mod.camera.clips.misc.FilterClip;
import mchorse.bbs_mod.client.render.OffscreenTarget;
import mchorse.bbs_mod.client.render.ScreenQuadPass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

import java.util.List;

/** Applies the active camera timeline's ordered color-filter passes to the completed world frame. */
public final class FilmColorRenderer
{
    private static final OffscreenTarget FIRST = new OffscreenTarget("bbs:film_color_first");
    private static final OffscreenTarget SECOND = new OffscreenTarget("bbs:film_color_second");
    private static final RenderPipeline PIPELINE = createPipeline();

    private FilmColorRenderer()
    {}

    private static RenderPipeline createPipeline()
    {
        Identifier vertex = Identifier.of(BBSMod.MOD_ID, "core/film_color");
        Identifier fragment = Identifier.of(BBSMod.MOD_ID, "core/film_color");

        return RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of(BBSMod.MOD_ID, "pipeline/film_color"))
            .withVertexShader(vertex)
            .withFragmentShader(fragment)
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
            .withoutBlend()
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withCull(false)
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withUniform("FilterInfo", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .build());
    }

    public static void render(CameraClipContext context)
    {
        if (context == null)
        {
            return;
        }

        List<Filter> filters = FilterClip.getFilters(context);

        if (filters.isEmpty())
        {
            return;
        }

        Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
        GpuTexture worldColor = framebuffer.getColorAttachment();
        int width = framebuffer.textureWidth;
        int height = framebuffer.textureHeight;

        if (worldColor == null || width <= 0 || height <= 0)
        {
            return;
        }

        GpuTextureView first = FIRST.ensure(width, height);
        GpuTextureView second = SECOND.ensure(width, height);

        /* Keep the completed world as the immutable input while the ordered effects ping-pong. */
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
            worldColor, first.texture(), 0, 0, 0, 0, 0, width, height);

        GpuTextureView source = first;
        GpuTextureView destination = second;
        float fov = MinecraftClient.getInstance().options.getFov().getValue();
        float tanHalfFov = (float) Math.tan(Math.toRadians(fov * 0.5));

        for (Filter filter : filters)
        {
            for (Filter.Pass pass : filter.passes)
            {
                float[] values = pass.parameters();
                if (values.length < 8)
                {
                    float[] padded = new float[8];
                    System.arraycopy(values, 0, padded, 0, values.length);
                    values = padded;
                }

                final float[] parameters = values;
                var info = ScreenQuadPass.writeUbo((builder) -> builder
                    .putInt(pass.type())
                    .putFloat(pass.strength())
                    .putFloat(tanHalfFov)
                    .putFloat(0F)
                    .putVec4(parameters[0], parameters[1], parameters[2], parameters[3])
                    .putVec4(parameters[4], parameters[5], parameters[6], parameters[7]));

                boolean drawn = ScreenQuadPass.draw("bbs:film_color", new ScreenQuadPass.Quad(PIPELINE, destination, width, height)
                    .rect(0, 0, width, height)
                    .uv(0F, 0F, 1F, 1F)
                    .texture(source, ScreenQuadPass.linear())
                    .ubo("FilterInfo", info)
                    .clear());

                if (!drawn)
                {
                    return;
                }

                GpuTextureView swap = source;
                source = destination;
                destination = swap;
            }
        }

        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
            source.texture(), worldColor, 0, 0, 0, 0, 0, width, height);
    }

    public static void close()
    {
        FIRST.release();
        SECOND.release();
    }
}
