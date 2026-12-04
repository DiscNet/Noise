package com.discnet.noise;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.RippleDrawable;
import android.view.*;
import android.widget.*;

/** The moving artwork and its caption form one import action. */
final class HomeScreen extends FrameLayout {
    private final OrganicBackdrop backdrop;
    private final Sphere sphere;
    private final LinearLayout resumeGroup;
    private final TextView resume;
    private boolean hostActive, covered;

    HomeScreen(Context c, Runnable onImport, Runnable onCamera, Runnable onProjects,
               Runnable onSettings, Runnable onResume, Runnable onAdvanced) {
        super(c);
        setBackgroundColor(EditorTheme.CANVAS);
        setClickable(true);
        ScrollView scroll = new ScrollView(c);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setPadding(0, 0, 0, dp(72));
        addView(scroll, new LayoutParams(-1, -1));
        LinearLayout page = new LinearLayout(c);
        page.setId(R.id.home_content);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(10), dp(20), dp(12));
        scroll.addView(page, new ScrollView.LayoutParams(-1, -2));

        LinearLayout header = new LinearLayout(c);
        header.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(header, new LinearLayout.LayoutParams(-1, -2));
        TextView logo = text("Noise!", 36, EditorTheme.INK);
        logo.setTypeface(NoiseTypography.bold(c));
        logo.setLetterSpacing(-.06f);
        header.addView(logo, new LinearLayout.LayoutParams(0, -2, 1));
        headerButton(header, IconArt.FOLDER, "Meus projetos", onProjects);
        headerButton(header, IconArt.SETTINGS, "Configurações", onSettings);

        LinearLayout cover = new LinearLayout(c);
        cover.setId(R.id.home_import);
        cover.setOrientation(LinearLayout.VERTICAL);
        cover.setBackground(EditorTheme.panel(c, EditorTheme.ACCENT, 0, 12, 0));
        cover.setClipToOutline(true);
        cover.setForeground(new RippleDrawable(ColorStateList.valueOf(0x26000000), null,
            EditorTheme.panel(c, EditorTheme.PAPER, 0, 12, 0)));
        cover.setFocusable(true);
        cover.setContentDescription("Importar foto para edição");
        cover.setOnClickListener(v -> onImport.run());
        LinearLayout.LayoutParams coverSize = new LinearLayout.LayoutParams(-1, -2);
        coverSize.topMargin = dp(14);
        page.addView(cover, coverSize);

        FrameLayout artwork = new FrameLayout(c);
        int height = getResources().getConfiguration().screenHeightDp;
        int artHeight = Math.max(140, Math.min(300, Math.round(height * .32f)));
        cover.addView(artwork, new LinearLayout.LayoutParams(-1, dp(artHeight)));
        backdrop = new OrganicBackdrop(c);
        backdrop.setId(R.id.home_ink);
        artwork.addView(backdrop, new LayoutParams(-1, -1));
        sphere = new Sphere(c);
        sphere.setId(R.id.home_sphere);
        sphere.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        artwork.addView(sphere, new LayoutParams(-1, -1));
        // Observe in the shader's local coordinates. Let the parent own the click.
        cover.setOnTouchListener((v, event) -> {
            if (event.getY() <= artwork.getHeight() || event.getActionMasked() != MotionEvent.ACTION_DOWN) {
                backdrop.observe(event);
            }
            return false;
        });
        LinearLayout caption = new LinearLayout(c);
        caption.setGravity(Gravity.CENTER_VERTICAL);
        caption.setPadding(dp(16), dp(8), dp(16), dp(8));
        caption.setMinimumHeight(dp(60));
        caption.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        cover.addView(caption, new LinearLayout.LayoutParams(-1, -2));
        TextView importTitle = text("Importar foto", 23, EditorTheme.ON_ACCENT);
        importTitle.setTypeface(NoiseTypography.bold(c));
        importTitle.setLetterSpacing(-.035f);
        caption.addView(importTitle, new LinearLayout.LayoutParams(0, -2, 1));
        caption.addView(glyph(IconArt.ARROW, EditorTheme.ON_ACCENT),
            new LinearLayout.LayoutParams(dp(24), dp(24)));

