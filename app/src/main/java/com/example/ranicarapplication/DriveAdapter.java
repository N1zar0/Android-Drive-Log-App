package com.example.ranicarapplication;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.util.List;
import java.util.Locale;

public class DriveAdapter extends RecyclerView.Adapter<DriveAdapter.ViewHolder> {

    public interface OnDriveClickListener {
        void onDriveClick(DriveEntry drive);
    }

    public interface OnDriveLongClickListener {
        void onDriveLongClick(DriveEntry drive);
    }

    private List<DriveEntry> drives;
    private final OnDriveClickListener     clickListener;
    private final OnDriveLongClickListener longClickListener;

    public DriveAdapter(List<DriveEntry> drives,
                        OnDriveClickListener clickListener,
                        OnDriveLongClickListener longClickListener) {
        this.drives            = drives;
        this.clickListener     = clickListener;
        this.longClickListener = longClickListener;
    }

    public DriveAdapter(List<DriveEntry> drives, OnDriveLongClickListener longClickListener) {
        this(drives, null, longClickListener);
    }

    public void setDrives(List<DriveEntry> drives) {
        this.drives = drives;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_drive, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DriveEntry drive = drives.get(position);
        Context ctx = holder.itemView.getContext();

        holder.tvDate.setText(drive.getDate());
        holder.tvDistance.setText(
                String.format(Locale.getDefault(), "%.1f km", drive.getDistance()));

        String name = drive.getPassengerName();
        holder.tvPassengers.setText(
                (name != null && !name.isEmpty()) ? name : "No passenger");

        holder.tvGas.setText(
                String.format(Locale.getDefault(), "%.2f L", drive.getGasUsed()));

        // Income
        double income = drive.getIncome();
        if (income > 0) {
            holder.tvIncome.setText(String.format(Locale.getDefault(), "$%.2f", income));
            holder.tvIncome.setVisibility(View.VISIBLE);
        } else {
            holder.tvIncome.setVisibility(View.GONE);
        }

        // Tip
        double tip = drive.getTip();
        if (tip > 0) {
            holder.tvTip.setText(String.format(Locale.getDefault(), "+$%.2f tip", tip));
            holder.tvTip.setVisibility(View.VISIBLE);
        } else {
            holder.tvTip.setVisibility(View.GONE);
        }

        // Duration
        long durationSec = drive.getDurationSeconds();
        if (durationSec > 0) {
            long minutes = durationSec / 60;
            long hours   = minutes / 60;
            String durationText = hours > 0
                    ? String.format(Locale.getDefault(), "Duration: %dh %02dm", hours, minutes % 60)
                    : String.format(Locale.getDefault(), "Duration: %dm %02ds", minutes, durationSec % 60);
            holder.tvDuration.setText(durationText);
            holder.tvDuration.setVisibility(View.VISIBLE);
        } else {
            holder.tvDuration.setVisibility(View.GONE);
        }

        // Notes
        String notes = drive.getNotes();
        if (notes != null && !notes.isEmpty()) {
            holder.tvNotes.setText(notes);
            holder.tvNotes.setVisibility(View.VISIBLE);
        } else {
            holder.tvNotes.setVisibility(View.GONE);
        }

        // Start address
        String startAddr = drive.getStartAddress();
        if (startAddr != null && !startAddr.isEmpty()) {
            holder.tvStartAddress.setText("↑ " + startAddr);
            holder.tvStartAddress.setVisibility(View.VISIBLE);
        } else {
            holder.tvStartAddress.setVisibility(View.GONE);
        }

        // End address
        String endAddr = drive.getEndAddress();
        if (endAddr != null && !endAddr.isEmpty()) {
            holder.tvEndAddress.setText("↓ " + endAddr);
            holder.tvEndAddress.setVisibility(View.VISIBLE);
        } else {
            holder.tvEndAddress.setVisibility(View.GONE);
        }

        // Route image thumbnail
        String routePath = drive.getRouteImagePath();
        boolean imageLoaded = false;
        if (routePath != null && !routePath.isEmpty() && new File(routePath).exists()) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 2;
            Bitmap bmp = BitmapFactory.decodeFile(routePath, opts);
            if (bmp != null) {
                holder.ivRouteImage.setImageBitmap(bmp);
                holder.ivRouteImage.setVisibility(View.VISIBLE);
                imageLoaded = true;
            } else {
                holder.ivRouteImage.setVisibility(View.GONE);
            }
        } else {
            holder.ivRouteImage.setVisibility(View.GONE);
        }

        // "View Route Map" button — shown when waypoints JSON is available
        String waypointsJson = drive.getWaypointsJson();
        boolean hasWaypoints = waypointsJson != null && !waypointsJson.isEmpty()
                && !waypointsJson.equals("[]");

        if (hasWaypoints) {
            holder.btnViewMap.setVisibility(View.VISIBLE);
            View.OnClickListener mapClick = v -> {
                Intent intent = new Intent(ctx, MapViewActivity.class);
                intent.putExtra(MapViewActivity.EXTRA_WAYPOINTS_JSON, waypointsJson);
                intent.putExtra(MapViewActivity.EXTRA_START_ADDRESS,
                        drive.getStartAddress() != null ? drive.getStartAddress() : "Start");
                intent.putExtra(MapViewActivity.EXTRA_END_ADDRESS,
                        drive.getEndAddress() != null ? drive.getEndAddress() : "End");
                ctx.startActivity(intent);
            };
            holder.btnViewMap.setOnClickListener(mapClick);
            if (imageLoaded) {
                holder.ivRouteImage.setOnClickListener(mapClick);
            }
        } else {
            holder.btnViewMap.setVisibility(View.GONE);
        }

        // Tap → edit
        holder.itemView.setOnClickListener(v -> {
            if (clickListener != null) clickListener.onDriveClick(drive);
        });

        // Long-press → delete
        holder.itemView.setOnLongClickListener(v -> {
            if (longClickListener != null) longClickListener.onDriveLongClick(drive);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return drives != null ? drives.size() : 0;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView  tvDate, tvDistance, tvPassengers, tvGas, tvIncome, tvTip,
                        tvDuration, tvNotes, tvStartAddress, tvEndAddress;
        final ImageView ivRouteImage;
        final Button    btnViewMap;

        ViewHolder(View v) {
            super(v);
            tvDate          = v.findViewById(R.id.tv_date);
            tvDistance      = v.findViewById(R.id.tv_distance);
            tvPassengers    = v.findViewById(R.id.tv_passengers);
            tvGas           = v.findViewById(R.id.tv_gas);
            tvIncome        = v.findViewById(R.id.tv_income);
            tvTip           = v.findViewById(R.id.tv_tip);
            tvDuration      = v.findViewById(R.id.tv_duration);
            tvNotes         = v.findViewById(R.id.tv_notes);
            tvStartAddress  = v.findViewById(R.id.tv_start_address);
            tvEndAddress    = v.findViewById(R.id.tv_end_address);
            ivRouteImage    = v.findViewById(R.id.iv_route_image);
            btnViewMap      = v.findViewById(R.id.btn_view_map);
        }
    }
}
