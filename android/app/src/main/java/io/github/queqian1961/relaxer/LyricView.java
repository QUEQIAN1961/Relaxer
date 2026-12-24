package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;
import android.view.*;
import android.widget.*;
import android.text.Layout;
import static io.github.queqian1961.relaxer.MainActivity.*;

/** Keeps row geometry constant while text zooms. Browsing never moves the transport. */
final class LyricView extends FrameLayout {
    private final MainActivity a;
    private final BrowseList list;
    private final LyricEdge edge;
    private final LinearLayout marker;
    private final TextView stamp;
    private final BaseAdapter adapter;
    private Lyrics lyrics;
    private boolean browsing,fingerDown;
    private android.animation.ValueAnimator glide;
    private final Runnable recenter=()->{if(browsing)select();else if(!fingerDown)follow(false);};
    private int focus=-1,playing=-2;
    private int wordMode,align,tilt,start;
    private float curve;
    static float angle(int tilt,int start,float curve,float position){
        float x=Math.max(0,Math.min(1,(position*100-start)/Math.max(1,100-start)));
        return tilt*(float)Math.pow(x,curve);
    }
    private long anchor;
    private long stampMs,lyricMs;
    private boolean advancing;
    // Interpolate between real media samples. A delayed update cannot advance through a stall.
    private final Runnable frame=new Runnable(){
        @Override public void run(){
            if(!advancing || !isShown() || !a.ambientForeground()){advancing=false;return;}
            long delta=android.os.SystemClock.uptimeMillis()-stampMs;
            if(delta>300){advancing=false;return;}
            advance(anchor+delta);
            postOnAnimation(this);
        }
    };
    void pauseClock(){advancing=false;removeCallbacks(frame);}
    void sync(int ms,boolean running){
        anchor=(long)ms-a.lyricDelay();stampMs=android.os.SystemClock.uptimeMillis();advance(anchor);
        if(!running || wordMode==2 || wordMode==1 && !lyrics.hasWords || !a.motion() || !isShown()){pauseClock();return;}
        if(!advancing){advancing=true;postOnAnimation(frame);}
    }
    String timingLabel(){
        if(lyrics==null || !lyrics.timed)return "暂无同步时间轴";
        if(wordMode==2)return "逐行高亮";
        if(lyrics.hasWords)return "原生逐字时间轴";
        if(wordMode==0)for(WordTiming t:lyrics.timings)if(t!=null)return "智能逐字 · 根据行时间估算";
        return "逐行高亮 · 当前歌词缺少逐字时间";
    }
    private final Runnable resume=()->{if(browsing && !fingerDown)follow(true);};

