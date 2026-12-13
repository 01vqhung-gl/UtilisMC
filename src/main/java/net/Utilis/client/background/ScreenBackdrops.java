package net.Utilis.client.background;

import net.Utilis.UtilisLog;
import net.Utilis.client.UtilisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.HashSet;
import java.util.Set;

/**
 * Runs right before a screen draws itself: prepares the main menu backdrop or blurs the world behind it.
 * Also measures the first frames after a screen opens and writes them to the Utilis log (perf lines), to find hitches.
 */
public final class ScreenBackdrops {

    private static final int MEASURED_FRAMES = 3;
    /** A repeat opening of a screen type is only logged when one of its frames is slower than this (ms). */
    private static final float SLOW_MS = 40.0f;

    private final Set<String> seen = new HashSet<String>();
    private String openName;
    private boolean openFirst;
    private int framesLeft;
    private final float[] frames = new float[MEASURED_FRAMES];
    private int frameCount;
    private long frameStart;
    private long gcStart;
    private long openNanos;
    private float initMs;

    @SubscribeEvent
    public void onGuiOpen(GuiOpenEvent event) {
        GuiScreen gui = event.getGui();
        if (gui == null) {
            framesLeft = 0;
            return;
        }
        openName = gui.getClass().getName();
        openFirst = seen.add(openName);
        framesLeft = MEASURED_FRAMES;
        frameCount = 0;
        gcStart = gcMillis();
        openNanos = System.nanoTime();
        initMs = -1.0f;
    }

    @SubscribeEvent
    public void onDrawScreenPre(GuiScreenEvent.DrawScreenEvent.Pre event) {
        Minecraft mc = Minecraft.getMinecraft();
        GuiScreen screen = event.getGui();
        if (mc.world == null) {
            MenuBackdrop.INSTANCE.prepare(mc, screen);
        } else {
            WorldBlur.INSTANCE.onScreen(mc, screen);
            WorldBlur.INSTANCE.drawDeferredChat(mc, false); // chat history stays sharp under the HUD blur
            WorldSnapshot.INSTANCE.capture(mc, screen); // after the blur, so the dirt bars show the blurred world
        }
        if (openNanos != 0L) {
            initMs = (System.nanoTime() - openNanos) / 1.0e6f;
            openNanos = 0L;
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            frameStart = framesLeft > 0 ? System.nanoTime() : 0L;
            return;
        }
        WorldBlur.INSTANCE.afterFrame(Minecraft.getMinecraft());
        if (framesLeft > 0 && frameStart != 0L) {
            frames[frameCount++] = (System.nanoTime() - frameStart) / 1.0e6f;
            if (--framesLeft == 0) {
                report();
            }
        }
    }

    private void report() {
        if (!UtilisConfig.INSTANCE.perfLog) {
            return;
        }
        float worst = 0.0f;
        for (int i = 0; i < frameCount; i++) {
            worst = Math.max(worst, frames[i]);
        }
        if (!openFirst && worst < SLOW_MS && initMs < SLOW_MS) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < frameCount; i++) {
            sb.append(i == 0 ? "" : ", ").append(String.format(java.util.Locale.ROOT, "%.1f", frames[i]));
        }
        UtilisLog.info("[perf] Screen {} ({}): opened -> first draw = {} ms (screen init and the rest of the tick); "
                        + "render time of the first {} frames = {} ms; garbage collection meanwhile = {} ms",
                openName, openFirst ? "first time" : "repeat", initMs < 0 ? "?" : String.format(java.util.Locale.ROOT, "%.1f", initMs),
                frameCount, sb.toString(), gcMillis() - gcStart);
    }

    private static long gcMillis() {
        long total = 0L;
        try {
            for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) {
                long t = b.getCollectionTime();
                if (t > 0) {
                    total += t;
                }
            }
        } catch (Throwable ignored) {
            // not available: report 0
        }
        return total;
    }
}
