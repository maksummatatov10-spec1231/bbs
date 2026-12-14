package mchorse.bbs_mod.film;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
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

import java.util.ArrayList;
import java.util.List;

/** Applies the active camera timeline's ordered color-filter passes to the completed world frame. */
public final class FilmColorRenderer
{
    private static final int MAX_BLOOM_LEVELS = 8;
    private static final int MIN_BLOOM_SIZE = 4;

    private static final OffscreenTarget FIRST = new OffscreenTarget("bbs:film_color_first");
    private static final OffscreenTarget SECOND = new OffscreenTarget("bbs:film_color_second");
    private static final List<OffscreenTarget> BLOOM_DOWN = new ArrayList<>();
    private static final List<OffscreenTarget> BLOOM_UP = new ArrayList<>();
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
            .withSampler("Sampler3")
            .build());
    }

    public static boolean render(CameraClipContext context)
    {
        if (context == null)
        {
            return false;
        }

        List<Filter> filters = FilterClip.getFilters(context);

        if (filters.stream().noneMatch((filter) -> !filter.passes.isEmpty()))
        {
            return false;
        }

        Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
        GpuTextureView worldColor = framebuffer.getColorAttachmentView();
        int width = framebuffer.textureWidth;
        int height = framebuffer.textureHeight;

        if (worldColor == null || width <= 0 || height <= 0)
        {
            return false;
        }

        GpuTextureView first = FIRST.ensure(width, height);
        GpuTextureView second = SECOND.ensure(width, height);

        /* The first pass samples the completed world directly into its target. Avoid assuming that
         * source and intermediate attachment formats can be copied byte-for-byte on every backend. */
        GpuTextureView source = worldColor;
        GpuTextureView destination = first;
        float fov = MinecraftClient.getInstance().options.getFov().getValue();
        float tanHalfFov = (float) Math.tan(Math.toRadians(fov * 0.5));

        for (Filter filter : filters)
        {
            for (Filter.Pass pass : filter.passes)
            {
                float[] parameters = pad(pass.parameters());
                boolean drawn = pass.type() == 9
                    ? renderBloom(source, destination, width, height, parameters, pass.strength(), tanHalfFov)
                    : drawPass(pass.type(), 0F, source, destination, width, height, parameters, pass.strength(), tanHalfFov);

                if (!drawn)
                {
                    return false;
                }

                GpuTextureView swap = source;
                source = destination;
                destination = swap;
            }
        }

        /* Resolve through the shader pipeline rather than a texture copy so a future HDR
         * intermediate can be converted explicitly into the world framebuffer's output format. */
        return drawPass(-1, 0F, source, worldColor, width, height, new float[8], 0F, tanHalfFov);
    }

    private static boolean renderBloom(GpuTextureView source, GpuTextureView destination, int width, int height, float[] parameters, float strength, float tanHalfFov)
    {
        List<Integer> widths = new ArrayList<>();
        List<Integer> heights = new ArrayList<>();
        int w = Math.max(width / 2, 1);
        int h = Math.max(height / 2, 1);

        for (int i = 0; i < MAX_BLOOM_LEVELS; i++)
        {
            while (BLOOM_DOWN.size() <= i)
            {
                BLOOM_DOWN.add(new OffscreenTarget("bbs:film_bloom_down_" + BLOOM_DOWN.size()));
                BLOOM_UP.add(new OffscreenTarget("bbs:film_bloom_up_" + BLOOM_UP.size()));
            }

            widths.add(w);
            heights.add(h);
            BLOOM_DOWN.get(i).ensure(w, h);
            BLOOM_UP.get(i).ensure(w, h);

            int nextWidth = Math.max(w / 2, 1);
            int nextHeight = Math.max(h / 2, 1);

            if (Math.min(nextWidth, nextHeight) < MIN_BLOOM_SIZE)
            {
                break;
            }

            w = nextWidth;
            h = nextHeight;
        }

        int last = widths.size() - 1;

        for (int i = 0; i <= last; i++)
        {
            GpuTextureView input = i == 0 ? source : BLOOM_DOWN.get(i - 1).getView();
            GpuTextureView target = BLOOM_DOWN.get(i).getView();
            int mode = i == 0 ? 0 : 1; /* Prefilter then downsample. */

            if (!drawBloomPass(mode, input, input, target, widths.get(i), heights.get(i), parameters, strength, tanHalfFov))
            {
                return false;
            }
        }

        for (int i = last - 1; i >= 0; i--)
        {
            GpuTextureView smaller = i == last - 1 ? BLOOM_DOWN.get(last).getView() : BLOOM_UP.get(i + 1).getView();

            if (!drawBloomPass(2, smaller, BLOOM_DOWN.get(i).getView(), BLOOM_UP.get(i).getView(), widths.get(i), heights.get(i), parameters, strength, tanHalfFov))
            {
                return false;
            }
        }

        GpuTextureView bloom = last == 0 ? BLOOM_DOWN.get(0).getView() : BLOOM_UP.get(0).getView();

        return drawBloomPass(3, source, bloom, destination, width, height, parameters, strength, tanHalfFov);
    }

    private static boolean drawBloomPass(int mode, GpuTextureView first, GpuTextureView second, GpuTextureView target, int width, int height, float[] parameters, float strength, float tanHalfFov)
    {
        return drawPass(9, mode, first, target, width, height, parameters, strength, tanHalfFov, second);
    }

    private static boolean drawPass(int type, float mode, GpuTextureView source, GpuTextureView destination, int width, int height, float[] parameters, float strength, float tanHalfFov)
    {
        return drawPass(type, mode, source, destination, width, height, parameters, strength, tanHalfFov, source);
    }

    private static boolean drawPass(int type, float mode, GpuTextureView source, GpuTextureView destination, int width, int height, float[] parameters, float strength, float tanHalfFov, GpuTextureView secondary)
    {
        var info = ScreenQuadPass.writeUbo((builder) -> builder
            .putInt(type)
            .putFloat(strength)
            .putFloat(tanHalfFov)
            .putFloat(mode)
            .putVec4(parameters[0], parameters[1], parameters[2], parameters[3])
            .putVec4(parameters[4], parameters[5], parameters[6], parameters[7]));

        return ScreenQuadPass.draw("bbs:film_color", new ScreenQuadPass.Quad(PIPELINE, destination, width, height)
            .rect(0, 0, width, height)
            /* ScreenQuadPass coordinates are y-down, while GPU texture v=0 is the bottom edge. */
            .uv(0F, 1F, 1F, 0F)
            .texture(source, ScreenQuadPass.linear())
            .texture3("Sampler3", secondary, ScreenQuadPass.linear())
            .ubo("FilterInfo", info)
            .clear());
    }

    private static float[] pad(float[] values)
    {
        if (values.length >= 8)
        {
            return values;
        }

        float[] padded = new float[8];
        System.arraycopy(values, 0, padded, 0, values.length);

        return padded;
    }

    public static void close()
    {
        FIRST.release();
        SECOND.release();

        for (OffscreenTarget target : BLOOM_DOWN)
        {
            target.release();
        }

        for (OffscreenTarget target : BLOOM_UP)
        {
            target.release();
        }

        BLOOM_DOWN.clear();
        BLOOM_UP.clear();
    }
}
