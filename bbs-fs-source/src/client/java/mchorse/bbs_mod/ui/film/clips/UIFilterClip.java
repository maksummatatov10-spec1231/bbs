package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.misc.FilterClip;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.filters.ColorFilter;
import mchorse.bbs_mod.film.filters.ColorFilterType;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.context.UIContextMenu;
import mchorse.bbs_mod.ui.framework.elements.context.UISearchListContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.utils.Label;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.CollectionUtils;

import java.util.ArrayList;
import java.util.List;

public class UIFilterClip extends UIClip<FilterClip>
{
    public UITrackpad strength;

    private UIFilterList filters;
    private UIElement filterFields;
    private ColorFilterType selectedType;

    private static IKey filterName(ColorFilter filter)
    {
        return filter.getType() == null ? UIKeys.CAMERA_PANELS_FILTER_UNKNOWN.format(filter.type.get()) : filterName(filter.getType());
    }

    private static IKey filterName(ColorFilterType type)
    {
        return L10n.lang("bbs.ui.camera.panels.filter.filters." + type.id);
    }

    public UIFilterClip(FilterClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);

        this.setUndoId("filter_clip");
        this.refresh();
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.strength = this.bind(new UITrackpad(), this.clip.strength);
        this.strength.increment(0.01D);
        this.filters = new UIFilterList();
        this.filters.background().sorting().keyNavigation();
        this.filters.h(100);
        this.filters.tooltip(UIKeys.CAMERA_PANELS_FILTER_DESCRIPTION);
        this.filters.context((menu) ->
        {
            menu.action(Icons.ADD, UIKeys.CAMERA_PANELS_FILTER_ADD, this::pickFilter);

            ColorFilter filter = this.filters.getCurrentFirst();

            if (filter != null)
            {
                menu.action(Icons.DUPE, UIKeys.CAMERA_PANELS_FILTER_DUPLICATE, () ->
                {
                    ColorFilter copy = this.clip.filters.duplicate(filter);

                    this.changed();
                    this.selectFilter(copy);
                });
                menu.action(Icons.REMOVE, UIKeys.GENERAL_REMOVE, () ->
                {
                    this.clip.filters.remove(filter);
                    this.changed();
                });

                if (filter.getType() != null)
                {
                    menu.action(Icons.REFRESH, UIKeys.CAMERA_PANELS_FILTER_RESET, () ->
                    {
                        BaseValue.edit(filter, IValueListener.FLAG_UNMERGEABLE, (f) -> f.fromData(new ColorFilter(f.getId(), f.getType()).toData()));
                        this.changed();
                    });
                }
            }
        });
        this.filterFields = UI.column();
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.C_CLIP.get("bbs:filter"), UI.label(UIKeys.CAMERA_PANELS_FILTER_STRENGTH), this.strength, this.filters, this.filterFields));
    }

    @Override
    public void fillData()
    {
        super.fillData();

        List<ColorFilter> filters = this.clip.filters.getList();
        List<ColorFilter> displayed = this.filters.getList();
        ColorFilter selected = this.filters.getCurrentFirst();
        boolean changed = filters.size() != displayed.size() || (selected != null && selected.getType() != this.selectedType);

        for (int i = 0; !changed && i < filters.size(); i++)
        {
            changed = filters.get(i) != displayed.get(i);
        }

        if (changed)
        {
            this.refresh();
        }
    }

    private void refresh()
    {
        ColorFilter filter = this.filters.getCurrentFirst();
        int index = this.filters.getIndex();
        List<ColorFilter> filters = new ArrayList<>(this.clip.filters.getList());

        this.filters.setList(filters);

        if (CollectionUtils.getIndex(filters, filter) < 0)
        {
            filter = CollectionUtils.getSafe(filters, Math.min(Math.max(index, 0), filters.size() - 1));
        }

        this.selectFilter(filter);
    }

    private void pickFilter()
    {
        List<Label<ColorFilterType>> labels = new ArrayList<>();

        for (ColorFilterType type : ColorFilterType.values())
        {
            labels.add(new Label<>(filterName(type), type));
        }

        this.getContext().replaceContextMenu(new UISearchListContextMenu<>(UIKeys.CAMERA_PANELS_FILTER_ADD, labels, (label) ->
        {
            ColorFilter filter = this.clip.filters.addFilter(label.value);

            this.changed();
            this.selectFilter(filter);
        }));
    }

    private void selectFilter(ColorFilter filter)
    {
        this.filters.setCurrentDirect(filter);
        this.filterFields.removeAll();
        this.filterFields.setVisible(filter != null);
        this.selectedType = filter == null ? null : filter.getType();

        if (filter != null)
        {
            UIToggle enabled = this.bind(new UIToggle(UIKeys.CAMERA_PANELS_FILTER_ENABLED, null), filter.enabled);

            this.filterFields.add(enabled);
            this.addParameter(UIKeys.CAMERA_PANELS_FILTER_STRENGTH, filter.strength);

            if (this.selectedType != null)
            {
                for (ColorFilterType.Parameter parameter : this.selectedType.parameters)
                {
                    IKey label = L10n.lang("bbs.ui.camera.panels.filter.parameters." + parameter.id());

                    if (parameter.isColor())
                    {
                        this.filterFields.add(UI.label(label), this.bind(new UIColor(), (ValueColor) filter.settings.get(parameter.id())));
                    }
                    else
                    {
                        this.addParameter(label, (ValueFloat) filter.settings.get(parameter.id()));
                    }
                }
            }
        }

        this.panels.resize();
        this.filters.scrollCurrentIntoView();
    }

    private void addParameter(IKey label, ValueFloat value)
    {
        UITrackpad input = this.bind(new UITrackpad(), value);

        input.increment(value.getId().equals("hue") || value.getId().equals("rotation") || value.getId().equals("resolution") ? 1D : 0.01D);
        this.filterFields.add(UI.label(label), input);
    }

    private void changed()
    {
        UIFieldBinding.markTracksChanged(this.editor);
        this.refresh();
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        data.putInt("filter", this.filters.getIndex());
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        this.refresh();
        this.selectFilter(CollectionUtils.getSafe(this.filters.getList(), data.getInt("filter", -1)));
    }

    private class UIFilterList extends UIList<ColorFilter>
    {
        public UIFilterList()
        {
            super((filters) -> UIFilterClip.this.selectFilter(filters.isEmpty() ? null : filters.get(0)));
        }

        @Override
        protected String elementToString(UIContext context, int index, ColorFilter element)
        {
            return filterName(element).get();
        }

        @Override
        protected void handleSwap(int from, int to)
        {
            UIFilterClip.this.clip.filters.move(from, to);
            UIFilterClip.this.changed();
        }

        @Override
        protected void onSelectionMoved()
        {
            UIFilterClip.this.selectFilter(this.getCurrentFirst());
        }

        @Override
        public UIContextMenu createContextMenu(UIContext context)
        {
            UIFilterClip.this.selectFilter(CollectionUtils.getSafe(this.list, this.getIndexAtCursor(context)));

            return super.createContextMenu(context);
        }
    }
}
