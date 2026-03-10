package com.example.ranicarapplication.ui.passengers;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.ranicarapplication.DatabaseHelper;
import com.example.ranicarapplication.MainActivity;
import com.example.ranicarapplication.R;
import com.example.ranicarapplication.databinding.FragmentPassengersBinding;

import java.util.ArrayList;
import java.util.List;

public class PassengersFragment extends Fragment {

    private FragmentPassengersBinding binding;
    private DatabaseHelper dbHelper;

    private List<String> allPassengers      = new ArrayList<>();
    private List<String> filteredPassengers = new ArrayList<>();
    private PassengerAdapter adapter;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        binding  = FragmentPassengersBinding.inflate(inflater, container, false);
        dbHelper = new DatabaseHelper(requireContext());

        adapter = new PassengerAdapter(filteredPassengers,
                this::openPassengerTrips,
                this::showDeletePassengerDialog);
        binding.rvPassengers.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvPassengers.setAdapter(adapter);

        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterList(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        return binding.getRoot();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadPassengers();
    }

    private void loadPassengers() {
        long carId = ((MainActivity) requireActivity()).getCurrentCarId();
        allPassengers = carId == -1L
                ? new ArrayList<>()
                : dbHelper.getUniquePassengers(carId);
        String currentQuery = binding.etSearch.getText() != null
                ? binding.etSearch.getText().toString() : "";
        filterList(currentQuery);
    }

    private void filterList(String query) {
        filteredPassengers.clear();
        if (query.trim().isEmpty()) {
            filteredPassengers.addAll(allPassengers);
        } else {
            String lower = query.toLowerCase(java.util.Locale.getDefault());
            for (String name : allPassengers) {
                if (name.toLowerCase(java.util.Locale.getDefault()).contains(lower)) {
                    filteredPassengers.add(name);
                }
            }
        }
        boolean empty = filteredPassengers.isEmpty();
        binding.tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.rvPassengers.setVisibility(empty ? View.GONE : View.VISIBLE);
        adapter.notifyDataSetChanged();
    }

    private void openPassengerTrips(String passengerName) {
        Bundle args = new Bundle();
        args.putString("passengerName", passengerName);
        Navigation.findNavController(requireView())
                .navigate(R.id.navigation_passenger_trips, args);
    }

    private void showDeletePassengerDialog(String passengerName) {
        long carId = ((MainActivity) requireActivity()).getCurrentCarId();
        int count  = dbHelper.getDriveCountForPassenger(carId, passengerName);
        String msg = count == 1
                ? "Delete \"" + passengerName + "\" and their 1 recorded trip? This cannot be undone."
                : "Delete \"" + passengerName + "\" and all " + count + " recorded trips? This cannot be undone.";

        new AlertDialog.Builder(requireContext())
                .setTitle("Delete Passenger")
                .setMessage(msg)
                .setPositiveButton("Delete", (dialog, which) -> {
                    long cid = ((MainActivity) requireActivity()).getCurrentCarId();
                    dbHelper.deleteDrivesByPassenger(cid, passengerName);
                    loadPassengers();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    // ── Inner adapter ─────────────────────────────────────────────────────

    private static class PassengerAdapter
            extends RecyclerView.Adapter<PassengerAdapter.VH> {

        interface OnClickListener     { void onClick(String name);     }
        interface OnLongClickListener { void onLongClick(String name); }

        private final List<String>        names;
        private final OnClickListener     clickListener;
        private final OnLongClickListener longClickListener;

        PassengerAdapter(List<String> names,
                         OnClickListener clickListener,
                         OnLongClickListener longClickListener) {
            this.names             = names;
            this.clickListener     = clickListener;
            this.longClickListener = longClickListener;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_passenger, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            String name = names.get(position);
            holder.tvName.setText(name);
            holder.itemView.setOnClickListener(v -> {
                if (clickListener != null) clickListener.onClick(name);
            });
            holder.itemView.setOnLongClickListener(v -> {
                if (longClickListener != null) longClickListener.onLongClick(name);
                return true;
            });
        }

        @Override
        public int getItemCount() { return names.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvName;
            VH(View v) {
                super(v);
                tvName = v.findViewById(R.id.tv_passenger_name);
            }
        }
    }
}
