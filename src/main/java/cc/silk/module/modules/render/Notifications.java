package cc.silk.module.modules.render;

import cc.silk.event.impl.render.Render2DEvent;
import cc.silk.module.Category;
import cc.silk.module.Module;
import cc.silk.utils.notification.Notification;
import cc.silk.utils.notification.NotificationManager;
import cc.silk.utils.render.nanovg.NanoVGRenderer;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.util.math.MathHelper;

import java.awt.*;
import java.util.Iterator;
import java.util.List;

public class Notifications extends Module {

    private static final int NOTIFICATION_WIDTH = 160;
    private static final int NOTIFICATION_HEIGHT = 35;
    private static final int NOTIFICATION_SPACING = 5;
    private static final int MARGIN_RIGHT = 8;
    private static final int MARGIN_BOTTOM = 8;
    private static final int ICON_SIZE = 20;
    private static final int CORNER_RADIUS = 6;

    private static final Color ENABLED_COLOR = new Color(0, 255, 0);
    private static final Color DISABLED_COLOR = new Color(255, 0, 0);
    private static final Color BUFF_EXPIRED_COLOR = new Color(255, 165, 0);

    public Notifications() {
        super("Notifications", "Displays toggle and event notifications", Category.RENDER);
    }

    @EventHandler
    private void onRender2D(Render2DEvent event) {
        if (mc.player == null || mc.world == null) return;

        List<Notification> notifications = NotificationManager.getInstance().getNotifications();
        if (notifications.isEmpty()) return;

        updateNotifications(notifications);

        NanoVGRenderer.beginFrame();
        renderNotifications(event.getWidth(), event.getHeight(), notifications);
        NanoVGRenderer.endFrame();
    }

    private void updateNotifications(List<Notification> notifications) {
        Iterator<Notification> iterator = notifications.iterator();
        while (iterator.hasNext()) {
            Notification n = iterator.next();

            if (n.isExpired() && !n.isRemoving()) n.setRemoving(true);

            float target = n.isRemoving() ? 0f : 1f;
            n.setAnimationProgress(MathHelper.lerp(0.15f, n.getAnimationProgress(), target));

            if (n.isRemoving() && n.getAnimationProgress() < 0.05f) {
                iterator.remove();
            }
        }
    }

    private void renderNotifications(int screenWidth, int screenHeight, List<Notification> notifications) {
        float yOffset = 0;

        for (int i = notifications.size() - 1; i >= 0; i--) {
            Notification n = notifications.get(i);

            float progress = n.getAnimationProgress();
            if (progress <= 0f) continue;

            float x = screenWidth - NOTIFICATION_WIDTH - MARGIN_RIGHT + (1f - progress) * (NOTIFICATION_WIDTH + 20);
            float y = screenHeight - MARGIN_BOTTOM - NOTIFICATION_HEIGHT - yOffset;

            renderNotification(n, x, y, progress);

            yOffset += (NOTIFICATION_HEIGHT + NOTIFICATION_SPACING) * progress;
        }
    }

    private void renderNotification(Notification n, float x, float y, float alpha) {
        NanoVGRenderer.save();

        Color statusColor = switch (n.getType()) {
            case MODULE_ENABLED -> ENABLED_COLOR;
            case MODULE_DISABLED -> DISABLED_COLOR;
            case BUFF_EXPIRED -> BUFF_EXPIRED_COLOR;
        };

        Color bg = new Color(25, 25, 30, (int) (200 * alpha));
        NanoVGRenderer.drawRoundedRect(x, y, NOTIFICATION_WIDTH, NOTIFICATION_HEIGHT, CORNER_RADIUS, bg);

        float iconX = x + 18;
        float iconY = y + NOTIFICATION_HEIGHT / 2f;
        float radius = ICON_SIZE / 2f;

        Color iconInner = new Color(35, 35, 40, (int) (255 * alpha));
        NanoVGRenderer.drawCircle(iconX, iconY, radius, iconInner);

        Color outline = new Color(statusColor.getRed(), statusColor.getGreen(), statusColor.getBlue(),
                (int) (255 * alpha));
        NanoVGRenderer.drawCircle(iconX, iconY, radius + 1, outline);
        NanoVGRenderer.drawCircle(iconX, iconY, radius - 1, iconInner);

        int fontId = NanoVGRenderer.getRegularFontId();
        String symbol = "i";
        float textSize = 11f;
        Color textColor = new Color(255, 255, 255, (int) (255 * alpha));
        float textWidth = NanoVGRenderer.getTextWidthWithFont(symbol, textSize, fontId);
        NanoVGRenderer.drawTextWithFont(symbol, iconX - textWidth / 2f, iconY - textSize / 2f + 1,
                textSize, textColor, fontId);


        float textX = x + 35;
        Color titleColor = new Color(255, 255, 255, (int) (255 * alpha));
        NanoVGRenderer.drawTextWithFont(n.getTitle(), textX, y + 8, 11f, titleColor, fontId);

        Color messageColor = new Color(180, 180, 180, (int) (255 * alpha));
        NanoVGRenderer.drawTextWithFont(n.getMessage(), textX, y + 21, 9f, messageColor, fontId);
        float progressWidth = NOTIFICATION_WIDTH * (1f - n.getLifetimeProgress());
        if (progressWidth > 0) {
            Color barColor = new Color(statusColor.getRed(), statusColor.getGreen(), statusColor.getBlue(),
                    (int) (100 * alpha));
            NanoVGRenderer.drawRoundedRect(x, y + NOTIFICATION_HEIGHT - 3, progressWidth, 3, 1.5f, barColor);
        }

        NanoVGRenderer.restore();
    }
}
