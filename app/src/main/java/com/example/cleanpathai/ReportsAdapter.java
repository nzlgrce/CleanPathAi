package com.example.cleanpathai;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;

import java.util.List;

public class ReportsAdapter extends RecyclerView.Adapter<ReportsAdapter.ViewHolder> {

    private List<ReportModel> reportsList;
    private OnDeleteClickListener deleteClickListener;

    public interface OnDeleteClickListener {
        void onDeleteClick(ReportModel report);
    }

    public ReportsAdapter(List<ReportModel> reportsList) {
        this.reportsList = reportsList;
    }

    public void setOnDeleteClickListener(OnDeleteClickListener listener) {
        this.deleteClickListener = listener;
    }

    // Update list dynamically
    public void updateList(List<ReportModel> newList) {
        this.reportsList = newList;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ReportsAdapter.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_report, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ReportsAdapter.ViewHolder holder, int position) {

        if (reportsList == null || position < 0 || position >= reportsList.size()) {
            return;
        }

        ReportModel report = reportsList.get(position);
        if (report == null) return;

        // Set category
        if (holder.txtCategory != null) {
            String category = report.getCategory() != null ? report.getCategory() : "Unknown Category";
            holder.txtCategory.setText(category);
        }

        // Set description
        if (holder.txtDescription != null) {
            String descriptionText = report.getDescription() != null ? report.getDescription() : "No description provided";
            // Truncate long descriptions with ellipsis
            if (descriptionText.length() > 100) {
                descriptionText = descriptionText.substring(0, 97) + "...";
            }
            holder.txtDescription.setText(descriptionText);
        }

        // Set status with badge
        String status = report.getStatus() != null ? report.getStatus().toLowerCase() : "pending";
        if (holder.txtStatus != null) {
            holder.txtStatus.setText(status.substring(0, 1).toUpperCase() + status.substring(1));
            
            // Set status badge background based on status
            switch (status) {
                case "approved":
                case "completed":
                case "resolved":
                    holder.txtStatus.setBackgroundResource(R.drawable.badge_status_approved);
                    break;
                case "rejected":
                case "cancelled":
                    holder.txtStatus.setBackgroundResource(R.drawable.badge_status_rejected);
                    break;
                case "pending":
                default:
                    holder.txtStatus.setBackgroundResource(R.drawable.badge_status_pending);
                    break;
            }
        }

        // Show/hide delete button based on resolved status
        boolean isResolved = isResolvedStatus(status);
        if (holder.btnDeleteContainer != null) {
            holder.btnDeleteContainer.setVisibility(isResolved ? View.VISIBLE : View.GONE);
        }
        if (holder.btnDelete != null) {
            holder.btnDelete.setEnabled(isResolved);
            holder.btnDelete.setVisibility(isResolved ? View.VISIBLE : View.GONE);
            
            // Set click listener for delete button
            holder.btnDelete.setOnClickListener(v -> {
                if (isResolved && deleteClickListener != null) {
                    deleteClickListener.onDeleteClick(report);
                } else {
                    Toast.makeText(holder.itemView.getContext(), 
                        "Cannot delete. Waste is not resolved yet.", 
                        Toast.LENGTH_SHORT).show();
                }
            });
        }

        // Set location (remove "Location: " prefix)
        String location = report.getLocation() != null ? report.getLocation() : "Unknown location";
        if (holder.txtLocation != null) {
            holder.txtLocation.setText(location);
        }

        // Set risk level if available
        if (report.getRisk() != null && !report.getRisk().isEmpty()) {
            if (holder.riskContainer != null) {
                holder.riskContainer.setVisibility(View.VISIBLE);
            }
            if (holder.txtRisk != null) {
                holder.txtRisk.setText(report.getRisk());
            }
        } else {
            if (holder.riskContainer != null) {
                holder.riskContainer.setVisibility(View.GONE);
            }
        }

        // Load image with Glide
        if (holder.imgPreview != null) {
            if (report.getImageUrl() != null && !report.getImageUrl().isEmpty()) {
                Glide.with(holder.itemView.getContext())
                        .load(report.getImageUrl())
                        .placeholder(R.drawable.report_image_bg)
                        .error(R.drawable.report_image_bg)
                        .centerCrop()
                        .into(holder.imgPreview);
            } else {
                holder.imgPreview.setImageResource(android.R.drawable.ic_menu_gallery);
                holder.imgPreview.setBackgroundResource(R.drawable.report_image_bg);
            }
        }
        
        // Set up View on Map button
        if (holder.btnViewOnMap != null) {
            holder.btnViewOnMap.setOnClickListener(v -> {
                // Open MapActivity to show the location
                Context context = holder.itemView.getContext();
                if (context instanceof Activity) {
                    // Pass the report coordinates to the MapActivity
                    Intent intent = new Intent(context, MapActivity.class);
                    intent.putExtra("latitude", report.getLatitude());
                    intent.putExtra("longitude", report.getLongitude());
                    intent.putExtra("title", report.getCategory() != null ? report.getCategory() : "Waste Report");
                    intent.putExtra("snippet", report.getLocation() != null ? report.getLocation() : "Location not specified");
                    context.startActivity(intent);
                }
            });
        }
    }

    @Override
    public int getItemCount() {
        return reportsList != null ? reportsList.size() : 0;
    }

    // Helper method to check if status is resolved
    private boolean isResolvedStatus(String status) {
        if (status == null) return false;
        status = status.toLowerCase().trim();
        return status.equals("resolved") || 
               status.equals("approved") || 
               status.equals("completed");
    }
    
    // Map initialization removed as per requirements

    public static class ViewHolder extends RecyclerView.ViewHolder {

        TextView txtCategory, txtDescription, txtStatus, txtLocation, txtRisk;
        ImageView imgPreview;
        MaterialButton btnDelete;
        Button btnViewOnMap;
        LinearLayout riskContainer, btnDeleteContainer;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);

            txtCategory = itemView.findViewById(R.id.txtCategory);
            txtDescription = itemView.findViewById(R.id.txtDescription);
            txtStatus = itemView.findViewById(R.id.txtStatus);
            txtLocation = itemView.findViewById(R.id.txtLocation);
            imgPreview = itemView.findViewById(R.id.imgPreview);
            riskContainer = itemView.findViewById(R.id.riskContainer);
            txtRisk = itemView.findViewById(R.id.txtRisk);
            btnDelete = itemView.findViewById(R.id.btnDelete);
            btnViewOnMap = itemView.findViewById(R.id.btnViewOnMap);
            btnDeleteContainer = itemView.findViewById(R.id.btnDeleteContainer);
        }
    }
}
