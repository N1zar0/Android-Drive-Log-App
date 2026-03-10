package com.example.ranicarapplication.ui.home;

import android.Manifest;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.ranicarapplication.DatabaseHelper;
import com.example.ranicarapplication.MainActivity;
import com.example.ranicarapplication.RouteImageUtils;
import com.example.ranicarapplication.TrackingService;
import com.example.ranicarapplication.databinding.FragmentHomeBinding;

import org.json.JSONArray;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class HomeFragment extends Fragment implements TrackingService.TrackingListener {

    private FragmentHomeBinding binding;
    private DatabaseHelper dbHelper;
    private Calendar selectedDate;

    // Service binding
    private TrackingService trackingService;
    private boolean serviceBound = false;

    // Local timer for when service is bound and running
    private final android.os.Handler timerHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable timerRunnable;

    // State captured from service after stop
    private long   capturedDuration  = 0;
    private float  capturedDistanceM = 0;
    private List<android.location.Location> capturedWaypoints = new ArrayList<>();

    private ActivityResultLauncher<String[]> permissionLauncher;
    private ActivityResultLauncher<String>   notifPermLauncher;

    private final ServiceConnection serviceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            trackingService = ((TrackingService.LocalBinder) binder).getService();
            trackingService.setTrackingListener(HomeFragment.this);
            serviceBound = true;
            // Restore UI for in-progress tracking
            if (binding != null) {
                binding.btnTrack.setText("Stop Tracking");
                float km = trackingService.distanceMeters / 1000f;
                binding.tvLiveDistance.setText(
                        String.format(Locale.getDefault(), "%.2f km", km));
                if (!trackingService.startAddress.isEmpty()) {
                    binding.actStartAddress.setText(trackingService.startAddress);
                }
                startLocalTimer();
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            trackingService = null;
            serviceBound    = false;
        }
    };

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        permissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                result -> {
                    Boolean fine = result.get(Manifest.permission.ACCESS_FINE_LOCATION);
                    if (Boolean.TRUE.equals(fine)) {
                        startTracking();
                    } else {
                        Toast.makeText(requireContext(),
                                "Location permission required to track drives",
                                Toast.LENGTH_LONG).show();
                    }
                });

        notifPermLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {});
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        binding  = FragmentHomeBinding.inflate(inflater, container, false);
        dbHelper = new DatabaseHelper(requireContext());

        selectedDate = Calendar.getInstance();
        updateDateField();

        binding.etDate.setOnClickListener(v -> showDatePicker());
        binding.tilDate.setEndIconOnClickListener(v -> showDatePicker());
        binding.btnTrack.setOnClickListener(v -> onTrackButtonClicked());
        binding.btnSave.setOnClickListener(v -> saveDrive());
        binding.btnClear.setOnClickListener(v -> clearForm());

        return binding.getRoot();
    }

    @Override
    public void onStart() {
        super.onStart();
        // Re-bind to service if it's already running
        if (TrackingService.isRunning) {
            Intent intent = new Intent(requireContext(), TrackingService.class);
            requireContext().bindService(intent, serviceConnection, 0);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        loadAutocompleteSuggestions();
    }

    @Override
    public void onStop() {
        super.onStop();
        stopLocalTimer();
        if (serviceBound) {
            if (trackingService != null) trackingService.setTrackingListener(null);
            requireContext().unbindService(serviceConnection);
            serviceBound    = false;
            trackingService = null;
        }
    }

    // ── TrackingService.TrackingListener ──────────────────────────────────────

    @Override
    public void onDistanceUpdate(float km) {
        if (binding != null) {
            binding.tvLiveDistance.setText(
                    String.format(Locale.getDefault(), "%.2f km", km));
        }
    }

    @Override
    public void onElapsedSeconds(long seconds) {
        if (binding != null) {
            binding.tvLiveTime.setText(formatDuration(seconds));
        }
    }

    @Override
    public void onAddressResolved(boolean isStart, String address) {
        if (binding == null || address.isEmpty()) return;
        if (isStart) binding.actStartAddress.setText(address);
        else         binding.actEndAddress.setText(address);
    }

    // ── Autocomplete ──────────────────────────────────────────────────────────

    private void loadAutocompleteSuggestions() {
        long carId = ((MainActivity) requireActivity()).getCurrentCarId();
        if (carId == -1L || binding == null) return;

        List<String> addresses  = dbHelper.getAllAddresses(carId);
        List<String> passengers = dbHelper.getUniquePassengers(carId);

        ArrayAdapter<String> addrAdapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_dropdown_item_1line, addresses);
        binding.actStartAddress.setAdapter(addrAdapter);
        binding.actEndAddress.setAdapter(addrAdapter);

        ArrayAdapter<String> passAdapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_dropdown_item_1line, passengers);
        binding.actPassengers.setAdapter(passAdapter);
    }

    // ── Date & Time pickers ────────────────────────────────────────────────────

    private void showDatePicker() {
        new DatePickerDialog(requireContext(),
                (view, year, month, day) -> {
                    selectedDate.set(Calendar.YEAR,         year);
                    selectedDate.set(Calendar.MONTH,        month);
                    selectedDate.set(Calendar.DAY_OF_MONTH, day);
                    showTimePicker();
                },
                selectedDate.get(Calendar.YEAR),
                selectedDate.get(Calendar.MONTH),
                selectedDate.get(Calendar.DAY_OF_MONTH)
        ).show();
    }

    private void showTimePicker() {
        new TimePickerDialog(requireContext(),
                (view, hourOfDay, minute) -> {
                    selectedDate.set(Calendar.HOUR_OF_DAY, hourOfDay);
                    selectedDate.set(Calendar.MINUTE,      minute);
                    selectedDate.set(Calendar.SECOND,      0);
                    updateDateField();
                },
                selectedDate.get(Calendar.HOUR_OF_DAY),
                selectedDate.get(Calendar.MINUTE),
                true
        ).show();
    }

    private void updateDateField() {
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
        binding.etDate.setText(sdf.format(selectedDate.getTime()));
    }

    // ── GPS tracking ─────────────────────────────────────────────────────────

    private void onTrackButtonClicked() {
        if (!TrackingService.isRunning) {
            requestPermissionsAndStart();
        } else {
            stopTracking();
        }
    }

    private void requestPermissionsAndStart() {
        // Request notification permission on API 33+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(requireContext(),
                    Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }

        if (ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            startTracking();
        } else {
            permissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private void startTracking() {
        selectedDate = Calendar.getInstance();
        updateDateField();

        binding.tvLiveDistance.setText("0.00 km");
        binding.tvLiveTime.setText("00:00");
        binding.actStartAddress.setText("");
        binding.actEndAddress.setText("");

        // Start the foreground service
        Intent intent = new Intent(requireContext(), TrackingService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            requireContext().startForegroundService(intent);
        } else {
            requireContext().startService(intent);
        }
        requireContext().bindService(intent, serviceConnection, 0);
        binding.btnTrack.setText("Stop Tracking");
    }

    private void stopTracking() {
        if (!serviceBound || trackingService == null) return;

        capturedDuration  = trackingService.stopTracking();
        capturedDistanceM = trackingService.distanceMeters;
        capturedWaypoints = new ArrayList<>(trackingService.waypoints);

        float km = capturedDistanceM / 1000f;
        binding.etDistance.setText(String.format(Locale.getDefault(), "%.2f", km));
        binding.btnTrack.setText("Start Tracking");
        stopLocalTimer();
        binding.tvLiveTime.setText(formatDuration(capturedDuration));

        requireContext().unbindService(serviceConnection);
        serviceBound    = false;
        trackingService = null;

        requireContext().stopService(new Intent(requireContext(), TrackingService.class));

        // Geocode end address from last captured waypoint
        if (!capturedWaypoints.isEmpty()) {
            android.location.Location lastLoc = capturedWaypoints.get(capturedWaypoints.size() - 1);
            geocodeEndAddress(lastLoc);
        }

        Toast.makeText(requireContext(),
                "Tracking stopped — fill in details and save",
                Toast.LENGTH_SHORT).show();
    }

    private void geocodeEndAddress(android.location.Location location) {
        final double lat = location.getLatitude();
        final double lng = location.getLongitude();
        final Context appCtx = requireContext().getApplicationContext();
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
                if (binding != null && !resolved.isEmpty()) {
                    binding.actEndAddress.setText(resolved);
                }
            });
        }).start();
    }

    // ── Local timer (mirrors service elapsed time when UI is visible) ─────────

    private void startLocalTimer() {
        stopLocalTimer();
        timerRunnable = new Runnable() {
            @Override public void run() {
                if (!TrackingService.isRunning || binding == null) return;
                // Let service callback handle time display; this is just a fallback
                timerHandler.postDelayed(this, 1000);
            }
        };
        timerHandler.post(timerRunnable);
    }

    private void stopLocalTimer() {
        if (timerRunnable != null) timerHandler.removeCallbacks(timerRunnable);
    }

    // ── Save ──────────────────────────────────────────────────────────────────

    private void saveDrive() {
        long carId = ((MainActivity) requireActivity()).getCurrentCarId();
        if (carId == -1L) {
            Toast.makeText(requireContext(), "Please select a car first", Toast.LENGTH_SHORT).show();
            ((MainActivity) requireActivity()).showCarManagerDialog(true);
            return;
        }

        String date      = binding.etDate.getText().toString().trim();
        String distStr   = binding.etDistance.getText().toString().trim();
        String passenger = binding.actPassengers.getText().toString().trim();
        String notes     = binding.etNotes.getText().toString().trim();
        String incomeStr = binding.etIncome.getText().toString().trim();
        String tipStr    = binding.etTip.getText().toString().trim();
        String startAddr = binding.actStartAddress.getText().toString().trim();
        String endAddr   = binding.actEndAddress.getText().toString().trim();

        if (distStr.isEmpty()) {
            binding.tilDistance.setError("Please enter distance or use GPS tracking");
            return;
        }
        binding.tilDistance.setError(null);

        double distance = Double.parseDouble(distStr);
        double gas      = distance * getFuelEfficiency() / 100.0;
        double income   = incomeStr.isEmpty() ? 0 : Double.parseDouble(incomeStr);
        double tip      = tipStr.isEmpty()    ? 0 : Double.parseDouble(tipStr);

        // Build waypoints JSON from captured waypoints
        String waypointsJson = buildWaypointsJson(capturedWaypoints);

        long driveId = dbHelper.insertDrive(carId, date, distance, passenger, gas,
                capturedDuration, notes, startAddr, endAddr, income, tip, waypointsJson);

        if (driveId <= 0) {
            Toast.makeText(requireContext(), "Error saving drive", Toast.LENGTH_SHORT).show();
            return;
        }

        // Generate static route image in background if enough waypoints
        if (capturedWaypoints.size() >= 2) {
            final List<android.location.Location> waypointsCopy = new ArrayList<>(capturedWaypoints);
            final Context appCtx = requireContext().getApplicationContext();
            new Thread(() -> {
                String path = RouteImageUtils.generateAndSave(appCtx, driveId, waypointsCopy);
                if (path != null) {
                    dbHelper.updateDriveRoutePath(driveId, path);
                }
            }).start();
        }

        Toast.makeText(requireContext(), "Drive saved!", Toast.LENGTH_SHORT).show();
        clearForm();
    }

    private String buildWaypointsJson(List<android.location.Location> waypoints) {
        if (waypoints == null || waypoints.isEmpty()) return null;
        try {
            JSONArray arr = new JSONArray();
            for (android.location.Location loc : waypoints) {
                JSONArray point = new JSONArray();
                point.put(loc.getLatitude());
                point.put(loc.getLongitude());
                arr.put(point);
            }
            return arr.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private double getFuelEfficiency() {
        SharedPreferences prefs = requireContext()
                .getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getFloat(MainActivity.KEY_FUEL_EFFICIENCY, MainActivity.DEFAULT_EFFICIENCY);
    }

    // ── Clear ─────────────────────────────────────────────────────────────────

    private void clearForm() {
        selectedDate = Calendar.getInstance();
        updateDateField();
        binding.etDistance.setText("");
        binding.actPassengers.setText("");
        binding.etIncome.setText("");
        binding.etTip.setText("");
        binding.etNotes.setText("");
        binding.actStartAddress.setText("");
        binding.actEndAddress.setText("");
        binding.tilDistance.setError(null);
        binding.tvLiveDistance.setText("0.00 km");
        binding.tvLiveTime.setText("00:00");
        capturedDistanceM = 0;
        capturedDuration  = 0;
        capturedWaypoints.clear();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String formatDuration(long totalSeconds) {
        long minutes = totalSeconds / 60;
        long hours   = minutes / 60;
        if (hours > 0) {
            return String.format(Locale.getDefault(), "%d:%02d:%02d",
                    hours, minutes % 60, totalSeconds % 60);
        }
        return String.format(Locale.getDefault(), "%02d:%02d", minutes, totalSeconds % 60);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        stopLocalTimer();
        binding = null;
    }
}
