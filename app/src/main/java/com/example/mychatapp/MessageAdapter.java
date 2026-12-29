package com.example.mychatapp;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.MsgViewHolder> {
    private static final int TYPE_RECEIVED = 0;
    private static final int TYPE_SENT = 1;

    private final List<ChatDbHelper.MessageItem> messages;

    public MessageAdapter(List<ChatDbHelper.MessageItem> messages) {
        this.messages = messages;
    }

    @Override
    public int getItemViewType(int position) {
        return messages.get(position).isSent ? TYPE_SENT : TYPE_RECEIVED;
    }

    @NonNull
    @Override
    public MsgViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = (viewType == TYPE_SENT) ? R.layout.item_message_sent : R.layout.item_message_received;
        View v = LayoutInflater.from(parent.getContext()).inflate(layout, parent, false);
        return new MsgViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull MsgViewHolder holder, int position) {
        ChatDbHelper.MessageItem msg = messages.get(position);
        holder.tvMsgText.setText(msg.text);
        holder.tvMsgTime.setText(msg.timeText);
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    public void addMessage(ChatDbHelper.MessageItem msg) {
        messages.add(msg);
        notifyItemInserted(messages.size() - 1);
    }

    static class MsgViewHolder extends RecyclerView.ViewHolder {
        TextView tvMsgText, tvMsgTime;

        MsgViewHolder(@NonNull View itemView) {
            super(itemView);
            tvMsgText = itemView.findViewById(R.id.tvMsgText);
            tvMsgTime = itemView.findViewById(R.id.tvMsgTime);
        }
    }
}
