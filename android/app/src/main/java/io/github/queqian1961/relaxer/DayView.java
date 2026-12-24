package io.github.queqian1961.relaxer;

import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;
import static io.github.queqian1961.relaxer.Tone.*;

final class DayView extends ScrollView {
    private final MainActivity a;
    private final LinearLayout body;
    private int day,generation;
    private final Runnable poll=()->load(false);
    private final Tone[] colors={ACCENT,MUTED,INK};
    DayView(MainActivity a){
        super(a);this.a=a;body=a.column();addView(body);a.pad(body,14,12);
        setVerticalScrollBarEnabled(false);
    }
    void start(){day=0;scrollTo(0,0);load(true);}
    void load(boolean force){
        removeCallbacks(poll);
        if(a.player()==null || getVisibility()!=VISIBLE)return;
        int ticket=++generation;
        a.player().days(day,data->{
            if(a.isDestroyed() || ticket!=generation || !isShown())return;
            if(force || getScrollY()==0)render(data);
            postDelayed(poll,10000);
        });
    }
    @Override protected void onDetachedFromWindow(){removeCallbacks(poll);super.onDetachedFromWindow();}
    private void render(ListeningDays data){
        body.removeAllViews();
        LocalDate date=LocalDate.now().minusDays(day);
        LinearLayout head=a.row();a.add(body,head,-1,52,0);
        a.add(head,a.label(day==0?"今日播放时长":date.toString(),17,INK,true),0,48,1);
        a.add(head,a.label(ListeningDays.duration(data.totals[day]),22,ACCENT,true),-2,48,0);
        LinearLayout week=a.row();week.setBackground(a.rounded(SOFT,20));a.pad(week,6,8);a.add(body,week,-1,152,0);
        long peak=Math.max(1,Collections.max(Arrays.asList(data.totals[0],data.totals[1],data.totals[2],data.totals[3],data.totals[4],data.totals[5],data.totals[6])));
        for(int i=6;i>=0;i--){
            int offset=i;long value=data.totals[i];
            LinearLayout cell=a.column();cell.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
            a.add(week,cell,0,-1,1);
            TextView amount=a.label(value==0?"—":value<60000?value/1000+"s":value/60000+"m",10,INK,false);
            a.add(cell,amount,-2,22,0);
            View bar=new View(a);bar.setBackground(a.rounded(i==day?ACCENT:MUTED,8));bar.setAlpha(i==day?1:.45f);
            a.add(cell,bar,16,(int)(value*78/peak)+4,0);
            LocalDate d=LocalDate.now().minusDays(i);
            a.add(cell,a.label(i==0?"今天":d.getMonthValue()+"/"+d.getDayOfMonth(),12,i==day?ACCENT:MUTED,i==day),-2,28,0);
            a.touchFeedback(cell,14);cell.setOnClickListener(v->{day=offset;load(true);});
        }
        if(data.songs.isEmpty())a.add(body,a.label("当天暂无时长记录",15,MUTED,false),-1,68,0);
        else {section("歌单",data.lists);section("歌曲",data.songs);}
    }
    private void section(String title,List<ListeningDays.Entry> rows){
        a.add(body,a.label(title,19,INK,true),-1,58,0);
        long max=Math.max(1,rows.get(0).ms);
        for(int i=0;i<rows.size();i++){
            ListeningDays.Entry entry=rows.get(i);
            LinearLayout line=a.row();a.add(body,line,-1,38,0);
            TextView name=a.label("",14,INK,true);name.setText(entry.name);a.add(line,name,0,36,1);
            a.add(line,a.label("  "+ListeningDays.duration(entry.ms),13,MUTED,false),-2,36,0);
            LinearLayout rail=a.row();rail.setBackground(a.rounded(SOFT,4));rail.setWeightSum(1);a.add(body,rail,-1,7,0);
            View bar=new View(a);bar.setBackground(a.rounded(colors[i%colors.length],4));
            a.add(rail,bar,0,7,Math.max(.008f,(float)entry.ms/max));a.margin(rail,0,0,0,10);
        }
    }
}
