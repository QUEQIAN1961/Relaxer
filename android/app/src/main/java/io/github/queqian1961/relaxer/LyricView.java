package io.github.queqian1961.relaxer;

import android.view.*;
import android.widget.*;
import android.text.SpannableString;
import android.text.style.RelativeSizeSpan;
import static io.github.queqian1961.relaxer.MainActivity.*;

/** Keeps row geometry constant while text zooms. Browsing never moves the transport. */
final class LyricView extends FrameLayout {
    private final MainActivity a;
    private final ListView list;
    private final LinearLayout marker;
    private final TextView stamp;
    private final BaseAdapter adapter;
    private Lyrics lyrics;
    private boolean browsing;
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
        View rule=new View(a);rule.setBackgroundColor(0xccffffff);
        a.add(marker,rule,0,1,1);
        ImageButton jump=a.icon(R.drawable.play,"从选中歌词播放",v->commit());
        a.add(marker,jump,46,46,0);
        marker.setVisibility(GONE);
        addView(marker,new LayoutParams(-1,a.dp(46)));
        adapter=new BaseAdapter(){
            public int getCount(){return lyrics==null?0:lyrics.lines.size();}
            public String getItem(int i){return lyrics.lines.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                TextView t=recycled==null?a.label("",22,INK,true):(TextView)recycled;
                t.setSingleLine(false);
                t.setGravity(Gravity.CENTER);
                a.pad(t,22,16);
                String line=getItem(i);
                int split=line.indexOf('\n');
                SpannableString text=new SpannableString(line);
                if(split>=0)text.setSpan(new RelativeSizeSpan(.74f),split+1,line.length(),0);
                t.setText(text);
                style(t,i,false);
                return t;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p,v,i,id)->{if(browsing)follow(true);else cover.run();});
        list.setOnScrollListener(new AbsListView.OnScrollListener(){
            public void onScrollStateChanged(AbsListView v,int state){
                if(lyrics==null || !lyrics.timed)return;
                if(state==SCROLL_STATE_TOUCH_SCROLL){
                    removeCallbacks(resume);browsing=true;
                    marker.setVisibility(VISIBLE);a.enter(marker,0,5);
                    select();
                }else if(state==SCROLL_STATE_IDLE && browsing){
                    select();removeCallbacks(resume);postDelayed(resume,4000);
                }
            }
            public void onScroll(AbsListView v,int first,int count,int total){if(browsing)select();}
        });
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        super.onSizeChanged(w,h,ow,oh);
        int inset=Math.max(0,h/2-a.dp(40));
        list.setPadding(0,inset,0,inset);
        post(()->follow(false));
    }
    void bind(Lyrics value){
        removeCallbacks(resume);browsing=false;marker.setVisibility(GONE);
        lyrics=value;playing=-2;focus=-1;
        // Detach the old children immediately. A shorter song can arrive before the next layout.
        list.smoothScrollBy(0,0);
        list.setAdapter(adapter);
    }
    void position(int ms){
        if(lyrics==null || !lyrics.timed)return;
        int next=lyrics.indexAt(ms);
        if(next==playing)return;
        boolean animate=playing>=0 && Math.abs(next-playing)<5;
        playing=next;
        if(!browsing)follow(animate);
    }
    private void style(View t,int index,boolean animate){
        if(index<0 || index>=lyrics.times.size())return;
        boolean active=!lyrics.timed || focus>=0 && lyrics.times.get(index).equals(lyrics.times.get(focus));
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
            int d=Math.abs((row.getTop()+row.getBottom())/2-getHeight()/2);
            if(d<distance){distance=d;best=i;}
        }
        if(best<0)return;
        int index=list.getFirstVisiblePosition()+best;
        if(index>=lyrics.times.size())return;
        highlight(index);
        stamp.setText(MainActivity.time(lyrics.times.get(index)));
        marker.setTranslationY(Math.max(0,Math.min(getHeight()-a.dp(46),list.getChildAt(best).getBottom()-a.dp(23))));
    }
    void follow(boolean animate){
        removeCallbacks(resume);browsing=false;marker.setVisibility(GONE);
        if(lyrics==null || !lyrics.timed)return;
        if(playing<0){highlight(-1);list.setSelection(0);return;}
        highlight(playing);
        // ListView interprets the offset relative to its top padding.
        if(animate && a.motion())list.smoothScrollToPositionFromTop(playing,0,325);
        else list.setSelectionFromTop(playing,0);
    }
    private void commit(){
        if(!browsing || focus<0 || a.player()==null || a.player().lyrics()!=lyrics)return;
        list.smoothScrollBy(0,0);
        int ms=(int)Math.min(Integer.MAX_VALUE,lyrics.times.get(focus));
        a.player().seek(ms);
        if(!a.player().active())a.player().toggle();
        playing=focus;follow(true);
    }
    @Override protected void onDetachedFromWindow(){removeCallbacks(resume);super.onDetachedFromWindow();}
}
