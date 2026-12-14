package mchorse.bbs_mod.api.client.events;

import mchorse.bbs_mod.api.client.editor.TimelineSections;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.utils.icons.Icon;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** Posted once during client startup so addons can group and decorate replay timeline tracks. */
public class RegisterTimelineSectionsEvent
{
    public UIKeyframeSheet.Section register(String id, IKey title, Icon icon, int color,
        Predicate<UIKeyframeSheet> owns)
    {
        UIKeyframeSheet.Section section = new UIKeyframeSheet.Section(id, title, icon, color);
        TimelineSections.register(section, owns);

        return section;
    }

    /** Decorators may reorder, rename, recolor, remove or nest the form's sheet list. */
    public void decorator(BiConsumer<Form, List<UIKeyframeSheet>> decorator)
    {
        TimelineSections.decorator(decorator);
    }
}
