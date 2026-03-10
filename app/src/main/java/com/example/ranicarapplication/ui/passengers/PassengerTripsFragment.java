package com.example.ranicarapplication.ui.passengers;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.ranicarapplication.DatabaseHelper;
import com.example.ranicarapplication.DriveAdapter;
import com.example.ranicarapplication.DriveEntry;
import com.example.ranicarapplication.MainActivity;
import com.example.ranicarapplication.R;
import com.example.ranicarapplication.databinding.FragmentPassengerTripsBinding;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;
import java.util.Locale;

public class PassengerTripsFragment extends Fragment {

    private FragmentPassengerTripsBinding binding;
    private DatabaseHelper dbHelper;
    private DriveAdapter adapter;
    private String passengerName = "";

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        binding  = FragmentPassengerTripsBinding.inflate(inflater, container, false);
        dbHelper = new DatabaseHelper(requireContext());

        if (getArguments() != null) {
            passengerName = getArguments().getString("passengerName", "");
        }

        binding.rvDrives.setLayoutManager(new LinearLayoutManager(requireContext()));
        loadDrives();
        return binding.getRoot();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (requireActivity() instanceof AppCompatActivity) {
            AppCompatActivity act = (AppCompatActivity) requireActivity();
            if (act.getSupportActionBar() != null && !passengerName.isEmpty()) {
                act.getSupportActionBar().setTitle("Trips with " + passengerName);
            }
        }
        loadDrives();
    }

    private void loadDrives() {
        long carId = ((MainActivity) requireActivity()).getCurrentCarId();
        List<DriveEntry> drives = carId == -1L || passengerName.isEmpty()
                ? new java.util.ArrayList<>()
                : dbHelper.getDrivesByPassenger(carId, passengerName);

        boolean empty = drives.isEmpty();
        binding.tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.rvDrives.setVisibility(empty ? View.GONE : View.VISIBLE);

        // Update expanded summary header
        double[] stats = (carId == -1L || passengerName.isEmpty())
                ? new double[6]
                : dbHelper.getPassengerStats(carId, passengerName);

        double trips       = stats[0];
        double totalDist   = stats[1];
        double totalIncome = stats[4];
        double totalTips   = stats[5];

        binding.tvTripCount.setText(String.valueOf((int) trips));
        binding.tvTotalIncome.setText(String.format(Locale.getDefault(), "$%.2f", totalIncome));
        binding.tvTotalTips.setText(String.format(Locale.getDefault(), "$%.2f", totalTips));
        binding.tvTotalDistance.setText(String.format(Locale.getDefault(), "%.1f km", totalDist));

        if (trips > 0) {
            binding.tvAvgIncome.setText(
                    String.format(Locale.getDefault(), "$%.2f", totalIncome / trips));
            binding.tvAvgTip.setText(
                    String.format(Locale.getDefault(), "$%.2f", totalTips / trips));
        } else {
            binding.tvAvgIncome.setText("—");
            binding.tvAvgTip.setText("—");
        }

        if (adapter == null) {
            adapter = new DriveAdapter(drives, this::showEditDialog, this::showDeleteDialog);
            binding.rvDrives.setAdapter(adapter);
        } else {
            adapter.setDrives(drives);
        }
    }

    // ── Edit dialog ───────────────────────────────────────────────────────────

    private void showEditDialog(DriveEntry drive) {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_edit_drive, null);

        TextInputLayout              tilDist      = dialogView.findViewById(R.id.til_edit_distance);
        TextInputEditText            etDate       = dialogView.findViewById(R.id.et_edit_date);
        MaterialAutoCompleteTextView actStartAddr = dialogView.findViewById(R.id.act_edit_start_address);
        MaterialAutoCompleteTextView actEndAddr   = dialogView.findViewById(R.id.act_edit_end_address);
        TextInputEditText            etDist       = dialogView.findViewById(R.id.et_edit_distance);
        TextInputEditText            etPass       = dialogView.findViewById(R.id.et_edit_passenger);
        TextInputEditText            etGas        = dialogView.findViewById(R.id.et_edit_gas);
        TextInputEditText            etIncome     = dialogView.findViewById(R.id.et_edit_income);
        TextInputEditText            etTip        = dialogView.findViewById(R.id.et_edit_tip);
        TextInputEditText            etNotes      = dialogView.findViewById(R.id.et_edit_notes);

        etDate.setText(drive.getDate());
        actStartAddr.setText(drive.getStartAddress() != null ? drive.getStartAddress() : "");
        actEndAddr.setText(drive.getEndAddress() != null ? drive.getEndAddress() : "");
        etDist.setText(String.format(Locale.getDefault(), "%.2f", drive.getDistance()));
        etPass.setText(drive.getPassengerName() != null ? drive.getPassengerName() : "");
        etGas.setText(String.format(Locale.getDefault(), "%.2f", drive.getGasUsed()));
        etIncome.setText(drive.getIncome() > 0
                ? String.format(Locale.getDefault(), "%.2f", drive.getIncome()) : "");
        etTip.setText(drive.getTip() > 0
                ? String.format(Locale.getDefault(), "%.2f", drive.getTip()) : "");
        etNotes.setText(drive.getNotes() != null ? drive.getNotes() : "");

        // Load address autocomplete suggestions
        long carId = ((MainActivity) requireActivity()).getCurrentCarId();
        if (carId != -1L) {
            List<String> addresses = dbHelper.getAllAddresses(carId);
            ArrayAdapter<String> addrAdapter = new ArrayAdapter<>(
                    requireContext(), android.R.layout.simple_dropdown_item_1line, addresses);
            actStartAddr.setAdapter(addrAdapter);
            actEndAddr.setAdapter(addrAdapter);
        }

        AlertDialog dlg = new AlertDialog.Builder(requireContext())
                .setTitle("Edit Drive")
                .setView(dialogView)
                .setPositiveButton("Save", null)
                .setNeutralButton("Delete", null)
                .setNegativeButton("Cancel", null)
                .create();
        dlg.show();

        dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(
                requireContext().getColor(android.R.color.holo_red_dark));
        dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle("Delete Drive")
                        .setMessage("Delete this drive? This cannot be undone.")
                        .setPositiveButton("Delete", (d, w) -> {
                            dbHelper.deleteDrive(drive.getId());
                            loadDrives();
                            dlg.dismiss();
                        })
                        .setNegativeButton("Cancel", null)
                        .show());

        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String distStr = etDist.getText() != null ? etDist.getText().toString().trim() : "";
            if (distStr.isEmpty()) {
                tilDist.setError("Distance is required");
                return;
            }
            tilDist.setError(null);

            String date      = etDate.getText()    != null ? etDate.getText().toString().trim()    : drive.getDate();
            String startAddr = actStartAddr.getText().toString().trim();
            String endAddr   = actEndAddr.getText().toString().trim();
            double distance  = Double.parseDouble(distStr);
            String passenger = etPass.getText()    != null ? etPass.getText().toString().trim()    : "";
            String gasStr    = etGas.getText()     != null ? etGas.getText().toString().trim()     : "";
            double gas       = gasStr.isEmpty()    ? 0 : Double.parseDouble(gasStr);
            String incomeStr = etIncome.getText()  != null ? etIncome.getText().toString().trim()  : "";
            double income    = incomeStr.isEmpty() ? 0 : Double.parseDouble(incomeStr);
            String tipStr    = etTip.getText()     != null ? etTip.getText().toString().trim()     : "";
            double tip       = tipStr.isEmpty()    ? 0 : Double.parseDouble(tipStr);
            String notes     = etNotes.getText()   != null ? etNotes.getText().toString().trim()   : "";

            dbHelper.updateDrive(drive.getId(), date, distance, passenger, gas,
                    drive.getDurationSeconds(), notes, income, tip, startAddr, endAddr);
            loadDrives();
            dlg.dismiss();
        });
    }

    // ── Delete dialog ─────────────────────────────────────────────────────────

    private void showDeleteDialog(DriveEntry drive) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete Drive")
                .setMessage("Delete the drive from " + drive.getDate() + "?\nThis cannot be undone.")
                .setPositiveButton("Delete", (dialog, which) -> {
                    dbHelper.deleteDrive(drive.getId());
                    loadDrives();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
