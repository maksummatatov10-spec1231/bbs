package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.ColorCode;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.FilmColorRenderer;
import mchorse.bbs_mod.film.FilmManager;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.overwrite.IdleClip;
import mchorse.bbs_mod.camera.clips.misc.Filter;
import mchorse.bbs_mod.camera.clips.misc.FilterClip;
import mchorse.bbs_mod.film.filters.ColorFilter;
import mchorse.bbs_mod.film.filters.ColorFilterType;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.utils.colors.Color;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.graphics.FormFramebuffer;
import mchorse.bbs_mod.graphics.FramebufferPool;
import mchorse.bbs_mod.graphics.ScreenPixelProbe;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.particles.vanilla.VanillaParticlePreview;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIVanillaParticleList;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.UIClips;
import mchorse.bbs_mod.ui.film.replays.ReplayListEntry;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.ui.utility.audio.UIAudioEditorPanel;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIClickable;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;

import java.util.OptionalInt;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Optional CI-only probe that opens BBS in the real client and saves a framebuffer screenshot. */
public final class ClientRuntimeSmoke implements ClientModInitializer
{
    private static final String ENABLED = "BBS_CLIENT_SMOKE";
    private static final String SCREENSHOT = "BBS_CLIENT_SMOKE_SCREENSHOT";
    private static final String SCENARIO = "BBS_CLIENT_SMOKE_SCENARIO";
    private static final String ACTOR_TOGGLE_SCENARIO = "actor-toggle";
    private static final String COLOR_FILTER_SCENARIO = "color-filter";
    private static final String WAVEFORM_SCENARIO = "waveform";
    private static final String MODEL_PREVIEW_SCENARIO = "model-preview";
    private static final String FORM_FRAMEBUFFER_SCENARIO = "form-framebuffer";
    private static final String PARTICLE_PREVIEW_SCENARIO = "particle-preview";
    private static final List<String> PARTICLE_PREVIEW_SAMPLES = List.of(
        "minecraft:happy_villager", "minecraft:flame", "minecraft:smoke", "minecraft:block", "minecraft:lava"
    );
    private static final int MAX_TICKS = 7200;

    private static int ticks;
    private static File screenshot;
    private static boolean started;
    private static boolean captured;
    private static boolean pixelProbeRequested;
    private static boolean pixelProbeVerified;
    private static boolean registered;
    private static boolean actorToggleScenarioSetup;
    private static boolean actorToggleInteractionVerified;
    private static int actorToggleUiLifecycleStage;
    private static int actorToggleUiStageTick;
    private static Film actorToggleReopenedFilm;
    private static boolean actorToggleKeyframeScreenshotRequested;
    private static boolean actorToggleKeyframeScreenshotCaptured;
    private static int actorToggleKeyframeScreenshotTick;
    private static List<Replay> actorToggleReplays;
    private static boolean waveformScenarioSetup;
    private static UIAudioEditorPanel waveformPanel;
    private static boolean modelPreviewScenarioSetup;
    private static boolean modelEditorModeSelected;
    private static boolean modelPreviewPassRequested;
    private static UIModelEditorPanel modelPreviewPanel;
    private static boolean formFramebufferScenarioSetup;
    private static FormFramebuffer formFramebuffer;
    private static boolean particlePreviewScenarioSetup;
    private static UIVanillaParticleList particlePreviewList;
    private static UIOverlayPanel particlePreviewOverlay;
    private static FramebufferPool formFramebufferPool;
    private static AbstractTexture formFramebufferRegisteredTexture;
    private static AbstractTexture formFramebufferResizedTexture;
    private static Identifier formFramebufferRegisteredIdentifier;
    private static Identifier formFramebufferResizedIdentifier;
    private static UIElement formFramebufferPreviewElement;
    private static File colorFilterBaseline;
    private static CameraClipContext colorFilterContext;
    private static FilterClip colorFilterClip;
    private static UIFilmPanel colorFilterPanel;
    private static boolean colorFilterScenarioSetup;
    private static boolean colorFilterBaselineRequested;
    private static boolean colorFilterEnabled;
    private static int colorFilterRenderCount;
    private static int colorFilterBaselineTick;
    private static int colorFilterEnabledTick;
    private static int colorFilterProbeIndex;
    private static boolean colorFilterFinalCaptureReady;
    private static boolean colorFilterChainConfigured;
    private static boolean colorFilterChainRendered;
    private static final Set<Integer> colorFilterRenderedTypes = new HashSet<>();
    private static UIFilmPanel actorTogglePanel;
    private static int actorToggleSetupTick;
    private static String scenario = "dashboard";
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
        scenario = System.getProperty("bbs.ci.clientScenario", System.getenv(SCENARIO));

        if (scenario == null || scenario.isBlank())
        {
            scenario = "dashboard";
        }

        if (!scenario.equals("dashboard") && !scenario.equals(ACTOR_TOGGLE_SCENARIO)
            && !scenario.equals(COLOR_FILTER_SCENARIO) && !scenario.equals(WAVEFORM_SCENARIO)
            && !scenario.equals(MODEL_PREVIEW_SCENARIO) && !scenario.equals(FORM_FRAMEBUFFER_SCENARIO)
            && !scenario.equals(PARTICLE_PREVIEW_SCENARIO))
        {
            throw new IllegalArgumentException("Unsupported " + SCENARIO + ": " + scenario);
        }

        if (scenario.equals(COLOR_FILTER_SCENARIO))
        {
            colorFilterBaseline = new File(screenshot.getParentFile(), "color-filter-before.png");
        }

        System.out.println("[BBS client smoke] Enabled; scenario=" + scenario + "; screenshot: " + screenshot);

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

            if (scenario.equals(WAVEFORM_SCENARIO))
            {
                waveformScenarioSetup = false;
                waveformPanel = null;
            }

            if (scenario.equals(MODEL_PREVIEW_SCENARIO))
            {
                modelPreviewScenarioSetup = false;
                modelEditorModeSelected = false;
                modelPreviewPassRequested = false;
                modelPreviewPanel = null;
            }

            if (scenario.equals(COLOR_FILTER_SCENARIO))
            {
                /* First-run onboarding can replace the dashboard after the smoke fixture was set up. */
                colorFilterScenarioSetup = false;
                colorFilterBaselineRequested = false;
                colorFilterEnabled = false;
                colorFilterRenderCount = 0;
                colorFilterRenderedTypes.clear();
                colorFilterFinalCaptureReady = false;
                colorFilterChainConfigured = false;
                colorFilterChainRendered = false;
                colorFilterContext = null;
                colorFilterClip = null;
                colorFilterPanel = null;
            }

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

        if (scenario.equals(ACTOR_TOGGLE_SCENARIO) && !actorToggleScenarioSetup
            && ticks >= dashboardOpenedAtTick + 40)
        {
            setupActorToggleScenario();
            actorToggleScenarioSetup = true;
            actorToggleSetupTick = ticks;

            return;
        }

        if (scenario.equals(ACTOR_TOGGLE_SCENARIO) && actorToggleScenarioSetup && !actorToggleInteractionVerified
            && ticks >= actorToggleSetupTick + 20)
        {
            verifyActorToggleInteraction();
            actorToggleInteractionVerified = true;

            return;
        }

        if (scenario.equals(ACTOR_TOGGLE_SCENARIO) && actorToggleInteractionVerified
            && actorToggleUiLifecycleStage > 0 && actorToggleUiLifecycleStage < 5)
        {
            if (actorToggleUiLifecycleStage == 1)
            {
                if (client.currentScreen instanceof UIScreen || UIScreen.getCurrentMenu() != null)
                {
                    fail("Closing the BBS UI left its UIScreen active");
                }

                actorToggleUiLifecycleStage = 2;
                actorToggleUiStageTick = ticks;
                String underlyingScreen = client.currentScreen == null ? "none" : client.currentScreen.getClass().getSimpleName();
                System.out.println("[BBS client smoke] PASS: BBS UI closed to Minecraft's underlying screen ("
                    + underlyingScreen + "); waiting before reopening through the same dashboard-open path used by the keybinding");

                return;
            }

            if (actorToggleUiLifecycleStage == 2 && ticks - actorToggleUiStageTick >= 5)
            {
                UIScreen.open(BBSModClient.getDashboard());
                actorToggleUiLifecycleStage = 3;
                actorToggleUiStageTick = ticks;

                return;
            }

            if (actorToggleUiLifecycleStage == 3 && ticks - actorToggleUiStageTick >= 20)
            {
                if (!(UIScreen.getCurrentMenu() instanceof UIDashboard)
                    || actorTogglePanel.getData() != actorToggleReopenedFilm
                    || actorTogglePanel.replayEditor.keyframeEditor == null
                    || actorTogglePanel.replayEditor.keyframeEditor.editor == null)
                {
                    fail("Reopening the BBS dashboard did not restore the saved replay and keyframe UI");
                }

                File navigationScreenshot = new File(screenshot.getParentFile(), "actor-toggle-ui-reopened.png");
                BBSModClient.getScreenshotRecorder().takeScreenshot(
                    navigationScreenshot,
                    client.getWindow().getFramebufferWidth(),
                    client.getWindow().getFramebufferHeight()
                );
                actorToggleUiLifecycleStage = 4;
                actorToggleUiStageTick = ticks;

                return;
            }

            if (actorToggleUiLifecycleStage == 4)
            {
                File navigationScreenshot = new File(screenshot.getParentFile(), "actor-toggle-ui-reopened.png");

                if (!navigationScreenshot.isFile() || navigationScreenshot.length() < 4096)
                {
                    if (ticks - actorToggleUiStageTick < 100)
                    {
                        return;
                    }

                    fail("The screenshot after closing and reopening the BBS UI did not finish writing");
                }

                try
                {
                    BufferedImage navigationImage = ImageIO.read(navigationScreenshot);

                    if (navigationImage == null || navigationImage.getWidth() < 640 || navigationImage.getHeight() < 360)
                    {
                        fail("The BBS UI close/reopen screenshot is not a valid client framebuffer image");
                    }
                }
                catch (IOException e)
                {
                    fail("Could not inspect the BBS UI close/reopen screenshot: " + e.getMessage());
                }

                actorTogglePanel.setCursor(12);
                actorTogglePanel.togglePlayback();

                if (!actorTogglePanel.isRunning())
                {
                    fail("Could not restart replay playback after closing and reopening the BBS UI");
                }

                actorToggleUiLifecycleStage = 5;
                System.out.println("[BBS client smoke] PASS: closed and reopened BBS UI; saved film, replay, and keyframe editor remained available");

                return;
            }
        }

