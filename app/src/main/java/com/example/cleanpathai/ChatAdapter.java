package com.example.cleanpathai;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_TEXT = 0;
    private static final int TYPE_VOICE = 1;

    private List<ChatMessage> messages;
    private Context context;
    private VoiceMessageListener voiceListener;

    public interface VoiceMessageListener {
        void onPlayPauseClick(String audioPath, int position);
        boolean isPlaying(int position);
        int getCurrentPosition(int position);
        int getDuration(int position);
    }

    public ChatAdapter(Context context, List<ChatMessage> messages) {
        this.context = context;
        this.messages = messages;
    }

    public void setVoiceMessageListener(VoiceMessageListener listener) {
        this.voiceListener = listener;
    }

    @Override
    public int getItemViewType(int position) {
        ChatMessage msg = messages.get(position);
        return msg.isVoiceMessage() ? TYPE_VOICE : TYPE_TEXT;
    }

    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        if (viewType == TYPE_VOICE) {
            View view = LayoutInflater.from(context).inflate(R.layout.voice_message_item, parent, false);
            return new VoiceViewHolder(view);
        } else {
            View view = LayoutInflater.from(context).inflate(R.layout.chat_message_item, parent, false);
            return new ChatViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        ChatMessage msg = messages.get(position);

        if (holder instanceof VoiceViewHolder) {
            VoiceViewHolder voiceHolder = (VoiceViewHolder) holder;
            bindVoiceMessage(voiceHolder, msg, position);
        } else if (holder instanceof ChatViewHolder) {
            ChatViewHolder chatHolder = (ChatViewHolder) holder;
            bindTextMessage(chatHolder, msg);
        }
    }

    private void bindTextMessage(ChatViewHolder holder, ChatMessage msg) {
        holder.messageText.setText(msg.getMessage());

        // Set layout parameters
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );

        // Change bubble depending on who sent the message
        if (msg.isUser()) {
            // User message - right aligned, teal gradient
            holder.bubbleParent.setBackgroundResource(R.drawable.chat_bubble_user_modern);
            params.gravity = android.view.Gravity.END;
            holder.messageText.setTextColor(context.getResources().getColor(android.R.color.white));
        } else {
            // AI message - left aligned, white with border
            holder.bubbleParent.setBackgroundResource(R.drawable.chat_bubble_ai_modern);
            params.gravity = android.view.Gravity.START;
            holder.messageText.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        }

        holder.bubbleParent.setLayoutParams(params);
    }

    private void bindVoiceMessage(VoiceViewHolder holder, ChatMessage msg, int position) {
        // Format duration
        int duration = msg.getDuration();
        String durationText = String.format("%d:%02d", duration / 60, duration % 60);
        holder.voiceDuration.setText(durationText);

        // Set layout gravity and background based on sender
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );

        if (msg.isUser()) {
            params.gravity = android.view.Gravity.END;
            holder.voiceBubbleParent.setBackgroundResource(R.drawable.voice_message_bubble);
            holder.voiceDuration.setTextColor(context.getResources().getColor(android.R.color.white, null));
            holder.btnPlayPause.setColorFilter(context.getResources().getColor(android.R.color.white, null));
        } else {
            params.gravity = android.view.Gravity.START;
            holder.voiceBubbleParent.setBackgroundResource(R.drawable.voice_message_bubble_ai);
            int tealColor = context.getResources().getColor(R.color.text_primary, null);
            holder.voiceDuration.setTextColor(tealColor);
            holder.btnPlayPause.setColorFilter(tealColor);
        }
        holder.voiceBubbleParent.setLayoutParams(params);

        // Update play/pause button and progress
        if (voiceListener != null) {
            boolean isPlaying = voiceListener.isPlaying(position);
            holder.btnPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause_voice : R.drawable.ic_play_voice);

            int currentPos = voiceListener.getCurrentPosition(position);
            int totalDuration = voiceListener.getDuration(position);
            if (totalDuration > 0) {
                int progress = (int) ((currentPos * 100.0) / totalDuration);
                holder.voiceProgress.setProgress(progress);
            }

            holder.btnPlayPause.setOnClickListener(v -> {
                if (voiceListener != null) {
                    voiceListener.onPlayPauseClick(msg.getAudioPath(), position);
                }
            });
        }
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    public static class ChatViewHolder extends RecyclerView.ViewHolder {
        TextView messageText;
        LinearLayout bubbleParent;

        public ChatViewHolder(View itemView) {
            super(itemView);
            messageText = itemView.findViewById(R.id.messageText);
            bubbleParent = itemView.findViewById(R.id.bubbleParent);
        }
    }

    public static class VoiceViewHolder extends RecyclerView.ViewHolder {
        LinearLayout voiceBubbleParent;
        android.widget.ImageButton btnPlayPause;
        TextView voiceDuration;
        android.widget.ProgressBar voiceProgress;
        View divider;

        public VoiceViewHolder(View itemView) {
            super(itemView);
            voiceBubbleParent = itemView.findViewById(R.id.voiceBubbleParent);
            btnPlayPause = itemView.findViewById(R.id.btnPlayPause);
            voiceDuration = itemView.findViewById(R.id.voiceDuration);
            voiceProgress = itemView.findViewById(R.id.voiceProgress);
            divider = itemView.findViewById(R.id.divider);
        }
    }
}
