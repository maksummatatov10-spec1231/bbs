package mchorse.bbs_mod.api.client.editor;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** Addon-defined replay-timeline grouping and form-track decoration hooks. */
public final class TimelineSections
{
    private record Rule(UIKeyframeSheet.Section section, Predicate<UIKeyframeSheet> owns) {}

    private static final List<Rule> rules = new ArrayList<>();
    private static final List<BiConsumer<Form, List<UIKeyframeSheet>>> decorators = new ArrayList<>();
    private static boolean frozen;

    private TimelineSections() {}

    /**
     * Register a custom collapsible section. Rules are checked in registration order before a
     * sheet's built-in section, so an addon can claim its own property tracks without changing
     * their track/category identity.
     */
    public static void register(UIKeyframeSheet.Section section, Predicate<UIKeyframeSheet> owns)
    {
        if (frozen)
        {
            throw new IllegalStateException("Register sections during RegisterTimelineSectionsEvent");
        }

        Objects.requireNonNull(section);
        Objects.requireNonNull(owns);

        if (!section.id().matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
        {
            throw new IllegalArgumentException("Expected namespaced timeline section id: " + section.id());
        }

        if (rules.stream().anyMatch(rule -> rule.section().id().equals(section.id())))
        {
            throw new IllegalArgumentException("Duplicate timeline section: " + section.id());
        }

        rules.add(new Rule(section, owns));
    }

    /** Register a decorator for the selected form's property tracks. */
    public static void decorator(BiConsumer<Form, List<UIKeyframeSheet>> decorator)
    {
        if (frozen)
        {
            throw new IllegalStateException("Register decorators during RegisterTimelineSectionsEvent");
        }

        decorators.add(Objects.requireNonNull(decorator));
    }

    /** The first addon section that claims this row, if any. */
    public static UIKeyframeSheet.Section sectionOf(UIKeyframeSheet sheet)
    {
        for (Rule rule : rules)
        {
            if (rule.owns().test(sheet))
            {
                return rule.section();
            }
        }

        return null;
    }

    /** Apply addon decoration to the mutable list of one replay form's sheets. */
    public static void decorate(Form form, List<UIKeyframeSheet> sheets)
    {
        for (BiConsumer<Form, List<UIKeyframeSheet>> decorator : decorators)
        {
            decorator.accept(form, sheets);
        }
    }

    /** Called once after the startup registration event. */
    public static void finishRegistration()
    {
        frozen = true;
    }
}
