package com.phytoncider.browse2app;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/**
 * targetSdk 35+ 에서는 안드로이드가 앱을 상태바·내비게이션 바 아래까지 그리도록 강제한다.
 * 그래서 창 전체(decor)에 시스템 바 크기만큼 여백을 주고, 그 안쪽에 액션바와 내용이 놓이게 한다.
 * - 일반 모드: 상태바(시계·배터리) 아래에서 액션바가 시작되고, 그 아래에 웹 화면이 나온다.
 * - 전체화면 모드: 시스템 바가 숨겨지므로 여백이 0이 되어 화면 전체를 쓴다.
 * - 키보드가 올라오면 그만큼 아래 여백이 늘어 입력칸/버튼이 가려지지 않는다.
 *
 * 주의: 여백을 준 뒤 insets 를 "소비"해 버리면 AppCompat 이 내용을 액션바 아래로 밀어 주는
 * 계산(fitSystemWindows)이 아예 실행되지 않아 내용이 액션바 뒤로 들어간다.
 * 그래서 시스템 바 값만 0으로 비운 insets 를 자식에게 그대로 전달한다.
 */
final class EdgeInsets {

    private static final int STATUS_BAR_COLOR = 0xFF1565C0; // colorPrimaryDark

    private EdgeInsets() {}

    /** 창 배경: 기본 배경색 위에, 상태바 높이만큼 위쪽에 파란 띠를 그린다. */
    private static final class Background extends Drawable {
        private final Paint base = new Paint();
        private final Paint bar = new Paint();
        private int top;

        private final android.content.Context ctx;

        Background(android.content.Context ctx) {
            this.ctx = ctx;
            bar.setColor(STATUS_BAR_COLOR);
        }

        void setTop(int top) {
            if (this.top != top) {
                this.top = top;
                invalidateSelf();
            }
        }

        @Override
        public void draw(@NonNull Canvas c) {
            android.graphics.Rect r = getBounds();
            // 그릴 때마다 현재 라이트/다크 색을 읽어 테마가 바뀌어도 따라가게 한다.
            base.setColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.ui_bg));
            c.drawRect(r, base);
            if (top > 0) c.drawRect(r.left, r.top, r.right, r.top + top, bar);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(@Nullable ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    static void apply(Activity activity) {
        View decor = activity.getWindow().getDecorView();
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);

        final Background bg = new Background(activity);
        activity.getWindow().setBackgroundDrawable(bg);

        // 상태바 아이콘은 밝게(파란 띠 위), 내비게이션 바 아이콘은 테마에 맞게
        boolean night = (activity.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(activity.getWindow(), decor);
        c.setAppearanceLightStatusBars(false);
        c.setAppearanceLightNavigationBars(!night);

        ViewCompat.setOnApplyWindowInsetsListener(decor, (v, insets) -> {
            // 전체화면에서는 카메라 구멍(컷아웃) 영역까지 화면을 쓰므로 컷아웃 여백은 뺀다.
            boolean drawIntoCutout = Build.VERSION.SDK_INT >= 28
                    && activity.getWindow().getAttributes().layoutInDisplayCutoutMode
                    == WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            int types = WindowInsetsCompat.Type.systemBars()
                    | (drawIntoCutout ? 0 : WindowInsetsCompat.Type.displayCutout());
            Insets bars = insets.getInsets(types);
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            // 파란 띠는 실제 상태바가 보일 때만 그린다. (컷아웃 여백에는 칠하지 않는다.)
            bg.setTop(insets.getInsets(WindowInsetsCompat.Type.statusBars()).top);

            // 이미 여백으로 처리했으니 자식에게는 해당 값만 비우고 나머지는 그대로 넘긴다.
            return new WindowInsetsCompat.Builder(insets)
                    .setInsets(WindowInsetsCompat.Type.systemBars(), Insets.NONE)
                    .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.NONE)
                    .setInsets(WindowInsetsCompat.Type.ime(), Insets.NONE)
                    .build();
        });
        ViewCompat.requestApplyInsets(decor);
    }
}
