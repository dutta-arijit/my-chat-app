package com.example.mychatapp;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ChatViewHolder> {
    public interface Listener {
        void onChatClick(ChatDbHelper.ChatItem chat);
        void onChatLongClick(ChatDbHelper.ChatItem chat);
        void onAvatarClick(ChatDbHelper.ChatItem chat);
    }

    private List<ChatDbHelper.ChatItem> chats;
    private final Set<Long> selectedIds = new HashSet<>();
    private final Listener listener;

    public ChatAdapter(List<ChatDbHelper.ChatItem> chats, Listener listener) {
        this.chats = chats;
        this.listener = listener;
    }

    public void updateData(List<ChatDbHelper.ChatItem> newChats) { this.chats = newChats; notifyDataSetChanged(); }
    public ChatDbHelper.ChatItem getItem(int pos) { return chats.get(pos); }
    public void setSelectedIds(Set<Long> ids) { selectedIds.clear(); selectedIds.addAll(ids); notifyDataSetChanged(); }

    @NonNull
    @Override
    public ChatViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ChatViewHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ChatViewHolder h, int position) {
        ChatDbHelper.ChatItem chat = chats.get(position);
        Context ctx = h.itemView.getContext();

        h.tvAvatar.setText(ChatDbHelper.getInitials(chat.name));
        ((GradientDrawable) h.tvAvatar.getBackground().mutate()).setColor(chat.avatarColor);
        h.vOnlineDot.setVisibility(chat.isOnline && !chat.isGroup ? View.VISIBLE : View.GONE);
        h.ivGroupBadge.setVisibility(chat.isGroup ? View.VISIBLE : View.GONE);
        h.tvName.setText(chat.name);
        h.tvTime.setText(chat.lastTime);
        h.ivMute.setVisibility(chat.isMuted ? View.VISIBLE : View.GONE);
        h.ivPin.setVisibility(chat.isPinned ? View.VISIBLE : View.GONE);

        boolean hasDraft = chat.draftText != null && !chat.draftText.trim().isEmpty();
        if (hasDraft) {
            h.tvLastTick.setVisibility(View.GONE);
            SpannableString ss = new SpannableString("Draft: " + chat.draftText.trim());
            ss.setSpan(new ForegroundColorSpan(ContextCompat.getColor(ctx, R.color.danger_red)), 0, 6, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            h.tvLastMsg.setText(ss);
        } else {
            h.tvLastTick.setVisibility(chat.lastIsSent ? View.VISIBLE : View.GONE);
            h.tvLastMsg.setText(chat.lastMessage);
        }

        if (selectedIds.contains(chat.id)) h.llChatRow.setBackgroundColor(ContextCompat.getColor(ctx, R.color.row_selected));
        else if (chat.unreadCount > 0) h.llChatRow.setBackgroundColor(ContextCompat.getColor(ctx, R.color.unread_highlight));
        else h.llChatRow.setBackgroundColor(Color.TRANSPARENT);

        if (chat.unreadCount > 0) {
            h.tvUnreadBadge.setVisibility(View.VISIBLE);
            h.tvUnreadBadge.setText(String.valueOf(chat.unreadCount));
            h.tvTime.setTextColor(ContextCompat.getColor(ctx, R.color.accent_green));
            if (!hasDraft) {
                h.tvLastMsg.setTextColor(ContextCompat.getColor(ctx, R.color.text_primary));
                h.tvLastMsg.setTypeface(null, Typeface.BOLD);
            }
        } else {
            h.tvUnreadBadge.setVisibility(View.GONE);
            h.tvTime.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary));
            h.tvLastMsg.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary));
            h.tvLastMsg.setTypeface(null, Typeface.NORMAL);
        }

        h.flAvatar.setOnClickListener(v -> listener.onAvatarClick(chat));
        h.itemView.setOnClickListener(v -> listener.onChatClick(chat));
        h.itemView.setOnLongClickListener(v -> { listener.onChatLongClick(chat); return true; });
    }

    @Override public int getItemCount() { return chats.size(); }

    static class ChatViewHolder extends RecyclerView.ViewHolder {
        LinearLayout llChatRow; FrameLayout flAvatar; View vOnlineDot; ImageView ivGroupBadge, ivMute, ivPin;
        TextView tvAvatar, tvName, tvLastMsg, tvTime, tvLastTick, tvUnreadBadge;
        ChatViewHolder(@NonNull View v) {
            super(v);
            llChatRow = v.findViewById(R.id.llChatRow); flAvatar = v.findViewById(R.id.flAvatar);
            tvAvatar = v.findViewById(R.id.tvAvatar); vOnlineDot = v.findViewById(R.id.vOnlineDot);
            ivGroupBadge = v.findViewById(R.id.ivGroupBadge); tvName = v.findViewById(R.id.tvName);
            tvLastMsg = v.findViewById(R.id.tvLastMsg); tvTime = v.findViewById(R.id.tvTime);
            tvLastTick = v.findViewById(R.id.tvLastTick); ivMute = v.findViewById(R.id.ivMute);
            ivPin = v.findViewById(R.id.ivPin); tvUnreadBadge = v.findViewById(R.id.tvUnreadBadge);
        }
    }
}
