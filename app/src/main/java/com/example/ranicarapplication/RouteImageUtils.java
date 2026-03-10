package com.example.ranicarapplication;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.location.Location;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Locale;

public class RouteImageUtils {

    private static final int    OUTPUT_SIZE = 600;
    private static final int    TILE_PX     = 256;
    private static final int    MAX_TILES   = 4;
    private static final String TILE_URL    = "https://tile.openstreetmap.org/%d/%d/%d.png";
    private static final String USER_AGENT  = "RaniCarApp/1.0 (https://github.com/ranicar)";

    /**
     * Downloads real OpenStreetMap tiles for the route area, draws the GPS polyline on top,
     * and saves the result as a JPEG in the app's private files directory.
     * Returns null if tiles fail to download or if there are too few waypoints.
     */
    public static String generateAndSave(Context context, long driveId, List<Location> waypoints) {
        if (waypoints == null || waypoints.size() < 2) return null;

        // Bounding box
        double minLat = Double.MAX_VALUE, maxLat = -Double.MAX_VALUE;
        double minLng = Double.MAX_VALUE, maxLng = -Double.MAX_VALUE;
        for (Location loc : waypoints) {
            if (loc.getLatitude()  < minLat) minLat = loc.getLatitude();
            if (loc.getLatitude()  > maxLat) maxLat = loc.getLatitude();
            if (loc.getLongitude() < minLng) minLng = loc.getLongitude();
            if (loc.getLongitude() > maxLng) maxLng = loc.getLongitude();
        }

        // 20% padding
        double latPad = Math.max((maxLat - minLat) * 0.2, 0.002);
        double lngPad = Math.max((maxLng - minLng) * 0.2, 0.002);
        minLat -= latPad; maxLat += latPad;
        minLng -= lngPad; maxLng += lngPad;

        // Clamp to Web Mercator
        minLat = Math.max(minLat, -85.0511);
        maxLat = Math.min(maxLat,  85.0511);
        minLng = Math.max(minLng, -180.0);
        maxLng = Math.min(maxLng,  180.0);

        int zoom = chooseBestZoom(minLat, maxLat, minLng, maxLng);

        int tileX1 = lngToTileX(minLng, zoom);
        int tileX2 = lngToTileX(maxLng, zoom);
        int tileY1 = latToTileY(maxLat, zoom);
        int tileY2 = latToTileY(minLat, zoom);

        if (tileX1 > tileX2) { int t = tileX1; tileX1 = tileX2; tileX2 = t; }
        if (tileY1 > tileY2) { int t = tileY1; tileY1 = tileY2; tileY2 = t; }

        int tilesW     = tileX2 - tileX1 + 1;
        int tilesH     = tileY2 - tileY1 + 1;
        int compositeW = tilesW * TILE_PX;
        int compositeH = tilesH * TILE_PX;

        Bitmap composite = Bitmap.createBitmap(compositeW, compositeH, Bitmap.Config.ARGB_8888);
        Canvas canvas    = new Canvas(composite);
        canvas.drawColor(Color.parseColor("#e8e0d8")); // OSM beige fallback

        // Download and stitch tiles — track how many loaded
        int tilesLoaded = 0;
        for (int tx = tileX1; tx <= tileX2; tx++) {
            for (int ty = tileY1; ty <= tileY2; ty++) {
                Bitmap tile = downloadTile(zoom, tx, ty);
                if (tile != null) {
                    canvas.drawBitmap(tile,
                            (tx - tileX1) * TILE_PX,
                            (ty - tileY1) * TILE_PX,
                            null);
                    tile.recycle();
                    tilesLoaded++;
                }
            }
        }

        // Only save if at least one tile loaded (real map data is available)
        if (tilesLoaded == 0) {
            composite.recycle();
            return null;
        }

        // Draw route polyline
        Paint pathPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pathPaint.setColor(Color.parseColor("#0066CC"));
        pathPaint.setStrokeWidth(7f);
        pathPaint.setStyle(Paint.Style.STROKE);
        pathPaint.setStrokeJoin(Paint.Join.ROUND);
        pathPaint.setStrokeCap(Paint.Cap.ROUND);

        Path path  = new Path();
        boolean first = true;
        for (Location loc : waypoints) {
            float px = (float) locToPixelX(loc.getLongitude(), tileX1, zoom);
            float py = (float) locToPixelY(loc.getLatitude(),  tileY1, zoom);
            if (first) { path.moveTo(px, py); first = false; }
            else         path.lineTo(px, py);
        }
        canvas.drawPath(path, pathPaint);

        // Start marker (green) and end marker (red)
        drawMarker(canvas, waypoints.get(0), tileX1, tileY1, zoom,
                Color.parseColor("#00b894"));
        drawMarker(canvas, waypoints.get(waypoints.size() - 1), tileX1, tileY1, zoom,
                Color.parseColor("#d63031"));

        // Scale to OUTPUT_SIZE × OUTPUT_SIZE preserving aspect ratio
        Bitmap result = scaleCentered(composite, OUTPUT_SIZE);
        composite.recycle();

        File dir = new File(context.getFilesDir(), "routes");
        if (!dir.exists()) dir.mkdirs();
        File file = new File(dir, driveId + ".png");
        try (FileOutputStream fos = new FileOutputStream(file)) {
            result.compress(Bitmap.CompressFormat.JPEG, 90, fos);
            result.recycle();
            return file.getAbsolutePath();
        } catch (IOException e) {
            result.recycle();
            return null;
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /**
     * Scales {@code src} to fit within {@code size}×{@code size}, preserving aspect ratio,
     * centered on a beige background canvas.
     */
    private static Bitmap scaleCentered(Bitmap src, int size) {
        float scaleW = (float) size / src.getWidth();
        float scaleH = (float) size / src.getHeight();
        float scale  = Math.min(scaleW, scaleH);

        int scaledW = Math.round(src.getWidth()  * scale);
        int scaledH = Math.round(src.getHeight() * scale);

        Bitmap scaled = Bitmap.createScaledBitmap(src, scaledW, scaledH, true);
        Bitmap result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(result);
        c.drawColor(Color.parseColor("#e8e0d8"));
        c.drawBitmap(scaled, (size - scaledW) / 2f, (size - scaledH) / 2f, null);
        scaled.recycle();
        return result;
    }

    private static void drawMarker(Canvas canvas, Location loc,
                                   int tileX1, int tileY1, int zoom, int color) {
        float px = (float) locToPixelX(loc.getLongitude(), tileX1, zoom);
        float py = (float) locToPixelY(loc.getLatitude(),  tileY1, zoom);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(color);
        canvas.drawCircle(px, py, 14f, fill);
        fill.setColor(Color.WHITE);
        fill.setStyle(Paint.Style.STROKE);
        fill.setStrokeWidth(3f);
        canvas.drawCircle(px, py, 14f, fill);
    }

    private static int chooseBestZoom(double minLat, double maxLat,
                                      double minLng, double maxLng) {
        for (int z = 17; z >= 8; z--) {
            int x1 = lngToTileX(minLng, z);
            int x2 = lngToTileX(maxLng, z);
            int y1 = latToTileY(maxLat, z);
            int y2 = latToTileY(minLat, z);
            if (Math.abs(x2 - x1) + 1 <= MAX_TILES
                    && Math.abs(y2 - y1) + 1 <= MAX_TILES) {
                return z;
            }
        }
        return 8;
    }

    private static int lngToTileX(double lng, int zoom) {
        return (int) Math.floor((lng + 180.0) / 360.0 * Math.pow(2, zoom));
    }

    private static int latToTileY(double lat, int zoom) {
        double latRad = Math.toRadians(lat);
        return (int) Math.floor(
                (1.0 - Math.log(Math.tan(latRad) + 1.0 / Math.cos(latRad)) / Math.PI)
                / 2.0 * Math.pow(2, zoom));
    }

    private static double locToPixelX(double lng, int tileX1, int zoom) {
        double n = Math.pow(2, zoom);
        return (lng + 180.0) / 360.0 * n * TILE_PX - (double) tileX1 * TILE_PX;
    }

    private static double locToPixelY(double lat, int tileY1, int zoom) {
        double latRad = Math.toRadians(lat);
        double n      = Math.pow(2, zoom);
        return (1.0 - Math.log(Math.tan(latRad) + 1.0 / Math.cos(latRad)) / Math.PI)
               / 2.0 * n * TILE_PX - (double) tileY1 * TILE_PX;
    }

    private static Bitmap downloadTile(int zoom, int x, int y) {
        HttpURLConnection conn = null;
        try {
            String urlStr = String.format(Locale.US, TILE_URL, zoom, x, y);
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(15000);
            conn.setUseCaches(true);
            conn.connect();
            if (conn.getResponseCode() == HttpURLConnection.HTTP_OK) {
                try (InputStream is = conn.getInputStream()) {
                    return BitmapFactory.decodeStream(is);
                }
            }
        } catch (IOException ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return null;
    }
}
