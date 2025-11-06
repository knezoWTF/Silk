package cc.silk.utils.render.nanovg;

import com.mojang.blaze3d.systems.RenderSystem;
import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;

import static org.lwjgl.nanovg.NanoVG.*;
import static org.lwjgl.nanovg.NanoVGGL3.*;

@UtilityClass
public class NanoVGRenderer {
    // VG is created lazily inside init() to avoid class-load failures when GL isn't ready
    private static long VG = 0L;
    public static final NVGPaint NVG_PAINT = NVGPaint.create();
    public static final NVGColor NVG_COLOR = NVGColor.create();

    private static boolean frameStarted = false;
    private static int regularFont = -1;
    private static int boldFont = -1;
    private static int jetbrainsFont = -1;
    private static int poppinsFont = -1;
    private static int monacoFont = -1;
    private static int iconFont = -1;

    private static boolean initialized = false;

    /**
     * Safe initialization: creates NanoVG context lazily and loads fonts.
     * This method is defensive and will not throw if OpenGL/context isn't ready.
     */
    public static synchronized void init() {
        if (initialized) return;

        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc == null || mc.getWindow() == null) {
                System.err.println("[NanoVG] Skipping init: Minecraft or window not ready");
                return;
            }

            // Basic GL context sanity check (defensive)
            try {
                String glVer = GL11.glGetString(GL11.GL_VERSION);
                if (glVer == null || glVer.isEmpty()) {
                    System.err.println("[NanoVG] Skipping init: GL_VERSION string not available");
                    return;
                }
            } catch (Throwable t) {
                System.err.println("[NanoVG] Skipping init: unable to query GL_VERSION");
                return;
            }

            // Try to create NanoVG context (may fail on some renderers; handle gracefully)
            try {
                VG = nvgCreate(NVG_ANTIALIAS | NVG_STENCIL_STROKES);
            } catch (Throwable t) {
                VG = 0L;
            }

            if (VG == 0L) {
                System.err.println("[NanoVG] Failed to create NanoVG context (VG == 0), skipping NanoVG usage");
                initialized = false;
                return;
            }

