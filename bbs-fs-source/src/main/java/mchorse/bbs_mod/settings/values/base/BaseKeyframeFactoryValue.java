package mchorse.bbs_mod.settings.values.base;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

/** A value that may optionally carry an embedded keyframe track. */
public class BaseKeyframeFactoryValue<T> extends BaseValueBasic<T>
{
    private static final String TRACK_ID = "track";
    private static final String ANIMATED_KEY = "$anim";
    private static final String VALUE_KEY = "v";

    private final IKeyframeFactory<T> factory;
    private KeyframeChannel<T> track;

    public BaseKeyframeFactoryValue(String id, IKeyframeFactory<T> factory, T value)
    {
        super(id, value);

        this.factory = factory;

        /* The default taken in super() couldn't be copied — the factory that knows how wasn't
         * assigned yet — so take it again now that it is. */
        this.captureDefault();
    }

    public IKeyframeFactory<T> getFactory()
    {
        return this.factory;
    }

    /** Return the optional animation channel, or null when this value has never been animated. */
    public KeyframeChannel<T> getTrack()
    {
        return this.track;
    }

    public boolean hasTrack()
    {
        return this.track != null && !this.track.isEmpty();
    }

    public KeyframeChannel<T> createTrack()
    {
        if (this.track == null)
        {
            this.preNotify();
            this.createTrackWithoutNotify();
            this.postNotify();
        }

        return this.track;
    }

    private KeyframeChannel<T> createTrackWithoutNotify()
    {
        if (this.track == null)
        {
            this.track = new KeyframeChannel<>(TRACK_ID, this.factory);
            this.track.setParent(this);
        }

        return this.track;
    }

    public void removeTrack()
    {
        if (this.track != null)
        {
            this.preNotify();
            this.track = null;
            this.setRuntimeValue(null);
            this.postNotify();
        }
    }

    /** Evaluate this value at timeline-local ticks, leaving its authored value untouched. */
    public void evaluateAt(float ticks)
    {
        this.setRuntimeValue(this.hasTrack() ? this.track.interpolate(ticks, this.value) : null);
    }

    @Override
    public void reset()
    {
        super.reset();
        this.removeTrack();
        this.setRuntimeValue(null);
    }

    @Override
    protected T copyValue(T value)
    {
        return this.factory == null || value == null ? value : this.factory.copy(value);
    }

    @Override
    protected boolean compareValue(T a, T b)
    {
        return this.factory == null ? super.compareValue(a, b) : this.factory.compare(a, b);
    }

    @Override
    public boolean equals(Object obj)
    {
        if (obj instanceof BaseKeyframeFactoryValue<?> property && property.factory == this.factory)
        {
            return this.factory.compare(this.value, (T) property.value)
                && java.util.Objects.equals(this.track == null ? null : this.track.toData(), property.track == null ? null : property.track.toData());
        }

        return super.equals(obj);
    }

    @Override
    public BaseType toData()
    {
        if (!this.hasTrack())
        {
            return this.factory.toData(this.value);
        }

        MapType data = new MapType();
        data.put(VALUE_KEY, this.factory.toData(this.value));
        data.put(ANIMATED_KEY, this.track.toData());

        return data;
    }

    @Override
    public void fromData(BaseType data)
    {
        if (data != null && data.isMap() && data.asMap().has(VALUE_KEY) && data.asMap().has(ANIMATED_KEY))
        {
            MapType map = data.asMap();
            this.value = this.factory.fromData(map.get(VALUE_KEY));
            this.createTrackWithoutNotify().fromData(map.get(ANIMATED_KEY));
            this.setRuntimeValue(null);
        }
        else
        {
            this.value = this.factory.fromData(data);
            this.track = null;
            this.setRuntimeValue(null);
        }
    }
}
