package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.misc.FilterClip;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.filters.ColorFilter;
import mchorse.bbs_mod.film.filters.ColorFilterType;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.UIClipsPanel;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditor;
import mchorse.bbs_mod.ui.film.utils.keyframes.UIFilmKeyframes;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.AnimationEvaluator;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.utils.Label;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.context.MenuVerb;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.CollectionUtils;

import java.util.ArrayList;
import java.util.List;

public class UIFilterClip extends UIClip<FilterClip>
{
    public UITrackpad strength;
    public UIButton editTracks;
    public UIKeyframeEditor keyframes;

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

        this.strength = this.trackpad(this.clip.strength);
        this.strength.increment(0.01D);
        this.filters = new UIFilterList();
        this.filters.background().sorting();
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
        this.keyframes = new UIKeyframeEditor((consumer) -> new UIFilmKeyframes(this.editor, consumer));
        this.keyframes.view.rulerRenderer((context) ->
        {
            UIReplaysEditor.renderRuler(context, this.keyframes.view, (UIClipsPanel) this.editor, (Clips) this.clip.getParent(), this.clip.tick.get());
        });
        this.keyframes.view.duration(() -> this.clip.duration.get());
        this.keyframes.setUndoId("filter_parameter_tracks");
        this.keyframes.view.context((menu) ->
        {
            menu.icon(MenuVerb.ADD, () ->
            {
                List<BaseKeyframeFactoryValue<?>> candidates = AnimationEvaluator.collectTracked(this.clip);

                this.getContext().replaceContextMenu((picker) ->
                {
                    for (BaseKeyframeFactoryValue<?> value : candidates)
                    {
                        if (!value.hasTrack())
                        {
                            String id = this.trackId(value);
                            picker.action(Icons.ADD, IKey.constant(id), () ->
                            {
                                value.createTrack();
                                this.fillTrackSheets();
                            });
                        }
                    }
                });
            }).label(UIKeys.CAMERA_PANELS_CURVE_ADD);

            UIKeyframeSheet sheet = this.keyframes.view.getDopeSheet().getSheet(this.getContext().mouseY);
            menu.icon(MenuVerb.REMOVE, () ->
            {
                if (sheet != null && sheet.property instanceof BaseKeyframeFactoryValue<?> value)
                {
                    value.removeTrack();
                    this.fillTrackSheets();
                }
            }).label(UIKeys.CAMERA_PANELS_CURVE_REMOVE).enabled(sheet != null && sheet.property instanceof BaseKeyframeFactoryValue<?>);
        });

        this.editTracks = new UIButton(UIKeys.CAMERA_PANELS_EDIT_KEYFRAMES, (button) ->
        {
            this.editor.embedView(this.keyframes);
            this.keyframes.view.resetView();
            this.keyframes.view.getGraph().clearSelection();
        });
        this.editTracks.keys().register(Keys.FORMS_EDIT, () -> this.editTracks.clickItself());
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.C_CLIP.get("bbs:filter"), UI.label(UIKeys.CAMERA_PANELS_FILTER_STRENGTH), this.strength, this.filters, this.filterFields, this.editTracks));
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

        this.fillTrackSheets();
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

        this.getContext().replaceContextMenu((menu) ->
        {
            for (Label<ColorFilterType> label : labels)
            {
                menu.action(Icons.ADD, label.title, () ->
                {
                    ColorFilter filter = this.clip.filters.addFilter(label.value);

                    this.changed();
                    this.selectFilter(filter);
                });
            }
        });
    }

    private void selectFilter(ColorFilter filter)
    {
        this.filters.setCurrent(filter);
        this.filterFields.removeAll();
        this.filterFields.setVisible(filter != null);
        this.selectedType = filter == null ? null : filter.getType();

        if (filter != null)
        {
            UIToggle enabled = this.toggle(UIKeys.CAMERA_PANELS_FILTER_ENABLED, filter.enabled);

            this.filterFields.add(enabled);
            this.addParameter(UIKeys.CAMERA_PANELS_FILTER_STRENGTH, filter.strength);

            if (this.selectedType != null)
            {
                for (ColorFilterType.Parameter parameter : this.selectedType.parameters)
                {
                    IKey label = L10n.lang("bbs.ui.camera.panels.filter.parameters." + parameter.id());

                    if (parameter.isColor())
                    {
                        ValueColor value = (ValueColor) filter.settings.get(parameter.id());
                        UIColor color = new UIColor((v) -> this.editor.editMultiple(value, (target) -> target.set(Color.rgba(v))));
                        this.filterFields.add(UI.label(label), this.bind(color, () -> color.setColor(value.get().getARGBColor())));
                    }
                    else
                    {
                        this.addParameter(label, (ValueFloat) filter.settings.get(parameter.id()));
                    }
                }
            }
        }

        this.panels.resize();
        this.filters.setCurrentScroll(filter);
        this.fillTrackSheets();
    }

    private void fillTrackSheets()
    {
        if (this.keyframes == null)
        {
            return;
        }

        this.keyframes.view.removeAllSheets();

        for (BaseKeyframeFactoryValue<?> value : AnimationEvaluator.collectTracked(this.clip))
        {
            if (value.hasTrack())
            {
                String id = this.trackId(value);
                KeyframeChannel<?> channel = value.getTrack();
                int color = id.hashCode() & Colors.RGB;

                this.keyframes.view.addSheet(new UIKeyframeSheet(id, IKey.constant(id), color, channel, value));
            }
        }
    }

    private String trackId(BaseValue value)
    {
        List<String> path = new ArrayList<>();
        BaseValue child = value;

        while (child != null && child != this.clip)
        {
            path.add(child.getId());
            child = child.getParent();
        }

        java.util.Collections.reverse(path);

        return String.join("/", path);
    }

    private void addParameter(IKey label, ValueFloat value)
    {
        UITrackpad input = this.trackpad(value);

        input.increment(value.getId().equals("hue") || value.getId().equals("rotation") || value.getId().equals("resolution") ? 1D : 0.01D);
        this.filterFields.add(UI.label(label), input);
    }

    private void changed()
    {
        this.refresh();
    }

    @Override
    public void collectUndoData(MapType data)
    {
        super.collectUndoData(data);

        data.putInt("filter", this.filters.getIndex());

        if (this.keyframes.hasParent())
        {
            data.putString("embed", "filter_tracks");
        }
    }

    @Override
    public void applyUndoData(MapType data)
    {
        super.applyUndoData(data);

        this.refresh();
        this.selectFilter(CollectionUtils.getSafe(this.filters.getList(), data.getInt("filter", -1)));

        if (data.getString("embed").equals("filter_tracks"))
        {
            this.editor.embedView(this.keyframes);
            this.keyframes.view.resetView();
        }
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

    }
}
