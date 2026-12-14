package mchorse.bbs_mod.film.filters;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.misc.Filter;
import mchorse.bbs_mod.camera.clips.misc.FilterClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.keyframes.AnimationEvaluator;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.colors.Color;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Semantic and serialization checks for the migrated film color-filter models. */
public class ColorFilterSemanticsTest
{
    public static void main(String[] args)
    {
        checkParameterLayoutAndNeutralDefaults();
        checkShaderTypeTableMatchesModels();
        checkNonFiniteInputsAreSafe();
        checkFilterListRoundTrip();
        checkAnimatedFilterParametersRoundTrip();
        checkFilterClipProducesAnimatedPass();
        checkUnknownFilterSettingsSurviveRoundTrip();

        System.out.println("Color filter semantics: all checks passed");
    }

    private static void checkParameterLayoutAndNeutralDefaults()
    {
        for (ColorFilterType type : ColorFilterType.values())
        {
            ColorFilter filter = new ColorFilter("filter", type);
            int slots = type.parameters.stream().mapToInt((parameter) -> parameter.isColor() ? 3 : 1).sum();

            if (slots > ColorFilterType.SLOTS)
            {
                throw new AssertionError(type.id + " needs " + slots + " shader slots, only " + ColorFilterType.SLOTS + " are available");
            }

            if (filter.getType() != type)
            {
                throw new AssertionError(type.id + " did not round-trip through its model type");
            }

            float[] parameters = filter.getParameters();

            if (parameters.length != ColorFilterType.SLOTS)
            {
                throw new AssertionError(type.id + " returned the wrong shader parameter count");
            }

            assertNeutralParameters(type, parameters);

            for (float parameter : parameters)
            {
                if (!Float.isFinite(parameter))
                {
                    throw new AssertionError(type.id + " produced a non-finite default shader parameter");
                }
            }

            boolean colorBased = type == ColorFilterType.COLORIZE || type == ColorFilterType.VIGNETTE;

            if (filter.isActive() != colorBased)
            {
                throw new AssertionError(type.id + " neutral active state was " + filter.isActive() + ", expected " + colorBased);
            }
        }
    }

    private static void assertNeutralParameters(ColorFilterType type, float[] actual)
    {
        float[] expected = new float[ColorFilterType.SLOTS];
        int slot = 0;

        for (ColorFilterType.Parameter parameter : type.parameters)
        {
            if (parameter.isColor())
            {
                Color color = Color.rgb(parameter.color());
                expected[slot++] = color.r;
                expected[slot++] = color.g;
                expected[slot++] = color.b;
            }
            else
            {
                expected[slot++] = parameter.neutral();
            }
        }

        for (int i = 0; i < expected.length; i++)
        {
            if (Math.abs(actual[i] - expected[i]) > 0.0001F)
            {
                throw new AssertionError(type.id + " shader slot " + i + " was " + actual[i] + ", expected neutral/default " + expected[i]);
            }
        }
    }

