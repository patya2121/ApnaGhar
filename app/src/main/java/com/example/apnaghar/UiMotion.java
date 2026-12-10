package com.example.apnaghar;

import android.view.View;
import android.view.animation.DecelerateInterpolator;

final class UiMotion {
    private UiMotion() { }

    static void enter(View view, long delayMs) {
        if (view == null) return;
        view.animate().cancel();
        view.setAlpha(0f);
        view.setTranslationY(view.getResources().getDisplayMetrics().density * 12f);
        view.animate().alpha(1f).translationY(0f)
                .setStartDelay(delayMs)
                .setDuration(260)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    static void press(View view) {
        if (view == null) return;
        view.animate().cancel();
        view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(80)
                .withEndAction(() -> view.animate().scaleX(1f).scaleY(1f).setDuration(120)
                        .setInterpolator(new DecelerateInterpolator()).start())
                .start();
    }
}
