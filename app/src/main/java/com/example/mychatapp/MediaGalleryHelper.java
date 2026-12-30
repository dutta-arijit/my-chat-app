package com.example.mychatapp;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class MediaGalleryHelper {
    public static void show(Context ctx, ChatDbHelper db, long chatId) {
        BottomSheetDialog sheet = new BottomSheetDialog(ctx);
        sheet.setContentView(R.layout.sheet_media_gallery);
        sheet.setOnShowListener(d -> {
            View bs = sheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bs != null) { bs.setBackgroundResource(android.R.color.transparent); BottomSheetBehavior<View> bh = BottomSheetBehavior.from(bs); bh.setDraggable(true); bh.setSkipCollapsed(true); bh.setState(BottomSheetBehavior.STATE_EXPANDED); }
        });

        TextView tabMedia = sheet.findViewById(R.id.tabMedia), tabFiles = sheet.findViewById(R.id.tabFiles), tabVoice = sheet.findViewById(R.id.tabVoice), tvEmpty = sheet.findViewById(R.id.tvMediaEmpty);
        LinearLayout llList = sheet.findViewById(R.id.llMediaList);
        List<ChatDbHelper.MessageItem> photos = new ArrayList<>(), files = new ArrayList<>(), voices = new ArrayList<>();
        for (ChatDbHelper.MessageItem m : db.getMediaMessages(chatId)) {
            if ("photo".equals(m.msgType) && m.mediaUri != null && new File(m.mediaUri).exists()) photos.add(m);
            else if ("voice".equals(m.msgType)) voices.add(m);
            else files.add(m);
        }

        Runnable showPhotos = () -> {
            styleTab(ctx, tabMedia, true); styleTab(ctx, tabFiles, false); styleTab(ctx, tabVoice, false);
            llList.removeAllViews();
            if (photos.isEmpty()) { tvEmpty.setText("No photos shared yet."); tvEmpty.setVisibility(View.VISIBLE); return; }
            tvEmpty.setVisibility(View.GONE);
            float d = ctx.getResources().getDisplayMetrics().density; int h = (int) (104 * d), g = (int) (6 * d);
            for (int i = 0; i < photos.size(); i += 3) {
                LinearLayout row = new LinearLayout(ctx); row.setOrientation(LinearLayout.HORIZONTAL);
                for (int c = 0; c < 3; c++) {
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, h, 1f);
                    if (c < 2) lp.rightMargin = g;
                    lp.bottomMargin = g;
                    if (i + c < photos.size()) {
                        ChatDbHelper.MessageItem it = photos.get(i + c);
                        ImageView iv = new ImageView(ctx); iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        iv.setBackgroundResource(R.drawable.bg_photo_rounded); iv.setClipToOutline(true);
                        Bitmap bmp = BitmapFactory.decodeFile(it.mediaUri); if (bmp != null) iv.setImageBitmap(bmp);
                        iv.setOnClickListener(v -> { sheet.dismiss(); showFullPhoto(ctx, it.mediaUri); });
                        row.addView(iv, lp);
                    } else row.addView(new View(ctx), lp);
                }
                llList.addView(row);
            }
        };

        tabMedia.setOnClickListener(v -> showPhotos.run());
        tabFiles.setOnClickListener(v -> { styleTab(ctx, tabMedia, false); styleTab(ctx, tabFiles, true); styleTab(ctx, tabVoice, false); renderList(ctx, llList, tvEmpty, files, "No files shared yet."); });
        tabVoice.setOnClickListener(v -> { styleTab(ctx, tabMedia, false); styleTab(ctx, tabFiles, false); styleTab(ctx, tabVoice, true); renderList(ctx, llList, tvEmpty, voices, "No voice messages yet."); });
        showPhotos.run();
        sheet.show();
    }

    private static void renderList(Context ctx, LinearLayout ll, TextView empty, List<ChatDbHelper.MessageItem> items, String msg) {
        ll.removeAllViews();
        if (items.isEmpty()) { empty.setText(msg); empty.setVisibility(View.VISIBLE); return; }
        empty.setVisibility(View.GONE);
        for (ChatDbHelper.MessageItem m : items) {
            TextView r = new TextView(ctx); r.setText(m.text + "\n" + m.dateLabel + " · " + m.timeText);
            r.setTextColor(ContextCompat.getColor(ctx, R.color.text_primary)); r.setBackgroundResource(R.drawable.bg_glass_tile);
            r.setTextSize(13.5f); r.setPadding(28, 20, 28, 20);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = 14; ll.addView(r, lp);
        }
    }

    private static void styleTab(Context ctx, TextView tv, boolean active) {
        tv.setBackgroundResource(active ? R.drawable.bg_chip_active : R.drawable.bg_chip);
        tv.setTextColor(ContextCompat.getColor(ctx, active ? R.color.chip_text_active : R.color.text_secondary));
    }

    public static void showFullPhoto(Context ctx, String path) {
        Bitmap bmp = BitmapFactory.decodeFile(path); if (bmp == null) return;
        Dialog d = new Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        ImageView iv = new ImageView(ctx); iv.setBackgroundColor(Color.BLACK);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER); iv.setImageBitmap(bmp);
        iv.setOnClickListener(v -> d.dismiss()); d.setContentView(iv); d.show();
    }
}
