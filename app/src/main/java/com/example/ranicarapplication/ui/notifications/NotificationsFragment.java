package com.example.ranicarapplication.ui.notifications;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.example.ranicarapplication.DatabaseHelper;
import com.example.ranicarapplication.databinding.FragmentNotificationsBinding;
import com.google.android.material.card.MaterialCardView;

import java.util.List;
import java.util.Locale;

public class NotificationsFragment extends Fragment {

    private FragmentNotificationsBinding binding;
    private DatabaseHelper dbHelper;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentNotificationsBinding.inflate(inflater, container, false);
        dbHelper = new DatabaseHelper(requireContext());
        return binding.getRoot();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadStats();
    }

    private void loadStats() {
        long carId = ((com.example.ranicarapplication.MainActivity) requireActivity()).getCurrentCarId();
        // stats: [totalDrives, totalDistance, totalGas, totalDurationSec, totalIncome, totalTips]
        double[] stats = carId == -1L ? new double[6] : dbHelper.getSummaryStats(carId);
        double totalDrives      = stats[0];
        double totalDistance    = stats[1];
        double totalGas         = stats[2];
        double totalDurationSec = stats[3];
        double totalIncome      = stats[4];
        double totalTips        = stats[5];

        binding.tvTotalDrives.setText(String.valueOf((int) totalDrives));
        binding.tvTotalDistance.setText(
                String.format(Locale.getDefault(), "%.1f km", totalDistance));
        binding.tvTotalGas.setText(
                String.format(Locale.getDefault(), "%.2f L", totalGas));
        binding.tvTotalPassengers.setText(formatDuration((long) totalDurationSec));
        binding.tvTotalIncome.setText(
                String.format(Locale.getDefault(), "$%.2f", totalIncome));
        binding.tvTotalTips.setText(
                String.format(Locale.getDefault(), "$%.2f", totalTips));

        if (totalDrives > 0) {
            binding.tvAvgDistance.setText(
                    String.format(Locale.getDefault(), "%.1f km", totalDistance / totalDrives));
            long avgSec = (long) (totalDurationSec / totalDrives);
            binding.tvAvgPassengers.setText(formatDuration(avgSec));
            binding.tvAvgIncome.setText(
                    String.format(Locale.getDefault(), "$%.2f", totalIncome / totalDrives));
        } else {
            binding.tvAvgDistance.setText("—");
            binding.tvAvgPassengers.setText("—");
            binding.tvAvgIncome.setText("—");
        }

        if (totalDistance > 0 && totalGas > 0) {
            double l100km = (totalGas / totalDistance) * 100.0;
            binding.tvFuelEfficiency.setText(
                    String.format(Locale.getDefault(), "%.2f L/100km", l100km));
        } else {
            binding.tvFuelEfficiency.setText("—");
        }

        loadMonthlyStats(carId);
    }

    private void loadMonthlyStats(long carId) {
        LinearLayout container = binding.llMonthlyContainer;
        container.removeAllViews();

        if (carId == -1L) return;

        List<DatabaseHelper.MonthStat> months = dbHelper.getMonthlySummary(carId);
        if (months.isEmpty()) return;

        int dp8  = dpToPx(8);
        int dp12 = dpToPx(12);
        int dp16 = dpToPx(16);

        for (DatabaseHelper.MonthStat m : months) {
            MaterialCardView card = new MaterialCardView(requireContext());
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            cardParams.bottomMargin = dp8;
            card.setLayoutParams(cardParams);
            card.setCardElevation(3);
            card.setRadius(dpToPx(10));

            LinearLayout inner = new LinearLayout(requireContext());
            inner.setOrientation(LinearLayout.VERTICAL);
            inner.setPadding(dp16, dp12, dp16, dp12);

            // Month title
            TextView tvMonth = new TextView(requireContext());
            tvMonth.setText(m.monthLabel);
            tvMonth.setTextSize(15);
            tvMonth.setTypeface(null, android.graphics.Typeface.BOLD);
            tvMonth.setTextColor(requireContext().getColor(com.example.ranicarapplication.R.color.purple_500));
            LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            titleParams.bottomMargin = dp8;
            tvMonth.setLayoutParams(titleParams);
            inner.addView(tvMonth);

            // Row: drives | distance
            inner.addView(makeRow("Drives",
                    String.valueOf(m.drives)));
            inner.addView(makeRow("Distance",
                    String.format(Locale.getDefault(), "%.1f km", m.distance)));

            // Row: income | tips
            inner.addView(makeRow("Income",
                    String.format(Locale.getDefault(), "$%.2f", m.income)));
            inner.addView(makeRow("Tips",
                    String.format(Locale.getDefault(), "$%.2f", m.tips)));

            // Row: gas | duration
            inner.addView(makeRow("Gas used",
                    String.format(Locale.getDefault(), "%.2f L", m.gas)));
            inner.addView(makeRow("Drive time",
                    formatDuration(m.durationSeconds)));

            card.addView(inner);
            container.addView(card);
        }
    }

    private LinearLayout makeRow(String label, String value) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowParams.bottomMargin = dpToPx(4);
        row.setLayoutParams(rowParams);

        TextView tvLabel = new TextView(requireContext());
        tvLabel.setText(label);
        tvLabel.setTextColor(0xFF555555);
        tvLabel.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tvLabel);

        TextView tvValue = new TextView(requireContext());
        tvValue.setText(value);
        tvValue.setTypeface(null, android.graphics.Typeface.BOLD);
        row.addView(tvValue);

        return row;
    }

    private int dpToPx(int dp) {
        float density = requireContext().getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    private String formatDuration(long totalSeconds) {
        if (totalSeconds <= 0) return "—";
        long minutes = totalSeconds / 60;
        long hours   = minutes / 60;
        if (hours > 0) {
            return String.format(Locale.getDefault(), "%dh %02dm", hours, minutes % 60);
        } else if (minutes > 0) {
            return String.format(Locale.getDefault(), "%dm %02ds", minutes, totalSeconds % 60);
        } else {
            return String.format(Locale.getDefault(), "%ds", totalSeconds);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
