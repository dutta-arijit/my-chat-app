package com.example.mychatapp;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends AppCompatActivity {
    private ChatDbHelper db;
    private ChatAdapter adapter;
    private LinearLayout llHeaderNormal, llHeaderSelection, llEmpty;
    private EditText etSearch;
    private ImageButton btnClearSearch;
    private TextView tvSelectCount, chipAll, chipUnread, chipPersonal, chipGroups;
    private String activeFilter = "all";
    private final Set<Long> selectedIds = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        db = new ChatDbHelper(this);

        llHeaderNormal = findViewById(R.id.llHeaderNormal);
        llHeaderSelection = findViewById(R.id.llHeaderSelection);
        llEmpty = findViewById(R.id.llEmpty);
        etSearch = findViewById(R.id.etSearch);
        btnClearSearch = findViewById(R.id.btnClearSearch);
        tvSelectCount = findViewById(R.id.tvSelectCount);
        chipAll = findViewById(R.id.chipAll);
        chipUnread = findViewById(R.id.chipUnread);
        chipPersonal = findViewById(R.id.chipPersonal);
        chipGroups = findViewById(R.id.chipGroups);

        RecyclerView rvChats = findViewById(R.id.rvChats);
        rvChats.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ChatAdapter(db.searchChats("", activeFilter), new ChatAdapter.Listener() {
            @Override public void onChatClick(ChatDbHelper.ChatItem chat) {
                if (!selectedIds.isEmpty()) toggleSelect(chat.id);
                else openChat(chat);
            }
            @Override public void onChatLongClick(ChatDbHelper.ChatItem chat) { toggleSelect(chat.id); }
            @Override public void onAvatarClick(ChatDbHelper.ChatItem chat) { showProfileSheet(chat); }
        });
        rvChats.setAdapter(adapter);
        setupChatSwipes(rvChats);

        findViewById(R.id.btnTheme).setOnClickListener(v -> toggleTheme());
        findViewById(R.id.fabNewChat).setOnClickListener(v -> showNewChatSheet());
        btnClearSearch.setOnClickListener(v -> etSearch.setText(""));
        findViewById(R.id.btnCancelSelect).setOnClickListener(v -> clearSelection());
        findViewById(R.id.btnSelPin).setOnClickListener(v -> bulkPin());
        findViewById(R.id.btnSelMute).setOnClickListener(v -> bulkMute());
        findViewById(R.id.btnSelDelete).setOnClickListener(v -> bulkDelete());

        chipAll.setOnClickListener(v -> setFilter("all"));
        chipUnread.setOnClickListener(v -> setFilter("unread"));
        chipPersonal.setOnClickListener(v -> setFilter("personal"));
        chipGroups.setOnClickListener(v -> setFilter("groups"));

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
                if (!selectedIds.isEmpty()) clearSelection();
                else if (etSearch.getText().length() > 0) etSearch.setText("");
                else { setEnabled(false); getOnBackPressedDispatcher().onBackPressed(); }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshChats();
    }

    private void setupChatSwipes(RecyclerView rv) {
        Paint paint = new Paint();
        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(36f);
        textPaint.setFakeBoldText(true);

        ItemTouchHelper.SimpleCallback cb = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override public int getSwipeDirs(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder vh) {
                return selectedIds.isEmpty() ? super.getSwipeDirs(r, vh) : 0;
            }
            @Override public boolean onMove(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder v, @NonNull RecyclerView.ViewHolder t) { return false; }
            @Override public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder vh, float dX, float dY, int state, boolean active) {
                View v = vh.itemView;
                if (dX > 0) {
                    paint.setColor(0xFF00B894);
                    c.drawRect(v.getLeft(), v.getTop(), v.getLeft() + dX, v.getBottom(), paint);
                    if (dX > 90) c.drawText("Pin", v.getLeft() + 48, v.getTop() + (v.getHeight() / 2f) + 12, textPaint);
                } else if (dX < 0) {
                    paint.setColor(0xFFEF4444);
                    c.drawRect(v.getRight() + dX, v.getTop(), v.getRight(), v.getBottom(), paint);
                    if (-dX > 120) c.drawText("Delete", v.getRight() - 160, v.getTop() + (v.getHeight() / 2f) + 12, textPaint);
                }
                super.onChildDraw(c, r, vh, dX, dY, state, active);
            }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) {
                int pos = vh.getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                ChatDbHelper.ChatItem chat = adapter.getItem(pos);
                adapter.notifyItemChanged(pos);
                if (dir == ItemTouchHelper.RIGHT) {
                    db.setPinned(chat.id, !chat.isPinned);
                    Toast.makeText(MainActivity.this, chat.isPinned ? "Unpinned" : "Pinned", Toast.LENGTH_SHORT).show();
                    refreshChats();
                } else {
                    new MaterialAlertDialogBuilder(MainActivity.this)
                            .setTitle("Delete chat?")
                            .setMessage("Delete \"" + chat.name + "\" and all messages?")
                            .setPositiveButton("Delete", (d, w) -> { db.deleteChat(chat.id); refreshChats(); })
                            .setNegativeButton("Cancel", null)
                            .show();
                }
            }
        };
        new ItemTouchHelper(cb).attachToRecyclerView(rv);
    }

    private void toggleSelect(long id) {
        if (selectedIds.contains(id)) selectedIds.remove(id); else selectedIds.add(id);
        boolean active = !selectedIds.isEmpty();
        llHeaderSelection.setVisibility(active ? View.VISIBLE : View.GONE);
        llHeaderNormal.setVisibility(active ? View.GONE : View.VISIBLE);
        tvSelectCount.setText(selectedIds.size() + " selected");
        adapter.setSelectedIds(selectedIds);
    }

    private void clearSelection() {
        selectedIds.clear();
        llHeaderSelection.setVisibility(View.GONE);
        llHeaderNormal.setVisibility(View.VISIBLE);
        adapter.setSelectedIds(selectedIds);
    }

    private void bulkPin() {
        for (long id : selectedIds) db.setPinned(id, true);
        clearSelection(); refreshChats();
    }

    private void bulkMute() {
        for (long id : selectedIds) db.setMuted(id, true);
        clearSelection(); refreshChats();
    }

    private void bulkDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete " + selectedIds.size() + " chats?")
                .setPositiveButton("Delete", (d, w) -> {
                    for (long id : selectedIds) db.deleteChat(id);
                    clearSelection(); refreshChats();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toggleTheme() {
        SharedPreferences prefs = getSharedPreferences("chat_prefs", MODE_PRIVATE);
        boolean nextDark = !prefs.getBoolean("is_dark", true);
        prefs.edit().putBoolean("is_dark", nextDark).apply();
        AppCompatDelegate.setDefaultNightMode(nextDark ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
    }

    private void setFilter(String filter) {
        activeFilter = filter;
        styleChip(chipAll, "all".equals(filter));
        styleChip(chipUnread, "unread".equals(filter));
        styleChip(chipPersonal, "personal".equals(filter));
        styleChip(chipGroups, "groups".equals(filter));
        refreshChats();
    }

    private void styleChip(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_chip_active : R.drawable.bg_chip);
        chip.setTextColor(ContextCompat.getColor(this, active ? R.color.chip_text_active : R.color.text_secondary));
    }

    private void refreshChats() {
        List<ChatDbHelper.ChatItem> items = db.searchChats(etSearch.getText().toString(), activeFilter);
        adapter.updateData(items);
        llEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void openChat(ChatDbHelper.ChatItem chat) {
        if (chat.unreadCount > 0) db.setUnreadCount(chat.id, 0);
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra("chat_id", chat.id);
        intent.putExtra("chat_name", chat.name);
        intent.putExtra("avatar_color", chat.avatarColor);
        intent.putExtra("is_pinned", chat.isPinned);
        intent.putExtra("is_muted", chat.isMuted);
        intent.putExtra("is_online", chat.isOnline);
        intent.putExtra("is_group", chat.isGroup);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private BottomSheetDialog createStyledSheet(int layoutRes) {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        sheet.setContentView(layoutRes);
        sheet.setOnShowListener(d -> {
            View bs = sheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bs != null) bs.setBackgroundResource(android.R.color.transparent);
        });
        return sheet;
    }

    private void showNewChatSheet() {
        BottomSheetDialog sheet = createStyledSheet(R.layout.sheet_new_chat);
        TextView btnPersonal = sheet.findViewById(R.id.btnTypePersonal);
        TextView btnGroup = sheet.findViewById(R.id.btnTypeGroup);
        EditText etName = sheet.findViewById(R.id.etNewChatName);
        TextView btnCreate = sheet.findViewById(R.id.btnCreateChat);
        final boolean[] isGroup = {false};

        btnPersonal.setOnClickListener(v -> { isGroup[0] = false; styleChip(btnPersonal, true); styleChip(btnGroup, false); etName.setHint("Contact name..."); });
        btnGroup.setOnClickListener(v -> { isGroup[0] = true; styleChip(btnPersonal, false); styleChip(btnGroup, true); etName.setHint("Group name..."); });
        btnCreate.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            if (!name.isEmpty()) {
                sheet.dismiss();
                ChatDbHelper.ChatItem created = db.createChat(name, isGroup[0]);
                refreshChats();
                openChat(created);
            }
        });
        sheet.show();
    }

    private void showProfileSheet(ChatDbHelper.ChatItem chat) {
        BottomSheetDialog sheet = createStyledSheet(R.layout.sheet_profile);
        TextView tvAv = sheet.findViewById(R.id.tvProfAvatar);
        TextView tvNm = sheet.findViewById(R.id.tvProfName);
        TextView tvSt = sheet.findViewById(R.id.tvProfStatus);
        TextView btnPin = sheet.findViewById(R.id.btnProfPin);
        TextView btnMute = sheet.findViewById(R.id.btnProfMute);

        tvAv.setText(ChatDbHelper.getInitials(chat.name));
        ((GradientDrawable) tvAv.getBackground().mutate()).setColor(chat.avatarColor);
        tvNm.setText(chat.name);
        tvSt.setText(chat.isGroup ? "Group conversation" : (chat.isOnline ? "online" : "local storage"));
        btnPin.setText(chat.isPinned ? "Unpin" : "Pin");
        btnMute.setText(chat.isMuted ? "Unmute" : "Mute");

        btnPin.setOnClickListener(v -> { db.setPinned(chat.id, !chat.isPinned); sheet.dismiss(); refreshChats(); });
        btnMute.setOnClickListener(v -> { db.setMuted(chat.id, !chat.isMuted); sheet.dismiss(); refreshChats(); });
        sheet.show();
    }
}
