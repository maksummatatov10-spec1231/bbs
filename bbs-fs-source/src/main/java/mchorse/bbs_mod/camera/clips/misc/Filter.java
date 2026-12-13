package mchorse.bbs_mod.camera.clips.misc;

import java.util.ArrayList;
import java.util.List;

public class Filter implements Overlay
{
    public final List<Pass> passes = new ArrayList<>();

    public record Pass(int type, float[] parameters, float strength)
    {}
}
