package com.phytoncider.browse2app;

import android.app.Activity;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * targetSdk 35+ 에서는 앱이 상태바/내비게이션 바 아래까지 그려지므로,
 * 좌·우·아래 여백을 시스템 바 크기만큼 띄워 내용이 가려지지 않게 한다.
 * (위쪽은 액션바가 처리하고, 전체화면 모드에서는 바가 숨겨져 여백이 0이 된다.)
 */
final class EdgeInsets {

    private EdgeInsets() {}

    static void apply(Activity activity) {
        View content = activity.findViewById(android.R.id.content);
        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, 0, bars.right, Math.max(bars.bottom, ime.bottom));
            return insets;
        });
    }
}
