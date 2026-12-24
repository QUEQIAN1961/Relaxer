package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;
import static io.github.queqian1961.relaxer.MainActivity.*;

/** A single local date, a bilingual line, and two independently refreshed listening choices. */
final class DailyHome extends PressFeedback.Scroll {
    private static final int FILL=-1,WRAP=-2;
    private static final int START=0, STORY=1, SONGS=2, PICKS=3, RECENT=4;
    private static final class Viewport {
        final int section,offset;
        Viewport(int section,int offset){this.section=section;this.offset=offset;}
    }
    private final View[] sections=new View[5];
    private final int[] lastSectionTops={0,-1,-1,-1,-1};
    private Viewport pendingViewport;
    private final MainActivity a;
    private final TextView date,weekday,zh,en,songAction,listAction,songHint,listHint,source;
    private final LinearLayout songRows,cards;
    private final LinearLayout[] lanes;
    private LinearLayout recent,recentCards;
    private long recentVersion=-1;
    private final HorizontalScrollView rail;
    private final int picksBleed;
    int picksBleedPx(){return picksBleed;}
    private final View play,selectSongs;
    private final int songSlots,landscapeCardWidth;
    private final ImageView landscape;
    private final TextView daily;
    private List<Track> recommendations=Collections.emptyList();
    private LocalDate day;
    private int songBatch,listBatch;
    private long lastDateCheck;
    private final HomeLoad dailyLoad=new HomeLoad(),songLoad=new HomeLoad(),listLoad=new HomeLoad();
    private List<Track> online=Collections.emptyList(),mix=Collections.emptyList();
    private List<CloudMusic.Playlist> albums=Collections.emptyList();
    private final List<Playlist> personal=new ArrayList<>();
    private boolean internet;
    private boolean connected=true;
    private ConnectivityManager.NetworkCallback network;
    private boolean bili(){return a.platform()==MusicPlatform.BILIBILI;}
    private boolean wantsDaily(){
        return a.platform().additional() || !bili() && MusicAccount.saved(a.platform());
    }
    void start(android.os.Handler handler){
        ConnectivityManager manager=a.getSystemService(ConnectivityManager.class);
        if(manager==null)return;
        network=new ConnectivityManager.NetworkCallback(){
            @Override public void onAvailable(Network n){
                if(network!=this)return;
                connected=true;
                dailyLoad.reconnect();songLoad.reconnect();listLoad.reconnect();
                if(a.homeShowing() && isShown() && internet &&
                        (songLoad.pending() || listLoad.pending() || wantsDaily() && dailyLoad.pending()))bind();
            }
            @Override public void onLost(Network n){
                if(network==this)connected=false;
            }
        };
        try{
            connected=manager.getActiveNetwork()!=null;
            manager.registerDefaultNetworkCallback(network,handler);
        }catch(RuntimeException unavailable){
            network=null;connected=true; // Timed retries still work without a callback.
        }
    }
    void stop(){
        ConnectivityManager.NetworkCallback old=network;
        network=null;
        if(old!=null)a.getSystemService(ConnectivityManager.class).unregisterNetworkCallback(old);
    }
    private void requestDue(){
        if(!internet || !connected || a.player()==null || !a.player().ready())return;
        if(!songLoad.pending() && !listLoad.pending() && !dailyLoad.pending())return;
        long now=SystemClock.elapsedRealtime();
        boolean personal=wantsDaily();
        if(!personal)dailyLoad.success();
        boolean needDaily=personal && dailyLoad.begin(now);
        // The public mix may fill the page while the personal feed recovers.
        boolean needSongs=(!personal || dailyLoad.failed) && songLoad.begin(now);
        boolean needLists=listLoad.begin(now);
        if(!needDaily && !needSongs && !needLists)return;
        if(needSongs && bili() && online.isEmpty())online=Bilibili.recentVideos();
        a.catalog().requestHome(needDaily,needSongs,needLists,this);
    }
    private void failed(HomeLoad load,Exception error){
        if(load==songLoad && !recommendations.isEmpty())return;
        load.failure(SystemClock.elapsedRealtime(),MusicHttp.transientHomeFailure(error));
        if(a.homeShowing()){
            if(load==dailyLoad && isShown())requestDue();
            if(load==listLoad)bindLists();else bindSongs();
        }
    }
    void songsFailed(boolean personal,Exception error){failed(personal?dailyLoad:songLoad,error);}
    void listsFailed(Exception error){failed(listLoad,error);}
    private void retrySongs(){
        if(!dailyLoad.loading && wantsDaily())dailyLoad.reset();
        if(!songLoad.loading && online.isEmpty())songLoad.reset();
        bind();
    }

