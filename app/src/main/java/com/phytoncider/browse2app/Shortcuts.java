package com.phytoncider.browse2app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.widget.Toast;

import androidx.core.content.pm.ShortcutInfoCompat;
import androidx.core.content.pm.ShortcutManagerCompat;
import androidx.core.graphics.drawable.IconCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 사이트별 홈 화면 바로가기. 주소가 아니라 사이트 id만 담으므로 주소를 고쳐도 바로가기는 그대로 쓸 수 있다. */
final class Shortcuts {

    static final String ACTION_OPEN = "com.phytoncider.browse2app.OPEN_SITE";
    static final String EXTRA_ID = "site_id";

    private static final int[] TILE_COLORS = {
            0xFF1E88E5, 0xFF43A047, 0xFFF4511E, 0xFF8E24AA, 0xFF00897B, 0xFF6D4C41, 0xFF3949AB, 0xFFD81B60};

    private Shortcuts() {}

    /** 홈 화면에 추가를 요청한다. 실제 추가는 시스템 확인 창에서 사용자가 결정한다. */
    static void requestPin(Context ctx, Config.Profile p) {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(ctx)
                || !ShortcutManagerCompat.requestPinShortcut(ctx, build(ctx, p), null)) {
            Toast.makeText(ctx, R.string.pin_unsupported, Toast.LENGTH_LONG).show();
        }
    }

    /** 저장된 목록에 맞춰 바로가기를 갱신한다: 이름 변경 반영, 삭제된 사이트는 사용 중지. */
    static void sync(Context ctx, List<Config.Profile> sites) {
        try {
            Map<String, Config.Profile> byId = new HashMap<>();
            for (Config.Profile p : sites) byId.put(p.id, p);

            File[] icons = iconDir(ctx).listFiles();
            if (icons != null) {
                for (File f : icons) {
                    if (!byId.containsKey(f.getName())) f.delete();
                }
            }

            List<ShortcutInfoCompat> update = new ArrayList<>();
            List<ShortcutInfoCompat> enable = new ArrayList<>();
            List<String> disable = new ArrayList<>();
            for (ShortcutInfoCompat s : pinned(ctx)) {
                Config.Profile p = byId.get(s.getId());
                if (p == null) {
                    if (s.isEnabled()) disable.add(s.getId());
                    continue;
                }
                if (!s.isEnabled()) enable.add(s);
                if (!p.label().contentEquals(s.getShortLabel())) update.add(build(ctx, p));
            }
            if (!disable.isEmpty()) {
                ShortcutManagerCompat.disableShortcuts(ctx, disable, ctx.getString(R.string.shortcut_deleted));
            }
            if (!enable.isEmpty()) ShortcutManagerCompat.enableShortcuts(ctx, enable);
            if (!update.isEmpty()) ShortcutManagerCompat.updateShortcuts(ctx, update);
        } catch (RuntimeException ignored) {
            // 바로가기 갱신 실패(시스템 제한 등)가 사이트 저장을 막으면 안 된다.
        }
    }

    /** 사이트를 열면서 받은 파비콘을 기억해 바로가기 아이콘으로 쓴다. 더 작은 아이콘으로는 바꾸지 않는다. */
    static void saveFavicon(Context ctx, Config.Profile p, Bitmap icon) {
        File f = new File(iconDir(ctx), p.id);
        if (f.exists()) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            if (o.outWidth >= icon.getWidth()) return;
        }
        try (OutputStream os = new FileOutputStream(f)) {
            icon.compress(Bitmap.CompressFormat.PNG, 100, os);
        } catch (java.io.IOException e) {
            f.delete();
            return;
        }
        try {
            for (ShortcutInfoCompat s : pinned(ctx)) {
                if (s.getId().equals(p.id)) {
                    ShortcutManagerCompat.updateShortcuts(ctx, Collections.singletonList(build(ctx, p)));
                }
            }
        } catch (RuntimeException ignored) {
            // 아이콘은 다음 기회에 갱신된다.
        }
    }

    private static List<ShortcutInfoCompat> pinned(Context ctx) {
        return ShortcutManagerCompat.getShortcuts(ctx, ShortcutManagerCompat.FLAG_MATCH_PINNED);
    }

    private static File iconDir(Context ctx) {
        File d = new File(ctx.getFilesDir(), "favicons");
        d.mkdirs();
        return d;
    }

    private static ShortcutInfoCompat build(Context ctx, Config.Profile p) {
        Intent i = new Intent(ctx, MainActivity.class)
                .setAction(ACTION_OPEN)
                .putExtra(EXTRA_ID, p.id)
                // 이미 떠 있는 화면을 재사용한다. 화면이 둘 생기면 원격 접속 같은 세션이 서로 끊는다.
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return new ShortcutInfoCompat.Builder(ctx, p.id)
                .setShortLabel(p.label())
                .setLongLabel(p.label())
                .setIntent(i)
                .setIcon(IconCompat.createWithAdaptiveBitmap(drawIcon(ctx, p)))
                .build();
    }

    /** 적응형 아이콘(108dp, 가운데 약 66dp만 보장)에 파비콘 또는 이름 첫 글자를 그린다. */
    private static Bitmap drawIcon(Context ctx, Config.Profile p) {
        int size = Math.round(108 * ctx.getResources().getDisplayMetrics().density);
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        Bitmap fav = BitmapFactory.decodeFile(new File(iconDir(ctx), p.id).getPath());
        if (fav != null) {
            c.drawColor(Color.WHITE);
            float half = size * 0.23f;
            c.drawBitmap(fav, null, new RectF(size / 2f - half, size / 2f - half,
                    size / 2f + half, size / 2f + half), paint);
            return out;
        }

        c.drawColor(TILE_COLORS[Math.floorMod(p.id.hashCode(), TILE_COLORS.length)]);
        String label = p.label();
        String first = label.substring(0, label.offsetByCodePoints(0, 1)).toUpperCase(java.util.Locale.ROOT);
        paint.setColor(Color.WHITE);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(size * 0.36f);
        Paint.FontMetrics fm = paint.getFontMetrics();
        c.drawText(first, size / 2f, size / 2f - (fm.ascent + fm.descent) / 2, paint);
        return out;
    }
}