        if (scenario.equals(WAVEFORM_SCENARIO) && !waveformScenarioSetup
            && ticks >= dashboardOpenedAtTick + 40)
        {
            setupWaveformScenario();
            waveformScenarioSetup = true;

            return;
        }

        if (scenario.equals(FORM_FRAMEBUFFER_SCENARIO) && !formFramebufferScenarioSetup
            && ticks >= dashboardOpenedAtTick + 40)
        {
            setupFormFramebufferScenario(client);
            formFramebufferScenarioSetup = true;

            return;
        }

        if (scenario.equals(PARTICLE_PREVIEW_SCENARIO) && !particlePreviewScenarioSetup
            && ticks >= dashboardOpenedAtTick + 40)
        {
            setupParticlePreviewScenario();
            particlePreviewScenarioSetup = true;

            return;
        }

        if (scenario.equals(MODEL_PREVIEW_SCENARIO) && !modelPreviewScenarioSetup
            && ticks >= dashboardOpenedAtTick + 40)
        {
            setupModelPreviewScenario();
            modelPreviewScenarioSetup = true;

            return;
        }

        if (scenario.equals(COLOR_FILTER_SCENARIO) && !colorFilterScenarioSetup
            && ticks >= dashboardOpenedAtTick + 40)
        {
            setupColorFilterScenario();
            colorFilterScenarioSetup = true;

            return;
        }

        if (scenario.equals(COLOR_FILTER_SCENARIO) && !colorFilterBaselineRequested
            && ticks >= Math.max(80, dashboardOpenedAtTick + 200))
        {
            colorFilterBaseline.getParentFile().mkdirs();
            BBSModClient.getScreenshotRecorder().takeScreenshot(
                colorFilterBaseline,
                client.getWindow().getFramebufferWidth(),
                client.getWindow().getFramebufferHeight()
            );
            colorFilterBaselineRequested = true;
            colorFilterBaselineTick = ticks;
            System.out.println("[BBS client smoke] Captured unfiltered baseline; waiting for PNG encoder");

            return;
        }

        if (scenario.equals(COLOR_FILTER_SCENARIO) && colorFilterBaselineRequested && !colorFilterEnabled)
        {
            if (colorFilterBaseline.isFile() && colorFilterBaseline.length() >= 4096)
            {
                try
                {
                    BufferedImage baseline = ImageIO.read(colorFilterBaseline);

                    if (baseline == null || baseline.getWidth() < 640 || baseline.getHeight() < 360)
                    {
                        fail("Unfiltered color-filter baseline is not a valid client screenshot");
                    }

                    colorFilterClip.enabled.set(true);
                    selectColorFilterProbe(0);
                    colorFilterEnabled = true;
                    colorFilterEnabledTick = ticks;
                    System.out.println("[BBS client smoke] Enabled the film-timeline filter clip after preserving baseline PNG");
                }
                catch (IOException e)
                {
                    fail("Could not validate unfiltered color-filter baseline: " + e.getMessage());
                }
            }
            else if (ticks - colorFilterBaselineTick >= 100)
            {
                fail("Unfiltered color-filter baseline screenshot did not finish writing");
            }

            return;
        }

        boolean readyToCaptureFormFramebuffer = scenario.equals(FORM_FRAMEBUFFER_SCENARIO)
            && formFramebufferScenarioSetup && formFramebufferRegisteredTexture != null;
        boolean readyToCaptureColorFilter = scenario.equals(COLOR_FILTER_SCENARIO)
            && colorFilterEnabled && colorFilterFinalCaptureReady;
        boolean readyToCaptureWaveform = scenario.equals(WAVEFORM_SCENARIO) && waveformScenarioSetup;
        boolean readyToCaptureParticlePreview = scenario.equals(PARTICLE_PREVIEW_SCENARIO) && particlePreviewScenarioSetup;
        boolean readyToCaptureActorToggle = scenario.equals(ACTOR_TOGGLE_SCENARIO)
            && actorToggleInteractionVerified && actorToggleUiLifecycleStage == 5;
        int minimumCaptureTick = scenario.equals(ACTOR_TOGGLE_SCENARIO)
            ? Math.max(80, actorToggleSetupTick + 35)
            : Math.max(80, dashboardOpenedAtTick + 200);
        if (scenario.equals(MODEL_PREVIEW_SCENARIO) && modelPreviewScenarioSetup && !modelEditorModeSelected
            && modelPreviewPanel != null && modelPreviewPanel.getInstance() != null
            && modelPreviewPanel.getInstance().getModel() != null)
        {
            try
            {
                var openEditor = UIModelEditorPanel.class.getDeclaredMethod("openEditor", UIModelEditorPanel.Editor.class);
                openEditor.setAccessible(true);
                openEditor.invoke(modelPreviewPanel, UIModelEditorPanel.Editor.MODEL);
                modelEditorModeSelected = true;
                System.out.println("[BBS client smoke] Selected the model-geometry editor for the main model preview");
            }
            catch (ReflectiveOperationException e)
            {
                fail("Could not select the model-geometry editor: " + e);
            }
        }

        if (scenario.equals(MODEL_PREVIEW_SCENARIO) && modelEditorModeSelected && !modelPreviewPassRequested
            && modelPreviewPanel != null && modelPreviewPanel.getInstance() != null
            && modelPreviewPanel.getInstance().getModel() != null && UIScreen.getCurrentMenu() != null)
        {
            try
            {
                /* CI opens the dashboard on the title screen, where Minecraft has no world-render callback.
                 * Invoke the same world-phase preview pass explicitly from the client tick, before GUI recording,
                 * so the subsequent screen render exercises the actual deferred Identifier blit. */
                modelPreviewPanel.renderer.renderModelToTexture(UIScreen.getCurrentMenu().context);
                modelPreviewPassRequested = true;
                System.out.println("[BBS client smoke] Rendered the model preview target before GUI recording; ready="
                    + modelPreviewPanel.renderer.hasPreviewTexture());
            }
            catch (Throwable e)
            {
                e.printStackTrace();
                fail("Could not render the model preview target: " + e);
            }
        }

        boolean readyToCaptureModelPreview = scenario.equals(MODEL_PREVIEW_SCENARIO)
            && modelPreviewScenarioSetup && modelEditorModeSelected && modelPreviewPanel != null
            && modelPreviewPanel.getData() != null && modelPreviewPanel.getInstance() != null
            && modelPreviewPanel.getInstance().getModel() != null && modelPreviewPanel.renderer.hasPreviewTexture();

