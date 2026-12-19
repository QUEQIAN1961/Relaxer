package io.github.queqian1961.relaxer;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.HorizontalScrollView;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.ScrollView;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

import static io.github.queqian1961.relaxer.Tone.*;

/** Native scroll owners keep scrolling, layout, focus and input outside the actually displayed thumb. */
final class NativeScrollBars {
    static final String KEY="scrollIndicators";
    static final int PRIMARY=4, COMPACT=3, RAIL=2;
    private static final WeakHashMap<View,Grip> STYLES=new WeakHashMap<>();
    private static WeakReference<View> captured=new WeakReference<>(null);
    private NativeScrollBars(){}
    static boolean enabled(MainActivity a){return a.sound().getBoolean(KEY,true);}

    interface Listener {
        void scrollbarDrag(boolean active);
    }

    static void vertical(MainActivity a,View view,int size){install(a,view,size,false);}
    static void horizontal(MainActivity a,View view,int size){install(a,view,size,true);}
    private static void install(MainActivity a,View view,int size,boolean horizontal){
        Grip grip=STYLES.get(view);
        if(grip==null){
            grip=new Grip(view,horizontal);
            STYLES.put(view,grip);
            view.addOnAttachStateChangeListener(grip);
        }
        view.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        // Native drawable itself is replaced by the interactive foreground.
        view.setHorizontalScrollBarEnabled(false);view.setVerticalScrollBarEnabled(false);
        view.setScrollBarSize(Math.max(1,a.dp(size)));
        grip.refresh(a,view);
    }

    static void refresh(MainActivity a,View owner){
        if(owner==null)return;
        Grip grip=STYLES.get(owner);
        if(grip!=null)grip.refresh(a,owner);
        if(owner instanceof ViewGroup){
            ViewGroup children=(ViewGroup)owner;
            for(int i=0;i<children.getChildCount();i++)refresh(a,children.getChildAt(i));
        }
    }

    /** The lyric list's indicator is offered only during/after manual browsing. */
    static void manual(View v,boolean allowed){
        Grip grip=STYLES.get(v);
        if(grip==null || grip.allowed==allowed)return;
        grip.allowed=allowed;
        grip.refresh((MainActivity)v.getContext(),v);
    }

    static boolean activeInside(View ancestor){
        View child=captured.get();
        while(child!=null){
            if(child==ancestor)return true;
            ViewParent p=child.getParent();
            child=p instanceof View?(View)p:null;
        }
        return false;
    }

    /** The content has a single app indicator. Platform scroll range and touch are unchanged. */
    static boolean enabled(View v){
        Grip grip=STYLES.get(v);
        return grip!=null&&grip.visible;
    }
    static void reveal(View owner){
        Grip grip=STYLES.get(owner);
        if(grip!=null)grip.wake(owner);
    }

    static void draw(View owner,Canvas canvas,int range,int offset,int extent){
        Grip grip=STYLES.get(owner);
        if(grip==null)return;
        if(canvas.isHardwareAccelerated())grip.hit.setEmpty();
        if(!grip.visible || !grip.hasRange(owner) || range<=extent || extent<=0)return;
        int alpha=grip.alpha(owner);
        if(alpha==0)return;
        int sw=owner.getScrollBarSize();
        int x=owner.getScrollX(),y=owner.getScrollY();
        int left=x+owner.getPaddingLeft(),top=y+owner.getPaddingTop();
        int right=x+owner.getWidth()-owner.getPaddingRight(),bottom=y+owner.getHeight()-owner.getPaddingBottom();
        if(grip.horizontal)top=bottom-sw;
        else if(owner.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL)right=left+sw;
        else left=right-sw;
        int length=grip.horizontal?right-left:bottom-top;
        if(length<=sw || sw<=0)return;
        int thumb=grip.dragging?grip.pressLength:Math.min(length,Math.max(sw*2,Math.round((float)length*extent/range)));
        int dist=length-thumb;
        if(dist<=0)return;
        int start=grip.horizontal?left:top;
        int along=grip.dragging?Math.round(start+Grip.unit(grip.fraction)*dist):
                start+Math.round(Grip.unit((float)offset/(range-extent))*dist);
        Rect area=grip.ink;
        if(grip.horizontal)area.set(along,top,along+thumb,bottom);
        else area.set(left,along,right,along+thumb);
        MainActivity a=(MainActivity)owner.getContext();
        int near=a.palette.color(MUTED),accent=a.palette.color(Tone.PRIMARY);
        grip.paint.setColor(Color.rgb(blend(Color.red(near),Color.red(accent)),
                blend(Color.green(near),Color.green(accent)),blend(Color.blue(near),Color.blue(accent))));
        grip.paint.setAlpha(alpha);
        float radius=sw*.5f;
        canvas.drawRoundRect(area.left,area.top,area.right,area.bottom,radius,radius,grip.paint);
        if(canvas.isHardwareAccelerated() && alpha>=48){
            grip.hit.set(area);grip.hit.offset(-owner.getScrollX(),-owner.getScrollY());
            grip.travel=dist;grip.range=range;grip.extent=extent;grip.offset=offset;
        }
    }