    LyricView(MainActivity owner,Runnable cover){
        super(owner);
        a=owner;
        edge=new LyricEdge(getResources().getDisplayMetrics().density);
        list=new BrowseList(a);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setClipToPadding(false);
        // Avoid full-viewport saveLayer passes on every frame of a fling.
        list.setVerticalFadingEdgeEnabled(false);
        list.setRecyclerListener(row->row.animate().cancel());
        addView(list,new LayoutParams(-1,-1));
        marker=a.row();
        stamp=a.label("",12,INK,true);
        stamp.setGravity(Gravity.CENTER);
        a.add(marker,stamp,52,44,0);
        View rule=new View(a);
        a.palette.bind(rule,v->{
            int ink=a.palette.color(INK)&0xffffff;
            v.setBackground(new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{ink|0xb0000000,ink|0x24000000,ink|0x18000000,ink|0x24000000,ink|0xb0000000}));
        });
        a.add(marker,rule,0,1,1);
        ImageButton jump=a.icon(R.drawable.play,"从选中歌词播放",v->commit());
        a.add(marker,jump,46,46,0);
        marker.setVisibility(GONE);
        addView(marker,new LayoutParams(-1,a.dp(46),Gravity.CENTER_VERTICAL));
        adapter=new BaseAdapter(){
            public int getCount(){return lyrics==null?0:lyrics.lines.size();}
            public String getItem(int i){return lyrics.lines.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                LyricRow row=recycled instanceof LyricRow?(LyricRow)recycled:new LyricRow();
                row.bind(getItem(i),i);
                style(row,i,false);
                return row;
            }
        };
        list.setAdapter(adapter);
        list.setOnTouchListener((v,event)->{
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                fingerDown=true;stopGlide();
                removeCallbacks(resume);
            }else if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL){
                fingerDown=false;
                if(browsing)scheduleResume();
                else post(recenter);
            }
            return false;
        });
        list.setOnItemClickListener((p,v,i,id)->{if(!browsing)cover.run();});
        // Rebuild the text shaders after all palette-bound text colors have changed,
        // even when a paused song stays on the same line throughout the theme switch.
        a.palette.bind(this,view->view.post(view::refreshEdges));
        list.setOnScrollListener(new AbsListView.OnScrollListener(){
            public void onScrollStateChanged(AbsListView v,int state){
                if(state==SCROLL_STATE_TOUCH_SCROLL)list.beginManualScroll();
                else if(state==SCROLL_STATE_IDLE)list.endManualScroll();
                if(lyrics==null || !lyrics.timed)return;
                if(state==SCROLL_STATE_TOUCH_SCROLL){
                    removeCallbacks(resume);
                    beginBrowsing();
                }else if(state==SCROLL_STATE_IDLE && browsing){
                    select();
                }
            }
            public void onScroll(AbsListView v,int first,int count,int total){
                list.updateManualScroll();
                if(browsing)select();
                refreshEdges();
            }
        });
    }
    private void beginBrowsing(){
        if(lyrics==null || !lyrics.timed)return;
        if(!browsing){
            browsing=true;stamp.setText("");
            marker.setVisibility(VISIBLE);
            a.enter(marker,0,0);
        }
        select();
    }
    /** Follow never owns a thumb. A thumb grab extends the manual browsing session, not transport. */
    private final class BrowseList extends PressFeedback.ThumbList implements NativeScrollBars.Listener {
        private boolean manualScroll;
        private final Runnable hide=this::hideManualScroll;
        BrowseList(MainActivity a){super(a,NativeScrollBars.COMPACT);NativeScrollBars.manual(this,false);}
        void beginManualScroll(){
            removeCallbacks(hide);manualScroll=true;
            updateManualScroll();
            NativeScrollBars.reveal(this);
        }
        void updateManualScroll(){
            if(manualScroll)NativeScrollBars.manual(this,getCount()>0 && (canScrollList(-1)||canScrollList(1)));
        }
        void endManualScroll(){
            if(!manualScroll)return;
            manualScroll=false;
            postDelayed(hide,getScrollBarDefaultDelayBeforeFade()+getScrollBarFadeDuration()+32);
        }
        void hideManualScroll(){
            removeCallbacks(hide);manualScroll=false;
            NativeScrollBars.manual(this,false);
        }
        @Override public void scrollbarDrag(boolean active){
            if(active){
                fingerDown=true;stopGlide();LyricView.this.removeCallbacks(resume);
                beginManualScroll();beginBrowsing();
            }else{
                fingerDown=false;endManualScroll();
                if(browsing){select();scheduleResume();}
                else LyricView.this.post(recenter);
            }
        }
    }
    private void refreshEdges(){
        for(int i=0;i<list.getChildCount();i++)((LyricRow)list.getChildAt(i)).edges();
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        super.onSizeChanged(w,h,ow,oh);
        // End rows contain their own measured lead-in/out, leaving the ListView viewport intact.
        for(int i=0;i<list.getChildCount();i++)list.getChildAt(i).forceLayout();
        removeCallbacks(recenter);post(recenter);
    }
    void bind(Lyrics value){
        stopBrowsing();
        // Stop the old scroller while its adapter still exposes the old rows.
        // Translating or switching to a shorter song can otherwise invalidate its target.
        list.setAdapter(null);
        lyrics=value;playing=-2;focus=-1;
        align=a.sound().getInt("lyricsAlign",1);tilt=a.sound().getInt("lyricsTilt",0);
        start=a.sound().getInt("lyricsStart",30);curve=a.sound().getInt("lyricsCurve",100)*.01f;
        wordMode=a.sound().getInt("wordMode",0);
        list.setAdapter(adapter);
    }
    void stopBrowsing(){
        pauseClock();
        removeCallbacks(resume);removeCallbacks(recenter);
        browsing=fingerDown=false;list.hideManualScroll();stopGlide();
        marker.animate().cancel();marker.setVisibility(GONE);
        list.smoothScrollBy(0,0);
        for(int i=0;i<list.getChildCount();i++)
            style(list.getChildAt(i),list.getFirstVisiblePosition()+i,false);
    }
    void position(int ms){advance((long)ms-a.lyricDelay());}
    private void advance(long ms){
        if(lyrics==null || !lyrics.timed)return;
        lyricMs=ms;
        int next=lyrics.indexAt(lyricMs);
        if(next==playing){
            if(playing>=0 && wordMode!=2){
                int first=list.getFirstVisiblePosition(),last=Math.min(playing,first+list.getChildCount()-1);
                for(int i=last;i>=first && lyrics.times.get(playing).equals(lyrics.times.get(i));i--)
                    ((LyricRow)list.getChildAt(i-first)).sweep(true);
            }
            return;
        }
        boolean animate=playing>=0 && Math.abs(next-playing)<5;
        playing=next;
        if(!browsing && !fingerDown)follow(animate);else restyle();
    }
    private void style(View t,int index,boolean animate){
        if(lyrics==null || index<0 || index>=lyrics.times.size())return;
        boolean active=!lyrics.timed || playing>=0 && playing<lyrics.times.size()
                && lyrics.times.get(index).equals(lyrics.times.get(playing));
        boolean center=!lyrics.timed || index==focus;
        int state=(center?1:0)|(active?2:0);
        if(animate && Integer.valueOf(state).equals(t.getTag()))return;
        t.setTag(state);
        float scale=center?1f:.855f,alpha=active?1f:center?.78f:.54f;
        LyricRow row=(LyricRow)t;
        a.palette.text(row.original,lyrics.timed && active?ACCENT:INK);
        a.palette.text(row.translation,lyrics.timed && active?ACCENT:MUTED);
        row.sweep(active);
        if(row.getParent()==list)row.edges();
        t.animate().cancel();
        if(animate && a.motion())t.animate().scaleX(scale).scaleY(scale).alpha(alpha).setDuration(235).start();
        else{t.setScaleX(scale);t.setScaleY(scale);t.setAlpha(alpha);}
    }
    private void highlight(int index){
        focus=index;restyle();
    }
    private void restyle(){
        for(int i=0;i<list.getChildCount();i++)
            style(list.getChildAt(i),list.getFirstVisiblePosition()+i,true);
    }
    private void select(){
        if(!browsing || lyrics==null || !lyrics.timed)return;
        int best=-1,distance=Integer.MAX_VALUE;
        for(int i=0;i<list.getChildCount();i++){
            View row=list.getChildAt(i);
            int y=getHeight()/2;
            int d=row.getTop()<=y && y<row.getBottom()?0:Math.min(Math.abs(row.getTop()-y),Math.abs(row.getBottom()-y))+1;
            if(d<distance){distance=d;best=i;}
        }
        if(best<0)return;
        int index=list.getFirstVisiblePosition()+best;
        if(index<0 || index>=lyrics.times.size() || index==focus && stamp.length()>0)return;
        highlight(index);
        stamp.setText(MainActivity.time(Math.max(0,lyrics.times.get(index)+a.lyricDelay())));

    }
    private void stopGlide(){
        if(glide!=null){glide.cancel();glide=null;}
        list.animate().cancel();list.setAlpha(1);list.setTranslationY(0);
    }
    void follow(boolean animate){
        if(fingerDown)return;
        removeCallbacks(resume);list.hideManualScroll();stopGlide();
        if(browsing)list.smoothScrollBy(0,0);
        browsing=false;marker.setVisibility(GONE);
        if(lyrics==null || !lyrics.timed || adapter.getCount()==0)return;
        int index=Math.max(0,Math.min(playing,adapter.getCount()-1));
        highlight(index);
        int mid=list.getHeight()/2;
        if(mid<=0 || list.getWidth()<=0)return;
        int slot=index-list.getFirstVisiblePosition();
        LyricRow row=(LyricRow)list.getChildAt(slot);
        if(row!=null && row.getHeight()>0){
            int distance=row.getTop()+row.center-mid;
            if(Math.abs(distance)<=1)return;
            if(animate && a.motion()){
                int[] consumed={0};
                glide=android.animation.ValueAnimator.ofInt(0,distance);
                glide.setDuration(a.fullMotion()?325:170);
                glide.setInterpolator(new android.view.animation.PathInterpolator(.22f,0,.18f,1));
                glide.addUpdateListener(anim->{
                    int value=(int)anim.getAnimatedValue();
                    if(!browsing && !fingerDown)list.scrollListBy(value-consumed[0]);
                    consumed[0]=value;
                });
                glide.start();
            }else list.scrollListBy(distance);
            return;
        }
        // A distant seek measures just the target, not the hundreds of intervening rows.
        row=(LyricRow)adapter.getView(index,null,list);
        row.measure(MeasureSpec.makeMeasureSpec(list.getWidth(),MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
        int direction=index<list.getFirstVisiblePosition()?-1:1;
        list.setSelectionFromTop(index,mid-row.center);
        if(animate && a.motion())a.enter(list,0,direction*12);
    }
    private void scheduleResume(){
        removeCallbacks(resume);
        // The deadline belongs to the finger release. Inertial scrolling never postpones it.
        if(!fingerDown)postDelayed(resume,3000);
    }
    private final class LyricRow extends LinearLayout {
        private final VocalLine original;
        private final TextView translation;
        private WordTiming timing;
        void sweep(boolean active){original.highlight(active?timing:null,lyricMs);}
        private final LyricEdge.Line originalEdge,translationEdge;
        // Original and translated text never overlap, so opacity needs no extra layer.
        @Override public boolean hasOverlappingRendering(){return false;}
        LyricRow(){
            super(LyricView.this.a);
            setOrientation(VERTICAL);
            boolean large=a.tablet()&&a.landscape()&&a.getResources().getConfiguration().screenWidthDp>=960;
            a.pad(this,48,Math.round((large?18:14)*a.sound().getInt("lyricsSpace",100)*.01f));
            original=(VocalLine)line(large?28:23,INK,true);
            translation=line(large?19:16,MUTED,false);
            originalEdge=edge.new Line(original);
            translationEdge=edge.new Line(translation);
            addView(original,new LinearLayout.LayoutParams(-1,-2));
            LinearLayout.LayoutParams gap=new LinearLayout.LayoutParams(-1,-2);
            gap.topMargin=a.dp(5);
            addView(translation,gap);
        }
        private TextView line(int sp,Tone color,boolean strong){
            TextView text=strong?a.styleLabel(new VocalLine(a),"",sp,color,true):a.label("",sp,color,false);
            text.setSingleLine(false);
            text.setEllipsize(null);
            text.setTextSize(sp*a.sound().getInt("lyricsSize",100)*.01f);
            text.setGravity(Gravity.CENTER_VERTICAL|(align==0?Gravity.LEFT:align==2?Gravity.RIGHT:Gravity.CENTER_HORIZONTAL));
            text.setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY);
            text.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
            text.setLineSpacing(a.dp(3),1f);
            return text;
        }
        private boolean first,last;
        private int above,center;
        @Override protected void onMeasure(int width,int height){
            super.onMeasure(width,height);
            int h=getMeasuredHeight();
            int viewport=LyricView.this.getHeight();
            int extra=Math.max(0,viewport-h);
            above=first?extra/2:0;
            center=above+h/2;
            setMeasuredDimension(getMeasuredWidth(),h+above+(last?extra-extra/2:0));
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            super.onLayout(changed,l,t,r,b);
            if(above>0)for(int i=0;i<getChildCount();i++)getChildAt(i).offsetTopAndBottom(above);
            // Setting either pivot disables Android's automatic centering on both axes.
            // Keep every scale animation centered, including after list row reuse and resizing.
            setPivotX(tilt!=0?(tilt>0?getPaddingLeft():r-l-getPaddingRight()):
                align==1?(r-l)*.5f:align==0?getPaddingLeft():r-l-getPaddingRight());
            setPivotY(center);edges();
        }
        void edges(){
            int viewport=list.getHeight();
            float rotation=angle(tilt,start,curve,(getTop()+center)/(float)Math.max(1,viewport));
            setRotation(rotation);
            originalEdge.position(getTop()+original.getTop(),viewport);
            translationEdge.position(getTop()+translation.getTop(),viewport);
        }
        void bind(String line,int index){
            first=(lyrics.timed || lyrics.lines.size()==1) && index==0;
            last=(lyrics.timed || lyrics.lines.size()==1) && index==lyrics.lines.size()-1;
            requestLayout();
            int split=line.indexOf('\n');
            original.setText(split<0?line:line.substring(0,split));
            String translated=split<0?"":line.substring(split+1);
            boolean translationOnly=a.lyricMode()==2 && !translated.isEmpty();
            if(translationOnly)original.setText(translated);
            timing=lyrics.timed && !translationOnly && wordMode!=2?lyrics.timings.get(index):null;
            if(timing!=null && timing.estimated && wordMode==1)timing=null;
            if(timing!=null && a.sound().getBoolean("latinLetters",false))timing=timing.letters(original.getText().toString());
            translation.setText(translated);
            translation.setVisibility(translated.isEmpty() || a.lyricMode()!=0?GONE:VISIBLE);
        }
    }
    private void commit(){
        if(!browsing || lyrics==null || focus<0 || focus>=lyrics.times.size() || a.player()==null || a.player().lyrics()!=lyrics)return;
        list.hideManualScroll();
        list.smoothScrollBy(0,0);
        long target=lyrics.times.get(focus)+a.lyricDelay();
        if(a.player().preview() && (target<0 || target>=a.player().duration())){
            a.notice("这句歌词在试听范围外");return;
        }
        int ms=(int)Math.max(0,Math.min(Integer.MAX_VALUE,target));
        a.player().seek(ms);
        if(!a.player().active())a.player().toggle();
        playing=focus;follow(true);
    }
    @Override protected void onDetachedFromWindow(){stopBrowsing();super.onDetachedFromWindow();}
}
