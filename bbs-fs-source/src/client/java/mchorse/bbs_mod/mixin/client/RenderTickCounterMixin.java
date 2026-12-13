package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.utils.VideoRecorder;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderTickCounter.Dynamic.class)
public class RenderTickCounterMixin
{
    @Shadow
    public float tickProgress;

    @Shadow
    public float dynamicDeltaTicks;

    @Shadow
    private long lastTimeMillis;

    private int heldFrames;

    private long lastFrameTime;

    @Inject(method = "beginRenderTick", at = @At("HEAD"), cancellable = true)
    public void onBeginRenderTick(long timeMillis, boolean tick, CallbackInfoReturnable<Integer> info)
    {
        if (BBSRendering.isHoldingExportFrame())
        {
            this.lastTimeMillis = timeMillis;
            this.dynamicDeltaTicks = 0F;
            this.heldFrames = 0;
            this.lastFrameTime = 0L;
            BBSRendering.canRender = false;
            BBSRendering.canRecord = false;
            info.setReturnValue(0);

            return;
        }

        VideoRecorder videoRecorder = BBSModClient.getVideoRecorder();

        BBSRendering.canRecord = false;

        if (videoRecorder.isRecording())
        {
            if (videoRecorder.getCounter() == 0 && this.heldFrames == 0)
            {
                this.tickProgress = 0F;
            }

            float share = BBSRendering.getHeldFrameShare(this.heldFrames);

            if (this.heldFrames == 0)
            {
                /* Throttle only the first render of each exported frame. */
                if (BBSSettings.videoLimitFrameRate.get())
                {
                    long frameInterval = (long) (1000F / BBSRendering.getVideoFrameRate());

                    if (timeMillis - this.lastFrameTime < frameInterval)
                    {
                        BBSRendering.canRender = false;
                        info.setReturnValue(0);

                        return;
                    }

                    this.lastFrameTime = timeMillis;
                }

                int ticks = this.advance(videoRecorder, timeMillis, share);

                BBSRendering.canRender = true;
                info.setReturnValue(ticks);
            }
            else
            {
                /* A shutter may advance time in small steps across the held renders. */
                BBSRendering.canRender = false;
                info.setReturnValue(share > 0F ? this.advance(videoRecorder, timeMillis, share) : 0);
            }

            this.heldFrames += 1;

            if (this.heldFrames >= Math.max(1, BBSSettings.videoHeldFrames.get()))
            {
                this.heldFrames = 0;
                BBSRendering.canRecord = true;
            }
        }
        else
        {
            this.heldFrames = 0;
            this.lastFrameTime = 0L;
        }
    }

    /** Advance the recorded timeline by one shutter-weighted part of a video frame. */
    private int advance(VideoRecorder recorder, long timeMillis, float share)
    {
        this.dynamicDeltaTicks = 20F / (float) BBSRendering.getVideoFrameRate() * share;
        this.lastTimeMillis = timeMillis;
        this.tickProgress += this.dynamicDeltaTicks;

        int ticks = (int) this.tickProgress;

        this.tickProgress -= ticks;
        recorder.serverTicks += ticks;

        return ticks;
    }
}
