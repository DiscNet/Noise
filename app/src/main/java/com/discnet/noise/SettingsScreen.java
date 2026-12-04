package com.discnet.noise;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.*;
import android.widget.*;

/** In-app, Manrope-styled settings. Preferences are not stored in projects. */
final class SettingsScreen extends FrameLayout {
    static final String PREFS="noise_ui_settings";
    static final String RESIZE_PANEL="resize_adjustment_panel";
    interface Listener {void close();void panelResizeChanged(boolean enabled);}
    private final Switch toggle;
    private final SharedPreferences prefs;
    private int dp(float n){return EditorTheme.dp(getContext(),n);}
    static boolean resizePanelEnabled(Context c){
        return c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getBoolean(RESIZE_PANEL,false);
    }
    SettingsScreen(Context c,Listener listener){
        super(c);
        prefs=c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);
        setBackgroundColor(EditorTheme.CANVAS);
        setClickable(true);
        setFocusableInTouchMode(true);
        ScrollView scroll=new ScrollView(c);
        scroll.setFillViewport(true);
        addView(scroll,new LayoutParams(-1,-1));
        LinearLayout page=new LinearLayout(c);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20),dp(12),dp(20),dp(24));
        scroll.addView(page,new ScrollView.LayoutParams(-1,-2));

        LinearLayout bar=new LinearLayout(c);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        ImageView back=IconArt.button(c,IconArt.BACK,"Voltar");
        bar.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));
        back.setOnClickListener(v->listener.close());
        TextView heading=text("Configurações",24,true);
        heading.setPadding(dp(12),0,0,0);
        bar.addView(heading,new LinearLayout.LayoutParams(0,-2,1));

        section(page,"Editor");
        toggle=settingSwitch(page,"Redimensionar painel de ajustes",resizePanelEnabled(c));
        page.addView(text("Arraste a alça do painel para mudar sua altura.",14,false));
        toggle.setOnCheckedChangeListener((button,checked)->{
            prefs.edit().putBoolean(RESIZE_PANEL,checked).apply();
            listener.panelResizeChanged(checked);
        });

        section(page,"Tela inicial");
        Switch motion=settingSwitch(page,"Reduzir movimento",
            prefs.getBoolean(OrganicBackdrop.REDUCE_MOTION,false));
        motion.setOnCheckedChangeListener((button,checked)->
            prefs.edit().putBoolean(OrganicBackdrop.REDUCE_MOTION,checked).apply());

        TextView quality=text("Qualidade da animação",16,true);
        quality.setPadding(0,dp(16),0,dp(4));
        page.addView(quality);
        page.addView(text("No modo automático, o efeito acompanha o desempenho e a economia de bateria.",14,false));
        RadioGroup choices=new RadioGroup(c);
        choices.setOrientation(LinearLayout.VERTICAL);
        page.addView(choices,new LinearLayout.LayoutParams(-1,-2));
        String[] values={"auto","high","balanced","eco"};
        String[] labels={"Automática","Alta","Equilibrada","Econômica"};
        String selected=prefs.getString(OrganicBackdrop.QUALITY,"auto");
        for(int i=0;i<values.length;i++){
            RadioButton option=new RadioButton(c);
            option.setId(View.generateViewId());
            option.setTag(values[i]);
            option.setText(labels[i]);
            option.setTextColor(EditorTheme.INK);
            option.setButtonTintList(controlTint());
            option.setTypeface(NoiseTypography.regular(c));
            option.setTextSize(15);
            option.setMinimumHeight(dp(48));
            choices.addView(option,new RadioGroup.LayoutParams(-1,-2));
            if(values[i].equals(selected))choices.check(option.getId());
        }
        choices.setOnCheckedChangeListener((group,id)->{
            RadioButton option=group.findViewById(id);
            if(option!=null)prefs.edit().putString(OrganicBackdrop.QUALITY,(String)option.getTag()).apply();
        });
    }
    private android.content.res.ColorStateList controlTint(){
        return new android.content.res.ColorStateList(new int[][]{
            {android.R.attr.state_checked},{}},new int[]{EditorTheme.ACCENT,EditorTheme.MUTED});
    }
    private Switch settingSwitch(LinearLayout page,String title,boolean checked){
        Switch control=new Switch(getContext());
        control.setText(title);
        control.setTextColor(EditorTheme.INK);
        control.setTypeface(NoiseTypography.medium(getContext()));
        control.setTextSize(16);
        control.setSwitchPadding(dp(12));
        control.setMinHeight(dp(52));
        control.setThumbTintList(controlTint());
        control.setChecked(checked);
        page.addView(control,new LinearLayout.LayoutParams(-1,-2));
        return control;
    }
    private void section(LinearLayout page,String title){
        TextView heading=text(title,19,true);
        heading.setPadding(0,dp(26),0,dp(6));
        if(android.os.Build.VERSION.SDK_INT>=28)heading.setAccessibilityHeading(true);
        page.addView(heading,new LinearLayout.LayoutParams(-1,-2));
    }
    private TextView text(String text,float size,boolean bold){
        TextView v=new TextView(getContext());v.setText(text);v.setTextSize(size);
        v.setTextColor(bold?EditorTheme.INK:EditorTheme.MUTED);
        v.setTypeface(bold?NoiseTypography.bold(getContext()):NoiseTypography.regular(getContext()));
        v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
}
