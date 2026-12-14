package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueList;

public class KeyframeSections extends ValueList<KeyframeSection>
{
    public KeyframeSections(String id)
    {
        super(id);
    }

    public void removeSection(KeyframeSection section)
    {
        this.list.remove(section);
        this.sync();
    }

    @Override
    public void copy(BaseValueGroup group)
    {
        this.list.clear();

        if (!(group instanceof KeyframeSections other))
        {
            return;
        }

        for (KeyframeSection section : other.getList())
        {
            KeyframeSection copy = this.create(section.getId());

            copy.copy(section);
            this.add(copy);
        }

        this.sync();
    }

    @Override
    protected KeyframeSection create(String id)
    {
        return new KeyframeSection(id);
    }
}
