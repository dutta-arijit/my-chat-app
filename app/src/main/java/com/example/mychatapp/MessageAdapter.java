package com.example.mychatapp;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.MsgViewHolder> {
    public interface OnMessageLongClickListener { void onMessageLongClick(ChatDbHelper.MessageItem msg, int position); }

    private static final int TYPE_RECEIVED = 0;
    private static final int TYPE_SENT = 1;
    private final List<ChatDbHelper.MessageItem> messages;
    private final OnMessageLongClickListener longClickListener;

    public MessageAdapter(List<ChatDbHelper.MessageItem> messages, OnMessageLongClickListener longClickListener) {
        this.messages = messages;
        this.longClickListener = longClickListener;
    }

    @Override
    public int getItemViewType(int position) { return messages.get(position).isSent ? TYPE_SENT : TYPE_RECEIVED; }

    @NonNull
    @Override
    public MsgViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = (viewType == TYPE_SENT) ? R.layout.item_message_sent : R.layout.item_message_received;
        View v = LayoutInflater.from(parent.getContext()).inflate(layout, parent, false);
        return new MsgViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull MsgViewHolder holder, int position) {
        holder.itemView.setTranslationX(0f);
        ChatDbHelper.MessageItem msg = messages.get(position);
        holder.tvMsgText.setText(msg.text);
        holder.tvMsgTime.setText(msg.timeText);

        if (msg.replyToText != null && !msg.replyToText.isEmpty()) {
            holder.llQuoteBox.setVisibility(View.VISIBLE);
            holder.tvQuoteSender.setText(msg.replyToSender != null ? msg.replyToSender : "Reply");
            holder.tvQuoteText.setText(msg.replyToText);
        } else {
            holder.llQuoteBox.setVisibility(View.GONE);
        }

        holder.itemView.setOnLongClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) longClickListener.onMessageLongClick(messages.get(pos), pos);
            return true;
        });
    }

    @Override
    public int getItemCount() { return messages.size(); }

    public ChatDbHelper.MessageItem getMessageAt(int position) { return messages.get(position); }

    public void addMessage(ChatDbHelper.MessageItem msg) {
        messages.add(msg);
        notifyItemInserted(messages.size() - 1);
    }

    public void removeMessageAt(int position) {
        messages.remove(position);
        notifyItemRemoved(position);
    }

    static class MsgViewHolder extends RecyclerView.ViewHolder {
        LinearLayout llQuoteBox;
        TextView tvQuoteSender, tvQuoteText, tvMsgText, tvMsgTime;
        MsgViewHolder(@NonNull View itemView) {
            super(itemView);
            llQuoteBox = itemView.findViewById(R.id.llQuoteBox);
            tvQuoteSender = itemView.findViewById(R.id.tvQuoteSender);
            tvQuoteText = itemView.findViewById(R.id.tvQuoteText);
            tvMsgText = itemView.findViewById(R.id.tvMsgText);
            tvMsgTime = itemView.findViewById(R.id.tvMsgTime);
        }
    }
}
