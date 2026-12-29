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
        boolean isFirstOfDate = (position == 0) || !msg.dateLabel.equals(messages.get(position - 1).dateLabel);
        boolean sameSenderAsPrev = (position > 0) && !isFirstOfDate && (messages.get(position - 1).isSent == msg.isSent);

        if (isFirstOfDate) {
            holder.tvDatePill.setVisibility(View.VISIBLE);
            holder.tvDatePill.setText(msg.dateLabel);
        } else {
            holder.tvDatePill.setVisibility(View.GONE);
        }

        if (msg.isSent) {
            holder.llBubble.setBackgroundResource(sameSenderAsPrev ? R.drawable.bg_bubble_sent_mid : R.drawable.bg_bubble_sent);
        } else {
            holder.llBubble.setBackgroundResource(sameSenderAsPrev ? R.drawable.bg_bubble_received_mid : R.drawable.bg_bubble_received);
        }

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
        if (position < messages.size()) notifyItemChanged(position);
    }

    public void clearAll() {
        messages.clear();
        notifyDataSetChanged();
    }

    static class MsgViewHolder extends RecyclerView.ViewHolder {
        TextView tvDatePill, tvQuoteSender, tvQuoteText, tvMsgText, tvMsgTime;
        LinearLayout llBubble, llQuoteBox;

        MsgViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDatePill = itemView.findViewById(R.id.tvDatePill);
            llBubble = itemView.findViewById(R.id.llBubble);
            llQuoteBox = itemView.findViewById(R.id.llQuoteBox);
            tvQuoteSender = itemView.findViewById(R.id.tvQuoteSender);
            tvQuoteText = itemView.findViewById(R.id.tvQuoteText);
            tvMsgText = itemView.findViewById(R.id.tvMsgText);
            tvMsgTime = itemView.findViewById(R.id.tvMsgTime);
        }
    }
}
