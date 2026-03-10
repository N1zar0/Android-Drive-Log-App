package com.example.ranicarapplication;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

import com.example.ranicarapplication.databinding.ActivityMainBinding;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    public static final String PREFS_NAME          = "app_settings";
    public static final String KEY_FUEL_EFFICIENCY = "fuel_l_per_100km";
    public static final float  DEFAULT_EFFICIENCY  = 10.0f; // L/100km
    public static final String KEY_CURRENT_CAR_ID  = "current_car_id";

    private ActivityMainBinding binding;
    private DatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding  = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        dbHelper = new DatabaseHelper(this);

        BottomNavigationView navView = findViewById(R.id.nav_view);
        AppBarConfiguration appBarConfiguration = new AppBarConfiguration.Builder(
                R.id.navigation_home, R.id.navigation_dashboard,
                R.id.navigation_passengers, R.id.navigation_notifications)
                .build();
        NavController navController = Navigation.findNavController(
                this, R.id.nav_host_fragment_activity_main);
        NavigationUI.setupActionBarWithNavController(this, navController, appBarConfiguration);
        NavigationUI.setupWithNavController(binding.navView, navController);

        ensureCarSelected();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateActionBarSubtitle();
    }

    // ── Car selection helpers ─────────────────────────────────────────────────

    public long getCurrentCarId() {
        return getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getLong(KEY_CURRENT_CAR_ID, -1L);
    }

    private void setCurrentCarId(long id) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putLong(KEY_CURRENT_CAR_ID, id).apply();
        updateActionBarSubtitle();
    }

    private void ensureCarSelected() {
        List<Car> cars = dbHelper.getAllCars();
        if (cars.isEmpty()) {
            showAddCarDialog(true);          // must create first car
        } else if (getCurrentCarId() == -1L) {
            showCarManagerDialog(false);     // must pick from existing
        } else {
            updateActionBarSubtitle();
        }
    }

    private void updateActionBarSubtitle() {
        if (getSupportActionBar() == null) return;
        long carId = getCurrentCarId();
        if (carId == -1L) {
            getSupportActionBar().setSubtitle("No car selected");
        } else {
            Car car = dbHelper.getCar(carId);
            if (car != null) getSupportActionBar().setSubtitle(car.getDisplayName());
        }
    }

    // ── Car manager dialog ────────────────────────────────────────────────────

    public void showCarManagerDialog(boolean dismissible) {
        List<Car> cars = dbHelper.getAllCars();
        if (cars.isEmpty()) {
            showAddCarDialog(!dismissible);
            return;
        }

        long currentCarId = getCurrentCarId();
        String[] names = new String[cars.size()];
        int checkedIndex = -1;
        for (int i = 0; i < cars.size(); i++) {
            names[i] = cars.get(i).getDisplayName();
            if (cars.get(i).getId() == currentCarId) checkedIndex = i;
        }

        final int[] selected = {checkedIndex};

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("Select Car")
                .setSingleChoiceItems(names, checkedIndex, (d, which) -> selected[0] = which)
                .setNeutralButton("Add New Car", (d, w) -> showAddCarDialog(false))
                .setPositiveButton("Select", (d, w) -> {
                    if (selected[0] >= 0) {
                        setCurrentCarId(cars.get(selected[0]).getId());
                    } else if (!dismissible) {
                        ensureCarSelected();
                    }
                });

        if (dismissible) {
            builder.setNegativeButton("Cancel", null);
        } else {
            builder.setCancelable(false);
        }
        builder.show();
    }

    private void showAddCarDialog(boolean mustCreate) {
        int dp = (int) (getResources().getDisplayMetrics().density * 16);

        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(dp, dp, dp, dp);

        TextInputLayout tilName = makeTextInput("Car Name *");
        TextInputEditText etName = new TextInputEditText(this);
        etName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        tilName.addView(etName);

        TextInputLayout tilMake = makeTextInput("Make (e.g. Toyota)");
        TextInputEditText etMake = new TextInputEditText(this);
        etMake.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        tilMake.addView(etMake);

        TextInputLayout tilModel = makeTextInput("Model (e.g. Corolla)");
        TextInputEditText etModel = new TextInputEditText(this);
        etModel.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        tilModel.addView(etModel);

        TextInputLayout tilYear = makeTextInput("Year (optional)");
        TextInputEditText etYear = new TextInputEditText(this);
        etYear.setInputType(InputType.TYPE_CLASS_NUMBER);
        tilYear.addView(etYear);

        layout.addView(tilName);
        layout.addView(tilMake);
        layout.addView(tilModel);
        layout.addView(tilYear);

        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("Add New Car")
                .setView(layout)
                .setPositiveButton("Add", null)
                .setCancelable(!mustCreate);

        if (!mustCreate) {
            b.setNegativeButton("Cancel", null);
        }

        AlertDialog dialog = b.create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name  = text(etName);
            if (name.isEmpty()) { tilName.setError("Car name is required"); return; }
            tilName.setError(null);
            String make  = text(etMake);
            String model = text(etModel);
            String year  = text(etYear);

            long carId = dbHelper.insertCar(name, make, model, year);
            setCurrentCarId(carId);
            Toast.makeText(this, name + " added!", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });
    }

    private void showDeleteCarDialog() {
        List<Car> cars = dbHelper.getAllCars();
        if (cars.isEmpty()) {
            Toast.makeText(this, "No cars to delete", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[cars.size()];
        for (int i = 0; i < cars.size(); i++) names[i] = cars.get(i).getDisplayName();

        new AlertDialog.Builder(this)
                .setTitle("Delete Car")
                .setItems(names, (d, which) -> {
                    Car car = cars.get(which);
                    int count = dbHelper.getDriveCountForCar(car.getId());
                    String msg = count > 0
                            ? "Delete \"" + car.getName() + "\" and all " + count + " drive(s) logged under it? This cannot be undone."
                            : "Delete \"" + car.getName() + "\"?";
                    new AlertDialog.Builder(this)
                            .setTitle("Confirm Delete")
                            .setMessage(msg)
                            .setPositiveButton("Delete", (d2, w2) -> {
                                boolean wasCurrent = car.getId() == getCurrentCarId();
                                dbHelper.deleteCar(car.getId());
                                if (wasCurrent) {
                                    getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                                            .putLong(KEY_CURRENT_CAR_ID, -1L).apply();
                                    ensureCarSelected();
                                }
                                Toast.makeText(this, "\"" + car.getName() + "\" deleted", Toast.LENGTH_SHORT).show();
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ── Menu ─────────────────────────────────────────────────────────────────

    @Override
    public boolean onSupportNavigateUp() {
        NavController navController = Navigation.findNavController(
                this, R.id.nav_host_fragment_activity_main);
        return navController.navigateUp() || super.onSupportNavigateUp();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_manage_cars) {
            showManageCarsMenu();
            return true;
        } else if (id == R.id.action_fuel_settings) {
            showFuelSettingsDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showManageCarsMenu() {
        new AlertDialog.Builder(this)
                .setTitle("Manage Cars")
                .setItems(new String[]{"Switch Car", "Add New Car", "Delete a Car"}, (d, which) -> {
                    if (which == 0)      showCarManagerDialog(true);
                    else if (which == 1) showAddCarDialog(false);
                    else                 showDeleteCarDialog();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ── Fuel settings ─────────────────────────────────────────────────────────

    private void showFuelSettingsDialog() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        float current = prefs.getFloat(KEY_FUEL_EFFICIENCY, DEFAULT_EFFICIENCY);

        EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        et.setText(String.format(Locale.getDefault(), "%.1f", current));
        et.setSelectAllOnFocus(true);

        FrameLayout container = new FrameLayout(this);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        int dp20 = (int) (20 * getResources().getDisplayMetrics().density);
        params.setMargins(dp20, 8, dp20, 8);
        et.setLayoutParams(params);
        container.addView(et);

        new AlertDialog.Builder(this)
                .setTitle("Fuel Consumption")
                .setMessage("Enter average fuel consumption in litres per 100 km.\n"
                        + "Current: " + String.format(Locale.getDefault(), "%.1f", current) + " L/100km")
                .setView(container)
                .setPositiveButton("Save", (dialog, which) -> {
                    String val = et.getText().toString().trim();
                    if (!val.isEmpty()) {
                        try {
                            float efficiency = Float.parseFloat(val);
                            if (efficiency > 0) {
                                prefs.edit().putFloat(KEY_FUEL_EFFICIENCY, efficiency).apply();
                                Toast.makeText(this,
                                        "Saved: " + String.format(Locale.getDefault(), "%.1f", efficiency) + " L/100km",
                                        Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(this, "Value must be greater than 0", Toast.LENGTH_SHORT).show();
                            }
                        } catch (NumberFormatException e) {
                            Toast.makeText(this, "Invalid number", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ── Utilities ─────────────────────────────────────────────────────────────

    private TextInputLayout makeTextInput(String hint) {
        TextInputLayout til = new TextInputLayout(this);
        til.setHint(hint);
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 8, 0, 0);
        til.setLayoutParams(lp);
        return til;
    }

    private static String text(TextInputEditText et) {
        return et.getText() != null ? et.getText().toString().trim() : "";
    }
}
