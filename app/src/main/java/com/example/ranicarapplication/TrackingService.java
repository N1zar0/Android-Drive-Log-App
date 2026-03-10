package com.example.ranicarapplication;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TrackingService extends Service {

    private static final String CHANNEL_ID      = "tracking_channel";
    private static final int    NOTIFICATION_ID = 1001;
    private static final long   GPS_MIN_TIME_MS = 3000;
    private static final float  GPS_MIN_DIST_M  = 5.0f;

    /** True while this service is running (checked by HomeFragment on resume). */
    public static boolean isRunning = false;

    // ── Tracking state (accessible via binder) ───────────────────────────────
    public final List<Location> waypoints    = new ArrayList<>();
    public float  distanceMeters            = 0;
    public long   startElapsedTime          = 0;
    public String startAddress              = "";
    public String endAddress                = "";
    public boolean geocodedStart            = false;

    private LocationManager locationManager;
    private final Handler   timerHandler    = new Handler(Looper.getMainLooper());
    private Runnable        timerRunnable;

    // ── Listener interface ───────────────────────────────────────────────────

    public interface TrackingListener {
        void onDistanceUpdate(float km);
        void onElapsedSeconds(long seconds);
        void onAddressResolved(boolean isStart, String address);
    }

    private TrackingListener listener;

    public void setTrackingListener(TrackingListener l) {
        this.listener = l;
    }

    // ── Binder ───────────────────────────────────────────────────────────────

    private final IBinder binder = new LocalBinder();

    public class LocalBinder extends Binder {
        public TrackingService getService() { return TrackingService.this; }
    }

    @Override
    public IBinder onBind(Intent intent) { return binder; }

    // ── LocationListener ─────────────────────────────────────────────────────

    private final LocationListener locationListener = new LocationListener() {
        @Override
        public void onLocationChanged(@NonNull Location location) {
            if (!waypoints.isEmpty()) {
                distanceMeters += waypoints.get(waypoints.size() - 1).distanceTo(location);
            }
            waypoints.add(location);

            if (!geocodedStart) {
                geocodedStart = true;
                geocodeAsync(location, true);
            }

            float km = distanceMeters / 1000f;
            if (listener != null) listener.onDistanceUpdate(km);
            updateNotification(String.format(Locale.getDefault(), "%.2f km", km));
        }
    };

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    public void onCreate() {
        super.onCreate();
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        isRunning = true;
        startElapsedTime = SystemClock.elapsedRealtime();
        distanceMeters   = 0;
        waypoints.clear();
        startAddress     = "";
        endAddress       = "";
        geocodedStart    = false;

        startForeground(NOTIFICATION_ID, buildNotification("Starting…"));
        requestLocationUpdates();
        startTimer();
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        isRunning = false;
        listener  = null;
        stopTimer();
        try { locationManager.removeUpdates(locationListener); } catch (Exception ignored) {}
    }

    // ── Public API (called by HomeFragment via binder) ───────────────────────

    /**
     * Stops GPS updates, geocodes the final location, and returns the elapsed
     * duration in seconds. Call {@link #stopSelf()} after reading all data.
     */
    public long stopTracking() {
        long durationSeconds = (SystemClock.elapsedRealtime() - startElapsedTime) / 1000;
        stopTimer();
        try { locationManager.removeUpdates(locationListener); } catch (Exception ignored) {}

        if (!waypoints.isEmpty()) {
            geocodeAsync(waypoints.get(waypoints.size() - 1), false);
        }
        return durationSeconds;
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private void requestLocationUpdates() {
        if (ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            stopSelf();
            return;
        }
        boolean gpsEnabled     = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        boolean networkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);

        if (!gpsEnabled && !networkEnabled) { stopSelf(); return; }

        String provider = gpsEnabled ? LocationManager.GPS_PROVIDER : LocationManager.NETWORK_PROVIDER;
        try {
            locationManager.requestLocationUpdates(
                    provider, GPS_MIN_TIME_MS, GPS_MIN_DIST_M, locationListener, Looper.getMainLooper());
        } catch (SecurityException e) { stopSelf(); }
    }

    private void startTimer() {
        timerRunnable = new Runnable() {
            @Override public void run() {
                long sec = (SystemClock.elapsedRealtime() - startElapsedTime) / 1000;
                if (listener != null) listener.onElapsedSeconds(sec);
                timerHandler.postDelayed(this, 1000);
            }
        };
        timerHandler.post(timerRunnable);
    }

    private void stopTimer() {
        if (timerRunnable != null) timerHandler.removeCallbacks(timerRunnable);
    }

    private void geocodeAsync(Location location, boolean isStart) {
        final double lat = location.getLatitude();
        final double lng = location.getLongitude();
        final Context appCtx = getApplicationContext();
        new Thread(() -> {
            String addr = "";
            try {
                Geocoder geocoder = new Geocoder(appCtx, Locale.getDefault());
                List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
                if (addresses != null && !addresses.isEmpty()) {
                    addr = addresses.get(0).getAddressLine(0);
                }
            } catch (IOException ignored) {}
            final String resolved = addr;
            new Handler(Looper.getMainLooper()).post(() -> {
                if (isStart) startAddress = resolved;
                else         endAddress   = resolved;
                if (listener != null) listener.onAddressResolved(isStart, resolved);
            });
        }).start();
    }

    // ── Notification ──────────────────────────────────────────────────────────

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "GPS Tracking", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Live drive tracking");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(String distanceText) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Drive in progress")
                .setContentText(distanceText)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }

    private void updateNotification(String distanceText) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NOTIFICATION_ID, buildNotification(distanceText));
    }
}
