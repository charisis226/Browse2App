package com.phytoncider.browse2app;

import android.app.Activity;
import android.content.res.Configuration;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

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
 */
final class EdgeInsets {

    private static final int STATUS_BAR_COLOR = 0xFF1565C0; // colorPrimaryDark

    private EdgeInsets() {}

    static void apply(Activity activity) {
        View decor = activity.getWindow().getDecorView();
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);

        // 상태바 영역을 액션바와 어울리는 색으로 칠하는 띠
        final View scrim = new View(activity);
        scrim.setBackgroundColor(STATUS_BAR_COLOR);
        ((ViewGroup) decor).addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, Gravity.TOP));

        // 상태바 아이콘은 밝게(파란 띠 위), 내비게이션 바 아이콘은 테마에 맞게
        boolean night = (activity.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(activity.getWindow(), decor);
        c.setAppearanceLightStatusBars(false);
        c.setAppearanceLightNavigationBars(!night);

        ViewCompat.setOnApplyWindowInsetsListener(decor, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));

            // FrameLayout 은 자식을 패딩 안쪽에 배치하므로, 음수 마진으로 화면 맨 위(상태바 자리)에 붙인다.
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) scrim.getLayoutParams();
            if (lp.height != bars.top || lp.topMargin != -bars.top
                    || lp.leftMargin != -bars.left || lp.rightMargin != -bars.right) {
                lp.height = bars.top;
                lp.topMargin = -bars.top;
                lp.leftMargin = -bars.left;
                lp.rightMargin = -bars.right;
                scrim.setLayoutParams(lp);
            }
            // 여기서 모두 처리했으므로 자식 뷰가 같은 여백을 또 적용하지 않게 한다.
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(decor);
    }
}
