package mchorse.bbs_mod.camera.clips.overwrite;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.modifiers.ComponentClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** A camera placement clip with optional camera-relative distance and dolly motion. */
public class MovementClip extends ComponentClip
{
    public final ValueDouble x = new ValueDouble("x", 0D);
    public final ValueDouble y = new ValueDouble("y", 0D);
    public final ValueDouble z = new ValueDouble("z", 0D);
    public final ValueDouble yaw = new ValueDouble("yaw", 0D);
    public final ValueDouble pitch = new ValueDouble("pitch", 0D);
    public final ValueDouble roll = new ValueDouble("roll", 0D);
    public final ValueDouble fov = new ValueDouble("fov", 70D);
    public final ValueFloat distance = new ValueFloat("distance", 0F);
    public final ValueFloat dolly = new ValueFloat("dolly", 0F);

    public static Vector3d getShift(int duration, float relativeTick, float distance, float dolly, float yaw, float pitch)
    {
        if (dolly != 0F)
        {
            dolly = (duration == 0 ? 0F : relativeTick / duration) * dolly;
        }

        return getShift(distance, dolly, yaw, pitch);
    }

    public static Vector3d getShift(float distance, float dolly, float yaw, float pitch)
    {
        Vector3d vector = new Vector3d();

        if (distance != 0F)
        {
            Vector3f offset = Matrices.rotation(MathUtils.toRad(pitch), MathUtils.toRad(-180F - yaw));
            vector.x += offset.x * distance;
            vector.y += offset.y * distance;
            vector.z += offset.z * distance;
        }

        if (dolly != 0F)
        {
            Vector3f look = Matrices.rotation(MathUtils.toRad(pitch), MathUtils.toRad(180F - yaw));
            vector.x += look.x * dolly;
            vector.y += look.y * dolly;
            vector.z += look.z * dolly;
        }

        return vector;
    }

    public MovementClip()
    {
        super();
        /* Match 26.3's default: all seven pose components are absolute. */
        this.active.set(0b1111111);

        this.add(this.x);
        this.add(this.y);
        this.add(this.z);
        this.add(this.yaw);
        this.add(this.pitch);
        this.add(this.roll);
        this.add(this.fov);
        this.add(this.distance);
        this.add(this.dolly);
    }

    @Override
    public void fromCamera(Camera camera)
    {
        this.set(new Position(camera));
    }

    public void set(Position position)
    {
        this.x.set(position.point.x);
        this.y.set(position.point.y);
        this.z.set(position.point.z);
        this.yaw.set((double) position.angle.yaw);
        this.pitch.set((double) position.angle.pitch);
        this.roll.set((double) position.angle.roll);
        this.fov.set((double) position.angle.fov);
    }

    @Override
    public void shift(double dx, double dy, double dz)
    {
        super.shift(dx, dy, dz);
        this.shiftValue(this.x, dx);
        this.shiftValue(this.y, dy);
        this.shiftValue(this.z, dz);
    }

    private void shiftValue(ValueDouble value, double delta)
    {
        value.set(value.get() + delta);

        if (value.isAnimated())
        {
            for (Keyframe<Double> keyframe : value.getTrack().getKeyframes())
            {
                keyframe.setValue(keyframe.getValue() + delta);
            }
        }
    }

    @Override
    public void applyClip(ClipContext context, Position position)
    {
        position.point.x = this.applyProperty(context.clipsApplied, 0, position.point.x, this.x.get());
        position.point.y = this.applyProperty(context.clipsApplied, 1, position.point.y, this.y.get());
        position.point.z = this.applyProperty(context.clipsApplied, 2, position.point.z, this.z.get());
        position.angle.yaw = (float) this.applyProperty(context.clipsApplied, 3, position.angle.yaw, this.yaw.get());
        position.angle.pitch = (float) this.applyProperty(context.clipsApplied, 4, position.angle.pitch, this.pitch.get());
        position.angle.roll = (float) this.applyProperty(context.clipsApplied, 5, position.angle.roll, this.roll.get());
        position.angle.fov = (float) this.applyProperty(context.clipsApplied, 6, position.angle.fov, this.fov.get());

        Vector3d shift = getShift(this.duration.get(), context.relativeTick + context.transition,
            this.distance.get(), this.dolly.get(), position.angle.yaw, position.angle.pitch);
        position.point.x += shift.x;
        position.point.y += shift.y;
        position.point.z += shift.z;
    }

    private double applyProperty(int count, int i, double absolute, double relative)
    {
        if (this.isActive(i))
        {
            return relative;
        }

        return count == 0 ? absolute : absolute + relative;
    }

    @Override
    protected Clip create()
    {
        return new MovementClip();
    }
}
