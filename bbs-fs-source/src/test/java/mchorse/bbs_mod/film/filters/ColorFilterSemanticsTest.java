package mchorse.bbs_mod.film.filters;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.keyframes.AnimationEvaluator;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

/** Semantic and serialization checks for the migrated film color-filter models. */
public class ColorFilterSemanticsTest
{
    public static void main(String[] args)
    {
        checkParameterLayoutAndNeutralDefaults();
        checkNonFiniteInputsAreSafe();
        checkFilterListRoundTrip();
        checkAnimatedFilterParametersRoundTrip();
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

    private static void checkNonFiniteInputsAreSafe()
    {
        ColorFilter filter = new ColorFilter("filter", ColorFilterType.EXPOSURE);
        ((ValueFloat) filter.settings.get("exposure")).set(Float.NaN);

        if (filter.isActive() || filter.getParameters()[0] != 0F)
        {
            throw new AssertionError("non-finite exposure should resolve to its neutral value and stay inactive");
        }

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

    private static void near(float actual, float expected, String label)
    {
        if (!Float.isFinite(actual) || Math.abs(actual - expected) > 0.0001F)
        {
            throw new AssertionError(label + ": " + actual + " != " + expected);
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
