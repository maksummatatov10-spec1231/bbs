package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.settings.values.ui.ValueStringKeys;

import java.util.Set;

public class KeyframeSection extends ValueGroup
{
    public static final int MAX_REPEATS = 256;

    public final ValueFloat start = new ValueFloat("start", 0F);
    public final ValueFloat duration = new ValueFloat("duration", 1F);
    public final ValueInt repeats = new ValueInt("repeats", 2, 1, MAX_REPEATS);
    public final ValueBoolean accumulate = new ValueBoolean("accumulate", true);
    public final ValueStringKeys channels = new ValueStringKeys("channels");

    public KeyframeSection(String id)
    {
        super(id);

        this.add(this.start);
        this.add(this.duration);
        this.add(this.repeats);
        this.add(this.accumulate);
        this.add(this.channels);
    }

    public float getStart()
    {
        return this.start.get();
    }

    public float getDuration()
    {
        return this.duration.get();
    }

    public int getRepeats()
    {
        return this.repeats.get();
    }

    public boolean isAccumulating()
    {
        return this.accumulate.get();
    }

    public float getSourceEnd()
    {
        return this.getStart() + this.getDuration();
    }

    public boolean isSourceTick(float tick)
    {
        return tick >= this.getStart() && tick <= this.getSourceEnd();
    }

    public float getOutputEnd()
    {
        return this.getOutputEnd(this.getRepeats());
    }

    public float getOutputEnd(int repeats)
    {
        return this.getStart() + this.getDuration() * repeats;
    }

    public Set<String> getChannels()
    {
        return this.channels.get();
    }

    public boolean hasChannel(String id)
    {
        return this.getChannels().contains(id);
    }

    public boolean containsTick(float tick)
    {
        return this.containsTick(tick, this.getRepeats());
    }

    public boolean containsTick(float tick, int repeats)
    {
        float start = this.getStart();
        float duration = this.getDuration();

        if (duration <= 0F || repeats < 1)
        {
            return false;
        }

        /* Half-open so tick start+duration is loop 1, not the last frame of loop 0. */
        return tick >= start && tick < this.getOutputEnd(repeats);
    }

    public boolean isGhostTick(float tick)
    {
        return this.isGhostTick(tick, this.getRepeats());
    }

    public boolean isGhostTick(float tick, int repeats)
    {
        float start = this.getStart();
        float duration = this.getDuration();

        return tick >= start + duration && tick < this.getOutputEnd(repeats);
    }

    public boolean overlaps(KeyframeSection other)
    {
        if (this == other)
        {
            return false;
        }

        boolean shared = false;

        for (String id : this.getChannels())
        {
            if (other.hasChannel(id))
            {
                shared = true;

                break;
            }
        }

        if (!shared)
        {
            return false;
        }

        float a1 = this.getStart();
        float a2 = this.getOutputEnd();
        float b1 = other.getStart();
        float b2 = other.getOutputEnd();

        return a1 < b2 && b1 < a2;
    }

    public int maxRepeats()
    {
        return this.getParent() instanceof KeyframeSections host ? this.maxRepeats(host) : 1;
    }

    public int maxRepeats(KeyframeSections host)
    {
        float start = this.getStart();
        float duration = this.getDuration();

        if (duration <= 0F || host == null)
        {
            return 1;
        }

        float limit = Float.POSITIVE_INFINITY;

        for (KeyframeSection other : host.getList())
        {
            if (other == this)
            {
                continue;
            }

            boolean shared = false;

            for (String id : this.getChannels())
            {
                if (other.hasChannel(id))
                {
                    shared = true;

                    break;
                }
            }

            if (!shared)
            {
                continue;
            }

            float otherStart = other.getStart();

            if (otherStart > start)
            {
                limit = Math.min(limit, otherStart);
            }
        }

        int max = MAX_REPEATS;

        if (limit != Float.POSITIVE_INFINITY)
        {
            max = Math.min(max, (int) Math.floor((limit - start) / duration));
        }

        return Math.max(1, max);
    }
}
