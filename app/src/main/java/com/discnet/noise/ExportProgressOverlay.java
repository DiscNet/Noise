package com.discnet.noise;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** Modal progress while rendering and writing the photo. */
final class ExportProgressOverlay extends FrameLayout {
    private final TextView message;

    ExportProgressOverlay(Context context) {
        super(context);
        setBackgroundColor(0xc2100f14);
        setClickable(true);
        setFocusable(true);
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(18), dp(20), dp(18));
        panel.setBackground(EditorTheme.panel(context, EditorTheme.SURFACE, 0, 12, 0));
        int width = Math.min(dp(360), getResources().getDisplayMetrics().widthPixels - dp(32));
        addView(panel, new LayoutParams(width, -2, Gravity.CENTER));

        LinearLayout heading = new LinearLayout(context);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        panel.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        ProgressBar spinner = new ProgressBar(context);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(EditorTheme.ACCENT));
        spinner.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        heading.addView(spinner, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView title = new TextView(context);
        title.setPadding(dp(12), 0, 0, 0);
        title.setText("Salvando foto");
        title.setTextSize(20);
        title.setTextColor(EditorTheme.INK);
        title.setTypeface(NoiseTypography.bold(context));
        heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

        message = new TextView(context);
        message.setText("Preparando a imagem…");
        message.setTextColor(EditorTheme.MUTED);
        message.setTypeface(NoiseTypography.regular(context));
        message.setTextSize(15);
        message.setPadding(0, dp(12), 0, 0);
        message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(message, new LinearLayout.LayoutParams(-1, -2));
    }

    void setStage(String status) { message.setText(status); }
    private int dp(float value) { return EditorTheme.dp(getContext(), value); }
}
