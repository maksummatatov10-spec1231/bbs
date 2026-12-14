package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.overwrite.MovementClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.clips.widgets.UIValueGroup;
import mchorse.bbs_mod.ui.film.utils.UICameraUtils;
import mchorse.bbs_mod.ui.film.utils.UIFieldBinding;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggleIcons;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import org.joml.Vector3d;

public class UIMovementClip extends UIClip<MovementClip>
{
    public UIValueGroup position;
    public UIValueGroup angle;

    public UITrackpad distance;
    public UITrackpad dolly;

    public UIToggleIcons active;

    public UIMovementClip(MovementClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.position = new UIValueGroup(UIKeys.CAMERA_PANELS_POSITION, this.editor,
            new ValueDouble[] {this.clip.x, this.clip.y, this.clip.z},
            new IKey[] {UIKeys.GENERAL_X, UIKeys.GENERAL_Y, UIKeys.GENERAL_Z});
        this.angle = new UIValueGroup(UIKeys.CAMERA_PANELS_ANGLE, this.editor,
            new ValueDouble[] {this.clip.yaw, this.clip.pitch, this.clip.roll, this.clip.fov},
            new IKey[] {UIKeys.CAMERA_PANELS_YAW, UIKeys.CAMERA_PANELS_PITCH, UIKeys.CAMERA_PANELS_ROLL, UIKeys.CAMERA_PANELS_FOV});

        this.distance = this.bind(new UITrackpad(), this.clip.distance);
        this.distance.tooltip(UIKeys.CAMERA_PANELS_DISTANCE);
        this.dolly = this.bind(new UITrackpad(), this.clip.dolly);
        this.dolly.tooltip(UIKeys.CAMERA_PANELS_DOLLY_TITLE);

        this.active = this.view(UICameraUtils.createActiveMask((icons) -> this.clip.active.set(icons.getValue())), this.clip.active);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.CAMERA_PANELS_MOVEMENT, this.distance, this.dolly));
        this.panels.add(this.position);
        this.panels.add(this.angle);
        this.panels.add(this.active);
    }

    @Override
    public void editClip(Position position)
    {
        double x = position.point.x;
        double y = position.point.y;
        double z = position.point.z;

        float distance = this.clip.distance.get();
        float dolly = this.clip.dolly.get();

        Vector3d shift = MovementClip.getShift(
            this.clip.duration.get(), this.editor.getCursor() - this.clip.tick.get(),
            distance, dolly,
            position.angle.yaw, position.angle.pitch
        );

        x -= shift.x;
        y -= shift.y;
        z -= shift.z;

        UIFieldBinding.set(this.editor, this.clip.x, x);
        UIFieldBinding.set(this.editor, this.clip.y, y);
        UIFieldBinding.set(this.editor, this.clip.z, z);
        UIFieldBinding.set(this.editor, this.clip.yaw, (double) position.angle.yaw);
        UIFieldBinding.set(this.editor, this.clip.pitch, (double) position.angle.pitch);
        UIFieldBinding.set(this.editor, this.clip.roll, (double) position.angle.roll);
        UIFieldBinding.set(this.editor, this.clip.fov, (double) position.angle.fov);

        super.editClip(position);
    }
}
