package com.discnet.noise;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.animation.ValueAnimator;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;

/** Compact, responsive opening screen inspired by a softly lit physical sphere. */
final class HomeScreen extends FrameLayout {
    private final TextView resume;
    private final LinearLayout resumeGroup;
    private final OrganicBackdrop backdrop;
    private final Sphere sphere;
    private boolean hostActive, covered;

    HomeScreen(Context c,Runnable onImport,Runnable onCamera,Runnable onProjects,
               Runnable onSettings,Runnable onResume,Runnable onAdvanced){
        super(c);
        setBackgroundColor(EditorTheme.PAPER);
        setClickable(true);
        backdrop=new OrganicBackdrop(c);
        addView(backdrop,new LayoutParams(-1,-1));

        ScrollView scroll=new ScrollView(c);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        // Keep the last action above the persistent bottom navigation, even at large font sizes.
        scroll.setPadding(0,0,0,dp(76));
        addView(scroll,new LayoutParams(-1,-1));
        LinearLayout page=new LinearLayout(c);
        page.setId(R.id.home_content);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16),dp(12),dp(16),dp(6));
        scroll.addView(page,new ScrollView.LayoutParams(-1,-2));

        LinearLayout header=new LinearLayout(c);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12),0,dp(4),0);
        header.setBackground(EditorTheme.panel(c,EditorTheme.PAPER,0,7,0));
        header.setMinimumHeight(dp(56));
        page.addView(header,new LinearLayout.LayoutParams(-1,-2));
        TextView logo=text("Noise!",32,OrbitalMaterial.BLACK);
        logo.setTypeface(NoiseTypography.bold(c));
        logo.setLetterSpacing(-.055f);
        header.addView(logo,new LinearLayout.LayoutParams(0,-2,1));
        headerButton(header,IconArt.FOLDER,"Meus projetos",onProjects);
        headerButton(header,IconArt.SETTINGS,"Configurações",onSettings);

        FrameLayout orbArea=new FrameLayout(c);
        float scale=getResources().getConfiguration().fontScale;
        int orbHeight=dp(194*Math.max(1f,scale));
        page.addView(orbArea,new LinearLayout.LayoutParams(-1,orbHeight,1));
        sphere=new Sphere(c);
        orbArea.addView(sphere,new LayoutParams(-1,-1));
        TextView start=text("Importar\nfoto",28,EditorTheme.INK);
        start.setGravity(Gravity.CENTER);
        start.setTypeface(NoiseTypography.bold(c));
        start.setLetterSpacing(-.04f);
        start.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        orbArea.addView(start,new LayoutParams(-1,-1));
        orbArea.setClickable(true);
        orbArea.setFocusable(true);
        orbArea.setContentDescription("Nova criação: importar imagem para edição");
        orbArea.setOnTouchListener((v,event)->{
            float radius=Math.min(Math.min(v.getWidth()*.40f,v.getHeight()*.40f),dp(188));
            float dx=event.getX()-v.getWidth()*.5f,dy=event.getY()-v.getHeight()*.5f;
            return dx*dx+dy*dy>radius*radius;
        });
        orbArea.setOnClickListener(v->onImport.run());

        LinearLayout lower=new LinearLayout(c);
        lower.setOrientation(LinearLayout.VERTICAL);
        lower.setPadding(dp(14),dp(6),dp(14),dp(14));
        lower.setBackground(EditorTheme.panel(c,EditorTheme.SURFACE,0,7,0));
        page.addView(lower,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout sectionHeader=new LinearLayout(c);
        sectionHeader.setGravity(Gravity.CENTER_VERTICAL);
        lower.addView(sectionHeader,new LinearLayout.LayoutParams(-1,-2));
        TextView section=text("Ferramentas",17,EditorTheme.INK);
        section.setTypeface(NoiseTypography.bold(c));
        sectionHeader.addView(section,new LinearLayout.LayoutParams(0,-2,1));
        TextView advanced=text("Advanced Studio",14,EditorTheme.ACCENT);
        advanced.setTypeface(NoiseTypography.medium(c));
        advanced.setMinHeight(dp(48));
        advanced.setGravity(Gravity.CENTER);
        advanced.setFocusable(true);
        advanced.setPadding(dp(6),0,dp(6),0);
        advanced.setContentDescription("Abrir Noise! Advanced Studio");
        advanced.setBackground(new RippleDrawable(ColorStateList.valueOf(0x28ffffff),
            EditorTheme.panel(c,EditorTheme.SURFACE,0,4,0),null));
        advanced.setOnClickListener(v->onAdvanced.run());
        sectionHeader.addView(advanced,new LinearLayout.LayoutParams(-2,-2));

        LinearLayout entries=new LinearLayout(c);
        entries.setBaselineAligned(false);
        lower.addView(entries,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout.LayoutParams first=new LinearLayout.LayoutParams(0,-1,1);
        first.setMarginEnd(dp(8));
        entries.addView(actionTile(IconArt.PHOTO,"Editar foto","Da galeria",true,onImport),first);
        entries.addView(actionTile(IconArt.CAMERA,"Câmera","Capturar foto",false,onCamera),
            new LinearLayout.LayoutParams(0,-1,1));

        resumeGroup=new LinearLayout(c);
        resumeGroup.setOrientation(LinearLayout.VERTICAL);
        resumeGroup.setPadding(0,dp(12),0,0);
        resumeGroup.setVisibility(View.GONE);
        lower.addView(resumeGroup,new LinearLayout.LayoutParams(-1,-2));
        resumeGroup.addView(text("Continuar projeto",13,EditorTheme.MUTED));
        resume=text("",15,EditorTheme.INK);
        resume.setGravity(Gravity.CENTER_VERTICAL);
        resume.setTypeface(NoiseTypography.medium(c));
        resume.setSingleLine(true);
        resume.setEllipsize(android.text.TextUtils.TruncateAt.END);
        resume.setMinHeight(dp(48));
        resume.setFocusable(true);
        resume.setOnClickListener(v->onResume.run());
        resumeGroup.addView(resume,new LinearLayout.LayoutParams(-1,-2));
    }

    private void headerButton(LinearLayout header,int icon,String label,Runnable action){
        Context c=getContext();
        ImageView button=IconArt.button(c,icon,label);
        button.setImageDrawable(new IconArt(icon,OrbitalMaterial.BLACK));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x227235ae),
            EditorTheme.panel(c,EditorTheme.PAPER,0,4,0),null));
        button.setTooltipText(label);
        button.setOnClickListener(v->action.run());
        header.addView(button,new LinearLayout.LayoutParams(dp(48),dp(48)));
    }

    private View actionTile(int icon,String title,String subtitle,boolean light,Runnable action){
        Context c=getContext();
        int foreground=light?OrbitalMaterial.BLACK:EditorTheme.INK;
        GradientDrawable fill=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            light?new int[]{OrbitalMaterial.WHITE,EditorTheme.PAPER}:
                  new int[]{OrbitalMaterial.PURPLE,OrbitalMaterial.DARK_PURPLE});
        fill.setCornerRadius(dp(4));
        LinearLayout tile=new LinearLayout(c);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setMinimumHeight(dp(82));
        tile.setPadding(dp(12),dp(9),dp(12),dp(9));
        tile.setBackground(new RippleDrawable(ColorStateList.valueOf(light?0x20000000:0x30ffffff),fill,null));
        tile.setFocusable(true);
        tile.setContentDescription(title+": "+subtitle);
        tile.setOnClickListener(v->action.run());
        ImageView glyph=new ImageView(c);
        glyph.setImageDrawable(new IconArt(icon,foreground));
        glyph.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(glyph,new LinearLayout.LayoutParams(dp(20),dp(20)));
        TextView label=text(title,16,foreground);
        label.setTypeface(NoiseTypography.bold(c));
        tile.addView(label);
        tile.addView(text(subtitle,13,light?0xff514658:0xffeee0fc));
        return tile;
    }

    private int dp(float d){return EditorTheme.dp(getContext(),d);}
    private TextView text(String value,int size,int color){
        TextView t=new TextView(getContext());
        t.setTypeface(NoiseTypography.regular(getContext()));
        t.setText(value);t.setTextSize(size);t.setTextColor(color);
        return t;
    }
    void setRecent(String name){
        boolean ready=name!=null&&!name.trim().isEmpty();
        resumeGroup.setVisibility(ready?View.VISIBLE:View.GONE);
        resume.setText(ready?name:"");
        resume.setEnabled(ready);
        resume.setContentDescription(ready?"Retomar projeto "+name:"Nenhum projeto recente");
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        backdrop.observe(event);
        return super.dispatchTouchEvent(event);
    }
    void hostResumed(boolean active){
        hostActive=active;backdrop.hostResumed(active);refreshSphereMotion();
    }
    void covered(boolean value){
        covered=value;backdrop.covered(value);refreshSphereMotion();
    }
    private void refreshSphereMotion(){
        boolean reduced=getContext().getSharedPreferences(SettingsScreen.PREFS,Context.MODE_PRIVATE)
            .getBoolean(OrganicBackdrop.REDUCE_MOTION,false);
        sphere.motionAllowed(hostActive&&!covered&&!reduced);
    }
    /** A softly lit circular surface with one continuous rim and restrained motion. */
    private static final class Sphere extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix lightMatrix=new Matrix();
        private final Paint contour=new Paint(Paint.ANTI_ALIAS_FLAG);
        private RadialGradient base,atmosphere,highlight,reflectedLight;
        private SweepGradient rim;
        private ValueAnimator animator;
        private float phase,radius,rimWidth;
        private boolean motionAllowed;
        void motionAllowed(boolean allowed){motionAllowed=allowed;if(allowed)resumeMotion();else pauseMotion();}
        Sphere(Context c){super(c);setLayerType(View.LAYER_TYPE_HARDWARE,null);}
        @Override public void onVisibilityAggregated(boolean visible){
            super.onVisibilityAggregated(visible);
            if(visible)resumeMotion();else pauseMotion();
        }
        @Override protected void onAttachedToWindow(){
            super.onAttachedToWindow();if(isShown())resumeMotion();
        }
        @Override protected void onDetachedFromWindow(){
            pauseMotion();super.onDetachedFromWindow();
        }
        private void resumeMotion(){
            if(!motionAllowed||!ValueAnimator.areAnimatorsEnabled()||!isShown())return;
            if(animator==null){
                animator=ValueAnimator.ofFloat(0f,1f);
                animator.setDuration(14000);
                animator.setRepeatCount(ValueAnimator.INFINITE);
                animator.setInterpolator(new android.view.animation.LinearInterpolator());
                animator.addUpdateListener(a->{phase=(Float)a.getAnimatedValue();
                    postInvalidateOnAnimation();});
            }
            if(!animator.isStarted())animator.start();
            else if(animator.isPaused())animator.resume();
        }
        private void pauseMotion(){if(animator!=null&&animator.isStarted())animator.pause();}
        float phase(){return phase;}
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){
            super.onSizeChanged(w,h,ow,oh);
            float density=getResources().getDisplayMetrics().density;
            radius=Math.min(Math.min(w*.40f,h*.40f),188*density);
            if(radius<=0)return;
            float x=w*.5f,y=h*.5f,r=radius;
            rimWidth=Math.max(density*.85f,r*.0065f);
            base=new RadialGradient(x-r*.25f,y-r*.43f,r*1.72f,
                new int[]{0xff74657c,0xff3c3047,0xff211b29,0xff100e16},
                new float[]{0f,.36f,.74f,1f},Shader.TileMode.CLAMP);
            // Concentrate the glow at the silhouette instead of washing out
            // the entire area around the circle. Cached shaders avoid blur work.
            atmosphere=new RadialGradient(x,y,r*1.25f,
                new int[]{0x00855ebf,0x00855ebf,0x358c76b5,0x16855ebf,0x00855ebf},
                new float[]{0f,.66f,.80f,.89f,1f},Shader.TileMode.CLAMP);
            highlight=new RadialGradient(x-r*.42f,y-r*.40f,r*1.12f,
                new int[]{0x79e2d5ec,0x39b5a7cc,0x008767ba},
                new float[]{0f,.38f,1f},Shader.TileMode.CLAMP);
            reflectedLight=new RadialGradient(x+r*.43f,y+r*.46f,r*.97f,
                new int[]{0x42bba9c0,0x186e548c,0x006e548c},
                new float[]{0f,.42f,1f},Shader.TileMode.CLAMP);
            rim=new SweepGradient(x,y,
                new int[]{0xff91849e,0xff9280a8,0xffb7a1c4,0xffdfd2e6,0xff91849e},
                new float[]{0f,.27f,.48f,.68f,1f});
        }
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            float x=getWidth()*.5f,y=getHeight()*.5f,r=radius;
            if(base==null||r<=0)return;
            float t=phase*6.2831853f;
            float breath=.5f-.5f*(float)Math.cos(t);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(atmosphere);
            paint.setAlpha(202+(int)(28*breath));
            canvas.drawCircle(x,y,r*1.25f,paint);
            paint.setShader(base);
            paint.setAlpha(255);
            canvas.drawCircle(x,y,r,paint);
            canvas.save();
            canvas.clipPath(circleClip(x,y,r));
            // Whole-period motion makes the loop seamless. The surface moves
            // gently while the circle and its text remain completely steady.
            float dx=(float)Math.sin(t)*r*.035f,dy=(float)Math.cos(t)*r*.025f;
            lightMatrix.reset();lightMatrix.setTranslate(dx,dy);
            highlight.setLocalMatrix(lightMatrix);
            paint.setShader(highlight);
            paint.setAlpha(158+(int)(13*breath));
            canvas.drawCircle(x,y,r,paint);
            lightMatrix.reset();lightMatrix.setTranslate(-dx*.62f,dy*.66f);
            reflectedLight.setLocalMatrix(lightMatrix);
            paint.setShader(reflectedLight);
            paint.setAlpha(138+(int)(12*breath));
            canvas.drawCircle(x,y,r,paint);
            canvas.restore();
            paint.setShader(null);paint.setAlpha(255);
            // One thin, continuous border; the soft halo is drawn behind it.
            contour.setStyle(Paint.Style.STROKE);
            contour.setPathEffect(null);
            lightMatrix.reset();lightMatrix.setRotate((float)Math.sin(t)*7f,x,y);
            rim.setLocalMatrix(lightMatrix);
            contour.setShader(rim);
            contour.setAlpha(202+(int)(13*breath));
            contour.setStrokeWidth(rimWidth);
            canvas.drawCircle(x,y,r,contour);
            contour.setShader(null);contour.setAlpha(255);
            contour.setStyle(Paint.Style.FILL);
        }
        private Path circleClip(float x,float y,float r){
            clip.reset();clip.addCircle(x,y,r,Path.Direction.CW);
            return clip;
        }
        private final Path clip=new Path();
    }
}