    // Used by both input and device acceptance; coordinates are local to the scroll owner.
    static Rect bounds(View owner){
        Grip grip=STYLES.get(owner);
        if(grip==null || !grip.visible || grip.alpha(owner)<48 || !owner.isShown() || !grip.hasRange(owner))return new Rect();
        return new Rect(grip.hit);
    }

    static boolean dispatch(View owner,MotionEvent e){
        Grip grip=STYLES.get(owner);
        return grip!=null && grip.dispatch(owner,e);
    }

    private static int blend(int near,int accent){return (near*3+accent+2)/4;}

    private static final class Grip implements View.OnAttachStateChangeListener, ViewTreeObserver.OnWindowFocusChangeListener {
        private final WeakReference<View> owner;
        final boolean horizontal;
        final Rect hit=new Rect(),ink=new Rect(),visibleRect=new Rect(),pressViewport=new Rect();
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Runnable seekFrame=this::apply;
        private final Runnable fadeFrame=this::fade;
        private long awakeUntil;
        private boolean fadeQueued;
        private final android.database.DataSetObserver changes=new android.database.DataSetObserver(){
            @Override public void onChanged(){stopFromOutside();}
            @Override public void onInvalidated(){stopFromOutside();}
        };
        private ListAdapter adapter;
        private ViewTreeObserver tree;
        boolean allowed=true,visible,dragging,consumed,scheduled;
        private boolean bodyDown,bodyScrolled;
        int travel,range,extent,offset;
        private int pointer=-1,pressCount,pressWidth,pressHeight,pressLength,pressScrollTravel,pressMax;
        private int appliedPosition=-1,appliedDelta=Integer.MIN_VALUE;
        private float downAt,latestAt,pressFraction,fraction;
        Grip(View v,boolean horizontal){owner=new WeakReference<>(v);this.horizontal=horizontal;}
        static float unit(float f){return Math.max(0f,Math.min(1f,f));}
        boolean hasRange(View v){
            return horizontal?(v.canScrollHorizontally(-1)||v.canScrollHorizontally(1)):
                    v.canScrollVertically(-1)||v.canScrollVertically(1);
        }

        void refresh(MainActivity a,View v){
            boolean show=allowed&&enabled(a);
            if(!show){
                if(dragging)finish(v,false);
                forget(v);
            }
            boolean toggled=visible!=show;
            visible=show;
            v.setScrollBarDefaultDelayBeforeFade(700);
            v.setScrollBarFadeDuration(a.fullMotion()?175:a.motion()?90:0);
            if(toggled && show)wake(v);
            v.invalidate();
        }
        void wake(View v){
            if(!visible || dragging || !v.isShown() || !v.isAttachedToWindow() || !hasRange(v))return;
            if(bodyDown)bodyScrolled=true;
            long now=SystemClock.uptimeMillis();
            awakeUntil=now+v.getScrollBarDefaultDelayBeforeFade();
            if(!fadeQueued){
                fadeQueued=true;
                v.postDelayed(fadeFrame,awakeUntil-now);
            }
            v.invalidate();
        }
        private void forget(View v){
            v.removeCallbacks(fadeFrame);
            awakeUntil=0;fadeQueued=bodyDown=bodyScrolled=false;hit.setEmpty();
        }
        private int alpha(View v){
            if(dragging || bodyScrolled)return 255;
            long remain=awakeUntil-SystemClock.uptimeMillis();
            if(remain>0)return 255;
            int dur=v.getScrollBarFadeDuration();
            if(dur<=0 || remain<=-dur || awakeUntil==0)return 0;
            return Math.round(255f*(dur+remain)/dur);
        }
        private void fade(){
            fadeQueued=false;
            View v=owner.get();
            if(v==null || !visible || dragging || bodyScrolled || !v.isShown() || !v.isAttachedToWindow())return;
            long now=SystemClock.uptimeMillis();
            if(now<awakeUntil){
                fadeQueued=true;v.postDelayed(fadeFrame,awakeUntil-now);
                return;
            }
            v.invalidate();
            if(alpha(v)>0){
                fadeQueued=true;v.postOnAnimation(fadeFrame);
            }else hit.setEmpty();
        }
        @Override public void onViewAttachedToWindow(View v){
            tree=v.getViewTreeObserver();tree.addOnWindowFocusChangeListener(this);
            refresh((MainActivity)v.getContext(),v);
        }
        @Override public void onViewDetachedFromWindow(View v){
            stopFromOutside();
            forget(v);consumed=false;
            if(tree!=null&&tree.isAlive())tree.removeOnWindowFocusChangeListener(this);
            tree=null;
        }
        @Override public void onWindowFocusChanged(boolean focused){
            if(!focused){bodyDown=bodyScrolled=false;stopFromOutside();}
        }
        private void stopFromOutside(){View v=owner.get();if(v!=null&&dragging)finish(v,false);}