        TextView section = text("Ferramentas", 19, EditorTheme.INK);
        section.setTypeface(NoiseTypography.bold(c));
        section.setPadding(0, dp(22), 0, dp(8));
        page.addView(section, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout tools = new LinearLayout(c);
        tools.setOrientation(LinearLayout.VERTICAL);
        tools.setBackground(EditorTheme.panel(c, EditorTheme.SURFACE, 0, 10, 0));
        tools.setClipToOutline(true);
        page.addView(tools, new LinearLayout.LayoutParams(-1, -2));
        toolRow(tools, R.id.home_camera, IconArt.CAMERA, "Câmera", "Capturar uma foto", onCamera);
        View divider = new View(c);
        divider.setBackgroundColor(EditorTheme.LINE);
        LinearLayout.LayoutParams dividerSize = new LinearLayout.LayoutParams(-1, dp(1));
        dividerSize.setMargins(dp(60), 0, dp(16), 0);
        tools.addView(divider, dividerSize);
        toolRow(tools, R.id.home_studio, IconArt.LAYERS, "Advanced Studio", "Editar com camadas", onAdvanced);

        resumeGroup = new LinearLayout(c);
        resumeGroup.setOrientation(LinearLayout.VERTICAL);
        resumeGroup.setPadding(0, dp(16), 0, 0);
        resumeGroup.setVisibility(GONE);
        page.addView(resumeGroup, new LinearLayout.LayoutParams(-1, -2));
        resumeGroup.addView(text("Continuar projeto", 14, EditorTheme.MUTED));
        resume = text("", 16, EditorTheme.INK);
        resume.setTypeface(NoiseTypography.medium(c));
        resume.setGravity(Gravity.CENTER_VERTICAL);
        resume.setMinHeight(dp(48));
        resume.setSingleLine(true);
        resume.setEllipsize(android.text.TextUtils.TruncateAt.END);
        resume.setBackground(EditorTheme.touchSurface(c, EditorTheme.CANVAS, 6));
        resume.setFocusable(true);
        resume.setOnClickListener(v -> onResume.run());
        resumeGroup.addView(resume, new LinearLayout.LayoutParams(-1, -2));
    }

    private void headerButton(LinearLayout header, int icon, String label, Runnable action) {
        ImageView button = IconArt.button(getContext(), icon, label);
        button.setBackground(EditorTheme.touchSurface(getContext(), EditorTheme.CANVAS, 8));
        button.setTooltipText(label);
        button.setOnClickListener(v -> action.run());
        header.addView(button, new LinearLayout.LayoutParams(dp(48), dp(48)));
    }

    private ImageView glyph(int icon, int color) {
        ImageView view = new ImageView(getContext());
        view.setImageDrawable(new IconArt(icon, color));
        view.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
    }

    private void toolRow(LinearLayout parent, int id, int icon, String title, String detail, Runnable action) {
        Context c = getContext();
        LinearLayout row = new LinearLayout(c);
        row.setId(id);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(64));
        row.setPadding(dp(16), dp(8), dp(16), dp(8));
        row.setBackground(EditorTheme.touchSurface(c, EditorTheme.SURFACE, 0));
        row.setContentDescription(title + ". " + detail);
        row.setFocusable(true);
        row.setOnClickListener(v -> action.run());
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
        row.addView(glyph(icon, EditorTheme.ACCENT), new LinearLayout.LayoutParams(dp(24), dp(24)));
        LinearLayout labels = new LinearLayout(c);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPadding(dp(20), 0, dp(8), 0);
        labels.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        TextView name = text(title, 16, EditorTheme.INK);
        name.setTypeface(NoiseTypography.bold(c));
        labels.addView(name);
        labels.addView(text(detail, 13, EditorTheme.MUTED));
        row.addView(glyph(IconArt.NEXT, EditorTheme.MUTED), new LinearLayout.LayoutParams(dp(16), dp(16)));
    }

    private int dp(float size) { return EditorTheme.dp(getContext(), size); }
    private TextView text(String value, int size, int color) {
        TextView view = new TextView(getContext());
        view.setTypeface(NoiseTypography.regular(getContext()));
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }
    void setRecent(String name) {
        boolean ready = name != null && !name.trim().isEmpty();
        resumeGroup.setVisibility(ready ? VISIBLE : GONE);
        resume.setText(ready ? name : "");
        resume.setContentDescription(ready ? "Retomar projeto " + name : null);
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
