package com.example.mychatapp;

import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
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
        holder.tvName.setText(chat.name);
        holder.tvLastMsg.setText(chat.lastMessage);
        holder.tvTime.setText(chat.lastTime);
        holder.itemView.setOnClickListener(v -> clickListener.onChatClick(chat));
        holder.itemView.setOnLongClickListener(v -> {
            longClickListener.onChatLongClick(chat);
            return true;
        });
    }

    @Override
    public int getItemCount() { return chats.size(); }

    static class ChatViewHolder extends RecyclerView.ViewHolder {
        TextView tvAvatar, tvName, tvLastMsg, tvTime;
        ChatViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAvatar = itemView.findViewById(R.id.tvAvatar);
            tvName = itemView.findViewById(R.id.tvName);
            tvLastMsg = itemView.findViewById(R.id.tvLastMsg);
            tvTime = itemView.findViewById(R.id.tvTime);
        }
    }
}