    private static void checkShaderTypeTableMatchesModels()
    {
        String shader;

        try (var stream = ColorFilterSemanticsTest.class.getClassLoader().getResourceAsStream("assets/bbs/shaders/core/film_color.fsh"))
        {
            if (stream == null)
            {
                throw new AssertionError("film color shader resource is missing from the test runtime classpath");
            }

            shader = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (IOException e)
        {
            throw new AssertionError("could not read film color shader", e);
        }

        Set<Integer> shaderTypes = new HashSet<>();
        Matcher matcher = Pattern.compile("FilterType\\s*==\\s*(\\d+)").matcher(shader);

        while (matcher.find())
        {
            shaderTypes.add(Integer.parseInt(matcher.group(1)));
        }

        Set<Integer> modelTypes = new HashSet<>();

        for (ColorFilterType type : ColorFilterType.values())
        {
            if (!modelTypes.add(type.shaderId))
            {
                throw new AssertionError(type.id + " duplicates shader id " + type.shaderId);
            }

            if (!shaderTypes.contains(type.shaderId))
            {
                throw new AssertionError(type.id + " shader id " + type.shaderId + " has no implementation branch");
            }
        }

        if (!shaderTypes.equals(modelTypes))
        {
            throw new AssertionError("shader branches " + shaderTypes + " do not exactly match model ids " + modelTypes);
        }

        if (!shader.contains("vec4 Parameters0") || !shader.contains("vec4 Parameters1"))
        {
            throw new AssertionError("shader parameter block no longer matches the two vec4 slots (8 floats)");
        }
    }

    private static void checkNonFiniteInputsAreSafe()
    {
        float[] invalidValues = {Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY};

        for (ColorFilterType type : ColorFilterType.values())
        {
            int slot = 0;

            for (ColorFilterType.Parameter parameter : type.parameters)
            {
                for (float invalid : invalidValues)
                {
                    ColorFilter filter = new ColorFilter("filter", type);

                    if (parameter.isColor())
                    {
                        ((ValueColor) filter.settings.get(parameter.id())).set(new Color(invalid, invalid, invalid));
                        Color fallback = Color.rgb(parameter.color());
                        float[] values = filter.getParameters();

                        if (values[slot] != fallback.r || values[slot + 1] != fallback.g || values[slot + 2] != fallback.b)
                        {
                            throw new AssertionError(type.id + "." + parameter.id() + " did not replace non-finite RGB channels with the default color");
                        }
                    }
                    else
                    {
                        ((ValueFloat) filter.settings.get(parameter.id())).set(invalid);

                        if (filter.getParameters()[slot] != parameter.neutral())
                        {
                            throw new AssertionError(type.id + "." + parameter.id() + " did not resolve to its neutral value");
                        }

                        if (!type.parameters.stream().anyMatch(ColorFilterType.Parameter::isColor) && filter.isActive())
                        {
                            throw new AssertionError(type.id + " remained active with only non-finite numeric inputs");
                        }
                    }

                    for (float value : filter.getParameters())
                    {
                        if (!Float.isFinite(value))
                        {
                            throw new AssertionError(type.id + " emitted a non-finite shader parameter after invalid input");
                        }
                    }
                }

                slot += parameter.isColor() ? 3 : 1;
            }
        }

        ColorFilter filter = new ColorFilter("filter", ColorFilterType.EXPOSURE);
        filter.strength.set(Float.POSITIVE_INFINITY);

        if (filter.isActive() || filter.getStrength() != 0F)
        {
            throw new AssertionError("non-finite strength should disable the filter safely");
        }
    }

    private static void checkFilterListRoundTrip()
    {
        ColorFilters filters = new ColorFilters("filters");
        ColorFilter exposure = filters.addFilter(ColorFilterType.EXPOSURE);
        exposure.strength.set(0.4F);
        ((ValueFloat) exposure.settings.get("exposure")).set(1.25F);
        ColorFilter vignette = filters.addFilter(ColorFilterType.VIGNETTE);
        vignette.enabled.set(false);
        vignette.strength.set(0.6F);

        BaseType data = filters.toData();
        ColorFilters restored = new ColorFilters("filters");
        restored.fromData(data);

        if (restored.getList().size() != 2)
        {
            throw new AssertionError("filter list did not preserve its item count");
        }

        ColorFilter restoredExposure = restored.getList().get(0);
        ColorFilter restoredVignette = restored.getList().get(1);

        if (restoredExposure.getType() != ColorFilterType.EXPOSURE
            || restoredExposure.strength.get() != 0.4F
            || ((ValueFloat) restoredExposure.settings.get("exposure")).get() != 1.25F)
        {
            throw new AssertionError("exposure type, strength, or parameter did not survive round-trip");
        }

        if (restoredVignette.getType() != ColorFilterType.VIGNETTE
            || restoredVignette.enabled.get()
            || restoredVignette.strength.get() != 0.6F)
        {
            throw new AssertionError("vignette type, enabled state, or strength did not survive round-trip");
        }
    }

    private static void checkAnimatedFilterParametersRoundTrip()
    {
        KeyframeFactories.setup();
        ColorFilters filters = new ColorFilters("filters");
        ColorFilter exposure = filters.addFilter(ColorFilterType.EXPOSURE);
        ValueFloat value = (ValueFloat) exposure.settings.get("exposure");
        value.set(0.25F);
        KeyframeChannel<Float> track = value.createTrack();
        track.insert(0F, 0F);
        track.insert(10F, 2F);

        AnimationEvaluator.evaluate(filters, 5F);
        near(value.get(), 1F, "nested filter parameter interpolation");
        near(value.getOriginalValue(), 0.25F, "nested filter authored parameter remains unchanged");

        ColorFilters restored = new ColorFilters("filters");
        restored.fromData(filters.toData());
        ValueFloat restoredValue = (ValueFloat) restored.getList().get(0).settings.get("exposure");
        AnimationEvaluator.evaluate(restored, 5F);
        near(restoredValue.get(), 1F, "nested filter animation survives serialization");
        near(restoredValue.getOriginalValue(), 0.25F, "nested filter authored parameter survives serialization");
        AnimationEvaluator.evaluate(restored, 10F);
        near(restoredValue.get(), 2F, "nested filter animation evaluates after restoration");
    }

    private static void checkFilterClipProducesAnimatedPass()
    {
        KeyframeFactories.setup();
        TestFilterClip clip = new TestFilterClip();
        clip.duration.set(10);
        KeyframeChannel<Float> clipStrength = clip.strength.createTrack();
        clipStrength.insert(0F, 0.5F);
        clipStrength.insert(10F, 1.5F);
        ColorFilter exposure = clip.filters.addFilter(ColorFilterType.EXPOSURE);
        exposure.strength.set(0.75F);
        ValueFloat parameter = (ValueFloat) exposure.settings.get("exposure");
        KeyframeChannel<Float> parameterTrack = parameter.createTrack();
        parameterTrack.insert(0F, 0F);
        parameterTrack.insert(10F, 2F);

        ColorFilter vignette = clip.filters.addFilter(ColorFilterType.VIGNETTE);
        KeyframeChannel<Boolean> enabledTrack = vignette.enabled.createTrack();
        enabledTrack.insert(0F, false);
        enabledTrack.insert(10F, true);
        KeyframeChannel<Float> vignetteStrength = vignette.strength.createTrack();
        vignetteStrength.insert(0F, 0.2F);
        vignetteStrength.insert(10F, 0.8F);
        ValueFloat vignetteSize = (ValueFloat) vignette.settings.get("size");
        KeyframeChannel<Float> vignetteSizeTrack = vignetteSize.createTrack();
        vignetteSizeTrack.insert(0F, 0.25F);
        vignetteSizeTrack.insert(10F, 0.75F);

        CameraClipContext context = (CameraClipContext) new CameraClipContext().setup(5, 5, 0F);
        clip.applyAt(context);
        var filterList = FilterClip.getFilters(context);

        if (filterList.size() != 1 || filterList.get(0).passes.size() != 1)
        {
            throw new AssertionError("filter clip did not emit one active filter pass");
        }

        Filter.Pass pass = filterList.get(0).passes.get(0);

        if (pass.type() != ColorFilterType.EXPOSURE.shaderId)
        {
            throw new AssertionError("filter clip emitted the wrong shader type");
        }

        near(pass.parameters()[0], 1F, "filter clip interpolated exposure parameter");
        near(pass.strength(), 0.75F, "filter clip combined animated clip strength with filter strength");

        if (vignette.enabled.get() || filterList.get(0).passes.size() != 1)
        {
            throw new AssertionError("animated disabled filter unexpectedly entered the active pass list");
        }

        CameraClipContext endContext = new CameraClipContext();
        endContext.setup(10, 10, 0F);
        clip.applyAt(endContext);
        var endFilters = FilterClip.getFilters(endContext);

        if (endFilters.size() != 1 || endFilters.get(0).passes.size() != 2 || !vignette.enabled.get())
        {
            throw new AssertionError("animated enabled filter did not enter the pass list at its endpoint");
        }

        Filter.Pass endVignette = endFilters.get(0).passes.get(1);
        near(endVignette.parameters()[0], 0.75F, "filter parameter animation at end tick");
        near(endVignette.strength(), 1.2F, "animated filter strength combined with clip strength");

        TestFilterClip restored = new TestFilterClip();
        restored.fromData(clip.toData());
        CameraClipContext restoredContext = new CameraClipContext();
        restoredContext.setup(5, 5, 0F);
        restored.applyAt(restoredContext);
        Filter.Pass restoredPass = FilterClip.getFilters(restoredContext).get(0).passes.get(0);
        near(restoredPass.parameters()[0], 1F, "serialized filter clip retained animated parameter track");
        near(restoredPass.strength(), 0.75F, "serialized filter clip retained its animated strength track");

        CameraClipContext restoredEndContext = new CameraClipContext();
        restoredEndContext.setup(10, 10, 0F);
        restored.applyAt(restoredEndContext);
        var restoredEndPasses = FilterClip.getFilters(restoredEndContext).get(0).passes;

        if (restoredEndPasses.size() != 2)
        {
            throw new AssertionError("serialized enabled-state track did not restore the second filter pass");
        }

        near(restoredEndPasses.get(1).parameters()[0], 0.75F, "serialized filter parameter track at end tick");
        near(restoredEndPasses.get(1).strength(), 1.2F, "serialized animated filter strength at end tick");
    }

    private static void near(float actual, float expected, String label)
    {
        if (!Float.isFinite(actual) || Math.abs(actual - expected) > 0.0001F)
        {
            throw new AssertionError(label + ": " + actual + " != " + expected);
        }
    }

    private static final class TestFilterClip extends FilterClip
    {
        public void applyAt(CameraClipContext context)
        {
            this.applyClip(context, new Position());
        }
    }

    private static void checkUnknownFilterSettingsSurviveRoundTrip()
    {
        MapType data = new MapType();
        data.put("type", new StringType("future_filter"));
        data.putBool("enabled", true);
        data.putFloat("strength", 0.75F);
        MapType settings = new MapType();
        settings.putFloat("future_parameter", 2.5F);
        data.put("settings", settings);

        ColorFilter unknown = new ColorFilter("unknown", null);
        unknown.fromData(data);
        MapType serialized = unknown.toData().asMap();

        if (unknown.getType() != null || !serialized.getString("type").equals("future_filter"))
        {
            throw new AssertionError("unknown filter type was not retained");
        }

        BaseType settingsType = serialized.get("settings");

        if (!BaseType.isMap(settingsType) || settingsType.asMap().getFloat("future_parameter") != 2.5F)
        {
            throw new AssertionError("unknown filter settings were not retained");
        }
    }
}
