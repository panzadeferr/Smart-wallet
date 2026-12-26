package uk.co.moneyhunters.scanner;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.nio.ByteBuffer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** A screen scan that the user started and approved: read what is shown while they scroll, keep offer fields only. */
public class ScanService extends Service {
    private static final long LIMIT_MS = 3 * 60 * 1000, EVERY_MS = 500;
    static volatile boolean running, leftApp;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Offer> seen = new ArrayList<>();
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private Image held;
    private TextRecognizer ocr;
    private long started;
    private boolean busy, stopping, gotPicture;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i == null || "cancel".equals(i.getAction())) { seen.clear(); finish(null); return START_NOT_STICKY; }
        if ("stop".equals(i.getAction())) { stop(); return START_NOT_STICKY; }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("scan", "Screen scan", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel("result", "Scan results", NotificationManager.IMPORTANCE_HIGH));
        if (projection != null) return START_NOT_STICKY;
        try {
            Notification n = progress("Open your offers and scroll slowly");
            if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            else startForeground(1, n);
            Intent data = i.getParcelableExtra("data");
            projection = getSystemService(MediaProjectionManager.class).getMediaProjection(i.getIntExtra("code", Activity.RESULT_CANCELED), data);
            projection.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() { stop(); }
            }, main);
            DisplayMetrics m = new DisplayMetrics();
            getSystemService(WindowManager.class).getDefaultDisplay().getRealMetrics(m);
            reader = ImageReader.newInstance(m.widthPixels, m.heightPixels, PixelFormat.RGBA_8888, 3);
            // keep only the newest frame, so the place where the scrolling stops is always read
            reader.setOnImageAvailableListener(r -> {
                Image img = r.acquireLatestImage();
                if (img == null) return;
                if (held != null) held.close();
                held = img;
            }, main);
            display = projection.createVirtualDisplay("scan", m.widthPixels, m.heightPixels, m.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, main);
        } catch (RuntimeException e) { finish("Screen capture could not start."); return START_NOT_STICKY; }
        ocr = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        running = true;
        leftApp = false;
        started = SystemClock.elapsedRealtime();
        main.postDelayed(this::tick, EVERY_MS);
        return START_NOT_STICKY;
    }

    private void tick() {
        if (stopping) return;
        if (SystemClock.elapsedRealtime() - started > LIMIT_MS) { stop(); return; }
        if (!busy && held != null) {
            Bitmap picture = null;
            try {
                // never read Smart Scanner's own screens
                if (!MainActivity.visible) picture = bitmap(held);
            } catch (RuntimeException e) { picture = null; }
            held.close();
            held = null;
            if (picture != null && !blank(picture)) read(picture);
            else if (picture != null) picture.recycle();
        }
        main.postDelayed(this::tick, EVERY_MS);
    }

    private static Bitmap bitmap(Image img) {
        Image.Plane p = img.getPlanes()[0];
        int w = img.getWidth(), h = img.getHeight(), rowWidth = p.getRowStride() / p.getPixelStride();
        Bitmap full = Bitmap.createBitmap(rowWidth, h, Bitmap.Config.ARGB_8888);
        ByteBuffer buf = p.getBuffer();
        full.copyPixelsFromBuffer(buf);
        Bitmap out = Bitmap.createBitmap(full, 0, 0, w, h);
        if (out != full) full.recycle();
        return out;
    }

    private static boolean blank(Bitmap b) {
        int first = b.getPixel(b.getWidth() / 2, b.getHeight() / 2);
        for (int x = 1; x < 20; x++) for (int y = 1; y < 20; y++)
            if (b.getPixel(b.getWidth() * x / 20, b.getHeight() * y / 20) != first) return false;
        return true;
    }

    private void read(Bitmap picture) {
        busy = true;
        gotPicture = true;
        ocr.process(InputImage.fromBitmap(picture, 0)).addOnSuccessListener(result -> {
            List<Parser.Word> words = new ArrayList<>();
            for (Text.TextBlock b : result.getTextBlocks())
                for (Text.Line l : b.getLines())
                    for (Text.Element e : l.getElements()) {
                        android.graphics.Rect r = e.getBoundingBox();
                        if (r != null) words.add(new Parser.Word(e.getText(), r.left, r.top, r.right, r.bottom));
                    }
            Parser.merge(seen, Parser.fromScreen(words, LocalDate.now()));
        }).addOnCompleteListener(task -> {
            picture.recycle();
            busy = false;
            if (stopping) save();
            else if (projection != null) getSystemService(NotificationManager.class).notify(1, progress(seen.size() + " offers found. Scroll on, then come back to Smart Scanner."));
        });
    }

    /** Ends the capture, then saves once the frame being read is done. */
    private void stop() {
        if (stopping || !running) return;
        stopping = true;
        main.removeCallbacksAndMessages(null);
        release();
        if (!busy) save();
    }

    private void save() {
        int added = 0;
        for (Offer o : seen) {
            o.sourceMethod = "SCREEN_SCAN";
            if (Store.add(this, o)) added++;
        }
        String message = !gotPicture ? "The screen was blank. That app may block screen capture."
                : seen.isEmpty() ? "No offers found on those screens."
                : added + " new to review, " + (seen.size() - added) + " already saved.";
        seen.clear();
        finish(message);
        if (MainActivity.onSaved != null) main.post(MainActivity.onSaved);
    }

    private Notification progress(String text) {
        PendingIntent cancel = PendingIntent.getService(this, 2, new Intent(this, ScanService.class).setAction("cancel"), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "scan").setSmallIcon(android.R.drawable.ic_menu_search).setContentTitle("Smart Scanner")
                .setContentText(text).setOngoing(true).setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder(null, "Stop and save", PendingIntent.getService(this, 3, new Intent(this, ScanService.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)).build())
                .addAction(new Notification.Action.Builder(null, "Cancel", cancel).build()).build();
    }

    private void finish(String message) {
        main.removeCallbacksAndMessages(null);
        if (message != null) {
            PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class).putExtra("tab", 2).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            getSystemService(NotificationManager.class).notify(2, new Notification.Builder(this, "result").setSmallIcon(android.R.drawable.ic_menu_search)
                    .setContentTitle("Scan finished").setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message))
                    .setContentIntent(open).setAutoCancel(true).build());
        }
        release();
        running = false;
        stopping = true;
        if (ocr != null) { ocr.close(); ocr = null; }
        if (projection != null) { MediaProjection p = projection; projection = null; p.stop(); }
        stopForeground(true);
        stopSelf();
    }

    private void release() {
        if (display != null) { display.release(); display = null; }
        if (held != null) { held.close(); held = null; }
        if (reader != null) { reader.setOnImageAvailableListener(null, null); reader.close(); reader = null; }
    }

    @Override public void onDestroy() { running = false; main.removeCallbacksAndMessages(null); release(); super.onDestroy(); }
}
