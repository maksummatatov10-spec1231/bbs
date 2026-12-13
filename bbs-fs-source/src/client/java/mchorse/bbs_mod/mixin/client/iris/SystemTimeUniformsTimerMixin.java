package mchorse.bbs_mod.mixin.client.iris;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.utils.VideoRecorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps Iris's shader clock aligned with shutter-stepped world time during video capture. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.SystemTimeUniforms$Timer", remap = false)
public class SystemTimeUniformsTimerMixin
{
    @Shadow(remap = false)
    private float frameTimeCounter;

    @Shadow(remap = false)
    private float lastFrameTime;

    private int heldFrames;

    @Inject(method = "beginFrame", at = @At("HEAD"), cancellable = true, remap = false)
    private void bbs$beginFrame(CallbackInfo info)
    {
        if (BBSRendering.isHoldingExportFrame())
        {
            this.heldFrames = 0;
            info.cancel();

            return;
        }

        VideoRecorder recorder = BBSModClient.getVideoRecorder();

        if (recorder.isRecording())
        {
            float rate = BBSRendering.getVideoFrameRate();
            float share = BBSRendering.getHeldFrameShare(this.heldFrames);

            if (share > 0F)
            {
                this.lastFrameTime = 20F / rate * share;
                this.frameTimeCounter += share / rate;
            }

            this.heldFrames += 1;

            if (this.heldFrames >= Math.max(1, BBSSettings.videoHeldFrames.get()))
            {
                this.heldFrames = 0;
            }

            info.cancel();
        }
        else
        {
            this.heldFrames = 0;
        }
    }
}
