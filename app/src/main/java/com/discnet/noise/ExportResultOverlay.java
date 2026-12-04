package com.discnet.noise;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** Non-modal receipt for a completed export. */
final class ExportResultOverlay extends FrameLayout {
    ExportResultOverlay(Context context, Runnable done, Runnable share) {
        super(context);
        LinearLayout receipt = new LinearLayout(context);
        receipt.setOrientation(LinearLayout.VERTICAL);
        receipt.setPadding(dp(16), dp(12), dp(8), dp(8));
        receipt.setBackground(EditorTheme.panel(context, EditorTheme.RAISED, 0, 12, 0));
        receipt.setElevation(dp(6));
        LayoutParams position = new LayoutParams(-1, -2, Gravity.BOTTOM);
        position.setMargins(dp(12), 0, dp(12), dp(12));
        addView(receipt, position);

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        receipt.addView(header, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout copy = new LinearLayout(context);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        header.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        TextView status = label("Foto salva", 17, EditorTheme.INK);
        status.setTypeface(NoiseTypography.bold(context));
        copy.addView(status);
        copy.addView(label("Pictures/Noise!", 14, EditorTheme.MUTED));

        ImageView close = IconArt.button(context, IconArt.CLOSE, "Fechar confirmação");
        close.setBackground(EditorTheme.touchSurface(context, EditorTheme.RAISED, 8));
        close.setOnClickListener(v -> done.run());
        header.addView(close, new LinearLayout.LayoutParams(dp(48), dp(48)));

        TextView action = label("Compartilhar", 15, EditorTheme.ACCENT);
        action.setTypeface(NoiseTypography.bold(context));
        action.setGravity(Gravity.CENTER);
        action.setMinHeight(dp(48));
        action.setPadding(dp(12), 0, dp(12), 0);
        action.setBackground(EditorTheme.touchSurface(context, EditorTheme.RAISED, 8));
        action.setFocusable(true);
        action.setOnClickListener(v -> share.run());
        LinearLayout.LayoutParams button = new LinearLayout.LayoutParams(-2, -2);
        button.gravity = Gravity.END;
        receipt.addView(action, button);
    }

    private TextView label(String text, int size, int color) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(NoiseTypography.regular(getContext()));
        return view;
    }
    private int dp(float value) { return EditorTheme.dp(getContext(), value); }
}