        private boolean viewport(View v){
            if(!v.getLocalVisibleRect(visibleRect))return false;
            // Android derives this rect with getGlobalVisibleRect's content origin,
            // unlike MotionEvent and our thumb bounds, which are viewport-relative.
            visibleRect.offset(-v.getScrollX(),-v.getScrollY());
            return true;
        }

        private boolean canGrab(View v,MotionEvent e){
            if(!visible || alpha(v)<48 || hit.isEmpty() || !v.isShown() || !v.hasWindowFocus() || !hasRange(v)
                    || !viewport(v))return false;
            boolean mouse=e.isFromSource(InputDevice.SOURCE_MOUSE);
            if(mouse && (e.getButtonState() & MotionEvent.BUTTON_PRIMARY)==0)return false;
            int x=(int)e.getX(),y=(int)e.getY();
            if(!visibleRect.contains(x,y))return false;
            MainActivity a=(MainActivity)v.getContext();
            int inward=a.dp(horizontal?12:14);
            if(horizontal)return x>=hit.left && x<hit.right && y>=hit.top-inward && y<hit.bottom;
            boolean atLeft=hit.centerX()<=v.getWidth()/2;
            return y>=hit.top && y<hit.bottom && x>=hit.left-(atLeft?0:inward) && x<hit.right+(atLeft?inward:0);
        }

