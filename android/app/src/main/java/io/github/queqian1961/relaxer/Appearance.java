package io.github.queqian1961.relaxer;

import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.os.Build;
import android.view.*;
import android.widget.*;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import static io.github.queqian1961.relaxer.Tone.*;

/** Updates existing views in place, including recycled rows and open dialogs. UI thread only. */
final class Appearance {
    private static final Tone[] ROLES=Tone.values();
    private final int[] colors=new int[ROLES.length];
    private final WeakHashMap<Object,Consumer<Object>> bindings=new WeakHashMap<>();
    private ValueAnimator transition;
    private boolean night,systemNight,buttonNavigation;
    private MusicPlatform source;

    Appearance(AppearanceMode mode,Configuration config,MusicPlatform platform){
        change(mode,config,platform,false);
    }
    int color(Tone tone){return colors[tone.ordinal()];}
    boolean wovenHeader(){return source!=MusicPlatform.QISHUI;}
    boolean dark(){return night;}
    void change(AppearanceMode mode,Configuration config,MusicPlatform platform,boolean animate){
        systemNight=(config.uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        boolean dark=mode.night(systemNight);
        if(night==dark && source==platform)return;
        if(transition!=null)transition.cancel();
        night=dark;source=platform;
        int[] target=new int[colors.length];
        for(Tone tone:ROLES)target[tone.ordinal()]=tone.resolve(dark,platform);
        if(!animate){
            System.arraycopy(target,0,colors,0,colors.length);
            refresh(true);
            return;
        }
        int[] start=colors.clone();
        transition=ValueAnimator.ofFloat(0,1);
        transition.setDuration(280);
        transition.addUpdateListener(frame->{
            float f=frame.getAnimatedFraction();
            for(int i=0;i<colors.length;i++){
                int from=start[i],to=target[i];
                colors[i]=from==to || f>=1?to:Color.argb(Math.round(Color.alpha(from)*(1-f)+Color.alpha(to)*f),
                        Math.round(Color.red(from)*(1-f)+Color.red(to)*f),
                        Math.round(Color.green(from)*(1-f)+Color.green(to)*f),
                        Math.round(Color.blue(from)*(1-f)+Color.blue(to)*f));
            }
            refresh(f>=1);
        });
        transition.start();
    }
    void dispose(){
        if(transition!=null)transition.cancel();
        bindings.clear();
    }
    private void refresh(boolean complete){
        bindings.forEach((target,paint)->{
            if(!complete){
                if(target instanceof View && !((View)target).isShown())return;
                if(target instanceof Drawable && !((Drawable)target).isVisible())return;
            }
            paint.accept(target);
        });
    }

    // One binding per view or drawable. A later bind replaces the previous row state.
    // Paint must use its argument, never capture the key or its owning view.
    @SuppressWarnings("unchecked")
    <T> void bind(T target,Consumer<T> paint){
        bindings.put(target,value->paint.accept((T)value));
        paint.accept(target);
    }
    void text(TextView view,Tone tone){
        bind(view,v->{if(v.getCurrentTextColor()!=color(tone))v.setTextColor(color(tone));});
    }
    void input(EditText view){
        bind(view,v->{
            v.setTextColor(color(INK));v.setHintTextColor(color(MUTED));
            v.setHighlightColor((color(PRIMARY)&0xffffff)|0x44000000);
            if(Build.VERSION.SDK_INT>=29 && v.getTextCursorDrawable()!=null)
                v.getTextCursorDrawable().mutate().setTint(color(ACCENT));
        });
    }
    void icon(ImageView view,Tone tone){
        if(tone==null){bindings.remove(view);view.clearColorFilter();}
        else bind(view,v->v.setColorFilter(color(tone)));
    }
    void tint(Drawable graphic,Tone tone){bind(graphic,v->v.setTint(color(tone)));}
    void progress(ProgressBar bar){
        bind(bar,v->{
            ColorStateList active=ColorStateList.valueOf(color(PRIMARY));
            v.setProgressTintList(active);
            v.setIndeterminateTintList(active);
            v.setProgressBackgroundTintList(ColorStateList.valueOf(color(TRACK)));
            if(v instanceof SeekBar)((SeekBar)v).setThumbTintList(active);
        });
    }
    void primaryFill(SmoothShape shape){
        shape.setOrientation(GradientDrawable.Orientation.TL_BR);
        bind(shape,v->{
            int start=color(ACTION_START),end=color(ACTION_END);
            if(start==end)v.setColor(start);
            else v.setColors(new int[]{start,end});
        });
    }
    SmoothShape gradient(GradientDrawable.Orientation direction,Tone... tones){
        SmoothShape d=new SmoothShape();
        d.setOrientation(direction);
        bind(d,v->{
            int[] stops=new int[tones.length];
            for(int i=0;i<stops.length;i++)stops[i]=color(tones[i]);
            v.setColors(stops);
        });
        return d;
    }
    // Android 15 taskbars can keep system-colored three-button glyphs even in a
    // manually selected appearance. Match their inset only, leaving gestures edge-to-edge.
    void buttonNavigation(Window window,boolean present){
        if(buttonNavigation==present)return;
        buttonNavigation=present;
        systemBars(window);
    }
    int navigationColor(){return BAR.resolve(buttonNavigation?systemNight:night,source);}
    void systemBars(Window window){
        // Set icon contrast once at the destination, without rebuilding the activity.
        View decor=window.getDecorView();
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController controller=window.getInsetsController();
            int light=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    |WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            int flags=night?0:WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
            if(!(buttonNavigation?systemNight:night))flags|=WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if(controller!=null)controller.setSystemBarsAppearance(flags,light);
        }else{
            int light=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            int flags=decor.getSystemUiVisibility();
            decor.setSystemUiVisibility(night?flags & ~light:flags|light);
        }
        if(Build.VERSION.SDK_INT>=29){
            window.setNavigationBarContrastEnforced(false);
            window.setStatusBarContrastEnforced(false);
        }
        boolean edge=Build.VERSION.SDK_INT>=30 || (decor.getSystemUiVisibility()&View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)!=0;
        window.setStatusBarColor(edge?Color.TRANSPARENT:HAZE.resolve(night,source));
        window.setNavigationBarColor(Build.VERSION.SDK_INT>=30?Color.TRANSPARENT:BAR.resolve(night,source));
    }
}
