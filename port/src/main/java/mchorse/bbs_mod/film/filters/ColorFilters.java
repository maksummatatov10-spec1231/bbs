package mchorse.bbs_mod.film.filters;

import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueList;
import mchorse.bbs_mod.utils.CollectionUtils;

public class ColorFilters extends ValueList<ColorFilter>
{
    public ColorFilters(String id)
    {
        super(id);
    }

    public ColorFilter addFilter(ColorFilterType type)
    {
        ColorFilter filter = new ColorFilter(String.valueOf(this.list.size()), type);

        this.preNotify(IValueListener.FLAG_UNMERGEABLE);
        this.add(filter);
        this.postNotify(IValueListener.FLAG_UNMERGEABLE);

        return filter;
    }

    public ColorFilter duplicate(ColorFilter filter)
    {
        int index = CollectionUtils.getIndex(this.list, filter);

        if (index < 0)
        {
            return null;
        }

        ColorFilter copy = this.create("");

        copy.fromData(filter.toData());
        this.preNotify(IValueListener.FLAG_UNMERGEABLE);
        this.add(index + 1, copy);
        this.sync();
        this.postNotify(IValueListener.FLAG_UNMERGEABLE);

        return copy;
    }

    public void remove(ColorFilter filter)
    {
        int index = CollectionUtils.getIndex(this.list, filter);

        if (index < 0)
        {
            return;
        }

        this.preNotify(IValueListener.FLAG_UNMERGEABLE);
        this.list.remove(index);
        this.sync();
        this.postNotify(IValueListener.FLAG_UNMERGEABLE);
    }

    public void move(int from, int to)
    {
        if (!CollectionUtils.inRange(this.list, from) || !CollectionUtils.inRange(this.list, to) || from == to)
        {
            return;
        }

        this.preNotify(IValueListener.FLAG_UNMERGEABLE);
        this.list.add(to, this.list.remove(from));
        this.sync();
        this.postNotify(IValueListener.FLAG_UNMERGEABLE);
    }

    @Override
    public void copy(BaseValueGroup group)
    {
        this.fromData(group.toData());
    }

    @Override
    protected ColorFilter create(String id)
    {
        return new ColorFilter(id, null);
    }
}