        boolean dispatch(View v,MotionEvent e){
            final int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                if(dragging)finish(v,false);
                consumed=false;
                bodyDown=bodyScrolled=false;
                if(!canGrab(v,e) || captured.get()!=null){
                    bodyDown=visible;
                    return false;
                }
                // Record the visible geometry before acquiring; the pointer keeps its offset
                // within the thumb, so pressing it never snaps the viewport.
                pressLength=horizontal?hit.width():hit.height();
                pressScrollTravel=Math.max(1,travel);
                pressMax=Math.max(1,range-extent);
                pressFraction=unit((float)offset/pressMax);fraction=pressFraction;
                downAt=latestAt=horizontal?e.getX():e.getY();
                pressWidth=v.getWidth();pressHeight=v.getHeight();pressViewport.set(visibleRect);
                pointer=e.getPointerId(0);
                appliedPosition=-1;appliedDelta=Integer.MIN_VALUE;
                dragging=consumed=true;
                captured=new WeakReference<>(v);
                ViewParent p=v.getParent();if(p!=null)p.requestDisallowInterceptTouchEvent(true);
                if(v instanceof ListView){
                    ListView list=(ListView)v;
                    list.smoothScrollBy(0,0);
                    adapter=list.getAdapter();pressCount=list.getCount();
                    if(adapter!=null)adapter.registerDataSetObserver(changes);
                }else if(v instanceof HorizontalScrollView)((HorizontalScrollView)v).fling(0);
                else if(v instanceof ScrollView)((ScrollView)v).fling(0);
                if(v instanceof Listener)((Listener)v).scrollbarDrag(true);
                v.removeCallbacks(fadeFrame);fadeQueued=false;
                v.invalidate();
            }else if(consumed){
                if(action==MotionEvent.ACTION_MOVE && dragging){
                    int index=e.findPointerIndex(pointer);
                    if(index<0)finish(v,false);
                    else{
                        latestAt=horizontal?e.getX(index):e.getY(index);
                        if(!scheduled){scheduled=true;v.postOnAnimation(seekFrame);}
                    }
                }else if(action==MotionEvent.ACTION_POINTER_DOWN || action==MotionEvent.ACTION_POINTER_UP){
                    // A second pointer may be a pinch or system gesture. Do not hand the rest
                    // of a sequence to a child that never received ACTION_DOWN.
                    if(dragging)finish(v,false);
                }else if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL){
                    if(dragging){
                        if(action==MotionEvent.ACTION_UP)latestAt=horizontal?e.getX():e.getY();
                        finish(v,action==MotionEvent.ACTION_UP);
                    }
                    consumed=false;
                    return true;
                }
            }else if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL){
                // A finger can pause after the last MOVE. Start the fade delay
                // at release, without making taps wake a hidden indicator.
                boolean scrolled=bodyScrolled;
                bodyDown=bodyScrolled=false;
                if(scrolled)wake(v);
            }
            return consumed;
        }

        private void apply(){
            scheduled=false;
            View v=owner.get();
            if(v==null || !dragging)return;
            if(!visible || !v.isShown() || !v.hasWindowFocus() || !hasRange(v)
                    || v.getWidth()!=pressWidth || v.getHeight()!=pressHeight
                    || !viewport(v)
                    || !pressViewport.equals(visibleRect)){
                finish(v,false);
                return;
            }
            float next=unit(pressFraction+(latestAt-downAt)/pressScrollTravel);
            if(next==fraction)return;
            if(v instanceof ListView){
                ListView list=(ListView)v;
                if(list.getAdapter()!=adapter || list.getCount()!=pressCount || pressCount<=0){finish(v,false);return;}
                seekList(list,next);
            }else if(v instanceof HorizontalScrollView)v.scrollTo(Math.round(pressMax*next),v.getScrollY());
            else if(v instanceof ScrollView)v.scrollTo(v.getScrollX(),Math.round(pressMax*next));
            fraction=next;
            v.invalidate();
        }

        private void seekList(ListView list,float amount){
            int first=list.getFirstVisiblePosition();
            int pad=list.getListPaddingTop();
            int index;
            float within;
            if(amount<=0){
                index=0;within=0;
            }else if(amount>=1){
                // Public ListView layout fills backwards and clamps the last row to the
                // bottom. Seeking to the last adapter row avoids an estimated-height tail.
                index=pressCount-1;within=0;
                View last=list.getChildAt(index-first);
                if(last!=null){
                    int end=list.getHeight()-list.getListPaddingBottom();
                    int delta=last.getBottom()-end;
                    if(delta>0){list.scrollListBy(delta);return;}
                    if(!list.canScrollList(1))return;
                }
            }else{
                // AbsListView metrics count one hundred offset units per row; no total
                // pixel height exists for uninflated variable-height rows.
                float wanted=pressMax*amount/100f;
                index=Math.max(0,Math.min(pressCount-1,(int)wanted));
                within=wanted-index;
            }
            View target=list.getChildAt(index-first);
            View guess=target!=null?target:list.getChildAt(list.getChildCount()/2);
            int inRow=Math.round(within*(guess==null?0:guess.getHeight()));
            if(amount<1 && target!=null){
                int delta=target.getTop()-pad+inRow;
                if(Math.abs(delta)<list.getHeight()){
                    if(delta!=0)list.scrollListBy(delta);
                    return;
                }
            }
            if(index!=appliedPosition || inRow!=appliedDelta){
                appliedPosition=index;appliedDelta=inRow;
                list.setSelectionFromTop(index,-inRow);
            }
        }

        private void finish(View v,boolean applyLast){
            if(!dragging)return;
            v.removeCallbacks(seekFrame);scheduled=false;
            if(applyLast){
                apply();
                if(!dragging)return;
            }
            dragging=false;
            if(adapter!=null)adapter.unregisterDataSetObserver(changes);
            adapter=null;pointer=-1;
            if(captured.get()==v)captured.clear();
            if(v instanceof Listener)((Listener)v).scrollbarDrag(false);
            ViewParent p=v.getParent();if(p!=null)p.requestDisallowInterceptTouchEvent(false);
            wake(v);
            v.invalidate();
        }
    }

    /** Reveal once when native overflow becomes available; resets when the owner is hidden or fits. */
    static final class FirstReveal {
        private final boolean horizontal;
        private boolean showed;
        FirstReveal(boolean horizontal){this.horizontal=horizontal;}
        boolean offer(View v){
            boolean hasRange=v.isShown()&&enabled(v)&&(horizontal
                    ?(v.canScrollHorizontally(-1)||v.canScrollHorizontally(1))
                    :(v.canScrollVertically(-1)||v.canScrollVertically(1)));
            if(!hasRange){showed=false;return false;}
            if(showed)return false;
            showed=true;return true;
        }
    }
}
