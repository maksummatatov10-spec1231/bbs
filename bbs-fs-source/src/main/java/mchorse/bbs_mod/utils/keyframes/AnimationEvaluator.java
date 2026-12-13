package mchorse.bbs_mod.utils.keyframes;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;

import java.util.ArrayList;
import java.util.List;

/** Evaluates embedded tracks on value trees without replacing their authored values. */
public final class AnimationEvaluator
{
    private AnimationEvaluator()
    {}

    /** Collect all keyframe-capable leaves under {@code root}, in stable value-tree order. */
    public static List<BaseKeyframeFactoryValue<?>> collectTracked(BaseValue root)
    {
        List<BaseKeyframeFactoryValue<?>> values = new ArrayList<>();
        collect(root, values);

        return values;
    }

    private static void collect(BaseValue value, List<BaseKeyframeFactoryValue<?>> values)
    {
        if (value instanceof BaseKeyframeFactoryValue<?> tracked)
        {
            values.add(tracked);
        }
        else if (value instanceof BaseValueGroup group)
        {
            for (BaseValue child : group.getAll())
            {
                collect(child, values);
            }
        }
    }

    /** Apply each value's track at the same local timeline time; untracked values revert to authored values. */
    public static void evaluate(BaseValue root, float ticks)
    {
        for (BaseKeyframeFactoryValue<?> value : collectTracked(root))
        {
            value.evaluateAt(ticks);
        }
    }
}