        if (!captured && (scenario.equals("dashboard") || readyToCaptureActorToggle
            || readyToCaptureColorFilter || readyToCaptureWaveform || readyToCaptureModelPreview
            || readyToCaptureFormFramebuffer || readyToCaptureParticlePreview)
            && ticks >= minimumCaptureTick)
        {
            if (readyToCaptureActorToggle && !actorTogglePanel.isRunning())
            {
                fail("F2 playback stopped before the primary playback screenshot could be captured");
            }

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

                /* The deliberate two-stop exposure probe clips some tones; the audio timeline also has a
                 * mostly-black canvas. Both have stronger scenario-specific pixel checks below. */
                int minimumColors = scenario.equals(COLOR_FILTER_SCENARIO) || scenario.equals(WAVEFORM_SCENARIO)
                    || scenario.equals(MODEL_PREVIEW_SCENARIO) || scenario.equals(FORM_FRAMEBUFFER_SCENARIO) ? 32 : 64;

                if (colors.size() < minimumColors)
                {
                    fail("Screenshot appears blank or is still a loading screen; sampled colors=" + colors.size()
                        + ", minimum=" + minimumColors);
                }

                if (scenario.equals(WAVEFORM_SCENARIO))
                {
                    checkWaveformScreenshotOutput(image);
                }

                if (scenario.equals(PARTICLE_PREVIEW_SCENARIO))
                {
                    checkParticlePreviewOutput(image);
                }

                if (scenario.equals(FORM_FRAMEBUFFER_SCENARIO))
                {
                    checkFormFramebufferScreenshot(image);
                }

                if (scenario.equals(MODEL_PREVIEW_SCENARIO))
                {
                    if (modelPreviewPanel == null || modelPreviewPanel.getData() == null
                        || modelPreviewPanel.getInstance() == null || modelPreviewPanel.getInstance().getModel() == null
                        || !modelPreviewPanel.editor.isVisible() || !modelPreviewPanel.renderer.isVisible()
                        || !modelPreviewPanel.renderer.hasPreviewTexture())
                    {
                        fail("Model preview screenshot was captured without the model editor and live preview texture visible");
                    }

                    checkModelPreviewScreenshot(image);
                    System.out.println("[BBS client smoke] PASS: visible model-geometry editor rendered player/steve into the GPU preview texture and GUI screenshot");
                }

                if (scenario.equals(FORM_FRAMEBUFFER_SCENARIO))
                {
                    verifyFormFramebufferRegistration();
                }

                if (scenario.equals(COLOR_FILTER_SCENARIO))
                {
                    checkColorFilterOutput(colorFilterBaseline, screenshot);

                    if (!areColorFilterBranchScreenshotsReady())
                    {
                        if (ticks - captureTick < 100)
                        {
                            return;
                        }

                        fail("One or more isolated color-filter branch screenshots did not finish writing");
                    }

                    checkColorFilterBranchOutputs(colorFilterBaseline);
                    checkColorFilterOutput(colorFilterBaseline,
                        new File(screenshot.getParentFile(), "color-filter-chain.png"));
                }

                if (scenario.equals(ACTOR_TOGGLE_SCENARIO))
                {
                    File keyframeScreenshot = new File(screenshot.getParentFile(), "actor-toggle-keyframe-editor.png");

                    if (!actorToggleKeyframeScreenshotRequested)
                    {
                        if (actorTogglePanel.isRunning())
                        {
                            actorTogglePanel.togglePlayback();
                        }

                        actorToggleKeyframeScreenshotRequested = true;
                        actorToggleKeyframeScreenshotTick = ticks;
                        System.out.println("[BBS client smoke] Playback frame saved; paused editor will render before its own screenshot");

                        return;
                    }

                    if (!actorToggleKeyframeScreenshotCaptured)
                    {
                        BBSModClient.getScreenshotRecorder().takeScreenshot(
                            keyframeScreenshot,
                            client.getWindow().getFramebufferWidth(),
                            client.getWindow().getFramebufferHeight()
                        );
                        actorToggleKeyframeScreenshotCaptured = true;
                        actorToggleKeyframeScreenshotTick = ticks;

                        return;
                    }

                    if (!keyframeScreenshot.isFile() || keyframeScreenshot.length() < 4096)
                    {
                        if (ticks - actorToggleKeyframeScreenshotTick < 100)
                        {
                            return;
                        }

                        fail("The separate replay keyframe editor screenshot did not finish writing");
                    }

                    BufferedImage keyframeImage = ImageIO.read(keyframeScreenshot);

                    if (keyframeImage == null || keyframeImage.getWidth() < 640 || keyframeImage.getHeight() < 360)
                    {
                        fail("The replay keyframe editor evidence is not a valid client screenshot");
                    }

                    System.out.println("[BBS client smoke] PASS: separate replay keyframe editor screenshot saved at " + keyframeScreenshot);
                }

                System.out.println("[BBS client smoke] PASS: scenario " + scenario + " remained active for "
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

    private static void setupColorFilterScenario()
    {
        UIDashboard dashboard = BBSModClient.getDashboard();
        dashboard.finishBuilding();
        colorFilterPanel = dashboard.getPanel(UIFilmPanel.class);

        if (colorFilterPanel == null)
        {
            fail("Film editor panel was not registered for the color-filter client scenario");
        }

        Object[] gpuTextureFormats = com.mojang.blaze3d.textures.TextureFormat.class.getEnumConstants();
        System.out.println("[BBS client smoke] Minecraft TextureFormat enum values: "
            + (gpuTextureFormats == null ? "<not an enum>" : Arrays.toString(gpuTextureFormats)));

        Film film = new Film();
        colorFilterClip = new FilterClip();
        colorFilterClip.title.set("CI color-filter shader coverage");
        colorFilterClip.duration.set(240);
        colorFilterClip.enabled.set(false);

        for (ColorFilterType type : ColorFilterType.values())
        {
            ColorFilter model = createSmokeFilter(type);
            float[] parameters = model.getParameters();

            if (!model.isActive() || model.getType() != type || parameters.length != ColorFilterType.SLOTS)
            {
                fail("Could not prepare active shader parameters for " + type.id);
            }

            for (float parameter : parameters)
            {
                if (!Float.isFinite(parameter))
                {
                    fail("Non-finite smoke shader parameter for " + type.id);
                }
            }

            ColorFilter stored = colorFilterClip.filters.addFilter(type);
            stored.fromData(model.toData());
            stored.enabled.set(false);
        }

        film.camera.addClip(colorFilterClip);
        colorFilterPanel.fill(film);

        /* Match the standalone editor fixture used by the actor smoke: it has no server undo pump. */
        try
        {
            var undoHandler = UIFilmPanel.class.getDeclaredField("undoHandler");
            undoHandler.setAccessible(true);
            undoHandler.set(colorFilterPanel, null);
            var entered = UIFilmPanel.class.getDeclaredField("entered");
            entered.setAccessible(true);
            entered.setBoolean(colorFilterPanel, false);
        }
        catch (ReflectiveOperationException e)
        {
            fail("Could not prepare the film editor color-filter fixture: " + e);
        }

        dashboard.setPanel(colorFilterPanel);
        colorFilterPanel.showPanel(colorFilterPanel.cameraEditor);
        colorFilterContext = colorFilterPanel.getRunner().getContext();
        System.out.println("[BBS client smoke] Opened the real film editor with a disabled timeline filter clip containing all "
            + ColorFilterType.values().length + " filter models; baseline capture is next");
    }

    private static void selectColorFilterProbe(int index)
    {
        colorFilterProbeIndex = index;

        for (int i = 0; i < colorFilterClip.filters.getList().size(); i++)
        {
            colorFilterClip.filters.getList().get(i).enabled.set(i == index);
        }
    }

    private static ColorFilter createSmokeFilter(ColorFilterType type)
    {
        ColorFilter filter = new ColorFilter("ci_" + type.id, type);

        switch (type)
        {
            case EXPOSURE -> setFloat(filter, "exposure", 2F);
            case BRIGHTNESS_CONTRAST ->
            {
                setFloat(filter, "brightness", 0.08F);
                setFloat(filter, "contrast", 1.12F);
            }
            case HUE_SATURATION ->
            {
                setFloat(filter, "hue", 90F);
                setFloat(filter, "saturation", 1.35F);
            }
            case TEMPERATURE_TINT ->
            {
                setFloat(filter, "temperature", 0.65F);
                setFloat(filter, "tint", 0.45F);
            }
            case LEVELS ->
            {
                setFloat(filter, "black_point", 0.02F);
                setFloat(filter, "white_point", 0.96F);
                setFloat(filter, "gamma", 0.9F);
            }
            case VIBRANCE -> setFloat(filter, "vibrance", 1.5F);
            case FISH_EYE ->
            {
                setFloat(filter, "distortion", 0.18F);
                setFloat(filter, "zoom", 1.02F);
                setFloat(filter, "softness", 0.04F);
            }
            case CHROMATIC_ABERRATION ->
            {
                setFloat(filter, "amount", 2F);
                setFloat(filter, "falloff", 1.2F);
            }
            case COLORIZE ->
            {
                setColor(filter, "color", 0xe07050);
                setColor(filter, "second_color", 0x5070e0);
                setFloat(filter, "rotation", 25F);
            }
            case BLOOM ->
            {
                setFloat(filter, "intensity", 0.35F);
                setFloat(filter, "threshold", 0.7F);
                setFloat(filter, "radius", 0.7F);
            }
            case VIGNETTE ->
            {
                setFloat(filter, "size", 0.55F);
                setFloat(filter, "falloff", 0.55F);
                setColor(filter, "color", 0x101820);
            }
            case PIXELIZE -> setFloat(filter, "resolution", 8F);
        }

        return filter;
    }

    private static void setFloat(ColorFilter filter, String id, float value)
    {
        ((ValueFloat) filter.settings.get(id)).set(value);
    }

    private static void setColor(ColorFilter filter, String id, int rgb)
    {
        ((ValueColor) filter.settings.get(id)).set(Color.rgb(rgb));
    }

    /** Called after GUI composition only for the CI shader-output scenario. */
    public static void renderColorFilterFrame()
    {
        if (!scenario.equals(COLOR_FILTER_SCENARIO) || !colorFilterEnabled || colorFilterContext == null)
        {
            return;
        }

        /* The synthetic client has no active world camera to drive the paused editor runner. Evaluate
         * its real timeline at the current cursor before reading the pass list, as the normal camera
         * controller does during film preview playback. */
        colorFilterPanel.getRunner().setup(new Camera(), 0F);

        List<Filter.Pass> activePasses = FilterClip.getFilters(colorFilterContext).stream()
            .flatMap((filter) -> filter.passes.stream())
            .toList();

        if (colorFilterChainConfigured && !colorFilterChainRendered)
        {
            if (activePasses.size() != 2
                || activePasses.get(0).type() != ColorFilterType.EXPOSURE.shaderId
                || activePasses.get(1).type() != ColorFilterType.COLORIZE.shaderId)
            {
                if (ticks - colorFilterEnabledTick >= 100)
                {
                    fail("Ordered film filter chain was " + activePasses.stream().map(Filter.Pass::type).toList()
                        + "; expected exposure followed by colorize");
                }

                return;
            }

            if (!FilmColorRenderer.render(colorFilterContext))
            {
                fail("FilmColorRenderer did not complete the ordered exposure -> colorize chain");
            }

            colorFilterChainRendered = true;
            File chainScreenshot = new File(screenshot.getParentFile(), "color-filter-chain.png");
            BBSModClient.getScreenshotRecorder().takeScreenshot(
                chainScreenshot,
                MinecraftClient.getInstance().getWindow().getFramebufferWidth(),
                MinecraftClient.getInstance().getWindow().getFramebufferHeight()
            );
            System.out.println("[BBS client smoke] PASS: film timeline rendered ordered exposure -> colorize chain; screenshot requested at " + chainScreenshot);
            selectColorFilterProbe(ColorFilterType.EXPOSURE.ordinal());

            return;
        }

        if (activePasses.size() != 1)
        {
            if (ticks - colorFilterEnabledTick >= 100)
            {
                fail("Film timeline produced " + activePasses.size() + " active color-filter passes; expected one isolated pass");
            }

            return;
        }

        ColorFilterType expectedType = ColorFilterType.values()[colorFilterProbeIndex];

        if (activePasses.get(0).type() != expectedType.shaderId)
        {
            if (ticks - colorFilterEnabledTick >= 100)
            {
                fail("Film timeline emitted shader type " + activePasses.get(0).type() + " while probing " + expectedType.id);
            }

            return;
        }

        if (!FilmColorRenderer.render(colorFilterContext))
        {
            fail("FilmColorRenderer did not complete the active " + expectedType.id + " shader pass");
        }

        colorFilterRenderCount++;
        boolean newTypeRendered = colorFilterRenderedTypes.add(expectedType.shaderId);

        if (newTypeRendered)
        {
            File branchScreenshot = new File(screenshot.getParentFile(), "color-filter-" + expectedType.id + ".png");
            BBSModClient.getScreenshotRecorder().takeScreenshot(
                branchScreenshot,
                MinecraftClient.getInstance().getWindow().getFramebufferWidth(),
                MinecraftClient.getInstance().getWindow().getFramebufferHeight()
            );
            System.out.println("[BBS client smoke] PASS: film timeline rendered isolated " + expectedType.id
                + " shader pass (" + colorFilterRenderedTypes.size() + "/" + ColorFilterType.values().length
                + "); branch screenshot requested at " + branchScreenshot);
        }

        if (colorFilterRenderedTypes.size() == ColorFilterType.values().length)
        {
            if (!colorFilterChainConfigured)
            {
                for (int i = 0; i < colorFilterClip.filters.getList().size(); i++)
                {
                    colorFilterClip.filters.getList().get(i).enabled.set(
                        i == ColorFilterType.EXPOSURE.ordinal() || i == ColorFilterType.COLORIZE.ordinal()
                    );
                }

                colorFilterChainConfigured = true;
                colorFilterEnabledTick = ticks;
                System.out.println("[BBS client smoke] Configured two active timeline filters in declared list order: exposure -> colorize");
            }
            else if (colorFilterChainRendered)
            {
                if (expectedType == ColorFilterType.EXPOSURE)
                {
                    colorFilterFinalCaptureReady = true;
                }
                else
                {
                    selectColorFilterProbe(ColorFilterType.EXPOSURE.ordinal());
                }
            }
        }
        else
        {
            int nextIndex = (colorFilterProbeIndex + 1) % ColorFilterType.values().length;

            while (colorFilterRenderedTypes.contains(ColorFilterType.values()[nextIndex].shaderId))
            {
                nextIndex = (nextIndex + 1) % ColorFilterType.values().length;
            }

            selectColorFilterProbe(nextIndex);
        }
    }

    private static boolean areColorFilterBranchScreenshotsReady() throws IOException
    {
        for (ColorFilterType type : ColorFilterType.values())
        {
            File branchScreenshot = new File(screenshot.getParentFile(), "color-filter-" + type.id + ".png");

            if (!branchScreenshot.isFile() || branchScreenshot.length() < 4096)
            {
                return false;
            }

            BufferedImage image = ImageIO.read(branchScreenshot);

            if (image == null || image.getWidth() < 640 || image.getHeight() < 360)
            {
                return false;
            }
        }

        File chainScreenshot = new File(screenshot.getParentFile(), "color-filter-chain.png");

        if (!chainScreenshot.isFile() || chainScreenshot.length() < 4096)
        {
            return false;
        }

        BufferedImage chain = ImageIO.read(chainScreenshot);

        return chain != null && chain.getWidth() >= 640 && chain.getHeight() >= 360;
    }

    private static void checkColorFilterBranchOutputs(File baselineFile) throws IOException
    {
        BufferedImage baseline = ImageIO.read(baselineFile);

        for (ColorFilterType type : ColorFilterType.values())
        {
            File branchFile = new File(screenshot.getParentFile(), "color-filter-" + type.id + ".png");
            BufferedImage branch = ImageIO.read(branchFile);

            if (branch == null || branch.getWidth() != baseline.getWidth() || branch.getHeight() != baseline.getHeight())
            {
                fail("Could not compare isolated " + type.id + " output against the baseline dimensions");
            }

            long differenceSum = 0L;
            int samples = 0;
            int changed = 0;

            for (int y = 4; y < branch.getHeight(); y += 8)
            {
                for (int x = 4; x < branch.getWidth(); x += 8)
                {
                    int before = baseline.getRGB(x, y);
                    int after = branch.getRGB(x, y);
                    int difference = Math.abs(((before >> 16) & 0xff) - ((after >> 16) & 0xff))
                        + Math.abs(((before >> 8) & 0xff) - ((after >> 8) & 0xff))
                        + Math.abs((before & 0xff) - (after & 0xff));

                    differenceSum += difference;
                    samples++;

                    if (difference >= 3)
                    {
                        changed++;
                    }
                }
            }

            double meanChannelDifference = differenceSum / (samples * 3.0);
            double changedShare = changed / (double) samples;

            if (meanChannelDifference < 2.5 || changedShare < 0.10)
            {
                fail(String.format("Isolated %s output was not visible: mean channel delta %.2f, changed sample share %.1f%%",
                    type.id, meanChannelDifference, changedShare * 100));
            }

            System.out.println(String.format("[BBS client smoke] PASS: isolated %s screenshot differs from baseline (mean delta %.2f; %.1f%% changed)",
                type.id, meanChannelDifference, changedShare * 100));
        }
    }

    private static void checkColorFilterOutput(File baselineFile, File filteredFile) throws IOException
    {
        BufferedImage baseline = ImageIO.read(baselineFile);
        BufferedImage filtered = ImageIO.read(filteredFile);

        if (baseline == null || filtered == null
            || baseline.getWidth() != filtered.getWidth() || baseline.getHeight() != filtered.getHeight())
        {
            fail("Color-filter before/after screenshots could not be compared at equal dimensions");
        }

        long absoluteDifference = 0L;
        int samples = 0;
        int visiblyChanged = 0;

        for (int y = 4; y < filtered.getHeight(); y += 8)
        {
            for (int x = 4; x < filtered.getWidth(); x += 8)
            {
                int before = baseline.getRGB(x, y);
                int after = filtered.getRGB(x, y);
                int difference = Math.abs(((before >> 16) & 0xff) - ((after >> 16) & 0xff))
                    + Math.abs(((before >> 8) & 0xff) - ((after >> 8) & 0xff))
                    + Math.abs((before & 0xff) - (after & 0xff));

                absoluteDifference += difference;
                samples++;

                if (difference >= 18)
                {
                    visiblyChanged++;
                }
            }
        }

        double meanChannelDifference = absoluteDifference / (samples * 3.0);
        double changedShare = visiblyChanged / (double) samples;

        if (meanChannelDifference < 8.0 || changedShare < 0.25)
        {
            fail(String.format("Color-filter shader output was not visible: mean channel delta %.2f, changed sample share %.1f%%",
                meanChannelDifference, changedShare * 100));
        }

        double directCorrelation = luminanceCorrelation(baseline, filtered, false);
        double flippedCorrelation = luminanceCorrelation(baseline, filtered, true);

        if (!Double.isFinite(directCorrelation) || directCorrelation < flippedCorrelation + 0.1)
        {
            fail(String.format("Color-filter output appears vertically flipped: direct correlation %.3f, flipped correlation %.3f",
                directCorrelation, flippedCorrelation));
        }

        System.out.println(String.format("[BBS client smoke] PASS: color-filter shader chain changed pixels (mean channel delta %.2f; %.1f%% visibly changed) and preserved upright orientation (direct %.3f vs flipped %.3f)",
            meanChannelDifference, changedShare * 100, directCorrelation, flippedCorrelation));
    }

    private static double luminanceCorrelation(BufferedImage baseline, BufferedImage filtered, boolean flipY)
    {
        double sumBefore = 0D;
        double sumAfter = 0D;
        double sumBeforeSquared = 0D;
        double sumAfterSquared = 0D;
        double sumProducts = 0D;
        int samples = 0;

        for (int y = 8; y < baseline.getHeight(); y += 16)
        {
            int outputY = flipY ? filtered.getHeight() - 1 - y : y;

            for (int x = 8; x < baseline.getWidth(); x += 16)
            {
                int before = baseline.getRGB(x, y);
                int after = filtered.getRGB(x, outputY);
                double beforeLuma = luma(before);
                double afterLuma = luma(after);

                sumBefore += beforeLuma;
                sumAfter += afterLuma;
                sumBeforeSquared += beforeLuma * beforeLuma;
                sumAfterSquared += afterLuma * afterLuma;
                sumProducts += beforeLuma * afterLuma;
                samples++;
            }
        }

        double covariance = sumProducts - sumBefore * sumAfter / samples;
        double beforeVariance = sumBeforeSquared - sumBefore * sumBefore / samples;
        double afterVariance = sumAfterSquared - sumAfter * sumAfter / samples;

        return covariance / Math.sqrt(beforeVariance * afterVariance);
    }

    private static double luma(int argb)
    {
        return 0.2126D * ((argb >> 16) & 0xff) + 0.7152D * ((argb >> 8) & 0xff) + 0.0722D * (argb & 0xff);
    }

    private static void checkParticlePreviewOutput(BufferedImage image)
    {
        if (particlePreviewOverlay == null || !particlePreviewOverlay.hasParent() || particlePreviewList == null)
        {
            fail("Particle preview screenshot was captured without the real vanilla particle list overlay");
        }

        try
        {
            var previewsField = VanillaParticlePreview.class.getDeclaredField("PREVIEWS");
            previewsField.setAccessible(true);
            java.util.Map<?, ?> previews = (java.util.Map<?, ?>) previewsField.get(null);

            for (String sample : PARTICLE_PREVIEW_SAMPLES)
            {
                Object value = previews.get(Identifier.of(sample));

                if (!(value instanceof java.util.Optional<?> optional) || optional.isEmpty())
                {
                    fail("Vanilla particle preview did not resolve a sprite-backed sample: " + sample);
                }
            }
        }
        catch (ReflectiveOperationException e)
        {
            fail("Could not validate the vanilla particle preview cache: " + e.getMessage());
        }

        var menu = UIScreen.getCurrentMenu();

        if (menu == null || menu.width <= 0 || menu.height <= 0)
        {
            fail("Particle preview list has no live UI coordinate space");
        }

        float scaleX = image.getWidth() / (float) menu.width;
        float scaleY = image.getHeight() / (float) menu.height;
        int iconX = Math.round((particlePreviewList.area.x + UIList.ROW_PADDING) * scaleX);
        int iconWidth = Math.max(1, Math.round(16 * scaleX));
        int iconHeight = Math.max(1, Math.round(16 * scaleY));
        int rowHeight = particlePreviewList.scroll.scrollItemSize;
        int visibleRows = 0;

        for (int i = 0; i < PARTICLE_PREVIEW_SAMPLES.size(); i++)
        {
            int rowY = particlePreviewList.area.y + i * rowHeight - (int) particlePreviewList.scroll.getScroll();
            int iconY = Math.round((rowY + (rowHeight - 16) / 2F) * scaleY);
            int backgroundX = Math.min(image.getWidth() - 1, iconX + iconWidth + Math.max(1, Math.round(2 * scaleX)));
            int background = image.getRGB(backgroundX, Math.min(image.getHeight() - 1, iconY + iconHeight / 2));
            int changed = 0;

            for (int y = Math.max(0, iconY); y < Math.min(image.getHeight(), iconY + iconHeight); y++)
            {
                for (int x = Math.max(0, iconX); x < Math.min(image.getWidth(), iconX + iconWidth); x++)
                {
                    int color = image.getRGB(x, y);
                    int difference = Math.abs(((color >> 16) & 0xff) - ((background >> 16) & 0xff))
                        + Math.abs(((color >> 8) & 0xff) - ((background >> 8) & 0xff))
                        + Math.abs((color & 0xff) - (background & 0xff));

                    if (difference > 24)
                    {
                        changed++;
                    }
                }
            }

            if (changed >= 8)
            {
                visibleRows++;
            }
        }

        if (visibleRows < PARTICLE_PREVIEW_SAMPLES.size())
        {
            fail("Deferred particle atlas icons are not visible in every list row: " + visibleRows + "/"
                + PARTICLE_PREVIEW_SAMPLES.size() + " rows passed the pixel probe");
        }

        System.out.println("[BBS client smoke] PASS: actual vanilla particle list resolved and visibly rendered "
            + visibleRows + " sample sprites through the deferred atlas Identifier path");
    }

    private static void checkWaveformScreenshotOutput(BufferedImage image)
    {
        int orangePixels = 0;
        int greenPixels = 0;
        int top = image.getHeight() / 4;
        int bottom = image.getHeight() * 3 / 4;

        for (int y = top; y < bottom; y++)
        {
            for (int x = 0; x < image.getWidth(); x++)
            {
                int color = image.getRGB(x, y);
                int red = (color >> 16) & 0xff;
                int green = (color >> 8) & 0xff;
                int blue = color & 0xff;

                /* Cue overlays are translucent, so test their resulting warm/green hues, not exact ARGB. */
                if (red > 180 && green > 90 && red > green + 20 && blue < 210)
                {
                    orangePixels++;
                }

                if (green > 90 && green > red + 20 && blue > red + 10)
                {
                    greenPixels++;
                }
            }
        }

        if (orangePixels < 100 || greenPixels < 100)
        {
            fail("Waveform screenshot is missing visible orange/green cue bands; orange pixels=" + orangePixels
                + ", green pixels=" + greenPixels);
        }

        System.out.println("[BBS client smoke] PASS: waveform screenshot contains both colored cue bands; orange pixels="
            + orangePixels + ", green pixels=" + greenPixels);
    }

    private static void setupFormFramebufferScenario(MinecraftClient client)
    {
        try
        {
            formFramebufferPool = new FramebufferPool();
            formFramebuffer = formFramebufferPool.get(128, 128);
            formFramebufferRegisteredIdentifier = formFramebuffer.getIdentifier();
            formFramebufferRegisteredTexture = client.getTextureManager().getTexture(formFramebufferRegisteredIdentifier);

            if (formFramebufferRegisteredTexture == null)
            {
                fail("Form framebuffer Identifier did not resolve through Minecraft's texture manager");
            }

            try (RenderPass ignored = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "bbs:form_framebuffer_smoke_clear", formFramebuffer.getColorView(), OptionalInt.of(0xff24c6df)))
            {}

            Identifier beforePoolReuse = formFramebuffer.getIdentifier();
            formFramebufferPool.release(formFramebuffer);
            FormFramebuffer resized = formFramebufferPool.get(256, 128);
            formFramebufferResizedIdentifier = resized.getIdentifier();
            formFramebufferResizedTexture = client.getTextureManager().getTexture(formFramebufferResizedIdentifier);

            if (resized == formFramebuffer || resized.width != 256 || resized.height != 128
                || resized.getIdentifier().equals(beforePoolReuse)
                || formFramebufferResizedTexture == null
                || formFramebufferResizedTexture == formFramebufferRegisteredTexture)
            {
                fail("Framebuffer pool did not allocate/register a distinct device target after a size change");
            }

            formFramebufferPool.release(resized);
            FormFramebuffer reused = formFramebufferPool.get(128, 128);

            if (reused != formFramebuffer || !reused.getIdentifier().equals(beforePoolReuse)
                || client.getTextureManager().getTexture(beforePoolReuse) != formFramebufferRegisteredTexture)
            {
                fail("Framebuffer pool size change damaged reuse of the original target or its registration");
            }

            UIDashboard dashboard = BBSModClient.getDashboard();
            formFramebufferPreviewElement = new UIElement()
            {
                @Override
                public void render(UIContext context)
                {
                    context.batcher.texturedBox(formFramebufferRegisteredIdentifier, 0xffffffff,
                        this.area.x, this.area.y, this.area.w, this.area.h,
                        0, 0, 128, 128, 128, 128);
                    super.render(context);
                }
            };
            UIElement root = dashboard.getRoot();
            formFramebufferPreviewElement.relative(root).xy(0.78F, 0.52F).wh(0.18F, 0.3F);
            root.add(formFramebufferPreviewElement);

            System.out.println("[BBS client smoke] PASS: 128x128 form target registered as "
                + formFramebufferRegisteredIdentifier + " -> " + formFramebufferRegisteredTexture.getClass().getSimpleName()
                + "; 256x128 size change allocated a distinct registered GPU target; original target was re-leased for visible deferred GUI sampling");
        }
        catch (Throwable e)
        {
            e.printStackTrace();
            fail("Could not set up form framebuffer smoke scenario: " + e);
        }
    }

    private static void checkFormFramebufferScreenshot(BufferedImage image)
    {
        if (image == null || formFramebufferRegisteredTexture == null || formFramebuffer == null)
        {
            fail("Form framebuffer client screenshot was captured without a live target and texture-manager entry");
        }

        int cyanPixels = 0;

        for (int y = 0; y < image.getHeight(); y++)
        {
            for (int x = 0; x < image.getWidth(); x++)
            {
                int rgb = image.getRGB(x, y);
                int red = (rgb >> 16) & 0xff;
                int green = (rgb >> 8) & 0xff;
                int blue = rgb & 0xff;

                if (red < 100 && green > 130 && blue > 150)
                {
                    cyanPixels++;
                }
            }
        }

        if (cyanPixels < 500)
        {
            fail("Deferred form framebuffer sample is not visible in the client screenshot; cyan pixels=" + cyanPixels);
        }

        System.out.println("[BBS client smoke] PASS: screenshot contains " + cyanPixels
            + " cyan samples from the form framebuffer's registered texture Identifier");
    }

    private static void verifyFormFramebufferRegistration()
    {
        if (formFramebuffer == null || formFramebufferRegisteredTexture == null
            || !formFramebuffer.getIdentifier().equals(formFramebufferRegisteredIdentifier)
            || MinecraftClient.getInstance().getTextureManager().getTexture(formFramebufferRegisteredIdentifier)
                != formFramebufferRegisteredTexture)
        {
            fail("Form framebuffer GPU target or stable Identifier registration changed during the client frame");
        }

        if (formFramebufferPreviewElement != null)
        {
            formFramebufferPreviewElement.removeFromParent();
            formFramebufferPreviewElement = null;
        }

        formFramebufferPool.delete();
        formFramebufferPool = null;
        formFramebuffer = null;

        if (MinecraftClient.getInstance().getTextureManager().getTexture(formFramebufferRegisteredIdentifier)
            == formFramebufferRegisteredTexture
            || formFramebufferResizedIdentifier == null
            || formFramebufferResizedTexture == null
            || MinecraftClient.getInstance().getTextureManager().getTexture(formFramebufferResizedIdentifier)
                == formFramebufferResizedTexture)
        {
            fail("Form framebuffer texture-manager registration survived target close");
        }

        System.out.println("[BBS client smoke] PASS: pooled form target was reused with the same Identifier and its registration was removed when the pool closed");
        verifyStencilPickerTargetLifecycle();
    }

    private static void verifyStencilPickerTargetLifecycle()
    {
        StencilFormFramebuffer picker = new StencilFormFramebuffer();
        picker.setup();
        picker.resize(32, 24);
        picker.apply();

        if (picker.getPickColorView() == null || picker.getPickWidth() != 32 || picker.getPickHeight() != 24)
        {
            fail("Stencil picker did not allocate color/depth device targets at the requested size");
        }

        picker.pick(0, 0);

        if (picker.hasPicked() || picker.getIndex() != 0)
        {
            fail("Cleared stencil picking target did not read back the empty index");
        }

        picker.resize(64, 40);
        picker.apply();

        if (picker.getPickWidth() != 64 || picker.getPickHeight() != 40)
        {
            fail("Stencil picker did not recreate its device attachments on resize");
        }

        picker.pick(0, 0);
        picker.close();

        if (picker.getPickColorView() != null || picker.getPickWidth() != -1 || picker.getPickHeight() != -1)
        {
            fail("Stencil picker close did not release target views and dimensions");
        }

        System.out.println("[BBS client smoke] PASS: stencil picker device targets allocate, clear/read empty index, resize, and release (GL readback path)");
    }

    private static void setupWaveformScenario()
    {
        try
        {
            UIDashboard dashboard = BBSModClient.getDashboard();
            dashboard.finishBuilding();
            waveformPanel = dashboard.getPanel(UIAudioEditorPanel.class);

            if (waveformPanel == null)
            {
                fail("Audio editor panel was not registered");
            }

            dashboard.setPanel(waveformPanel);
            waveformPanel.pickData(Link.assets("sounds/render_complete.ogg").toString());

            if (!waveformPanel.audioEditor.isEditing() || waveformPanel.landing.isVisible() || !waveformPanel.editor.isVisible())
            {
                fail("Could not open the bundled OGG in the visible audio editor tab");
            }

            waveformPanel.audioEditor.getColorCodes().add(new ColorCode(0.1F, 0.55F, 0xffffa726));
            waveformPanel.audioEditor.getColorCodes().add(new ColorCode(0.7F, 1.25F, 0xff42d392));

            List<ColorCode> cues = waveformPanel.audioEditor.getColorCodes();

            if (cues.size() != 2 || cues.get(0).start != 0.1F || cues.get(0).end != 0.55F
                || cues.get(0).color != 0xffffa726 || cues.get(1).start != 0.7F || cues.get(1).end != 1.25F
                || cues.get(1).color != 0xff42d392)
            {
                fail("Could not prepare the exact two-cue waveform fixture");
            }

            System.out.println("[BBS client smoke] Opened audio editor with bundled OGG waveform and cue fixtures: "
                + "[0.10s, 0.55s] #FFA726, [0.70s, 1.25s] #42D392");
        }
        catch (Throwable e)
        {
            e.printStackTrace();
            fail("Could not prepare waveform/color-cue client scenario: " + e);
        }
    }

    private static void checkModelPreviewScreenshot(BufferedImage image)
    {
        var area = modelPreviewPanel.renderer.area;
        var menu = UIScreen.getCurrentMenu();

        if (menu == null || menu.width <= 0 || menu.height <= 0)
        {
            fail("Model preview viewport has no live UI coordinate space");
        }

        float scaleX = image.getWidth() / (float) menu.width;
        float scaleY = image.getHeight() / (float) menu.height;
        int x1 = Math.max(0, Math.round(area.x * scaleX));
        int y1 = Math.max(0, Math.round(area.y * scaleY));
        int x2 = Math.min(image.getWidth(), Math.round(area.ex() * scaleX));
        int y2 = Math.min(image.getHeight(), Math.round(area.ey() * scaleY));
        int renderedModelPixels = 0;

        for (int y = y1; y < y2; y += 2)
        {
            for (int x = x1; x < x2; x += 2)
            {
                int rgb = image.getRGB(x, y);
                int red = (rgb >> 16) & 0xff;
                int green = (rgb >> 8) & 0xff;
                int blue = rgb & 0xff;
                int brightest = Math.max(red, Math.max(green, blue));
                int darkest = Math.min(red, Math.min(green, blue));

                if (brightest >= 72 && brightest - darkest >= 20)
                {
                    renderedModelPixels++;
                }
            }
        }

        if (renderedModelPixels < 100)
        {
            fail("Model preview viewport has no visible model pixels; sampled colorful pixels=" + renderedModelPixels
                + " in area " + x1 + "," + y1 + ".." + x2 + "," + y2);
        }

        System.out.println("[BBS client smoke] PASS: model preview viewport contains " + renderedModelPixels
            + " colorful samples in the loaded model area");
    }

    private static void setupParticlePreviewScenario()
    {
        UIDashboard dashboard = BBSModClient.getDashboard();
        dashboard.finishBuilding();

        particlePreviewList = new UIVanillaParticleList((ignored) -> {});
        particlePreviewList.setList(PARTICLE_PREVIEW_SAMPLES);
        particlePreviewOverlay = new UIOverlayPanel(UIKeys.SNOWSTORM_PANELS_PARTICLE);
        particlePreviewOverlay.content.add(particlePreviewList.relative(particlePreviewOverlay.content).w(1F).h(1F));

        if (UIScreen.getCurrentMenu() == null)
        {
            fail("No BBS screen is available for the vanilla particle preview fixture");
        }

        UIOverlay.addOverlay(UIScreen.getCurrentMenu().context, particlePreviewOverlay, 260, 180);
        System.out.println("[BBS client smoke] Opened vanilla particle preview list with five sprite-backed examples");
    }

    private static void setupModelPreviewScenario()
    {
        try
        {
            UIDashboard dashboard = BBSModClient.getDashboard();
            dashboard.finishBuilding();
            modelPreviewPanel = dashboard.getPanel(UIModelEditorPanel.class);

            if (modelPreviewPanel == null)
            {
                fail("Model editor panel was not registered");
            }

            dashboard.setPanel(modelPreviewPanel);
            /* Use a viewport width that remains useful at CI's small GUI scale, regardless of split sizes
             * remembered by a prior local editor session. */
            modelPreviewPanel.splitter.setValue(220);
            modelPreviewPanel.uvSplitter.setValue(160);
            modelPreviewPanel.pickData("player/steve");
            System.out.println("[BBS client smoke] Opened model editor tab for bundled player/steve; waiting for model preview bind");
        }
        catch (Throwable e)
        {
            e.printStackTrace();
            fail("Could not prepare model-preview client scenario: " + e);
        }
    }

    private static void setupActorToggleScenario()
    {
        try
        {
            UIDashboard dashboard = BBSModClient.getDashboard();
            dashboard.finishBuilding();
            actorTogglePanel = dashboard.getPanel(UIFilmPanel.class);

            if (actorTogglePanel == null)
            {
                fail("Film dashboard panel was not registered");
            }

            Film film = new Film();
            Replay first = film.replays.addReplay();
            first.label.set("CI actor A");
            first.actor.set(true);
            first.actorPickup.set(false);
            first.looping.set(24);
            Replay second = film.replays.addReplay();
            second.label.set("CI actor B");
            second.actor.set(false);
            second.actorPickup.set(true);
            actorToggleReplays = List.of(first, second);

            IdleClip firstClip = new IdleClip();
            firstClip.tick.set(10);
            firstClip.duration.set(20);
            film.camera.addClip(firstClip);
            IdleClip secondClip = new IdleClip();
            secondClip.tick.set(50);
            secondClip.duration.set(30);
            film.camera.addClip(secondClip);

            actorTogglePanel.fill(film);
            /* A real film editor batches edits to its server. This standalone UI fixture has no
             * server connection, so suppress only the undo/sync pump while exercising the control. */
            var undoHandler = UIFilmPanel.class.getDeclaredField("undoHandler");
            undoHandler.setAccessible(true);
            undoHandler.set(actorTogglePanel, null);
            /* The synthetic CI profile has no in-world player; skip only the distance warning
             * that UIFilmPanel emits after a real user opens a film inside a world. */
            var entered = UIFilmPanel.class.getDeclaredField("entered");
            entered.setAccessible(true);
            entered.setBoolean(actorTogglePanel, false);
            dashboard.setPanel(actorTogglePanel);
            actorTogglePanel.showPanel(actorTogglePanel.replayEditor);
            List<ReplayListEntry> entries = actorTogglePanel.replayEditor.replaysList.replays.getList().stream()
                .filter((entry) -> entry.isReplay() && actorToggleReplays.contains(entry.replay))
                .toList();

            if (entries.size() != actorToggleReplays.size())
            {
                fail("Replay list did not build both actor-toggle test rows");
            }

            var replayRows = actorTogglePanel.replayEditor.replaysList.replays;
            replayRows.selection.setAll(entries);
            var fireSelection = replayRows.getClass().getDeclaredMethod("fireSelectionCallback");
            fireSelection.setAccessible(true);
            fireSelection.invoke(replayRows);

            if (!replayRows.getSelectedReplays().containsAll(actorToggleReplays)
                || replayRows.getSelectedReplays().size() != actorToggleReplays.size())
            {
                fail("Could not select both actor-toggle replay rows without collapsing the group");
            }

            System.out.println("[BBS client smoke] Opened replay editor with two selected replay rows (actor on/off); selection callback dispatched");
        }
        catch (Throwable e)
        {
            fail("Could not prepare replay-list actor-toggle scenario: " + e);
        }
    }

    private static void verifyActorToggleInteraction()
    {
        try
        {
            var panel = actorTogglePanel.replayEditor.replaysList;

            if (!panel.replays.getSelectedReplays().containsAll(actorToggleReplays)
                || panel.replays.getSelectedReplays().size() != actorToggleReplays.size())
            {
                fail("Both actor-toggle test replays are not selected in the replay list");
            }

            if (!panel.actor.isEnabled() || !panel.actor.getValue() || !actorToggleReplays.get(0).actor.get()
                || actorToggleReplays.get(1).actor.get())
            {
                fail("Actor toggle did not initialize from the first selected replay");
            }

            var click = UIClickable.class.getDeclaredMethod("clickItselfWithoutContext", int.class);
            click.setAccessible(true);
            click.invoke(panel.actor, 0);

            if (panel.actor.getValue() || actorToggleReplays.stream().anyMatch((replay) -> replay.actor.get()))
            {
                fail("Turning the actor toggle off did not update every selected replay");
            }

            click.invoke(panel.actor, 0);

            if (!panel.actor.getValue() || actorToggleReplays.stream().anyMatch((replay) -> !replay.actor.get()))
            {
                fail("Turning the actor toggle on did not restore every selected replay state");
            }

            if (actorTogglePanel.replayEditor.replayProperties.actorPickup == null)
            {
                fail("Replay actor-pickup property was lost while moving the actor toggle");
            }

            /* Exercise the replay-properties controls through their actual UI callbacks as well as
             * the relocated actor toggle. The test selection contains two distinct rows, so both
             * edits must fan out to both models. */
            var properties = actorTogglePanel.replayEditor.replayProperties;
            click.invoke(properties.enabled, 0);

            if (actorToggleReplays.stream().anyMatch((replay) -> replay.enabled.get()))
            {
                fail("Disabling replay properties did not update every selected replay");
            }

            click.invoke(properties.enabled, 0);

            if (actorToggleReplays.stream().anyMatch((replay) -> !replay.enabled.get()))
            {
                fail("Enabling replay properties did not restore every selected replay");
            }

            properties.label.callback.accept("CI renamed replay");

            if (actorToggleReplays.stream().anyMatch((replay) -> !replay.label.get().equals("CI renamed replay")))
            {
                fail("Renaming through replay properties did not update every selected replay");
            }

            int replayCount = actorTogglePanel.getData().replays.getList().size();
            panel.replays.dupeReplay();

            if (actorTogglePanel.getData().replays.getList().size() != replayCount + actorToggleReplays.size())
            {
                fail("Duplicating the replay-list selection did not create one copy per selected replay");
            }

            List<Replay> copies = actorTogglePanel.getData().replays.getList().stream()
                .filter((candidate) -> actorToggleReplays.stream().noneMatch((original) -> original == candidate))
                .toList();

            if (copies.size() != actorToggleReplays.size())
            {
                fail("Replay duplicate selection did not produce exactly two new model instances");
            }

            for (Replay replay : actorToggleReplays)
            {
                boolean matchingCopy = copies.stream().anyMatch((copy) -> copy != replay
                    && !copy.getId().equals(replay.getId())
                    && copy.label.get().equals(replay.label.get()));

                if (!matchingCopy)
                {
                    fail("Replay duplicate did not preserve edited content with a distinct stable identity");
                }
            }

            UIClips timeline = actorTogglePanel.cameraEditor.clips;
            var selectAllClips = UIClips.class.getDeclaredMethod("selectAll");
            selectAllClips.setAccessible(true);
            selectAllClips.invoke(timeline);

            if (timeline.getClipsFromSelection().size() != 2)
            {
                fail("Camera timeline select-all control did not select both fixture clips");
            }

            var timelineArea = timeline.getXAxis().area;
            int timelineX = timelineArea.x;
            int timelineY = timelineArea.y;
            int timelineW = timelineArea.w;
            int timelineH = timelineArea.h;
            timelineArea.set(13, 7, 200, 120);
            timeline.getXAxis().set(40D, 2D);
            double tickAtCursorBeforeZoom = timeline.getXAxis().from(163);
            timeline.getXAxis().zoomAnchor(0.75F, 0.5D);
            double tickAtCursorAfterZoom = timeline.getXAxis().from(163);
            timelineArea.set(timelineX, timelineY, timelineW, timelineH);

            if (Math.abs(timeline.getXAxis().getZoom() - 2.5D) > 1.0e-6D
                || Math.abs(tickAtCursorBeforeZoom - tickAtCursorAfterZoom) > 1.0e-6D)
            {
                fail("Film editor horizontal timeline zoom did not preserve the tick under the cursor");
            }

            timeline.setSelection(List.of(0, 1));

            if (timeline.getClipsFromSelection().size() != 2)
            {
                fail("Camera timeline could not retain a two-clip selection");
            }

            var copyClips = UIClips.class.getDeclaredMethod("copyClips");
            copyClips.setAccessible(true);
            MapType clipboard = (MapType) copyClips.invoke(timeline);
            var pasteClips = UIClips.class.getDeclaredMethod("pasteClips", MapType.class, int.class);
            pasteClips.setAccessible(true);
            pasteClips.invoke(timeline, clipboard, 100);
            List<Clip> pastedClips = timeline.getClipsFromSelection();

            if (pastedClips.size() != 2 || actorTogglePanel.getData().camera.get().size() != 4)
            {
                fail("Pasting a multi-clip selection did not create and select exactly two camera clips");
            }

            pastedClips.sort(java.util.Comparator.comparingInt((clip) -> clip.tick.get()));

            if (pastedClips.get(0).tick.get() != 100 || pastedClips.get(0).duration.get() != 20
                || pastedClips.get(1).tick.get() != 140 || pastedClips.get(1).duration.get() != 30)
            {
                fail("Multi-clip timeline paste did not preserve relative timing and durations");
            }

            Replay loopReplay = actorToggleReplays.get(0);
            loopReplay.looping.set(12);
            actorTogglePanel.setCursor(12);
            actorTogglePanel.togglePlayback();

            if (!actorTogglePanel.isRunning())
            {
                fail("Film editor playback control did not start the runner");
            }

            actorTogglePanel.getRunner().update();

            if (!actorTogglePanel.isRunning() || actorTogglePanel.getRunner().ticks != 13
                || loopReplay.getTick(actorTogglePanel.getRunner().ticks) != 1)
            {
                fail("Client runner playback did not advance and wrap the enabled replay's loop tick");
            }

            actorTogglePanel.togglePlayback();

            if (actorTogglePanel.isRunning())
            {
                fail("Film editor playback control did not pause the runner");
            }

            actorTogglePanel.replayEditor.setReplay(loopReplay);
            var keyframeEditor = actorTogglePanel.replayEditor.keyframeEditor;

            if (keyframeEditor == null)
            {
                fail("Selecting a replay did not open its real keyframe editor");
            }

            keyframeEditor.setChannel(loopReplay.keyframes.x, 0xff66cc);
            var keyframeGraph = keyframeEditor.view.getGraph();
            var positionSheet = keyframeGraph.getFirstTrackSheet();
            var authoredKey = keyframeGraph.addKeyframe(positionSheet, 21F, 1.25D);
            keyframeGraph.selectKeyframe(authoredKey);

            if (keyframeEditor.editor == null || keyframeEditor.editor.getKeyframe() != authoredKey)
            {
                fail("Selecting a replay position keyframe did not open its real property editor");
            }

            authoredKey.setValue(2.5D, true);

            if (loopReplay.keyframes.x.get(0).getTick() != 21F || loopReplay.keyframes.x.get(0).getValue() != 2.5D)
            {
                fail("Editing the selected position keyframe did not update the replay track");
            }

            var keyframeArea = keyframeEditor.view.getXAxis().area;
            int keyframeX = keyframeArea.x;
            int keyframeY = keyframeArea.y;
            int keyframeW = keyframeArea.w;
            int keyframeH = keyframeArea.h;
            keyframeArea.set(13, 7, 200, 120);
            keyframeEditor.view.getXAxis().set(40D, 2D);
            double keyTickBeforeZoom = keyframeEditor.view.getXAxis().from(163);
            keyframeEditor.view.getXAxis().zoomAnchor(0.75F, 0.5D);
            double keyTickAfterZoom = keyframeEditor.view.getXAxis().from(163);
            keyframeArea.set(keyframeX, keyframeY, keyframeW, keyframeH);

            if (Math.abs(keyframeEditor.view.getXAxis().getZoom() - 2.5D) > 1.0e-6D
                || Math.abs(keyTickBeforeZoom - keyTickAfterZoom) > 1.0e-6D)
            {
                fail("Keyframe timeline horizontal zoom did not preserve the tick under the cursor");
            }

            keyframeEditor.view.editSheet(positionSheet);
            keyframeArea.set(13, 7, 200, 120);
            var valueGraph = keyframeEditor.view.getGraph();
            var yAxisField = valueGraph.getClass().getDeclaredField("yAxis");
            yAxisField.setAccessible(true);
            var valueAxis = (mchorse.bbs_mod.ui.utils.Scale) yAxisField.get(valueGraph);
            valueAxis.set(40D, 2D);
            valueAxis.anchor(0.5F);
            int valueCursorY = valueAxis.area.y(0.75F);
            double keyValueBeforeZoom = valueAxis.from(valueCursorY);
            valueAxis.zoomAnchor(0.75F, 0.5D);
            double keyValueAfterZoom = valueAxis.from(valueCursorY);

            if (Math.abs(valueAxis.getZoom() - 2.5D) > 1.0e-6D
                || Math.abs(keyValueBeforeZoom - keyValueAfterZoom) > 1.0e-6D)
            {
                fail("Keyframe value-axis zoom did not preserve the value under the cursor: before="
                    + keyValueBeforeZoom + ", after=" + keyValueAfterZoom + ", zoom=" + valueAxis.getZoom()
                    + ", shift=" + valueAxis.getShift());
            }
            keyframeArea.set(keyframeX, keyframeY, keyframeW, keyframeH);

            Path saveFolder = Files.createTempDirectory("bbs-f2-film-reopen-");

            try
            {
                FilmManager store = new FilmManager(saveFolder::toFile);
                Film liveFilm = actorTogglePanel.getData();
                List<String> replayIds = liveFilm.replays.getList().stream().map(Replay::getId).toList();
                String replayId = actorToggleReplays.get(0).getId();

                if (!store.save("ci-film", liveFilm.toData().asMap()))
                {
                    fail("FilmManager could not persist the edited CI film to its compressed file");
                }

                Film reopened = new FilmManager(saveFolder::toFile).load("ci-film");
                actorToggleReopenedFilm = reopened;
                Replay reopenedReplay = reopened == null ? null : reopened.replays.getById(replayId);
                List<Clip> reopenedClips = reopened == null ? List.of() : reopened.camera.get().stream()
                    .sorted(java.util.Comparator.comparingInt((clip) -> clip.tick.get())).toList();

                if (reopened == null || reopenedReplay == null || !reopenedReplay.label.get().equals("CI renamed replay")
                    || !reopenedReplay.actor.get() || !reopenedReplay.enabled.get() || reopenedReplay.looping.get() != 12
                    || !reopened.replays.getList().stream().map(Replay::getId).toList().equals(replayIds)
                    || reopenedReplay.keyframes.x.getKeyframes().size() != 1
                    || reopenedReplay.keyframes.x.get(0).getTick() != 21F
                    || reopenedReplay.keyframes.x.get(0).getValue() != 2.5D
                    || reopenedClips.size() != 4 || reopened.camera.calculateDuration() != 170
                    || reopenedClips.get(2).tick.get() != 100 || reopenedClips.get(2).duration.get() != 20
                    || reopenedClips.get(3).tick.get() != 140 || reopenedClips.get(3).duration.get() != 30)
                {
                    fail("Reloading the saved film lost replay edits, stable IDs, loop state or copied camera clips");
                }

                /* Refill the actual editor panel from the freshly loaded model, as the film manager's
                 * open action does, and rebuild its replay/keyframe UI rather than stopping at a DTO check. */
                actorTogglePanel.fill(reopened);
                var reopenedEntered = UIFilmPanel.class.getDeclaredField("entered");
                reopenedEntered.setAccessible(true);
                reopenedEntered.setBoolean(actorTogglePanel, false);
                actorTogglePanel.replayEditor.setReplay(reopenedReplay);
                var restoredKeyframeEditor = actorTogglePanel.replayEditor.keyframeEditor;
                var restoredKeyframe = reopenedReplay.keyframes.x.get(0);

                if (actorTogglePanel.getData() != reopened || restoredKeyframeEditor == null
                    || restoredKeyframeEditor.view.getGraph().getFirstTrackSheet() == null)
                {
                    fail("Reopening the saved film in the real editor did not restore its replay/keyframe timeline");
                }

                restoredKeyframeEditor.view.getGraph().selectKeyframe(restoredKeyframe);

                if (restoredKeyframeEditor.editor == null || restoredKeyframeEditor.editor.getKeyframe() != restoredKeyframe)
                {
                    fail("The restored keyframe could not reopen its real property editor for visual evidence");
                }
            }
            finally
            {
                try (var paths = Files.walk(saveFolder))
                {
                    for (Path path : paths.sorted(Comparator.reverseOrder()).toList())
                    {
                        Files.deleteIfExists(path);
                    }
                }
            }

            actorToggleUiLifecycleStage = 1;
            actorToggleUiStageTick = ticks;
            MinecraftClient.getInstance().setScreen(null);
            System.out.println("[BBS client smoke] Closed the BBS UI after saving and reloading the edited film; actual dashboard reopen is next");
            System.out.println("[BBS client smoke] PASS: replay multi-select controls; two-clip group copy/paste; film/keyframe timeline zoom anchors; real replay keyframe editor create/select/edit; runner play/pause and loop; compressed save/reopen retains replay IDs, edits, keyframes and camera timeline");
        }
        catch (Throwable e)
        {
            fail("Replay-list actor-toggle interaction failed: " + e);
        }
    }

    private static void fail(String message)
    {
        System.err.println("[BBS client smoke] FAIL: " + message);
        System.exit(1);
    }
}
