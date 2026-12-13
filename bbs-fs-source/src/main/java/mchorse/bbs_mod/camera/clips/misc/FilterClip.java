package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.film.filters.ColorFilter;
import mchorse.bbs_mod.film.filters.ColorFilters;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.keyframes.AnimationEvaluator;

import java.util.List;

public class FilterClip extends CameraClip
{
    private static final String FILTERS_KEY = "color_filters";

    public static List<Filter> getFilters(ClipContext context)
    {
        return context.clipData.get(FILTERS_KEY, java.util.ArrayList::new);
    }

    public final ValueFloat strength = new ValueFloat("strength", 1F);
    public final ColorFilters filters = new ColorFilters("filters");

    private Filter filter = new Filter();

    public FilterClip()
    {
        this.add(this.strength);
        this.add(this.filters);
    }

    @Override
    public void shiftLeft(int tick)
    {
        this.shiftTracks(this.tick.get() - tick);
    }

    @Override
    protected void breakDownClip(Clip original, int offset)
    {
        super.breakDownClip(original, offset);

        this.shiftTracks(-offset);
    }

    private void shiftTracks(int offset)
    {
        List<BaseKeyframeFactoryValue<?>> properties = AnimationEvaluator.collectTracked(this.filters);

        if (this.strength.hasTrack())
        {
            properties.add(this.strength);
        }

        for (BaseKeyframeFactoryValue<?> property : properties)
        {
            property.getTrack().moveX(offset);
        }
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        float factor = this.strength.get() * this.envelope.factorEnabled(this.duration.get(), context.relativeTick + context.transition);

        this.filter.passes.clear();

        for (ColorFilter filter : this.filters.getList())
        {
            float strength = factor * filter.getStrength();

            if (filter.isActive() && Float.isFinite(strength) && strength != 0F)
            {
                this.filter.passes.add(new Filter.Pass(filter.getType().shaderId, filter.getParameters(), strength));
            }
        }

        getFilters(context).add(this.filter);
    }

    @Override
    protected Clip create()
    {
        return new FilterClip();
    }
}
