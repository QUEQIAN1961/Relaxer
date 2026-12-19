package io.github.queqian1961.relaxer;

import android.app.Dialog;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import static io.github.queqian1961.relaxer.Tone.*;

/** Filtering changes only the visible rows. Transport and bulk actions use the original part order. */
final class VideoPartsPanel extends BaseAdapter {
    private final MainActivity a;
    private final Track video;
    private final List<Track> parts;
    private List<Track> rows;
    private final ListView list;
    private final ImageButton previous, next;
    private final TextView empty;
    private int current=-2;
    private Runnable close;
    private boolean embedded;
    private EditText query;

    boolean matches(Track track){return track!=null && track.isBili() && video.mid.equals(track.mid);}

    VideoPartsPanel(MainActivity owner, Track video, List<Track> parts){
        a=owner;this.video=video;this.parts=parts;
        rows=parts;
        list=new PressFeedback.Rows(a);
        NativeScrollBars.vertical(a,list,NativeScrollBars.COMPACT);
        list.setDivider(null);list.setSelector(android.R.color.transparent);
        list.setAdapter(this);
        list.setOnItemClickListener((p,v,position,id)->{
            if(position>=0 && position<rows.size() && getItemId(position)==id)play(getItem(position));
        });
        previous=a.icon(R.drawable.previous,"上一P",v->step(-1));
        next=a.icon(R.drawable.next,"下一P",v->step(1));
        empty=a.label("没有匹配的分P，试试标题或P序号",14,MUTED,false);
        empty.setGravity(Gravity.CENTER);
        list.setEmptyView(empty);
    }
    Dialog show(){
        close=a::dismissSheet;
        return a.presentEditor(content(a.sheetContent("选集 · "+parts.size()+" P")),false);
    }
    LinearLayout embed(Runnable back){
        embedded=true;close=back;
        LinearLayout panel=a.column();
        LinearLayout bar=a.row();
        a.add(bar,a.icon(R.drawable.back,"返回视频",v->back.run()),46,44,0);
        TextView title=a.label("选集  ·  "+parts.size()+" P",16,INK,true);
        a.add(bar,title,0,44,1);
        a.add(panel,bar,-1,44,0);a.margin(bar,6,0,10,0);
        a.touchFeedback(bar,16);
        bar.setOnClickListener(v->back.run());
        panel.setOnClickListener(v->back.run());
        list.setOnTouchListener(new View.OnTouchListener(){
            float downX,downY;
            boolean blank;
            final int slop=ViewConfiguration.get(a).getScaledTouchSlop();
            @Override public boolean onTouch(View v,MotionEvent e){
                float x=e.getX(),y=e.getY();
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
                    downX=x;downY=y;blank=list.pointToPosition((int)x,(int)y)==AdapterView.INVALID_POSITION;
                }else if(Math.abs(x-downX)>slop || Math.abs(y-downY)>slop)blank=false;
                if(blank && e.getActionMasked()==MotionEvent.ACTION_UP)back.run();
                return false;
            }
        });
        return content(panel);
    }
    private LinearLayout content(LinearLayout panel){
        LinearLayout bar=a.row(), field=a.row();
        field.setBackground(a.searchField());
        query=new EditText(a);
        query.setHint("搜索标题或P序号");
        query.setTextSize(15);query.setSingleLine();query.setBackground(null);
        query.setPadding(a.dp(14),0,0,0);
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        query.setOnEditorActionListener((v,action,event)->{
            a.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(v.getWindowToken(),0);
            return true;
        });
        a.palette.input(query);
        a.add(field,query,0,46,1);
        ImageButton clear=a.icon(R.drawable.close,"清空分P搜索",v->query.setText(""));
        clear.setVisibility(View.GONE);
        a.add(field,clear,46,46,0);
        a.add(bar,field,0,46,1);
        a.add(bar,previous,46,46,0);a.add(bar,next,46,46,0);
        a.add(panel,bar,-1,48,0);a.margin(bar,14,0,12,4);

        LinearLayout actions=a.row();
        action(actions,"全部播放",()->a.player().playCatalog(parts,parts.get(0),true));
        action(actions,"下一首",()->a.player().enqueueSongs(parts,true));
        action(actions,"加队尾",()->a.player().enqueueSongs(parts,false));
        action(actions,"加歌单",()->a.addToList(parts,video.album.isEmpty()?video.title:video.album));
        a.add(panel,actions,-1,48,0);a.margin(actions,10,0,10,2);
        FrameLayout results=new FrameLayout(a);
        results.addView(list);results.addView(empty);
        if(embedded){
            a.add(panel,results,-1,0,1);
            a.margin(results,10,0,10,0);
            panel.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->
                    actions.setVisibility(rows==parts && b-t>=a.dp(300)?View.VISIBLE:View.GONE));
            empty.setOnClickListener(v->query.setText(""));
        }else a.add(panel,results,-1,Math.min(60*parts.size(),Math.max(60,a.availableDp()-216)),0);
        panel.setFocusableInTouchMode(true);
        panel.requestFocus();
        query.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable text){
                rows=Bilibili.filterParts(parts,text.toString());
                clear.setVisibility(text.length()==0?View.GONE:View.VISIBLE);
                actions.setVisibility(rows==parts && (!embedded || panel.getHeight()>=a.dp(300))?View.VISIBLE:View.GONE);
                notifyDataSetChanged();
                list.setSelection(rows==parts?Math.max(0,current-1):0);
            }
        });
        refresh();
        return panel;
    }
    private void action(LinearLayout row,String label,Runnable perform){
        TextView button=a.label(label,14,ACCENT,true);
        button.setContentDescription("全部分P · "+label);
        button.setGravity(Gravity.CENTER);
        a.buttonBg(button,SELECTED,15);
        a.add(row,button,0,40,1);a.margin(button,3,0,3,0);
        button.setOnClickListener(v->{close.run();if(a.player()!=null)perform.run();});
    }
    void refresh(){
        Track now=a.player()==null?null:a.player().current();
        int index=-1;
        if(now!=null && now.isBili() && now.mid.equals(video.mid)){
            for(int i=0;i<parts.size();i++)if(parts.get(i).id==now.id){index=i;break;}
        }
        if(index==current)return;
        current=index;
        for(ImageButton button:new ImageButton[]{previous,next}){
            button.setVisibility(index<0 || parts.size()==1?View.GONE:View.VISIBLE);
            button.setEnabled(button==previous?index>0:index+1<parts.size());
            button.setAlpha(button.isEnabled()?1f:.32f);
        }
        notifyDataSetChanged();
        if(rows==parts && current>=0)list.setSelection(Math.max(0,current-1));
    }
    private void step(int direction){
        int index=current+direction;
        if(current>=0 && index>=0 && index<parts.size())play(parts.get(index));
    }
    private void play(Track part){
        close.run();
        if(a.player()==null)return;
        Track now=a.player().current();
        if(now!=null && now.id==part.id && now.mediaMid.equals(part.mediaMid)){a.expandCurrent(part);return;}
        List<Track> sequence=new ArrayList<>();
        boolean inserted=false;
        List<Track> context=embedded && matches(now)?a.player().catalogQueue(now):Collections.emptyList();
        for(Track item:context){
            if(item.isBili() && item.mid.equals(video.mid)){
                if(!inserted)sequence.addAll(parts);
                inserted=true;
            }else sequence.add(item);
        }
        if(!inserted)sequence.addAll(parts);
        a.player().playCatalog(sequence,part,true);
    }
    public int getCount(){return rows.size();}
    public Track getItem(int position){return rows.get(position);}
    public long getItemId(int position){return getItem(position).id;}
    public View getView(int position,View recycled,ViewGroup parent){
        Track part=getItem(position);
        LinearLayout row=(LinearLayout)recycled;
        if(row==null){
            row=a.row();row.setPadding(a.dp(14),0,a.dp(4),0);
            TextView name=a.label("",15,INK,true);
            name.setSingleLine(false);name.setMaxLines(2);
            a.add(row,name,0,60,1);
            TextView length=a.label("",12,MUTED,false);
            a.add(row,length,-2,60,0);a.margin(length,6,0,0,0);
            ImageButton more=a.icon(R.drawable.more,"分P操作",v->{if(a.player()!=null)a.options((Track)v.getTag());});
            more.setFocusable(false);a.add(row,more,48,48,0);
        }
        boolean selected=current>=0 && parts.get(current).id==part.id;
        TextView title=(TextView)row.getChildAt(0);
        title.setText(part.title);a.palette.text(title,selected?ACCENT:INK);
        ((TextView)row.getChildAt(1)).setText(MainActivity.time(part.duration));
        row.getChildAt(2).setTag(part);
        // ListView manages isSelected() for keyboard focus, independently of playback.
        if(!Boolean.valueOf(selected).equals(row.getTag())){
            row.setTag(selected);
            a.buttonBg(row,selected?SELECTED:CLEAR,14);
        }
        return row;
    }
}
