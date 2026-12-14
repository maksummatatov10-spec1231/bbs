package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;

/** A camera modifier that points the camera along the path's instantaneous direction of travel. */
public class ForwardClip extends CameraClip
{
    private final Position previous = new Position();

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        /* Evaluate the underlying camera stack one tick earlier to estimate the motion tangent. */
        if (!context.applyUnderneath(context.ticks - 1, context.transition, this.previous))
        {
            this.previous.copy(position);
        }

        double dx = position.point.x - this.previous.point.x;
        double dy = position.point.y - this.previous.point.y;
        double dz = position.point.z - this.previous.point.z;
        Angle angle = Angle.angle(dx, dy, dz);

        position.angle.set(angle.yaw, angle.pitch);
    }

    @Override
    public Clip create()
    {
        return new ForwardClip();
    }
}
