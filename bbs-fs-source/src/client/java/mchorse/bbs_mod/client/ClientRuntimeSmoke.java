package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.ScreenPixelProbe;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.framework.UIScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

/** Optional CI-only probe that opens BBS in the real client and saves a framebuffer screenshot. */
public final class ClientRuntimeSmoke implements ClientModInitializer
{
    private static final String ENABLED = "BBS_CLIENT_SMOKE";
    private static final String SCREENSHOT = "BBS_CLIENT_SMOKE_SCREENSHOT";
    private static final int MAX_TICKS = 7200;

    private static int ticks;
    private static File screenshot;
    private static boolean started;
    private static boolean captured;
    private static boolean pixelProbeRequested;
    private static boolean pixelProbeVerified;
    private static boolean registered;
    private static int captureTick;
    private static int dashboardOpenedAtTick;

    public ClientRuntimeSmoke()
    {}

    @Override
    public void onInitializeClient()
    {
        install();
    }

    public static void install()
    {
        boolean enabled = Boolean.parseBoolean(System.getProperty("bbs.ci.clientSmoke", System.getenv(ENABLED)));

        if (!enabled)
        {
            if (Boolean.parseBoolean(System.getenv("CI")))
            {
                System.out.println("[BBS client smoke] Disabled; system property=" + System.getProperty("bbs.ci.clientSmoke")
                    + ", env=" + System.getenv(ENABLED));
            }

            return;
        }

        if (registered)
        {
            return;
        }

        registered = true;
        String path = System.getProperty("bbs.ci.clientScreenshot", System.getenv(SCREENSHOT));

        if (path == null || path.isBlank())
        {
            throw new IllegalStateException(SCREENSHOT + " must point to the screenshot output file");
        }

        screenshot = new File(path).getAbsoluteFile();
        System.out.println("[BBS client smoke] Enabled; screenshot: " + screenshot);

        ClientTickEvents.END_CLIENT_TICK.register((client) -> tick(client));
    }

    private static void tick(MinecraftClient client)
    {
        ticks++;

        /* A clean CI profile opens Minecraft's one-time accessibility onboarding screen just after
         * startup, which can replace the screen we open on the first tick. Dismiss that vanilla
         * notice and then reopen BBS on the next tick, just as a user would do after onboarding. */
        if (client.currentScreen != null
            && client.currentScreen.getClass().getSimpleName().equals("AccessibilityOnboardingScreen"))
        {
            System.out.println("[BBS client smoke] Dismissing first-run accessibility onboarding");
            client.setScreen(null);
            started = false;
            dashboardOpenedAtTick = 0;

            return;
        }

        if (ticks == 1 || ticks % 200 == 0)
        {
            System.out.println("[BBS client smoke] Client tick " + ticks + "; screen=" + client.currentScreen);
        }

        if (ticks > MAX_TICKS)
        {
            fail("Timed out waiting for a rendered BBS dashboard and screenshot");
        }

        if (!started)
        {
            started = true;
            dashboardOpenedAtTick = ticks;
            BBSSettings.onboardingWelcomeSeen.set(true);
            BBSSettings.onboardingToursDone.set(Set.of(
                "dashboard", "film", "morphing", "model_blocks", "particles", "model_editor", "textures", "audio"
            ));
            System.out.println("[BBS client smoke] Suppressed first-run BBS tours for a clean dashboard capture");
            UIScreen.open(BBSModClient.getDashboard());
            System.out.println("[BBS client smoke] Opened BBS dashboard at tick " + ticks);

            return;
        }

        if (!captured && ticks >= Math.max(80, dashboardOpenedAtTick + 200))
        {
            if (!(UIScreen.getCurrentMenu() instanceof UIDashboard))
            {
                fail("BBS dashboard did not remain the active screen (current=" + client.currentScreen + ")");
            }

            screenshot.getParentFile().mkdirs();
            BBSModClient.getScreenshotRecorder().takeScreenshot(
                screenshot,
                client.getWindow().getFramebufferWidth(),
                client.getWindow().getFramebufferHeight()
            );
            captured = true;
            captureTick = ticks;
            System.out.println("[BBS client smoke] Captured framebuffer; waiting for PNG encoder");

            return;
        }

        if (captured && !pixelProbeRequested)
        {
            /* Exercise the renderer-neutral eyedropper path against a stable corner pixel. */
            ScreenPixelProbe.request(2, 2);
            pixelProbeRequested = true;
        }

        if (captured && !pixelProbeVerified && ScreenPixelProbe.hasSample()
            && screenshot.isFile() && screenshot.length() >= 4096)
        {
            try
            {
                BufferedImage image = ImageIO.read(screenshot);

                if (image != null)
                {
                    int expected = image.getRGB(2, image.getHeight() - 3) | 0xFF000000;
                    int actual = ScreenPixelProbe.getSample();

                    if (expected != actual)
                    {
                        fail(String.format("Renderer-neutral eyedropper mismatch at (2,2): expected 0x%08X, got 0x%08X", expected, actual));
                    }

                    pixelProbeVerified = true;
                    System.out.println("[BBS client smoke] PASS: GPU eyedropper readback matched screenshot pixel (2,2)");
                }
            }
            catch (IOException e)
            {
                fail("Could not verify eyedropper readback: " + e.getMessage());
            }
        }

        if (captured && screenshot.isFile() && screenshot.length() >= 4096)
        {
            if (!pixelProbeVerified)
            {
                if (ticks - captureTick < 100)
                {
                    return;
                }

                fail("Renderer-neutral eyedropper readback did not complete");
            }

            try
            {
                BufferedImage image = ImageIO.read(screenshot);

                if (image == null)
                {
                    if (ticks - captureTick < 100)
                    {
                        return;
                    }

                    fail("Screenshot did not become a decodable PNG: " + screenshot);
                }

                if (image.getWidth() < 640 || image.getHeight() < 360)
                {
                    fail("Screenshot dimensions are too small: " + image.getWidth() + "x" + image.getHeight());
                }

                Set<Integer> colors = new HashSet<>();

                for (int y = 0; y < image.getHeight(); y += 8)
                {
                    for (int x = 0; x < image.getWidth(); x += 8)
                    {
                        colors.add(image.getRGB(x, y));
                    }
                }

                if (colors.size() < 64)
                {
                    fail("Screenshot appears blank or is still a loading screen; sampled colors=" + colors.size());
                }

                System.out.println("[BBS client smoke] PASS: dashboard remained open for "
                    + (ticks - dashboardOpenedAtTick) + " client ticks; " + image.getWidth() + "x" + image.getHeight()
                    + " PNG with " + colors.size() + " sampled colors at " + screenshot);
                System.exit(0);
            }
            catch (IOException e)
            {
                if (ticks - captureTick >= 100)
                {
                    fail("Could not decode screenshot: " + e.getMessage());
                }
            }
        }
    }

    private static void fail(String message)
    {
        System.err.println("[BBS client smoke] FAIL: " + message);
        System.exit(1);
    }
}