    DailyHome(MainActivity owner,Bundle state){
        super(owner);a=owner;
        NativeScrollBars.vertical(a,this,NativeScrollBars.PRIMARY);setFillViewport(true);
        LinearLayout content=a.column();addView(content,new ScrollView.LayoutParams(FILL,WRAP));
        int width=getResources().getConfiguration().screenWidthDp;
        boolean split=!a.tablet()&&a.landscape() && width>=620;
        boolean paired=a.sideRail()&&a.twinPane();
        picksBleed=paired?a.dp(a.gutter()):0;
        lanes=new LinearLayout[a.tablet()&&a.contentWidth()>=680?2:1];
        int rows=4;
        if(a.tablet()&&!a.landscape()){
            int h=getResources().getConfiguration().screenHeightDp;
            rows=Math.max(4,Math.min(10,(h-948)/64));
        }
        songSlots=a.tablet()?lanes.length*rows:split?5:3;
        landscapeCardWidth=a.tablet()?Math.max(128,Math.min(176,(int)((a.contentWidth()*(paired?.58:1)-40)/(paired?3.35:4.25)))):a.landscape()?Math.min(114,Math.max(104,Math.round(((split?width/2:width)-58)/3f))):0;
        LinearLayout left=a.column(),right=a.column();
        LinearLayout picks=a.column();
        if(a.tablet()){
            LinearLayout lead=paired?a.row():content;
            if(paired){
                lead.setGravity(Gravity.TOP);
                a.add(content,lead,FILL,WRAP,0);
                // Extend just the real horizontal viewport through the tablet gutter.
                // The base width below puts the extra pixels on the right, not into the split weights.
                ((LinearLayout.LayoutParams)lead.getLayoutParams()).rightMargin=-picksBleed;
                content.setClipToPadding(false);
            }
            a.add(lead,left,paired?0:FILL,WRAP,paired?42:0);
            a.add(lead,picks,paired?0:FILL,WRAP,paired?58:0);
            if(paired)((LinearLayout.LayoutParams)picks.getLayoutParams()).width=picksBleed;
            a.add(content,right,FILL,WRAP,0);
        }else if(split){
            LinearLayout columns=a.row();columns.setGravity(Gravity.TOP);
            a.add(content,columns,FILL,WRAP,0);
            a.add(columns,left,0,WRAP,1);a.add(columns,right,0,WRAP,1);
        }else{a.add(content,left,FILL,WRAP,0);a.add(content,right,FILL,WRAP,0);}
        content.setPadding(0,0,picksBleed,a.dp(16));
        LinearLayout story=a.column();
        landscape=new ImageView(a);
        landscape.setScaleType(ImageView.ScaleType.CENTER_CROP);
        FrameLayout page=new FrameLayout(a){
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                // A MATCH_PARENT cover can otherwise expand a wrap-content card to the bitmap height.
                measureChild(story,widthSpec,heightSpec);
                int width=story.getMeasuredWidth(),height=story.getMeasuredHeight();
                landscape.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
                setMeasuredDimension(width,height);
            }
        };
        page.setBackground(a.rounded(SOFT,24));page.setClipToOutline(true);
        a.add(left,page,FILL,WRAP,0);a.margin(page,16,5,16,6);
        sections[STORY]=page;
        landscape.setImageDrawable(MusicArtwork.panorama(a.palette,0));
        page.addView(landscape,new FrameLayout.LayoutParams(FILL,FILL));
        boolean compact=getResources().getConfiguration().screenWidthDp<360
                || getResources().getConfiguration().screenHeightDp<600;
        story.setPadding(a.dp(compact?16:20),a.dp(compact?9:14),a.dp(16),a.dp(compact?14:20));
        story.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x85121824,0x55141b23,0xbb10121c}));
        LinearLayout stamp=a.row();
        date=a.label("",48,WHITE,true);date.setIncludeFontPadding(false);
        a.add(stamp,date,WRAP,61,0);
        weekday=a.label("",14,WHITE,true);weekday.setSingleLine(false);weekday.setMaxLines(2);
        weekday.setLineSpacing(a.dp(2),1);
        a.add(stamp,weekday,0,FILL,1);a.margin(weekday,12,0,0,0);
        daily=a.label("每日推荐  ›",14,WHITE,true);
        daily.setGravity(Gravity.CENTER);
        SmoothShape badge=new SmoothShape();badge.setCornerRadius(a.dp(18));badge.setColor(0x55131828);
        daily.setBackground(badge);a.add(stamp,daily,100,35,0);
        a.touchFeedback(page,24);
        page.setOnClickListener(v->{
            if(!internet){a.notice("可在设置中开启首页在线推荐");return;}
            if(a.platform()==MusicPlatform.BILIBILI){a.openDiscover();return;}
            if(!a.platform().additional() && !MusicAccount.saved(a.platform())){a.platforms().show();return;}
            if(dailyLoad.loading){a.notice("正在读取每日推荐…");return;}
            if(recommendations.isEmpty()){retrySongs();a.notice("正在重新获取每日推荐");return;}
            a.catalog().daily(recommendations);
        });
        a.add(story,stamp,FILL,61,0);
        zh=a.label("",a.tablet()?20:compact?15:18,WHITE,true);zh.setSingleLine(false);
        en=a.label("",a.tablet()?15:13,WHITE,false);en.setSingleLine(false);en.setLineSpacing(a.dp(2),1);
        a.add(story,zh,FILL,WRAP,0);a.margin(zh,0,a.tablet()?42:compact?8:23,0,0);
        if(a.tablet()){
            story.setMinimumHeight(a.dp(paired?landscapeCardWidth+91:200));
            story.setGravity(Gravity.CENTER_VERTICAL);
            story.setPadding(a.dp(24),a.dp(18),a.dp(22),a.dp(18));
        }
        a.add(story,en,FILL,WRAP,0);a.margin(en,0,5,0,0);
        page.addView(story,new FrameLayout.LayoutParams(FILL,WRAP));
        day=LocalDate.now();
        if(state!=null && state.getLong("day")==day.toEpochDay()){
            songBatch=state.getInt("songBatch");listBatch=state.getInt("listBatch");
        }
        bindDate();
        LinearLayout heading=section(right,"今日随听");
        sections[SONGS]=heading;
        play=a.icon(R.drawable.play,"播放今日随听",v->startMix());
        a.palette.icon((ImageButton)play,ACCENT);
        a.add(heading,play,46,48,0);
        source=a.label("",12,MUTED,false);
        FrameLayout spacer=new FrameLayout(a);
        spacer.addView(source,new FrameLayout.LayoutParams(FILL,FILL));
        a.add(heading,spacer,0,FILL,1);
        if(lanes.length==1)songRows=lanes[0]=a.column();
        else{
            songRows=a.row();songRows.setGravity(Gravity.TOP);
            for(int n=0;n<lanes.length;n++)a.add(songRows,lanes[n]=a.column(),0,WRAP,1);
        }
        selectSongs=a.icon(R.drawable.more,"今日随听操作",v->a.songListOptions(mix,"今日随听",()->startSelection(null)));
        a.add(heading,selectSongs,44,44,0);
        songAction=change(heading,()->{
            if(mix.isEmpty()){retrySongs();return;}
            a.catalog().cancelSelection();songBatch++;bindSongs();a.enter(songRows,28,0);
        });
        a.add(right,songRows,FILL,WRAP,0);
        songHint=hint(right,()->{
            if(!internet)a.importMusic();
            else if(!songLoad.loading)retrySongs();
        });
        LinearLayout collections=a.tablet()?picks:split?left:right;
        LinearLayout heading2=section(collections,"推荐歌单");
        sections[PICKS]=heading2;
        if(paired)((LinearLayout.LayoutParams)heading2.getLayoutParams()).rightMargin=picksBleed;
        a.add(heading2,new View(a),0,1,1);
        rail=new PressFeedback.Horizontal(a);
        cards=a.row();cards.setPadding(a.dp(16),0,a.dp(6),0);
        listAction=change(heading2,()->{
            listBatch++;bindLists();rail.scrollTo(0,0);a.enter(cards,18,0);
        });
        rail.addView(cards);
        a.add(collections,rail,FILL,WRAP,0);
        listHint=hint(collections,()->{
            if(!internet)a.openPlaylists();
            else if(bili() && !MusicAccount.saved(a.platform()))a.platforms().show();
            else if(!listLoad.loading){listLoad.reset();bind();}
        });
        if(paired)((LinearLayout.LayoutParams)listHint.getLayoutParams()).rightMargin+=picksBleed;
        if(!a.landscape()||a.tablet()){
            recent=a.column();a.add(content,recent,FILL,WRAP,0);
            sections[RECENT]=recent;
            LinearLayout title=section(recent,"最近播放");
            a.add(title,new View(a),0,1,1);
            TextView more=a.label("查看全部  ›",14,ACCENT,true);
            a.pad(more,8,0);more.setOnClickListener(v->a.showHistory());a.touchFeedback(more,12);
            a.add(title,more,WRAP,46,0);
            HorizontalScrollView history=new PressFeedback.Horizontal(a);
            recentCards=a.row();a.pad(recentCards,16,0);history.addView(recentCards);
            a.add(recent,history,FILL,WRAP,0);
        }
        if(state!=null && a.platform().name().equals(state.getString("homeViewportPlatform"))){
            int section=state.getInt("homeViewportSection",START);
            float offset=state.getFloat("homeViewportOffsetDp",0);
            if(section>=START && section<=RECENT && Float.isFinite(offset) && offset>=0)
                pendingViewport=new Viewport(section,Math.round(offset*getResources().getDisplayMetrics().density));
        }
    }
    void resetViewport(){
        // A zero-velocity fling still schedules a native scroll offset that can
        // overwrite this reset on the next frame. Apply top directly and retain
        // it through the next layout in case closing another layer moves focus.
        pendingViewport=new Viewport(START,0);
        scrollTo(0,0);
        requestLayout();
    }
    private Viewport currentViewport(){
        int y=getScrollY(),section=START,top=0;
        for(int i=1;i<lastSectionTops.length;i++){
            int start=lastSectionTops[i];
            // Prefer the last section starting above the viewport, but keep a
            // stable primary section when a two-column layout gives both the same top.
            if(start>=0 && start<=y && (start>top || section==START)){section=i;top=start;}
        }
        return new Viewport(section,Math.max(0,y-top));
    }
    private int sectionTop(View view){
        int y=0;
        for(View node=view;node!=this;){
            if(node==null || node.getVisibility()!=VISIBLE || node.getHeight()==0
                    || !(node.getParent() instanceof View))return -1;
            y+=node.getTop();
            node=(View)node.getParent();
        }
        return y;
    }
    @Override protected void onLayout(boolean changed,int left,int top,int right,int bottom){
        // Capture coordinates from the preceding layout since children may have just
        // become GONE or changed their height. Correct after layout, before display.
        Viewport previous=pendingViewport!=null?pendingViewport:currentViewport();
        super.onLayout(changed,left,top,right,bottom);
        for(int i=1;i<sections.length;i++)lastSectionTops[i]=sectionTop(sections[i]);
        int target=lastSectionTops[previous.section];
        if(target<0){
            // Recent playback is absent in compact landscape, or temporarily
            // missing until the service attaches. Show the nearest available section.
            for(int i=1;i<previous.section;i++)target=Math.max(target,lastSectionTops[i]);
            scrollTo(0,Math.max(0,target));
            pendingViewport=previous; // Restore if this section reappears after loading or rotation.
            return;
        }
        int maxOffset=previous.offset;
        for(int mark:lastSectionTops)if(mark>target)maxOffset=Math.min(maxOffset,mark-target-1);
        int y=target+maxOffset;
        scrollTo(0,y);
        // Do not lose an anchor just because a placeholder or an IME leaves the
        // current viewport with less room to scroll. User scroll always wins.
        pendingViewport=getScrollY()!=y||maxOffset!=previous.offset||currentViewport().section!=previous.section?previous:null;
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent event){
        boolean intercepted=super.onInterceptTouchEvent(event);
        if(intercepted && event.getActionMasked()==MotionEvent.ACTION_MOVE)pendingViewport=null;
        return intercepted;
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        if(event.getActionMasked()==MotionEvent.ACTION_MOVE)pendingViewport=null;
        return super.onTouchEvent(event);
    }
    @Override public boolean onGenericMotionEvent(MotionEvent event){
        if(event.getActionMasked()==MotionEvent.ACTION_SCROLL)pendingViewport=null;
        return super.onGenericMotionEvent(event);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        if(event.getAction()==KeyEvent.ACTION_DOWN){
            switch(event.getKeyCode()){
                case KeyEvent.KEYCODE_DPAD_UP:case KeyEvent.KEYCODE_DPAD_DOWN:
                case KeyEvent.KEYCODE_PAGE_UP:case KeyEvent.KEYCODE_PAGE_DOWN:
                case KeyEvent.KEYCODE_MOVE_HOME:case KeyEvent.KEYCODE_MOVE_END:
                    pendingViewport=null;break;
            }
        }
        return super.dispatchKeyEvent(event);
    }
    private void bindHistory(PlayerService player){
        if(recent==null||recentVersion==player.libraryVersion)return;
        recentVersion=player.libraryVersion;
        recentCards.removeAllViews();
        for(Track track:player.history()){
            LinearLayout card=a.column();a.touchFeedback(card,14);
            int size=Math.min(156,Math.max(114,(a.contentWidth()-32)/6-14));
            ImageView cover=a.image(14);a.thumbnail(cover,track);a.add(card,cover,size,size,0);
            TextView title=a.label(track.title,15,INK,true);
            a.add(card,title,FILL,26,0);a.margin(title,0,5,0,0);
            a.add(card,a.label(track.artist,13,MUTED,false),FILL,21,0);
            card.setOnClickListener(v->{
                if(a.expandCurrent(track))return;
                List<Long> ids=new ArrayList<>();
                for(Track t:player.history())ids.add(t.id);
                player.play(ids,track.id);
            });
            a.add(recentCards,card,size,WRAP,0);a.margin(card,0,0,14,0);
            if(recentCards.getChildCount()==12)break;
        }
        recent.setVisibility(recentCards.getChildCount()==0?GONE:VISIBLE);
    }
    void save(Bundle state){
        state.putLong("day",day.toEpochDay());state.putInt("songBatch",songBatch);state.putInt("listBatch",listBatch);
        Viewport viewport=pendingViewport!=null?pendingViewport:currentViewport();
        state.putString("homeViewportPlatform",a.platform().name());
        state.putInt("homeViewportSection",viewport.section);
        state.putFloat("homeViewportOffsetDp",viewport.offset/getResources().getDisplayMetrics().density);
    }
    private LinearLayout section(LinearLayout parent,String text){
        LinearLayout row=a.row();
        row.setPadding(a.dp(18),0,a.dp(12),0);
        a.add(row,a.label(text,a.tablet()?22:19,INK,true),WRAP,FILL,0);
        a.add(parent,row,FILL,!a.tablet()&&a.landscape()?46:53,0);
        return row;
    }
    private TextView change(LinearLayout row,Runnable action){
        TextView button=a.label("换一批",13,MUTED,true);
        android.graphics.drawable.Drawable icon=a.getDrawable(R.drawable.refresh).mutate();
        icon.setBounds(0,0,a.dp(16),a.dp(16));a.palette.tint(icon,MUTED);
        button.setCompoundDrawables(icon,null,null,null);button.setCompoundDrawablePadding(a.dp(5));
        a.buttonBg(button,CLEAR,18);a.pad(button,7,0);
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
        int hour=java.time.LocalTime.now().getHour();
        String greeting=hour<5?"夜深了":hour<11?"早上好":hour<14?"中午好":hour<18?"下午好":"晚上好";
        if(!UiText.locale.getLanguage().equals("zh"))weekday.setText(day.format(java.time.format.DateTimeFormatter.ofPattern("EEEE\nMMMM yyyy",UiText.locale)));
        else weekday.setText(greeting+" · 星期"+"一二三四五六日".charAt(day.getDayOfWeek().getValue()-1)+"\n"+day.getYear()+"年"+day.getMonthValue()+"月");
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
            a.catalog().cancelHome();
            resetOnline();
            bind();
        }else if(isShown() && a.ambientForeground())requestDue();
    }
    void bind(){
        PlayerService p=a.player();if(p==null || !p.ready())return;
        internet=a.getSharedPreferences("sound",0).getBoolean("recommend",true);
        personal.clear();
        for(Playlist pl:p.playlists())if(!pl.ids.isEmpty())personal.add(pl);
        Playlist liked=p.playlist(Playlist.FAVORITES);
        if(!liked.ids.isEmpty())personal.add(liked);
        requestDue();
        bindHistory(p);bindSongs();bindLists();
    }
    void resetOnline(){
        dailyLoad.reset();songLoad.reset();listLoad.reset();
        recommendations=Collections.emptyList();
        landscape.setTag(null);landscape.setImageDrawable(MusicArtwork.panorama(a.palette,0));
        online=Collections.emptyList();albums=Collections.emptyList();
        rail.scrollTo(0,0);
    }
    void onlineSongs(List<Track> result,boolean personal){
        if(!recommendations.isEmpty())return;
        if(result.isEmpty()){songsFailed(personal,new java.io.IOException("Empty recommendations"));return;}
        if(personal)dailyLoad.success();
        songLoad.success();online=result;
        recommendations=personal?result:Collections.emptyList();
        if(!recommendations.isEmpty()){
            Track first=result.get(0);
            if(!first.artworkUrl.isEmpty())a.catalog().artwork(landscape,first.artworkUrl,first.title,768);
        }
        if(a.homeShowing())bindSongs();
    }
    void onlineLists(List<CloudMusic.Playlist> result){
        // An account can legitimately own no folders or playlists.
        if(result.isEmpty() && !bili() && !(a.platform()==MusicPlatform.KUGOU && KugouApi.personal())){
            listsFailed(new java.io.IOException("Empty featured playlists"));return;
        }
        listLoad.success();albums=result;
        if(a.homeShowing())bindLists();
    }
    void startSelection(Track initial){a.selection.start(SongSelection.Scope.HOME,mix,null,initial);}
    void selectionChanged(){bindSongs();}
    private void bindSongs(){
        PlayerService p=a.player();if(p==null || !p.ready())return;
        boolean useCloud=internet && (!online.isEmpty() || p.library().isEmpty());
        daily.setVisibility(internet?VISIBLE:GONE);
        boolean loadingSongs=connected && dailyLoad.pending() && wantsDaily();
        daily.setText(!connected && wantsDaily() && recommendations.isEmpty()?UiText.t("等待联网…"):a.platform()==MusicPlatform.BILIBILI?UiText.t("发现视频  ›"):KugouApi.publicFeed(a.platform())?
                loadingSongs?UiText.t("读取中…"):recommendations.isEmpty()?UiText.t("重新加载  ›"):UiText.t("今日精选  ›"):!MusicAccount.saved(a.platform())?UiText.t("登录看日推  ›"):
                loadingSongs?UiText.t("读取日推…"):recommendations.isEmpty()?UiText.t("重试日推  ›"):UiText.t("每日推荐  ›"));
        Collection<Track> pool=useCloud?online:p.library();
        int slots=songSlots;
        if(a.tablet()&&!a.landscape()&&recent!=null&&recent.getVisibility()==GONE)slots+=3*lanes.length;
        if(!a.selection.matches(SongSelection.Scope.HOME))mix=DailyMusic.sample(pool,day,songBatch,slots);
        a.providerCredit(source,useCloud&&!mix.isEmpty()?a.platform():null,MainActivity.AREA_HOME,false,"");
        selectSongs.setVisibility(mix.isEmpty() || a.selection.active()?GONE:VISIBLE);
        play.setVisibility(mix.isEmpty() || a.selection.active()?GONE:VISIBLE);
        songAction.setVisibility(pool.size()>1 && !a.selection.active()?VISIBLE:GONE);
        songHint.setVisibility(mix.isEmpty()?VISIBLE:GONE);
        songHint.setText(!internet?UiText.t("导入本地音乐，开启今日随听"):!connected?UiText.t("联网后自动加载歌曲"):loadingSongs || songLoad.pending()?(bili()?UiText.t("正在加载视频…"):UiText.t("正在寻找歌曲…")):UiText.t("暂时没有在线推荐，轻点重试"));
        for(int i=0;i<mix.size();i++){
            MainActivity.SongRow row;
            LinearLayout lane=lanes[i%lanes.length];
            int index=i/lanes.length;
            if(index==lane.getChildCount()){
                row=a.new SongRow();a.add(lane,row.swipe,FILL,WRAP,0);
                row.setOnClickListener(v->{Track t=(Track)v.getTag();if(!a.selection.toggle(t))listen(t);});
            }else row=(MainActivity.SongRow)((SwipeRow)lane.getChildAt(index)).face;
            row.bind(mix.get(i));
        }
        for(int i=0;i<lanes.length;i++){
            LinearLayout lane=lanes[i];
            int count=(mix.size()+lanes.length-1-i)/lanes.length;
            if(lane.getChildCount()>count)lane.removeViews(count,lane.getChildCount()-count);
        }
    }
    void suggest(Set<String> terms){
        for(Track t:online){
            if(!t.artist.isEmpty())terms.add(t.artist);
            if(t.title.length()<18)terms.add(t.title);
            if(terms.size()>=12)break;
        }
    }
    private void listen(Track t){
        PlayerService p=a.player();if(p==null)return;
        if(a.expandCurrent(t))return;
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
        int limit=a.tablet()?8:4;
        List<Playlist> chosen=DailyMusic.sample(personal,day,listBatch,internet && !albums.isEmpty()?0:limit);
        List<CloudMusic.Playlist> cloud=internet && chosen.size()<3?
                DailyMusic.sample(albums,day,listBatch,limit-chosen.size()):Collections.emptyList();
        int n=chosen.size()+cloud.size();
        listAction.setVisibility(n>1?VISIBLE:GONE);
        listHint.setVisibility(n==0?VISIBLE:GONE);
        listHint.setText(!internet?UiText.t("新建歌单或收藏歌曲，丰富你的每日推荐"):!connected?UiText.t("联网后自动加载歌单"):listLoad.pending()?
                (bili()?UiText.t("正在读取收藏夹…"):UiText.t("正在寻找歌单…")):bili() && !MusicAccount.saved(a.platform())?UiText.t("登录哔哩哔哩查看收藏夹"):
                bili() && !listLoad.failed?UiText.t("暂无收藏夹，轻点刷新"):UiText.t("暂时没有在线歌单，轻点重试"));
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
        final int width=landscapeCardWidth>0?landscapeCardWidth:Math.min(150,Math.max(108,Math.round((getResources().getConfiguration().screenWidthDp-58)/3f)));
        final ImageView art=a.image(16);
        private Runnable quick;
        final TextView name=a.label("",14,INK,true), origin=a.label("",12,MUTED,false);
        Card(){
            super(a);setOrientation(VERTICAL);a.touchFeedback(this,16);
            a.add(this,a.playableCover(art,()->{if(quick!=null)quick.run();}),FILL,width,0);
            name.setSingleLine(false);name.setMaxLines(2);
            a.add(this,name,FILL,40,0);a.margin(name,0,6,0,0);
            a.add(this,origin,FILL,19,0);
        }
        private void clearStyle(){
            a.palette.icon(art,null);a.pad(art,0,0);art.setBackground(a.rounded(SOFT,16));
        }
        void showLocal(Playlist p){
            Track first=a.player().local(p.ids.get(0));
            clearStyle();
            if(p.id==Playlist.FAVORITES){
                SmoothShape bg=a.palette.gradient(GradientDrawable.Orientation.TL_BR,HERO,SELECTED,HERO_END);
                bg.setCornerRadius(a.dp(16));art.setBackground(bg);
                art.setTag(null);art.setImageResource(R.drawable.heart);
                a.palette.icon(art,HERO_TEXT);a.pad(art,width/4,width/4);
            }else if(first!=null)a.thumbnail(art,first);
            name.setText(p.name);a.localPlaylistCredit(origin,p,MainActivity.AREA_HOME,"我的 · "+p.ids.size()+"首");
            quick=()->{
                if(a.player()!=null){a.catalog().cancelSelection();a.player().playAll(p.ids,p);}
            };
            setOnClickListener(v->a.openList(p.id,true));
        }
        void showCloud(CloudMusic.Playlist p){
            clearStyle();
            a.catalog().playlistArtwork(art,p);
            name.setText(p.name);a.playlistCredit(origin,p,MainActivity.AREA_HOME);
            quick=()->a.catalog().quickPlay(p);
            setOnClickListener(v->a.openCollection(p));
        }
    }
}
