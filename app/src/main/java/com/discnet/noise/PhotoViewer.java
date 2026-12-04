package com.discnet.noise;

import android.app.Activity;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

/** Immersive image viewer; no editing until the explicit Edit action. */
final class PhotoViewer extends FrameLayout {
    interface Actions {
        void back();
        void edit(Uri uri);
        void share(Uri uri);
        void download(MediaLibrary.Photo photo);
        void nearingEnd();
    }
    private final Activity activity;
    private final MediaLibrary media;
    private final Actions actions;
    private final ArrayList<MediaLibrary.Photo> items=new ArrayList<>();
    private final ZoomPhotoView image;
    private final LinearLayout header,footer;
    private final TextView title,counter;
    private TextView feedback;
    private final ExecutorService decode=Executors.newFixedThreadPool(2);
    private final android.util.LruCache<String,Bitmap> full=new android.util.LruCache<String,Bitmap>(42*1024*1024){
        @Override protected int sizeOf(String key,Bitmap value){return value.getByteCount();}
    };
    private final Set<String> inflight=Collections.synchronizedSet(new HashSet<>());
    private final Handler handler=new Handler(Looper.getMainLooper());
    private int index,serial;
    private boolean closed,controlsVisible=true;
    PhotoViewer(Activity a,MediaLibrary store,List<MediaLibrary.Photo> source,
                int at,Actions action){
        super(a);activity=a;media=store;actions=action;
        items.addAll(source);index=Math.max(0,Math.min(at,items.size()-1));
        setBackgroundColor(0xff080808);
        setClickable(true);setFocusable(true);
        image=new ZoomPhotoView(a,new ZoomPhotoView.Gestures(){
            @Override public void controls(){toggleControls();}
            @Override public void page(int delta){move(delta);}
        });
        addView(image,new LayoutParams(-1,-1));

        header=new LinearLayout(a);header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(8),dp(4),dp(16),dp(4));
        header.setBackgroundColor(EditorTheme.CANVAS);
        LayoutParams hp=new LayoutParams(-1,-2,Gravity.TOP);
        addView(header,hp);
        ImageView back=IconArt.button(a,IconArt.BACK,"Voltar à galeria");
        back.setBackground(EditorTheme.touchSurface(a,EditorTheme.CANVAS,8));
        back.setImageDrawable(new IconArt(IconArt.BACK,0xffffffff));
        header.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));
        back.setOnClickListener(v->actions.back());
        LinearLayout text=new LinearLayout(a);text.setOrientation(LinearLayout.VERTICAL);
        text.setPadding(dp(14),0,0,0);
        header.addView(text,new LinearLayout.LayoutParams(0,-2,1));
        title=label("Fotografia",16,EditorTheme.INK);
        title.setTypeface(NoiseTypography.bold(a));
        title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        text.addView(title);
        counter=label("",13,EditorTheme.MUTED);text.addView(counter);

        footer=new LinearLayout(a);footer.setGravity(Gravity.CENTER);
        footer.setPadding(dp(8),dp(8),dp(8),dp(8));
        footer.setBackgroundColor(EditorTheme.SURFACE);
        LayoutParams fp=new LayoutParams(-1,-2,Gravity.BOTTOM);
        addView(footer,fp);
        makeAction(IconArt.SAVE,"Baixar",()->actions.download(current()));
        makeAction(IconArt.EDIT,"Editar",()->actions.edit(current().uri));
        makeAction(IconArt.SHARE,"Compartilhar",()->actions.share(current().uri));

        feedback=label("",14,EditorTheme.INK);
        feedback.setGravity(Gravity.CENTER);
        feedback.setPadding(dp(12),dp(7),dp(12),dp(7));
        feedback.setBackground(EditorTheme.panel(a,EditorTheme.RAISED,0,8,0));
        feedback.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        feedback.setVisibility(GONE);
        LayoutParams fb=new LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        fb.bottomMargin=dp(111);
        addView(feedback,fb);
        footer.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int desired=b-t+dp(10);
            if(fb.bottomMargin!=desired){fb.bottomMargin=desired;feedback.setLayoutParams(fb);}
        });
        render();
    }
    private MediaLibrary.Photo current(){return items.get(index);}
    private void makeAction(int icon,String description,Runnable action){
        boolean primary=icon==IconArt.EDIT;
        LinearLayout item=new LinearLayout(activity);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setMinimumHeight(dp(58));
        item.setPadding(dp(2),dp(5),dp(2),dp(5));
        item.setContentDescription(description);
        item.setFocusable(true);
        item.setBackground(EditorTheme.touchSurface(activity,primary?EditorTheme.ACCENT:EditorTheme.SURFACE,8));
        item.setOnClickListener(v->action.run());
        int ink=primary?EditorTheme.ON_ACCENT:EditorTheme.INK;
        ImageView glyph=new ImageView(activity);
        glyph.setImageDrawable(new IconArt(icon,ink));
        glyph.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        item.addView(glyph,new LinearLayout.LayoutParams(dp(22),dp(22)));
        TextView caption=label(description,13,ink);
        caption.setGravity(Gravity.CENTER);
        caption.setTypeface(NoiseTypography.medium(activity));
        caption.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        item.addView(caption,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout.LayoutParams width=new LinearLayout.LayoutParams(0,-2,1);
        width.setMargins(dp(2),0,dp(2),0);
        footer.addView(item,width);
    }
    private TextView label(String s,int size,int color){
        TextView v=new TextView(activity);v.setText(s);v.setTextSize(size);
        v.setTypeface(NoiseTypography.regular(activity));v.setTextColor(color);v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }
    int count(){return items.size();}
    int position(){return index;}
    void append(List<MediaLibrary.Photo> added){
        if(closed)return;
        HashSet<Long> seen=new HashSet<>();
        for(MediaLibrary.Photo p:items)seen.add(p.id);
        for(MediaLibrary.Photo p:added)if(seen.add(p.id))items.add(p);
        if(!items.isEmpty())updateCounter(current());
    }
    void showMessage(String message){
        if(closed)return;
        feedback.setText(message);feedback.setVisibility(VISIBLE);
        handler.removeCallbacks(clearMessage);
        handler.postDelayed(clearMessage,2300);
    }
    private final Runnable clearMessage=()->feedback.setVisibility(GONE);
    void toggleControls(){
        controlsVisible=!controlsVisible;
        for(View bar:new View[]{header,footer}){
            bar.animate().cancel();
            if(controlsVisible)bar.setVisibility(VISIBLE);
            bar.setImportantForAccessibility(controlsVisible?IMPORTANT_FOR_ACCESSIBILITY_AUTO:
                IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            bar.animate().alpha(controlsVisible?1f:0f).setDuration(160).withEndAction(()->{
                if(!controlsVisible)bar.setVisibility(INVISIBLE);
            }).start();
        }
    }
    void move(int delta){
        int next=index+delta;
        if(next<0||next>=items.size()){
            if(next>=items.size())actions.nearingEnd();
            image.animate().translationX(delta>0?-dp(14):dp(14)).setDuration(90)
                .withEndAction(()->image.animate().translationX(0).setDuration(135).start()).start();
            return;
        }
        // Keep the outgoing bitmap on a temporary image layer while the
        // incoming image actually travels across the width of the viewport.
        // This makes the transition spatial, not a tiny fade on one ImageView.
        image.animate().cancel();
        final int distance=Math.max(getWidth(),dp(300));
        ImageView outgoing=new ImageView(activity);
        outgoing.setBackgroundColor(0xff080808);
        outgoing.setImageDrawable(image.getDrawable());
        outgoing.setScaleType(ImageView.ScaleType.FIT_CENTER);
        addView(outgoing,1,new LayoutParams(-1,-1));
        index=next;
        render();
        image.setTranslationX((delta>0?1:-1)*distance);
        image.setAlpha(1f);
        android.view.animation.Interpolator easing=
            new android.view.animation.DecelerateInterpolator(1.35f);
        outgoing.animate().translationX((delta>0?-1:1)*distance)
            .setInterpolator(easing).setDuration(280)
            .withEndAction(()->removeView(outgoing)).start();
        image.animate().translationX(0).setInterpolator(easing)
            .setDuration(280).start();
    }
    private void updateCounter(MediaLibrary.Photo photo){
        counter.setText((index+1)+" de "+items.size()+"  ·  "+MediaLibrary.dateTitle(photo.added));
    }
    private void render(){
        if(closed||items.isEmpty())return;
        MediaLibrary.Photo p=current();
        title.setText(p.name);
        updateCounter(p);
        final int token=++serial;
        // Move() owns the slide transform; render only swaps photo content.
        // Preloaded neighbours appear immediately without an empty frame.
        image.setImageBitmap(null);
        Bitmap ready=full.get(p.uri.toString());
        if(ready!=null)image.setImageBitmap(ready);
        else{
            media.thumbnail(p,540,bitmap->{
                if(!closed&&token==serial&&image.getDrawable()==null)
                    image.setImageBitmap(bitmap);
            });
            load(p,token,true);
        }
        if(index>=items.size()-8)actions.nearingEnd();
        if(index>0)load(items.get(index-1),token,false);
        if(index+1<items.size())load(items.get(index+1),token,false);
    }
    private void load(MediaLibrary.Photo photo,int token,boolean visible){
        String key=photo.uri.toString();
        if(full.get(key)!=null||!inflight.add(key)||closed)return;
        decode.execute(()->{
            Bitmap bmp=null;
            try{bmp=media.decode(photo.uri,2048);}
            catch(Exception|OutOfMemoryError error){
                if(visible)handler.post(()->showMessage("Esta imagem não está disponível"));
            }finally{inflight.remove(key);}
            if(closed){if(bmp!=null)bmp.recycle();return;}
            if(bmp==null)return;
            full.put(key,bmp);
            Bitmap decoded=bmp;
            handler.post(()->{
                if(!closed&&token==serial&&visible)image.setImageBitmap(decoded);
            });
        });
    }
    void close(){
        closed=true;serial++;
        handler.removeCallbacksAndMessages(null);
        decode.shutdownNow();
        image.setImageDrawable(null);
        // Evict only after clearing the drawable; worker checks closed.
        full.evictAll();
    }
    private int dp(float v){return EditorTheme.dp(activity,v);}
}
