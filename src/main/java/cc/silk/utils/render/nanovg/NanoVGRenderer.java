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
    private static final long VG = nvgCreate(NVG_ANTIALIAS | NVG_STENCIL_STROKES);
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

    public static void init() {
        if (initialized)
            return;

        if (VG == 0) {
            throw new RuntimeException("Failed to initialize NanoVG");
        }

        System.out.println("[NanoVG] Initialized with stencil strokes");
        loadFonts();
        initialized = true;
    }

    private static void loadFonts() {
        try {
            System.out.println("[NanoVG] Attempting to load fonts...");
            regularFont = loadFont("inter", "silk/fonts/Inter.ttf");
            boldFont = loadFont("inter-bold", "silk/fonts/Inter.ttf");
            jetbrainsFont = loadFont("jetbrains", "silk/fonts/JetbrainsMono.ttf");
            poppinsFont = loadFont("poppins", "silk/fonts/Poppins-Medium.ttf");
            monacoFont = loadFont("monaco", "silk/fonts/monaco.ttf");

            try {
                iconFont = loadFont("fa-solid", "silk/fonts/font awesome 7 freesolid900.otf");
                System.out.println("[NanoVG] Font Awesome Solid loaded (ID: " + iconFont + ")");
            } catch (Exception e) {
                System.out.println("[NanoVG] Font Awesome not found, using regular font for icons");
                iconFont = regularFont;
            }

            System.out.println("[NanoVG] Fonts loaded successfully!");
        } catch (Exception e) {
            System.err.println("[NanoVG] Error loading fonts: " + e.getMessage());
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
            System.out.println("[NanoVG] Font buffer size: " + buffer.remaining() + " bytes");

            int font = nvgCreateFontMem(VG, name, buffer, false);
            if (font == -1) {
                MemoryUtil.memFree(buffer);
                System.err.println("[NanoVG] Failed to create font: " + name);
                return -1;
            }

            System.out.println("[NanoVG] Font created successfully: " + name + " (ID: " + font + ")");
            is.close();
            return font;
        } catch (Exception e) {
            System.err.println("[NanoVG] Error loading font " + name + ": " + e.getMessage());
            return -1;
        }
    }

    public static boolean beginFrame() {
        try {
            if (!initialized)
                init();

            if (frameStarted)
                return false;

            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc == null || mc.getWindow() == null)
                return false;

            final float scaleFactor = (float) mc.getWindow().getScaleFactor();
            int fbWidth = mc.getWindow().getFramebufferWidth();
            int fbHeight = mc.getWindow().getFramebufferHeight();

            if (fbWidth <= 0 || fbHeight <= 0 || scaleFactor <= 0)
                return false;

            RenderSystem.glBindVertexArray(0);
            RenderSystem.disableDepthTest();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);

            nvgBeginFrame(VG, fbWidth / scaleFactor, fbHeight / scaleFactor, scaleFactor);

            frameStarted = true;
            return true;
        } catch (Throwable e) {
            frameStarted = false;
            return false;
        }
    }

    public static void endFrame() {
        if (!frameStarted)
            return;

        try {
            nvgEndFrame(VG);
        } catch (Throwable e) {
        }

        frameStarted = false;

        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.getFramebuffer() != null) {
                mc.getFramebuffer().beginWrite(true);
            }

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

            if (mc != null && mc.getWindow() != null) {
                GL11.glViewport(0, 0, mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight());
            }

            while (GL11.glGetError() != GL11.GL_NO_ERROR)
                ;
        } catch (Throwable e) {
        }
    }

    public static void drawRoundedRect(float x, float y, float width, float height, float radius,
            java.awt.Color color) {
        applyColor(color);
        nvgBeginPath(VG);
        nvgFillColor(VG, NVG_COLOR);
        nvgRoundedRect(VG, x, y, width, height, radius);
        nvgFill(VG);
        nvgClosePath(VG);
    }

    public static void drawRoundedRectOutline(float x, float y, float width, float height, float radius,
            float strokeWidth, java.awt.Color color) {
        applyColor(color);
        nvgBeginPath(VG);
        nvgStrokeColor(VG, NVG_COLOR);
        nvgStrokeWidth(VG, strokeWidth);
        nvgRoundedRect(VG, x, y, width, height, radius);
        nvgStroke(VG);
        nvgClosePath(VG);
    }

    public static void drawRoundedRectGradient(float x, float y, float width, float height, float radius,
            java.awt.Color colorTop, java.awt.Color colorBottom) {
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
    }

    public static void drawCircle(float x, float y, float radius, java.awt.Color color) {
        applyColor(color);
        nvgBeginPath(VG);
        nvgFillColor(VG, NVG_COLOR);
        nvgCircle(VG, x, y, radius);
        nvgFill(VG);
        nvgClosePath(VG);
    }

    public static void drawRect(float x, float y, float width, float height, java.awt.Color color) {
        applyColor(color);
        nvgBeginPath(VG);
        nvgFillColor(VG, NVG_COLOR);
        nvgRect(VG, x, y, width, height);
        nvgFill(VG);
        nvgClosePath(VG);
    }

    public static void drawLine(float x1, float y1, float x2, float y2, float strokeWidth, java.awt.Color color) {
        applyColor(color);
        nvgBeginPath(VG);
        nvgMoveTo(VG, x1, y1);
        nvgLineTo(VG, x2, y2);
        nvgStrokeColor(VG, NVG_COLOR);
        nvgStrokeWidth(VG, strokeWidth);
        nvgStroke(VG);
        nvgClosePath(VG);
    }

    public static void drawText(String text, float x, float y, float size, java.awt.Color color) {
        drawTextWithFont(text, x, y, size, color, regularFont);
    }

    public static void drawTextWithFont(String text, float x, float y, float size, java.awt.Color color, int fontId) {
        if (!frameStarted)
            return;

        try {
            applyColor(color);
            nvgFontFaceId(VG, fontId);
            nvgFontSize(VG, size);
            nvgTextAlign(VG, NVG_ALIGN_LEFT | NVG_ALIGN_TOP);
            nvgFillColor(VG, NVG_COLOR);
            nvgText(VG, x, y, text);
        } catch (Throwable e) {
        }
    }

    public static void drawIcon(String icon, float x, float y, float size, java.awt.Color color) {
        drawTextWithFont(icon, x, y, size, color, iconFont > 0 ? iconFont : regularFont);
    }

    public static float getTextWidth(String text, float size) {
        return getTextWidthWithFont(text, size, regularFont);
    }

    public static float getTextWidthWithFont(String text, float size, int fontId) {
        if (!initialized)
            init();

        float[] bounds = new float[4];
        nvgFontFaceId(VG, fontId);
        nvgFontSize(VG, size);
        nvgTextBounds(VG, 0, 0, text, bounds);
        return bounds[2] - bounds[0];
    }

    public static float getTextHeight(float size) {
        return size;
    }

    public static int loadImage(String path) {
        if (!initialized)
            init();

        try {
            InputStream is = getResourceStream(path);
            if (is == null) {
                System.err.println("[NanoVG] Image not found: " + path);
                return -1;
            }

            ByteBuffer buffer = readToBuffer(is);
            System.out.println("[NanoVG] Loading image: " + path + " (buffer size: " + buffer.remaining() + " bytes)");

            int image = nvgCreateImageMem(VG, NVG_IMAGE_GENERATE_MIPMAPS, buffer);
            if (image == -1) {
                System.err.println("[NanoVG] Failed to create image: " + path);
                return -1;
            }

            System.out.println("[NanoVG] Successfully loaded image: " + path + " (ID: " + image + ")");
            is.close();
            return image;
        } catch (Exception e) {
            System.err.println("[NanoVG] Error loading image: " + path);
            return -1;
        }
    }

    public static void drawImage(int imageId, float x, float y, float width, float height, java.awt.Color tint) {
        if (!frameStarted || imageId == -1)
            return;

        try {
            nvgImagePattern(VG, x, y, width, height, 0, imageId, tint.getAlpha() / 255f, NVG_PAINT);

            nvgBeginPath(VG);
            nvgRect(VG, x, y, width, height);
            nvgFillPaint(VG, NVG_PAINT);
            nvgFill(VG);
            nvgClosePath(VG);
        } catch (Throwable e) {
        }
    }

    public static void save() {
        nvgSave(VG);
    }

    public static void restore() {
        nvgRestore(VG);
    }

    public static void translate(float x, float y) {
        nvgTranslate(VG, x, y);
    }

    public static void scale(float x, float y) {
        nvgScale(VG, x, y);
    }

    public static void scissor(float x, float y, float width, float height) {
        nvgScissor(VG, x, y, width, height);
    }

    public static void resetScissor() {
        nvgResetScissor(VG);
    }

    public static boolean isInFrame() {
        return frameStarted;
    }

    public static int getRegularFontId() {
        return regularFont > 0 ? regularFont : 0;
    }

    public static int getJetBrainsFontId() {
        return jetbrainsFont > 0 ? jetbrainsFont : regularFont;
    }

    public static int getPoppinsFontId() {
        return poppinsFont > 0 ? poppinsFont : regularFont;
    }

    public static int getMonacoFontId() {
        return monacoFont > 0 ? monacoFont : regularFont;
    }

    public static void cleanup() {
        if (VG != 0) {
            nvgDelete(VG);
        }
        initialized = false;
    }

    private static void applyColor(java.awt.Color color) {
        applyColor(color, NVG_COLOR);
    }

    private static void applyColor(java.awt.Color color, NVGColor nvgColor) {
        nvgRGBAf(
                color.getRed() / 255f,
                color.getGreen() / 255f,
                color.getBlue() / 255f,
                color.getAlpha() / 255f,
                nvgColor);
    }

    private static InputStream getResourceStream(String path) {
        InputStream is = NanoVGRenderer.class.getClassLoader().getResourceAsStream(path);
        if (is == null)
            is = Thread.currentThread().getContextClassLoader().getResourceAsStream(path);
        if (is == null)
            is = ClassLoader.getSystemResourceAsStream(path);
        if (is == null)
            is = NanoVGRenderer.class.getResourceAsStream("/" + path);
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
