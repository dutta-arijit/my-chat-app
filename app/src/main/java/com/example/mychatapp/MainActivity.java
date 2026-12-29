package com.example.mychatapp;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.FrameLayout;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

public class MainActivity extends AppCompatActivity {
    private ChatDbHelper db;
    private ChatAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        db = new ChatDbHelper(this);

        RecyclerView rvChats = findViewById(R.id.rvChats);
        rvChats.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ChatAdapter(db.getAllChats(), this::openChat);
        rvChats.setAdapter(adapter);

        FloatingActionButton fab = findViewById(R.id.fabNewChat);
        fab.setOnClickListener(v -> showNewChatDialog());
    }

    @Override
    protected void onResume() {
        super.onResume();
        adapter.updateData(db.getAllChats());
    }

    private void openChat(ChatDbHelper.ChatItem chat) {
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra("chat_id", chat.id);
        intent.putExtra("chat_name", chat.name);
        intent.putExtra("avatar_color", chat.avatarColor);
        startActivity(intent);
    }

    private void showNewChatDialog() {
        EditText input = new EditText(this);
        input.setHint("Contact name");
        input.setTextColor(0xFFE9EDEF);
        input.setHintTextColor(0xFF8696A0);
        input.setSingleLine(true);

        FrameLayout container = new FrameLayout(this);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        new AlertDialog.Builder(this)
                .setTitle("New Chat")
                .setView(container)
                .setPositiveButton("Start", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (!name.isEmpty()) {
                        ChatDbHelper.ChatItem created = db.createChat(name);
                        adapter.updateData(db.getAllChats());
                        openChat(created);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
