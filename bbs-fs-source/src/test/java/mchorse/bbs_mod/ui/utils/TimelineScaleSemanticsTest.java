package mchorse.bbs_mod.ui.utils;

/** CPU-side regression checks for the shared clip/keyframe timeline zoom axis. */
public final class TimelineScaleSemanticsTest
{
    public static void main(String[] args)
    {
        horizontalZoomKeepsCursorTickAnchored();
        verticalInverseZoomKeepsCursorValueAnchored();
        System.out.println("PASS: horizontal/vertical timeline zoom preserves the value under the cursor");
    }

    private static void horizontalZoomKeepsCursorTickAnchored()
    {
        Area area = new Area();
        area.set(13, 7, 200, 120);
        Scale scale = new Scale(area, ScrollDirection.HORIZONTAL);
        scale.set(40D, 2D);
        assertAnchorPreserved(scale, 163, 0.75F, "horizontal clip/keyframe axis");
    }

    private static void verticalInverseZoomKeepsCursorValueAnchored()
    {
        Area area = new Area();
        area.set(13, 7, 200, 120);
        Scale scale = new Scale(area, ScrollDirection.VERTICAL).inverse();
        scale.anchor(0.5F);
        scale.set(40D, 2D);
        assertAnchorPreserved(scale, 97, 0.75F, "inverse vertical axis");
    }

    private static void assertAnchorPreserved(Scale scale, int cursor, float anchor, String label)
    {
        double before = scale.from(cursor);
        scale.zoomAnchor(anchor, 0.5D);
        double after = scale.from(cursor);

        if (Math.abs(scale.getZoom() - 2.5D) > 1.0e-6D)
        {
            throw new AssertionError(label + " did not apply the requested zoom: " + scale.getZoom());
        }

        if (Math.abs(before - after) > 1.0e-6D)
        {
            throw new AssertionError(label + " moved the cursor value during zoom: before=" + before + ", after=" + after);
        }
    }
}
