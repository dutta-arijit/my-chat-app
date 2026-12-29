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
    private int animatePos = -1;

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
        return new MsgViewHolder(LayoutInflater.from(parent.getContext()).inflate(layout, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull MsgViewHolder h, int position) {
        h.itemView.setTranslationX(0f);
        ChatDbHelper.MessageItem msg = messages.get(position);
        boolean isFirstOfDate = (position == 0) || !msg.dateLabel.equals(messages.get(position - 1).dateLabel);
        boolean samePrev = (position > 0) && !isFirstOfDate && (messages.get(position - 1).isSent == msg.isSent);

        h.tvDatePill.setVisibility(isFirstOfDate ? View.VISIBLE : View.GONE);
        if (isFirstOfDate) h.tvDatePill.setText(msg.dateLabel);

        if (msg.isSent) h.llBubble.setBackgroundResource(samePrev ? R.drawable.bg_bubble_sent_mid : R.drawable.bg_bubble_sent);
        else h.llBubble.setBackgroundResource(samePrev ? R.drawable.bg_bubble_received_mid : R.drawable.bg_bubble_received);

        h.tvMsgText.setText(msg.text);
        h.tvMsgTime.setText(msg.timeText);
        h.tvEdited.setVisibility(msg.isEdited ? View.VISIBLE : View.GONE);

        if (msg.replyToText != null && !msg.replyToText.isEmpty()) {
            h.llQuoteBox.setVisibility(View.VISIBLE);
            h.tvQuoteSender.setText(msg.replyToSender != null ? msg.replyToSender : "Reply");
            h.tvQuoteText.setText(msg.replyToText);
        } else {
            h.llQuoteBox.setVisibility(View.GONE);
        }

        if (msg.reaction != null && !msg.reaction.isEmpty()) {
            h.tvReaction.setVisibility(View.VISIBLE);
            h.tvReaction.setText(msg.reaction);
        } else {
            h.tvReaction.setVisibility(View.GONE);
        }

        if (position == animatePos) {
            h.llBubble.setAlpha(0f);
            h.llBubble.setTranslationY(24f);
            h.llBubble.animate().alpha(1f).translationY(0f).setDuration(190).start();
            animatePos = -1;
        } else {
            h.llBubble.setAlpha(1f);
            h.llBubble.setTranslationY(0f);
        }

        h.itemView.setOnLongClickListener(v -> {
            int pos = h.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) longClickListener.onMessageLongClick(messages.get(pos), pos);
            return true;
        });
    }

    @Override
    public int getItemCount() { return messages.size(); }

    public ChatDbHelper.MessageItem getMessageAt(int pos) { return messages.get(pos); }

    public void addMessage(ChatDbHelper.MessageItem msg) {
        messages.add(msg);
        animatePos = messages.size() - 1;
        notifyItemInserted(animatePos);
    }

    public void removeMessageAt(int pos) {
        messages.remove(pos);
        notifyItemRemoved(pos);
        if (pos < messages.size()) notifyItemChanged(pos);
    }

    public void clearAll() {
        messages.clear();
        notifyDataSetChanged();
    }

    static class MsgViewHolder extends RecyclerView.ViewHolder {
        TextView tvDatePill, tvQuoteSender, tvQuoteText, tvMsgText, tvEdited, tvMsgTime, tvReaction;
        LinearLayout llBubble, llQuoteBox;

        MsgViewHolder(@NonNull View v) {
            super(v);
            tvDatePill = v.findViewById(R.id.tvDatePill);
            llBubble = v.findViewById(R.id.llBubble);
            llQuoteBox = v.findViewById(R.id.llQuoteBox);
            tvQuoteSender = v.findViewById(R.id.tvQuoteSender);
            tvQuoteText = v.findViewById(R.id.tvQuoteText);
            tvMsgText = v.findViewById(R.id.tvMsgText);
            tvEdited = v.findViewById(R.id.tvEdited);
            tvMsgTime = v.findViewById(R.id.tvMsgTime);
            tvReaction = v.findViewById(R.id.tvReaction);
        }
    }
}
