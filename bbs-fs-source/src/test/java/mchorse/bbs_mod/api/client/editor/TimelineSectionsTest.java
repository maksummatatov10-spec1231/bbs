package mchorse.bbs_mod.api.client.editor;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.ArrayList;
import java.util.List;

/** CPU-only contract checks for addon-owned replay timeline sections and decorators. */
public final class TimelineSectionsTest
{
    public static void main(String[] args)
    {
        UIKeyframeSheet.Section custom = new UIKeyframeSheet.Section(
            "sample-addon:timeline/mass", IKey.constant("Mass"), Icons.BLOCK, 0x55aa77);
        UIKeyframeSheet.Section fallback = new UIKeyframeSheet.Section(
            "sample-addon:timeline/all", IKey.constant("Addon tracks"), Icons.PLAYER, 0x7788aa);

        TimelineSections.register(custom, sheet -> sheet.id.equals("sample:mass"));
        TimelineSections.register(fallback, sheet -> sheet.id.startsWith("sample:"));
        TimelineSections.decorator((form, sheets) -> sheets.removeIf(sheet -> sheet.id.equals("sample:hidden")));

        UIKeyframeSheet mass = sheet("sample:mass");
        UIKeyframeSheet other = sheet("sample:other");
        UIKeyframeSheet hidden = sheet("sample:hidden");

        check(TimelineSections.sectionOf(mass) == custom, "specific registered section claims its sheet");
        check(TimelineSections.sectionOf(other) == fallback, "fallback registration claims unmatched addon sheet");

        List<UIKeyframeSheet> owned = new ArrayList<>(List.of(mass, hidden));
        TimelineSections.decorate(null, owned);
        check(owned.equals(List.of(mass)), "form decorator can remove an owned property sheet");

        expectIllegal(() -> TimelineSections.register(
            new UIKeyframeSheet.Section("sample-addon:timeline/mass", IKey.constant("Duplicate"), Icons.BLOCK, 0), sheet -> true));
        expectIllegal(() -> TimelineSections.register(
            new UIKeyframeSheet.Section("not-namespaced", IKey.constant("Invalid"), Icons.BLOCK, 0), sheet -> true));

        TimelineSections.finishRegistration();
        expectIllegal(() -> TimelineSections.register(fallback, sheet -> true));

        System.out.println("PASS: addon timeline section matching, decorators, unique ids and registration freeze");
    }

    private static UIKeyframeSheet sheet(String id)
    {
        return new UIKeyframeSheet(id, IKey.constant(id), 0xffffff,
            new KeyframeChannel<>(id, KeyframeFactories.DOUBLE), null);
    }

    private static void check(boolean value, String message)
    {
        if (!value)
        {
            throw new AssertionError(message);
        }
    }

    private static void expectIllegal(Runnable operation)
    {
        try
        {
            operation.run();
        }
        catch (IllegalArgumentException | IllegalStateException expected)
        {
            return;
        }

        throw new AssertionError("invalid timeline section registration was accepted");
    }
}
