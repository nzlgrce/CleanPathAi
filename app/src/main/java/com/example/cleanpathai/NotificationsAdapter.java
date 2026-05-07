package com.example.cleanpathai;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class NotificationsAdapter extends RecyclerView.Adapter<NotificationsAdapter.ViewHolder> {

    private List<NotificationModel> notificationsList;
    private NotificationsActivity activity;

    public NotificationsAdapter(List<NotificationModel> notificationsList, NotificationsActivity activity) {
        this.notificationsList = notificationsList;
        this.activity = activity;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_notification, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        NotificationModel notification = notificationsList.get(position);
        
        holder.tvTitle.setText(notification.getTitle());
        holder.tvMessage.setText(notification.getMessage());
        holder.tvTime.setText(formatTime(notification.getTimestamp()));

        // Style based on notification type
        String type = notification.getType();
        int iconRes = R.drawable.ic_notification;
        int backgroundRes = R.drawable.btn_card;
        
        if (type != null) {
            switch (type) {
                case "report_submitted":
                    // Report submitted notification - green/success style
                    backgroundRes = R.drawable.notification_item_received;
                    iconRes = R.drawable.ic_info;
                    break;
                case "report_received":
                    backgroundRes = R.drawable.notification_item_received;
                    iconRes = R.drawable.ic_info; // You can create custom icons
                    break;
                case "report_processing":
                    backgroundRes = R.drawable.notification_item_processing;
                    iconRes = R.drawable.ic_info;
                    break;
                case "report_resolved":
                    backgroundRes = R.drawable.notification_item_resolved;
                    iconRes = R.drawable.ic_info;
                    break;
                case "daily_tip":
                    // Daily tip notifications have special styling
                    backgroundRes = R.drawable.notification_item_received; // Use received style for tips
                    iconRes = R.drawable.ic_info; // Or create ic_tip icon
                    break;
                default:
                    backgroundRes = R.drawable.btn_card;
                    iconRes = R.drawable.ic_notification;
                    break;
            }
        }
        
        holder.itemView.setBackgroundResource(backgroundRes);
        if (holder.ivIcon != null) {
            holder.ivIcon.setImageResource(iconRes);
        }

        // Mark as read when clicked
        holder.itemView.setOnClickListener(v -> {
            if (!notification.isRead()) {
                markAsRead(notification.getId());
                Toast.makeText(activity, "Notification marked as read", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public int getItemCount() {
        return notificationsList.size();
    }

    private String formatTime(long timestamp) {
        long now = System.currentTimeMillis();
        long diff = now - timestamp;
        
        if (diff < 60000) { // Less than 1 minute
            return "Just now";
        } else if (diff < 3600000) { // Less than 1 hour
            return (diff / 60000) + " minutes ago";
        } else if (diff < 86400000) { // Less than 1 day
            return (diff / 3600000) + " hours ago";
        } else {
            SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
            return sdf.format(new Date(timestamp));
        }
    }

    private void markAsRead(String notificationId) {
        if (activity != null) {
            activity.markAsRead(notificationId);
        }
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvMessage, tvTime;
        ImageView ivIcon;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvNotificationTitle);
            tvMessage = itemView.findViewById(R.id.tvNotificationMessage);
            tvTime = itemView.findViewById(R.id.tvNotificationTime);
            ivIcon = itemView.findViewById(R.id.ivNotificationIcon);
        }
    }
}







