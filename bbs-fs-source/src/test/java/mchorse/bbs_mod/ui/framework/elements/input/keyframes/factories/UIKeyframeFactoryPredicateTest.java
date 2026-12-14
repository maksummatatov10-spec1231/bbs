package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.api.client.events.RegisterKeyframeEditorsEvent;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

/** CPU-only contract check for predicate-based addon keyframe value editors. */
public final class UIKeyframeFactoryPredicateTest
{
    public static void main(String[] args)
    {
        UIKeyframeFactory.setup();

        UIKeyframeFactory.IUIKeyframeFactoryFactory<Double> specific = (keyframe, editor) -> null;
        UIKeyframeFactory.IUIKeyframeFactoryFactory<Double> fallback = (keyframe, editor) -> null;
        UIKeyframeFactory.IUIKeyframeFactoryFactory<String> modelOverride = (keyframe, editor) -> null;
        RegisterKeyframeEditorsEvent event = new RegisterKeyframeEditorsEvent();
        event.register(sheet -> sheet.id.equals("sample:mass"), specific);
        event.register(sheet -> sheet.id.equals("sample:model"), modelOverride);
        event.register(sheet -> sheet.id.startsWith("sample:"), fallback);

        check(UIKeyframeFactory.<Double>resolveSheetFactory(sheet("sample:mass")) == specific,
            "first matching sheet predicate takes precedence");
        check(UIKeyframeFactory.<Double>resolveSheetFactory(sheet("sample:force")) == fallback,
            "fallback sheet predicate handles other addon channels");
        check(UIKeyframeFactory.<String>resolveSheetFactory(sheet("sample:model", new ValueString("model", "default"))) == modelOverride,
            "sheet predicates take precedence over property-specific value editors");
        check(UIKeyframeFactory.resolveSheetFactory(sheet("bbs:unowned")) == null,
            "unmatched property-less track keeps the default factory editor");

        System.out.println("PASS: predicate-based keyframe value editor registration and precedence");
    }

    private static UIKeyframeSheet sheet(String id)
    {
        return sheet(id, null);
    }

    private static UIKeyframeSheet sheet(String id, mchorse.bbs_mod.settings.values.base.BaseValueBasic<?> property)
    {
        if (property == null)
        {
            return new UIKeyframeSheet(id, IKey.constant(id), 0xffffff,
                new KeyframeChannel<>(id, KeyframeFactories.DOUBLE), null);
        }

        return new UIKeyframeSheet(id, IKey.constant(id), 0xffffff,
            new KeyframeChannel<>(id, KeyframeFactories.STRING), property);
    }

    private static void check(boolean value, String message)
    {
        if (!value)
        {
            throw new AssertionError(message);
        }
    }
}
