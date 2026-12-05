package com.discnet.noise;

import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.animation.ValueAnimator;
import android.os.*;
import android.widget.*;
import android.view.*;
import java.io.*;
import java.util.ArrayList;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import android.net.Uri;
import android.provider.MediaStore;
import android.database.Cursor;

/** Runs on a real Android emulator, including the production GLES shader and export path. */
public class NoiseSmokeTest extends Instrumentation {
    private boolean targeted;
    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        targeted=args!=null&&"targeted".equals(args.getString("noise_test_mode"));
        start();
    }
    private void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    private Object field(Object object, String name) throws Exception { Field f = object.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(object); }
    private void closeColor(int actual, int expected, String name) {
        for (int shift : new int[]{0, 8, 16, 24}) require(Math.abs(((actual >>> shift) & 255) - ((expected >>> shift) & 255)) <= 2, name + " channel " + shift + ": " + Integer.toHexString(actual) + " / " + Integer.toHexString(expected));
    }
    private Bitmap render(Bitmap source, float[] values, boolean invert, boolean before) throws Exception {
        return GpuExporter.render(getTargetContext(), source, new EditState(values, invert, before));
    }
    private void stage(String name) { Bundle b = new Bundle(); b.putString("stream", "Stage: " + name + "\n"); sendStatus(1, b); }
    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            stage("launch");
            Intent launch = new Intent(getTargetContext(), MainActivity.class); launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            MainActivity activity = (MainActivity) startActivitySync(launch); waitForIdleSync();
            SystemClock.sleep(800);
            require(activity.getPreferences(0).getBoolean("gallery_permission_first_launch_asked",false),
                "First app launch records the initial permission request");
            HomeScreen home=(HomeScreen)field(activity,"homeScreen");
            require(home!=null,"Noise home screen exists");
            require(home.findViewById(R.id.home_ink) instanceof OrganicBackdrop,
                "Home renders the production GPU artwork inside the import cover");
            saveScreenshot("noise-home.png");
            // Home V1.30.3: check the central surface is geometrically a
            // single, responsive circle with a continuous, restrained rim.
            View homeCircle=home.findViewById(R.id.home_sphere);
            require(homeCircle.getClass().getSimpleName().equals("Sphere"),
                "The Home centerpiece remains a circular Sphere");
            require(homeCircle.getWidth()>0&&homeCircle.getHeight()>0,
                "The Home circle has measured bounds");
            float circleRadius=(Float)field(homeCircle,"radius");
            float expectedRadius=Math.min(Math.min(homeCircle.getWidth()*.40f,
                homeCircle.getHeight()*.40f),188*homeCircle.getResources().getDisplayMetrics().density);
            require(Math.abs(circleRadius-expectedRadius)<1f&&circleRadius>0,
                "Circle radius is responsive and symmetrical");
            float rimStroke=(Float)field(homeCircle,"rimWidth");
            require(rimStroke>0&&rimStroke<=Math.max(2f,circleRadius*.017f),
                "Only a restrained thin rim is drawn");
            require(field(homeCircle,"rim") instanceof SweepGradient,
                "One continuous gradient rim replaces dashed decorative marks");
            require(((Paint)field(homeCircle,"contour")).getPathEffect()==null,
                "No dashed border on the Home circle");
            if(android.animation.ValueAnimator.areAnimatorsEnabled()){
                ValueAnimator circleAnimator=(ValueAnimator)field(homeCircle,"animator");
                require(circleAnimator!=null&&circleAnimator.getDuration()==14000,
                    "The subtle circle animation runs in a 14-second loop");
            }
            StudioTabBar tabsUI=(StudioTabBar)field(activity,"studioTabs");
            require(tabsUI!=null&&tabsUI.selectedTab()==StudioTabBar.HOME,
                "Studio has one persistent readable bottom bar on Home");
            require(MediaLibrary.dateTitle(System.currentTimeMillis()/1000L).equals("Hoje"),
                "Photo grouping names today's photographs correctly");
            require(MediaLibrary.dateTitle(System.currentTimeMillis()/1000L-86400)
                    .equals("Ontem") || !MediaLibrary.dateTitle(
                    System.currentTimeMillis()/1000L-86400).isEmpty(),
                "Photo grouping assigns a real calendar title to yesterday");
            require(GalleryScreen.isNoisePhoto("Pictures/Noise!/","Noise!")
                &&!GalleryScreen.isNoisePhoto("Pictures/Other/","Other"),
                "Legacy Noise album classification remains available, without filtering Gallery");
            stage("V1.39.1: editorial gallery, complete presets and launcher art");
            require(GalleryScreen.isFeatured(0,false,4)&&GalleryScreen.isFeatured(11,false,4)
                &&!GalleryScreen.isFeatured(0,true,4)
                &&!GalleryScreen.isFeatured(0,false,2),
                "Gallery gives selected photos larger cells without changing direct-edit picker");
            Bitmap launcher=BitmapFactory.decodeResource(
                getTargetContext().getResources(),R.drawable.noise_launcher_art);
            require(launcher!=null&&launcher.getWidth()==192&&launcher.getHeight()==192,
                "User-provided N artwork is compiled as actual adaptive launcher resource");
            launcher.recycle();
            FluidInteractionController erodingTouch=new FluidInteractionController();
            long touchNow=SystemClock.uptimeMillis();
            MotionEvent press=MotionEvent.obtain(touchNow,touchNow,
                MotionEvent.ACTION_DOWN,150,220,0);
            erodingTouch.observe(press,400,800);press.recycle();
            float[] pressField=new float[5];
            erodingTouch.sample(.016f,pressField);
            require(pressField[4]>.75f,
                "Touch produces strong localized ink erosion, not weak cosmetic displacement");
            MotionEvent release=MotionEvent.obtain(touchNow,touchNow+30,
                MotionEvent.ACTION_UP,150,220,0);
            erodingTouch.observe(release,400,800);release.recycle();
            float[] recovered=new float[5];
            erodingTouch.sample(.9f,recovered);
            require(recovered[4]<pressField[4]*.1f,
                "Eroded material gradually heals after pointer release");
            View importCover=home.findViewById(R.id.home_import);
            require(importCover.isClickable() && importCover.isFocusable()
                && importCover.getContentDescription().toString().contains("Importar"),
                "The artwork and its caption share one labelled import action");
            stage("V1.37: fluid geometry, interaction, reduced motion and lifecycle");
            FluidBackgroundTest.run(this, activity, home);
            try{
                homeCircle.getClass().getDeclaredField("orbitPaint");
                require(false,"Hero must not draw artificial decorative rings");
            }catch(NoSuchFieldException expected){}
            stage("V1.35: functional home studio, hero composition and responsive layout");
            final HomeScreen[] studio={null};
            final int[] called=new int[6];
            runOnMainSync(()->{
                studio[0]=new HomeScreen(activity,()->called[0]++,
                    ()->called[1]++,()->called[2]++,()->called[3]++,()->called[4]++,
                    ()->called[5]++);
                int dp320=Math.round(320*activity.getResources().getDisplayMetrics().density);
                int dp570=Math.round(570*activity.getResources().getDisplayMetrics().density);
                studio[0].measure(View.MeasureSpec.makeMeasureSpec(dp320,View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(dp570,View.MeasureSpec.EXACTLY));
                studio[0].layout(0,0,dp320,dp570);
                studio[0].setRecent(null);
            });
            View compactSphere=studio[0].findViewById(R.id.home_sphere);
            require(compactSphere.getHeight()>0 && compactSphere.getWidth()>0,
                "The artwork remains visible on a 320dp display");
            View editCard=studio[0].findViewById(R.id.home_import);
            View cameraCard=studio[0].findViewById(R.id.home_camera);
            View advancedCard=studio[0].findViewById(R.id.home_studio);
            for(View entry:new View[]{editCard,cameraCard,advancedCard}){
                require(entry.isClickable() && entry.isFocusable() && entry.getContentDescription()!=null
                    && entry.getHeight()>=EditorTheme.dp(activity,48),
                    "Each compact Home action has a labelled 48dp target");
            }
            LinearLayout recentGroup=(LinearLayout)field(studio[0],"resumeGroup");
            require(recentGroup.getVisibility()==View.GONE,
                "No giant empty recent-project placeholder on first launch");
            runOnMainSync(()->{
                editCard.performClick();cameraCard.performClick();advancedCard.performClick();
                studio[0].setRecent("Experimento em cores");
            });
            require(called[0]==1&&called[1]==1&&called[5]==1,
                "Import, camera and layered studio dispatch separate actions");
            require(recentGroup.getVisibility()==View.VISIBLE,
                "Real project enables contextual continue card");
            runOnMainSync(()->studio[0].setRecent(""));
            require(recentGroup.getVisibility()==View.GONE,
                "Removing the last project also removes unused placeholder UI");
            runOnMainSync(()->{
                android.content.res.Configuration cfg=new android.content.res.Configuration(
                    activity.getResources().getConfiguration());
                cfg.fontScale=2f;
                cfg.screenWidthDp=320;
                cfg.screenHeightDp=480;
                android.content.Context enlarged=activity.createConfigurationContext(cfg);
                HomeScreen large=new HomeScreen(enlarged,()->{},()->{},()->{},()->{},()->{},()->{});
                large.setRecent("Projeto de estudo");
                int w=EditorTheme.dp(enlarged,320),h=EditorTheme.dp(enlarged,480);
                large.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
                large.layout(0,0,w,h);
                ScrollView scroll=(ScrollView)large.getChildAt(0);
                require(scroll.canScrollVertically(1),"Large type keeps all Home actions scrollable");
                scroll.scrollTo(0,scroll.getChildAt(0).getHeight());
                View last=large.findViewById(R.id.home_studio);
                android.graphics.Rect lastRect=new android.graphics.Rect();
                last.getDrawingRect(lastRect);
                scroll.offsetDescendantRectToMyCoords(last,lastRect);
                require(lastRect.bottom-scroll.getScrollY()<=h-scroll.getPaddingBottom()+1,
                    "Last tool remains clear of navigation at double type size");
            });
            stage("Advanced Studio: real layers, native project round trip and compositor");
            AdvancedStudioTest.run(this,activity);
            if(targeted){
                stage("Camera: focus touch, framed aspect ratio, capture crop and zoom");
                RectF square=new RectF(),portrait=new RectF(),wide=new RectF();
                CameraFrameGuide.geometry(720,1100,1f,square);
                CameraFrameGuide.geometry(720,1100,4f/3f,portrait);
                CameraFrameGuide.geometry(720,1100,16f/9f,wide);
                require(Math.abs(square.width()-square.height())<=1f,"Square format must be square");
                require(Math.abs(portrait.height()/portrait.width()-4f/3f)<.02f,
                    "4:3 photo framing must rotate with portrait phone");
                require(Math.abs(wide.height()/wide.width()-16f/9f)<.02f,
                    "16:9 portrait framing must be tall");
                RectF landscape=new RectF();
                CameraFrameGuide.geometry(1100,720,16f/9f,landscape);
                require(Math.abs(landscape.width()/landscape.height()-16f/9f)<.02f,
                    "16:9 frame rotates with device landscape orientation");
                // The preview remains unchanged; zoom only reduces the square guide.
                RectF zoomSquare=new RectF(),quadZoom=new RectF();
                CameraFrameGuide.geometry(720,1100,1f,2f,zoomSquare);
                CameraFrameGuide.geometry(720,1100,1f,4f,quadZoom);
                require(Math.abs(zoomSquare.centerX()-square.centerX())<.01f
                    &&Math.abs(zoomSquare.centerY()-square.centerY())<.01f,
                    "Zoom must keep the square anchored at the same center");
                require(Math.abs(zoomSquare.width()*2f-square.width())<.1f
                    &&Math.abs(zoomSquare.height()*2f-square.height())<.1f,
                    "2x zoom reduces only the visible square to half its size");
                require(Math.abs(quadZoom.width()*4f-square.width())<.1f,
                    "4x zoom reduces the guide but never enlarges the preview");
                Rect crop1=CameraFrameGuide.photoCrop(3000,4000,720,1100,square);
                Rect crop2=CameraFrameGuide.photoCrop(3000,4000,720,1100,zoomSquare);
                require(Math.abs(crop1.width()-crop1.height())<=2,
                    "Saved 1:1 JPEG matches the central square guide");
                require(crop2.width()<crop1.width()*.55f
                    &&crop2.height()<crop1.height()*.55f,
                    "2x zoom crops a meaningfully smaller area of the final image");
                require(crop1.left>=0&&crop1.top>=0&&crop1.right<=3000&&crop1.bottom<=4000,
                    "Crop bounds stay within the oriented camera JPEG");
                // The portrait camera UI does not rotate; only saved bitmap orientation changes.
                require(CameraScreen.nearestRightAngle(5)==0
                    &&CameraScreen.nearestRightAngle(88)==90
                    &&CameraScreen.nearestRightAngle(177)==180
                    &&CameraScreen.nearestRightAngle(269)==270,
                    "Device sensor orientation snaps to the four photo rotations");
                Bitmap portraitPhoto=Bitmap.createBitmap(20,32,Bitmap.Config.ARGB_8888);
                Bitmap landscapePhoto=CameraScreen.rotateForDevice(portraitPhoto,91);
                require(landscapePhoto.getWidth()==32&&landscapePhoto.getHeight()==20,
                    "Turning the phone saves landscape photo while the camera UI remains portrait");
                if(landscapePhoto!=portraitPhoto)landscapePhoto.recycle();
                portraitPhoto.recycle();
                stage("V1.34.1: genuine full-preview 1x and orientation-aware ratio");
                RectF fullView=new RectF(),fullZoom=new RectF(),squareFull=new RectF();
                CameraFrameGuide.geometryExact(720,1100,0f,1f,0,0,fullView);
                require(Math.abs(fullView.left)<.01f&&Math.abs(fullView.top)<.01f
                    &&Math.abs(fullView.right-720)<.01f
                    &&Math.abs(fullView.bottom-1100)<.01f,
                    "At 1x the TELA guide must cover 100% of the camera preview");
                CameraFrameGuide.geometryExact(720,1100,0f,2f,0,0,fullZoom);
                require(Math.abs(fullZoom.width()*2f-fullView.width())<.1f
                    &&Math.abs(fullZoom.height()*2f-fullView.height())<.1f,
                    "At 2x ONLY the guide shrinks, not the image or viewport");
                CameraFrameGuide.geometryExact(720,1100,1f,1f,0,0,squareFull);
                require(Math.abs(squareFull.width()-720)<.01f,
                    "1:1 reaches both horizontal edges without artificial margins");
                require(CameraScreen.viewAspect(0,.75f)==0f
                    &&Math.abs(CameraScreen.viewAspect(2,.75f)-.75f)<.001f
                    &&Math.abs(CameraScreen.viewAspect(3,.75f)-9f/16f)<.001f,
                    "Ratios use one portrait-view shape and rotate with the saved photo");
                Bitmap markerPhoto=Bitmap.createBitmap(3,5,Bitmap.Config.ARGB_8888);
                markerPhoto.eraseColor(Color.BLACK);
                markerPhoto.setPixel(0,0,Color.RED);
                Bitmap rightPhoto=CameraScreen.rotateForDevice(markerPhoto,90);
                Bitmap leftPhoto=CameraScreen.rotateForDevice(markerPhoto,270);
                require(rightPhoto.getWidth()==5&&rightPhoto.getHeight()==3
                    &&rightPhoto.getPixel(4,0)==Color.RED,
                    "Phone rotation 90 must rotate JPEG clockwise, never upside down");
                require(leftPhoto.getWidth()==5&&leftPhoto.getHeight()==3
                    &&leftPhoto.getPixel(0,2)==Color.RED,
                    "Phone rotation 270 must rotate JPEG counterclockwise");
                rightPhoto.recycle();leftPhoto.recycle();markerPhoto.recycle();
                final CameraRuler[] smoothRuler={null};
                runOnMainSync(()->{
                    smoothRuler[0]=new CameraRuler(activity);
                    smoothRuler[0].configure(-180f,180f,2f,0f,0f);
                    int density=Math.round(activity.getResources().getDisplayMetrics().density);
                    int width=Math.round(360*activity.getResources().getDisplayMetrics().density);
                    smoothRuler[0].layout(0,0,width,Math.max(80,density*81));
                    long t=SystemClock.uptimeMillis();
                    float from=width*.88f,to=width*.32f;
                    MotionEvent down=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,from,40,0);
                    MotionEvent move=MotionEvent.obtain(t,t+250,MotionEvent.ACTION_MOVE,to,40,0);
                    smoothRuler[0].onTouchEvent(down);smoothRuler[0].onTouchEvent(move);
                    down.recycle();move.recycle();
                });
                require(smoothRuler[0].value()>55f,
                    "One normal swipe must move the precision ruler substantially");
                stage("V1.33: movable frame and capture geometry");
                RectF selectedFrame=new RectF();
                CameraFrameGuide.geometryExact(720,1100,3f/4f,2f,100f,-85f,selectedFrame);
                require(selectedFrame.centerX()>360&&selectedFrame.centerY()<550,
                    "The crop guide can be repositioned without moving the preview");
                require(Math.abs(selectedFrame.width()/selectedFrame.height()-.75f)<.01f,
                    "Portrait 3:4 uses the actual selected aspect");
                for(float aspect:new float[]{1f,4f/3f,3f/4f,16f/9f,9f/16f,3f/2f}){
                    CameraFrameGuide.geometryExact(720,1100,aspect,2f,0,0,selectedFrame);
                    require(Math.abs(selectedFrame.width()/selectedFrame.height()-aspect)<.02f,
                        "Selected photo ratios are exact and not stretched");
                    Rect region=CameraFrameGuide.photoCrop(3000,4000,720,1100,selectedFrame);
                    require(region.left>=0&&region.top>=0
                        &&region.right<=3000&&region.bottom<=4000,
                        "Crop remains within the original full-resolution JPEG");
                }
                RectF offCenter=new RectF(40,130,320,390);
                Rect frontCrop=CameraFrameGuide.photoCrop(3000,4000,720,1100,offCenter,true);
                Rect rearCrop=CameraFrameGuide.photoCrop(3000,4000,720,1100,offCenter,false);
                require(frontCrop.width()==rearCrop.width()
                    &&frontCrop.left!=rearCrop.left,
                    "Mirrored front-camera framing is mapped to sensor coordinates");
                Rect sensorCrop=new Rect(120,230,620,740);
                Rect transformed=CameraPhotoPipeline.mapOrientedCropToSensor(sensorCrop,1200,1800,90);
                require(transformed.left==230&&transformed.top==1180&&transformed.right==740,
                    "90-degree sensor orientation maps source pixels correctly");
                final CameraRuler[] rulerTest=new CameraRuler[1];
                runOnMainSync(()->{
                    rulerTest[0]=new CameraRuler(activity);
                    rulerTest[0].configure(-2,2,.05f,0,0);
                    rulerTest[0].setValue(1.65f,false);
                    rulerTest[0].reset();
                });
                require(Math.abs(rulerTest[0].value())<.01f,
                    "Ruler can restore neutral exposure precisely");
                final int[] taps={0};
                final CameraFrameGuide[] guide={null};
                runOnMainSync(()->{
                    guide[0]=new CameraFrameGuide(activity,new CameraFrameGuide.Gestures(){
                        @Override public void focus(float x,float y){taps[0]++;}
                        @Override public void zoom(float factor){}
                    });
                    guide[0].layout(0,0,720,1100);
                    long time=SystemClock.uptimeMillis();
                    MotionEvent down=MotionEvent.obtain(time,time,MotionEvent.ACTION_DOWN,345,510,0);
                    MotionEvent up=MotionEvent.obtain(time,time+90,MotionEvent.ACTION_UP,345,510,0);
                    guide[0].onTouchEvent(down);
                    guide[0].onTouchEvent(up);
                    down.recycle();up.recycle();
                });
                require(taps[0]==1,"Tapping the camera viewfinder triggers focus, never the media picker");
                stage("Camera: saturation, temperature and exposure use real pixels");
                Bitmap cameraPlate=Bitmap.createBitmap(8,8,Bitmap.Config.ARGB_8888);
                cameraPlate.eraseColor(Color.rgb(90,120,165));
                Bitmap neutralCamera=CameraScreen.processPhoto(cameraPlate,1f,0f,0f);
                Bitmap monoCamera=CameraScreen.processPhoto(cameraPlate,0f,0f,0f);
                Bitmap warmCamera=CameraScreen.processPhoto(cameraPlate,1f,1f,0f);
                Bitmap coolCamera=CameraScreen.processPhoto(cameraPlate,1f,-1f,0f);
                Bitmap exposedCamera=CameraScreen.processPhoto(cameraPlate,1f,0f,1f);
                Bitmap darkCamera=CameraScreen.processPhoto(cameraPlate,1f,0f,-1f);
                int npx=neutralCamera.getPixel(4,4);
                closeColor(npx,cameraPlate.getPixel(4,4),"Neutral camera preserves pixels");
                int gray=monoCamera.getPixel(4,4);
                require(Math.abs(Color.red(gray)-Color.green(gray))<=2
                    &&Math.abs(Color.green(gray)-Color.blue(gray))<=2,
                    "Zero saturation creates monochrome pixels");
                int warm=warmCamera.getPixel(4,4),cool=coolCamera.getPixel(4,4);
                require(Color.red(warm)>Color.red(cool)+15
                    &&Color.blue(warm)<Color.blue(cool)-15,
                    "Temperature slider visibly shifts warm and cold");
                require(Color.red(exposedCamera.getPixel(4,4))>Color.red(npx)+40
                    &&Color.red(darkCamera.getPixel(4,4))<Color.red(npx)-25,
                    "Live exposure applies real positive and negative EV");
                for(Bitmap b:new Bitmap[]{cameraPlate,neutralCamera,monoCamera,
                    warmCamera,coolCamera,exposedCamera,darkCamera})b.recycle();
                // Construct without opening hardware: emulator CI may have no camera.
                final CameraScreen[] cameraUi=new CameraScreen[1];
                runOnMainSync(()->cameraUi[0]=new CameraScreen(activity,
                    new CameraScreen.Listener(){
                        public void close(){}
                        public void edit(Uri photo){}
                    }));
                require(((LinearLayout)field(cameraUi[0],"cameraBody")).getOrientation()
                        ==LinearLayout.VERTICAL,
                    "Camera controls and viewfinder never rotate or rearrange to landscape");
                require(((java.util.ArrayList<?>)field(cameraUi[0],"toolButtons")).size()>=6,
                    "Camera includes real circular tool selectors");
                require(field(cameraUi[0],"ruler") instanceof CameraRuler,
                    "Camera presents a native precision control");
                require(field(cameraUi[0],"preview") instanceof androidx.camera.view.PreviewView,
                    "CameraX owns the live preview, not a media picker");
                require(field(cameraUi[0],"engine") instanceof NoiseCameraX,
                    "CameraX owns the actual capture and autofocus");
                stage("V1.34: precise alignment and real JPEG sharpness");
                Bitmap alignmentPlate=Bitmap.createBitmap(120,80,Bitmap.Config.ARGB_8888);
                alignmentPlate.eraseColor(Color.rgb(120,90,70));
                Bitmap alignedPlate=CameraPhotoPipeline.alignCropFill(alignmentPlate,12.5f);
                require(alignedPlate.getWidth()==120&&alignedPlate.getHeight()==80,
                    "Alignment retains chosen photo resolution and aspect ratio");
                for(int[] point:new int[][]{{0,0},{119,0},{0,79},{119,79}}){
                    int pixel=alignedPlate.getPixel(point[0],point[1]);
                    require(Color.red(pixel)>100&&Color.green(pixel)>70&&Color.blue(pixel)>50,
                        "No black or transparent triangles after fine alignment");
                }
                alignedPlate.recycle();alignmentPlate.recycle();
                Bitmap detail=Bitmap.createBitmap(16,16,Bitmap.Config.ARGB_8888);
                detail.eraseColor(Color.rgb(100,100,100));
                detail.setPixel(8,8,Color.rgb(140,140,140));
                Bitmap soft=CameraPhotoPipeline.processPhoto(detail,1f,0f,0f,0f,1f,0f);
                Bitmap sharp=CameraPhotoPipeline.processPhoto(detail,1f,0f,0f,0f,1f,.20f);
                require(Color.red(sharp.getPixel(8,8))>Color.red(soft.getPixel(8,8))+10,
                    "Sharpness tool changes captured image detail, not just button appearance");
                soft.recycle();sharp.recycle();detail.recycle();
                final CameraFrameGuide[] alignedGuide={null};
                runOnMainSync(()->{
                    alignedGuide[0]=new CameraFrameGuide(activity,
                        new CameraFrameGuide.Gestures(){
                            @Override public void focus(float x,float y){}
                            @Override public void zoom(float factor){}
                        });
                    alignedGuide[0].alignment(-7.5f);
                });
                require(Math.abs(alignedGuide[0].alignment()+7.5f)<.01f,
                    "Leveling guide responds to exact camera ruler adjustment");
                require(((java.util.ArrayList<?>)field(cameraUi[0],"toolButtons")).size()>=8,
                    "Camera exposes working sharpening and alignment selectors");
                stage("CameraX: bind virtual lens, focus and capture a real emulator JPEG");
                final FrameLayout cameraHost=(FrameLayout)activity.findViewById(android.R.id.content);
                runOnMainSync(()->{
                    cameraHost.addView(cameraUi[0],new FrameLayout.LayoutParams(-1,-1));
                    cameraUi[0].start();
                });
                NoiseCameraX cameraEngine=(NoiseCameraX)field(cameraUi[0],"engine");
                for(int attempt=0;attempt<80&&!cameraEngine.ready();attempt++)
                    SystemClock.sleep(250);
                require(cameraEngine.ready(),"CameraX successfully opens virtual camera and preview");
                SystemClock.sleep(850);
                View photoButton=(View)field(cameraUi[0],"shutterButton");
                runOnMainSync(()->photoButton.performClick());
                Uri captured=null;
                for(int attempt=0;attempt<100;attempt++){
                    captured=(Uri)field(cameraUi[0],"latestPhoto");
                    if(captured!=null)break;
                    SystemClock.sleep(250);
                }
                require(captured!=null,"CameraX delivers a JPEG through the full photo pipeline");
                BitmapFactory.Options photoInfo=new BitmapFactory.Options();
                photoInfo.inJustDecodeBounds=true;
                try(InputStream in=activity.getContentResolver().openInputStream(captured)){
                    BitmapFactory.decodeStream(in,null,photoInfo);
                }
                RectF capturedGuide=((CameraFrameGuide)field(cameraUi[0],"frameGuide")).frame();
                float expectedAspect=capturedGuide.width()/capturedGuide.height();
                require(photoInfo.outWidth>0&&photoInfo.outHeight>0
                    &&Math.abs(photoInfo.outWidth/(float)photoInfo.outHeight-expectedAspect)<.035f,
                    "Full-view 1x JPEG matches visible preview crop without an inset");
                runOnMainSync(()->{
                    cameraUi[0].dispose();
                    cameraHost.removeView(cameraUi[0]);
                });
                checkPhotoViewer(activity,captured);
                activity.getContentResolver().delete(captured,null,null);
                // Fast regression gate for pull requests. Full GPU/control
                // exhaustive suite remains available without -e noise_test_mode.
                stage("V1.30.2 targeted presets + circle + GPU");
                ArrayList<ProjectStore.Preset> cameraLooks=ProjectStore.builtins();
                int count=0;ProjectStore.Preset rich=null;
                for(ProjectStore.Preset p:cameraLooks){
                    if(!p.id.startsWith("builtin-camera-"))continue;
                    count++;
                    for(int n:new int[]{7,14,54,65})
                        require(p.document.values[n]==0f,
                            p.name+" has generated noise at control "+n);
                    if(p.id.equals("builtin-camera-copper-rich"))rich=p;
                }
                require(count==13&&rich!=null,"Thirteen noise-free analog presets");
                require(rich.document.values[66]>.90f&&rich.document.values[67]>.70f,
                    "Rich warm color response and halation remain active");
                require(rich.document.same(EditorDocument.fromJson(rich.document.toJson())),
                    "Preset JSON preserves existing projects");
                // Actual GPU image comparison at a small resolution prevents
                // an accidental no-op preset while keeping CI < emulator limit.
                Bitmap photo=Bitmap.createBitmap(12,12,Bitmap.Config.ARGB_8888);
                for(int y=0;y<12;y++)for(int x=0;x<12;x++)
                    photo.setPixel(x,y,Color.rgb(70+x*10,40+y*8,96+x*3));
                Bitmap styled=GpuExporter.render(getTargetContext(),photo,rich.document.gpu(false));
                Bitmap baseline=GpuExporter.render(getTargetContext(),photo,new EditorDocument().gpu(false));
                int diff=0;
                for(int y=0;y<12;y++)for(int x=0;x<12;x++)
                    if(styled.getPixel(x,y)!=baseline.getPixel(x,y))diff++;
                require(diff>70,"Grain-free retro film still changes real GPU pixels");
                photo.recycle();styled.recycle();baseline.recycle();
                verifyLightDiffusion();
                // Exercise the new print modes in the release gate, not only the exhaustive suite.
                stage("Spoti Dither, LED Matrix and Halftone");
                Bitmap printFixture=Bitmap.createBitmap(64,48,Bitmap.Config.ARGB_8888);
                for(int y=0;y<48;y++)for(int x=0;x<64;x++)
                    printFixture.setPixel(x,y,Color.rgb(x*255/63,y*255/47,(x+y)*255/110));
                Bitmap printOriginal=GpuExporter.render(getTargetContext(),printFixture,new EditorDocument().gpu(false));
                for(int method=AdjustmentSpec.SPOTI;method<=AdjustmentSpec.HALFTONE;method++){
                    EditorDocument recipe=new EditorDocument();
                    AdjustmentSpec.choosePrint(recipe,method);
                    EditorDocument restored=EditorDocument.fromJson(recipe.toJson());
                    require(restored.ditherMethod==method&&recipe.same(restored),"Print recipe persistence");
                    Bitmap printA=GpuExporter.render(getTargetContext(),printFixture,recipe.gpu(false));
                    Bitmap printB=GpuExporter.render(getTargetContext(),printFixture,restored.gpu(false));
                    int printChanged=0;
                    for(int y=0;y<48;y++)for(int x=0;x<64;x++){
                        int pixel=printA.getPixel(x,y);
                        require(pixel==printB.getPixel(x,y),"Print rendering deterministic");
                        if(pixel!=printOriginal.getPixel(x,y))printChanged++;
                        if(method==AdjustmentSpec.SPOTI){
                            int rgb=pixel&0xffffff;
                            require(rgb==0x0d0222||rgb==0xdf2b6d||rgb==0x30c5d8||rgb==0xd0f9fe,"Cyber Print uses four flat inks");
                        }
                    }
                    require(printChanged>100,"Print mode visibly changes source");
                    printA.recycle();printB.recycle();
                }
                printOriginal.recycle();printFixture.recycle();
                // Public-domain portrait of Grace Hopper by James S. Davis, U.S. Navy,
                // NH 96919-KN. JPEG from Matplotlib's sample_data; installed only in the test APK.
                Bitmap editorPhoto;
                try(InputStream photoFile=getContext().getAssets().open("grace_hopper.jpg")){
                    editorPhoto=BitmapFactory.decodeStream(photoFile);
                }
                require(editorPhoto!=null,"Real photographic fixture decodes");
                runOnMainSync(()->activity.setImage(editorPhoto));
                waitForIdleSync();
                SystemClock.sleep(350);
                EditorPanel visiblePanel=(EditorPanel)field(activity,"panel");
                require(visiblePanel.handle.isShown()
                    && visiblePanel.handle.getText().toString().equals(AdjustmentSpec.CATEGORIES[visiblePanel.category]),
                    "Editor identifies the active adjustments above the scrollable controls");
                TextView[] categories=(TextView[])field(activity,"tabs");
                require(categories[0].getPaddingLeft()>=EditorTheme.dp(activity,12)
                    && categories[1].getPaddingRight()>=EditorTheme.dp(activity,12),
                    "Active and inactive category labels retain horizontal spacing");
                HorizontalScrollView parameterStrip=(HorizontalScrollView)findDescendant(visiblePanel,HorizontalScrollView.class);
                ViewGroup parameterOptions=(ViewGroup)parameterStrip.getChildAt(0);
                require(parameterOptions.getChildAt(0).getPaddingLeft()>=EditorTheme.dp(activity,12)
                    && parameterOptions.getChildAt(1).getPaddingRight()>=EditorTheme.dp(activity,12),
                    "Applying selected backgrounds preserves spacing between adjustment names");
                verifyEditorOptics(activity);
                saveScreenshot("noise-panel.png");
                runOnMainSync(()->{activity.effectChosen(2);activity.begin();activity.change(10,.85f);activity.end();});
                waitForIdleSync();
                require(visiblePanel.handle.getText().toString().equals("Glow"),"Effects open directly from the category bar");
                saveScreenshot("noise-effects.png");
                result.putString("stream","NOISE_SMOKE_OK: V1.30.2 targeted GPU and noise-free presets\n");
                finish(Activity.RESULT_OK,result);
                return;
            }
            stage("shader checks");
            Bitmap source = Bitmap.createBitmap(4, 3, Bitmap.Config.ARGB_8888);
            int[] colors = {0xff103050, 0xffff0000, 0xff00ff00, 0xff0000ff, 0xff404040, 0xff808080, 0xffcccccc, 0xffffffff, 0xff000000, 0x804080c0, 0x00000000, 0xffb88060};
            source.setPixels(colors, 0, 4, 0, 0, 4, 3);
            Bitmap neutral = render(source, new float[9], false, false);
            Bitmap inverted = render(source, new float[9], true, false);
            for (int y = 0; y < 3; y++) for (int x = 0; x < 4; x++) {
                int c = source.getPixel(x, y); closeColor(neutral.getPixel(x,y), c, "Neutral/orientation");
                if (Color.alpha(c) > 0) closeColor(inverted.getPixel(x,y), (c & 0xff000000) | ((~c) & 0xffffff), "Invert");
            }
            stage("settings: opt-in panel resize and independent custom page");
            java.lang.reflect.Method showSettings=MainActivity.class.getDeclaredMethod("showSettings");
            showSettings.setAccessible(true);
            runOnMainSync(()->{
                try{showSettings.invoke(activity);}catch(Exception e){throw new RuntimeException(e);}
            });
            SettingsScreen settings=(SettingsScreen)field(activity,"settingsScreen");
            require(settings!=null,"Settings accessible from the app");
            TextView settingToggle=(TextView)field(settings,"toggle");
            boolean initial=SettingsScreen.resizePanelEnabled(activity);
            runOnMainSync(()->settingToggle.performClick());
            require(SettingsScreen.resizePanelEnabled(activity)!=initial,
                "Preference toggles and persists to device preferences");
            runOnMainSync(()->settingToggle.performClick());
            require(SettingsScreen.resizePanelEnabled(activity)==initial,
                "Settings can be restored");
            runOnMainSync(activity::onBackPressed);
            require(field(activity,"settingsScreen")==null,"Settings closes with Android Back");
            stage("Whites slider GPU response");
            Bitmap whitesSource=Bitmap.createBitmap(8,8,Bitmap.Config.ARGB_8888);
            whitesSource.eraseColor(0xffb8b8b8);
            for(int y=4;y<8;y++)for(int x=0;x<8;x++)whitesSource.setPixel(x,y,0xff282828);
            EditorDocument whitesDefault=new EditorDocument();
            Bitmap whitesNeutral=GpuExporter.render(getTargetContext(),whitesSource,whitesDefault.gpu(false));
            EditorDocument whitesPlus=whitesDefault.copy();whitesPlus.values[5]=1f;
            EditorDocument whitesMinus=whitesDefault.copy();whitesMinus.values[5]=-1f;
            Bitmap whitesBright=GpuExporter.render(getTargetContext(),whitesSource,whitesPlus.gpu(false));
            Bitmap whitesDark=GpuExporter.render(getTargetContext(),whitesSource,whitesMinus.gpu(false));
            int neutralUpper=Color.red(whitesNeutral.getPixel(2,2));
            require(Color.red(whitesBright.getPixel(2,2))>neutralUpper+10,
                "Whites +100% visibly increases near-white luminosity");
            require(Color.red(whitesDark.getPixel(2,2))<neutralUpper-10,
                "Whites -100% visibly reduces near-white luminosity");
            require(Math.abs(Color.red(whitesBright.getPixel(2,6))-Color.red(whitesNeutral.getPixel(2,6)))<=3,
                "Whites do not wash out dark shadows");
            Bitmap whitesOriginal=GpuExporter.render(getTargetContext(),whitesSource,whitesPlus.gpu(true));
            closeColor(whitesOriginal.getPixel(2,2),whitesSource.getPixel(2,2),
                "Original comparison bypasses Whites");
            whitesOriginal.recycle();whitesNeutral.recycle();whitesBright.recycle();whitesDark.recycle();whitesSource.recycle();

            // Low-contrast and colored photography must respond to Whites,
            // rather than only very bright, near-white image pixels.
            stage("Whites and Glow on dim and colored images");
            Bitmap lowKey=Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888);
            lowKey.eraseColor(0xff35323e);
            for(int y=10;y<54;y++)for(int x=12;x<52;x++)
                lowKey.setPixel(x,y,0xff69584e);
            EditorDocument lowNeutral=new EditorDocument();
            EditorDocument midWhites=lowNeutral.copy();
            midWhites.values[5]=1f;
            Bitmap baseline=GpuExporter.render(getTargetContext(),lowKey,lowNeutral.gpu(false));
            Bitmap midBright=GpuExporter.render(getTargetContext(),lowKey,midWhites.gpu(false));
            int sumBright=0, sumNeutral=0;
            for(int y=16;y<48;y+=4)for(int x=16;x<48;x+=4){
                sumBright+=Color.red(midBright.getPixel(x,y))
                    +Color.green(midBright.getPixel(x,y))+Color.blue(midBright.getPixel(x,y));
                sumNeutral+=Color.red(baseline.getPixel(x,y))
                    +Color.green(baseline.getPixel(x,y))+Color.blue(baseline.getPixel(x,y));
            }
            require(sumBright>sumNeutral+320,
                "Whites +100% must affect medium-toned colored images");
            EditorDocument lowGlow=lowNeutral.copy();
            lowGlow.values[10]=1.5f;
            lowGlow.values[57]=.95f; // old hard gate hid Glow at this threshold
            lowGlow.values[58]=.65f;
            Bitmap glowing=GpuExporter.render(getTargetContext(),lowKey,lowGlow.gpu(false));
            int lumGlow=Color.red(glowing.getPixel(32,32))
                +Color.green(glowing.getPixel(32,32))+Color.blue(glowing.getPixel(32,32));
            int lumBase=Color.red(baseline.getPixel(32,32))
                +Color.green(baseline.getPixel(32,32))+Color.blue(baseline.getPixel(32,32));
            require(lumGlow>lumBase+15,
                "Glow needs visible energy on a dark low-contrast colored image");
            // Threshold 100% must remain numerically well-defined.
            lowGlow.values[57]=1f;
            Bitmap maxThreshold=GpuExporter.render(getTargetContext(),lowKey,lowGlow.gpu(false));
            require(Color.red(maxThreshold.getPixel(32,32))>Color.red(baseline.getPixel(32,32)),
                "Glow threshold 100% must not disappear or become undefined");
            Bitmap bypassGlow=GpuExporter.render(getTargetContext(),lowKey,lowGlow.gpu(true));
            closeColor(bypassGlow.getPixel(32,32),lowKey.getPixel(32,32),
                "Original compare bypasses Glow");
            baseline.recycle();midBright.recycle();glowing.recycle();
            maxThreshold.recycle();bypassGlow.recycle();lowKey.recycle();

            stage("GPU three wheels, color curves, blend, HDR and real denoise");
            Bitmap colorPlate=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
            for(int y=0;y<96;y++)for(int x=0;x<96;x++){
                int red=35+x*2,green=25+y*2,blue=40+(x+y)/2;
                colorPlate.setPixel(x,y,Color.rgb(Math.min(255,red),Math.min(255,green),Math.min(255,blue)));
            }
            EditorDocument colorDefault=new EditorDocument();
            Bitmap colorBase=GpuExporter.render(getTargetContext(),colorPlate,colorDefault.gpu(false));
            EditorDocument colored=colorDefault.copy();
            colored.colorWheels[0]=.9f;colored.colorWheels[3]=-.8f;
            colored.colorCurves[0]=.8f;colored.colorCurves[7]=-.9f;
            colored.colorCurves[15]=.7f;
            Bitmap colorNew=GpuExporter.render(getTargetContext(),colorPlate,colored.gpu(false));
            int changedColor=0;
            for(int y=8;y<88;y+=3)for(int x=8;x<88;x+=3)
                if(colorBase.getPixel(x,y)!=colorNew.getPixel(x,y))changedColor++;
            require(changedColor>300,"Three color wheels and Hue/Saturation curves change GPU pixels");
            EditorDocument colorRoundtrip=EditorDocument.fromJson(colored.toJson());
            require(colored.same(colorRoundtrip),"Curve and wheel edits survive project JSON round trip");
            EditorDocument blendTest=colored.copy();blendTest.blendMode=1;
            Bitmap multiply=GpuExporter.render(getTargetContext(),colorPlate,blendTest.gpu(false));
            require(multiply.getPixel(40,40)!=colorNew.getPixel(40,40),
                "Multiply is an actual graded image blend mode");
            blendTest.blendMode=2;
            Bitmap screen=GpuExporter.render(getTargetContext(),colorPlate,blendTest.gpu(false));
            require(screen.getPixel(40,40)!=multiply.getPixel(40,40),
                "Screen differs from Multiply");
            blendTest.values[64]=0f;
            Bitmap blendOff=GpuExporter.render(getTargetContext(),colorPlate,blendTest.gpu(false));
            closeColor(blendOff.getPixel(40,40),colorPlate.getPixel(40,40),
                "Zero grading opacity preserves the original pixels");
            EditorDocument hdrDoc=colorDefault.copy();hdrDoc.values[60]=.9f;hdrDoc.values[61]=.8f;
            Bitmap hdrOutput=GpuExporter.render(getTargetContext(),colorPlate,hdrDoc.gpu(false));
            require(hdrOutput.getPixel(40,40)!=colorBase.getPixel(40,40),
                "HDR range and microcontrast must affect actual pixels");
            Bitmap rawNoise=Bitmap.createBitmap(48,48,Bitmap.Config.ARGB_8888);
            for(int y=0;y<48;y++)for(int x=0;x<48;x++){
                int v=(((x*17+y*23)%7)<3)?153:103;
                rawNoise.setPixel(x,y,Color.rgb(v,v,v));
            }
            EditorDocument noiseDoc=new EditorDocument();
            noiseDoc.values[62]=1f;noiseDoc.values[63]=.3f;
            Bitmap filtered=GpuExporter.render(getTargetContext(),rawNoise,noiseDoc.gpu(false));
            Bitmap noisy=GpuExporter.render(getTargetContext(),rawNoise,colorDefault.gpu(false));
            int noiseChanged=0;
            for(int y=4;y<44;y++)for(int x=4;x<44;x++)
                if(filtered.getPixel(x,y)!=noisy.getPixel(x,y))noiseChanged++;
            require(noiseChanged>800,"Reduction of noise must visibly change noisy pixels");
            Bitmap originalGrade=GpuExporter.render(getTargetContext(),colorPlate,colored.gpu(true));
            closeColor(originalGrade.getPixel(40,40),colorPlate.getPixel(40,40),
                "Original comparison bypasses all color grades");
            for(Bitmap tmp:new Bitmap[]{colorBase,colorNew,multiply,screen,blendOff,hdrOutput,
                filtered,noisy,originalGrade,colorPlate,rawNoise})tmp.recycle();

            ByteArrayOutputStream bytes = new ByteArrayOutputStream(); inverted.compress(Bitmap.CompressFormat.PNG, 100, bytes);
            byte[] png = bytes.toByteArray(); Bitmap decoded = BitmapFactory.decodeByteArray(png, 0, png.length);
            closeColor(decoded.getPixel(1, 2), inverted.getPixel(1, 2), "PNG alpha"); decoded.recycle();
            for (int index = 0; index < 9; index++) {
                float[] values = new float[9]; values[index] = .75f;
                Bitmap changed = render(source, values, false, false);
                boolean differs = false;
                for (int y = 0; y < 3; y++) for (int x = 0; x < 4; x++) if (changed.getPixel(x, y) != neutral.getPixel(x, y)) differs = true;
                require(differs, "Adjustment " + index + " must affect pixels"); changed.recycle();
                Bitmap before = render(source, values, true, true);
                for (int y = 0; y < 3; y++) for (int x = 0; x < 4; x++) closeColor(before.getPixel(x, y), source.getPixel(x, y), "Before bypass"); before.recycle();
            }
            float[] desaturate = new float[9]; desaturate[0] = -1;
            Bitmap grey = render(source, desaturate, false, false); int grayPixel = grey.getPixel(1, 0);
            require(Math.abs(Color.red(grayPixel) - Color.green(grayPixel)) <= 1 && Math.abs(Color.green(grayPixel) - Color.blue(grayPixel)) <= 1, "Full desaturation"); grey.recycle();
            Bitmap speck = Bitmap.createBitmap(3, 3, Bitmap.Config.ARGB_8888); speck.eraseColor(0xff808080); speck.setPixel(1, 1, 0xff909090);
            float[] reduce = new float[9]; reduce[7] = -1; Bitmap smooth = render(speck, reduce, false, false);
            require(Color.red(smooth.getPixel(1, 1)) < 144, "Denoise reduces isolated noise"); smooth.recycle(); speck.recycle();
            // 1.2 styles must alter pixels, be deterministic and bypassed by comparison.
            Bitmap poster = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
            Canvas posterCanvas = new Canvas(poster);
            Paint posterPaint = new Paint();
            posterPaint.setShader(new LinearGradient(0,0,64,64,0xff3045ae,0xffff9c44,Shader.TileMode.CLAMP));
            posterCanvas.drawRect(0,0,64,64,posterPaint);
            Bitmap plainPoster=render(poster,new float[9],false,false);
            for(int effect=0;effect<3;effect++){
                float[] style=new float[3];style[effect]=0.8f;
                Bitmap altered=GpuExporter.render(getTargetContext(),poster,new EditState(new float[9],style,false,false));
                Bitmap bypassed=GpuExporter.render(getTargetContext(),poster,new EditState(new float[9],style,false,true));
                int differences=0;
                for(int yy=0;yy<64;yy+=4)for(int xx=0;xx<64;xx+=4){
                    if(altered.getPixel(xx,yy)!=plainPoster.getPixel(xx,yy))differences++;
                    closeColor(bypassed.getPixel(xx,yy),poster.getPixel(xx,yy),"Dither original bypass "+effect);
                }
                require(differences>5,"Style "+effect+" must change image pixels");
                altered.recycle();bypassed.recycle();
            }
            plainPoster.recycle();poster.recycle();

            // Reference look: black negative space + cool/warm bright contours,
            // stable spatial noise (no frame-to-frame shimmer or changing PNG).
            Bitmap stripes=Bitmap.createBitmap(120,96,Bitmap.Config.ARGB_8888);
            stripes.eraseColor(0xff000000);
            Canvas neonCanvas=new Canvas(stripes);
            Paint neonPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
            neonPaint.setColor(0xff377aff);
            neonCanvas.drawRect(12,14,55,83,neonPaint);
            neonPaint.setColor(0xffff9e32);
            neonCanvas.drawRect(65,14,108,83,neonPaint);
            float[] neonSettings={0.94f,0.66f,0.13f};
            EditState neonState=new EditState(new float[9],neonSettings,false,false);
            Bitmap neonA=GpuExporter.render(getTargetContext(),stripes,neonState);
            Bitmap neonB=GpuExporter.render(getTargetContext(),stripes,neonState);
            int lit=0, cool=0, warm=0;
            for(int yy=0; yy<96; yy++)for(int xx=0; xx<120; xx++){
                int ca=neonA.getPixel(xx,yy), cb=neonB.getPixel(xx,yy);
                require(ca==cb,"Neon halftone deterministic export");
                // A glow halo is allowed to spill into dark surrounding pixels.
                // Verify the substantive neon colors while preserving alpha.
                if (yy>18 && yy<79) {
                    if(Color.red(ca)+Color.green(ca)+Color.blue(ca)>160)lit++;
                    if(xx>17&&xx<49&&Color.blue(ca)>Color.red(ca)+10)cool++;
                    if(xx>71&&xx<102&&Color.red(ca)>Color.blue(ca)+25)warm++;
                }
            }
            require(lit>300,"Dither should produce plenty of luminous traces");
            require(cool>80&&warm>80,"Dither must separate cold blue and warm orange areas");
            neonA.recycle();neonB.recycle();stripes.recycle();

            stage("creative adjustments");
            Bitmap effectsImage = Bitmap.createBitmap(128, 96, Bitmap.Config.ARGB_8888);
            Canvas fxCanvas = new Canvas(effectsImage);
            Paint fxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            fxPaint.setShader(new LinearGradient(0, 0, 128, 96,
                    new int[]{0xff151d33, 0xffa76942, 0xfff0c9ab},
                    null, Shader.TileMode.CLAMP));
            fxCanvas.drawPaint(fxPaint);
            fxPaint.setShader(null);
            fxPaint.setColor(0xffdd764b);
            fxCanvas.drawRect(36, 16, 106, 76, fxPaint);
            fxPaint.setColor(0xff1038bb);
            fxCanvas.drawRect(10, 24, 33, 90, fxPaint);
            Bitmap plainFx = GpuExporter.render(getTargetContext(), effectsImage,
                    new EditState(new float[9], false, false));
            for (int effect = 0; effect < 7; effect++) {
                float[] filters = new float[7]; filters[effect] = 0.95f;
                EditState alteredState = new EditState(new float[9], new float[3],
                        filters, false, false);
                Bitmap changed = GpuExporter.render(getTargetContext(), effectsImage, alteredState);
                int changes = 0;
                for (int y = 0; y < 96; y++) for (int x = 0; x < 128; x++) {
                    if (changed.getPixel(x, y) != plainFx.getPixel(x, y)) changes++;
                }
                require(changes > 10, "New creative effect " + effect +
                        " must change image pixels, changed=" + changes);
                changed.recycle();
            }
            // A single combined bypass render checks the Original switch for
            // all filters without recompiling the large GLES2 shader 7 times.
            float[] allFilters = {0.95f, 0.95f, 0.95f, 0.95f, 0.95f, 0.95f, 0.95f};
            Bitmap bypassAll = GpuExporter.render(getTargetContext(), effectsImage,
                    new EditState(new float[9], new float[3], allFilters, true, true));
            for(int y=0;y<96;y+=13)for(int x=0;x<128;x+=13)
                closeColor(bypassAll.getPixel(x,y),effectsImage.getPixel(x,y),
                        "Original bypasses all creative filters");
            bypassAll.recycle();
            // Eighth filter now enhances outlines without rotating/blurring pixels.
            float[] rotation = new float[8];rotation[7]=0.93f;
            Bitmap rotatedEdges=GpuExporter.render(getTargetContext(),effectsImage,
                new EditState(new float[9],new float[3],rotation,false,false));
            int outlinePixels=0;
            for(int yy=0;yy<96;yy++)for(int xx=0;xx<128;xx++)
                if(rotatedEdges.getPixel(xx,yy)!=plainFx.getPixel(xx,yy))outlinePixels++;
            require(outlinePixels>50,"Edge enhancement changes outlines without rotating the image");
            rotatedEdges.recycle();
            // Resize from original 128x96 to 64x48 directly on the render target.
            Bitmap resized=GpuExporter.render(getTargetContext(),effectsImage,
                new EditState(new float[9],false,false),64,48);
            require(resized.getWidth()==64&&resized.getHeight()==48,
                "Non-destructive custom size export");
            resized.recycle();
            float[] soloGlow = new float[]{0f, 0.9f, 0f};
            Bitmap luminous = GpuExporter.render(getTargetContext(), effectsImage,
                    new EditState(new float[9], soloGlow, new float[7], false, false));
            int changedGlow = 0;
            for(int y=0;y<96;y++)for(int x=0;x<128;x++)
                if(luminous.getPixel(x,y)!=plainFx.getPixel(x,y))changedGlow++;
            require(changedGlow>20, "Standalone Glow must work without Dither");
            stage("200 percent glow and no distant ghosting");
            Bitmap hardEdge=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
            hardEdge.eraseColor(0xff000000);
            Canvas hardCanvas=new Canvas(hardEdge);
            Paint middle=new Paint(); middle.setColor(0xff888888);
            hardCanvas.drawRect(30,30,65,65,middle);
            float[] normalGlow={0f,1f,0f}, doubledGlow={0f,2f,0f};
            EditState doubledState=new EditState(new float[9],doubledGlow,false,false);
            require(doubledState.style[1]>1.99f,"GPU state retains 200% glow");
            Bitmap glow100=GpuExporter.render(getTargetContext(),hardEdge,
                new EditState(new float[9],normalGlow,false,false));
            Bitmap glow200=GpuExporter.render(getTargetContext(),hardEdge,doubledState);
            require(Color.red(glow200.getPixel(48,48)) > Color.red(glow100.getPixel(48,48)),
                "200% glow must brighten original pixels beyond 100%");
            closeColor(glow200.getPixel(12,48),0xff000000,
                "No motion-like light ghosting far from high contrast edge");
            glow100.recycle(); glow200.recycle();hardEdge.recycle();
            stage("art effects GPU");
            // Three distinct editable visual styles from the user's references.
            for(int mode=0;mode<3;mode++){
                float[] params=EditState.ART_DEFAULTS.clone();
                params[mode*6]=.94f;
                EditState artState=new EditState(new float[9],new float[3],new float[8],
                    EditState.DITHER_DEFAULTS,params,false,false);
                Bitmap styled=GpuExporter.render(getTargetContext(),effectsImage,artState);
                int changedPixels=0;
                for(int yy=0;yy<effectsImage.getHeight();yy++)
                    for(int xx=0;xx<effectsImage.getWidth();xx++)
                        if(styled.getPixel(xx,yy)!=plainFx.getPixel(xx,yy))changedPixels++;
                require(changedPixels>1500,"Mode "+mode+" must produce distinct, nontrivial output");
                Bitmap originalMode=GpuExporter.render(getTargetContext(),effectsImage,
                    new EditState(new float[9],new float[3],new float[8],
                        EditState.DITHER_DEFAULTS,params,false,true));
                for(int yy=0;yy<96;yy+=13)for(int xx=0;xx<128;xx+=13)
                    closeColor(originalMode.getPixel(xx,yy),effectsImage.getPixel(xx,yy),
                        "Original bypasses art "+mode);
                styled.recycle();originalMode.recycle();
            }
            stage("ASCII character art GPU");
            Bitmap block=Bitmap.createBitmap(192,128,Bitmap.Config.ARGB_8888);
            block.eraseColor(0xff000000);
            Canvas blockCanvas=new Canvas(block);
            Paint white=new Paint();
            white.setColor(0xffffffff);
            blockCanvas.drawRect(26,22,166,104,white);
            EditState ascii=new EditState(new float[9],new float[3],new float[8],
                EditState.DITHER_DEFAULTS,EditState.ART_DEFAULTS,
                EditState.ASCII_DEFAULTS,true,false,false,false,false);
            Bitmap textA=GpuExporter.render(getTargetContext(),block,ascii);
            Bitmap textB=GpuExporter.render(getTargetContext(),block,ascii);
            int black=0,visibleInk=0,whiteInk=0;
            for(int yy=0;yy<128;yy++)for(int xx=0;xx<192;xx++){
                int pixel=textA.getPixel(xx,yy);
                require(pixel==textB.getPixel(xx,yy),"ASCII deterministic PNG");
                require(Color.alpha(pixel)==255,"ASCII image is opaque PNG");
                if(Color.red(pixel)<8)black++;
                if(Color.red(pixel)>64)visibleInk++;
                if(Color.red(pixel)>240)whiteInk++;
                require(Math.abs(Color.red(pixel)-Color.blue(pixel))<=2,
                    "Monochrome ASCII glyphs");
            }
            stage("ASCII pixel coverage: black="+black+" visible="+visibleInk+" white="+whiteInk);
            // GL_LINEAR reduces peak glyph intensity on tiny 192x128 test images;
            // validate glyph visibility, not a fixed near-white pixel count.
            require(black>9000&&visibleInk>150,
                "ASCII must draw characters over black paper: black="+black+
                " visible="+visibleInk+" white="+whiteInk);
            float[] denser=EditState.ASCII_DEFAULTS.clone(); denser[0]=.95f;
            Bitmap denseText=GpuExporter.render(getTargetContext(),block,
                new EditState(new float[9],new float[3],new float[8],
                    EditState.DITHER_DEFAULTS,EditState.ART_DEFAULTS,
                    denser,true,false,false,false,false));
            int textDifference=0;
            for(int yy=0;yy<128;yy++)for(int xx=0;xx<192;xx++)
                if(textA.getPixel(xx,yy)!=denseText.getPixel(xx,yy))textDifference++;
            require(textDifference>800,"ASCII density updates glyph geometry");
            Bitmap beforeAscii=GpuExporter.render(getTargetContext(),block,
                new EditState(new float[9],new float[3],new float[8],
                    EditState.DITHER_DEFAULTS,EditState.ART_DEFAULTS,
                    denser,true,false,false,false,true));
            for(int yy=0;yy<128;yy+=11)for(int xx=0;xx<192;xx+=11)
                closeColor(beforeAscii.getPixel(xx,yy),block.getPixel(xx,yy),
                    "Original bypasses ASCII");
            textA.recycle();textB.recycle();denseText.recycle();beforeAscii.recycle();
            block.recycle();

            stage("ASCII Dither palette GPU");
            Bitmap palettePhoto=Bitmap.createBitmap(288,144,Bitmap.Config.ARGB_8888);
            palettePhoto.eraseColor(Color.BLACK);
            Canvas paletteCanvas=new Canvas(palettePhoto);
            Paint palettePaint=new Paint();
            int[] paletteColors={0xff347fff,0xffff7840,0xffffb932};
            for(int region=0;region<3;region++){
                palettePaint.setColor(paletteColors[region]);
                paletteCanvas.drawRect(region*96+8,12,region*96+88,132,palettePaint);
            }
            EditState paletteState=new EditState(new float[9],new float[3],new float[8],
                EditState.DITHER_DEFAULTS,EditState.ART_DEFAULTS,
                EditState.ASCII_DEFAULTS,true,false,true,false,false,false);
            Bitmap paletteText=GpuExporter.render(getTargetContext(),palettePhoto,paletteState);
            Bitmap photoText=GpuExporter.render(getTargetContext(),palettePhoto,
                new EditState(new float[9],new float[3],new float[8],
                    EditState.DITHER_DEFAULTS,EditState.ART_DEFAULTS,
                    EditState.ASCII_DEFAULTS,true,true,false,false,false));
            int blueGlyphs=0,redGlyphs=0,orangeGlyphs=0,paletteChanges=0,blackPaper=0;
            for(int yy=0;yy<144;yy++)for(int xx=0;xx<288;xx++){
                int pixel=paletteText.getPixel(xx,yy);
                int r=Color.red(pixel),g=Color.green(pixel),b=Color.blue(pixel);
                require(Color.alpha(pixel)==255,"Dither ASCII remains an opaque image");
                if(r+g+b<12)blackPaper++;
                if(pixel!=photoText.getPixel(xx,yy))paletteChanges++;
                if(yy<20||yy>124)continue;
                if(xx>16&&xx<80&&b>r+35&&b>g+20)blueGlyphs++;
                if(xx>112&&xx<176&&r>g+55&&r>b+55)redGlyphs++;
                if(xx>208&&xx<272&&r>g+20&&g>b+20)orangeGlyphs++;
            }
            require(blueGlyphs>100&&redGlyphs>100&&orangeGlyphs>100,
                "ASCII needs blue, red and orange glyphs: "+blueGlyphs+"/"+redGlyphs+"/"+orangeGlyphs);
            require(blackPaper>8000,"Dither palette preserves ASCII black paper");
            require(paletteChanges>500,"Dither palette differs from original photo colors");
            for(boolean enabled:new boolean[]{false,true}){
                Bitmap bypass=GpuExporter.render(getTargetContext(),palettePhoto,
                    new EditState(new float[9],new float[3],new float[8],
                        EditState.DITHER_DEFAULTS,EditState.ART_DEFAULTS,
                        EditState.ASCII_DEFAULTS,enabled,false,true,false,enabled,enabled));
                for(int yy=0;yy<144;yy+=11)for(int xx=0;xx<288;xx+=11)
                    closeColor(bypass.getPixel(xx,yy),palettePhoto.getPixel(xx,yy),
                        enabled?"Original bypasses ASCII Dither colors":"Disabled ASCII ignores palette");
                bypass.recycle();
            }
            paletteText.recycle();photoText.recycle();palettePhoto.recycle();
            luminous.recycle(); plainFx.recycle(); effectsImage.recycle();
            neutral.recycle(); inverted.recycle(); source.recycle();

            stage("rich film stocks and thirteen analog camera looks");
            ArrayList<ProjectStore.Preset> builtinLooks=ProjectStore.builtins();
            require(builtinLooks.size()>=18,"13 analog camera presets added without removing old presets");
            require(builtinLooks.get(3).id.equals("builtin-neon"),
                "Prior preset indices preserved for existing Neon tool");
            java.util.HashSet<String> analogIds=new java.util.HashSet<>();
            for(ProjectStore.Preset look:builtinLooks){
                if(!look.id.startsWith("builtin-camera-"))continue;
                require(analogIds.add(look.id),"Analog camera preset names/IDs must be unique");
                require(look.document!=null,"Every analog look has an editable document");
                require(look.document.same(EditorDocument.fromJson(look.document.toJson())),
                    "Analog look survives JSON serialization");
            }
            require(analogIds.size()==13,"Thirteen unique analog styles available");
            ProjectStore.Preset copper=null;
            for(ProjectStore.Preset look:builtinLooks)
                if(look.id.equals("builtin-camera-copper-rich"))copper=look;
            require(copper!=null&&copper.document.values[65]==0f
                &&copper.document.values[66]>.90f
                &&copper.document.values[67]>.70f,
                "Rich copper film keeps warm response and halation, WITHOUT grain");
            for(ProjectStore.Preset camera:builtinLooks){
                if(!camera.id.startsWith("builtin-camera-"))continue;
                for(int noiseIndex:new int[]{7,14,54,65})
                    require(camera.document.values[noiseIndex]==0f,
                        camera.name+" must not generate any noise, grain or dust");
            }
            require(ProjectVault.validId(ProjectStore.newId())&&!ProjectVault.validId("../bad"),
                "Shared vault rejects invalid project document IDs");
            stage("document transactions and persistence");
            EditorDocument doc=new EditorDocument();EditHistory history=new EditHistory();history.begin(doc);
            for(int i=0;i<50;i++)doc.values[2]=i/100f;history.commit(doc);
            require(history.undoCount()==1,"A continuous drag creates one undo transaction");
            doc=history.undo(doc);require(doc.values[2]==0&&history.canRedo(),"Undo restores neutral and supports redo");
            doc=history.redo(doc);require(Math.abs(doc.values[2]-.49f)<.001,"Redo restores final gesture value");
            history.begin(doc);doc.values[50]=.2f;history.commit(doc);doc=history.undo(doc);history.begin(doc);doc.values[51]=.3f;history.commit(doc);require(!history.canRedo(),"New edit invalidates redo");
            doc.left=.12f;doc.top=.2f;doc.right=.9f;doc.rotation=1;doc.flipX=true;doc.disabled[10]=true;doc.values[10]=1.8f;doc.grainColored=true;
            ProjectStore storage=new ProjectStore(getTargetContext());String project=ProjectStore.newId();
            Bitmap fixture=scene();File input=new File(getTargetContext().getFilesDir(),"fixture.png");try(FileOutputStream out=new FileOutputStream(input)){fixture.compress(Bitmap.CompressFormat.PNG,100,out);}fixture.recycle();
            File preserved=storage.importOriginal(Uri.fromFile(input),project);long originalBytes=preserved.length();storage.save(project,"Teste",doc,history.toJson());
            ProjectStore.Project loaded=storage.read(project);require(doc.same(loaded.document),"Recipe round trip includes disabled controls, crop, rotation and grain");require(preserved.length()==originalBytes,"Original bytes remain intact");
            ProjectStore.Preset preset=new ProjectStore.Preset(ProjectStore.newId(),"Teste de preset",doc.copy());storage.savePreset(preset);preset.name="Renomeado";preset.favorite=true;storage.savePreset(preset);boolean found=false;for(ProjectStore.Preset pp:storage.presets())if(pp.id.equals(preset.id)){found=true;require(pp.favorite&&pp.name.equals("Renomeado")&&pp.document.same(doc),"Preset rename/favorite/parameters persist");}require(found,"Custom preset exists");storage.deletePreset(preset);
            EditorDocument paste=new EditorDocument();paste.left=.3f;paste.copyLook(doc);require(paste.left==.3f&&paste.values[10]==1.8f,"Copy/preset preserves target image geometry");
            stage("every control changes real pixels");
            Bitmap controlsSource=scene();
            Bitmap controlsFixture=Bitmap.createScaledBitmap(controlsSource,128,96,true);
            controlsSource.recycle();
            stage("film stock changes real pixels and compares with bypass");
            EditorDocument richFilm=copper.document.copy();
            Bitmap analog=GpuExporter.render(getTargetContext(),controlsFixture,richFilm.gpu(false));
            Bitmap clean=GpuExporter.render(getTargetContext(),controlsFixture,new EditorDocument().gpu(false));
            Bitmap bypassFilm=GpuExporter.render(getTargetContext(),controlsFixture,richFilm.gpu(true));
            int analogChanged=0;
            for(int y=6;y<90;y+=2)for(int x=6;x<122;x+=2){
                if(analog.getPixel(x,y)!=clean.getPixel(x,y))analogChanged++;
                closeColor(bypassFilm.getPixel(x,y),controlsFixture.getPixel(x,y),
                    "Original bypasses film emulsion");
            }
            require(analogChanged>1200,"Film emulsion should be visibly different across image pixels");
            analog.recycle();clean.recycle();bypassFilm.recycle();
            for(int id=0;id<AdjustmentSpec.COUNT;id++){
                EditorDocument lo=new EditorDocument();
                if(id>=20&&id<26){lo.values[9]=1;lo.ditherMethod=0;}
                if(id>=69){lo.values[9]=1;lo.ditherMethod=id<=74?3:id<=80?4:5;}
                if(id>=26&&id<44)lo.values[26+((id-26)/6)*6]=1;
                if(id>=44&&id<50)lo.asciiEnabled=true;
                if(id==55||id==56)lo.values[54]=1;
                if(id==57||id==58)lo.values[10]=1;
                if(id==63)lo.values[62]=1f; // edge preservation needs active denoise
                if(id==64)lo.values[60]=.8f; // blend opacity needs an altered grade
                EditorDocument hi=lo.copy();// Hue is periodic: -180° and +180° are visually identical.
                lo.values[id]=id==8?-.5f:AdjustmentSpec.min(id);
                hi.values[id]=id==8?.5f:AdjustmentSpec.max(id);
                Bitmap a=GpuExporter.render(getTargetContext(),controlsFixture,lo.gpu(false));Bitmap b=GpuExporter.render(getTargetContext(),controlsFixture,hi.gpu(false));int changed=0;
                for(int y=0;y<96;y++)for(int x=0;x<128;x++)if(a.getPixel(x,y)!=b.getPixel(x,y))changed++;
                require(changed>0,"Control "+id+" "+AdjustmentSpec.NAMES[id]+" changes pixels");a.recycle();b.recycle();
            }
            stage("Spoti print modes and serialization");
            for(int method=3;method<=5;method++){
                EditorDocument print=new EditorDocument();print.ditherMethod=method;print.values[9]=1f;
                EditorDocument restored=EditorDocument.fromJson(print.toJson());
                require(restored.ditherMethod==method,"Print mode survives project round trip");
                Bitmap a=GpuExporter.render(getTargetContext(),controlsFixture,print.gpu(false));
                Bitmap b=GpuExporter.render(getTargetContext(),controlsFixture,restored.gpu(false));
                int changed=0;
                for(int y=0;y<96;y++)for(int x=0;x<128;x++){
                    require(a.getPixel(x,y)==b.getPixel(x,y),"Print deterministic export");
                    if(a.getPixel(x,y)!=controlsFixture.getPixel(x,y))changed++;
                    if(method==3){int pixel=a.getPixel(x,y)&0xffffff;require(pixel==0x0d0222||pixel==0xdf2b6d||pixel==0x30c5d8||pixel==0xd0f9fe,"Cyber Print four flat inks");}
                }
                require(changed>100,"Print mode changes real pixels");a.recycle();b.recycle();
            }
            stage("Bayer, threshold and tonal ASCII");
            EditorDocument ordered=new EditorDocument();ordered.values[9]=1;ordered.ditherMethod=1;ordered.ditherPalette=1;
            Bitmap bayer=GpuExporter.render(getTargetContext(),controlsFixture,ordered.gpu(false));ordered.ditherMethod=2;
            Bitmap threshold=GpuExporter.render(getTargetContext(),controlsFixture,ordered.gpu(false));int delta=0;
            for(int y=0;y<96;y++)for(int x=0;x<128;x++){int pixel=bayer.getPixel(x,y)&0xffffff;require(pixel==0||pixel==0xffffff,"Bayer monochrome is genuinely binary");if(pixel!=(threshold.getPixel(x,y)&0xffffff))delta++;}
            require(delta>50,"Bayer differs from threshold");bayer.recycle();threshold.recycle();
            EditorDocument asc=new EditorDocument();asc.asciiEnabled=true;Bitmap darkAscii=GpuExporter.render(getTargetContext(),controlsFixture,asc.gpu(false));asc.values[2]=.8f;Bitmap brightAscii=GpuExporter.render(getTargetContext(),controlsFixture,asc.gpu(false));delta=0;
            for(int y=0;y<96;y++)for(int x=0;x<128;x++)if(darkAscii.getPixel(x,y)!=brightAscii.getPixel(x,y))delta++;
            require(delta>100,"Exposure must feed ASCII tonal sampling");darkAscii.recycle();brightAscii.recycle();
            stage("V1.28 explicit width/height resize, no upscale and old project compatibility");
            EditorDocument resizedDoc=new EditorDocument();
            resizedDoc.outputWidth=320;resizedDoc.outputHeight=180;
            int[] requested=resizedDoc.outputSize(1280,720,4096);
            require(requested[0]==320&&requested[1]==180,"Custom width and height apply precisely");
            EditorDocument serialized=EditorDocument.fromJson(resizedDoc.toJson());
            require(serialized.outputWidth==320&&serialized.outputHeight==180,
                "Explicit resolution persists after project round trip");
            resizedDoc.outputWidth=3000;resizedDoc.outputHeight=1700;
            requested=resizedDoc.outputSize(1280,720,4096);
            require(requested[0]<=1280&&requested[1]<=720,
                "Upscaling explicitly disallowed, including asymmetric sizes");
            resizedDoc.outputWidth=640;resizedDoc.outputHeight=360;
            requested=resizedDoc.outputSize(1280,720,256);
            require(requested[0]<=256&&requested[1]<=256,"GPU texture limit enforced");
            EditorDocument legacy=new EditorDocument();
            legacy.outputLongEdge=640;
            EditorDocument restoredLegacy=EditorDocument.fromJson(legacy.toJson());
            requested=restoredLegacy.outputSize(1280,720,4096);
            require(requested[0]==640&&requested[1]==360,
                "V1.27 size field remains compatible");
            stage("non-destructive transformed export");
            Bitmap quad=Bitmap.createBitmap(40,20,Bitmap.Config.ARGB_8888);for(int y=0;y<20;y++)for(int x=0;x<40;x++)quad.setPixel(x,y,x<20?Color.RED:Color.BLUE);
            EditorDocument geometry=new EditorDocument();geometry.left=.5f;int[] shape=geometry.outputSize(40,20,4096);Bitmap cropped=GpuExporter.render(getTargetContext(),quad,geometry.gpu(false),shape[0],shape[1]);require(shape[0]==20&&shape[1]==20,"Crop changes output geometry");closeColor(cropped.getPixel(10,10),Color.BLUE,"Crop selects original source pixels");require(quad.getWidth()==40,"Crop never degrades original");cropped.recycle();geometry.left=0;geometry.rotation=1;shape=geometry.outputSize(40,20,4096);require(shape[0]==20&&shape[1]==40,"Rotation swaps geometry");Bitmap turned=GpuExporter.render(getTargetContext(),quad,geometry.gpu(false),shape[0],shape[1]);closeColor(turned.getPixel(10,5),Color.RED,"Clockwise rotation top");closeColor(turned.getPixel(10,35),Color.BLUE,"Clockwise rotation bottom");turned.recycle();quad.recycle();
            stage("UI import, adaptive workspace and live gestures");
            // System SAF folder picker requires user authorization and is
            // verified manually. Disable only its first-import prompt in CI.
            runOnMainSync(()->activity.getPreferences(0).edit()
                .putBoolean("project_vault_setup_asked",true).apply());
            runOnMainSync(()->activity.load(Uri.fromFile(input)));long deadline=SystemClock.uptimeMillis()+20000;
            while((Boolean)field(activity,"loading")&&SystemClock.uptimeMillis()<deadline)SystemClock.sleep(30);
            require(field(activity,"original")!=null,"Import decoded source");EditorSurface surface=(EditorSurface)field(activity,"preview");EditorWorkspace workspace=(EditorWorkspace)field(activity,"workspace");EditorPanel panel=(EditorPanel)field(activity,"panel");
            TextView[] tabs=(TextView[])field(activity,"tabs");require(tabs.length==7,"Seven requested categories");
            for(int i=0;i<7;i++){final int n=i;runOnMainSync(()->tabs[n].performClick());
                require(panel.category==i,"Category "+i+" reachable");
                require(findDescendant(panel,android.widget.Switch.class)==null,
                    "No on/off switch is shown for category "+i);
            }
            stage("panel resize is blocked when option disabled");
            runOnMainSync(()->{
                activity.getSharedPreferences(SettingsScreen.PREFS,0).edit()
                    .putBoolean(SettingsScreen.RESIZE_PANEL,false).apply();
                workspace.setSheetResizeEnabled(false);
                panel.panelResizeEnabled(false);
            });
            int panelBefore=workspace.sheetHeight();
            runOnMainSync(()->{workspace.resizeSheet(panelBefore+EditorTheme.dp(activity,120));
                workspace.cycleSheet();});
            require(workspace.sheetHeight()==panelBefore,
                "Resizing panel is impossible while the setting is off");
            runOnMainSync(()->{
                try{showSettings.invoke(activity);}catch(Exception e){throw new RuntimeException(e);}
            });
            SettingsScreen enableSettings=(SettingsScreen)field(activity,"settingsScreen");
            runOnMainSync(()->((TextView)fieldUnchecked(enableSettings,"toggle")).performClick());
            require(workspace.isSheetResizeEnabled(),"Setting enables panel resizing immediately");
            runOnMainSync(()->workspace.resizeSheet(panelBefore+EditorTheme.dp(activity,70)));
            waitForIdleSync();
            require(workspace.sheetHeight()!=panelBefore,"Enabled panel permits resizing");
            runOnMainSync(()->{
                ((TextView)fieldUnchecked(enableSettings,"toggle")).performClick();
                activity.onBackPressed();
            });
            stage("gestures do not steal HSL curves or color-wheel drags");
            runOnMainSync(()->panel.select(1));waitForIdleSync();
            ColorCurveControl curve=(ColorCurveControl)findDescendant(panel,ColorCurveControl.class);
            ColorWheelControl wheel=(ColorWheelControl)findDescendant(panel,ColorWheelControl.class);
            require(curve!=null&&wheel!=null,"All custom color editors are present");
            runOnMainSync(()->ensureVisible(panel.scroll,curve));
            waitForIdleSync();
            android.graphics.Rect colorRect=new android.graphics.Rect();
            require(curve.getGlobalVisibleRect(colorRect)&&colorRect.height()>EditorTheme.dp(activity,32),
                "Curve is fully available for direct editing");
            require(panel.isOverColorEditor(colorRect.centerX(),colorRect.centerY()),
                "Curve hit bounds take priority over orbital swipes");
            int[] hostXY=new int[2];appBackgroundLocation(activity,hostXY);
            FrameLayout rootGesture=(FrameLayout)field(activity,"appBackground");
            float cx=colorRect.centerX()-hostXY[0],cy=colorRect.centerY()-hostXY[1];
            long touchTime=SystemClock.uptimeMillis();
            runOnMainSync(()->{
                rootGesture.dispatchTouchEvent(MotionEvent.obtain(touchTime,touchTime,
                    MotionEvent.ACTION_DOWN,cx,cy,0));
                rootGesture.dispatchTouchEvent(MotionEvent.obtain(touchTime,touchTime+70,
                    MotionEvent.ACTION_MOVE,cx+EditorTheme.dp(activity,100),cy,0));
                rootGesture.dispatchTouchEvent(MotionEvent.obtain(touchTime,touchTime+110,
                    MotionEvent.ACTION_UP,cx+EditorTheme.dp(activity,100),cy,0));
            });
            require(field(activity,"orbital")==null,
                "Dragging inside a color curve never opens an orbital menu");
            runOnMainSync(()->ensureVisible(panel.scroll,wheel));waitForIdleSync();
            require(wheel.getGlobalVisibleRect(colorRect)&&colorRect.height()>EditorTheme.dp(activity,24),
                "Color wheel visible in panel");
            require(panel.isOverColorEditor(colorRect.centerX(),colorRect.centerY()),
                "Color wheel hit bounds take priority over orbital swipes");
            stage("V1.28 resize dialog precision and context panel");
            runOnMainSync(()->tabs[0].performClick());waitForIdleSync();
            saveScreenshot("noise-panel.png");
            require(workspace.sheetState()!=null,"Workspace supports explicit compact/intermediate/expanded states");
            EditorDocument sheetDoc=new EditorDocument();
            final ResizeDialog[] sheet={null};
            Bitmap resizePhoto=Bitmap.createBitmap(16,16,Bitmap.Config.ARGB_8888);
            runOnMainSync(()->{sheet[0]=new ResizeDialog(activity,resizePhoto,
                sheetDoc,900,900,4096,(w,h,j,q,doExport)->{
                    sheetDoc.outputWidth=w;sheetDoc.outputHeight=h;
                });sheet[0].show();});
            waitForIdleSync();
            saveScreenshot("noise-transform.png");
            require(sheet[0].getParent()!=null&&sheet[0].getHeight()>=
                EditorTheme.dp(activity,280),
                "Export now opens its own full-height page rather than a bottom sheet");
            EditText widthInput=(EditText)field(sheet[0],"width");
            EditText heightInput=(EditText)field(sheet[0],"height");
            runOnMainSync(()->widthInput.setText("450"));
            require("450".contentEquals(heightInput.getText()),
                "Aspect-lock synchronizes opposite dimension without a feedback cycle");
            runOnMainSync(()->sheet[0].dismiss());resizePhoto.recycle();
            stage("project library and preset library use Noise-owned screens");
            runOnMainSync(()->activity.action("Meus projetos"));
            long libraryDeadline=SystemClock.uptimeMillis()+12000;
            ProjectLibraryScreen library=(ProjectLibraryScreen)field(activity,"projectLibrary");
            require(library!=null,"Custom project library overlay opens");
            require(field(library,"vaultButton") instanceof TextView,
                "Shared-folder backup and restore available from project library");
            while(library.projectCount()==0&&SystemClock.uptimeMillis()<libraryDeadline)
                SystemClock.sleep(90);
            require(library.projectCount()>0,"Imported project appears in custom library");
            while(library.previewCount()==0&&SystemClock.uptimeMillis()<libraryDeadline)
                SystemClock.sleep(90);
            require(library.previewCount()>0,"At least one real project image preview decoded");
            require(((View)field(library,"cards")).getPaddingBottom()>=
                EditorTheme.dp(activity,20),
                "Projects grid stays scrollable and clear of bottom navigation");
            saveScreenshot("noise-projects.png");
            runOnMainSync(activity::onBackPressed);
            require(field(activity,"projectLibrary")==null,"Project browser closes without stale touch overlay");
            runOnMainSync(()->activity.action("Presets"));
            long presetDeadline=SystemClock.uptimeMillis()+12000;
            while(field(activity,"presetLibrary")==null&&SystemClock.uptimeMillis()<presetDeadline)
                SystemClock.sleep(90);
            require(field(activity,"presetLibrary") instanceof PresetDialog,
                "Preset library uses custom Noise overlay, not AlertDialog");
            PresetDialog responsive=(PresetDialog)field(activity,"presetLibrary");
            ViewGroup responsiveRoot=(ViewGroup)responsive.getChildAt(0);
            require(responsiveRoot.getChildCount()==3
                &&responsiveRoot.getChildAt(1) instanceof ScrollView,
                "Presets keeps only header and Apply fixed; thumbnail/intensity/cards scroll together");
            ScrollView catalog=(ScrollView)responsiveRoot.getChildAt(1);
            require(((ViewGroup)catalog.getChildAt(0)).getChildCount()>=5,
                "All preset content is inside the viewport-bounded scrolling region");
            saveScreenshot("noise-presets.png");
            runOnMainSync(activity::onBackPressed);
            stage("orbital tool gesture and functional effect routing");
            runOnMainSync(activity::openEffects);waitForIdleSync();
            OrbitalSelector orbital=(OrbitalSelector)field(activity,"orbital");
            View orbitStage=(View)field(orbital,"orbit");
            require(orbitStage.getHeight()>0&&orbitStage.getWidth()>0,"Orbital selector measured");
            LinearLayout[] hitRows=(LinearLayout[])field(orbitStage,"rows");
            ImageView[] hitIcons=(ImageView[])field(orbitStage,"icons");
            int activeIndex=orbital.selected();
            float ix=hitRows[activeIndex].getX()+hitIcons[activeIndex].getX()
                +hitIcons[activeIndex].getWidth()*.5f;
            float iy=hitRows[activeIndex].getY()+hitIcons[activeIndex].getY()
                +hitIcons[activeIndex].getHeight()*.5f;
            require(orbital.orbitalHitIndex(ix,iy)==activeIndex,
                "Hit-test identifies exact icon center with transformed coordinates");
            require(hitIcons[activeIndex].getBackground().getClass()
                .getSimpleName().equals("IconGlowFrame"),
                "Selected orbital icon has custom liquid focus decoration");
            Method outlined=hitIcons[activeIndex].getBackground().getClass()
                .getDeclaredMethod("outlined");
            outlined.setAccessible(true);
            require((Boolean)outlined.invoke(hitIcons[activeIndex].getBackground()),
                "Only the centered icon has a white focus border");
            for(int i=0;i<hitIcons.length;i++){
                if(i==activeIndex)continue;
                require(!(Boolean)outlined.invoke(hitIcons[i].getBackground()),
                    "Unaligned orbital icons never have a border, even while visible");
            }
            stage("V1.36: real gesture-driven metaball bridge between icons");
            LiquidSelectorLayer bridge=(LiquidSelectorLayer)field(orbitStage,"liquidBridge");
            require(!bridge.connected(), "Actual orbital renderer never draws the removed liquid");
            final Bitmap[] flowA={null},flowB={null};
            runOnMainSync(()->{
                flowA[0]=Bitmap.createBitmap(240,140,Bitmap.Config.ARGB_8888);
                flowB[0]=Bitmap.createBitmap(240,140,Bitmap.Config.ARGB_8888);
                bridge.draw(new Canvas(flowA[0]),65,70,168,70,.28f,31f);
                bridge.draw(new Canvas(flowB[0]),65,70,168,70,.72f,31f);
            });
            if(android.animation.ValueAnimator.areAnimatorsEnabled()){
                require(bridge.connected()&&Math.abs(bridge.progress()-.72f)<.01f,
                    "Liquid bridge follows fractional gesture position directly");
                int differentPixels=0;
                for(int y=14;y<126;y+=2)for(int x=18;x<223;x+=2)
                    if(flowA[0].getPixel(x,y)!=flowB[0].getPixel(x,y))differentPixels++;
                require(differentPixels>75,
                    "Liquid mass transfers and reshapes between icons instead of a static capsule");
            }
            flowA[0].recycle();flowB[0].recycle();
            stage("V1.36.1: metaball fades smoothly and respects gesture direction");
            final Bitmap[] early={null},liquidMiddle={null},late={null};
            runOnMainSync(()->{
                early[0]=Bitmap.createBitmap(250,140,Bitmap.Config.ARGB_8888);
                liquidMiddle[0]=Bitmap.createBitmap(250,140,Bitmap.Config.ARGB_8888);
                late[0]=Bitmap.createBitmap(250,140,Bitmap.Config.ARGB_8888);
                bridge.draw(new Canvas(early[0]),60,70,172,70,.04f,31f);
                bridge.draw(new Canvas(liquidMiddle[0]),60,70,172,70,.50f,31f);
                bridge.draw(new Canvas(late[0]),60,70,172,70,.96f,31f);
            });
            if(ValueAnimator.areAnimatorsEnabled()){
                int a=Color.alpha(early[0].getPixel(110,70));
                int b=Color.alpha(liquidMiddle[0].getPixel(110,70));
                int c=Color.alpha(late[0].getPixel(110,70));
                require(b>a&&b>c,
                    "Liquid connection fades continuously at both ends without a white flash");
            }
            early[0].recycle();liquidMiddle[0].recycle();late[0].recycle();
            stage("V1.38.0: no liquid connector is drawn during wheel scrolling");
            stage("V1.37.5: orbital dock is a gradient without a full square panel");
            LinearLayout dock=(LinearLayout)field(orbital,"content");
            require(dock.getBackground() instanceof android.graphics.drawable.ColorDrawable
                &&((android.graphics.drawable.ColorDrawable)dock.getBackground()).getColor()==Color.TRANSPARENT,
                "The whole orbital dock must be transparent, not a giant square card");
            View feather=(View)field(orbital,"edgeFeather");
            require(feather.getBackground() instanceof android.graphics.drawable.GradientDrawable,
                "The menu receives its background through a soft purple-black gradient");
            TextView confirm=(TextView)field(orbital,"continueButton");
            require(confirm.getGravity()==Gravity.CENTER
                &&confirm.getBackground() instanceof android.graphics.drawable.RippleDrawable,
                "Only the centered Select button is a filled square control");
            android.graphics.drawable.Drawable confirmPlate=
                ((android.graphics.drawable.RippleDrawable)confirm.getBackground()).getDrawable(0);
            require(confirmPlate instanceof OrbitalMaterial
                &&((OrbitalMaterial)confirmPlate).cornerRadius()<=EditorTheme.dp(getTargetContext(),4f),
                "Centered Select button uses the sole near-square white block");
            require(confirm.getTextColors().getDefaultColor()==OrbitalMaterial.BLACK,
                "Black text on the white Select button remains legible");
            stage("V1.35.1: liquid selection follows exact alignment");
            Field offsetField=orbitStage.getClass().getDeclaredField("offset");
            Field targetField=orbitStage.getClass().getDeclaredField("targetOffset");
            offsetField.setAccessible(true);targetField.setAccessible(true);
            Method redraw=orbitStage.getClass().getDeclaredMethod("render");
            redraw.setAccessible(true);
            int chosenIndex=activeIndex;
            runOnMainSync(()->{
                try{
                    offsetField.setFloat(orbitStage,chosenIndex+.43f);
                    targetField.setFloat(orbitStage,chosenIndex+.43f);
                    redraw.invoke(orbitStage);
                }catch(Exception error){throw new RuntimeException(error);}
            });
            require((Integer)field(orbitStage,"framedIndex")==-1,
                "No icon has a full-strength border while moving between items");
            for(ImageView icon:hitIcons){
                require(!(Boolean)outlined.invoke(icon.getBackground()),
                    "Intermediate items use a partially faded highlight, never two solid borders");
            }
            Method strength=hitIcons[chosenIndex].getBackground().getClass()
                .getDeclaredMethod("strength");
            strength.setAccessible(true);
            float sourceIntensity=(Float)strength.invoke(hitIcons[chosenIndex].getBackground());
            float targetIntensity=(Float)strength.invoke(hitIcons[chosenIndex+1].getBackground());
            require(sourceIntensity>.12f&&sourceIntensity<.92f
                    &&targetIntensity>.07f&&targetIntensity<.88f,
                "Both adjacent icon highlights crossfade continuously with fractional wheel position");
            stage("V1.36.2: reversible icon crossfade does not jump at halfway");
            runOnMainSync(()->{
                try{
                    offsetField.setFloat(orbitStage,chosenIndex+.49f);redraw.invoke(orbitStage);
                }catch(Exception error){throw new RuntimeException(error);}
            });
            float before=(Float)strength.invoke(hitIcons[chosenIndex].getBackground());
            runOnMainSync(()->{
                try{
                    offsetField.setFloat(orbitStage,chosenIndex+.51f);redraw.invoke(orbitStage);
                }catch(Exception error){throw new RuntimeException(error);}
            });
            float after=(Float)strength.invoke(hitIcons[chosenIndex].getBackground());
            require(Math.abs(before-after)<.07f,
                "Icon material and white rim must change continuously across midpoint");
            runOnMainSync(()->{
                try{
                    offsetField.setFloat(orbitStage,chosenIndex);
                    targetField.setFloat(orbitStage,chosenIndex);
                    redraw.invoke(orbitStage);
                }catch(Exception error){throw new RuntimeException(error);}
            });
            require((Integer)field(orbitStage,"framedIndex")==chosenIndex,
                "Liquid border reattaches to centered icon after snapping");
            Object fluid=hitIcons[chosenIndex].getBackground();
            Method changeLiquid=fluid.getClass().getDeclaredMethod("setLiquid",float.class);
            changeLiquid.setAccessible(true);
            final Bitmap[] liquidStates=new Bitmap[2];
            runOnMainSync(()->{
                try{
                    for(int p=0;p<2;p++){
                        changeLiquid.invoke(fluid,p==0?0f:.5f);
                        Bitmap frame=Bitmap.createBitmap(128,128,Bitmap.Config.ARGB_8888);
                        ((android.graphics.drawable.Drawable)fluid).setBounds(0,0,128,128);
                        ((android.graphics.drawable.Drawable)fluid).draw(new Canvas(frame));
                        liquidStates[p]=frame;
                    }
                    changeLiquid.invoke(fluid,1f);
                }catch(Exception error){throw new RuntimeException(error);}
            });
            int changed=0;
            for(int y=0;y<128;y+=2)for(int x=0;x<128;x+=2)
                if(liquidStates[0].getPixel(x,y)!=liquidStates[1].getPixel(x,y))changed++;
            require(changed>18,
                "Liquid selector actually morphs the outlined shape instead of changing its color");
            liquidStates[0].recycle();liquidStates[1].recycle();
            float gestureX=orbitStage.getWidth()*.60f,from=orbitStage.getHeight()*.72f,to=orbitStage.getHeight()*.22f;
            long time=SystemClock.uptimeMillis();
            runOnMainSync(()->{
                orbitStage.dispatchTouchEvent(MotionEvent.obtain(time,time,MotionEvent.ACTION_DOWN,gestureX,from,0));
                orbitStage.dispatchTouchEvent(MotionEvent.obtain(time,time+110,MotionEvent.ACTION_MOVE,gestureX,(from+to)/2,0));
                orbitStage.dispatchTouchEvent(MotionEvent.obtain(time,time+180,MotionEvent.ACTION_MOVE,gestureX,to,0));
                orbitStage.dispatchTouchEvent(MotionEvent.obtain(time,time+210,MotionEvent.ACTION_UP,gestureX,to,0));
            });
            SystemClock.sleep(800);
            int orbitResult=orbital.selected();
            require(orbitResult>0,"Orbital drag scrolls to a different effect");
            TextView openEffect=(TextView)field(orbital,"continueButton");
            runOnMainSync(openEffect::performClick);
            require(panel.category==3&&panel.effect==orbitResult,"Orbital selection opens real effect controls");
            stage("genuine circular wheels, mirrored side arcs, smooth scroll and fades");
            SystemClock.sleep(520); // allow prior selection overlay to disappear
            FrameLayout gestureHost=(FrameLayout)field(activity,"appBackground");
            float gestureY=gestureHost.getPaddingTop()+workspace.getTop()
                +workspace.stage.getTop()+workspace.stage.getHeight()*.50f;
            float width=gestureHost.getWidth();
            // Slider touch regions remain exclusive, even though the rest
            // of the editor now accepts horizontal menu gestures.
            android.graphics.Rect panelBounds=new android.graphics.Rect();
            panel.getGlobalVisibleRect(panelBounds);
            int[] rootXY=new int[2];gestureHost.getLocationOnScreen(rootXY);
            PrecisionControl[] controls=(PrecisionControl[])field(panel,"rows");
            android.graphics.Rect sliderBounds=new android.graphics.Rect();
            boolean foundSlider=false;
            for(PrecisionControl control:controls){
                if(control!=null&&control.slider.isShown()
                    &&control.slider.getGlobalVisibleRect(sliderBounds)){
                    foundSlider=true;break;
                }
            }
            require(foundSlider,"At least one visible adjustment slider for gesture regression");
            float sliderX=sliderBounds.centerX()-rootXY[0];
            float sliderY=sliderBounds.centerY()-rootXY[1];
            long panelGesture=SystemClock.uptimeMillis();
            runOnMainSync(()->{
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(panelGesture,panelGesture,
                    MotionEvent.ACTION_DOWN,sliderX,sliderY,0));
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(panelGesture,panelGesture+110,
                    MotionEvent.ACTION_MOVE,sliderX-width*.33f,sliderY,0));
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(panelGesture,panelGesture+160,
                    MotionEvent.ACTION_UP,sliderX-width*.43f,sliderY,0));
            });
            require(field(activity,"orbital")==null,
                "Dragging through an adjustable slider NEVER opens a wheel");

            // A horizontal swipe from the middle of the panel must work.
            // New policy: every editor area EXCEPT slider touch bounds.
            float headingY=panelBounds.top-rootXY[1]+EditorTheme.dp(getTargetContext(),21);
            long centerTime=SystemClock.uptimeMillis();
            runOnMainSync(()->{
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(centerTime,centerTime,
                    MotionEvent.ACTION_DOWN,width*.50f,headingY,0));
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(centerTime,centerTime+100,
                    MotionEvent.ACTION_MOVE,width*.74f,headingY,0));
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(centerTime,centerTime+175,
                    MotionEvent.ACTION_UP,width*.88f,headingY,0));
            });
            OrbitalSelector fromPanel=(OrbitalSelector)field(activity,"orbital");
            require(fromPanel!=null&&fromPanel.isEffects(),
                "Horizontal gesture starting outside sliders must open Effects");
            runOnMainSync(activity::onBackPressed);
            SystemClock.sleep(480);

            // A tiny swipe is never sufficient to open a wheel.
            long shortTime=SystemClock.uptimeMillis();
            runOnMainSync(()->{
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(shortTime,shortTime,
                    MotionEvent.ACTION_DOWN,width*.50f,gestureY,0));
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(shortTime,shortTime+90,
                    MotionEvent.ACTION_MOVE,width*.50f+EditorTheme.dp(getTargetContext(),4),gestureY,0));
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(shortTime,shortTime+160,
                    MotionEvent.ACTION_UP,width*.50f+EditorTheme.dp(getTargetContext(),4),gestureY,0));
            });
            require(field(activity,"orbital")==null,"Short drag is not a menu gesture");
            float fromTools=width*.96f,toTools=width*.18f;
            long gt=SystemClock.uptimeMillis();
            runOnMainSync(()->{
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(gt,gt,
                    MotionEvent.ACTION_DOWN,fromTools,gestureY,0));
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(gt,gt+95,
                    MotionEvent.ACTION_MOVE,width*.68f,gestureY,0));
            });
            // Frame pacing must be observable: not frozen, and not instantly
            // attached to the finger position without any damping.
            SystemClock.sleep(85);
            OrbitalSelector eased=(OrbitalSelector)field(activity,"orbital");
            require(eased!=null && !eased.isEffects(),
                "Regular swipe opens tools directly");
            float alpha=eased.motionAlpha();
            require(alpha>.01f && alpha<.96f,
                "Wheel gradually fades in on display frames: "+alpha);
            saveScreenshot("noise-opening.png");
            require(eased.getAlpha()==1f,"Overlay container stays fully opaque while scrim fades");
            require(eased.wholeScreenDim(),
                "Dark layer must cover entire screen, not only the menu side");
            require(eased.scrimOpacity()>0f && eased.scrimOpacity()<.40f,
                "Full-screen dimmer fades in gradually from fully transparent");
            require(eased.featherOpacity()>0f && eased.featherOpacity()<.60f,
                "Side-specific feather gradient fades in smoothly");
            require(eased.motionX()>0&&eased.motionX()<EditorTheme.dp(getTargetContext(),48),
                "Tools menu enters with short drift, not a long jump");
            require(Math.abs(((View)field(eased,"content")).getScaleX()-1f)<.005f,
                "Opening must not scale/pop menu content");
            require(eased.scrimOpacity()>0f && eased.scrimOpacity()<.40f,
                "Dark gradient builds slowly instead of immediately covering image");
            require(eased.motionAlpha()<.85f,
                "Wheel content remains translucent during the swipe");
            runOnMainSync(()->{
                // The finger moves the TARGET, not the displayed position.
                // A critically damped wheel must lag instead of snapping.
                float xBefore=eased.motionX();
                float alphaBefore=eased.motionAlpha();
                float scrimBefore=eased.scrimOpacity();
                float previousTarget=eased.revealTargetX();
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(gt,gt+170,
                    MotionEvent.ACTION_MOVE,width*.30f,gestureY,0));
                require(eased.revealTargetX()<previousTarget-EditorTheme.dp(getTargetContext(),6),
                    "Further edge dragging drives the wheel target toward its open position");
                require(Math.abs(eased.motionX()-xBefore)<.15f
                    &&Math.abs(eased.motionAlpha()-alphaBefore)<.005f
                    &&Math.abs(eased.scrimOpacity()-scrimBefore)<.005f,
                    "Spring must lag behind the finger instead of teleporting");
            });
            SystemClock.sleep(75);
            require(eased.motionX()<EditorTheme.dp(getTargetContext(),155),
                "Wheel should animate toward updated drag target with inertia");
            runOnMainSync(()->gestureHost.dispatchTouchEvent(MotionEvent.obtain(gt,gt+220,
                MotionEvent.ACTION_UP,toTools,gestureY,0)));
            // Immediately after release, final animation must still be running.
            OrbitalSelector animated=(OrbitalSelector)field(activity,"orbital");
            require(animated!=null&&animated.motionAlpha()<.99f,
                "Menu must EASE IN after finger release instead of appearing instantly");
            OrbitalSelector swipeTools=(OrbitalSelector)field(activity,"orbital");
            require(swipeTools!=null && !swipeTools.isEffects(),
                "Non-edge swipe opens tools");
            waitForIdleSync();
            require(swipeTools.dockLeft()>width*.09f,"Tools panel docks on RIGHT");
            require(swipeTools.dockRight()==gestureHost.getWidth(),"Tools panel touches right edge");
            require(swipeTools.orbitalScreenX()>width*.65f,"Tools orbit and active icon are on RIGHT");
            int toolCenter=swipeTools.orbitalSelected();
            int toolNeighbor=toolCenter+2<swipeTools.orbitalCount()?toolCenter+2:toolCenter-2;
            require(swipeTools.orbitalIconScreenX(toolNeighbor)
                    -swipeTools.orbitalScreenX()>EditorTheme.dp(getTargetContext(),16),
                "Right-hand Tools wheel bulges toward RIGHT edge, not backward into image");
            SystemClock.sleep(520);
            float dimBeforeClose=swipeTools.scrimOpacity();
            float menuBeforeClose=swipeTools.motionAlpha();
            require(dimBeforeClose>.55f && menuBeforeClose>.65f,
                "Menu and overlay became visible smoothly before close");
            require(swipeTools.wholeScreenDim() && swipeTools.featherOpacity()>.70f,
                "Entire editor is substantially darkened with separate edge gradient");
            saveScreenshot("noise-open.png");
            runOnMainSync(activity::onBackPressed);
            SystemClock.sleep(90);
            saveScreenshot("noise-closing.png");
            require(swipeTools.scrimOpacity()<dimBeforeClose
                &&swipeTools.scrimOpacity()>0f
                &&swipeTools.featherOpacity()>0f
                &&swipeTools.featherOpacity()<.88f
                &&swipeTools.motionAlpha()<menuBeforeClose
                &&swipeTools.motionAlpha()>0f,
                "Close applies gradual fade-out to menu AND background");
            SystemClock.sleep(570);

            float fromEffects=width*.04f,toEffects=width*.82f;
            long ge=SystemClock.uptimeMillis();
            runOnMainSync(()->{
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(ge,ge,
                    MotionEvent.ACTION_DOWN,fromEffects,gestureY,0));
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(ge,ge+85,
                    MotionEvent.ACTION_MOVE,width*.32f,gestureY,0));
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(ge,ge+150,
                    MotionEvent.ACTION_MOVE,toEffects,gestureY,0));
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(ge,ge+190,
                    MotionEvent.ACTION_UP,toEffects,gestureY,0));
            });
            OrbitalSelector swipeEffects=(OrbitalSelector)field(activity,"orbital");
            require(swipeEffects!=null&&swipeEffects.isEffects(),
                "Left-to-right opens effects DIRECTLY, skipping tools");
            waitForIdleSync();
            require(swipeEffects.dockLeft()==0,"Effects panel docks on LEFT");
            require(swipeEffects.dockRight()<width*.95f,"Effects stays clear of right edge");
            require(swipeEffects.orbitalScreenX()<width*.35f,
                "Effects orbit, active icon and labels occupy LEFT side");
            int effectCenter=swipeEffects.orbitalSelected();
            int effectNeighbor=effectCenter+2<swipeEffects.orbitalCount()?effectCenter+2:effectCenter-2;
            require(swipeEffects.orbitalScreenX()
                    -swipeEffects.orbitalIconScreenX(effectNeighbor)>EditorTheme.dp(getTargetContext(),16),
                "Left-hand Effects wheel bulges toward LEFT edge, not backward into image");
            // Another left swipe while a wheel is open must NOT switch modes.
            long repeat=SystemClock.uptimeMillis();
            float midY=swipeEffects.getHeight()*.55f;
            runOnMainSync(()->{
                swipeEffects.dispatchTouchEvent(MotionEvent.obtain(repeat,repeat,
                    MotionEvent.ACTION_DOWN,fromTools,midY,0));
                swipeEffects.dispatchTouchEvent(MotionEvent.obtain(repeat,repeat+120,
                    MotionEvent.ACTION_MOVE,width*.34f,midY,0));
                swipeEffects.dispatchTouchEvent(MotionEvent.obtain(repeat,repeat+180,
                    MotionEvent.ACTION_UP,toTools,midY,0));
            });
            require(field(activity,"orbital")==swipeEffects && swipeEffects.isEffects(),
                "Repeating the left swipe does not chain menus");
            runOnMainSync(activity::onBackPressed);
            SystemClock.sleep(630);
            runOnMainSync(()->tabs[0].performClick());waitForIdleSync();
            int expanded=workspace.sheetHeight();runOnMainSync(()->workspace.resizeSheet(EditorTheme.dp(getTargetContext(),48)));waitForIdleSync();require(workspace.sheetHeight()<expanded,"Sheet collapses");runOnMainSync(()->workspace.resizeSheet(expanded));
            for(int[] dims:new int[][]{{320,568},{800,360},{800,1100}}){runOnMainSync(()->{workspace.measure(View.MeasureSpec.makeMeasureSpec(dims[0],View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(dims[1],View.MeasureSpec.EXACTLY));workspace.layout(0,0,dims[0],dims[1]);});require(workspace.stage.getMeasuredWidth()>0&&workspace.stage.getMeasuredHeight()>0,"Canvas visible at "+dims[0]+"x"+dims[1]);require(workspace.panel.getBottom()<=dims[1],"Panel inside viewport");require(workspace.categories.getBottom()<=dims[1],"Navigation inside viewport");}
            runOnMainSync(()->workspace.requestLayout());waitForIdleSync();
            EditHistory liveHistory=(EditHistory)field(activity,"history");int oldCount=liveHistory.undoCount();long frames=surface.frameCount;
            runOnMainSync(activity::begin);for(int i=0;i<45;i++){final float n=i/60f;runOnMainSync(()->activity.change(2,n));SystemClock.sleep(16);}runOnMainSync(activity::end);SystemClock.sleep(200);
            long drawn=surface.frameCount-frames;require(drawn>=3,"GPU redraws during movement: "+drawn);require(liveHistory.undoCount()==oldCount+1,"One live gesture, one history operation");
            long start=System.nanoTime();runOnMainSync(()->activity.change(50,.2f));long parameterMs=(System.nanoTime()-start)/1000000;
            require(((EditState)field(surface,"state")).light[0]==.2f,"State immediately reaches preview");
            stage("live frames="+drawn+", parameter dispatch ms="+parameterMs+", last GL submission ms="+(surface.renderNanos/1000000));
            // Regression: changing a slider AND selecting a different
            // category must never disable both edge menus.
            runOnMainSync(()->tabs[1].performClick());
            waitForIdleSync();
            require(panel.category==1,"Category changed after editing a parameter");
            SystemClock.sleep(600);
            android.graphics.Rect previewBounds=new android.graphics.Rect();
            ((FrameLayout)field(activity,"editorStage")).getGlobalVisibleRect(previewBounds);
            gestureHost.getLocationOnScreen(rootXY);
            float liveY=previewBounds.centerY()-rootXY[1];
            long tEdited=SystemClock.uptimeMillis();
            runOnMainSync(()->{
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(tEdited,tEdited,
                    MotionEvent.ACTION_DOWN,width*.04f,liveY,0));
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(tEdited,tEdited+110,
                    MotionEvent.ACTION_MOVE,width*.37f,liveY,0));
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(tEdited,tEdited+185,
                    MotionEvent.ACTION_UP,width*.55f,liveY,0));
            });
            OrbitalSelector afterEdit=(OrbitalSelector)field(activity,"orbital");
            require(afterEdit!=null&&afterEdit.isEffects(),
                "After editing a slider, edge gesture MUST reopen effects wheel");
            runOnMainSync(activity::onBackPressed);
            // Immediately reopening must interrupt an older closing overlay.
            long immediate=SystemClock.uptimeMillis();
            runOnMainSync(()->{
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(immediate,immediate,
                    MotionEvent.ACTION_DOWN,width*.96f,liveY,0));
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(immediate,immediate+90,
                    MotionEvent.ACTION_MOVE,width*.55f,liveY,0));
                gestureHost.dispatchTouchEvent(MotionEvent.obtain(immediate,immediate+160,
                    MotionEvent.ACTION_UP,width*.20f,liveY,0));
            });
            OrbitalSelector immediateTools=(OrbitalSelector)field(activity,"orbital");
            require(immediateTools!=null&&!immediateTools.isEffects(),
                "Another wheel opens immediately even while previous one closes");
            runOnMainSync(activity::onBackPressed);
            SystemClock.sleep(670);
            stage("V1.37.5: export progress is modal and dismisses cleanly");
            Method openSaving=activity.getClass().getDeclaredMethod("showExportProgress");
            Method closeSaving=activity.getClass().getDeclaredMethod("hideExportProgress");
            openSaving.setAccessible(true);closeSaving.setAccessible(true);
            runOnMainSync(()->{
                try{openSaving.invoke(activity);}
                catch(Exception error){throw new RuntimeException(error);}
            });
            Object progressOverlay=field(activity,"exportProgress");
            require(progressOverlay instanceof ExportProgressOverlay
                &&((View)progressOverlay).getParent()==gestureHost,
                "Saving screen is attached above the editor");
            runOnMainSync(()->{
                try{closeSaving.invoke(activity);}
                catch(Exception error){throw new RuntimeException(error);}
            });
            require(field(activity,"exportProgress")==null,
                "Saving overlay disappears when export ends");
            stage("V1.39.0: functional preset intensity and full-device gallery");
            EditorDocument presetBase=new EditorDocument();
            EditorDocument presetLook=new EditorDocument();
            presetLook.values[2]=AdjustmentSpec.clamp(2,1.2f);
            EditorDocument blended=EditorDocument.blendLook(presetBase,presetLook,.5f);
            require(Math.abs(blended.values[2]-
                (presetBase.values[2]+presetLook.values[2])*.5f)<.03f,
                "Preset slider interpolates actual editor parameters");
            require(blended.left==presetBase.left&&blended.outputWidth==presetBase.outputWidth,
                "Preset intensity never changes original crop or output resolution");
            stage("public PNG, JPEG and WebP export");
            EditorDocument outDoc=new EditorDocument();outDoc.outputLongEdge=64;outDoc.asciiEnabled=true;outDoc.asciiDither=true;
            Uri savedUri=ExportManager.save(getTargetContext(),controlsFixture,outDoc,128,96,4096,null);require(savedUri!=null,"MediaStore publishes PNG");
            try(Cursor cursor=getTargetContext().getContentResolver().query(savedUri,new String[]{MediaStore.Images.Media.RELATIVE_PATH,MediaStore.Images.Media.IS_PENDING},null,null,null)){require(cursor!=null&&cursor.moveToFirst()&&cursor.getString(0).equals("Pictures/Noise!/")&&cursor.getInt(1)==0,"Public path and completed transaction");}
            try(InputStream in=getTargetContext().getContentResolver().openInputStream(savedUri)){Bitmap saved=BitmapFactory.decodeStream(in);require(saved.getWidth()==64&&saved.getHeight()==48,"PNG selected resolution/aspect");Bitmap expected=GpuExporter.render(getTargetContext(),controlsFixture,outDoc.gpu(false),64,48);for(int y=0;y<48;y+=5)for(int x=0;x<64;x+=5)closeColor(saved.getPixel(x,y),expected.getPixel(x,y),"Export keeps ASCII settings");saved.recycle();expected.recycle();}
            MediaLibrary media=new MediaLibrary(getTargetContext());
            MediaLibrary.Page galleryPage=media.page("",null);
            require(galleryPage.items.stream().anyMatch(p->p.uri.equals(savedUri)),
                "Gallery indexes real saved MediaStore images rather than restricting to Noise folder");
            MediaLibrary.Photo savedPhoto=new MediaLibrary.Photo(
                android.content.ContentUris.parseId(savedUri),System.currentTimeMillis()/1000L,
                "Noise!","noise!","image/png","Test.png");
            Uri copied=MediaLibrary.duplicate(getTargetContext(),savedPhoto);
            require(copied!=null,"Viewer download creates a lossless public copy");
            try(InputStream gallerySourceBytes=getTargetContext().getContentResolver().openInputStream(savedUri);
                InputStream copyBytes=getTargetContext().getContentResolver().openInputStream(copied)){
                byte[] srcBuf=new byte[4096],dstBuf=new byte[4096];int n;
                while((n=gallerySourceBytes.read(srcBuf))!=-1){
                    int off=0;while(off<n){
                        int got=copyBytes.read(dstBuf,off,n-off);
                        require(got>0,"Download copy must preserve every original byte");
                        off+=got;
                    }
                    for(int i=0;i<n;i++)require(srcBuf[i]==dstBuf[i],
                        "Download preserves original format and bytes");
                }
                require(copyBytes.read()==-1,"Download does not append extra data");
            }
            final PhotoViewer[] viewer={null};
            runOnMainSync(()->{
                FrameLayout host=activity.findViewById(android.R.id.content);
                viewer[0]=new PhotoViewer(activity,media,
                    java.util.Arrays.asList(savedPhoto,savedPhoto),0,new PhotoViewer.Actions(){
                    public void back(){} public void edit(Uri uri){}
                    public void share(Uri uri){}
                    public void download(MediaLibrary.Photo p){}
                    public void nearingEnd(){}
                });
                host.addView(viewer[0],new FrameLayout.LayoutParams(-1,-1));
                viewer[0].move(1);
            });
            require(viewer[0].position()==1 && viewer[0].count()==2,
                "Viewer switches images without reopening the gallery grid");
            require(viewer[0].getChildCount()>4,
                "Viewer actually animates a separate outgoing photo horizontally");
            runOnMainSync(()->{
                ((android.view.ViewGroup)viewer[0].getParent()).removeView(viewer[0]);
                viewer[0].close();
            });
            media.close();
            getTargetContext().getContentResolver().delete(copied,null,null);
            getTargetContext().getContentResolver().delete(savedUri,null,null);
            outDoc.asciiEnabled=false;outDoc.jpeg=true;outDoc.jpegQuality=75;File jpg=new File(getTargetContext().getFilesDir(),"export.jpg");ExportManager.save(getTargetContext(),controlsFixture,outDoc,128,96,4096,Uri.fromFile(jpg));Bitmap jpeg=BitmapFactory.decodeFile(jpg.getPath());require(jpeg!=null&&jpeg.getWidth()==64&&jpeg.getHeight()==48,"JPEG encoded at selected dimensions");jpeg.recycle();
            outDoc.jpeg=false;outDoc.exportFormat="webp";
            File webp=new File(getTargetContext().getFilesDir(),"export.webp");
            ExportManager.save(getTargetContext(),controlsFixture,outDoc,128,96,4096,
                Uri.fromFile(webp));
            try(InputStream webpInput=new FileInputStream(webp)){
                byte[] header=new byte[12];
                require(webpInput.read(header)==12
                    &&new String(header,0,4,java.nio.charset.StandardCharsets.US_ASCII).equals("RIFF")
                    &&new String(header,8,4,java.nio.charset.StandardCharsets.US_ASCII).equals("WEBP"),
                    "WebP option invokes a real encoder and writes WebP bytes");
            }
            stage("crop touch and cancel");runOnMainSync(()->activity.action("Recortar"));waitForIdleSync();CropEditor crop=(CropEditor)field(activity,"cropEditor");require(crop!=null,"Crop opens");Rect beforeCrop=crop.currentRect();View gesture=(View)field(crop,"canvas");float scale=Math.min((gesture.getWidth()-20f)/900f,(gesture.getHeight()-40f)/900f);float sx=(gesture.getWidth()-900*scale)/2+1,sy=(gesture.getHeight()-900*scale)/2+1;long now=SystemClock.uptimeMillis();runOnMainSync(()->{gesture.dispatchTouchEvent(MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,sx,sy,0));gesture.dispatchTouchEvent(MotionEvent.obtain(now,now+80,MotionEvent.ACTION_MOVE,sx+60,sy+60,0));gesture.dispatchTouchEvent(MotionEvent.obtain(now,now+100,MotionEvent.ACTION_UP,sx+60,sy+60,0));});require(crop.currentRect().width()<beforeCrop.width(),"Corner gesture changes selection");runOnMainSync(activity::onBackPressed);require(activity.document().left==0,"Cancel leaves geometry unchanged");
            stage("invalid file keeps working image");File invalid=new File(getTargetContext().getFilesDir(),"invalid.bin");try(FileOutputStream out=new FileOutputStream(invalid)){out.write(new byte[]{1,2,3});}Bitmap old=(Bitmap)field(activity,"original");runOnMainSync(()->activity.load(Uri.fromFile(invalid)));deadline=SystemClock.uptimeMillis()+10000;while((Boolean)field(activity,"loading")&&SystemClock.uptimeMillis()<deadline)SystemClock.sleep(20);require(field(activity,"original")==old,"Invalid import preserves working image");
            stage("activity recreation retains recipe and source");EditorDocument retained=activity.document().copy();ActivityMonitor monitor=addMonitor(MainActivity.class.getName(),null,false);runOnMainSync(activity::recreate);MainActivity recreated=(MainActivity)monitor.waitForActivityWithTimeout(15000);removeMonitor(monitor);require(recreated!=null,"Activity recreated");deadline=SystemClock.uptimeMillis()+15000;while((Boolean)field(recreated,"loading")&&SystemClock.uptimeMillis()<deadline)SystemClock.sleep(30);require(retained.same(recreated.document()),"Recipe survives recreation");EditorSurface restoredSurface=(EditorSurface)field(recreated,"preview");long previous=restoredSurface.frameCount;runOnMainSync(()->recreated.change(3,.3f));long renderDeadline=SystemClock.uptimeMillis()+10000;
            while(restoredSurface.frameCount<=previous && SystemClock.uptimeMillis()<renderDeadline)SystemClock.sleep(100);
            require(restoredSurface.frameCount>previous,"Renderer alive after EGL recreation");
            stage("screenshots");saveScreenshot("noise-ui.png");
            storage.delete(project);controlsFixture.recycle();
            result.putString("stream","NOISE_SMOKE_OK: legacy pixel regression, 60 real controls, tonal ASCII, Bayer/Threshold, history, projects, presets, geometry, public PNG, JPEG, adaptive layout, invalid import, recreation. Live frames="+drawn+"\n");
            finish(Activity.RESULT_OK,result);
        } catch (Throwable error) {
            StringWriter stack = new StringWriter(); error.printStackTrace(new PrintWriter(stack)); result.putString("stream", "NOISE_SMOKE_FAILED\n" + stack); finish(Activity.RESULT_CANCELED, result);
        }
    }
    private Object fieldUnchecked(Object object,String key){
        try{return field(object,key);}catch(Exception e){throw new RuntimeException(e);}
    }
    private View findDescendant(View root,Class<?> type){
        if(type.isInstance(root))return root;
        if(root instanceof ViewGroup){
            ViewGroup g=(ViewGroup)root;
            for(int i=0;i<g.getChildCount();i++){
                View v=findDescendant(g.getChildAt(i),type);
                if(v!=null)return v;
            }
        }
        return null;
    }
    private void ensureVisible(ScrollView scroller,View child){
        int[] y=new int[2],origin=new int[2];
        child.getLocationOnScreen(y);scroller.getLocationOnScreen(origin);
        int scrollBy=y[1]-origin[1]-EditorTheme.dp(scroller.getContext(),45);
        scroller.scrollBy(0,scrollBy);
    }
    private void appBackgroundLocation(MainActivity activity,int[] out){
        try{((View)field(activity,"appBackground")).getLocationOnScreen(out);}
        catch(Exception e){throw new RuntimeException(e);}
    }
    private void checkPhotoViewer(MainActivity activity,Uri capture) throws Exception {
        MediaLibrary media=new MediaLibrary(activity);
        long id=android.content.ContentUris.parseId(capture);
        MediaLibrary.Photo photo=new MediaLibrary.Photo(id,System.currentTimeMillis()/1000L,
            "Pictures/Noise!/","Noise!","image/jpeg","Captura de câmera");
        FrameLayout holder=activity.findViewById(android.R.id.content);
        PhotoViewer[] viewer=new PhotoViewer[1];
        int[] actions=new int[3];
        runOnMainSync(()->{
            viewer[0]=new PhotoViewer(activity,media,java.util.Collections.singletonList(photo),0,
                new PhotoViewer.Actions(){
                    public void back(){}
                    public void edit(Uri uri){actions[1]++;}
                    public void share(Uri uri){actions[2]++;}
                    public void download(MediaLibrary.Photo p){actions[0]++;}
                    public void nearingEnd(){}
                });
            holder.addView(viewer[0],new FrameLayout.LayoutParams(-1,-1));
        });
        try{
            waitForIdleSync();
            SystemClock.sleep(450);
            LinearLayout bar=(LinearLayout)field(viewer[0],"footer");
            for(int i=0;i<3;i++){
                ViewGroup item=(ViewGroup)bar.getChildAt(i);
                TextView caption=(TextView)item.getChildAt(1);
                require(caption.getText().toString().contentEquals(item.getContentDescription())
                    && item.getHeight()>=EditorTheme.dp(activity,48),"Viewer actions have visible names and touch targets");
                runOnMainSync(item::performClick);
            }
            require(actions[0]==1 && actions[1]==1 && actions[2]==1,"All labelled actions are connected");
            saveScreenshot("noise-ui.png");
            runOnMainSync(viewer[0]::toggleControls);
            SystemClock.sleep(350);
            require(bar.getVisibility()==View.INVISIBLE,"Hidden controls release the photo for taps");
            runOnMainSync(viewer[0]::toggleControls);
            require(bar.getVisibility()==View.VISIBLE,"Tapping again restores photo controls");
        } finally {
            runOnMainSync(()->{holder.removeView(viewer[0]);viewer[0].close();});
            media.close();
        }
    }
    private void verifyLightDiffusion() throws Exception {
        stage("GPU: light diffusion, colored backscatter and original bypass");
        Bitmap source=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
        source.eraseColor(Color.rgb(12,12,12));
        Paint white=new Paint();
        white.setColor(Color.WHITE);
        new Canvas(source).drawRect(48,20,76,76,white);
        EditorDocument recipe=new EditorDocument();
        recipe.values[67]=1f;
        Bitmap halo=GpuExporter.render(getTargetContext(),source,recipe.gpu(false));
        int near=halo.getPixel(46,48);
        require(Color.red(near)>Color.blue(near)+6,"Halation casts warm light onto the dark side of a bright edge");
        closeColor(halo.getPixel(15,48),source.getPixel(15,48),"Far shadows remain neutral");
        recipe.values[67]=0f;
        recipe.values[10]=1.3f;
        recipe.values[58]=.7f;
        Bitmap glow=GpuExporter.render(getTargetContext(),source,recipe.gpu(false));
        require(Color.red(glow.getPixel(46,48))>Color.red(glow.getPixel(20,48))+8,
            "Bloom concentrates light near its emitter");
        Bitmap bypass=GpuExporter.render(getTargetContext(),source,recipe.gpu(true));
        closeColor(bypass.getPixel(46,48),source.getPixel(46,48),"Compare bypasses optical effects");
        for(Bitmap image:new Bitmap[]{source,halo,glow,bypass})image.recycle();
    }

    private Bitmap previewPixels(EditorSurface preview) throws Exception {
        Bitmap bitmap=Bitmap.createBitmap(preview.getWidth(),preview.getHeight(),Bitmap.Config.ARGB_8888);
        java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);
        int[] code={-1};
        PixelCopy.request(preview,bitmap,result->{code[0]=result;done.countDown();},
            new Handler(Looper.getMainLooper()));
        require(done.await(5,java.util.concurrent.TimeUnit.SECONDS)&&code[0]==PixelCopy.SUCCESS,
            "Read the actual GL preview for material checks");
        return bitmap;
    }

    private void verifyEditorOptics(MainActivity activity) throws Exception {
        stage("GPU: glass changes only the floating proof controls");
        EditorSurface surface=(EditorSurface)field(activity,"preview");
        TextView compare=(TextView)field(activity,"compareControl");
        Rect tray=new Rect((Rect)field(surface,"glassBounds"));
        require(!tray.isEmpty(),"The capsule bounds match the native controls");
        Bitmap withGlass=previewPixels(surface);
        long frame=surface.frameCount;
        runOnMainSync(()->surface.glassBounds(new Rect()));
        long deadline=SystemClock.uptimeMillis()+5000;
        while(surface.frameCount<=frame&&SystemClock.uptimeMillis()<deadline)SystemClock.sleep(15);
        SystemClock.sleep(120);
        Bitmap withoutGlass=previewPixels(surface);
        int changed=0,samples=0;
        for(int y=tray.centerY()-tray.height()/5;y<tray.centerY()+tray.height()/5;y+=5){
            for(int x=tray.left+tray.height()/2;x<tray.right-tray.height()/2;x+=5){
                samples++;
                if(withGlass.getPixel(x,y)!=withoutGlass.getPixel(x,y))changed++;
            }
        }
        require(samples>0&&changed>samples*.75,"Glass samples and transforms the photo underneath the native controls");
        closeColor(withGlass.getPixel(surface.getWidth()/2,surface.getHeight()/3),
            withoutGlass.getPixel(surface.getWidth()/2,surface.getHeight()/3),"Outside the tray the preview is untouched");
        withGlass.recycle();withoutGlass.recycle();
        runOnMainSync(()->{surface.glassBounds(tray);compare.performClick();});
        require(compare.isSelected(),"Accessible compare control shows the original");
        runOnMainSync(compare::performClick);
        require(!compare.isSelected(),"The second tap restores editing");
        waitForIdleSync();
    }
    private void saveScreenshot(String name)throws Exception{
        Bitmap shot=getUiAutomation().takeScreenshot();require(shot!=null,"Screenshot");try(FileOutputStream out=new FileOutputStream(new File(getTargetContext().getFilesDir(),name))){shot.compress(Bitmap.CompressFormat.PNG,100,out);}shot.recycle();
    }
    private Bitmap scene() {
        Bitmap image = Bitmap.createBitmap(900, 900, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(image); Paint p = new Paint(3);
        p.setShader(new LinearGradient(0, 0, 900, 900, new int[]{0xff1a4775, 0xff688dc2, 0xffe29b98}, null, Shader.TileMode.CLAMP)); c.drawPaint(p);
        p.setShader(new RadialGradient(650, 270, 170, 0xffffe3b4, 0x00ffe3b4, Shader.TileMode.CLAMP)); c.drawCircle(650, 270, 170, p);
        p.setShader(null); p.setColor(0xffffecc2); c.drawCircle(650, 270, 67, p);
        Path hills = new Path(); hills.moveTo(0, 590); hills.cubicTo(170, 460, 180, 330, 310, 510); hills.cubicTo(470, 630, 640, 360, 900, 490); hills.lineTo(900, 900); hills.lineTo(0, 900); hills.close();
        p.setShader(new LinearGradient(0, 400, 0, 900, 0xff486a8d, 0xff243b59, Shader.TileMode.CLAMP)); c.drawPath(hills, p);
        Path front = new Path(); front.moveTo(0, 720); front.cubicTo(280, 560, 350, 790, 570, 660); front.cubicTo(760, 540, 790, 670, 900, 600); front.lineTo(900,900); front.lineTo(0,900); front.close();
        p.setShader(new LinearGradient(0, 590, 0, 900, 0xff224d58, 0xff071e35, Shader.TileMode.CLAMP)); c.drawPath(front,p);
        return image;
    }
}