            System.out.println("[NanoVG] Created NanoVG context");
            loadFonts();
            initialized = true;
            System.out.println("[NanoVG] Initialized successfully");
        } catch (Throwable e) {
            System.err.println("[NanoVG] Initialization error: " + e.getMessage());
            e.printStackTrace();
            initialized = false;
            VG = 0L;
        }
    }

    private static void loadFonts() {
        try {
            regularFont = loadFont("inter", "silk/fonts/Inter.ttf");
            boldFont = loadFont("inter-bold", "silk/fonts/Inter.ttf");
            jetbrainsFont = loadFont("jetbrains", "silk/fonts/JetbrainsMono.ttf");
            poppinsFont = loadFont("poppins", "silk/fonts/Poppins-Medium.ttf");
            monacoFont = loadFont("monaco", "silk/fonts/monaco.ttf");

            try {
                iconFont = loadFont("fa-solid", "silk/fonts/font awesome 7 freesolid900.otf");
                System.out.println("[NanoVG] Font Awesome Solid loaded (ID: " + iconFont + ")");
            } catch (Exception ignored) {
                iconFont = regularFont;
            }
        } catch (Throwable t) {
            System.err.println("[NanoVG] Error loading fonts: " + t.getMessage());
            regularFont = boldFont = 0;
        }
    }

    private static int loadFont(String name, String path) {
        try {
            InputStream is = getResourceStream(path);
            if (is == null) {
                System.err.println("[NanoVG] Font resource not found: " + path);
                return -1;
            }

            ByteBuffer buffer = readToBuffer(is);
            int font = nvgCreateFontMem(VG, name, buffer, false);
            if (font == -1) {
                MemoryUtil.memFree(buffer);
                System.err.println("[NanoVG] Failed to create font: " + name);
                return -1;
            }

            is.close();
            return font;
        } catch (Throwable t) {
            System.err.println("[NanoVG] Error loading font " + name + ": " + t.getMessage());
            return -1;
        }
    }

    /**
     * Begin a NanoVG frame. Safe to call even if NanoVG failed to initialize.
     * Returns true if a frame was actually started and drawing may proceed.
     */
    public static synchronized boolean beginFrame() {
        if (frameStarted) return false;

        try {
            if (!initialized) init();
            if (!initialized || VG == 0L) return false;

            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc == null || mc.getWindow() == null) return false;

            // Some mods change framebuffer/window; check framebuffer sizes
            final float scaleFactor = (float) mc.getWindow().getScaleFactor();
            int fbWidth = mc.getWindow().getFramebufferWidth();
            int fbHeight = mc.getWindow().getFramebufferHeight();

            if (fbWidth <= 0 || fbHeight <= 0 || scaleFactor <= 0) return false;

            // Defensive GL state reset - wrap in try so that render-mods won't break us
            try {
                RenderSystem.glBindVertexArray(0);
                RenderSystem.disableDepthTest();
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.disableCull();
                RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            } catch (Throwable ignored) {
            }

            // Begin NVG frame (wrap in try to avoid throwing)
            try {
                nvgBeginFrame(VG, fbWidth / scaleFactor, fbHeight / scaleFactor, scaleFactor);
                frameStarted = true;
                return true;
            } catch (Throwable t) {
                frameStarted = false;
                System.err.println("[NanoVG] nvgBeginFrame failed: " + t.getMessage());
                return false;
            }
        } catch (Throwable e) {
            frameStarted = false;
            return false;
        }
    }

    /**
     * End the current NanoVG frame. Safe no-op if a frame wasn't started.
     */
    public static synchronized void endFrame() {
        if (!frameStarted) return;

        try {
            try {
                nvgEndFrame(VG);
            } catch (Throwable t) {
                // swallow - we want to be defensive
            }
        } finally {
            frameStarted = false;
        }

        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.getFramebuffer() != null) {
                mc.getFramebuffer().beginWrite(true);
            }

            // Restore some reasonable GL state
            try {
                RenderSystem.glBindVertexArray(0);
                RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(515);
                RenderSystem.enableCull();
                RenderSystem.disableScissor();
                RenderSystem.resetTextureMatrix();
                RenderSystem.colorMask(true, true, true, true);
                RenderSystem.depthMask(true);
                RenderSystem.setShaderTexture(0, 0);
            } catch (Throwable ignored) {
            }

            if (mc != null && mc.getWindow() != null) {
                try {
                    GL11.glViewport(0, 0, mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight());
                } catch (Throwable ignored) {
                }
            }

            // clear GL errors that might have accumulated
            while (true) {
                int err = GL11.glGetError();
                if (err == GL11.GL_NO_ERROR) break;
            }
        } catch (Throwable ignored) {
        }
    }

    /* ---------- Drawing helpers (all defensive) ---------- */

    public static void drawRoundedRect(float x, float y, float width, float height, float radius, java.awt.Color color) {
        if (!frameStarted) return;
        try {
            applyColor(color);
            nvgBeginPath(VG);
            nvgFillColor(VG, NVG_COLOR);
            nvgRoundedRect(VG, x, y, width, height, radius);
            nvgFill(VG);
            nvgClosePath(VG);
        } catch (Throwable ignored) {
        }
    }

    public static void drawRoundedRectOutline(float x, float y, float width, float height, float radius, float strokeWidth, java.awt.Color color) {
        if (!frameStarted) return;
        try {
            applyColor(color);
            nvgBeginPath(VG);
            nvgStrokeColor(VG, NVG_COLOR);
            nvgStrokeWidth(VG, strokeWidth);
            nvgRoundedRect(VG, x, y, width, height, radius);
            nvgStroke(VG);
            nvgClosePath(VG);
        } catch (Throwable ignored) {
        }
    }

    public static void drawRoundedRectGradient(float x, float y, float width, float height, float radius, java.awt.Color colorTop, java.awt.Color colorBottom) {
        if (!frameStarted) return;
        try {
            NVGColor color1 = NVGColor.create();
            NVGColor color2 = NVGColor.create();
            applyColor(colorTop, color1);
            applyColor(colorBottom, color2);

            nvgLinearGradient(VG, x, y, x, y + height, color1, color2, NVG_PAINT);

            nvgBeginPath(VG);
            nvgFillPaint(VG, NVG_PAINT);
            nvgRoundedRect(VG, x, y, width, height, radius);
            nvgFill(VG);
            nvgClosePath(VG);
        } catch (Throwable ignored) {
        }
    }

    public static void drawCircle(float x, float y, float radius, java.awt.Color color) {
        if (!frameStarted) return;
        try {
            applyColor(color);
            nvgBeginPath(VG);
            nvgFillColor(VG, NVG_COLOR);
            nvgCircle(VG, x, y, radius);
            nvgFill(VG);
            nvgClosePath(VG);
        } catch (Throwable ignored) {
        }
    }

    public static void drawRect(float x, float y, float width, float height, java.awt.Color color) {
        if (!frameStarted) return;
        try {
            applyColor(color);
            nvgBeginPath(VG);
            nvgFillColor(VG, NVG_COLOR);
            nvgRect(VG, x, y, width, height);
            nvgFill(VG);
            nvgClosePath(VG);
        } catch (Throwable ignored) {
        }
    }

    public static void drawLine(float x1, float y1, float x2, float y2, float strokeWidth, java.awt.Color color) {
        if (!frameStarted) return;
        try {
            applyColor(color);
            nvgBeginPath(VG);
            nvgMoveTo(VG, x1, y1);
            nvgLineTo(VG, x2, y2);
            nvgStrokeColor(VG, NVG_COLOR);
            nvgStrokeWidth(VG, strokeWidth);
            nvgStroke(VG);
            nvgClosePath(VG);
        } catch (Throwable ignored) {
        }
    }

    public static void drawText(String text, float x, float y, float size, java.awt.Color color) {
        drawTextWithFont(text, x, y, size, color, regularFont);
    }

    public static void drawTextWithFont(String text, float x, float y, float size, java.awt.Color color, int fontId) {
        if (!frameStarted) return;
        try {
            applyColor(color);
            nvgFontFaceId(VG, fontId);
            nvgFontSize(VG, size);
            nvgTextAlign(VG, NVG_ALIGN_LEFT | NVG_ALIGN_TOP);
            nvgFillColor(VG, NVG_COLOR);
            nvgText(VG, x, y, text);
        } catch (Throwable ignored) {
        }
    }

    public static void drawIcon(String icon, float x, float y, float size, java.awt.Color color) {
        drawTextWithFont(icon, x, y, size, color, iconFont > 0 ? iconFont : regularFont);
    }

    public static float getTextWidth(String text, float size) {
        return getTextWidthWithFont(text, size, regularFont);
    }

    public static float getTextWidthWithFont(String text, float size, int fontId) {
        try {
            if (!initialized) init();
            if (VG == 0L) return 0f;

            float[] bounds = new float[4];
            nvgFontFaceId(VG, fontId);
            nvgFontSize(VG, size);
            nvgTextBounds(VG, 0, 0, text, bounds);
            return bounds[2] - bounds[0];
        } catch (Throwable t) {
            return 0f;
        }
    }

    public static float getTextHeight(float size) {
        return size;
    }

    public static int loadImage(String path) {
        try {
            if (!initialized) init();
            if (VG == 0L) return -1;

            InputStream is = getResourceStream(path);
            if (is == null) {
                System.err.println("[NanoVG] Image not found: " + path);
                return -1;
            }

            ByteBuffer buffer = readToBuffer(is);
            int image = nvgCreateImageMem(VG, NVG_IMAGE_GENERATE_MIPMAPS, buffer);
            if (image == -1) {
                System.err.println("[NanoVG] Failed to create image: " + path);
                return -1;
            }

            is.close();
            return image;
        } catch (Throwable t) {
            System.err.println("[NanoVG] Error loading image: " + t.getMessage());
            return -1;
        }
    }

    public static void drawImage(int imageId, float x, float y, float width, float height, java.awt.Color tint) {
        if (!frameStarted || imageId == -1) return;
        try {
            nvgImagePattern(VG, x, y, width, height, 0, imageId, tint.getAlpha() / 255f, NVG_PAINT);

            nvgBeginPath(VG);
            nvgRect(VG, x, y, width, height);
            nvgFillPaint(VG, NVG_PAINT);
            nvgFill(VG);
            nvgClosePath(VG);
        } catch (Throwable ignored) {
        }
    }

    /* ---------- State helpers (guarded) ---------- */

    public static void save() {
        if (!frameStarted) return;
        try { nvgSave(VG); } catch (Throwable ignored) {}
    }

    public static void restore() {
        if (!frameStarted) return;
        try { nvgRestore(VG); } catch (Throwable ignored) {}
    }

    public static void translate(float x, float y) {
        if (!frameStarted) return;
        try { nvgTranslate(VG, x, y); } catch (Throwable ignored) {}
    }

    public static void scale(float x, float y) {
        if (!frameStarted) return;
        try { nvgScale(VG, x, y); } catch (Throwable ignored) {}
    }

    public static void scissor(float x, float y, float width, float height) {
        if (!frameStarted) return;
        try { nvgScissor(VG, x, y, width, height); } catch (Throwable ignored) {}
    }

    public static void resetScissor() {
        if (!frameStarted) return;
        try { nvgResetScissor(VG); } catch (Throwable ignored) {}
    }

    public static boolean isInFrame() {
        return frameStarted;
    }

    public static int getRegularFontId() {
        return Math.max(regularFont, 0);
    }

    public static int getJetBrainsFontId() {
        return jetbrainsFont > 0 ? jetbrainsFont : Math.max(regularFont, 0);
    }

    public static int getPoppinsFontId() {
        return poppinsFont > 0 ? poppinsFont : Math.max(regularFont, 0);
    }

    public static int getMonacoFontId() {
        return monacoFont > 0 ? monacoFont : Math.max(regularFont, 0);
    }

    /**
     * Delete NanoVG context and mark uninitialized so we can try to re-init later.
     */
    public static synchronized void cleanup() {
        try {
            if (VG != 0L) {
                try { nvgDelete(VG); } catch (Throwable ignored) {}
                VG = 0L;
            }
        } finally {
            initialized = false;
            frameStarted = false;
        }
    }

    /* ---------- Internal helpers ---------- */

    private static void applyColor(java.awt.Color color) {
        applyColor(color, NVG_COLOR);
    }

    private static void applyColor(java.awt.Color color, NVGColor nvgColor) {
        try {
            nvgRGBAf(
                    color.getRed() / 255f,
                    color.getGreen() / 255f,
                    color.getBlue() / 255f,
                    color.getAlpha() / 255f,
                    nvgColor);
        } catch (Throwable ignored) {
        }
    }

    private static InputStream getResourceStream(String path) {
        InputStream is = NanoVGRenderer.class.getClassLoader().getResourceAsStream(path);
        if (is == null) is = Thread.currentThread().getContextClassLoader().getResourceAsStream(path);
        if (is == null) is = ClassLoader.getSystemResourceAsStream(path);
        if (is == null) is = NanoVGRenderer.class.getResourceAsStream("/" + path);
        return is;
    }

    private static ByteBuffer readToBuffer(InputStream is) throws Exception {
        ByteBuffer buffer = MemoryUtil.memAlloc(8192);
        var rbc = Channels.newChannel(is);

        while (rbc.read(buffer) != -1) {
            if (buffer.remaining() == 0) {
                ByteBuffer newBuffer = MemoryUtil.memAlloc(buffer.capacity() * 2);
                buffer.flip();
                newBuffer.put(buffer);
                MemoryUtil.memFree(buffer);
                buffer = newBuffer;
            }
        }

        buffer.flip();
        return buffer;
    }
}
