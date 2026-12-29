package com.example.mychatapp;

import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ChatViewHolder> {
    public interface OnChatClickListener { void onChatClick(ChatDbHelper.ChatItem chat); }
    public interface OnChatLongClickListener { void onChatLongClick(ChatDbHelper.ChatItem chat); }

    private List<ChatDbHelper.ChatItem> chats;
    private final OnChatClickListener clickListener;
    private final OnChatLongClickListener longClickListener;

    public ChatAdapter(List<ChatDbHelper.ChatItem> chats, OnChatClickListener clickListener, OnChatLongClickListener longClickListener) {
        this.chats = chats;
        this.clickListener = clickListener;
        this.longClickListener = longClickListener;
    }

    public void updateData(List<ChatDbHelper.ChatItem> newChats) {
        this.chats = newChats;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ChatViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat, parent, false);
        return new ChatViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatViewHolder holder, int position) {
        ChatDbHelper.ChatItem chat = chats.get(position);
        holder.tvAvatar.setText(ChatDbHelper.getInitials(chat.name));
        GradientDrawable bg = (GradientDrawable) holder.tvAvatar.getBackground().mutate();
        bg.setColor(chat.avatarColor);

        holder.vOnlineDot.setVisibility(chat.isOnline ? View.VISIBLE : View.GONE);
        holder.tvName.setText(chat.name);
        holder.tvLastMsg.setText(chat.lastMessage);
        holder.tvTime.setText(chat.lastTime);
        holder.tvLastTick.setVisibility(chat.lastIsSent ? View.VISIBLE : View.GONE);
        holder.ivPin.setVisibility(chat.isPinned ? View.VISIBLE : View.GONE);

        if (chat.unreadCount > 0) {
            holder.tvUnreadBadge.setVisibility(View.VISIBLE);
            holder.tvUnreadBadge.setText(String.valueOf(chat.unreadCount));
            holder.tvTime.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.accent_green));
        } else {
            holder.tvUnreadBadge.setVisibility(View.GONE);
            holder.tvTime.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_secondary));
        }

        holder.itemView.setOnClickListener(v -> clickListener.onChatClick(chat));
        holder.itemView.setOnLongClickListener(v -> {
            longClickListener.onChatLongClick(chat);
            return true;
        });
    }

    @Override
    public int getItemCount() { return chats.size(); }

    static class ChatViewHolder extends RecyclerView.ViewHolder {
        TextView tvAvatar, tvName, tvLastMsg, tvTime, tvLastTick, tvUnreadBadge;
        View vOnlineDot;
        ImageView ivPin;

        ChatViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAvatar = itemView.findViewById(R.id.tvAvatar);
            vOnlineDot = itemView.findViewById(R.id.vOnlineDot);
            tvName = itemView.findViewById(R.id.tvName);
            tvLastMsg = itemView.findViewById(R.id.tvLastMsg);
            tvTime = itemView.findViewById(R.id.tvTime);
            tvLastTick = itemView.findViewById(R.id.tvLastTick);
            ivPin = itemView.findViewById(R.id.ivPin);
            tvUnreadBadge = itemView.findViewById(R.id.tvUnreadBadge);
        }
    }
}
