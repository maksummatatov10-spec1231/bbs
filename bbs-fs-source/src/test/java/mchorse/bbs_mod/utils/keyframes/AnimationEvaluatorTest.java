package mchorse.bbs_mod.utils.keyframes;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

/** Regression checks for embedded keyframe tracks on value-tree leaves. */
public class AnimationEvaluatorTest
{
    public static void main(String[] args)
    {
        KeyframeFactories.setup();

        ValueFloat value = new ValueFloat("strength", 1F);
        KeyframeChannel<Float> track = value.createTrack();
        track.insert(0F, 0F);
        track.insert(10F, 10F);

        AnimationEvaluator.evaluate(value, 5F);
        near(value.get(), 5F, "interpolated runtime value");
        near(value.getOriginalValue(), 1F, "authored value stays unchanged");

        AnimationEvaluator.evaluate(value, -1F);
        near(value.get(), 0F, "before the first keyframe clamps to the first keyframe");

        BaseType serialized = value.toData();
        ValueFloat restored = new ValueFloat("strength", 0F);
        restored.fromData(serialized);
        AnimationEvaluator.evaluate(restored, 5F);
        near(restored.get(), 5F, "track survives value serialization");
        near(restored.getOriginalValue(), 1F, "authored value survives serialization");

        restored.removeTrack();
        AnimationEvaluator.evaluate(restored, 5F);
        near(restored.get(), 1F, "removing a track restores authored value");

        System.out.println("Animation evaluator: all checks passed");
    }

    private static void near(Number actual, float expected, String label)
    {
        float value = actual.floatValue();
        if (!Float.isFinite(value) || Math.abs(value - expected) > 0.0001F)
        {
            throw new AssertionError(label + ": " + value + " != " + expected);
        }
    }
}
