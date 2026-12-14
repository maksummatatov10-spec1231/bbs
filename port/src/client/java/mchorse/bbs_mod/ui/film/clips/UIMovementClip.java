package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.overwrite.MovementClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.clips.widgets.UIBitToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import org.joml.Vector3d;

/** Target-side editor for the 26.3 movement camera clip, using the BBS FS field widgets. */
public class UIMovementClip extends UIClip<MovementClip>
{
    private UITrackpad[] poseFields;
    private UITrackpad distance;
    private UITrackpad dolly;
    private UIBitToggle active;

    public UIMovementClip(MovementClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.poseFields = new UITrackpad[] {
            this.trackpad(this.clip.x), this.trackpad(this.clip.y), this.trackpad(this.clip.z),
            this.trackpad(this.clip.yaw), this.trackpad(this.clip.pitch),
            this.trackpad(this.clip.roll), this.trackpad(this.clip.fov)
        };

        IKey[] labels = {
            UIKeys.GENERAL_X, UIKeys.GENERAL_Y, UIKeys.GENERAL_Z,
            UIKeys.CAMERA_PANELS_YAW, UIKeys.CAMERA_PANELS_PITCH,
            UIKeys.CAMERA_PANELS_ROLL, UIKeys.CAMERA_PANELS_FOV
        };

        for (int i = 0; i < this.poseFields.length; i++)
        {
            this.poseFields[i].tooltip(labels[i]);
            this.poseFields[i].values(0.1F);
        }

        this.distance = this.trackpad(this.clip.distance);
        this.distance.tooltip(UIKeys.CAMERA_PANELS_DISTANCE);
        this.distance.values(0.1F);

        this.dolly = this.trackpad(this.clip.dolly);
        this.dolly.tooltip(UIKeys.CAMERA_PANELS_DOLLY_TITLE);
        this.dolly.values(0.1F);

        this.active = this.bindOnDemand(new UIBitToggle((value) -> this.editor.editMultiple(this.clip.active, (v) -> v.set(value))).all(),
            () -> this.active.setValue(this.clip.active.get()));
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_MOVEMENT, this.distance, this.dolly));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_POSITION,
            this.poseFields[0], this.poseFields[1], this.poseFields[2]));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_ANGLE,
            this.poseFields[3], this.poseFields[4], this.poseFields[5], this.poseFields[6]));
        this.panels.add(this.active);
    }

    @Override
    public void editClip(Position position)
    {
        double x = position.point.x;
        double y = position.point.y;
        double z = position.point.z;
        Vector3d shift = MovementClip.getShift(this.clip.duration.get(),
            this.editor.getCursor() - this.clip.tick.get(), this.clip.distance.get(), this.clip.dolly.get(),
            position.angle.yaw, position.angle.pitch);

        this.editor.editMultiple(this.clip.x, value -> value.set(x - shift.x));
        this.editor.editMultiple(this.clip.y, value -> value.set(y - shift.y));
        this.editor.editMultiple(this.clip.z, value -> value.set(z - shift.z));
        this.editor.editMultiple(this.clip.yaw, value -> value.set((double) position.angle.yaw));
        this.editor.editMultiple(this.clip.pitch, value -> value.set((double) position.angle.pitch));
        this.editor.editMultiple(this.clip.roll, value -> value.set((double) position.angle.roll));
        this.editor.editMultiple(this.clip.fov, value -> value.set((double) position.angle.fov));

        super.editClip(position);
    }
}
