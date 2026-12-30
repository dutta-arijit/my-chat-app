package com.example.mychatapp;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import java.io.File;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.MsgViewHolder> {
    public interface Listener {
        void onLongClick(ChatDbHelper.MessageItem msg, int pos);
        void onDoubleTap(ChatDbHelper.MessageItem msg, int pos);
        void onToggleSelect(ChatDbHelper.MessageItem msg, int pos);
        void onQuoteClick(String quoteText);
        void onPhotoClick(String path);
    }

    private static final int TYPE_RECEIVED = 0, TYPE_SENT = 1;
    private static final LruCache<String, Bitmap> IMG_CACHE = new LruCache<>(16);
    private final List<ChatDbHelper.MessageItem> messages;
    private final Set<Long> selectedIds = new HashSet<>();
    private final boolean isGroup;
    private final Listener listener;
    private float fontSizeSp = 15f;
    private int animatePos = -1, highlightPos = -1;
    private long playingMsgId = -1;
    private final Handler playHandler = new Handler(Looper.getMainLooper());
    private Runnable stopPlayTask;

    public MessageAdapter(List<ChatDbHelper.MessageItem> messages, boolean isGroup, float fontSizeSp, Listener listener) {
        this.messages = messages; this.isGroup = isGroup; this.fontSizeSp = fontSizeSp; this.listener = listener;
    }

    public void setSelectedIds(Set<Long> ids) { selectedIds.clear(); selectedIds.addAll(ids); notifyDataSetChanged(); }

    public void flashPosition(int pos) {
        highlightPos = pos; notifyItemChanged(pos);
        playHandler.postDelayed(() -> { int p = highlightPos; highlightPos = -1; if (p >= 0 && p < messages.size()) notifyItemChanged(p); }, 950);
    }

    public int findIndexById(long id) { for (int i = 0; i < messages.size(); i++) if (messages.get(i).id == id) return i; return -1; }
    public int findIndexByText(String text) { for (int i = messages.size() - 1; i >= 0; i--) if (text.equals(messages.get(i).text)) return i; return -1; }
    public List<ChatDbHelper.MessageItem> getMessages() { return messages; }
    @Override public int getItemViewType(int position) { return messages.get(position).isSent ? TYPE_SENT : TYPE_RECEIVED; }

    @NonNull @Override
    public MsgViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = (viewType == TYPE_SENT) ? R.layout.item_message_sent : R.layout.item_message_received;
        return new MsgViewHolder(LayoutInflater.from(parent.getContext()).inflate(layout, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull MsgViewHolder h, int position) {
        h.itemView.setTranslationX(0f);
        ChatDbHelper.MessageItem msg = messages.get(position);
        boolean isFirstDate = (position == 0) || !msg.dateLabel.equals(messages.get(position - 1).dateLabel);
        boolean samePrev = false;
        if (position > 0 && !isFirstDate) {
            ChatDbHelper.MessageItem prev = messages.get(position - 1);
            if (prev.isSent == msg.isSent) samePrev = msg.isSent || !isGroup || Objects.equals(prev.senderName, msg.senderName);
        }

        if (selectedIds.contains(msg.id)) h.llRowRoot.setBackgroundColor(ContextCompat.getColor(h.itemView.getContext(), R.color.row_selected));
        else if (position == highlightPos) h.llRowRoot.setBackgroundColor(0x332684FF);
        else h.llRowRoot.setBackgroundColor(Color.TRANSPARENT);

        h.tvDatePill.setVisibility(isFirstDate ? View.VISIBLE : View.GONE);
        if (isFirstDate) h.tvDatePill.setText(msg.dateLabel);

        if (msg.isSent) h.llBubble.setBackgroundResource(samePrev ? R.drawable.bg_bubble_sent_mid : R.drawable.bg_bubble_sent);
        else {
            h.llBubble.setBackgroundResource(samePrev ? R.drawable.bg_bubble_received_mid : R.drawable.bg_bubble_received);
            if (h.tvSenderAvatar != null && h.tvSenderName != null) {
                if (isGroup) {
                    String sName = (msg.senderName != null && !msg.senderName.isEmpty()) ? msg.senderName : "Member";
                    int sCol = ChatDbHelper.colorForName(sName);
                    if (!samePrev) {
                        h.tvSenderAvatar.setVisibility(View.VISIBLE); h.tvSenderAvatar.setText(ChatDbHelper.getInitials(sName));
                        ((GradientDrawable) h.tvSenderAvatar.getBackground().mutate()).setColor(sCol);
                        h.tvSenderName.setVisibility(View.VISIBLE); h.tvSenderName.setText(sName); h.tvSenderName.setTextColor(sCol);
                    } else { h.tvSenderAvatar.setVisibility(View.INVISIBLE); h.tvSenderName.setVisibility(View.GONE); }
                } else { h.tvSenderAvatar.setVisibility(View.GONE); h.tvSenderName.setVisibility(View.GONE); }
            }
        }

        boolean isPhoto = "photo".equals(msg.msgType) && msg.mediaUri != null && new File(msg.mediaUri).exists();
        boolean isVoice = "voice".equals(msg.msgType);

        if (isPhoto) {
            h.ivPhoto.setVisibility(View.VISIBLE); h.ivPhoto.setClipToOutline(true);
            Bitmap bmp = IMG_CACHE.get(msg.mediaUri);
            if (bmp == null) { bmp = BitmapFactory.decodeFile(msg.mediaUri); if (bmp != null) IMG_CACHE.put(msg.mediaUri, bmp); }
            h.ivPhoto.setImageBitmap(bmp);
            h.ivPhoto.setOnClickListener(v -> {
                if (!selectedIds.isEmpty()) { int p = h.getBindingAdapterPosition(); if (p != RecyclerView.NO_POSITION) listener.onToggleSelect(messages.get(p), p); }
                else listener.onPhotoClick(msg.mediaUri);
            });
            h.tvMsgText.setVisibility("Photo".equals(msg.text) ? View.GONE : View.VISIBLE);
        } else { h.ivPhoto.setVisibility(View.GONE); h.tvMsgText.setVisibility(isVoice ? View.GONE : View.VISIBLE); }

        if (isVoice) {
            h.llVoicePlayer.setVisibility(View.VISIBLE);
            boolean playing = (playingMsgId == msg.id);
            h.btnVoicePlay.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
            h.tvVoiceWave.setText(playing ? "▆▃▇▅▂▆▄▇▂▅" : "▂▄▆▃▇▅▂▆▄▃");
            h.tvVoiceDur.setText(msg.mediaUri != null && !msg.mediaUri.isEmpty() ? msg.mediaUri : "0:04");
            h.btnVoicePlay.setOnClickListener(v -> toggleVoicePlay(msg.id));
        } else h.llVoicePlayer.setVisibility(View.GONE);

        h.tvMsgText.setText(msg.text); h.tvMsgText.setTextSize(fontSizeSp);
        h.tvMsgTime.setText(msg.timeText);
        h.tvFocused.setVisibility(msg.isFocused ? View.VISIBLE : View.GONE);
        h.tvEdited.setVisibility(msg.isEdited ? View.VISIBLE : View.GONE);

        if (msg.replyToText != null && !msg.replyToText.isEmpty()) {
            h.llQuoteBox.setVisibility(View.VISIBLE);
            h.tvQuoteSender.setText(msg.replyToSender != null ? msg.replyToSender : "Reply");
            h.tvQuoteText.setText(msg.replyToText);
            h.llQuoteBox.setOnClickListener(v -> listener.onQuoteClick(msg.replyToText));
        } else h.llQuoteBox.setVisibility(View.GONE);

        if (msg.reaction != null && !msg.reaction.isEmpty()) { h.tvReaction.setVisibility(View.VISIBLE); h.tvReaction.setText(msg.reaction); }
        else h.tvReaction.setVisibility(View.GONE);

        if (position == animatePos) {
            h.llBubble.setAlpha(0f); h.llBubble.setScaleX(0.92f); h.llBubble.setScaleY(0.92f); h.llBubble.setTranslationY(18f);
            h.llBubble.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f).setDuration(220).setInterpolator(new DecelerateInterpolator()).start();
            animatePos = -1;
        } else { h.llBubble.setAlpha(1f); h.llBubble.setScaleX(1f); h.llBubble.setScaleY(1f); h.llBubble.setTranslationY(0f); }

        h.llBubble.setOnClickListener(v -> {
            int pos = h.getBindingAdapterPosition(); if (pos == RecyclerView.NO_POSITION) return;
            if (!selectedIds.isEmpty()) { listener.onToggleSelect(messages.get(pos), pos); return; }
            long now = System.currentTimeMillis();
            if (now - h.lastTapTime < 280) { listener.onDoubleTap(messages.get(pos), pos); h.lastTapTime = 0; }
            else h.lastTapTime = now;
        });
        h.llRowRoot.setOnClickListener(v -> {
            if (!selectedIds.isEmpty()) { int pos = h.getBindingAdapterPosition(); if (pos != RecyclerView.NO_POSITION) listener.onToggleSelect(messages.get(pos), pos); }
        });
        h.llBubble.setOnLongClickListener(v -> {
            int pos = h.getBindingAdapterPosition(); if (pos == RecyclerView.NO_POSITION) return true;
            if (!selectedIds.isEmpty()) listener.onToggleSelect(messages.get(pos), pos);
            else listener.onLongClick(messages.get(pos), pos);
            return true;
        });
    }

    private void toggleVoicePlay(long id) {
        if (stopPlayTask != null) playHandler.removeCallbacks(stopPlayTask);
        if (playingMsgId == id) { playingMsgId = -1; notifyDataSetChanged(); return; }
        playingMsgId = id; notifyDataSetChanged();
        stopPlayTask = () -> { playingMsgId = -1; notifyDataSetChanged(); };
        playHandler.postDelayed(stopPlayTask, 3500);
    }

    @Override public int getItemCount() { return messages.size(); }
    public ChatDbHelper.MessageItem getMessageAt(int pos) { return messages.get(pos); }
    public void addMessage(ChatDbHelper.MessageItem msg) { messages.add(msg); animatePos = messages.size() - 1; notifyItemInserted(animatePos); }
    public void removeMessageAt(int pos) { messages.remove(pos); notifyItemRemoved(pos); if (pos < messages.size()) notifyItemChanged(pos); }
    public void removeMessagesByIds(Set<Long> ids) { messages.removeIf(m -> ids.contains(m.id)); notifyDataSetChanged(); }
    public void clearAll() { messages.clear(); notifyDataSetChanged(); }

    static class MsgViewHolder extends RecyclerView.ViewHolder {
        LinearLayout llRowRoot, llBubble, llQuoteBox, llVoicePlayer;
        TextView tvDatePill, tvSenderAvatar, tvSenderName, tvQuoteSender, tvQuoteText, tvVoiceWave, tvVoiceDur, tvMsgText, tvFocused, tvEdited, tvMsgTime, tvReaction;
        ImageView ivPhoto; ImageButton btnVoicePlay; long lastTapTime = 0;
        MsgViewHolder(@NonNull View v) {
            super(v);
            llRowRoot = v.findViewById(R.id.llRowRoot); tvDatePill = v.findViewById(R.id.tvDatePill);
            tvSenderAvatar = v.findViewById(R.id.tvSenderAvatar); tvSenderName = v.findViewById(R.id.tvSenderName);
            llBubble = v.findViewById(R.id.llBubble); llQuoteBox = v.findViewById(R.id.llQuoteBox);
            tvQuoteSender = v.findViewById(R.id.tvQuoteSender); tvQuoteText = v.findViewById(R.id.tvQuoteText);
            ivPhoto = v.findViewById(R.id.ivPhoto); llVoicePlayer = v.findViewById(R.id.llVoicePlayer);
            btnVoicePlay = v.findViewById(R.id.btnVoicePlay); tvVoiceWave = v.findViewById(R.id.tvVoiceWave);
            tvVoiceDur = v.findViewById(R.id.tvVoiceDur); tvMsgText = v.findViewById(R.id.tvMsgText);
            tvFocused = v.findViewById(R.id.tvFocused); tvEdited = v.findViewById(R.id.tvEdited);
            tvMsgTime = v.findViewById(R.id.tvMsgTime); tvReaction = v.findViewById(R.id.tvReaction);
        }
    }
}
