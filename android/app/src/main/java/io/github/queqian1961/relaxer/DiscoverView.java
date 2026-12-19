package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.*;
import android.text.InputFilter;
import android.util.LruCache;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

import java.util.*;
import java.util.concurrent.*;
import static io.github.queqian1961.relaxer.MainActivity.*;

/** Lazily loads the public catalog while the local player stays available. */
final class DiscoverView extends LinearLayout {
    private static final int FILL=-1, WRAP=-2;
    private static final String[] BILI_NAMES={"个性推荐","热门视频","音乐排行","综合排行"};
    private static final String[] BILI_TYPES={"视频","用户"};
    private static final long DAILY=-1;
    private final Set<String> counts=new HashSet<>();
    private final TextView pull;
    private float downX,downY;
    private boolean eligible,pulling;
    private static final String[] SODA_NAMES={"个性推荐","新歌推荐","热门歌曲","随心听"};
    private static final String[] KG_NAMES={"个性推荐","新歌推荐","TOP500","飙升榜"};
    private static final String[] QQ_NAMES={"个性推荐","新歌榜","热歌榜","流行指数"};
    private static final String[] NAMES={"个性推荐","新歌速递","热歌榜","飙升榜"};
    private final StateListDrawable[] tabFills=new StateListDrawable[NAMES.length];
    private final MainActivity a;
    private final ExecutorService requests=Executors.newFixedThreadPool(3);
    private final ExecutorService images=Executors.newFixedThreadPool(4);
    private Future<?> feedRequest, playlistRequest, selectionRequest, backdropRequest;
    private String backdropKey="";
    private int backdropRevision;
    private final LruCache<String,List<Track>> pages=new LruCache<>(5);
    private final LruCache<String,int[]> anchors=new LruCache<>(6);
    private String pageKey;
    private final PinnedCache pinnedCache;
    private final ExecutorService pinDisk=Executors.newSingleThreadExecutor();
    private java.util.concurrent.Future<?> pinRefresh;
    private PinnedCache.Scope shownPinned;
    private Runnable pinOnlinePoll;
    private interface PinnedSource {
        List<Track> fetch(PinnedCache.Scope scope,boolean accountList,boolean refresh)throws Exception;
    }
    private PinnedSource pinSource=this::fetchPinned;
    private boolean pinChecked;
    private int pullRemaining;
    private long pullGeneration;
    private java.util.concurrent.Future<?> recommendRefresh;
    private int homeRevision;
    private Future<?> homeDaily,homeSongs,homeLists;
    private int slide;
    private final FrameLayout rail;
    private final boolean sideBySide;
    private ScrollView inspector;
    private PlaylistSummary collectionInfo;
    private final TextView featuredEmpty;
    private final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(10*1024*1024) {
        protected int sizeOf(String key,Bitmap b){return b.getByteCount();}
    };
    private final Map<String,Set<ImageView>> waiting=new HashMap<>();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final LinearLayout header, search, top, cards, featured, tabs, sectionBar;
    private final ProgressBar chartProgress;
    private final ProfileCard profileEntry,profileHeader;
    private MusicPlatform displayedProfileCard;
    private final LinearLayout profileTabs,kugouActions;
    private long kugouVersion=-1;
    private final TextView[] groups=new TextView[2];
    private int groupIndex;
    private List<CatalogItem> profileLists;
    private long profileAt;
    private final LinearLayout identity,filters;
    private final TextView identityName,description;
    private final ImageView identityArt;
    private final ImageButton copyList;
    private final ImageButton feedMenu;
    private MusicPlatform accountLoaded;
    private int searchType,accountRevision;
    private final LinearLayout verificationActions;
    private final TextView verificationLogin,verificationPage;
    private boolean profile,fromProfile,searchFromProfile;
    private String returnQuery="";
    private CatalogItem detail;
    private List<CatalogItem> matches=Collections.emptyList();
    private final TextView caption, status, section;
    private final ImageButton back, clear, menu, saveList, playList,topPlatform,searchPlatform;
    private final EditText input;
    private final ListView list;
    private final java.util.function.Predicate<View> frostSong=child->child instanceof SongRow;
    private final SongAdapter adapter=new SongAdapter();
    private final boolean shortPage;
    private List<Track> songs=Collections.emptyList();
    private PlayerService player;
    private int revision, featuredRevision, selection, feed;
    private boolean started, closed, failed, active, searching, changingChart;
    private long previousCollection;
    private String previousName="",previousCover="";
    // The open collection owns its data. Toolbar, search and theme belong to the
    // user's selected platform, including when navigating back through search.
    private MusicPlatform collectionSource,previousSource;
    private long collection, highlighted, loading;
    private boolean highlightedPreview;
    private String query="", collectionName="", collectionCover="";

