package com.dxjtools;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.View;
import android.view.WindowManager;

public class OverlayService extends Service {

    private WindowManager windowManager;
    private View crosshairView;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_NOT_STICKY;

        String action = intent.getAction();

        if ("START_CROSSHAIR".equals(action)) {
            showCrosshair();
        } else if ("STOP_CROSSHAIR".equals(action)) {
            removeCrosshair();
            stopSelf();
        }

        return START_STICKY;
    }

    private void showCrosshair() {
        createNotificationChannel();
        Notification notification = new Notification.Builder(this, "dxj_overlay")
            .setContentTitle("DXJ TOOLS")
            .setContentText("Crosshair overlay aktif")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .build();
        startForeground(1, notification);

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        crosshairView = new View(this) {
            @Override
            protected void onDraw(Canvas canvas) {
                Paint paint = new Paint();
                paint.setColor(Color.RED);
                paint.setStrokeWidth(3f);
                paint.setAntiAlias(true);

                float cx = getWidth() / 2f;
                float cy = getHeight() / 2f;
                float size = 20f;

                // Draw crosshair lines
                canvas.drawLine(cx - size, cy, cx + size, cy, paint);
                canvas.drawLine(cx, cy - size, cx, cy + size, paint);

                // Center dot
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, 3f, paint);
            }
        };

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
            100, 100,
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        );

        params.gravity = android.view.Gravity.CENTER;
        windowManager.addView(crosshairView, params);
    }

    private void removeCrosshair() {
        if (windowManager != null && crosshairView != null) {
            try {
                windowManager.removeView(crosshairView);
            } catch (Exception ignored) {}
            crosshairView = null;
        }
    }

    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(
            "dxj_overlay",
            "DXJ Overlay",
            NotificationManager.IMPORTANCE_LOW
        );
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(channel);
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        removeCrosshair();
        super.onDestroy();
    }
}
