package io.github.queqian1961.relaxer;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;
import static io.github.queqian1961.relaxer.MainActivity.*;

/** A single local date, a bilingual line, and two independently refreshed listening choices. */
final class DailyHome extends ScrollView {
    private static final int FILL=-1,WRAP=-2;
    private final MainActivity a;
    private final TextView date,weekday,zh,en,songAction,listAction,songHint,listHint,source;
    private final LinearLayout songRows,cards;
    private final HorizontalScrollView rail;
    private final View play;
    private final ImageView landscape;
    private LocalDate day;
    private int songBatch,listBatch;
    private long lastDateCheck;
    private boolean requestedSongs,requestedLists,loadingSongs,loadingLists;
    private List<Track> online=Collections.emptyList(),mix=Collections.emptyList();
    private List<CloudMusic.Playlist> albums=Collections.emptyList();
    private final List<Playlist> personal=new ArrayList<>();
    private boolean internet;

    DailyHome(MainActivity owner,Bundle state){
        super(owner);a=owner;
        setVerticalScrollBarEnabled(false);setFillViewport(true);
        LinearLayout content=a.column();addView(content,new ScrollView.LayoutParams(FILL,WRAP));
        boolean split=a.landscape() && getResources().getConfiguration().screenWidthDp>=660;
        LinearLayout left=a.column(),right=a.column();
        if(split){
            LinearLayout columns=a.row();columns.setGravity(Gravity.TOP);
            a.add(content,columns,FILL,WRAP,0);
            a.add(columns,left,0,WRAP,1);a.add(columns,right,0,WRAP,1);
        }else{a.add(content,left,FILL,WRAP,0);a.add(content,right,FILL,WRAP,0);}
        content.setPadding(0,0,0,a.dp(16));
        FrameLayout page=new FrameLayout(a);
        page.setBackground(a.rounded(SOFT,24));page.setClipToOutline(true);
        a.add(left,page,FILL,WRAP,0);a.margin(page,16,5,16,6);
        landscape=new ImageView(a);landscape.setScaleType(ImageView.ScaleType.FIT_XY);
        landscape.setImageDrawable(new MusicArtwork(MusicArtwork.PANORAMA,0));
        page.addView(landscape,new FrameLayout.LayoutParams(FILL,FILL));
        LinearLayout story=a.column();
        boolean compact=getResources().getConfiguration().screenWidthDp<360
                || getResources().getConfiguration().screenHeightDp<600;
        story.setPadding(a.dp(compact?16:20),a.dp(compact?9:14),a.dp(16),a.dp(compact?14:20));
        story.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00170d25,0x10170d25,0xc5141020}));
        LinearLayout stamp=a.row();
        date=a.label("",48,Color.WHITE,true);date.setIncludeFontPadding(false);
        a.add(stamp,date,WRAP,61,0);
        weekday=a.label("",14,0xffffeaf1,true);weekday.setSingleLine(false);weekday.setMaxLines(2);
        weekday.setLineSpacing(a.dp(2),1);
        a.add(stamp,weekday,0,FILL,1);a.margin(weekday,12,0,0,0);
        a.add(story,stamp,FILL,61,0);
        zh=a.label("",compact?15:18,Color.WHITE,true);zh.setSingleLine(false);
        en=a.label("",13,0xfff4dce9,false);en.setSingleLine(false);en.setLineSpacing(a.dp(2),1);
        a.add(story,zh,FILL,WRAP,0);a.margin(zh,0,compact?12:23,0,0);
        a.add(story,en,FILL,WRAP,0);a.margin(en,0,5,0,0);
        page.addView(story,new FrameLayout.LayoutParams(FILL,WRAP));
        day=LocalDate.now();
        if(state!=null && state.getLong("day")==day.toEpochDay()){
            songBatch=state.getInt("songBatch");listBatch=state.getInt("listBatch");
        }
        bindDate();
        LinearLayout heading=section(right,"今日随听");
        play=a.icon(R.drawable.play,"播放今日随听",v->startMix());
        ((ImageButton)play).setColorFilter(RED);
        a.add(heading,play,46,48,0);
        source=a.label("",12,MUTED,false);
        a.add(heading,source,0,FILL,1);
        songRows=a.column();
        songAction=change(heading,()->{
            if(mix.isEmpty()){requestedSongs=false;bind();return;}
            a.catalog().cancelSelection();songBatch++;bindSongs();a.enter(songRows,0,10);
        });
        a.add(right,songRows,FILL,WRAP,0);
        songHint=hint(right,()->{
            if(!internet || loadingSongs)a.importMusic();
            else{requestedSongs=false;bind();}
        });
        LinearLayout collections=split?left:right;
        LinearLayout heading2=section(collections,"推荐歌单");
        a.add(heading2,new View(a),0,1,1);
        rail=new HorizontalScrollView(a);rail.setHorizontalScrollBarEnabled(false);
        cards=a.row();cards.setPadding(a.dp(16),0,a.dp(6),0);
        listAction=change(heading2,()->{
            listBatch++;bindLists();rail.scrollTo(0,0);a.enter(cards,18,0);
        });
        rail.addView(cards);
        a.add(collections,rail,FILL,WRAP,0);
        listHint=hint(collections,()->{
            if(!internet)a.openPlaylists();
            else{requestedLists=false;bind();}
        });
    }
    void save(Bundle state){
        state.putLong("day",day.toEpochDay());state.putInt("songBatch",songBatch);state.putInt("listBatch",listBatch);
    }
    private LinearLayout section(LinearLayout parent,String text){
        LinearLayout row=a.row();
        row.setPadding(a.dp(18),0,a.dp(12),0);
        a.add(row,a.label(text,19,INK,true),WRAP,FILL,0);
        a.add(parent,row,FILL,53,0);
        return row;
    }
    private TextView change(LinearLayout row,Runnable action){
        TextView button=a.label("换一批",13,MUTED,true);
        android.graphics.drawable.Drawable icon=a.getDrawable(R.drawable.refresh).mutate();
        icon.setBounds(0,0,a.dp(16),a.dp(16));icon.setTint(MUTED);
        button.setCompoundDrawables(icon,null,null,null);button.setCompoundDrawablePadding(a.dp(5));
        a.buttonBg(button,0,18);a.pad(button,7,0);
        button.setOnClickListener(v->{a.bounce(v);action.run();});
        a.add(row,button,WRAP,44,0);return button;
    }
    private TextView hint(LinearLayout parent,Runnable cb){
        TextView view=a.label("",14,MUTED,false);view.setGravity(Gravity.CENTER);
        view.setSingleLine(false);a.buttonBg(view,SOFT,18);
        view.setOnClickListener(v->cb.run());
        a.add(parent,view,FILL,74,0);a.margin(view,16,0,16,8);return view;
    }
    private void bindDate(){
        date.setText(String.format(Locale.ROOT,"%02d",day.getDayOfMonth()));
        weekday.setText(day.getYear()+"年"+day.getMonthValue()+"月\n星期"+"一二三四五六日".charAt(day.getDayOfWeek().getValue()-1));
        String[] line=DailyMusic.line(day);
        zh.setText(line[0]);en.setText(line[1]);
    }
    void tick(){
        long elapsed=android.os.SystemClock.elapsedRealtime();
        if(elapsed-lastDateCheck<1000)return;
        lastDateCheck=elapsed;
        LocalDate now=LocalDate.now();
        if(!now.equals(day)){
            day=now;bindDate();songBatch=listBatch=0;
            requestedSongs=requestedLists=false;
            bind();
        }
    }
    void bind(){
        PlayerService p=a.player();if(p==null || !p.ready())return;
        internet=a.getSharedPreferences("sound",0).getBoolean("recommend",true);
        personal.clear();
        for(Playlist pl:p.playlists())if(!pl.ids.isEmpty())personal.add(pl);
        Playlist liked=p.playlist(Playlist.FAVORITES);
        if(!liked.ids.isEmpty())personal.add(liked);
        boolean needSongs=internet && p.library().isEmpty() && !requestedSongs && !loadingSongs;
        boolean needLists=internet && personal.size()<3 && !requestedLists && !loadingLists;
        if(needSongs)requestedSongs=loadingSongs=true;
        if(needLists)requestedLists=loadingLists=true;
        if(needSongs || needLists)a.catalog().requestHome(needSongs,needLists,this);
        bindSongs();bindLists();
    }
    void resetOnline(){
        requestedSongs=requestedLists=loadingSongs=loadingLists=false;
        online=Collections.emptyList();albums=Collections.emptyList();
        rail.scrollTo(0,0);
    }
    void onlineSongs(List<Track> result){
        loadingSongs=false;online=result;
        if(a.homeShowing())bindSongs();
    }
    void onlineLists(List<CloudMusic.Playlist> result){
        loadingLists=false;albums=result;
        if(a.homeShowing())bindLists();
    }
    private void bindSongs(){
        PlayerService p=a.player();if(p==null || !p.ready())return;
        boolean useCloud=p.library().isEmpty() && internet;
        Collection<Track> pool=useCloud?online:p.library();
        mix=DailyMusic.sample(pool,day,songBatch,3);
        source.setText(useCloud?a.platform().title:"");
        play.setVisibility(mix.isEmpty()?GONE:VISIBLE);
        songAction.setVisibility(pool.size()>1?VISIBLE:GONE);
        songHint.setVisibility(mix.isEmpty()?VISIBLE:GONE);
        songHint.setText(!internet?"导入本地音乐，开启今日随听":loadingSongs?"正在寻找歌曲…":"暂时没有在线推荐，轻点重试");
        for(int i=0;i<mix.size();i++){
            MainActivity.SongRow row;
            if(i==songRows.getChildCount()){
                row=a.new SongRow();a.add(songRows,row,FILL,WRAP,0);
                a.buttonBg(row,0,12);
                row.setOnClickListener(v->listen((Track)v.getTag()));
                row.setOnLongClickListener(v->{a.options((Track)v.getTag());return true;});
            }else row=(MainActivity.SongRow)songRows.getChildAt(i);
            Track track=mix.get(i);row.setTag(track);row.bind(track);
        }
        if(songRows.getChildCount()>mix.size())songRows.removeViews(mix.size(),songRows.getChildCount()-mix.size());
    }
    private void listen(Track t){
        PlayerService p=a.player();if(p==null)return;
        if(t.cloudId!=0){a.catalog().play(t,mix);return;}
        List<Long> ids=new ArrayList<>();for(Track item:mix)ids.add(item.id);
        p.play(ids,t.id);
    }
    private void startMix(){
        if(mix.isEmpty() || a.player()==null)return;
        if(mix.get(0).cloudId!=0){a.catalog().playFirstAvailable(mix);return;}
        List<Long> ids=new ArrayList<>();for(Track item:mix)ids.add(item.id);
        a.player().playAll(ids);
    }
    private void bindLists(){
        if(a.player()==null)return;
        List<Playlist> chosen=DailyMusic.sample(personal,day,listBatch,4);
        List<CloudMusic.Playlist> cloud=internet && chosen.size()<3?
                DailyMusic.sample(albums,day,listBatch,4-chosen.size()):Collections.emptyList();
        int n=chosen.size()+cloud.size();
        listAction.setVisibility(n>1?VISIBLE:GONE);
        listHint.setVisibility(n==0?VISIBLE:GONE);
        listHint.setText(!internet?"新建歌单或收藏歌曲，丰富你的每日推荐":loadingLists?"正在寻找歌单…":"暂时没有在线歌单，轻点重试");
        rail.setVisibility(n==0?GONE:VISIBLE);
        for(int i=0;i<n;i++){
            Card c;
            if(i==cards.getChildCount()){
                c=new Card();a.add(cards,c,c.width,WRAP,0);a.margin(c,0,0,12,0);
            }else c=(Card)cards.getChildAt(i);
            if(i<chosen.size())c.showLocal(chosen.get(i));else c.showCloud(cloud.get(i-chosen.size()));
        }
        if(cards.getChildCount()>n)cards.removeViews(n,cards.getChildCount()-n);
    }
    private final class Card extends LinearLayout{
        final int width=Math.min(150,Math.max(108,Math.round((getResources().getConfiguration().screenWidthDp-58)/3f)));
        final ImageView art=a.image(16);
        final TextView name=a.label("",14,INK,true), origin=a.label("",12,MUTED,false);
        Card(){
            super(a);setOrientation(VERTICAL);
            a.add(this,art,FILL,width,0);a.add(this,name,FILL,24,0);a.margin(name,0,6,0,0);
            a.add(this,origin,FILL,19,0);
        }
        private void clearStyle(){
            art.clearColorFilter();a.pad(art,0,0);art.setBackground(a.rounded(SOFT,16));
        }
        void showLocal(Playlist p){
            Track first=a.player().local(p.ids.get(0));
            clearStyle();
            if(p.id==Playlist.FAVORITES){
                GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                        new int[]{0xffb44c73,0xff742d56,0xff3e284d});
                bg.setCornerRadius(a.dp(16));art.setBackground(bg);
                art.setTag(null);art.setImageResource(R.drawable.heart);
                art.setColorFilter(0xffffcddd);a.pad(art,width/4,width/4);
            }else if(first!=null)a.thumbnail(art,first);
            name.setText(p.name);origin.setText("本地 · "+p.ids.size()+"首");
            setOnClickListener(v->a.openList(p.id,true));
        }
        void showCloud(CloudMusic.Playlist p){
            clearStyle();
            a.catalog().artwork(art,p.cover,p.name);
            name.setText(p.name);origin.setText(p.platform.title);
            setOnClickListener(v->a.openCollection(p));
        }
    }
}
