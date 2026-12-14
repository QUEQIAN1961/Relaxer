package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;
import android.view.*;
import android.widget.*;
import android.text.Layout;
import static io.github.queqian1961.relaxer.MainActivity.*;

/** Keeps row geometry constant while text zooms. Browsing never moves the transport. */
final class LyricView extends FrameLayout {
    private final MainActivity a;
    private final ListView list;
    private final LinearLayout marker;
    private final TextView stamp;
    private final BaseAdapter adapter;
    private Lyrics lyrics;
    private boolean browsing, fingerDown;
    private int focus=-1,playing=-2;
    private final Runnable resume=()->follow(true);

    LyricView(MainActivity owner,Runnable cover){
        super(owner);
        a=owner;
        list=new ListView(a);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setClipToPadding(false);
        list.setVerticalScrollBarEnabled(false);
        list.setVerticalFadingEdgeEnabled(true);
        list.setFadingEdgeLength(a.dp(32));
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
                row.bind(getItem(i));
                style(row,i,false);
                return row;
            }
        };
        list.setAdapter(adapter);
        list.setOnTouchListener((v,event)->{
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                fingerDown=true;
                removeCallbacks(resume);
            }else if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL){
                fingerDown=false;
                if(browsing) scheduleResume();
            }
            return false;
        });
        list.setOnItemClickListener((p,v,i,id)->{if(browsing)follow(true);else cover.run();});
        list.setOnScrollListener(new AbsListView.OnScrollListener(){
            public void onScrollStateChanged(AbsListView v,int state){
                if(lyrics==null || !lyrics.timed)return;
                if(state==SCROLL_STATE_TOUCH_SCROLL){
                    removeCallbacks(resume);
                    if(!browsing){
                        browsing=true;
                        marker.setVisibility(VISIBLE);
                        a.enter(marker,0,0);
                    }
                    select();
                }else if(state==SCROLL_STATE_IDLE && browsing){
                    select();scheduleResume();
                }
            }
            public void onScroll(AbsListView v,int first,int count,int total){if(browsing)select();}
        });
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        super.onSizeChanged(w,h,ow,oh);
        int inset=Math.max(0,h/2-a.dp(48));
        list.setPadding(0,inset,0,inset);
        post(()->{if(browsing)select();else follow(false);});
    }
    void bind(Lyrics value){
        removeCallbacks(resume);browsing=false;fingerDown=false;marker.setVisibility(GONE);
        lyrics=value;playing=-2;focus=-1;
        // Detach the old children immediately. A shorter song can arrive before the next layout.
        list.smoothScrollBy(0,0);
        list.setAdapter(adapter);
    }
    void position(int ms){
        if(lyrics==null || !lyrics.timed)return;
        int next=lyrics.indexAt(ms-a.lyricDelay());
        if(next==playing)return;
        boolean animate=playing>=0 && Math.abs(next-playing)<5;
        playing=next;
        if(!browsing)follow(animate);
    }
    private void style(View t,int index,boolean animate){
        if(index<0 || index>=lyrics.times.size())return;
        boolean active=!lyrics.timed || focus>=0 && focus<lyrics.times.size()
                && lyrics.times.get(index).equals(lyrics.times.get(focus));
        float scale=active?1f:.82f,alpha=active?1f:.56f;
        t.animate().cancel();
        if(animate && a.motion())t.animate().scaleX(scale).scaleY(scale).alpha(alpha).setDuration(235).start();
        else{t.setScaleX(scale);t.setScaleY(scale);t.setAlpha(alpha);}
    }
    private void highlight(int index){
        if(index==focus)return;
        focus=index;
        for(int i=0;i<list.getChildCount();i++)
            style(list.getChildAt(i),list.getFirstVisiblePosition()+i,true);
    }
    private void select(){
        int best=-1,distance=Integer.MAX_VALUE;
        for(int i=0;i<list.getChildCount();i++){
            View row=list.getChildAt(i);
            int y=getHeight()/2;
            int d=row.getTop()<=y && y<row.getBottom()?0:Math.min(Math.abs(row.getTop()-y),Math.abs(row.getBottom()-y))+1;
            if(d<distance){distance=d;best=i;}
        }
        if(best<0)return;
        int index=list.getFirstVisiblePosition()+best;
        if(index>=lyrics.times.size())return;
        highlight(index);
        stamp.setText(MainActivity.time(Math.max(0,lyrics.times.get(index)+a.lyricDelay())));

    }
    void follow(boolean animate){
        removeCallbacks(resume);browsing=false;marker.setVisibility(GONE);
        if(lyrics==null || !lyrics.timed)return;
        if(playing<0){highlight(-1);list.setSelection(0);return;}
        highlight(playing);
        int offset=centerOffset(playing);
        if(animate && a.motion())list.smoothScrollToPositionFromTop(playing,offset,325);
        else list.setSelectionFromTop(playing,offset);
    }
    private void scheduleResume(){
        removeCallbacks(resume);
        if(!fingerDown)postDelayed(resume,4000);
    }
    private int centerOffset(int index){
        int height=list.getHeight();
        int width=list.getWidth()-list.getPaddingLeft()-list.getPaddingRight();
        if(height<=0 || width<=0)return 0;
        int visible=index-list.getFirstVisiblePosition();
        View row=visible>=0 && visible<list.getChildCount()?list.getChildAt(visible):null;
        int rowHeight=row==null?0:row.getHeight();
        if(rowHeight<=0){
            row=adapter.getView(index,null,list);
            row.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
            rowHeight=row.getMeasuredHeight();
        }
        return (height-Math.min(height,rowHeight))/2;
    }
    private final class LyricRow extends LinearLayout {
        private final TextView original, translation;
        LyricRow(){
            super(LyricView.this.a);
            setOrientation(VERTICAL);
            a.pad(this,48,14);
            original=line(22,INK,true);
            translation=line(16,MUTED,false);
            addView(original,new LinearLayout.LayoutParams(-1,-2));
            LinearLayout.LayoutParams gap=new LinearLayout.LayoutParams(-1,-2);
            gap.topMargin=a.dp(5);
            addView(translation,gap);
        }
        private TextView line(int sp,Tone color,boolean strong){
            TextView text=a.label("",sp,color,strong);
            text.setSingleLine(false);
            text.setEllipsize(null);
            text.setGravity(Gravity.CENTER);
            text.setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY);
            text.setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE);
            text.setLineSpacing(a.dp(3),1f);
            return text;
        }
        void bind(String line){
            int split=line.indexOf('\n');
            original.setText(split<0?line:line.substring(0,split));
            String translated=split<0?"":line.substring(split+1);
            if(a.lyricMode()==2 && !translated.isEmpty())original.setText(translated);
            translation.setText(translated);
            translation.setVisibility(translated.isEmpty() || a.lyricMode()!=0?GONE:VISIBLE);
        }
    }
    private void commit(){
        if(!browsing || focus<0 || a.player()==null || a.player().lyrics()!=lyrics)return;
        list.smoothScrollBy(0,0);
        int ms=(int)Math.max(0,Math.min(Integer.MAX_VALUE,lyrics.times.get(focus)+a.lyricDelay()));
        a.player().seek(ms);
        if(!a.player().active())a.player().toggle();
        playing=focus;follow(true);
    }
    @Override protected void onDetachedFromWindow(){removeCallbacks(resume);super.onDetachedFromWindow();}
}
