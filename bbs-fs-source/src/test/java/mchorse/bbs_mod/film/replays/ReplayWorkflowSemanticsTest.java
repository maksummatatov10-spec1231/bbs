package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.data.DataStorageUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.settings.values.core.StableIds;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.Collections;
import java.util.List;

/** CPU-side state/persistence checks for the replay-list workflows used by F2. */
public final class ReplayWorkflowSemanticsTest
{
    public static void main(String[] args)
    {
        KeyframeFactories.setup();
        stableIdsSurviveReorderAndSaveLoad();
        duplicateReceivesNewIdentity();
        playbackAndLoopStateRoundTrip();
        categoryPathsAreCanonicalized();
        System.out.println("PASS: replay editing state, stable identity, duplicate, loop and category persistence");
    }

    private static void stableIdsSurviveReorderAndSaveLoad()
    {
        Replays replays = new Replays("replays");
        Replay first = replays.addReplay();
        first.label.set("Guard A");
        first.enabled.set(false);
        first.category.set("Scenes/Guards");
        first.keyframes.x.add(new Keyframe<>("", KeyframeFactories.DOUBLE, 20F, 3D));
        Replay second = replays.addReplay();
        second.label.set("Guard B");
        second.actor.set(true);

        String firstId = first.getId();
        String secondId = second.getId();
        Collections.reverse(replays.getAllTyped());

        BaseType encoded = DataStorageUtils.readFromBytes(DataStorageUtils.writeToBytes(replays.toData()));
        Replays restored = new Replays("replays");
        restored.fromData(encoded);

        check(restored.getList().size() == 2, "replay count after save/load");
        check(restored.getList().get(0).getId().equals(secondId), "second identity follows reorder");
        check(restored.getList().get(1).getId().equals(firstId), "first identity follows reorder");
        Replay loadedFirst = restored.getById(firstId);
        check(loadedFirst != null && loadedFirst.label.get().equals("Guard A"), "renamed replay label persists");
        check(!loadedFirst.enabled.get(), "disabled state persists");
        check(loadedFirst.category.get().equals("Scenes/Guards"), "folder assignment persists");
        check(loadedFirst.keyframes.x.getLength() == 20F, "timeline keyframe persists");
        check(restored.getById(secondId).actor.get(), "actor state persists after reorder");
    }

    private static void duplicateReceivesNewIdentity()
    {
        Replays replays = new Replays("replays");
        Replay original = replays.addReplay();
        original.label.set("Copy me");
        original.looping.set(40);

        Replay duplicate = new Replay("");
        duplicate.fromData(original.toData());
        replays.add(duplicate);

        check(!original.getId().equals(duplicate.getId()), "duplicate must not inherit the source stable id");
        check(duplicate.label.get().equals(original.label.get()), "duplicate retains authored label");
        check(duplicate.looping.get() == original.looping.get(), "duplicate retains loop setting");
    }

    private static void playbackAndLoopStateRoundTrip()
    {
        Replays replays = new Replays("replays");
        Replay replay = replays.addReplay();
        replay.enabled.set(true);
        replay.looping.set(12);
        check(replay.getTick(27) == 3, "positive loop length wraps playback tick");
        check(replay.getTick(11) == 11, "looping does not alter ticks inside first cycle");

        replay.looping.set(0);
        check(replay.getTick(27) == 27, "zero loop length leaves playback unbounded");
        replay.enabled.set(false);

        Replays restored = new Replays("replays");
        restored.fromData(DataStorageUtils.readFromBytes(DataStorageUtils.writeToBytes(replays.toData())));
        Replay loaded = restored.getById(replay.getId());
        check(loaded != null && !loaded.enabled.get(), "disabled replay state survives save/load");
        check(loaded.looping.get() == 0 && loaded.getTick(27) == 27, "non-looping playback survives save/load");
    }

    private static void categoryPathsAreCanonicalized()
    {
        check(Replay.normalizeCategory(" /Scenes//Guards/ ").equals("Scenes/Guards"), "category path normalization");
        check(Replay.normalizeCategory("///").isEmpty(), "empty path segments collapse to root");
    }

    private static void check(boolean value, String message)
    {
        if (!value)
        {
            throw new AssertionError(message);
        }
    }
}
