package com.example.mychatapp;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private ChatDbHelper db;
    private ChatAdapter adapter;
    private LinearLayout llHeaderNormal, llHeaderSearch;
    private EditText etSearch;
    private ImageButton btnClearSearch;
    private TextView tvEmpty, chipAll, chipUnread, chipPinned;
    private boolean isSearchOpen = false;
    private String activeFilter = "all";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        db = new ChatDbHelper(this);

        llHeaderNormal = findViewById(R.id.llHeaderNormal);
        llHeaderSearch = findViewById(R.id.llHeaderSearch);
        etSearch = findViewById(R.id.etSearch);
        btnClearSearch = findViewById(R.id.btnClearSearch);
        tvEmpty = findViewById(R.id.tvEmpty);
        chipAll = findViewById(R.id.chipAll);
        chipUnread = findViewById(R.id.chipUnread);
        chipPinned = findViewById(R.id.chipPinned);

        RecyclerView rvChats = findViewById(R.id.rvChats);
        rvChats.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ChatAdapter(db.searchChats("", activeFilter), this::openChat, this::showChatOptions);
        rvChats.setAdapter(adapter);

        FloatingActionButton fab = findViewById(R.id.fabNewChat);
        fab.setOnClickListener(v -> showNewChatDialog());
        findViewById(R.id.btnSearch).setOnClickListener(v -> openSearch());
        findViewById(R.id.btnTheme).setOnClickListener(v -> toggleTheme());
        findViewById(R.id.btnCloseSearch).setOnClickListener(v -> closeSearch());
        btnClearSearch.setOnClickListener(v -> etSearch.setText(""));

        chipAll.setOnClickListener(v -> setFilter("all"));
        chipUnread.setOnClickListener(v -> setFilter("unread"));
        chipPinned.setOnClickListener(v -> setFilter("pinned"));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                btnClearSearch.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                refreshChats();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (isSearchOpen) closeSearch();
                else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshChats();
    }

    private void toggleTheme() {
        SharedPreferences prefs = getSharedPreferences("chat_prefs", MODE_PRIVATE);
        boolean nextDark = !prefs.getBoolean("is_dark", true);
        prefs.edit().putBoolean("is_dark", nextDark).apply();
        AppCompatDelegate.setDefaultNightMode(
                nextDark ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
    }

    private void setFilter(String filter) {
        activeFilter = filter;
        styleChip(chipAll, "all".equals(filter));
        styleChip(chipUnread, "unread".equals(filter));
        styleChip(chipPinned, "pinned".equals(filter));
        refreshChats();
    }

    private void styleChip(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_chip_active : R.drawable.bg_chip);
        chip.setTextColor(ContextCompat.getColor(this, active ? R.color.chip_text_active : R.color.text_secondary));
    }

    private void refreshChats() {
        String q = isSearchOpen ? etSearch.getText().toString() : "";
        List<ChatDbHelper.ChatItem> items = db.searchChats(q, activeFilter);
        adapter.updateData(items);
        tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void openSearch() {
        isSearchOpen = true;
        llHeaderNormal.setVisibility(View.GONE);
        llHeaderSearch.setVisibility(View.VISIBLE);
        etSearch.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT);
    }

    private void closeSearch() {
        isSearchOpen = false;
        etSearch.setText("");
        llHeaderSearch.setVisibility(View.GONE);
        llHeaderNormal.setVisibility(View.VISIBLE);
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(etSearch.getWindowToken(), 0);
        refreshChats();
    }

    private void openChat(ChatDbHelper.ChatItem chat) {
        if (chat.unreadCount > 0) db.setUnreadCount(chat.id, 0);
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra("chat_id", chat.id);
        intent.putExtra("chat_name", chat.name);
        intent.putExtra("avatar_color", chat.avatarColor);
        intent.putExtra("is_pinned", chat.isPinned);
        intent.putExtra("is_online", chat.isOnline);
        startActivity(intent);
    }

    private void showChatOptions(ChatDbHelper.ChatItem chat) {
        String pinLabel = chat.isPinned ? "Unpin chat" : "Pin chat";
        String unreadLabel = chat.unreadCount > 0 ? "Mark as read" : "Mark as unread";
        String[] opts = {pinLabel, unreadLabel, "Delete chat"};
        new MaterialAlertDialogBuilder(this)
                .setTitle(chat.name)
                .setItems(opts, (d, which) -> {
                    if (which == 0) {
                        db.setPinned(chat.id, !chat.isPinned);
                        refreshChats();
                    } else if (which == 1) {
                        db.setUnreadCount(chat.id, chat.unreadCount > 0 ? 0 : 1);
                        refreshChats();
                    } else if (which == 2) {
                        db.deleteChat(chat.id);
                        refreshChats();
                    }
                })
                .show();
    }

    private void showNewChatDialog() {
        EditText input = new EditText(this);
        input.setHint("Contact name");
        input.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        input.setHintTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        input.setSingleLine(true);

        FrameLayout container = new FrameLayout(this);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        new MaterialAlertDialogBuilder(this)
                .setTitle("New Chat")
                .setView(container)
                .setPositiveButton("Start", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (!name.isEmpty()) {
                        ChatDbHelper.ChatItem created = db.createChat(name);
                        refreshChats();
                        openChat(created);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
