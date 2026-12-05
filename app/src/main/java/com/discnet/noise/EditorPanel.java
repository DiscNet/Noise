package com.discnet.noise;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;

/** Contextual tools only; the document remains the sole owner of values. */
final class EditorPanel extends LinearLayout {
    interface Host extends PrecisionControl.Listener {EditorDocument document();void action(String action);void updated();void openEffects();void effectChosen(int index);}
    final TextView handle;
    final ScrollView scroll;
    private final LinearLayout controls;
    private final Host host;
    private final PrecisionControl[] rows=new PrecisionControl[AdjustmentSpec.COUNT];
    int category,effect;
    private final int[] parameterIndex=new int[3+AdjustmentSpec.EFFECTS.length];
    private final TextView chooseEffect;
    private boolean resizeEnabled;
    void panelResizeEnabled(boolean enabled){
        resizeEnabled=enabled;
        updateHandle();
    }
    private void updateHandle(){
        String title = category == 3 ? AdjustmentSpec.EFFECTS[effect] : AdjustmentSpec.CATEGORIES[category];
        handle.setText(title);
        handle.setContentDescription(resizeEnabled ? title + ". Toque ou arraste para ajustar o painel" : title);
        handle.setClickable(resizeEnabled);
        handle.setFocusable(resizeEnabled);
        handle.setTooltipText(resizeEnabled ? "Ajustar altura do painel" : null);
        handle.setBackground(resizeEnabled ? EditorTheme.touchSurface(getContext(), EditorTheme.SURFACE, 8) : null);
        IconArt arrow = resizeEnabled ? new IconArt(IconArt.EXPAND, EditorTheme.MUTED) : null;
        if (arrow != null) arrow.setBounds(0, 0, dp(20), dp(20));
        handle.setCompoundDrawablesRelative(null, null, arrow, null);
    }
    EditorPanel(Context c,Host host){super(c);this.host=host;setOrientation(VERTICAL);setBackgroundColor(EditorTheme.SURFACE);
        LinearLayout heading=new LinearLayout(c);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        addView(heading,new LayoutParams(-1,-2));
        handle=new TextView(c);
        handle.setTypeface(NoiseTypography.bold(c));
        handle.setTextColor(EditorTheme.INK);
        handle.setTextSize(21);
        handle.setLetterSpacing(-.025f);
        handle.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        handle.setPadding(dp(20),dp(4),dp(20),dp(4));
        handle.setMinHeight(dp(48));
        heading.addView(handle,new LayoutParams(0,-2,1));
        chooseEffect=new TextView(c);
        chooseEffect.setText("Trocar efeito");
        chooseEffect.setTypeface(NoiseTypography.medium(c));
        chooseEffect.setTextColor(EditorTheme.ACCENT);
        chooseEffect.setTextSize(14);
        chooseEffect.setGravity(Gravity.CENTER);
        chooseEffect.setMinHeight(dp(48));
        chooseEffect.setPadding(dp(12),0,dp(16),0);
        chooseEffect.setFocusable(true);
        chooseEffect.setBackground(EditorTheme.touchSurface(c,EditorTheme.SURFACE,12));
        chooseEffect.setOnClickListener(v->{
            PopupMenu menu=new PopupMenu(c,chooseEffect);
            for(int i=0;i<AdjustmentSpec.EFFECTS.length;i++){
                menu.getMenu().add(0,i,i,AdjustmentSpec.EFFECTS[i]).setCheckable(true).setChecked(i==effect);
            }
            menu.setOnMenuItemClickListener(item->{host.effectChosen(item.getItemId());return true;});
            menu.show();
        });
        heading.addView(chooseEffect,new LayoutParams(-2,-2));
        chooseEffect.setVisibility(GONE);
        scroll=new ScrollView(c);scroll.setFillViewport(false);scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);scroll.setSmoothScrollingEnabled(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        addView(scroll,new LayoutParams(-1,0,1));
        controls=new LinearLayout(c);controls.setPadding(dp(12),0,dp(12),dp(18));controls.setOrientation(VERTICAL);scroll.addView(controls);
        for(int i=0;i<rows.length;i++)rows[i]=new PrecisionControl(c,i,host);
    }
    private int dp(float n){return EditorTheme.dp(getContext(),n);}
    /** Excludes the visible sliders' touch zones from edge navigation. */
    boolean isOverAdjustmentBar(int screenX,int screenY){
        android.graphics.Rect hit=new android.graphics.Rect();
        for(PrecisionControl control:rows){
            if(control==null||!control.slider.isShown())continue;
            if(!control.slider.getGlobalVisibleRect(hit))continue;
            // Pad the narrow drawn track, preserving its comfortable touch area.
            hit.inset(0,-EditorTheme.dp(getContext(),8));
            if(hit.contains(screenX,screenY))return true;
        }
        return false;
    }
    /** Protect custom color editors from root swipes for their entire bounds. */
    boolean isOverColorEditor(int screenX,int screenY){
        return colorHit(controls,screenX,screenY);
    }
    private boolean colorHit(View view,int x,int y){
        if(!view.isShown())return false;
        if(view instanceof ColorWheelControl||view instanceof ColorCurveControl||view instanceof HorizontalScrollView){
            android.graphics.Rect rect=new android.graphics.Rect();
            if(!view.getGlobalVisibleRect(rect))return false;
            rect.inset(-dp(8),-dp(8));
            return rect.contains(x,y);
        }
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)
                if(colorHit(group.getChildAt(i),x,y))return true;
        }
        return false;
    }
    void select(int group){
        boolean switched=category!=group;
        category=group;rebuild();
        if(switched)scroll.post(()->scroll.scrollTo(0,0));
    }
    void bind(int id){rows[id].bind(host.document());}
    void rebuild(){
        int scrollY=scroll.getScrollY();
        controls.removeAllViews();updateHandle();EditorDocument d=host.document();
        chooseEffect.setVisibility(category==3?VISIBLE:GONE);
        if(category<3){
            parameterPicker(AdjustmentSpec.BASIC[category],category);
            if(category==1){
                choices(new String[]{"Cores naturais","Inversão de cores"},d.invert?1:0,
                    selected->change(()->{d.invert=selected==1;rebuild();}));
                colorGradeTools(d);
            }
            if(category==2)choices(new String[]{"Grão monocromático","Grão colorido"},
                d.grainColored?1:0,selected->change(()->{d.grainColored=selected==1;rebuild();}));
        }else if(category==3){
            parameterPicker(AdjustmentSpec.EFFECT_PARAMS[effect],3+effect);
        }else if(category==4){
            choices(new String[]{"Spoti Dither","LED Matrix","Halftone","Neon legado","Bayer legado","Threshold"},d.ditherMethod>=3?d.ditherMethod-3:d.ditherMethod+3,n->change(()->{AdjustmentSpec.choosePrint(d,n<3?n+3:n-3);rebuild();}));
            rows[9].slider.setMax(d.ditherMethod==0?2000:1000);add(9);
            if(d.ditherMethod==AdjustmentSpec.SPOTI){
                choices(new String[]{"Cyber Print","P&B","Roxo + laranja","Teal & Orange"},d.ditherPalette,n->change(()->{d.ditherPalette=n;rebuild();}));
                for(int i:AdjustmentSpec.SPOTI_PARAMS){if(i!=74)add(i);}
                choices(new String[]{"Bayer 2×2","Bayer 4×4","Bayer 8×8"},Math.round(d.value(74)*2),n->change(()->{d.values[74]=n*.5f;d.disabled[74]=false;rebuild();}));
            }else if(d.ditherMethod==AdjustmentSpec.LED){
                choices(new String[]{"Âmbar","Vermelho","Verde","Azul-gelo","Violeta","Branco quente"},d.ditherPalette,n->change(()->{d.ditherPalette=n;rebuild();}));
                for(int i:AdjustmentSpec.LED_PARAMS)add(i);
            }else if(d.ditherMethod==AdjustmentSpec.HALFTONE){
                choices(new String[]{"Jornal","P&B","Roxo","Cores originais","Roxo + laranja"},d.ditherPalette,n->change(()->{d.ditherPalette=n;rebuild();}));
                add(81);add(82);
                choices(new String[]{"Círculos","Quadrados","Linhas"},Math.round(d.value(83)*2),n->change(()->{d.values[83]=n*.5f;d.disabled[83]=false;rebuild();}));
            }else{
                if(d.ditherMethod>0)choices(new String[]{"Nonqual","P&B","RGB"},d.ditherPalette,n->change(()->{d.ditherPalette=n;rebuild();}));
                for(int i:new int[]{20,23,24})add(i);
                if(d.ditherMethod==0)for(int i:new int[]{21,22,25})add(i);
                if(d.ditherMethod==0)button("Aplicar Nonqual",()->host.action("Neon"));
            }
        }else if(category==5){
            choices(new String[]{"Imagem original","Monocromático","Foto","Nonqual"},
                !d.asciiEnabled?0:d.asciiDither?3:d.asciiColored?2:1,
                n->change(()->{d.asciiEnabled=n!=0;d.asciiColored=n==2;
                    d.asciiDither=n==3;rebuild();}));
            for(int i=44;i<50;i++)add(i);
            choices(new String[]{"Símbolos padrão","Alternativos"},d.asciiSymbols?1:0,
                n->change(()->{d.asciiSymbols=n==1;rebuild();}));
        }else{
            groupTitle("Transformar");
            for(String a:new String[]{"Recortar","Redimensionar","Girar 90°","Espelhar horizontal","Espelhar vertical"})button(a,()->host.action(a));
            groupTitle("Arquivo");
            button("Redimensionar / exportar",()->host.action("Redimensionar / exportar"));
            groupTitle("Biblioteca");
            for(String a:new String[]{"Presets","Copiar ajustes","Colar ajustes","Salvar projeto","Meus projetos"})button(a,()->host.action(a));
        }
        scroll.post(()->scroll.scrollTo(0,Math.max(0,scrollY)));
    }
    /** Keep one calibrated slider visible while retaining every parameter in the strip. */
    private void parameterPicker(int[] ids,int section){
        int current=parameterIndex[section];
        if(ids.length==1){add(ids[0]);return;}
        Context c=getContext();
        HorizontalScrollView picker=new HorizontalScrollView(c);
        picker.setHorizontalScrollBarEnabled(false);
        LinearLayout options=new LinearLayout(c);
        picker.addView(options);
        controls.addView(picker,new LayoutParams(-1,-2));
        LinearLayout detail=new LinearLayout(c);
        detail.setOrientation(VERTICAL);
        controls.addView(detail,new LayoutParams(-1,-2));
        for(int i=0;i<ids.length;i++){
            final int position=i;
            TextView option=new TextView(c);
            option.setText(AdjustmentSpec.NAMES[ids[i]]);
            option.setTextSize(14);
            option.setGravity(Gravity.CENTER);
            option.setMinHeight(dp(48));
            option.setMinWidth(dp(48));
            option.setPadding(dp(12),dp(3),dp(12),dp(3));
            option.setFocusable(true);
            setParameterStyle(option,i==current);
            LayoutParams width=new LayoutParams(-2,-2);
            width.setMarginEnd(dp(4));
            options.addView(option,width);
            option.setOnClickListener(v->{
                setParameterStyle((TextView)options.getChildAt(parameterIndex[section]),false);
                parameterIndex[section]=position;
                setParameterStyle(option,true);
                detail.removeAllViews();
                addTo(ids[position],detail);
                rows[ids[position]].showRange();
                picker.smoothScrollTo(option.getLeft()-(picker.getWidth()-option.getWidth())/2,0);
            });
        }
        TextView selected=(TextView)options.getChildAt(current);
        picker.post(()->picker.scrollTo(selected.getLeft()-(picker.getWidth()-selected.getWidth())/2,0));
        addTo(ids[current],detail);
        rows[ids[current]].showRange();
    }
    private void setParameterStyle(TextView option,boolean selected){
        option.setSelected(selected);
        option.setTextColor(selected?EditorTheme.INK:EditorTheme.MUTED);
        option.setTypeface(selected?NoiseTypography.bold(getContext()):NoiseTypography.regular(getContext()));
        option.setBackground(new android.graphics.drawable.InsetDrawable(
            EditorTheme.touchSurface(getContext(),selected?EditorTheme.RAISED:EditorTheme.SURFACE,6),
            0,dp(7),0,dp(7)));
        option.setPadding(dp(12),dp(3),dp(12),dp(3));
    }
    /** Color wheels and curves are actual persistent per-pixel GPU controls. */
    private void colorGradeTools(EditorDocument doc){
        groupTitle("Três rodas cromáticas");
        LinearLayout wheels=new LinearLayout(getContext());
        wheels.setOrientation(HORIZONTAL);
        controls.addView(wheels,new LayoutParams(-1,-2));
        String[] labels={"Sombras","Meios-tons","Realces"};
        for(int i=0;i<3;i++){
            final int index=i,base=i*2;
            LinearLayout cell=new LinearLayout(getContext());cell.setOrientation(VERTICAL);
            LayoutParams layout=new LayoutParams(0,-2,1);
            layout.setMargins(dp(3),0,dp(3),dp(5));
            wheels.addView(cell,layout);
            TextView title=new TextView(getContext());title.setText(labels[i]);title.setTextSize(11.5f);
            title.setTextColor(EditorTheme.INK);title.setTypeface(NoiseTypography.medium(getContext()));
            title.setGravity(Gravity.CENTER);
            cell.addView(title,new LayoutParams(-1,dp(27)));
            ColorWheelControl wheel=new ColorWheelControl(getContext(),new ColorWheelControl.Listener(){
                public void begin(){host.begin();}
                public void change(float x,float y){
                    doc.colorWheels[base]=x;doc.colorWheels[base+1]=y;host.updated();
                }
                public void end(){host.end();}
            });
            wheel.bind(doc.colorWheels[base],doc.colorWheels[base+1]);
            cell.addView(wheel,new LayoutParams(-1,dp(132)));
            TextView restore=new TextView(getContext());restore.setText("↺  Neutro");
            restore.setTextColor(EditorTheme.MUTED);restore.setTextSize(11.5f);
            restore.setGravity(Gravity.CENTER);restore.setBackground(
                EditorTheme.panel(getContext(),0xff29232f,0,11,0));
            cell.addView(restore,new LayoutParams(-1,dp(40)));
            restore.setOnClickListener(v->{
                host.begin();doc.colorWheels[base]=doc.colorWheels[base+1]=0;
                wheel.bind(0,0);host.updated();host.end();
            });
        }
        groupTitle("Curvas de cor");
        String[] types={"Hue × Hue","Saturação × Hue","Saturação × Saturação"};
        for(int type=0;type<3;type++){
            final int group=type,offset=type*6;
            TextView label=new TextView(getContext());label.setText(types[type]);
            label.setTextSize(12);label.setTextColor(EditorTheme.INK);
            label.setTypeface(NoiseTypography.medium(getContext()));
            label.setPadding(dp(7),dp(8),dp(7),dp(4));
            controls.addView(label,new LayoutParams(-1,-2));
            ColorCurveControl curve=new ColorCurveControl(getContext(),type!=2,
                new ColorCurveControl.Listener(){
                    public void begin(){host.begin();}
                    public void change(int knot,float value){
                        doc.colorCurves[offset+knot]=value;host.updated();
                    }
                    public void end(){host.end();}
                });
            curve.bind(doc.colorCurves,offset);
            controls.addView(curve,new LayoutParams(-1,dp(154)));
            TextView restore=new TextView(getContext());restore.setText("↺  Restaurar curva");
            restore.setGravity(Gravity.CENTER);restore.setTextColor(EditorTheme.MUTED);
            restore.setTextSize(11.5f);restore.setBackground(EditorTheme.panel(getContext(),0xff28232e,0,11,0));
            LayoutParams restoreLayout=new LayoutParams(-1,dp(41));restoreLayout.bottomMargin=dp(6);
            controls.addView(restore,restoreLayout);
            restore.setOnClickListener(v->{
                host.begin();
                for(int k=0;k<6;k++)doc.colorCurves[offset+k]=0;
                curve.bind(doc.colorCurves,offset);host.updated();host.end();
            });
        }
        groupTitle("Mesclagem de cor e luz");
        choices(new String[]{"Normal","Multiplicar","Tela","Sobrepor","Luz suave"},
            doc.blendMode,index->change(()->{
                doc.blendMode=index;rebuild();
            }));
        add(64);
    }
    private void groupTitle(String title){TextView label=new TextView(getContext());label.setText(title);
        label.setTextSize(15);label.setTextColor(EditorTheme.MUTED);
        label.setTypeface(NoiseTypography.medium(getContext()));label.setPadding(dp(8),dp(12),0,dp(8));
        controls.addView(label,new LayoutParams(-1,-2));}
    private void add(int id){addTo(id,controls);}
    private void addTo(int id,LinearLayout destination){
        PrecisionControl row=rows[id];
        if(row.getParent()!=null)((ViewGroup)row.getParent()).removeView(row);
        row.showName();
        row.bind(host.document());
        LayoutParams p=new LayoutParams(-1,-2);p.bottomMargin=dp(8);
        destination.addView(row,p);
    }
    private void change(Runnable r){host.begin();r.run();host.updated();host.end();}
    private interface Selected{void set(int i);}
    private void choices(String[] names,int active,Selected select){HorizontalScrollView h=new HorizontalScrollView(getContext());h.setHorizontalScrollBarEnabled(false);LinearLayout line=new LinearLayout(getContext());h.addView(line);controls.addView(h,new LayoutParams(-1,dp(50)));for(int i=0;i<names.length;i++){final int n=i;TextView b=new TextView(getContext());b.setText(names[i]);b.setTextSize(12);b.setTextColor(i==active?EditorTheme.LIME:EditorTheme.MUTED);b.setGravity(Gravity.CENTER);b.setPadding(dp(14),0,dp(14),0);b.setBackground(EditorTheme.panel(getContext(),i==active?0xff3b2d49:0xff17161d,0,8,0));b.setSelected(i==active);b.setFocusable(true);b.setContentDescription(names[i]+(i==active?", selecionado":""));line.addView(b,new LayoutParams(-2,dp(48)));b.setOnClickListener(v->select.set(n));}}
    private void button(String title,Runnable r){TextView b=new TextView(getContext());b.setText(title);b.setTypeface(NoiseTypography.medium(getContext()));b.setTextSize(14);b.setTextColor(EditorTheme.INK);b.setGravity(Gravity.CENTER_VERTICAL);EditorTheme.button(b,false);b.setPadding(dp(14),dp(10),dp(14),dp(10));b.setFocusable(true);LayoutParams p=new LayoutParams(-1,-2);p.bottomMargin=dp(6);b.setMinHeight(dp(48));controls.addView(b,p);b.setOnClickListener(v->r.run());}
}