    DiscoverView(MainActivity context, Bundle state,ProfileCard entry){
        super(context);
        a=context;pinnedCache=new PinnedCache(a);
        profileEntry=entry;
        setOrientation(VERTICAL);
        if(state!=null){
            feed=state.getInt("feed");
            profile=state.getBoolean("profile") && a.platforms().hasProfile();
            searchFromProfile=state.getBoolean("searchFromProfile") && a.platforms().hasProfile();
            fromProfile=state.getBoolean("fromProfile");searchType=state.getInt("searchType");
            returnQuery=state.getString("returnQuery","");
            detail=CatalogItem.restore(state.getBundle("detail"));
            query=state.getString("cloudQuery","");
            collection=state.getLong("cloudList");
            collectionSource=MusicPlatform.read(state.getString("cloudSource",a.platform().name()));
            previousSource=MusicPlatform.read(state.getString("previousSource",a.platform().name()));
            previousCover=state.getString("previousCover","");
            collectionName=state.getString("cloudName","");
            collectionCover=state.getString("cloudCover","");
            previousCollection=state.getLong("previousCollection");
            previousName=state.getString("previousName","");
            searching=state.getBoolean("cloudSearching");
            if(state.containsKey("cloudTop"))anchors.put(key(),new int[]{state.getInt("cloudTop"),state.getInt("cloudOffset")});
        }
        header=new PlaylistHeader(a);
        header.setPadding(a.dp(4),0,a.dp(8),0);
        menu=a.menuIcon();
        a.add(header,menu,48,48,0);
        a.margin(menu,2,0,4,0);
        back=a.icon(R.drawable.back,"返回",v->back());
        a.add(header,back,48,48,0);
        caption=a.label("发现",a.tablet()?29:getResources().getConfiguration().screenWidthDp<360?22:25,INK,true);
        boolean wide=a.landscape()&&!a.tablet();
        sideBySide=wide&&getResources().getConfiguration().screenWidthDp>=500;
        shortPage=getResources().getConfiguration().screenHeightDp<(wide?360:600);
        a.add(header,caption,0,FILL,1);
        feedMenu=a.icon(R.drawable.more,"歌曲列表操作",v->a.collectionOptions(songs,selectionTitle()));
        feedMenu.setVisibility(GONE);a.add(header,feedMenu,44,44,0);
        topPlatform=a.platforms().button();a.add(header,topPlatform,48,48,0);
        a.add(header,a.icon(R.drawable.search,"在线搜索",v->beginSearch()),48,48,0);
        a.add(this,header,FILL,a.topHeight(),0);
        ((PlaylistHeader)header).extendSurface(a.dp(a.gutter()));
        search=new PlaylistHeader(a);
        search.setBackground(a.searchField());
        a.add(search,a.icon(R.drawable.back,"收起在线搜索",v->back()),44,48,0);
        searchPlatform=a.platforms().button();
        a.pad(searchPlatform,9,11);a.add(search,searchPlatform,44,48,0);

        input=new EditText(a);a.styleInput(input);
        input.setBackground(null);
        input.setSingleLine();
        input.setTextSize(15);
        a.palette.input(input);
        input.setHint(a.platform()==MusicPlatform.BILIBILI?"搜索视频、用户或 BV 号":"搜索"+a.platform().title);
        input.setText(state==null?query:state.getString("draft",query));
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(320)});
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.setOnEditorActionListener((v,id,event)->{
            if(event==null || event.getAction()==KeyEvent.ACTION_DOWN) submit();
            return true;
        });
        a.add(search,input,0,FILL,1);
        input.setFocusable(false);
        input.setOnClickListener(v->a.searchPanel(search,searchPlatform,input.getText().toString()));
        clear=a.icon(R.drawable.close,"清空在线搜索",v->a.searchPanel(search,searchPlatform,""));
        clear.setVisibility(input.length()==0?GONE:VISIBLE);
        input.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int i,int n,int m){}
            public void onTextChanged(CharSequence s,int i,int n,int m){}
            public void afterTextChanged(android.text.Editable text){
                clear.setVisibility(text.length()==0?GONE:VISIBLE);
            }
        });
        a.pad(clear,6,12);a.add(search,clear,32,44,0);
        a.add(search,a.icon(R.drawable.search,"提交在线搜索",v->submit()),48,48,0);
        a.add(this,search,FILL,48,0);
        a.margin(search,a.searchInset(),(a.topHeight()-48)/2,8,(a.topHeight()-48)/2);
        showSearch();

        filters=a.row();
        for(int i=0;i<CatalogItem.NAMES.length;i++){
            int index=i;
            TextView choice=a.label(CatalogItem.NAMES[i],15,MUTED,true);
            choice.setGravity(Gravity.CENTER);
            choice.setOnClickListener(v->{
                if(searchType==index)return;
                slide=index>searchType?22:-22;searchType=index;reload(false);
            });
            a.add(filters,choice,0,42,1);
        }
        a.add(this,filters,FILL,46,0);a.margin(filters,14,0,14,0);filters.setVisibility(GONE);
        list=new PressFeedback.Rows(a);
        ((PlaylistHeader)header).bind(list,null);
        ((PlaylistHeader)search).bind(list,null);
        list.setDivider(null);a.listFeedback(list);
        top=a.column();
        LinearLayout infoHost=top;
        if(a.twinPane()){
            inspector=new PressFeedback.Scroll(a);
            infoHost=a.column();inspector.addView(infoHost);
            collectionInfo=new PlaylistSummary(a);
        }
        profileHeader=new ProfileCard(a,true);
        a.add(infoHost,profileHeader,FILL,WRAP,0);a.margin(profileHeader,16,6,16,14);
        kugouActions=a.row();
        TextView manage=a.label("账号管理",14,INK,true);
        TextView desktop=a.label("扫码同步云端歌单",14,ACCENT,true);
        for(TextView action:new TextView[]{desktop,manage}){
            action.setGravity(Gravity.CENTER);
            a.buttonBg(action,action==manage?SOFT:SELECTED,18);
            a.add(kugouActions,action,0,44,1);
        }
        a.margin(manage,10,0,0,0);
        manage.setOnClickListener(v->a.platforms().kugouMenu());
        desktop.setOnClickListener(v->a.platforms().login(MusicPlatform.KUGOU));
        a.add(infoHost,kugouActions,FILL,44,0);a.margin(kugouActions,16,0,16,14);
        kugouActions.setVisibility(GONE);
        groupIndex=state==null?0:state.getInt("profileGroup",0);
        profileTabs=a.row();profileTabs.setBackground(a.rounded(SOFT,19));a.pad(profileTabs,4,4);
        for(int i=0;i<groups.length;i++){
            final int index=i;
            TextView tab=groups[i]=a.label("",14,INK,true);tab.setGravity(Gravity.CENTER);
            a.add(profileTabs,tab,0,42,1);
            tab.setOnClickListener(v->{
                if(groupIndex==index || profileLists==null)return;
                groupIndex=index;showGroup(false);
            });
        }
        a.add(top,profileTabs,FILL,50,0);a.margin(profileTabs,16,0,16,10);
        profileTabs.setVisibility(GONE);
        identity=a.row();a.pad(identity,18,10);
        identityArt=a.image(32);a.add(identity,identityArt,68,68,0);
        LinearLayout summary=a.column();
        identityName=a.label("",21,INK,true);description=a.label("",13,MUTED,false);
        description.setSingleLine(false);description.setMaxLines(3);
        a.touchFeedback(description,12);
        description.setOnClickListener(v->description.setMaxLines(description.getMaxLines()==3?100:3));
        a.add(summary,identityName,FILL,33,0);a.add(summary,description,FILL,WRAP,0);
        a.add(identity,summary,0,WRAP,1);a.margin(summary,14,0,0,0);
        if(a.twinPane()){
            identity.setOrientation(VERTICAL);identity.setGravity(Gravity.CENTER_HORIZONTAL);
            identityArt.setLayoutParams(new LinearLayout.LayoutParams(a.dp(160),a.dp(160)));
            summary.setLayoutParams(new LinearLayout.LayoutParams(FILL,WRAP));a.margin(summary,0,16,0,0);
            identityName.setGravity(Gravity.CENTER);description.setGravity(Gravity.CENTER);
        }
        a.add(infoHost,identity,FILL,WRAP,0);identity.setVisibility(GONE);
        featured=a.column();
        TextView title=a.label("推荐歌单",a.tablet()?22:19,INK,true);
        a.add(featured,title,FILL,shortPage?28:wide?36:48,0);
        a.margin(title,18,0,0,0);
        rail=sideBySide?new PressFeedback.Scroll(a):new PressFeedback.Horizontal(a);
        cards=sideBySide?a.column():a.row();
        cards.setPadding(a.dp(18),0,a.dp(sideBySide?10:6),a.dp(sideBySide?12:0));
        rail.addView(cards,new FrameLayout.LayoutParams(sideBySide?FILL:WRAP,WRAP));
        if(state!=null)rail.addOnLayoutChangeListener(new OnLayoutChangeListener(){
            public void onLayoutChange(View view,int l,int t,int r,int b,int ol,int ot,int or,int ob){
                if(cards.getChildCount()==0)return;
                rail.removeOnLayoutChangeListener(this);
                rail.scrollTo(sideBySide?0:state.getInt("rail"),sideBySide?state.getInt("railY"):0);
            }
        });
        featuredEmpty=a.label("暂无推荐歌单",13,MUTED,false);
        featuredEmpty.setGravity(Gravity.CENTER);
        featuredEmpty.setVisibility(sideBySide?VISIBLE:GONE);
        a.add(featured,featuredEmpty,FILL,54,0);
        a.add(featured,rail,FILL,sideBySide?0:WRAP,sideBySide?1:0);
        if(!sideBySide)a.add(top,featured,FILL,WRAP,0);
        tabs=a.row();
        for(int i=0;i<NAMES.length;i++){
            final int key=i;
            TextView tab=a.label(NAMES[i],14,MUTED,true);
            tab.setAutoSizeTextTypeUniformWithConfiguration(10,15,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            tab.setGravity(Gravity.CENTER);
            StateListDrawable fill=new StateListDrawable();
            tabFills[i]=fill;
            fill.addState(new int[]{android.R.attr.state_selected},a.rounded(SELECTED,14));
            fill.addState(new int[0],a.rounded(CLEAR,14));
            a.ripple(tab,fill,14);
            tab.setOnClickListener(v->{
                if(feed==key && !failed)return;
                feed=key;
                reload(false,true);
            });
            a.add(tabs,tab,0,46,1);
        }
        a.add(top,tabs,FILL,46,0);
        a.margin(tabs,16,shortPage?4:10,16,0);
        // The loader occupies the existing gap. Showing it must never move the header or rows.
        chartProgress=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        chartProgress.setIndeterminate(true);
        a.palette.progress(chartProgress);
        chartProgress.setContentDescription("正在切换榜单");
        chartProgress.setVisibility(INVISIBLE);
        a.add(top,chartProgress,FILL,2,0);a.margin(chartProgress,18,3,18,3);
        sectionBar=a.row();
        section=a.label("",17,INK,true);
        section.setSingleLine(false);section.setMaxLines(2);
        a.add(sectionBar,section,0,FILL,1);
        saveList=a.icon(R.drawable.outline,"收藏在线歌单",v->{
            if(collection<=0)return;
            CloudMusic.Playlist pin=new CloudMusic.Playlist(source(),collection,collectionName,collectionCover);
            if(!songs.isEmpty())pin.count=songs.size();
            a.bookmark(pin);
            updateHeart();a.bounce(v);
        });
        playList=a.icon(R.drawable.play,"播放歌单中的可用歌曲",v->playFirstAvailable(songs));
        a.palette.icon(playList,ACCENT);
        copyList=a.icon(R.drawable.more,"歌单操作",v->{
            if(!songs.isEmpty())a.collectionOptions(songs,selectionTitle());
        });
        a.add(sectionBar,copyList,46,48,0);
        a.add(sectionBar,saveList,48,48,0);
        a.add(sectionBar,playList,48,48,0);
        a.add(top,sectionBar,FILL,56,0);a.margin(sectionBar,18,0,6,0);
        status=a.label("",14,MUTED,false);
        status.setGravity(Gravity.CENTER);
        status.setSingleLine(false);status.setMaxLines(2);
        a.touchFeedback(status,14);
        status.setOnClickListener(v->{if(failed)reload(true,atFeed());});
        a.add(top,status,FILL,64,0);
        verificationActions=a.row();
        verificationActions.setVisibility(GONE);
        a.add(top,verificationActions,FILL,48,0);a.margin(verificationActions,22,0,22,10);
        verificationLogin=a.label("",14,ON_PRIMARY,true);
        verificationLogin.setGravity(Gravity.CENTER);a.buttonBg(verificationLogin,PRIMARY,22);
        a.add(verificationActions,verificationLogin,0,46,1);
        verificationPage=a.label("",14,ACCENT,true);
        verificationPage.setGravity(Gravity.CENTER);a.buttonBg(verificationPage,SELECTED,22);
        a.add(verificationActions,verificationPage,0,46,1);a.margin(verificationPage,10,0,0,0);
        verificationPage.setOnClickListener(v->official());
        // Keyboard submission leaves ListView in non-touch mode. If row 0 is disabled
        // Android advances to row 1 and scrolls the entire catalog header off screen.
        top.setClickable(true);
        list.addHeaderView(top,null,true);
        list.setAdapter(adapter);
        a.watchCovers(list);
        list.setOnItemClickListener((p,v,i,id)->{
            if(!changingChart && v instanceof SongRow && !a.selection.toggle((Track)v.getTag()))play((Track)v.getTag());
        });
        list.setOnItemLongClickListener((p,v,i,id)->{
            if(changingChart || !(v instanceof SongRow))return false;
            Track song=(Track)v.getTag();
            if(!a.selection.toggle(song)){
                if((a.sound().getInt("quickActions",7)&4)==0)a.options(song);
                else startSelection(song);
            }
            return true;
        });
        FrameLayout viewport=new FrameLayout(a);
        pull=a.label("下拉刷新",13,ACCENT,true);pull.setGravity(Gravity.CENTER);
        pull.setVisibility(INVISIBLE);
        viewport.addView(pull,new FrameLayout.LayoutParams(FILL,a.dp(46)));
        viewport.addView(list,new FrameLayout.LayoutParams(FILL,FILL));
        if(sideBySide){
            LinearLayout content=a.row();content.setGravity(Gravity.TOP);
            a.add(content,featured,0,FILL,1.15f);
            a.add(content,viewport,0,FILL,2.05f);
            a.add(this,content,FILL,0,1);
        }else if(inspector!=null){
            LinearLayout content=a.row();content.setGravity(Gravity.TOP);
            a.add(content,inspector,PlaylistSummary.width(a),FILL,0);
            a.add(content,collectionInfo,PlaylistSummary.width(a),FILL,0);
            a.add(content,viewport,0,FILL,1);
            a.add(this,content,FILL,0,1);
        }else a.add(this,viewport,FILL,0,1);
        featured.setVisibility(GONE);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(e.getActionMasked()!=MotionEvent.ACTION_DOWN && NativeScrollBars.activeInside(this)){
            eligible=false;
            return super.dispatchTouchEvent(e);
        }
        float dy=e.getY()-downY,dx=Math.abs(e.getX()-downX);
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                downX=e.getX();downY=e.getY();
                eligible=!a.selection.active() && (!sideBySide||e.getX()>=featured.getRight())&&e.getY()>=header.getBottom() && atFeed() && !searching && !list.canScrollVertically(-1)
                        && !changingChart && (feedRequest==null || feedRequest.isDone());
                break;
            case MotionEvent.ACTION_MOVE:
                if(!eligible)break;
                if(!pulling && (pullRemaining>0 || (dx>a.dp(10) && dx>Math.abs(dy)) || dy< -a.dp(6) || list.canScrollVertically(-1))){eligible=false;break;}
                if(!pulling && dy>a.dp(12) && dy>dx*1.5f){
                    MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);cancel.recycle();
                    pulling=true;pull.setVisibility(VISIBLE);list.animate().cancel();
                }
                if(pulling){
                    list.setTranslationY(Math.min(a.dp(78),Math.max(0,dy*.52f)));
                    frostedSourceChanged(list,true);
                    pull.setAlpha(Math.min(1f,Math.max(0,dy/a.dp(96))));
                    pull.setText(dy>=a.dp(96)?"松开刷新":"下拉刷新");
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:
                eligible=false;
                if(pulling){
                    pulling=false;
                    if(e.getActionMasked()==MotionEvent.ACTION_UP && dy>=a.dp(96) && atFeed()) refreshFeed();
                    else settlePull();
                    return true;
                }
                break;
            default:break;
        }
        return super.dispatchTouchEvent(e);
    }
    private void settlePull(){
        pullRemaining=0;pull.setVisibility(INVISIBLE);
        list.animate().translationY(0).setDuration(a.motion()?180:0)
                .withEndAction(()->frostedSourceChanged(list,true)).start();
        frostedSourceChanged(list,true);
    }
    private void cancelPull(){
        pullGeneration++;
        if(recommendRefresh!=null)recommendRefresh.cancel(true);
        if(pulling||pullRemaining>0){pulling=false;settlePull();}
    }
    private void pullDone(long generation){
        if(generation==pullGeneration&&pullRemaining>0&&--pullRemaining==0)settlePull();
    }
    private Map<String,Integer> recentAffinity(){
        Map<String,Integer> affinity=new HashMap<>();
        if(player!=null)for(Track recent:player.history()){
            if(!recent.artist.isEmpty())affinity.merge(recent.artist,1+recent.playCount, Integer::sum);
        }
        return affinity;
    }
    private void refreshFeed(){
        if(pullRemaining>0)return;
        final long generation=++pullGeneration;
        final MusicPlatform provider=a.platform();
        pullRemaining=feed==0?2:3;
        pull.setAlpha(1);pull.setText("正在刷新推荐…");pull.setVisibility(VISIBLE);
        RecommendationBatch batch=new RecommendationBatch(feed==0?songs:pages.get("feed:0"),cards,provider);
        reload(true,true,batch);
        list.setTranslationY(a.dp(43));
        frostedSourceChanged(list,true);
        loadPlaylists(true,generation);
        if(feed!=0){
            Map<String,Integer> affinity=recentAffinity();
            recommendRefresh=requests.submit(()->{
                List<Track> result=null;
                try{result=recommend(provider,affinity,true,batch);}
                catch(Exception ignored){/* preserve the last list */}
                List<Track> fresh=result;
                main.post(()->{
                    if(generation!=pullGeneration||provider!=a.platform())return;
                    if(fresh!=null&&!fresh.isEmpty())pages.put("feed:0",fresh);
                    pullDone(generation);
                });
            });
        }
    }
    private void failure(Exception error){
        setChartLoading(false);
        failed=true;
        if(bili() && (!query.isEmpty() || detail!=null) && error instanceof java.io.IOException
                && Bilibili.needsVerification((java.io.IOException)error)){
            boolean signedIn=MusicAccount.saved(MusicPlatform.BILIBILI);
            status.setText(detail!=null?"哔哩哔哩要求验证后才能查看投稿":"哔哩哔哩要求验证后才能查看搜索结果");
            verificationLogin.setText(signedIn?"重新加载":"登录哔哩哔哩");
            verificationLogin.setOnClickListener(v->{
                if(signedIn)reload(true);
                else a.platforms().login(MusicPlatform.BILIBILI);
            });
            verificationPage.setText(detail!=null?"打开官方主页":"打开官方搜索");
            verificationActions.setVisibility(VISIBLE);
        }else status.setText(error instanceof CloudMusic.StreamError?error.getMessage()+" · 点击重试":"暂时无法读取，点此重试");
        status.setVisibility(VISIBLE);
    }
    private void official(){
        String url=detail!=null?"https://space.bilibili.com/"+detail.id:Bilibili.searchPage(query,searchType==1);
        try{a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
        catch(ActivityNotFoundException unavailable){a.notice("请安装浏览器或哔哩哔哩客户端");}
    }
    private MusicPlatform source(){return collection!=0 && collectionSource!=null?collectionSource:a.platform();}
    private boolean bili(){return source()==MusicPlatform.BILIBILI;}
    int collectionArea(){
        return fromProfile?MainActivity.AREA_PROFILE:!returnQuery.isEmpty() || collection==0?
                MainActivity.AREA_DISCOVER:a.collectionArea();
    }
    private String sectionDetail="";
    private void markCollection(){
        boolean isPlaylist=collection>0 || collection==DAILY;
        if(inspector!=null){
            inspector.setVisibility(!isPlaylist&&(detail!=null||profile)?VISIBLE:GONE);
            collectionInfo.setVisibility(isPlaylist?VISIBLE:GONE);
            if(isPlaylist){
                collectionInfo.cloud(this,new CloudMusic.Playlist(source(),collection,collectionName,collectionCover),collectionArea());
                section.setCompoundDrawables(null,null,null,null);section.setVisibility(VISIBLE);
                section.setText(sectionDetail.startsWith(collectionName+" · ")?sectionDetail.substring(collectionName.length()+3)
                        +(sectionDetail.endsWith("首")?"":bili()?" 个视频":" 首歌曲"):bili()?"视频列表":"歌曲列表");
                return;
            }
        }
        a.providerCredit(section,isPlaylist?source():null,collectionArea(),true,sectionDetail);
    }
    private String typeLabel(int type){return (bili()?BILI_TYPES:CatalogItem.NAMES)[type];}
    private void bindProfile(String title,String subtitle,String cover){bindProfile(title,subtitle,cover,false);}
    private void bindProfile(String title,String subtitle,String cover,boolean vip){
        profileEntry.bind(this,title,subtitle,cover,vip);profileHeader.bind(this,title,subtitle,cover,vip);
    }
    void preferencesChanged(){
        markCollection();
        profileEntry.updateBadge();profileHeader.updateBadge();adapter.notifyDataSetChanged();
        for(int i=0;i<cards.getChildCount();i++){
            ViewGroup card=(ViewGroup)cards.getChildAt(i);
            TextView credit=sideBySide?(TextView)((ViewGroup)card.getChildAt(1)).getChildAt(1):(TextView)card.getChildAt(2);
            a.playlistCredit(credit,(CloudMusic.Playlist)card.getTag(),MainActivity.AREA_DISCOVER);
        }
    }
    private boolean webProfile(){return profile && a.platform()==MusicPlatform.KUGOU && a.platforms().kugouAccount();}
    private void showKugouLists(boolean restore){
        profileLists=a.kugouLists();
        kugouVersion=player==null?-1:player.libraryVersion;
        if(!restore && groupIndex==0 && !profileLists.isEmpty() && profileLists.stream().allMatch(x->x.subscribed))
            groupIndex=1;
        showGroup(restore);
    }
    private boolean secondGroup(CatalogItem item){
        return bili()?a.isBookmarked(a.platform(),item.id):item.subscribed;
    }
    private void showGroup(boolean restore){
        int[] counts={0,0};
        List<CatalogItem> rows=new ArrayList<>();
        for(CatalogItem item:profileLists){
            int index=secondGroup(item)?1:0;
            if(bili())counts[0]++;
            if(!bili() || index==1)counts[index]++;
            if(index==groupIndex || bili() && groupIndex==0)rows.add(item);
        }
        for(int i=0;i<groups.length;i++){
            TextView tab=groups[i];boolean on=i==groupIndex;
            String label=webProfile()?(i==0?"已固定":"本机歌单"):bili()?(i==0?"全部收藏夹":"已固定"):(i==0?"自建歌单":"收藏歌单");
            tab.setText(label+"  "+counts[i]);tab.setSelected(on);
            a.buttonBg(tab,on?PANEL:CLEAR,16);a.palette.text(tab,on?ACCENT:MUTED);
        }
        profileTabs.setVisibility(VISIBLE);
        matches=rows;
        if(webProfile())status.setText(groupIndex==0?"在酷狗歌单页点爱心，固定后会显示在这里":"含酷狗歌曲的本机歌单会显示在这里");
        else status.setText(groupIndex==0?(bili()?"暂无收藏夹":"暂无自建歌单"):(bili()?"点收藏夹右侧的爱心即可固定":"暂无收藏歌单"));
        status.setVisibility(rows.isEmpty()?VISIBLE:GONE);
        adapter.notifyDataSetChanged();
        int[] anchor=restore?anchors.get(pageKey):null;
        list.setSelectionFromTop(anchor==null?0:anchor[0],anchor==null?0:anchor[1]);
    }
    void loadProfile(boolean force){
        MusicPlatform p=a.platform();
        if(p==MusicPlatform.KUGOU && a.platforms().kugouAccount()){
            profileEntry.setVisibility(VISIBLE);
            bindProfile(a.sound().getString("kugou.web.name",p.title),"酷狗音乐 · 网页账号",
                    a.sound().getString("kugou.web.avatar",""));
            return;
        }
        boolean saved=MusicAccount.saved(p);
        profileEntry.setVisibility(saved?VISIBLE:GONE);
        if(!saved){accountLoaded=null;return;}
        if(!force && accountLoaded==p)return;
        accountLoaded=p;
        int version=++accountRevision;
        bindProfile(p.title,"正在读取账号资料…","");
        requests.submit(()->{
            MusicAccount account=MusicAccount.current(p);
            if(account==null){main.post(()->{if(!closed && version==accountRevision)bindProfile(p.title,"请重新登录","");});return;}
            CatalogItem personal;
            try{personal=CatalogItem.profile(account);}
            catch(Exception error){personal=new CatalogItem(0,0,"",account.name,"","资料暂时无法读取，点击查看歌单");}
            CatalogItem result=personal;
            main.post(()->{
                if(closed || version!=accountRevision || p!=a.platform() || !MusicAccount.saved(p))return;
                bindProfile(result.title.isEmpty()?p.title:result.title,result.subtitle,result.cover,result.vip);
            });
        });
    }
    private boolean atFeed(){return !profile && detail==null && collection==0 && query.isEmpty();}
    private boolean entities(){return profile || !query.isEmpty() && searchType!=0;}
    private void openItem(CatalogItem item){
        if(webProfile() && item.subscribed){a.openList(item.id,false);return;}
        fromProfile=profile;returnQuery=query;
        profile=false;
        searching=false;showSearch();query="";slide=26;
        if(item.type==CatalogItem.LIST){
            collectionSource=a.platform();collection=item.id;collectionName=item.title;collectionCover=item.cover;
        }else detail=item;
        reload(false);
    }
    private void updateProfileCard(){
        profileHeader.setVisibility(profile?VISIBLE:GONE);
        if(inspector==null)return;
        MusicPlatform showing=active && profile?a.platform():null;
        if(displayedProfileCard==showing)return;
        displayedProfileCard=showing;
        if(showing==null){
            profileHeader.animate().cancel();
            profileHeader.setTranslationX(0);
            profileHeader.setAlpha(1);
        }else{
            // The right results list already enters independently. Move the
            // complete card here, not its avatar or the fixed inspector pane.
            a.enter(profileHeader,28,0);
        }
    }
    private void updateCatalogHeader(boolean refresh){
        boolean showFilters=!query.isEmpty();
        filters.setVisibility(showFilters?VISIBLE:GONE);
        for(int i=0;i<filters.getChildCount();i++){
            TextView filter=(TextView)filters.getChildAt(i);
            filter.setVisibility(bili() && i>=2?GONE:VISIBLE);
            if(filter.getVisibility()==VISIBLE)filter.setText(typeLabel(i));
            a.palette.text(filter,i==searchType?ACCENT:MUTED);
            a.buttonBg(filter,i==searchType?SELECTED:CLEAR,15);
        }
        updateProfileCard();
        kugouActions.setVisibility(webProfile()?VISIBLE:GONE);
        profileTabs.setVisibility(GONE);
        if(profile){if(refresh)profileLists=null;loadProfile(refresh);}
        identity.setVisibility(detail==null?GONE:VISIBLE);
        if(detail!=null){
            identityName.setText(detail.title);
            description.setText(detail.subtitle);description.setMaxLines(3);
            artwork(identityArt,detail.cover,detail.title);
        }
        copyList.setVisibility(collection!=0 || detail!=null?VISIBLE:GONE);
    }
    private void loadEntities(int generation,MusicPlatform p,int direction){
        if(webProfile()){showKugouLists(false);return;}
        final boolean personal=profile;
        if(personal && profileLists!=null && android.os.SystemClock.elapsedRealtime()-profileAt<60000){
            showGroup(true);return;
        }
        final String text=query;final int type=searchType;
        feedRequest=requests.submit(()->{
            try{
                List<CatalogItem> result=personal?CatalogItem.mine(p):CatalogItem.search(p,type,text);
                main.post(()->{
                    if(closed || generation!=revision)return;
                    if(personal){
                        profileLists=result;profileAt=android.os.SystemClock.elapsedRealtime();
                        if(!bili() && groupIndex==0 && !result.isEmpty() && result.stream().allMatch(i->i.subscribed))groupIndex=1;
                        showGroup(true);return;
                    }
                    matches=result;
                    sectionDetail=typeLabel(type)+"  ·  "+result.size();markCollection();
                    status.setText("未找到相关"+typeLabel(type));
                    status.setVisibility(result.isEmpty()?VISIBLE:GONE);
                    adapter.notifyDataSetChanged();
                    int[] anchor=anchors.get(pageKey);
                    list.setSelectionFromTop(anchor==null?0:anchor[0],anchor==null?0:anchor[1]);
                    if(active && direction!=0)a.enter(list,direction,0);
                });
            }catch(Exception e){main.post(()->{
                if(closed || generation!=revision)return;
                failure(e);
            });}
        });
    }
    private final class ResultRow extends LinearLayout {
        final ImageView art;
        final TextView title=a.label("",16,INK,true),info=a.label("",13,MUTED,false);
        final ImageButton pin=a.icon(R.drawable.outline,"固定到我的",v->{
            CatalogItem item=(CatalogItem)getTag();
            CloudMusic.Playlist target=new CloudMusic.Playlist(a.platform(),item.id,item.title,item.cover);
            target.count=item.count;a.bookmark(target);
            if(webProfile())showKugouLists(true);
            else if(profile && bili() && profileLists!=null)showGroup(false);
            bind(item);a.bounce(v);
        });
        ResultRow(){
            super(a);setGravity(Gravity.CENTER_VERTICAL);a.pad(this,17,8);
            art=a.image(12);a.add(this,art,56,56,0);
            LinearLayout words=a.column();
            a.add(words,title,FILL,25,0);a.add(words,info,FILL,21,0);
            a.add(this,words,0,WRAP,1);a.margin(words,12,0,6,0);
            pin.setFocusable(false);a.add(this,pin,46,46,0);
            a.touchFeedback(this,16);
            setOnClickListener(v->openItem((CatalogItem)getTag()));
        }
        void bind(CatalogItem item){bind(item,false);}
        void bind(CatalogItem item,boolean preview){
            setTag(item);title.setText(item.title);
            Playlist local=webProfile() && item.subscribed && player!=null?player.playlist(item.id):null;
            if(local!=null)a.localPlaylistCredit(info,local,MainActivity.AREA_CREATED,ProviderBadge.catalogDetail(item.subtitle,a.platform()));
            else a.catalogCredit(info,item,profile?MainActivity.AREA_PROFILE:MainActivity.AREA_DISCOVER);
            art.setBackground(a.rounded(SOFT,item.type==CatalogItem.ARTIST?28:12));
            long folder=item.type==CatalogItem.LIST && bili() && item.cover.isEmpty()?item.id:0;
            artwork(art,item.cover,item.title,256,folder,null,preview);
            boolean saved=a.isBookmarked(a.platform(),item.id);
            pin.setVisibility(item.type==CatalogItem.LIST && !(webProfile() && item.subscribed)?VISIBLE:GONE);
            pin.setImageResource(saved?R.drawable.heart:R.drawable.outline);
            a.palette.icon(pin,saved?ACCENT:MUTED);
            pin.setContentDescription(saved?"取消固定":"固定到我的");
        }
    }
    void platformChanged(boolean switching){
        suspendPinned();shownPinned=null;cancelPull();
        accountLoaded=null;accountRevision++;profileLists=null;groupIndex=0;
        profileEntry.setVisibility(GONE);
        bindProfile("","","");
        if(!a.platforms().hasProfile())profile=false;
        if(switching || !profile)fromProfile=searchFromProfile=false;
        if(switching){detail=null;returnQuery="";searchType=0;counts.clear();}
        cancelSelection();
        if(feedRequest!=null)feedRequest.cancel(true);
        if(playlistRequest!=null)playlistRequest.cancel(true);
        if(homeDaily!=null)homeDaily.cancel(true);
        if(homeSongs!=null)homeSongs.cancel(true);
        if(homeLists!=null)homeLists.cancel(true);
        revision++;featuredRevision++;homeRevision++;
        playlistRequest=null;
        pageKey=null;cards.removeAllViews();rail.scrollTo(0,0);
        pages.evictAll();anchors.evictAll();
        if(switching){
            previousCollection=collection=0;collectionName=collectionCover=previousName=previousCover="";
            collectionSource=previousSource=null;
            // Never forward a provider-specific share URL to a different platform.
            if(!active || query.contains("://")){
                searching=false;showSearch();input.setText("");query="";
            }
        }
        input.setHint(a.platform()==MusicPlatform.BILIBILI?"搜索视频、用户或 BV 号":"搜索"+a.platform().title);
        slide=a.platform()==MusicPlatform.QQ?24:-24;
        started=active;
        if(active)reload(true);
    }
    void save(Bundle state){
        remember();
        state.putInt("profileGroup",groupIndex);state.putBoolean("profile",profile);state.putBoolean("fromProfile",fromProfile);state.putInt("searchType",searchType);
        state.putBoolean("searchFromProfile",searchFromProfile);
        state.putString("returnQuery",returnQuery);
        if(detail!=null)state.putBundle("detail",detail.save());
        int[] anchor=anchors.get(key());
        if(anchor!=null){state.putInt("cloudTop",anchor[0]);state.putInt("cloudOffset",anchor[1]);}
        state.putInt("rail",rail.getScrollX());state.putInt("railY",rail.getScrollY());
        state.putInt("feed",feed);
        state.putString("cloudQuery",query);
        state.putLong("cloudList",collection);
        state.putString("cloudSource",source().name());
        if(previousSource!=null)state.putString("previousSource",previousSource.name());
        state.putString("previousCover",previousCover);
        state.putString("cloudName",collectionName);
        state.putString("cloudCover",collectionCover);
        state.putString("draft",input.getText().toString());
        state.putBoolean("cloudSearching",searching);
        state.putLong("previousCollection",previousCollection);
        state.putString("previousName",previousName);
    }
    private void showSearch(){
        header.setVisibility(searching?GONE:VISIBLE);
        search.setVisibility(searching?VISIBLE:GONE);
        refreshFrostedHeaders(active && a.browseFrostEnabled());
    }
    void display(boolean show, PlayerService service){
        active=show;
        player=service;
        setVisibility(show?VISIBLE:GONE);
        if(!show){updateProfileCard();suspendPinned();cancelPull();if(!a.homeShowing())cancelSelection();return;}
        resumePinned();
        if(!started){started=true; reload(false);}
        else{
            updateProfileCard();
            playlistBackdrop(null);
            if(webProfile() && service!=null && kugouVersion!=service.libraryVersion){
                if(profileLists!=null && profileLists.stream().noneMatch(row->row.subscribed)
                        && a.kugouLists().stream().anyMatch(row->row.subscribed))groupIndex=1;
                showKugouLists(true);
            }
        }
        long current=service==null || service.current()==null ? 0 : service.current().id;
        boolean preview=service!=null && service.preview();
        if(highlighted!=current || highlightedPreview!=preview){
            highlighted=current;highlightedPreview=preview;adapter.notifyDataSetChanged();
        }
    }
    private void submit(){
        String text=input.getText().toString().trim();
        if(text.isEmpty()){a.searchPanel(search,searchPlatform,"");return;}
        if(query.isEmpty()){
            previousCollection=collection;previousName=collectionName;
            previousSource=source();previousCover=collectionCover;
            searchFromProfile=profile || fromProfile;
        }
        profile=fromProfile=false;detail=null;returnQuery="";
        MusicShare shared=MusicShare.parse(text);
        if(shared!=null && shared.provider==a.platform()){
            searchType=shared.playlist?CatalogItem.LIST:0;
            query=shared.link;
            input.setText(query);
        }else query=text;
        collection=0;
        slide=28;
        reload(false);
    }
    View content(){return list;}
    View heading(){return caption;}
    boolean matchesDock(String key){
        return atPlaylist() && detail==null && !profile && key.equals("cloud:"+source().name()+":"+collection);
    }
    boolean atPlaylist(){return !searching && (collection>0 || collection==DAILY);}
    boolean atProfile(){return profile && !searching;}
    boolean atRoot(){return !searching && atFeed();}
    boolean inProfile(){return profile || fromProfile || searchFromProfile;}
    void openProfile(){
        resetCollection();
        profile=true;groupIndex=0;anchors.remove("profile");
    }
    void beginSearch(){a.searchPanel(header,topPlatform.getVisibility()==VISIBLE?topPlatform:null,"");}
    void restoreSearch(String text){
        a.searchPanel(searching?search:header,searching?searchPlatform:topPlatform.getVisibility()==VISIBLE?topPlatform:null,text);
    }
    void suggest(Set<String> terms){
        for(Track t:songs){
            if(t.platform!=a.platform())continue;
            if(!t.artist.isEmpty())terms.add(t.artist);
            if(t.title.length()<18)terms.add(t.title);
            if(terms.size()>=12)break;
        }
    }
    void searchFor(String text){
        searching=started=true;
        input.setText(text);
        showSearch();
        submit();
    }
    void resetCollection(){
        suspendPinned();shownPinned=null;cancelPull();
        remember();++revision;
        if(feedRequest!=null)feedRequest.cancel(true);
        searching=false;showSearch();input.setText("");
        started=false;pageKey=null;query="";collection=previousCollection=0;
        previousSource=collectionSource=null;previousCover=previousName="";
        profile=fromProfile=searchFromProfile=false;returnQuery="";detail=null;searchType=0;
        updateProfileCard();
    }
    boolean back(){
        if(searching){
            ImageButton origin=previousCollection==0 && !searchFromProfile?a.searchReturnButton():null;
            a.returnSearchLogo(searchPlatform,origin!=null?origin:topPlatform);
            searching=false;
            showSearch();
            a.enter(caption,-14,0);
            a.dismissKeyboard();
            input.setText("");
            if(!query.isEmpty()){
                query="";collection=previousCollection;collectionName=previousName;
                collectionSource=previousSource;collectionCover=previousCover;
                profile=searchFromProfile && collection==0;
                fromProfile=searchFromProfile && collection!=0;
                searchFromProfile=false;
                if(collection==0 && !profile && a.leaveCollection()){resetCollection();return true;}
                slide=-28;reload(false);
            }
            return true;
        }
        if(!returnQuery.isEmpty() || fromProfile){
            detail=null;collection=0;profile=fromProfile;fromProfile=false;
            query=returnQuery;returnQuery="";searching=!query.isEmpty();input.setText(query);
            showSearch();slide=-26;reload(false);return true;
        }
        if(profile){
            resetCollection();
            if(!a.leaveCollection())a.openPlaylists();
            return true;
        }
        if(detail!=null){
            detail=null;slide=-26;reload(false);return true;
        }
        if(query.isEmpty() && collection==0) return false;
        remember();
        input.setText("");
        query="";
        collection=0;
        if(a.leaveCollection()){
            started=false;pageKey=null;
            ++revision;
            if(feedRequest!=null)feedRequest.cancel(true);
            return true;
        }
        slide=-28;reload(false);
        return true;
    }
    private String listKey(MusicPlatform owner,long id){return "list:"+owner.name()+":"+id;}
    private String key(){return profile?"profile":detail!=null?"entity:"+detail.type+":"+detail.id:!query.isEmpty()?"search:"+searchType+":"+query:collection!=0?listKey(source(),collection):"feed:"+feed;}
    private void remember(){
        if(pageKey!=null && (!songs.isEmpty() || !matches.isEmpty()) && list.getChildCount()>0)
            anchors.put(pageKey,new int[]{list.getFirstVisiblePosition(),list.getChildAt(0).getTop()});
    }
    private void setChartLoading(boolean loading){
        changingChart=loading;
        chartProgress.setVisibility(tabs.getVisibility()==GONE?GONE:loading?VISIBLE:INVISIBLE);
        for(int i=0;i<list.getChildCount();i++){
            View row=list.getChildAt(i);
            if(row instanceof SongRow)((SongRow)row).setPending(loading);
        }
    }
    String selectionTitle(){
        if(detail!=null)return detail.title;
        if(collection!=0 && !collectionName.isEmpty())return collectionName;
        if(!query.isEmpty())return query;
        return caption.getText().toString();
    }
    void selectSongs(){startSelection(null);}
    private void startSelection(Track first){
        if(!changingChart && matches.isEmpty())a.selection.start(SongSelection.Scope.CLOUD,songs,listeningList(),first);
    }
    void selectionChanged(){
        boolean normal=!a.selection.active();
        boolean available=normal && !songs.isEmpty() && matches.isEmpty() && !profile;
        header.setVisibility(normal && !searching?VISIBLE:GONE);
        search.setVisibility(normal && searching?VISIBLE:GONE);
        sectionBar.setVisibility(normal && !atFeed() && !profile?VISIBLE:GONE);
        feedMenu.setVisibility(available && atFeed()?VISIBLE:GONE);
        copyList.setVisibility(available && !atFeed()?VISIBLE:GONE);
        saveList.setVisibility(normal && collection>0?VISIBLE:GONE);
        playList.setVisibility(normal && (collection!=0 || detail!=null)?VISIBLE:GONE);
        adapter.notifyDataSetChanged();
    }
    private void displayResults(List<Track> result,int direction,boolean sameHeader){
        // The recommendation rail and chart selector are a single ListView header.
        // On tab changes keep its current offset, even if the destination was scrolled elsewhere.
        int offset=sameHeader && list.getChildAt(0)==top?top.getTop():0;
        setChartLoading(false);
        top.setMinimumHeight(sameHeader && result.isEmpty() && offset<0?list.getHeight()-offset:0);
        songs=result;
        a.selection.reconcile(SongSelection.Scope.CLOUD,songs);
        if(collection>0 && !source().additional())a.playlistCount(source(),collection,result.size());
        if(collection!=0 && collectionCover.isEmpty() && !result.isEmpty()){
            collectionCover=result.get(0).artworkUrl;
            if(active)playlistBackdrop(null);
        }
        playList.setEnabled(!result.isEmpty());copyList.setEnabled(!result.isEmpty());
        if(collection>0 || detail!=null)copyList.setContentDescription("歌单操作，共"+result.size()+"首");
        playList.setAlpha(result.isEmpty()?.45f:1);
        if(!query.isEmpty())sectionDetail=(source()==MusicPlatform.QISHUI?"汽水公开曲库":"搜索结果")+"  ·  "+result.size()+(bili()?" 个视频":" 首");
        if(!result.isEmpty() && collection!=0)sectionDetail=collectionName+" · "+(source().additional() && collection>0 && !(source()==MusicPlatform.QISHUI && fromProfile) && !(source()==MusicPlatform.KUGOU && collection>=KugouApi.LIST_BASE)?"公开"+result.size()+"首":result.size());
        markCollection();
        status.setText(bili()?(query.isEmpty()?"暂无视频":"没有找到视频，试试其他关键词"):
                query.isEmpty()?"暂无歌曲":source()==MusicPlatform.QISHUI?
                        "公开曲库里没找到，试试粘贴汽水分享链接":"没有找到歌曲，试试其他关键词");
        status.setVisibility(songs.isEmpty()?VISIBLE:GONE);
        selectionChanged();
        if(sameHeader){
            list.setSelectionFromTop(0,offset);
            return;
        }
        int[] anchor=anchors.get(pageKey);
        list.setSelectionFromTop(anchor==null?0:Math.min(anchor[0],songs.size()),anchor==null?0:anchor[1]);
        if(active && direction!=0)a.enter(list,direction,0);
    }
    boolean frostedEntrance(View source,boolean running){
        return ((PlaylistHeader)header).sourceEntrance(source,running)|
                ((PlaylistHeader)search).sourceEntrance(source,running);
    }
    void frostedEntranceFrame(View source){
        ((PlaylistHeader)header).entranceFrame(source);
        ((PlaylistHeader)search).entranceFrame(source);
    }
    void frostedSourceChanged(View source,boolean inMotion){
        ((PlaylistHeader)header).sourceVisualChanged(source,inMotion);
        ((PlaylistHeader)search).sourceVisualChanged(source,inMotion);
    }
    boolean frostedArtworkCrossesToolbar(ImageView view){
        return ((PlaylistHeader)header).artworkCrosses(view)||((PlaylistHeader)search).artworkCrosses(view);
    }
    void refreshFrostedHeaders(boolean allowed){
        if(list==null)return;
        boolean dock=a.onDockPlaylist();
        int place=dock?FrostAreas.DOCK:profile?FrostAreas.MY:
                atPlaylist()||detail!=null?FrostAreas.PLAYLISTS:FrostAreas.DISCOVER;
        PlaylistHeader top=(PlaylistHeader)header;
        top.bind(list,dock?frostSong:null);
        top.setFrosted(allowed && !searching && FrostAreas.enabled(a,place));
        ((PlaylistHeader)search).setFrosted(allowed && searching && FrostAreas.enabled(a,FrostAreas.SEARCH));
    }
    void updateToolbar(){
        boolean dock=a.onDockPlaylist(), landing=atFeed();
        boolean drawer=(dock||landing)&&!a.sideRail();
        refreshFrostedHeaders(active && a.browseFrostEnabled());
        back.setVisibility(landing||dock?GONE:VISIBLE);
        menu.setVisibility(drawer?VISIBLE:GONE);
        topPlatform.setVisibility(!dock||a.dockPrefs.showsLogo()?VISIBLE:GONE);
        if(a.tablet())header.setPadding(a.dp((landing||dock)&&a.sideRail()&&!drawer?18:2)+a.dp(a.gutter()),0,a.dp(8)+a.dp(a.gutter()),0);
    }
    private void reload(boolean refresh){reload(refresh,false);}
    private void reload(boolean refresh,boolean sameHeader){reload(refresh,sameHeader,null);}
    private void reload(boolean refresh,boolean sameHeader,RecommendationBatch batch){
        if(a.selection.matches(SongSelection.Scope.CLOUD))a.selection.close();
        feedMenu.setVisibility(GONE);
        suspendPinned();shownPinned=null;pinChecked=false;
        if(batch==null)cancelPull();
        final long pullToken=batch!=null?pullGeneration:-1;
        a.dismissKeyboard();
        cancelSelection();
        remember();
        pageKey=key();
        if(active){playlistBackdrop(null);a.updateChrome();}
        if(refresh){if(batch==null)pages.remove(pageKey);anchors.remove(pageKey);}
        if(feedRequest!=null)feedRequest.cancel(true);
        int direction=slide;slide=0;
        int generation=++revision;
        boolean landing=atFeed();
        updateCatalogHeader(refresh);
        matches=Collections.emptyList();
        if(sameHeader){
            list.animate().cancel();
            list.setAlpha(1);list.setTranslationX(0);list.setTranslationY(0);
        }else{
            top.setMinimumHeight(0);
        }
        updateToolbar();
        if(inspector!=null&&!sameHeader){inspector.scrollTo(0,0);collectionInfo.scrollTo(0,0);}
        caption.setText(landing?"发现":profile?"个人主页":detail!=null?bili()?"用户主页":
                detail.type==CatalogItem.ARTIST?"歌手主页":"专辑":collection==DAILY?(KugouApi.publicFeed(source())?"今日精选":"每日推荐"):collection>0?bili()?"收藏夹":"歌单":"在线搜索");
        if(direction!=0 && !searching)a.enter(caption,direction/2,0);
        sectionDetail=profile?bili()?"我的收藏夹":"我的云端歌单":detail!=null?bili()?"投稿视频":
                detail.type==CatalogItem.ARTIST?"热门歌曲":"专辑曲目":collection!=0?collectionName:query;
        markCollection();
        sectionBar.setVisibility(landing || profile?GONE:VISIBLE);
        saveList.setVisibility(collection>0?VISIBLE:GONE);
        playList.setVisibility(collection!=0 || detail!=null?VISIBLE:GONE);copyList.setEnabled(false);
        playList.setEnabled(false);playList.setAlpha(.45f);
        if(collection>0)updateHeart();
        tabs.setVisibility(landing?VISIBLE:GONE);
        for(int i=0;i<tabs.getChildCount();i++){
            TextView t=(TextView)tabs.getChildAt(i);
            if(!sameHeader)t.setText((bili()?BILI_NAMES:a.platform()==MusicPlatform.QQ?QQ_NAMES:a.platform()==MusicPlatform.KUGOU?KG_NAMES:a.platform()==MusicPlatform.QISHUI?SODA_NAMES:NAMES)[i]);
            a.palette.text(t,i==feed?ACCENT:MUTED);
            int duration=sameHeader && a.motion()?130:0;
            tabFills[i].setEnterFadeDuration(duration);tabFills[i].setExitFadeDuration(duration);
            t.setSelected(i==feed);
        }
        featured.setVisibility(landing && (sideBySide||cards.getChildCount()>0)?VISIBLE:GONE);
        if(sideBySide)featuredEmpty.setVisibility(cards.getChildCount()==0?VISIBLE:GONE);
        if(!sameHeader && landing && (refresh || cards.getChildCount()==0 && (playlistRequest==null || playlistRequest.isDone()))) loadPlaylists();
        failed=false;
        verificationActions.setVisibility(GONE);
        final boolean accountList=fromProfile && collection>0 && source()==MusicPlatform.QISHUI;
        if(collection>0 && query.isEmpty() && a.isBookmarked(source(),collection)){
            loadPinned(new PinnedCache.Scope(source(),collection),direction);
            return;
        }
        List<Track> cached=!refresh && detail==null && !accountList?pages.get(pageKey):null;
        if(cached!=null){displayResults(cached,direction,sameHeader);return;}
        // Do not collapse a partially scrolled list to one header while waiting for the network.
        setChartLoading(sameHeader);
        if(!sameHeader || songs.isEmpty()){
            songs=Collections.emptyList();
            adapter.notifyDataSetChanged();
            if(!sameHeader)list.setSelection(0);
            status.setText("正在加载音乐…");
            status.setVisibility(VISIBLE);
        }
        final String text=query;
        final long id=collection;
        final int chart=Math.max(0,feed-1);
        boolean personal=landing && feed==0;
        Map<String,Integer> affinity=personal?recentAffinity():Collections.emptyMap();
        MusicPlatform platform=source();
        MusicShare share=MusicShare.parse(text);
        if(platform==MusicPlatform.QISHUI && share!=null && share.shortLink){
            feedRequest=requests.submit(()->{
                try{
                    MusicShare target=Qishui.expand(share);
                    main.post(()->{
                        if(closed || generation!=revision)return;
                        query=target.link;input.setText(query);
                        searchType=target.playlist?CatalogItem.LIST:0;
                        reload(false);
                    });
                }catch(Exception e){main.post(()->{if(!closed && generation==revision)failure(e);});}
            });
            return;
        }
        if(entities()){loadEntities(generation,platform,direction);return;}
        CatalogItem entity=detail;
        feedRequest=requests.submit(()->{
            try {
                CatalogItem.Detail info=entity==null?null:entity.load(platform);
                MusicAccount owner=accountList?MusicAccount.current(platform):null;
                List<Track> result=accountList?Qishui.accountTracks(owner,id):info!=null?info.songs:id==DAILY?CloudMusic.daily(a,platform):
                        personal?recommend(platform,affinity,refresh,batch):
                        landing && platform==MusicPlatform.BILIBILI && chart==0?Bilibili.homeVideos():
                        CloudMusic.songs(platform,chart,id,text);
                main.post(()->{
                    if(closed || generation!=revision)return;
                    if(info!=null)description.setText(info.description);
                    else if(accountList){if(owner!=MusicAccount.current(platform))return;}
                    else if(!result.isEmpty() && result.size()<=500)pages.put(pageKey,result);
                    if(pullToken>=0&&result.isEmpty()&&!songs.isEmpty()){
                        setChartLoading(false);
                        a.notice("没有获取到新内容，保留已有内容");
                    }
                    else displayResults(result,direction,sameHeader);
                    pullDone(pullToken);
                });
            } catch(Exception error){
                main.post(()->{
                    if(closed || generation!=revision)return;
                    if(pullToken>=0&&!songs.isEmpty()){
                        setChartLoading(false);
                        a.notice("刷新未完成，保留已有内容");
                    }else failure(error);
                    pullDone(pullToken);
                });
            }
        });
    }
    private void loadPlaylists(){loadPlaylists(false,-1);}
    private void loadPlaylists(boolean refresh,long pullToken){
        int generation=++featuredRevision;
        MusicPlatform platform=a.platform();
        if(playlistRequest!=null)playlistRequest.cancel(true);
        playlistRequest=requests.submit(()->{
            try {
                List<CloudMusic.Playlist> result=CloudMusic.featured(platform,refresh);
                main.post(()->{
                    if(closed || generation!=featuredRevision)return;
                    if(refresh && platform!=MusicPlatform.BILIBILI && result.size()>1 && cards.getChildCount()>0
                            && result.get(0).id==((CloudMusic.Playlist)cards.getChildAt(0).getTag()).id){
                        List<CloudMusic.Playlist> rotated=new ArrayList<>(result);
                        Collections.rotate(rotated,-Math.min(3,result.size()/2));
                        showFeatured(rotated);
                    }else if(!refresh||!result.isEmpty())showFeatured(result);
                    pullDone(pullToken);
                });
            } catch(Exception ignored){main.post(()->{if(generation==featuredRevision)pullDone(pullToken);});}
        });
    }

    private void showFeatured(List<CloudMusic.Playlist> result){
        int anchor=rail.getScrollY();
        cards.removeAllViews();
        for(CloudMusic.Playlist p:result){
            if(sideBySide){
                LinearLayout item=a.row();item.setGravity(Gravity.CENTER_VERTICAL);
                ImageView art=a.image(12);playlistArtwork(art,p);
                a.add(item,art,54,54,0);
                LinearLayout words=a.column();a.add(item,words,0,WRAP,1);a.margin(words,10,0,8,0);
                TextView name=a.label(p.name,14,INK,true);name.setSingleLine(false);name.setMaxLines(2);
                a.add(words,name,FILL,WRAP,0);
                TextView info=a.label("",12,MUTED,false);a.playlistCredit(info,p,MainActivity.AREA_DISCOVER);
                a.add(words,info,FILL,21,0);
                a.touchFeedback(item,12);item.setFocusable(true);item.setTag(p);
                item.setOnClickListener(v->{openCollection(p);a.enter(list,32,0);a.enter(caption,16,0);});
                a.add(cards,item,FILL,67,0);
                continue;
            }
            LinearLayout card=a.column();
            ImageView art=a.image(14);
            playlistArtwork(art,p);
            int width=a.tablet()?Math.max(124,Math.min(178,(int)((a.contentWidth()-40)/(a.landscape()?5.8:4.45)))):shortPage?88:a.landscape()?94:Math.min(144,Math.max(104,(a.contentWidth()-60)/3));
            a.add(card,a.playableCover(art,()->quickPlay(p)),width,a.landscape()&&!a.tablet()?(shortPage?60:76):width,0);
            TextView name=a.label(p.name,13,INK,false);
            card.setTag(p);a.touchFeedback(card,14);
            name.setSingleLine(false);
            name.setMaxLines(a.landscape()&&!a.tablet()?1:2);
            name.setGravity(Gravity.TOP);
            a.add(card,name,width,a.landscape()&&!a.tablet()?21:40,0);
            a.margin(name,0,shortPage?4:7,0,0);
            TextView info=a.label("",12,MUTED,false);
            a.playlistCredit(info,p,MainActivity.AREA_DISCOVER);
            a.add(card,info,width,20,0);
            card.setOnClickListener(v->{openCollection(p);a.enter(list,32,0);a.enter(caption,16,0);});
            a.add(cards,card,width,WRAP,0);
            a.margin(card,0,0,12,0);
        }
        if(sideBySide){
            featuredEmpty.setVisibility(result.isEmpty()?VISIBLE:GONE);
            if(anchor>0)rail.post(()->rail.scrollTo(0,anchor));
        }
        featured.setVisibility(atFeed() && (sideBySide||!result.isEmpty())?VISIBLE:GONE);
    }

    // Use the same decoded tier as the playlist card, including pinned lists from another provider.
    void playlistBackdrop(Track first){
        if(closed)return;
        boolean online=active && collection!=0;
        String url=online?collectionCover:"";
        String folder=online && bili()?"bili-folder:"+collection:"";
        Bitmap card=folder.isEmpty()?null:cache.get(folder);
        if(card==null&&!folder.isEmpty()&&a.isBookmarked(source(),collection)){
            PinnedCache.Scope pin=new PinnedCache.Scope(source(),collection);
            card=cache.get(pin.coverKey());
        }
        String source=card!=null?folder:first!=null?CoverStore.key(first):url;
        if(first!=null && source.isEmpty())source="illustration:"+first.title.hashCode();
        if(!a.sound().getBoolean("playlistBackground",true))source="";
        if(source.equals(backdropKey))return;
        backdropKey=source;
        int generation=++backdropRevision;
        if(backdropRequest!=null){backdropRequest.cancel(true);backdropRequest=null;}
        if(source.isEmpty()){a.playlistBackground(null,true);return;}
        String key="backdrop:"+source;
        Bitmap ready=cache.get(key);
        if(ready!=null){a.playlistBackground(ready,true);return;}
        a.playlistBackground(null,false);
        Bitmap cached=card!=null?card:cache.get("256:"+source);
        backdropRequest=images.submit(()->{
            Bitmap base=cached!=null?cached:first!=null?CoverStore.load(a,first,256):CoverStore.load(a,url,256);
            if(Thread.currentThread().isInterrupted())return;
            if(base==null && first!=null && first.cloudId==0){
                // Match the generated illustration in the library when there is no embedded picture.
                base=Bitmap.createBitmap(192,192,Bitmap.Config.ARGB_8888);
                MusicArtwork illustration=new MusicArtwork(MusicArtwork.COVER,first.title.hashCode());
                illustration.setBounds(0,0,base.getWidth(),base.getHeight());
                illustration.draw(new android.graphics.Canvas(base));
            }
            if(base==null)return;
            Bitmap blurred=CoverBlur.playlist(base);
            if(blurred==null)return;
            main.post(()->{
                if(closed || generation!=backdropRevision)return;
                cache.put(key,blurred);
                a.playlistBackground(blurred,true);
            });
        });
    }
    void fetchCover(Runnable work){images.execute(work);}
    int coverCacheBytes(){return cache.size();}
    void clearCoverCache(){
        ++backdropRevision;
        if(backdropRequest!=null)backdropRequest.cancel(true);
        backdropKey="";
        a.playlistBackground(null,false);
        cache.evictAll();
        waiting.clear();
    }
    void playlistArtwork(ImageView view,CloudMusic.Playlist playlist){
        boolean folder=playlist.platform==MusicPlatform.BILIBILI&&playlist.cover.isEmpty()&&playlist.count!=0;
        PinnedCache.Scope pin=a.isBookmarked(playlist.platform,playlist.id)?
                new PinnedCache.Scope(playlist.platform,playlist.id):null;
        artwork(view,playlist.cover,playlist.name,256,folder?playlist.id:0,pin);
    }
    private Bitmap firstPinnedCover(PinnedCache.Scope scope){
        List<Track> tracks=pinnedCache.read(scope);
        if(tracks==null)return null;
        for(Track t:tracks){
            if(!t.artworkUrl.isEmpty())return CoverStore.load(a,t.artworkUrl,256);
            if(!t.cachedThumbnail.isEmpty()){
                Bitmap image=CoverStore.cachedThumbnail(a,t.cachedThumbnail);
                if(image!=null)return image;
            }
        }
        return null;
    }
    void artwork(ImageView view,String url,String seed){
        artwork(view,url,seed,256);
    }
    void artwork(ImageView view,String url,String seed,int size){
        artwork(view,url,seed,size,0);
    }
    private void artwork(ImageView view,String url,String seed,int size,long folder){
        artwork(view,url,seed,size,folder,null);
    }
    private void artwork(ImageView view,String url,String seed,int size,long folder,PinnedCache.Scope pin){
        artwork(view,url,seed,size,folder,pin,false);
    }
    private void artwork(ImageView view,String url,String seed,int size,long folder,PinnedCache.Scope pin,boolean preview){
        String imageKey=folder>0?"bili-folder:"+folder:url.isEmpty()?seed:size+":"+url;
        String key=pin!=null&&url.isEmpty()?pin.coverKey():imageKey;
        if(!Objects.equals(view.getTag(),key)){
            view.setTag(key);
            view.setImageDrawable(new MusicArtwork(MusicArtwork.COVER,seed.hashCode()));
        }
        if(closed || pin==null && folder==0 && url.isEmpty())return;
        Bitmap image=cache.get(key);
        if(image!=null){view.setImageBitmap(image);return;}
        if(preview)return; // Detached rows never subscribe or start disk/network artwork work.
        Set<ImageView> targets=waiting.get(key);
        if(targets!=null){targets.add(view);return;}
        Set<ImageView> pending=new HashSet<>();
        pending.add(view);
        waiting.put(key,pending);
        images.execute(()->{
            Bitmap fallback=pin!=null&&url.isEmpty()?firstPinnedCover(pin):null;
            String source=url;
            if(folder>0&&fallback==null)try{source=Bilibili.folderCover(folder);}
            catch(Exception unavailable){ /* Keep the placeholder for an empty or inaccessible folder. */ }
            Bitmap direct=CoverStore.load(a,source,size);
            Bitmap loaded=direct!=null?direct:pin!=null&&!url.isEmpty()?firstPinnedCover(pin):fallback;
            main.post(()->{
                // Clearing the cache detaches old requests, including same-URL replacements.
                if(waiting.get(key)!=pending)return;
                waiting.remove(key);
                if(closed || loaded==null || pin!=null&&!pin.current())return;
                if(direct!=null)cache.put(key,loaded);
                for(ImageView target:pending) if(Objects.equals(target.getTag(),key)){
                    target.setImageBitmap(loaded);
                    a.refreshFrostedArtwork(target);
                }
            });
        });
    }
    private void updateHeart(){
        boolean on=a.isBookmarked(source(),collection);
        saveList.setImageResource(on?R.drawable.heart:R.drawable.outline);
        a.palette.icon(saveList,on?ACCENT:INK);
        saveList.setContentDescription(on?"取消固定":"固定到我的");
    }
    void suspendPinned(){
        if(pinOnlinePoll!=null){main.removeCallbacks(pinOnlinePoll);pinOnlinePoll=null;}
        if(pinRefresh!=null){
            pinRefresh.cancel(true);pinRefresh=null;
        }
    }
    void resumePinned(){
        if(shownPinned!=null&&active&&!pinChecked&&pinOnlinePoll==null&&pinRefresh==null)
            refreshPinned(shownPinned,revision);
    }
    private boolean pinOnline(){
        android.net.ConnectivityManager manager=a.getSystemService(android.net.ConnectivityManager.class);
        if(manager==null)return false;
        try{
            android.net.Network activeNetwork=manager.getActiveNetwork();
            android.net.NetworkCapabilities capabilities=activeNetwork==null?null:manager.getNetworkCapabilities(activeNetwork);
            return capabilities!=null&&capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
        }catch(SecurityException unavailable){return false;}
    }
    private void waitPinOnline(PinnedCache.Scope scope,int expected){
        if(pinOnlinePoll!=null||!stillPinned(scope,expected))return;
        pinOnlinePoll=()->{
            pinOnlinePoll=null;
            if(!stillPinned(scope,expected))return;
            refreshPinned(scope,expected);
        };
        main.postDelayed(pinOnlinePoll,5000L);
    }
    private boolean ownsPinned(PinnedCache.Scope scope,int expected){
        return !closed&&active&&revision==expected&&collection==scope.id&&source()==scope.platform&&
                query.isEmpty()&&scope.current()&&a.isBookmarked(scope.platform,scope.id);
    }
    private boolean stillPinned(PinnedCache.Scope scope,int expected){
        return ownsPinned(scope,expected)&&isShown()&&a.ambientForeground();
    }
    private List<Track> fetchPinned(PinnedCache.Scope scope,boolean accountList,boolean refresh)throws Exception{
        if(!scope.current()||Thread.currentThread().isInterrupted())throw new java.io.InterruptedIOException();
        if(scope.platform==MusicPlatform.QISHUI && refresh)Qishui.expireCollection(scope.id);
        if(accountList)return scope.account==null?Collections.emptyList():Qishui.accountTracks(scope.account,scope.id);
        return CloudMusic.songs(scope.platform,0,scope.id,"");
    }
    private void refreshPinned(PinnedCache.Scope scope,int expected){
        if(!stillPinned(scope,expected)||pinChecked||pinRefresh!=null)return;
        if(!pinOnline()){
            if(songs.isEmpty())status.setText("网络不可用，联网后自动重试");
            waitPinOnline(scope,expected);return;
        }
        final boolean accountList=fromProfile&&scope.platform==MusicPlatform.QISHUI;
        int epoch=pinnedCache.epoch(scope);
        boolean hadRows=!songs.isEmpty();
        // An earlier visit can finish after navigation or reopening the same playlist.
        java.util.concurrent.FutureTask<List<Track>> job=new java.util.concurrent.FutureTask<List<Track>>(
                ()->{
                    List<Track> result=pinSource.fetch(scope,accountList,true);
                    // A partial API response can look empty. Confirm a last-track deletion.
                    if(result.isEmpty()&&hadRows && CloudMusic.playlistSize(
                            new CloudMusic.Playlist(scope.platform,scope.id,"",""))!=0)
                        throw new java.io.IOException("Playlist contents unavailable");
                    return result;
                }){
            @Override protected void done(){
                if(isCancelled())return;
                main.post(()->{
                    if(pinRefresh!=this)return;
                    pinRefresh=null;
                    if(!stillPinned(scope,expected))return;
                    try{
                        List<Track> updated=get();
                        pinChecked=true;
                        a.playlistCount(scope.platform,scope.id,updated.size());
                        pinDisk.execute(()->pinnedCache.write(scope,epoch,updated));
                        if(songs.isEmpty()||!PinnedCache.sameRows(songs,updated)){
                            remember();displayResults(updated,0,false);
                        }
                    }catch(java.util.concurrent.ExecutionException error){
                        if(!pinOnline())waitPinOnline(scope,expected);
                        else{
                            pinChecked=true;
                            if(songs.isEmpty())failure(error.getCause() instanceof Exception?(Exception)error.getCause():error);
                        }
                    }catch(InterruptedException interrupted){Thread.currentThread().interrupt();}
                });
            }
        };
        pinRefresh=job;
        requests.execute(job);
    }
    private void loadPinned(PinnedCache.Scope scope,int direction){
        final int expected=revision;
        songs=Collections.emptyList();adapter.notifyDataSetChanged();
        status.setText("正在读取歌单…");status.setVisibility(VISIBLE);
        feedRequest=pinDisk.submit(()->{
            List<Track> cached=pinnedCache.read(scope);
            main.post(()->{
                if(!ownsPinned(scope,expected))return;
                shownPinned=scope;
                if(cached!=null){
                    a.playlistCount(scope.platform,scope.id,cached.size());
                    displayResults(cached,direction,false);
                }
                resumePinned();
            });
        });
    }
    void pinChanged(CloudMusic.Playlist p,boolean pinned){
        PinnedCache.Scope scope=new PinnedCache.Scope(p.platform,p.id);
        if(!pinned){
            if(shownPinned!=null&&shownPinned.key().equals(scope.key())){suspendPinned();shownPinned=null;}
            pinnedCache.remove(p.platform,p.id);return;
        }
        int epoch=pinnedCache.epoch(scope);
        boolean matching=active&&source()==p.platform&&collection==p.id&&!songs.isEmpty();
        List<Track> visible=matching?new ArrayList<>(songs):null;
        if(matching){
            shownPinned=scope;pinChecked=true;
            pinDisk.execute(()->pinnedCache.write(scope,epoch,visible));
            return;
        }
        requests.submit(()->{
            try{
                if(pinnedCache.read(scope)!=null)return;
                List<Track> rows=pinSource.fetch(scope,false,false);
                if(!Thread.currentThread().isInterrupted()&&!rows.isEmpty())pinDisk.execute(()->{
                    if(pinnedCache.read(scope)==null)pinnedCache.write(scope,epoch,rows);
                });
            }catch(Exception ignored){/* Metadata can be filled on first successful open. */}
        });
    }
    void clearAccountCache(MusicPlatform p){
        suspendPinned();shownPinned=null;pinnedCache.dropPrivate(p);
    }
    void openCollection(CloudMusic.Playlist p){
        fromProfile=false;searchFromProfile=false;previousCollection=0;profile=false;detail=null;returnQuery="";
        searching=false;showSearch();input.setText("");
        query="";collectionSource=p.platform;collection=p.id;collectionName=p.name;collectionCover=p.cover;slide=0;
        if(started)reload(false);
    }
    void lookupCount(CloudMusic.Playlist p){
        String key=p.platform.name()+":"+p.id;
        if(!counts.add(key))return;
        requests.submit(()->{
            try{
                int n=CloudMusic.playlistSize(p);
                if(n>=0)main.post(()->{if(!closed)a.playlistCount(p.platform,p.id,n);});
            }catch(Exception unavailable){ /* Opening a playlist also updates its count. */ }
        });
    }
    void daily(List<Track> tracks){
        pages.put(listKey(a.platform(),DAILY),tracks);
        a.openCollection(new CloudMusic.Playlist(a.platform(),DAILY,KugouApi.publicFeed(a.platform())?"今日精选":"每日推荐",tracks.get(0).artworkUrl));
    }
    void cancelHome(){
        homeRevision++;
        if(homeDaily!=null)homeDaily.cancel(true);
        if(homeSongs!=null)homeSongs.cancel(true);
        if(homeLists!=null)homeLists.cancel(true);
        pages.remove(listKey(a.platform(),DAILY));
    }
    // Snapshot the visible batch on the UI thread before refreshing the cards in parallel.
    private static final class RecommendationBatch {
        final Set<Long> previous=new LinkedHashSet<>();
        final long playlist;
        RecommendationBatch(List<Track> tracks,android.view.ViewGroup cards,MusicPlatform platform){
            if(tracks!=null)for(Track t:tracks)previous.add(t.id);
            int count=cards.getChildCount();
            // Bilibili cards are the user's folders, not recommendation sources.
            playlist=count==0 || platform==MusicPlatform.BILIBILI?0:
                    ((CloudMusic.Playlist)cards.getChildAt(ThreadLocalRandom.current().nextInt(count)).getTag()).id;
        }
    }
    private List<Track> recommend(MusicPlatform platform,Map<String,Integer> affinity,boolean refresh,
                                  RecommendationBatch batch)throws Exception{
        boolean dailyAvailable=MusicAccount.saved(platform) && platform!=MusicPlatform.BILIBILI;
        // Keep the original daily order on first visit. Pulls sample a recommendation playlist instead.
        if(batch==null && dailyAvailable){
            try{
                List<Track> daily=CloudMusic.daily(a,platform);
                if(!daily.isEmpty())return daily;
            }catch(Exception unavailable){if(Thread.currentThread().isInterrupted())throw unavailable;}
        }
        List<Track> pool=new ArrayList<>();
        try{
            long id=batch==null?0:batch.playlist;
            if(batch==null){
                List<CloudMusic.Playlist> picks=CloudMusic.featured(platform,refresh);
                if(!picks.isEmpty())id=picks.get(ThreadLocalRandom.current().nextInt(picks.size())).id;
            }
            if(id>0)pool.addAll(CloudMusic.songs(platform,0,id,""));
        }catch(Exception unavailable){if(Thread.currentThread().isInterrupted())throw unavailable;}
        if(batch!=null && dailyAvailable && pool.stream().allMatch(t->batch.previous.contains(t.id))){
            try{pool.addAll(CloudMusic.daily(a,platform));}
            catch(Exception unavailable){if(Thread.currentThread().isInterrupted())throw unavailable;}
        }
        if(pool.isEmpty())pool.addAll(platform==MusicPlatform.BILIBILI?
                Bilibili.homeVideos():CloudMusic.songs(platform,1,0,""));
        return rankRecommendations(pool,affinity,batch==null?Collections.emptySet():batch.previous);
    }
    static List<Track> rankRecommendations(List<Track> pool,Map<String,Integer> affinity,Set<Long> previous){
        Set<Long> seen=new HashSet<>();
        pool.removeIf(t->!seen.add(t.id));
        Collections.shuffle(pool);
        pool.sort(Comparator.comparing((Track t)->previous.contains(t.id))
                .thenComparing(Comparator.comparingInt((Track t)->affinity.getOrDefault(t.artist,0)).reversed()));
        if(pool.size()>1 && !previous.isEmpty() && pool.get(0).id==previous.iterator().next())
            Collections.swap(pool,0,1);
        return new ArrayList<>(pool.subList(0,Math.min(pool.size(),40)));
    }
    void requestHome(boolean needDaily,boolean needSongs,boolean needLists,DailyHome home){
        int generation=homeRevision;
        MusicPlatform platform=a.platform();
        if(needDaily)homeDaily=homeTracks(platform,generation,true,home);
        if(needSongs)homeSongs=homeTracks(platform,generation,false,home);
        if(needLists)homeLists=requests.submit(()->{
            try{
                List<CloudMusic.Playlist> result=CloudMusic.featured(platform);
                main.post(()->{if(!closed && generation==homeRevision)home.onlineLists(result);});
            }catch(Exception error){main.post(()->{if(!closed && generation==homeRevision)home.listsFailed(error);});}
        });
    }
    private Future<?> homeTracks(MusicPlatform platform,int generation,boolean daily,DailyHome home){
        return requests.submit(()->{
            try{
                List<Track> result=daily?CloudMusic.daily(a,platform):platform==MusicPlatform.BILIBILI?
                        Bilibili.homeVideos():CloudMusic.songs(platform,0,0,"");
                main.post(()->{
                    if(!closed && generation==homeRevision)
                        home.onlineSongs(result,daily || KugouApi.publicFeed(platform) && !result.isEmpty());
                });
            }catch(Exception error){main.post(()->{
                if(!closed && generation==homeRevision)home.songsFailed(daily,error);
            });}
        });
    }
    void parts(Track song,boolean inline){
        cancelSelection();
        if(player==null || closed)return;
        int ticket=++selection;loading=song.id;adapter.notifyDataSetChanged();
        selectionRequest=requests.submit(()->{
            try{
                List<Track> result=Bilibili.parts(song);
                main.post(()->{
                    if(closed || ticket!=selection || player==null)return;
                    cancelSelection();
                    a.partOptions(song,result,inline);
                });
            }catch(Exception unavailable){main.post(()->{
                if(!closed && ticket==selection){
                    cancelSelection();
                    if(inline && player!=null){
                        List<Track> local=new ArrayList<>();
                        for(Track t:player.catalogQueue(song))if(t.isBili() && t.mid.equals(song.mid) && !t.mediaMid.isEmpty())local.add(t);
                        local.sort(Comparator.comparingInt(t->t.songType));
                        if(local.size()>1){a.partOptions(song,local,true);return;}
                    }
                    a.notice("无法读取分P，请检查网络或视频权限");
                }
            });}
        });
    }
    private Track cachedSong(List<Track> tracks){
        if(PlaybackCache.enabled(a))for(Track item:tracks){
            if(Thread.currentThread().isInterrupted())return null;
            if(PlaybackCache.available(a,item))return item;
        }
        return null;
    }
    ListenList listeningList(){
        return active && collection>0 && detail==null?new ListenList(source().name(),collection,collectionName,collectionCover):null;
    }
    private void play(Track song){play(song,songs);}
    void playFirstAvailable(List<Track> mix){
        if(!mix.isEmpty())play(mix.get(0),mix,true);
    }
    void play(Track song,List<Track> current){
        if(!a.expandCurrent(song))play(song,current,false);
    }
    void quickPlay(CloudMusic.Playlist p){
        if(player==null||!player.ready())return;
        cancelSelection();
        int token=++selection;
        loading=Long.MIN_VALUE;
        a.notice("正在读取《"+p.name+"》");
        selectionRequest=requests.submit(()->{
            List<Track> fetched;
            try{fetched=CloudMusic.songs(p.platform,0,p.id,"");}
            catch(Exception unavailable){fetched=null;}
            List<Track> tracks=fetched;
            main.post(()->{
                if(closed||token!=selection)return;
                loading=0;
                if(!active&&!a.homeShowing())return;
                if(tracks==null||tracks.isEmpty()){a.notice("没有可播放的歌曲，请打开歌单查看");return;}
                play(tracks.get(0),tracks,true,new ListenList(p.platform.name(),p.id,p.name,p.cover));
            });
        });
    }
    private void play(Track song,List<Track> current,boolean any){
        play(song,current,any,listeningList());
    }
    private void play(Track song,List<Track> current,boolean any,ListenList origin){
        if(player==null || !player.ready() || loading==song.id)return;
        a.dismissKeyboard();
        cancelSelection();

        if(song.isBili() || song.platform.additional() || player.match(song)!=null){
            player.playCatalog(current,song,any,origin);
            return;
        }
        int request=++selection;
        loading=song.id;
        if(!active)a.notice("正在连接"+song.platform.title+"…");
        adapter.notifyDataSetChanged();
        selectionRequest=requests.submit(()->{
            try{
                // Offline replay must be able to enter the queue without a catalog request.
                if(PlaybackCache.available(a,song)){
                    main.post(()->{
                        if(closed || request!=selection || (!active && !a.homeShowing()) || player==null)return;
                        cancelSelection();player.playCatalog(current,song,any,origin);
                    });
                    return;
                }
                // Large playlists resolve subsequent tracks on demand instead of sending thousands of IDs.
                int start=Math.max(0,current.indexOf(song));
                List<Track> batch=current.size()<=40?current:current.subList(start,Math.min(start+40,current.size()));
                Map<Long,Quality.Source> urls=CloudMusic.streams(a,batch,Quality.target(a,song));
                Track fallback=any && urls.isEmpty()?cachedSong(current):null;
                main.post(()->{
                    if(closed || request!=selection || (!active && !a.homeShowing()) || player==null)return;
                    cancelSelection();
                    if(any){
                        for(Track item:batch)if(urls.containsKey(item.cloudId) || player.match(item)!=null){
                            player.playOnline(current,urls,item,batch,origin);return;
                        }
                        for(Track item:current)if(player.match(item)!=null){player.playCatalog(current,item,true,origin);return;}
                        if(fallback!=null){player.playCatalog(current,fallback,true,origin);return;}
                        a.notice("这组歌曲暂时没有可用音源，试试换一批");
                    }else if(urls.containsKey(song.cloudId)) player.playOnline(current,urls,song,batch,origin);
                    else a.platforms().unavailable(song);
                });
            }catch(Exception unavailable){
                Track fallback=any?cachedSong(current):null;
                main.post(()->{
                    if(closed || request!=selection)return;
                    if(fallback!=null && player!=null){cancelSelection();player.playCatalog(current,fallback,true,origin);return;}
                    cancelSelection();
                    if(any && player!=null)for(Track item:current)if(player.match(item)!=null){player.playCatalog(current,item,true,origin);return;}
                    a.notice("无法连接在线音源，请稍后重试");
                });
            }
        });
    }
    void cancelSelection(){
        if(loading==0)return;
        if(selectionRequest!=null)selectionRequest.cancel(true);
        ++selection;
        loading=0;
        adapter.notifyDataSetChanged();
    }
    void openSong(Track song){
        if(song.platform==MusicPlatform.KUGOU && song.mid.startsWith("kg:")){
            requests.submit(()->{
                try{
                    Track exact=Kugou.publicRecording(song);
                    main.post(()->{if(!closed)openSong(exact);});
                }catch(Exception error){main.post(()->{if(!closed)a.notice("酷狗未提供这条录音的公开链接");});}
            });
            return;
        }
        if(song.platform==MusicPlatform.KUGOU && a.platforms().kugouAccount()){
            a.platforms().kugouWeb("song",song.mid);return;
        }
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse(song.platform.link(song.cloudId,song.mid))));
        }catch(ActivityNotFoundException e){
            a.notice("未找到可以打开链接的应用");
        }
    }
    void close(){
        closed=true;
        requests.shutdownNow();
        images.shutdownNow();pinDisk.shutdown();
        waiting.clear();
        cache.evictAll();
    }
    private int lastDownloadVersion=-1;
    void refreshDownloads(){
        if(player==null||player.downloadVersion()==lastDownloadVersion)return;
        lastDownloadVersion=player.downloadVersion();
        for(int i=0;i<list.getChildCount();i++)
            if(list.getChildAt(i) instanceof SongRow)((SongRow)list.getChildAt(i)).downloadBadge();
    }
    private final class SongRow extends LinearLayout {
        final ImageView art=a.image(9);
        final TextView name=a.label("",16,INK,true), by=a.label("",13,MUTED,false);
        final ImageButton external=a.icon(R.drawable.more,"歌曲操作",v->a.options((Track)getTag()));
        final DownloadGlyph downloadIcon=new DownloadGlyph(a);
        final ImageButton download=a.icon(R.drawable.download,"下载",v->{
            a.bounce(v);
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            Track song=(Track)getTag();
            if(song.platform==MusicPlatform.QISHUI)a.options(song);
            else if(player!=null){
                DownloadLedger.State state=player.downloadState(song);
                if(state==DownloadLedger.State.COMPLETE||state==DownloadLedger.State.QUEUED||
                        state==DownloadLedger.State.RUNNING)a.downloadHistory();
                else player.download(song);
            }
        });
        final ImageButton next=a.icon(R.drawable.add_next,"下一首播放",v->{if(player!=null)player.enqueueSongs(Collections.singletonList((Track)getTag()),true,listeningList());});
        final TextView duration=a.tablet()?a.label("",14,MUTED,false):null;
        final TextView check;
        SongRow(){
            super(a);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(a.dp(18),a.dp(8),a.dp(6),a.dp(8));
            a.add(this,art,48,48,0);
            LinearLayout meta=a.column();
            a.add(meta,name,FILL,25,0);
            a.add(meta,by,FILL,21,0);
            a.add(this,meta,0,WRAP,1);
            a.margin(meta,12,0,8,0);
            if(duration!=null){duration.setGravity(Gravity.CENTER);a.add(this,duration,76,48,0);}
            int size=getResources().getConfiguration().screenWidthDp<370?38:44;
            for(ImageButton action:new ImageButton[]{download,next,external}){
                a.palette.icon(action,MUTED);action.setFocusable(false);a.pad(action,10,10);
                a.add(this,action,size,48,0);
            }
            check=a.selection.marker(this);
            a.palette.icon(download,null);download.setImageDrawable(downloadIcon);
            a.palette.bind(download,View::invalidate);
        }
        void downloadBadge(){
            Track song=(Track)getTag();
            DownloadLedger.State state=player==null||song==null?null:player.downloadState(song);
            downloadIcon.entry(song==null?0L:song.id,player==null||song==null?null:player.downloadEntry(song));
            download.setContentDescription(song!=null&&song.platform==MusicPlatform.QISHUI?"查看汽水音乐下载权限":
                    state==DownloadLedger.State.COMPLETE?"下载完成，查看记录":
                    state==DownloadLedger.State.RUNNING?"正在下载，查看记录":
                    state==DownloadLedger.State.QUEUED?"等待下载，查看记录":
                    state==DownloadLedger.State.FAILED?"下载失败，重试":"下载");
            download.invalidate();
        }
        void setPending(boolean pending){
            external.setEnabled(!pending);download.setEnabled(!pending);next.setEnabled(!pending);
            setAlpha(pending?.6f:1f);
        }
        void bind(Track song){bind(song,false);}
        void bind(Track song,boolean preview){
            setPending(changingChart);
            a.sizeThumbnail(art,song,48);
            if(preview)a.frostThumbnail(art,song);else a.thumbnail(art,song);
            setTag(song);a.landscapeSongTitle(name,song);
            a.selection.bind(check,song);
            int actions=a.selection.active()?0:a.sound().getInt("quickActions",7);
            download.setVisibility((actions&1)!=0?VISIBLE:GONE);
            downloadBadge();
            next.setVisibility((actions&2)!=0?VISIBLE:GONE);
            external.setVisibility((actions&4)!=0?VISIBLE:GONE);
            int area=collectionArea();
            a.palette.text(name,song.id==highlighted?ACCENT:INK);
            String credit;
            if(duration!=null)duration.setText(song.duration>0?MainActivity.time(song.duration):"");
            if(song.id==loading)credit="正在连接音源…";
            else if(!a.landscape()||a.tablet())credit=song.artist+(song.isBili()&&!a.tablet()?" · "+MainActivity.time(song.duration):"")+(song.album.isEmpty()?"":" · "+song.album);
            else{
                credit=song.isBili()?MainActivity.time(song.duration):"";
                if(!song.album.isEmpty())credit+=(credit.isEmpty()?"":" · ")+song.album;
            }
            a.songCredit(by,song,credit,area);
            external.setContentDescription("歌曲操作");
            external.setTag(song);
        }
    }
    private final class SongAdapter extends BaseAdapter implements PlaylistHeader.PreviewSource {
        public int getCount(){return matches.isEmpty()?songs.size():matches.size();}
        public Object getItem(int i){return matches.isEmpty()?songs.get(i):matches.get(i);}
        public long getItemId(int i){return i<0 || i>=getCount()?AdapterView.INVALID_ROW_ID:matches.isEmpty()?songs.get(i).id:matches.get(i).id;}
        public int getViewTypeCount(){return 2;}
        public int getItemViewType(int i){return matches.isEmpty()?0:1;}
        @Override public boolean canFrostPreview(Object row,Object successor){
            if(matches.isEmpty())return PlaylistHeader.PreviewSource.super.canFrostPreview(row,successor);
            // The public-facing profile playlist section uses ResultRow, not
            // SongRow. Its subtitle and heart must cross the same boundary.
            return profile && row instanceof CatalogItem && successor instanceof CatalogItem &&
                    ((CatalogItem)row).type==CatalogItem.LIST && ((CatalogItem)successor).type==CatalogItem.LIST;
        }
        @Override public View bindFrostPreview(int i,View recycled){
            if(changingChart||i<0)return null;
            if(!matches.isEmpty()){
                if(!profile||i>=matches.size()||matches.get(i).type!=CatalogItem.LIST)return null;
                ResultRow row=recycled instanceof ResultRow?(ResultRow)recycled:new ResultRow();
                row.bind(matches.get(i),true);return row;
            }
            if(i>=songs.size())return null;
            SongRow row=recycled instanceof SongRow?(SongRow)recycled:new SongRow();
            row.bind(songs.get(i),true);
            return row;
        }
        public View getView(int i,View recycled,ViewGroup parent){
            if(!matches.isEmpty()){
                ResultRow result=recycled instanceof ResultRow?(ResultRow)recycled:new ResultRow();
                result.bind(matches.get(i));return result;
            }
            SongRow row=recycled instanceof SongRow?(SongRow)recycled:new SongRow();
            row.bind(songs.get(i));
            return row;
        }
    }
}
