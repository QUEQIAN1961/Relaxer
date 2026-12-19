package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int MUSIC = 10, LRC = 11, BANK = 12, MIDI = 13, FOLDER = 14, FONT=15, MUSIC_TREE=16, DOWNLOAD_TREE=17, FILL = -1, WRAP = -2;
    private static final int HOME = 0, DISCOVER = 1, LIBRARY = 2, PLAYLISTS = 3, DOWNLOADS = 4, SEARCH = 5, STATS=6;
    private static final int AVATAR=21,PROFILE_CARD=22;
    private static final int TRACKS = 0, ALBUMS = 1, ARTISTS = 2;
    private static final String[] CATEGORIES = {"歌曲", "专辑", "歌手"};
    private static final int[] MODES = {R.drawable.seq, R.drawable.repeat, R.drawable.one, R.drawable.shuffle};
    private static final int[] NAV_ICONS = {R.drawable.home, R.drawable.discover, R.drawable.mine, R.drawable.playlists};
    private static final String[] DESTINATIONS = {"首页", "发现", "我的","自定义歌单"};
    DockPreferences dockPrefs;
    private String dockRoute="";
    private int dockDirection;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService art = Executors.newSingleThreadExecutor();
    private final SongCovers songCovers=new SongCovers(this);
    private final List<Track> rows = new ArrayList<>();
    private final List<Uri> selected = new ArrayList<>();
    private Uri selectedFolder, previousFolder;
    private final List<String> groupNames = new ArrayList<>();
    private final Map<String,List<Track>> groups = new LinkedHashMap<>();
    private final TrackAdapter adapter = new TrackAdapter();
    private final java.util.function.Predicate<View> frostSong=child->child instanceof SwipeRow;
    private final TextView[] tabs = new TextView[3];
    private final LinearLayout[] destinations = new LinearLayout[DESTINATIONS.length];
    private final ImageView[] navIcon = new ImageView[DESTINATIONS.length];
    private final TextView[] navText = new TextView[DESTINATIONS.length];
    private DiscoverView discover;
    private SearchPanel finder;
    SongSelection selection;
    private ImageButton listMenu;
    private SettingsView settings;
    private SideMenu menu;
    private PlatformPanel platforms;
    private ImageButton homePlatform;
    private int searchOrigin, searchTop, searchOffset, settingsEntry=-1;
    private boolean searchHistory, returnPlayer;
    private String searchGroup;
    private int savedSettings, savedSettingsY, groupTop, groupOffset;
    private long lastVersion=-1;
    private TextView tip;
    private SharedPreferences preferences;
    private Typeface customFont;
    private PlayerService service;
    private boolean bound, dragging, expanded, showLyrics, history, alphabetical, keyboard;
    private boolean searchIme;
    private long lyricTrack;
    private Uri lyricUri;
    private int page, category;
    private Boolean previousHomeDestination;
    private String group;
    private LinearLayout libraryBody;
    private PlaylistSummary playlistSummary;
    private ListView groupList;
    private BaseAdapter groupAdapter;
    private Lyrics displayedLyrics;
    private FrameLayout root;
    private FrameLayout browser;
    private PlaybackBar bottomBar;
    private LinearLayout library, details, mini, dock, categories, resultsHeader, searchBar;
    private boolean playerTransition;
    private LinearLayout header, empty, bar, controls;
    private DailyHome home;
    private PlaylistView playlists;
    private int collectionOrigin=DISCOVER,historyOrigin=HOME,downloadOrigin=PLAYLISTS;
    private DownloadHistoryView downloadPage;
    private ListeningPage stats;
    private ProfileEditor profileEditor;
    private int statsOrigin;
    private boolean fromStats;
    private ImageButton headerSearch;
    private ListView songs;
    private LyricView lines;
    private ImageButton portraitLike;
    private ImageButton transport, miniPlay, mode, sort, goBack, importButton, menuButton;
    private ImageButton detailMenu;
    private ImageView cover, thumb, emptyArt;
    private TextView heading, title, artist, elapsed, total, intro, sub, emptyTitle, emptyText, counter;
    private TextView lyricLink;
    private View addFirst, clearSearch;
    private LinearLayout playAll;
    Appearance palette;
    private AppearanceMode appearance;
    private ThemeBackdrop browseBackground;
    private boolean lightingResumed,lightingFocused;
    private GradientDrawable playerBackground;
    private PlayerVideo picture;
    private Bitmap backgroundArt;
    private java.util.concurrent.Future<?> blurTask;
    private int blurRevision;
    void refreshBlur(){
        int request=++blurRevision;
        if(blurTask!=null)blurTask.cancel(true);
        Bitmap source=currentArt;
        if(source==null || !preferences.getBoolean("coverBackground",true)){
            backgroundArt=null;playerBackground.invalidateSelf();return;
        }
        blurTask=art.submit(()->{
            Bitmap blurred=CoverBlur.create(source);
            if(blurred==null)return;
            handler.post(()->{
                if(isDestroyed() || request!=blurRevision || currentArt!=source)return;
                backgroundArt=blurred;
                playerBackground.invalidateSelf();
            });
        });
    }
    private final class PlayerBackground extends GradientDrawable {
        private final Paint brush=new Paint(Paint.FILTER_BITMAP_FLAG|Paint.DITHER_FLAG);
        @Override public void draw(Canvas canvas){
            super.draw(canvas);
            if(backgroundArt==null || !preferences.getBoolean("coverBackground",true))return;
            Rect bounds=getBounds();
            float scale=Math.max(bounds.width()/(float)backgroundArt.getWidth(),bounds.height()/(float)backgroundArt.getHeight());
            float halfW=backgroundArt.getWidth()*scale*.5f,halfH=backgroundArt.getHeight()*scale*.5f;
            brush.setAlpha(60);
            canvas.drawBitmap(backgroundArt,null,new RectF(bounds.exactCenterX()-halfW,bounds.exactCenterY()-halfH,
                    bounds.exactCenterX()+halfW,bounds.exactCenterY()+halfH),brush);
        }
    }
    private int coverTone;
    private TabletNav tabletNav;
    private int railDirection;
    private TextView miniElapsed,miniTotal;
    private SeekBar miniSeek;
    private boolean miniDragging;
    private LinearLayout miniStrip,miniTrack,miniInfo;
    private ImageView outgoingMini;
    private boolean switchingMini;
    private boolean inlineTimeline;
    private int timelineIndex;
    private EditText search;
    private SeekBar seek;
    private FrameLayout lyricPane;
    private boolean pendingArt;
    private Bitmap currentArt;
    private long currentId = -1;
    private Dialog sheet;
    private QueuePanel queuePanel;
    private VideoPartsPanel partsPanel,inlineParts;
    private FrameLayout mediaLayer,partsLayer;
    private long videoOverride;
    private boolean showingParts;
    private final SwipeRow.Group songActions=new SwipeRow.Group();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("sound",MODE_PRIVATE);
        if(!preferences.contains("songAreas") && preferences.contains("songScopes"))
            preferences.edit().putInt("songAreas",3|((preferences.getInt("songScopes",7)&7)<<2)).apply();
        if(preferences.contains("fontName")){
            try{customFont=Typeface.createFromFile(new java.io.File(getFilesDir(),"interface.font"));}
            catch(RuntimeException corrupt){preferences.edit().remove("fontName").apply();}
        }
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        dockPrefs=new DockPreferences(preferences);
        int launch=preferences.getInt("launchTab",0);
        page=launch==2?PLAYLISTS:launch==1?DISCOVER:HOME;
        if (state != null) {
            dockRoute=state.getString("dockRoute","");
            page = state.getInt("page");
            category = state.getInt("category");
            group = state.getString("group");
            alphabetical = state.getBoolean("alphabetical");
            history = state.getBoolean("history");
            expanded = state.getBoolean("expanded");
            showLyrics = state.getBoolean("lyrics");
            lyricTrack = state.getLong("lyricTrack");
            searchOrigin=state.getInt("from");
            searchHistory=state.getBoolean("fromHistory");
            searchGroup=state.getString("fromGroup");
            searchTop=state.getInt("fromTop");
            searchOffset=state.getInt("fromOffset");
            returnPlayer=state.getBoolean("returnPlayer");
            settingsEntry=state.getInt("settingsEntry",-1);
            savedSettings=state.getInt("savedSettings");
            savedSettingsY=state.getInt("savedSettingsY");
            groupTop=state.getInt("groupTop");
            groupOffset=state.getInt("groupOffset");
        }
        platforms=new PlatformPanel(this);
        appearance=AppearanceMode.read(preferences.getString("appearance",""));
        palette=new Appearance(appearance,getResources().getConfiguration(),platform());
        palette.systemBars(getWindow());
        root = new FrameLayout(this);
        browser=new FrameLayout(this);
        LinearLayout workspace=column();
        browser.addView(workspace,new FrameLayout.LayoutParams(FILL,FILL));
        if(sideRail()){
            tabletNav=new TabletNav(this);
            dock=tabletNav;
            browser.addView(dock,new FrameLayout.LayoutParams(dp(railWidth()),FILL,Gravity.LEFT));
        }
        root.addView(browser,new FrameLayout.LayoutParams(FILL,FILL));
        browseBackground=new ThemeBackdrop(palette,dp(252));
        root.setBackground(browseBackground);
        FrameLayout pages=new FrameLayout(this);
        add(workspace,pages,FILL,0,1);
        if(state!=null){
            collectionOrigin=state.getInt("collectionOrigin",DISCOVER);
            historyOrigin=state.getInt("historyOrigin",HOME);
            statsOrigin=state.getInt("statsOrigin",HOME);
            fromStats=state.getBoolean("fromStats");
            downloadOrigin=state.getInt("downloadOrigin",PLAYLISTS);
        }
        selection=new SongSelection(this);
        workspace.addView(selection.top,0,new LinearLayout.LayoutParams(FILL,dp(topHeight())));
        add(workspace,selection,FILL,WRAP,0);
        buildLibrary();
        home=new DailyHome(this,state);
        add(library,home,FILL,0,1);
        ((LinearLayout.LayoutParams)home.getLayoutParams()).rightMargin=-home.picksBleedPx();
        playlists=new PlaylistView(this,state);
        add(library,playlists,FILL,0,1);
        downloadPage=new DownloadHistoryView(this,state);
        add(library,downloadPage,FILL,0,1);
        stats=new ListeningPage(this,state);
        add(library,stats,FILL,0,1);
        if(tablet()){
            pad(library,gutter(),0);
            library.setClipToPadding(false);
            ((PlaylistHeader)header).extendSurface(dp(gutter()));
        }
        pages.addView(library,new FrameLayout.LayoutParams(FILL,FILL));
        discover = new DiscoverView(this, state,playlists.profileEntry);
        add(library, discover, FILL, 0, 1);
        if(tablet()){
            margin(discover,-gutter(),0,-gutter(),0);
            pad(discover,gutter(),0);
            discover.setClipToPadding(false);
        }
        settings=new SettingsView(this,state);
        settings.setClickable(true);
        pages.addView(settings,new FrameLayout.LayoutParams(FILL,FILL));
        settings.setVisibility(settingsActive()?View.VISIBLE:View.GONE);
        bottomBar=new PlaybackBar(this);
        bottomBar.setBackground(rounded(BAR,0));
        add(workspace, bottomBar, FILL, WRAP, 0);
        buildMini();
        if(!sideRail())buildDock();
        bottomBar.bind(dock,mini,settings);
        buildDetails();
        finder=new SearchPanel(this);
        root.addView(finder,new FrameLayout.LayoutParams(FILL,FILL));
        menu=new SideMenu(this,root,state);
        setContentView(menu);
        refreshStatusBar();
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets safe=insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                // In immersive mode Android can expose the navigation/task bar
                // a frame before or after the IME. It overlays the app.
                if(immersiveMode()){
                    int bottom=insets.getInsets(WindowInsets.Type.displayCutout()).bottom;
                    safe=Insets.of(safe.left,safe.top,safe.right,bottom);
                }
                Insets ime=insets.getInsets(WindowInsets.Type.ime());
                // Search is a separate overlay. Keep the browser at its original
                // height until the keyboard has fully left, even after submit.
                searchIme=(finder.open() || searchIme) && (insets.isVisible(WindowInsets.Type.ime()) || ime.bottom>safe.bottom);
                Insets b=searchIme?safe:Insets.max(safe,ime);
                finder.setPadding(0,0,0,searchIme?Math.max(0,ime.bottom-safe.bottom):0);
                v.setPadding(b.left, b.top, b.right, b.bottom);
                menu.safeArea(b.left,b.top,b.bottom);
                if(Build.VERSION.SDK_INT>=35){
                    Insets taps=insets.getInsets(WindowInsets.Type.tappableElement());
                    Insets nav=Insets.min(taps,insets.getInsets(WindowInsets.Type.navigationBars()));
                    palette.buttonNavigation(getWindow(),!nav.equals(Insets.NONE));
                    menu.navigationArea(nav.left,nav.right,nav.bottom);
                }
                browseBackground.insets(0,b.bottom);
                boolean oldKeyboard = keyboard;
                keyboard = insets.isVisible(WindowInsets.Type.ime());
                updateChrome();
                if (oldKeyboard != keyboard && page == SEARCH) filter();
                return insets;
            });
        }else{
            View decor=getWindow().getDecorView();
            decor.setSystemUiVisibility(decor.getSystemUiVisibility()|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
            root.setOnApplyWindowInsetsListener((v,insets)->{
                int left=insets.getSystemWindowInsetLeft(),right=insets.getSystemWindowInsetRight();
                int top=insets.getSystemWindowInsetTop();
                if(Build.VERSION.SDK_INT>=28&&insets.getDisplayCutout()!=null){
                    DisplayCutout cutout=insets.getDisplayCutout();
                    top=Math.max(top,cutout.getSafeInsetTop());left=Math.max(left,cutout.getSafeInsetLeft());right=Math.max(right,cutout.getSafeInsetRight());
                }
                v.setPadding(left,top,right,0);
                menu.safeArea(left,top,right);
                updateChrome();
                return insets;
            });
            getWindow().setStatusBarColor(Color.TRANSPARENT);
        }
        if(state==null && launch==DockPreferences.CUSTOM && dockPrefs.enabled()){
            dockRoute=dockPrefs.key();
            if(dockRoute.startsWith("local:")){
                page=PLAYLISTS;
                playlists.selected=Long.parseLong(dockRoute.substring(6));
            }else{
                Object target=playlists.dockTarget(dockRoute);
                if(target instanceof CloudMusic.Playlist){
                    collectionOrigin=PLAYLISTS;page=DISCOVER;
                    discover.openCollection((CloudMusic.Playlist)target);
                }else dropDockPlaylist();
            }
        }
        if (state != null) search.setText(state.getString("query", ""));
        updateChrome();
        filter();
        if(state!=null && state.containsKey("searchDraft") && !expanded && !settingsActive()){
            String draft=state.getString("searchDraft","");
            if(page==DISCOVER)discover.restoreSearch(draft);
            else if(page==SEARCH)finder.show(searchBar,null,true,false,draft);
            else{
                boolean both=homePlatform.getVisibility()==View.VISIBLE && !onDockPlaylist();
                finder.show(header,both?homePlatform:null,state.getBoolean("localDraft"),both,draft);
            }
        }
        if(state==null)receiveShare(getIntent());
        else if(getLastNonConfigurationInstance() instanceof ProfileEditor.Draft){
            profileEditor=new ProfileEditor(this,(ProfileEditor.Draft)getLastNonConfigurationInstance(),art);
        }else if(state.getBoolean("qishuiOptions")){
            root.post(()->{if(!isFinishing() && !isDestroyed())platforms.qishuiOptions();});
        }else if(getLastNonConfigurationInstance() instanceof PlatformPanel.MusicScan){
            PlatformPanel.MusicScan previous=(PlatformPanel.MusicScan)getLastNonConfigurationInstance();
            root.post(()->{if(!isFinishing() && !isDestroyed())platforms.resumeScan(previous);});
        }
    }
    @Override public Object onRetainNonConfigurationInstance(){
        if(profileEditor!=null)return profileEditor.retain();
        return platforms.activeScan();
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        receiveShare(intent);
    }
    private void receiveShare(Intent intent){
        if(intent==null || !Intent.ACTION_SEND.equals(intent.getAction()) || !"text/plain".equals(intent.getType()))return;
        CharSequence raw=intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
        MusicShare share=raw!=null && raw.length()<=8192?MusicShare.parse(raw.toString()):null;
        if(share==null){notice("未识别到酷狗或汽水的公开歌曲、歌单链接");return;}
        acceptShare(share);
    }
    void acceptShare(MusicShare share){
        String source=share.provider.title;
        boolean switchPlatform=platform()!=share.provider;
        String kind=share.shortLink?"分享内容":share.playlist?"歌单":"歌曲";
        confirm("来自"+source+"的"+kind,(switchPlatform?"切换到"+source+"，":"")+"查看公开"+kind+"。当前播放和队列会保留。",
                switchPlatform?"切换并查看":"查看",()->{
                    finder.dismiss();menu.dismiss();
                    if(settingsActive())closeSettings();
                    if(expanded)expand(false);
                    discover.resetCollection();
                    if(switchPlatform)platforms.select(share.provider);
                    runSearch(share.link,false);
                });
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("qishuiOptions",platforms.qishuiVisible());
        finder.save(state);
        discover.save(state);
        settings.save(state);
        menu.save(state);
        playlists.save(state);home.save(state);
        state.putString("dockRoute",dockRoute);
        state.putInt("collectionOrigin",collectionOrigin);
        state.putInt("historyOrigin",historyOrigin);
        state.putInt("statsOrigin",statsOrigin);state.putBoolean("fromStats",fromStats);stats.save(state);
        state.putInt("downloadOrigin",downloadOrigin);downloadPage.save(state);
        state.putInt("from",searchOrigin);
        state.putBoolean("fromHistory",searchHistory);
        state.putString("fromGroup",searchGroup);
        state.putInt("fromTop",searchTop);
        state.putInt("fromOffset",searchOffset);
        state.putBoolean("returnPlayer",returnPlayer);
        state.putInt("settingsEntry",settingsEntry);
        state.putInt("savedSettings",savedSettings);
        state.putInt("savedSettingsY",savedSettingsY);
        state.putInt("groupTop",groupTop);
        state.putInt("groupOffset",groupOffset);
        state.putInt("page", page);
        state.putInt("category", category);
        state.putString("group", group);
        state.putBoolean("alphabetical", alphabetical);
        state.putBoolean("history", history);
        state.putString("query", search.getText().toString());
        state.putBoolean("expanded", expanded);
        state.putBoolean("lyrics", showLyrics);
        state.putLong("lyricTrack", lyricTrack);
        super.onSaveInstanceState(state);
    }

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ((PlayerService.LocalBinder) binder).service();
            service.feedback(MainActivity.this::notice);
            lastVersion=-1;
            service.listen(MainActivity.this::render);
            render();
        }
        @Override public void onServiceDisconnected(ComponentName name) { service = null; }
    };
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        lightingFocused=focused;refreshAmbientLight();
        if(focused && palette!=null){palette.systemBars(getWindow());refreshStatusBar();}
    }
    @Override protected void onResume(){
        super.onResume();lightingResumed=true;refreshAmbientLight();
        NativeScrollBars.refresh(this,root);
        if(discover!=null)discover.resumePinned();
    }
    @Override protected void onPause(){
        lightingResumed=false;refreshAmbientLight();lines.pauseClock();
        if(discover!=null)discover.suspendPinned();
        super.onPause();
    }
    @Override protected void onStart() {
        super.onStart();
        bound = bindService(new Intent(this, PlayerService.class), connection, BIND_AUTO_CREATE);
        home.start(handler);
        handler.post(tick);
    }
    @Override protected void onStop() {
        discover.cancelSelection();
        home.stop();
        handler.removeCallbacks(tick);
        picture.clear();lines.stopBrowsing();
        if (service != null) { service.feedback(null); service.listen(null); service.saveOnExit(); }
        if (bound) unbindService(connection);
        bound = false;
        service = null;
        super.onStop();
    }
    @Override protected void onDestroy() {
        bottomBar.stop();
        if(coverScaleMotion!=null)coverScaleMotion.cancel();
        if(sideRail())settings.resetLandscape();
        browseBackground.playlist(null,false);
        finder.dispose();palette.dispose();
        menu.dispose();picture.close();
        if (sheet != null) sheet.dismiss();
        platforms.close();
        songCovers.close();
        discover.close();
        handler.removeCallbacksAndMessages(null);
        art.shutdownNow();
        super.onDestroy();
    }
    @Override public void onBackPressed() {
        if (finder.dismiss() || menu.dismiss() || songActions.close() || selection.close()) return;
        if (expanded && showingParts) closeParts();
        else if (expanded) expand(false);
        else if (returnPlayer) restorePlayer();
        else if (settingsEntry>=0) {
            if(settingsEntry!=SettingsView.ROOT || !settings.back()){
                if(sideRail() && motion()){
                    if(settings.leavingLandscape())return;
                    library.animate().cancel();
                    library.setVisibility(View.VISIBLE);
                    settings.leaveLandscape(library,hidePageDock(),this::closeSettings);
                    updateChrome();
                }
                else closeSettings();
            }
        }
        else if (onDockPlaylist()) navigate(HOME,TRACKS);
        else if (page==SEARCH) closeSearch();
        else if (page == DISCOVER && discover.back()) return;
        else if(page==PLAYLISTS && playlists.selected!=Playlist.NONE){
            dockRoute="";
            boolean backHome=playlists.fromHome;
            boolean backKugou=playlists.fromKugou && platform()==MusicPlatform.KUGOU && platforms.kugouAccount();
            playlists.clearSelectionPage();
            if(fromStats){fromStats=false;page=STATS;filter();enterPage(-32);}
            else if(backKugou){page=DISCOVER;filter();enterPage(-32);}
            else if(backHome)restoreDailyHome();
            else{filter();enterPage(-32);}
        }
        else if(page==STATS){page=statsOrigin;filter();enterPage(-34);}
        else if(page==DOWNLOADS){
            page=downloadOrigin;filter();enterPage(-34);
        }
        else if (group != null && !splitGroups()) {
            group = null; displayPage();
            selectSong(groupTop,groupOffset);
            enterPage(-32);
        }
        else if(history){
            history=false;page=historyOrigin;filter();enterPage(-34);
        }
        else if(page==LIBRARY)navigate(PLAYLISTS,TRACKS);
        else if (page != HOME) navigate(HOME, TRACKS);
        else super.onBackPressed();
    }
    private void navigate(int to, int section) {
        selection.close();
        discover.cancelSelection();
        dockRoute="";
        boolean homeReselected=to==HOME && homeShowing() && !settingsActive() && !finder.open();
        int origin=page==SEARCH?searchOrigin:page;
        int direction=Integer.compare(to,origin);
        if((history||page==DOWNLOADS) && to==HOME)direction=-1;
        if(origin==PLAYLISTS && to==LIBRARY)direction=1;
        if(origin==LIBRARY && to==PLAYLISTS)direction=-1;
        boolean tabOnly=to==LIBRARY && page==LIBRARY && (group==null||splitGroups()) && !history;
        if(tabOnly)direction=Integer.compare(section,category);
        if(settingsActive())closeSettings();
        if(page==PLAYLISTS && to==PLAYLISTS && playlists.selected!=Playlist.NONE)direction=-1;
        fromStats=false;playlists.clearSelectionPage();
        if(page==DISCOVER && collectionOrigin!=DISCOVER)discover.resetCollection();
        collectionOrigin=DISCOVER;
        if (page == DISCOVER && to == DISCOVER) discover.back();
        history = false;
        page = to;
        group = null;
        category = section;
        if(homeReselected)home.resetViewport();
        displayPage();
        if(dockDirection!=0)enterPage(24*dockDirection);
        else if(railDirection!=0)enterPage(0);
        else if(direction!=0){
            if(tabOnly)enter(songs.getVisibility()==View.VISIBLE?songs:empty,24*direction,0);
            else enterPage((to==LIBRARY?32:24)*direction);
        }
    }
    private void enterPage(int distance){
        enterPage(railDirection==0?distance:0,railDirection*30);
    }
    private void enterPage(int x,int y){
        library.animate().cancel();library.setAlpha(1);library.setTranslationX(0);
        View content=page==DISCOVER?discover.content():page==STATS?stats:page==DOWNLOADS?downloadPage:home.getVisibility()==View.VISIBLE?home:
                playlists.getVisibility()==View.VISIBLE?playlists:songs.getVisibility()==View.VISIBLE?songs:empty;
        if(page!=DISCOVER){
            if(categories.getVisibility()==View.VISIBLE)enter(categories,x,y);
            if(libraryBody!=null && libraryBody.getVisibility()==View.VISIBLE){
                // Keep the artwork, list header and empty state on one animation clock.
                content=libraryBody;
            }else if(resultsHeader.getVisibility()==View.VISIBLE)enter(resultsHeader,x,y);
        }
        enter(content,x,y);
        enter(page==DISCOVER?discover.heading():heading,x/2,y/2);
    }
    int collectionArea(){
        if(onDockPlaylist())return AREA_DOCK;
        return collectionOrigin==HOME?AREA_HOME:collectionOrigin==PLAYLISTS?AREA_PIN:AREA_DISCOVER;
    }
    ImageButton menuIcon(){
        return icon(R.drawable.menu,"打开侧栏",v->menu.open(v));
    }
    boolean canOpenMenu(float y){
        return !finder.open() && !expanded && !playerTransition && !settingsActive() && !keyboard && page!=SEARCH && page!=DOWNLOADS && page!=STATS
                && !history && group==null && (onDockPlaylist() || (page!=DISCOVER || discover.atRoot())
                && (page!=PLAYLISTS || playlists.selected==Playlist.NONE))
                && y>=root.getPaddingTop() && y<root.getPaddingTop()+library.getHeight();
    }
    void prepareMenu(){
        songActions.close();
        discover.cancelSelection();
        dismissKeyboard();
    }
    void openLibrary(){navigate(LIBRARY,TRACKS);}
    void openProfile(){
        selection.close();
        if(!platforms.hasProfile()){platforms.show();return;}
        collectionOrigin=PLAYLISTS;
        discover.openProfile();
        page=DISCOVER;filter();enterPage(28);
    }
    void openDiscover(){discover.resetCollection();navigate(DISCOVER,TRACKS);}
    SettingsView soundSettings(){return settings;}
    DiscoverView catalog(){return discover;}
    boolean homeShowing(){return page==HOME && !history;}
    void refreshHome(){discover.cancelHome();home.resetOnline();home.bind();}
    void playlistCount(MusicPlatform p,long id,int count){playlists.count(p,id,count);}
    PlatformPanel platforms(){return platforms;}
    MusicPlatform platform(){return platforms.current();}
    AppearanceMode appearance(){return appearance;}
    void appearance(AppearanceMode mode){
        if(mode==appearance)return;
        appearance=mode;
        preferences.edit().putString("appearance",mode.name()).apply();
        updateAppearance(getResources().getConfiguration());
    }
    @Override public void onConfigurationChanged(Configuration config){
        super.onConfigurationChanged(config);
        if(palette!=null){updateAppearance(config);refreshStatusBar();}
    }
    private void updateAppearance(Configuration config){
        palette.change(appearance,config,platform(),motion() && root.isShown());
        palette.systemBars(getWindow());
        menu.invalidate();
        if(sheet!=null && sheet.isShowing())palette.systemBars(sheet.getWindow());
    }
    void platformChanged(boolean switching){
        if(switching)selection.close();
        if(switching)updateAppearance(getResources().getConfiguration());
        boolean keepProfile=page==DISCOVER && discover.atProfile() && platforms.hasProfile();
        boolean exitProfile=page==DISCOVER && discover.inProfile() && !keepProfile && (switching || !platforms.hasProfile());
        if(exitProfile){
            discover.resetCollection();
            discover.display(false,service);
        }
        if(switching && !keepProfile)collectionOrigin=DISCOVER;
        discover.platformChanged(switching);
        if(exitProfile)openPlaylists();
        else if(page==PLAYLISTS && playlists.current==null)discover.loadProfile(false);
        if(switching)home.resetViewport();
        home.resetOnline();
        if(homeShowing())home.bind();
        finder.refresh();
    }
    boolean isBookmarked(MusicPlatform source,long id){return playlists.hasBookmark(source,id);}
    void bookmark(CloudMusic.Playlist p){
        playlists.toggleBookmark(p);
        if(validateDockTarget())filter();
        discover.pinChanged(p,playlists.hasBookmark(p.platform,p.id));
    }
    void refreshPlaylistEntries(){if(playlists!=null)playlists.bind(service);}
    void openStats(){
        if(page==STATS)return;
        statsOrigin=page;page=STATS;history=false;group=null;displayPage();enterPage(34);
    }
    void editProfile(){
        profileEditor=new ProfileEditor(this,new ProfileEditor.Draft(this),art);
    }
    void editorClosed(ProfileEditor editor){
        if(profileEditor==editor){
            profileEditor=null;
            if(sheet!=null&&!sheet.isShowing())sheet=null;
        }
    }
    void pickProfileImage(int slot){
        Intent choose=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        try{startActivityForResult(choose,slot==ProfileEditor.AVATAR?AVATAR:PROFILE_CARD);}
        catch(ActivityNotFoundException missing){notice("设备未提供图片选择器");}
    }
    void profileChanged(){stats.identity();menu.identity();}
    void downloadHistory(){
        if(page==DOWNLOADS)return;
        downloadOrigin=page;
        page=DOWNLOADS;
        history=false;group=null;
        displayPage();enterPage(34);
    }
    private void updateDownloads(){
        discover.refreshDownloads();
        if(page==DOWNLOADS)downloadPage.bind(service);
    }
    void addToList(List<Track> songs,String title){playlists.addSongs(songs,title);}
    void openCollection(CloudMusic.Playlist p){
        selection.close();
        dockRoute="";
        collectionOrigin=page;
        discover.openCollection(p);page=DISCOVER;filter();enterPage(32);
    }
    boolean leaveCollection(){
        if(collectionOrigin==DISCOVER)return false;
        if(dockRoute.startsWith("cloud:"))dockRoute="";
        page=collectionOrigin;collectionOrigin=DISCOVER;
        filter();enterPage(-32);return true;
    }
    void restoreDailyHome(){
        page=HOME;history=false;filter();enterPage(-32);
    }
    void openPlaylists(){navigate(PLAYLISTS,TRACKS);}
    List<CatalogItem> kugouLists(){return playlists.kugouLists(service);}
    void openList(long id,boolean fromHome){
        selection.close();
        dockRoute="";
        playlists.fromKugou=page==DISCOVER && discover.atProfile() && platform()==MusicPlatform.KUGOU && platforms.kugouAccount();
        fromStats=page==STATS;page=PLAYLISTS;playlists.selected=id;playlists.fromHome=fromHome;
        displayPage();enterPage(32);
    }
    void openQueue(){upcoming();}
    private boolean settingsActive(){return settingsEntry>=0 || returnPlayer;}
    void drawerSettings(int panel){
        selection.close();
        settingsEntry=panel;
        settings.restore(panel,0);
        settings.setVisibility(View.VISIBLE);
        updateChrome();
        if(sideRail())settings.enterLandscape(hidePageDock());
        else enter(settings,tablet()?0:36,tablet()?30:0);
    }
    private void closeSettings(){
        returnPlayer=false;
        settingsEntry=-1;
        if(sideRail()){
            settings.setVisibility(View.GONE);
            settings.resetLandscape();
            updateChrome();
            library.animate().cancel();library.setTranslationY(0);library.setAlpha(1);
            return;
        }
        updateChrome();
        settings.animate().cancel();
        if(!motion()){settings.setVisibility(View.GONE);return;}
        settings.animate().translationX(fullMotion()&&!tablet()?dp(36):0)
                .translationY(fullMotion()&&tablet()?dp(30):0).alpha(0).setDuration(165)
                .withEndAction(()->{if(!settingsActive())settings.setVisibility(View.GONE);}).start();
        enterPage(tablet()?0:-16,tablet()?-16:0);
    }
    private void openSettingsPanel(int panel) {
        songActions.close();
        savedSettings=settings.page();savedSettingsY=settings.offset();
        returnPlayer=true;
        if(sideRail())settings.resetLandscape();
        settings.animate().cancel();
        settings.setTranslationX(0);settings.setTranslationY(0);settings.setAlpha(1);settings.setVisibility(View.VISIBLE);
        settings.restore(panel,0);
        movePlayer(false,true);
    }
    private void restorePlayer(){
        returnPlayer=false;
        if(settingsEntry>=0)settings.restore(savedSettings,savedSettingsY);
        else settings.setVisibility(View.GONE);
        updateChrome();
        if(service!=null && service.current()!=null)movePlayer(true,true);
    }
    private int listOffset(){return songs.getChildCount()==0?0:songs.getChildAt(0).getTop();}
    void browserAccessible(boolean enabled){
        browser.setDescendantFocusability(enabled?ViewGroup.FOCUS_BEFORE_DESCENDANTS:ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        browser.setImportantForAccessibility(enabled?View.IMPORTANT_FOR_ACCESSIBILITY_AUTO:
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        refreshFrostedHeaders();
    }
    boolean mayPaintFrost(View view){
        return (finder==null||!finder.open()) && (menu==null||!menu.showing())
                && (sheet==null||!sheet.isShowing()) && (!expanded||settingsActive());
    }
    boolean browseFrostEnabled(){
        return !expanded&&!playerTransition&&!settingsActive()
                && (finder==null||!finder.open()) && (selection==null||!selection.active());
    }
    void refreshFrostedHeaders(){
        if(settings!=null)settings.refreshFrostedHeader();
        if(header==null || searchBar==null || songs==null || home==null || discover==null || playlists==null)return;
        boolean browsing=browseFrostEnabled();
        PlaylistHeader bar=(PlaylistHeader)header, localSearch=(PlaylistHeader)searchBar;
        if(page==SEARCH)localSearch.bind(songs,null);
        localSearch.setFrosted(browsing && page==SEARCH && FrostAreas.enabled(this,FrostAreas.SEARCH));
        discover.refreshFrostedHeaders(browsing && page==DISCOVER);
        int area=0;
        if(page==HOME && !history){
            bar.bindScroll(home,home.getChildAt(0),dp(gutter()));
            area=FrostAreas.HOME;
        }else if(page==STATS && stats!=null){
            bar.bind(stats.scrollList(),null);area=FrostAreas.MY;
        }else if(page==DOWNLOADS && downloadPage!=null){
            bar.bind(downloadPage.scrollList(),null);area=FrostAreas.DOWNLOADS;
        }else if(page==PLAYLISTS && onDockPlaylist()){
            bar.bind(songs,frostSong);area=FrostAreas.DOCK;
        }else if(page==PLAYLISTS && playlists.selected==Playlist.NONE){
            bar.bind(playlists,null);area=FrostAreas.MY;
        }else if(page==PLAYLISTS){
            bar.bind(songs,null);
            area=playlists.selected==Playlist.FAVORITES?FrostAreas.LIBRARY:FrostAreas.PLAYLISTS;
        }else if(page==LIBRARY || history){
            bar.bind(songs,null);area=FrostAreas.LIBRARY;
        }
        bar.setFrosted(browsing && area!=0 && FrostAreas.enabled(this,area));
    }
    void returnSearchLogo(View current,View previous){
        if(!fullMotion() || !current.isShown())return;
        int[] start=new int[2];
        current.getLocationInWindow(start);
        int center=start[0]+current.getWidth()/2;
        previous.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            public boolean onPreDraw(){
                previous.getViewTreeObserver().removeOnPreDrawListener(this);
                if(!previous.isShown())return true;
                int[] target=new int[2];previous.getLocationInWindow(target);
                previous.animate().cancel();
                previous.setTranslationX(previous.getTranslationX()+center-target[0]-previous.getWidth()/2);
                previous.animate().translationX(0).setDuration(275)
                    .setInterpolator(new android.view.animation.PathInterpolator(.22f,.1f,.15f,1)).start();
                return true;
            }
        });
    }
    ImageButton searchReturnButton(){return collectionOrigin==HOME || collectionOrigin==PLAYLISTS?homePlatform:null;}
    int searchInset(){return tablet()?8:15;}
    boolean searchHasTitle(View toolbar){
        return toolbar==header || discover.heading().getParent()==toolbar;
    }
    View searchButton(View toolbar){
        if(toolbar==header)return headerSearch;
        ViewGroup row=(ViewGroup)toolbar;
        return row.getChildAt(row.getChildCount()-1);
    }
    void searchPanel(View origin,View platform,String text){
        finder.show(origin,platform,false,false,text);
    }
    List<String> suggestions(boolean local){
        Set<String> terms=new LinkedHashSet<>();
        if(service!=null && service.ready()){
            for(Track track:service.history()){
                if((local?track.cloudId==0:track.platform==platform()) && !track.artist.isEmpty()
                        && !track.artist.equals("未知歌手"))terms.add(track.artist);
                if(terms.size()>=2)break;
            }
            if(local)for(Track t:service.library()){
                if(!t.artist.isEmpty() && !"未知歌手".equals(t.artist))terms.add(t.artist);
                terms.add(t.title);if(terms.size()>=24)break;
            }
        }
        if(!local){
            if(homeShowing())home.suggest(terms);
            else discover.suggest(terms);
            String[] fallback=platform()==MusicPlatform.BILIBILI?
                    new String[]{"音乐现场","钢琴演奏","翻唱","白噪音","音乐节","乐队","古典音乐","游戏原声","放松音乐"}:
                    new String[]{"华语流行","轻音乐","钢琴曲","爵士乐","电影原声","独立民谣","摇滚","城市夜晚","纯音乐"};
            Collections.addAll(terms,fallback);
        }
        terms.removeIf(s->s.trim().isEmpty() || s.length()>80);
        return new ArrayList<>(terms);
    }
    void runSearch(String term,boolean local){
        dismissKeyboard();
        if(local){
            if(page!=SEARCH){
                searchOrigin=page;searchHistory=history;searchGroup=group;
                searchTop=songs.getFirstVisiblePosition();searchOffset=listOffset();
                page=SEARCH;history=false;group=null;
            }
            search.setText(term);selectSong(0,0);
            enter(rows.isEmpty()?empty:songs,0,12);
        }else{
            if(page!=DISCOVER){
                discover.resetCollection();collectionOrigin=page;page=DISCOVER;
            }
            discover.searchFor(term);
            filter();
        }
    }
    void focusSearch(EditText box) {
        box.requestFocus();
        box.post(()->{
            if(box.hasFocus() && box.isShown()) getSystemService(InputMethodManager.class)
                    .showSoftInput(box, InputMethodManager.SHOW_IMPLICIT);
        });
    }
    private void closeSearch(){
        page=searchOrigin; history=searchHistory; group=searchGroup;
        dismissKeyboard();filter();
        if(page!=HOME || history)selectSong(searchTop,searchOffset);
        enter(heading,-18,0);
        enter(page==HOME && !history?home:songs,-22,0);
    }
    SharedPreferences sound(){return preferences;}
    void refreshMarks(){
        if(onDockPlaylist() && page==PLAYLISTS){filter();return;}
        discover.preferencesChanged();adapter.notifyDataSetChanged();
        if(homeShowing())home.bind();
        if(page==PLAYLISTS)playlists.bind(service);
    }
    void mark(TextView label,Drawable icon,boolean vip){
        if(icon!=null)icon.setBounds(0,0,dp(15),dp(15));
        Drawable badge=vip?new VipBadge():null;
        label.setCompoundDrawablePadding(dp(5));
        label.setCompoundDrawablesRelative(icon,null,badge,null);
    }
    private final class VipBadge extends Drawable{
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final SmoothShape badge=new SmoothShape();
        VipBadge(){
            badge.setCornerRadius(dp(5));
            setBounds(0,0,dp(30),dp(16));
            paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(dp(10));paint.setFakeBoldText(true);
            palette.bind(this,Drawable::invalidateSelf);
        }
        public void draw(Canvas c){
            Rect r=getBounds();badge.setBounds(r);badge.setColor(palette.color(SELECTED));badge.draw(c);
            paint.setColor(palette.color(ACCENT));c.drawText("VIP",r.exactCenterX(),r.exactCenterY()-(paint.ascent()+paint.descent())/2,paint);
        }
        public void setAlpha(int v){paint.setAlpha(v);}
        public void setColorFilter(ColorFilter f){paint.setColorFilter(f);}
        public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    static final int AREA_HOME=1,AREA_DISCOVER=2,AREA_PROFILE=4,AREA_PIN=8,AREA_CREATED=16,AREA_DOCK=32;
    private void badgeText(TextView label,MusicPlatform provider,int area,boolean playlist,boolean mixed,CharSequence body){
        String key=playlist?"playlist":"song";
        int mode=preferences.getInt(key+"Mark",playlist?1:2),areas=preferences.getInt(key+"Areas",31);
        if(area==AREA_DOCK){
            int override=preferences.getInt(key+"DockMark",0);
            if(override==0)area=page==DISCOVER?AREA_PIN:AREA_CREATED;
            else{mode=override-1;areas=AREA_DOCK;}
        }
        ProviderBadge badge=ProviderBadge.select(mode,areas,area,provider,mixed);
        Drawable icon=null;
        switch(badge){
            case CLOUD:icon=getDrawable(R.drawable.cloud).mutate();palette.tint(icon,ACCENT);break;
            case LOGO:icon=getDrawable(platforms.icon(provider)).mutate();break;
            default:break;
        }
        mark(label,icon,false);
        String prefix=badge.prefix(provider);
        if(!prefix.isEmpty()){
            android.text.SpannableStringBuilder decorated=new android.text.SpannableStringBuilder(prefix);
            if(body.length()>0)decorated.append(" · ").append(body);
            label.setText(decorated);
        }else label.setText(body);
        String description=badge.description(provider,playlist);
        label.setContentDescription(description.isEmpty()?null:ProviderBadge.join(description,body.toString()));
        label.setVisibility(icon==null&&label.length()==0?View.GONE:View.VISIBLE);
    }
    void providerCredit(TextView label,MusicPlatform provider,int area,boolean playlist,String text){
        badgeText(label,provider,area,playlist,false,text);
    }
    void playlistCredit(TextView label,CloudMusic.Playlist p,int area){
        String count=p.count<0?"":p.count+(p.platform==MusicPlatform.BILIBILI?" 个视频":" 首歌曲");
        providerCredit(label,p.platform,area,true,count);
    }
    void catalogCredit(TextView label,CatalogItem item,int area){
        MusicPlatform provider=item.type==CatalogItem.LIST?platform():null;
        providerCredit(label,provider,area,true,ProviderBadge.catalogDetail(item.subtitle,platform()));
    }
    void localPlaylistCredit(TextView label,Playlist playlist,int area,String text){
        MusicPlatform provider=null;
        boolean mixed=false;
        if(service!=null)for(long id:playlist.ids){
            Track t=service.local(id);
            if(t==null || t.platform==null)continue;
            MusicPlatform found=t.platform;
            if(provider!=null && provider!=found){mixed=true;break;}
            provider=found;
        }
        badgeText(label,mixed?null:provider,area,true,mixed,text);
    }
    private int currentSongArea(){
        if(onDockPlaylist())return AREA_DOCK;
        if(homeShowing())return AREA_HOME;
        if(page==DISCOVER)return discover.collectionArea();
        return AREA_CREATED;
    }
    void songCredit(TextView label,Track song,String text){songCredit(label,song,text,currentSongArea());}
    void songCredit(TextView label,Track song,String text,int area){
        android.text.SpannableStringBuilder line=new android.text.SpannableStringBuilder();
        if(song.vip && preferences.getBoolean("songVip",true)){
            int start=line.length();line.append("VIP  ");
            line.setSpan(new android.text.style.ImageSpan(new VipBadge(),android.text.style.ImageSpan.ALIGN_BOTTOM),
                    start,start+3,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        boolean current=service!=null && service.current()!=null && service.current().id==song.id;
        boolean preview=current?service.preview():song.preview;
        if(preview)line.append(text.isEmpty()?"试听":"试听 · ");
        badgeText(label,song.platform,area,false,false,line.append(text));
    }
    PlayerService player(){return service;}
    int animations(){return preferences.getInt("animationMode",preferences.getBoolean("motion",true)?0:2);}
    boolean motion(){return animations()!=2 && android.animation.ValueAnimator.areAnimatorsEnabled();}
    boolean fullMotion(){return animations()==0 && motion();}
    void enter(View v,int x,int y){
        v.animate().cancel();
        if(!motion()){
            v.setAlpha(1);v.setTranslationX(0);v.setTranslationY(0);
            if(v instanceof AbsListView||v instanceof ScrollView)frostedSourceChanged(v,true);
            return;
        }
        ViewPropertyAnimator easing;
        if(!fullMotion()){
            v.setTranslationX(0);v.setTranslationY(0);v.setAlpha(.65f);
            easing=v.animate().alpha(1).setDuration(115);
        }else{
            v.setTranslationX(dp(x));v.setTranslationY(dp(y));v.setAlpha(.35f);
            easing=v.animate().translationX(0).translationY(0).alpha(1f).setDuration(220)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
        }
        if(frostedEntrance(v,true)){
            easing.setUpdateListener(frame->frostedEntranceFrame(v));
            easing.setListener(new android.animation.AnimatorListenerAdapter(){
                @Override public void onAnimationEnd(android.animation.Animator ended){
                    // Android also delivers onAnimationEnd after cancellation.
                    // A later unrelated translate must not inherit this lease.
                    easing.setUpdateListener(null);easing.setListener(null);frostedEntrance(v,false);
                }
            });
        }
        easing.start();
    }
    void bounce(View v) {
        if(!fullMotion())return;
        v.animate().cancel();
        v.setScaleX(.78f);v.setScaleY(.78f);
        v.animate().scaleX(1).scaleY(1).setDuration(245)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.45f)).start();
    }
    void notice(String text){
        if(isDestroyed() || isFinishing())return;
        FrameLayout parent=findViewById(android.R.id.content);
        if(tip!=null)parent.removeView(tip);
        tip=label(text,14,INK,false);
        TextView msg=tip;
        msg.setSingleLine(false);msg.setMaxLines(3);msg.setGravity(Gravity.CENTER);
        msg.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        msg.setBackground(rounded(PANEL,21));pad(msg,19,13);msg.setElevation(dp(12));
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(WRAP,WRAP,Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM);
        int reserved=selection.active()?selection.getHeight():bottomBar.isShown()?bottomBar.getHeight():0;
        lp.setMargins(dp(20),0,dp(20),root.getPaddingBottom()+dp(10)+reserved);
        parent.addView(msg,lp);enter(msg,0,10);
        handler.postDelayed(()->{
            if(tip!=msg)return;
            msg.animate().alpha(0).translationY(dp(8)).setDuration(motion()?145:0)
                .withEndAction(()->{parent.removeView(msg);if(tip==msg)tip=null;}).start();
        },2400);
    }
    void importBank(){pick(BANK);}
    void showLicense(String file) {
        art.execute(()->{
            ArrayList<String> parts=new ArrayList<>();
            try(java.io.Reader in=new java.io.InputStreamReader(getAssets().open("licenses/"+file),"UTF-8")){
                StringBuilder part=new StringBuilder();
                java.io.BufferedReader reader=new java.io.BufferedReader(in);
                for(String line;(line=reader.readLine())!=null;){
                    part.append(line).append('\n');
                    if(part.length()>1200){parts.add(part.toString());part.setLength(0);}
                }
                if(part.length()>0)parts.add(part.toString());
            }catch(java.io.IOException e){handler.post(()->notice("找不到许可文件"));return;}
            handler.post(()->{
                if(isDestroyed()||isFinishing()||!hasWindowFocus())return;
                LinearLayout panel=sheetContent(file);
                ListView text=new PressFeedback.Rows(this);
                text.setDivider(null);text.setItemsCanFocus(true);
                text.setAdapter(new BaseAdapter(){
                    public int getCount(){return parts.size();}
                    public String getItem(int i){return parts.get(i);}
                    public long getItemId(int i){return i;}
                    public View getView(int i,View view,ViewGroup parent){
                        TextView label=view==null?new TextView(MainActivity.this):(TextView)view;
                        palette.text(label,INK);label.setTextSize(13);label.setText(getItem(i));pad(label,18,0);
                        return label;
                    }
                });
                add(panel,text,FILL,Math.max(64,availableDp()-148),0);
                presentSheet();
            });
        });
    }
    void keepLyricsAwake(){details.setKeepScreenOn(expanded && lyricsVisible() && preferences.getBoolean("awake",false));}
    void styleInput(TextView text){if(customFont!=null)text.setTypeface(customFont);}
    void importMidi(){pick(MIDI);}
    void chooseFont(){pick(FONT);}
    void resetFont(){preferences.edit().remove("fontName").apply();recreate();}
    private void applyFont(Uri uri){
        art.execute(()->{
            java.io.File temp=null;
            try{
                String title="自定义字体";
                try(android.database.Cursor cursor=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
                    if(cursor!=null && cursor.moveToFirst() && !cursor.isNull(0))title=cursor.getString(0);
                }
                temp=java.io.File.createTempFile("ui-",".font",getFilesDir());
                try(java.io.InputStream in=getContentResolver().openInputStream(uri);
                    java.io.OutputStream out=new java.io.FileOutputStream(temp)){
                    byte[] block=new byte[32768];int count,total=0;
                    while((count=in.read(block))!=-1){
                        if((total+=count)>48*1024*1024)throw new java.io.IOException();
                        out.write(block,0,count);
                    }
                }
                if(new Typeface.Builder(temp).build()==null)throw new java.io.IOException();
                java.nio.file.Files.move(temp.toPath(),new java.io.File(getFilesDir(),"interface.font").toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                preferences.edit().putString("fontName",title).apply();
                handler.post(()->{if(!isDestroyed())recreate();});
            }catch(Exception e){handler.post(()->notice("无法使用该字体，请选择48MB以内的TTF或OTF文件"));}
            finally{if(temp!=null)temp.delete();}
        });
    }
    void chooseDirectory(boolean download){pick(download?DOWNLOAD_TREE:MUSIC_TREE);}
    void scanLibrary(){
        String tree=preferences.getString("musicTree","");
        if(tree.isEmpty()){chooseDirectory(false);return;}
        // The system picker can return before onServiceConnected. Use the same
        // pending import as the drawer so the scan runs once the library is ready.
        selectedFolder=Uri.parse(tree);
        render();
    }
    void cacheOptions(String root){
        if(root!=null)CoverStore.move(getApplicationContext(),root,art);
        else art.execute(()->CoverStore.trim(getApplicationContext()));
    }
    void directoryChanged(String key,String path){
        String old=preferences.getString(key,"");
        preferences.edit().putString(key,path).apply();
        if(!old.isEmpty() && !old.equals(path)){
            if(service!=null)service.releaseFolder(Uri.parse(old));
            else previousFolder=Uri.parse(old);
        }
        settings.reload();
        if(key.equals("musicTree") && !path.isEmpty())scanLibrary();
    }
    void viewDirectory(String key){
        String folder=preferences.getString(key,"");
        if(folder.isEmpty()){notice("音频保存在 Music/Relaxer，视频保存在 Movies/Relaxer");return;}
        Uri tree=Uri.parse(folder);
        Uri root=android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,android.provider.DocumentsContract.getTreeDocumentId(tree));
        try{startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(root,android.provider.DocumentsContract.Document.MIME_TYPE_DIR)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
        catch(ActivityNotFoundException e){notice("没有支持打开文件夹的文件管理器");}
    }
    void importMusic(){
        LinearLayout panel=sheetContent("导入本地音乐");
        option(panel,R.drawable.note,"选择歌曲或视频（可多选）",()->pick(MUSIC));
        option(panel,R.drawable.folder,"导入文件夹（含子文件夹）",()->pick(FOLDER));
        if(!preferences.getString("musicTree","").isEmpty())option(panel,R.drawable.refresh,"重新扫描音乐目录",this::scanLibrary);
        TextView note=label("只读取所选内容，移出曲库会保留原文件。",13,MUTED,false);
        note.setSingleLine(false);
        add(panel,note,FILL,WRAP,0);margin(note,22,6,22,8);
        presentSheet();
    }
    private void importSoundFont(Uri selected){
        notice("正在校验音色库…");
        art.execute(()->{
            try{
                String name="自定义音色库";
                try(android.database.Cursor c=getContentResolver().query(selected,
                        new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
                    if(c!=null && c.moveToFirst() && !c.isNull(0))name=c.getString(0);
                }
                MidiRenderer.install(this,selected,name);
                handler.post(()->{if(!isDestroyed()){settings.bankChanged();notice("已启用新音色库");}});
            }catch(Exception|LinkageError failure){
                handler.post(()->notice("音色库不可用，请选择256MiB以内的SF2或SF3文件"));
            }
        });
    }
    void timeSheet(){
        if(service==null)return;
        LinearLayout panel=sheetContent("定时关闭");
        ScrollView scroll=new PressFeedback.Scroll(this);
        LinearLayout items=column();
        scroll.addView(items);
        for(int minutes:new int[]{-1,15,30,45,60,90,0}){
            String text=minutes<0?"本曲结束后暂停":minutes==0?"取消定时":minutes+"分钟后暂停";
            option(items,minutes==0?R.drawable.close:R.drawable.moon,text,()->{
                service.setTimer(minutes);notice(minutes==0?"已取消定时":text);
            });
        }
        add(panel,scroll,FILL,Math.min(378,Math.max(60,availableDp()-138)),0);
        presentSheet();
    }
    private void selectSong(int index,int offset){
        if(songs.getVisibility()!=View.VISIBLE || adapter.getCount()==0)return;
        songs.setSelectionFromTop(Math.max(0,Math.min(index,adapter.getCount()-1)),offset);
    }
    private void displayPage() {
        selection.close();
        if (page != SEARCH) dismissKeyboard();
        filter();
        selectSong(0,0);
    }
    void dismissKeyboard() {
        search.clearFocus();
        discover.clearFocus();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(), 0);
    }
    private void expand(boolean open) {
        selection.close();
        songActions.close();
        if(open && returnPlayer){restorePlayer();return;}
        movePlayer(open,false);
    }
    // Keep both layers laid out during the gesture. Reversal starts at the current position.
    private void movePlayer(boolean open,boolean shortcut) {
        if (open && (service == null || service.current() == null)) return;
        discover.cancelSelection();
        boolean reversing=playerTransition;
        details.animate().cancel();
        browser.animate().cancel();
        playerTransition=fullMotion() && root.getHeight()>0;
        expanded = open;
        if(open)syncCoverScale(false);
        if(!open){videoOverride=0;closeParts();}
        if (open) dismissKeyboard();
        updateChrome();
        selectPlayerTab(showLyrics);
        if(!playerTransition){finishTransition();return;}
        float x=shortcut?-dp(76):0, y=shortcut?0:root.getHeight()*.65f;
        if(!reversing){
            details.setTranslationX(open?x:0);details.setTranslationY(open?y:0);
            details.setAlpha(open?.16f:1f);
            browser.setTranslationX(open?0:-x);browser.setTranslationY(open?0:-y*.08f);
            browser.setAlpha(open?1f:.5f);
        }
        int duration=shortcut?220:open?295:250;
        android.view.animation.Interpolator curve=new android.view.animation.PathInterpolator(.2f,0,.15f,1);
        browser.animate().translationX(open?-x:0).translationY(open?-y*.08f:0)
                .alpha(open?.5f:1).setDuration(duration).setInterpolator(curve).start();
        details.animate().translationX(open?0:x).translationY(open?0:y)
                .alpha(open?1:0).setDuration(duration).setInterpolator(curve)
                .withEndAction(this::finishTransition).start();
    }
    private void finishTransition(){
        playerTransition=false;
        for(View layer:new View[]{browser,details}){
            layer.animate().cancel();layer.setAlpha(1);layer.setTranslationX(0);layer.setTranslationY(0);
        }
        updateChrome();
        if(expanded)updateTime();
    }
    void refreshPlaylistBackdrop(){
        Playlist list=page==PLAYLISTS?playlists.current:null;
        Track first=list==null || list.ids.isEmpty() || service==null?null:service.local(list.ids.get(0));
        Track source=first==null?null:service.origin(first);
        discover.playlistBackdrop(source!=null?source:first);
    }
    void playlistBackground(Bitmap cover,boolean transition){
        browseBackground.playlist(cover,transition && motion());
    }
    void refreshAmbientLight(){
        if(browseBackground==null)return;
        boolean move=preferences.getBoolean("flowingHeader",false)&&lightingResumed&&lightingFocused&&fullMotion();
        browseBackground.lighting(move&&root.getBackground()==browseBackground&&!expanded);
    }
    boolean ambientForeground(){return lightingResumed;}
    private boolean immersiveMode(){
        return tablet()?preferences.getBoolean("tabletFullscreen",true):
                (preferences.getInt("phoneFullscreen",0)&(landscape()?2:1))!=0;
    }
    void refreshStatusBar(){
        boolean immersive=immersiveMode();
        boolean show=!immersive;
        boolean oldStatusOnly=!tablet() && landscape() && !preferences.contains("phoneFullscreen")
                && !preferences.getBoolean("landscapeStatusBar",true);
        if(oldStatusOnly)show=false;
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController control=getWindow().getInsetsController();
            if(control!=null){
                int types=oldStatusOnly?WindowInsets.Type.statusBars():WindowInsets.Type.systemBars();
                if(show)control.show(types);
                else{
                    control.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    control.hide(types);
                }
            }
        }else{
            View decor=getWindow().getDecorView();
            int flags=View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
            decor.setSystemUiVisibility(immersive?decor.getSystemUiVisibility()|flags:decor.getSystemUiVisibility()&~flags);
            if(show)getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            else getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }
        if(root!=null)root.requestApplyInsets();
    }
    int timelineDefault(){return tablet()?3:1;}
    private int layoutChoice(String key,int fallback){
        return preferences.getInt(key+(landscape()?"Land":"Port"),fallback);
    }
    private boolean hidePageDock(){
        if(onDockPlaylist())return false;
        int section=0;
        if(page==STATS)section=8;
        else if(page==PLAYLISTS && playlists.selected!=Playlist.NONE)section=playlists.fromHome?1:4;
        else if(page==DISCOVER){
            if(discover.atProfile())section=16;
            else if(discover.atPlaylist()){
                int area=discover.collectionArea();
                section=area==AREA_HOME?1:area==AREA_DISCOVER && collectionOrigin!=STATS?2:4;
            }
        }
        return (layoutChoice("hideDock",8)&section)!=0;
    }
    void updateChrome() {
        browseBackground.playlistBand(root.getPaddingTop()+dp(topHeight()+90),settingsActive());
        visible(controls,!(showingParts && keyboard));
        boolean compact = keyboard && !searchIme && (page == SEARCH || page == DISCOVER);
        // A single full-window crop extends behind the transparent status bar.
        // Settings may be the return destination even while the player owns the window.
        boolean settled=expanded && !playerTransition;
        boolean hideDock=hidePageDock();
        int sidebar=settingsActive()?settings.sidebarWidth():hideDock?0:railWidth();
        browseBackground.sidebar(sidebar==0?0:root.getPaddingLeft()+dp(sidebar),root.getPaddingTop());
        if(settled)details.setBackground(null);
        root.setBackground(settled?playerBackground:browseBackground);
        if(!settled)details.setBackground(playerTransition?playerBackground:null);
        visible(browser,!settled);
        visible(details,expanded || playerTransition);
        if(!expanded || service==null || service.current()==null)picture.clear();
        boolean navigation=(!settingsActive() || settings.leavingLandscape()) && !hideDock;
        if(sideRail()){
            FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)library.getLayoutParams();
            int left=hideDock?0:dp(railWidth());
            if(lp.leftMargin!=left){lp.leftMargin=left;library.setLayoutParams(lp);}
        }
        bottomBar.show(navigation && (sideRail() || !compact && !selection.active()),
                !selection.active() && !compact && service!=null && service.current()!=null,
                !compact && motion() && root.isLaidOut() && !expanded && !playerTransition);
        // The root paints both the status-bar pixels and the active page. Hide only
        // the underlying content while settings are open; no second colored surface.
        library.setVisibility(settingsActive()&&!settings.leavingLandscape()?View.INVISIBLE:View.VISIBLE);
        if(settingsActive()||expanded)discover.suspendPinned();
        else discover.resumePinned();
        library.setImportantForAccessibility(settingsActive()?View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS:
                View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        visible(header,!selection.active() && page!=DISCOVER && page!=SEARCH);
        refreshFrostedHeaders();
        refreshAmbientLight();
    }
    private static void visible(View v, boolean show) { v.setVisibility(show ? View.VISIBLE : View.GONE); }
    boolean tablet(){return getResources().getConfiguration().smallestScreenWidthDp>=600;}
    int screenWidth(){return getResources().getConfiguration().screenWidthDp;}
    boolean fullRail(){return screenWidth()>=1000&&preferences.getBoolean("tabletLabels",true);}
    boolean sideRail(){return tablet()&&landscape();}
    int visibleRailWidth(){return hidePageDock()?0:railWidth();}
    int railWidth(){return !sideRail()?0:fullRail()?Math.min(232,screenWidth()/5):76;}
    int gutter(){return tablet()?Math.max(8,(screenWidth()-railWidth()-1250)/2):0;}
    int contentWidth(){return screenWidth()-railWidth()-2*gutter();}
    boolean twinPane(){return tablet()&&contentWidth()>=810;}
    void showMenu(View anchor){menu.open(anchor);}
    void tabletPage(int index){
        railDirection=tabletNav.direction(index);
        try{openTabletPage(index);}finally{railDirection=0;}
    }
    private void openTabletPage(int index){
        if(index==TabletNav.CUSTOM){openDockPlaylist();return;}
        dockRoute="";
        if(index==0){navigate(HOME,TRACKS);return;}
        if(index==1){openDiscover();return;}
        if(index==2){navigate(PLAYLISTS,TRACKS);return;}
        if(index==3){openLibrary();return;}
        if(index==4&&history || index==6&&page==DOWNLOADS)return;
        if(index==4||index==5||index==6){
            if(page==DISCOVER&&collectionOrigin!=DISCOVER)discover.resetCollection();
            playlists.clearSelectionPage();
            collectionOrigin=DISCOVER;group=null;history=false;
            page=PLAYLISTS;
            if(index==4)showHistory();
            else if(index==5)openList(Playlist.FAVORITES,false);
            else downloadHistory();
        }
    }
    boolean landscape() {
        return getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
    }
    int topHeight(){return tablet()?76:shortScreen()?52:64;}
    private boolean shortScreen() { return getResources().getConfiguration().screenHeightDp <= 640; }
    private boolean narrowLandscape() {
        return landscape() && getResources().getConfiguration().screenWidthDp < 660;
    }
    int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    void add(LinearLayout p, View v, int w, int h, float weight) {
        p.addView(v, new LinearLayout.LayoutParams(w > 0 ? dp(w) : w, h > 0 ? dp(h) : h, weight));
    }
    void pad(View v, int x, int y) { v.setPadding(dp(x), dp(y), dp(x), dp(y)); }
    SmoothShape rounded(Tone color, int radius) {
        SmoothShape g = new SmoothShape();
        if(color==WHITE || color==CLEAR)g.setColor(palette.color(color));
        else if(color==PRIMARY)palette.primaryFill(g);
        else palette.bind(g,d->d.setColor(palette.color(color)));
        g.setCornerRadius(dp(radius));
        return g;
    }
    SmoothShape searchField(){
        return rounded(PANEL,24);
    }
    void buttonBg(View v, Tone color, int radius) {
        ripple(v,rounded(color,radius),radius);
    }
    void ripple(View view,Drawable fill,int radius){
        view.setBackground(pressEffect(fill,radius));
    }
    // Foreground keeps touch feedback visible over artwork, gradients and recycled rows.
    void touchFeedback(View view,int radius){
        view.setForeground(pressEffect(null,radius));
    }
    void listFeedback(ListView list){
        list.setSelector(pressEffect(null,16));
        list.setDrawSelectorOnTop(true);
    }
    private RippleDrawable pressEffect(Drawable fill,int radius){
        RippleDrawable ripple=new RippleDrawable(ColorStateList.valueOf(palette.color(RIPPLE)),fill,rounded(WHITE,radius));
        palette.bind(ripple,d->d.setColor(ColorStateList.valueOf(palette.color(RIPPLE))));
        return ripple;
    }
    TextView label(String s, int size, Tone color, boolean bold) {
        return styleLabel(new TextView(this),s,size,color,bold);
    }
    TextView styleLabel(TextView t,String s,int size,Tone color,boolean bold){
        t.setText(s);
        t.setTextSize(size);
        palette.text(t,color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        if(customFont!=null)t.setTypeface(customFont,bold?Typeface.BOLD:Typeface.NORMAL);
        else if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return t;
    }
    ImageButton icon(int res, String desc, View.OnClickListener cb) {
        ImageButton v = new ImageButton(this);
        v.setImageResource(res);
        palette.icon(v,INK);
        v.setContentDescription(desc);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        pad(v, 12, 12);
        buttonBg(v, CLEAR, 28);
        v.setOnClickListener(cb);
        return v;
    }
    FrameLayout playableCover(ImageView art,Runnable action){
        FrameLayout box=new FrameLayout(this);
        box.addView(art,new FrameLayout.LayoutParams(FILL,FILL));
        ImageButton button=new ImageButton(this);
        button.setImageResource(R.drawable.cover_play);
        button.setContentDescription("播放歌单");
        button.setOnClickListener(v->{bounce(v);action.run();});
        button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        button.setBackground(null);
        button.setPadding(dp(13),dp(13),dp(7),dp(7));
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(44),dp(44),Gravity.END|Gravity.BOTTOM);
        lp.setMargins(0,0,dp(1),dp(1));box.addView(button,lp);
        return box;
    }
    ImageView image(int radius) {
        ImageView v = new ShapedImage(this);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        v.setBackground(rounded(SOFT, radius));
        v.setClipToOutline(true);
        return v;
    }
    private static final class ShapedImage extends ImageView {
        ShapedImage(Context context){super(context);}
        private int clipRecordedOutline(Canvas canvas){
            // Native View/RenderNode clips the hardware child to its outline.
            // A software Picture of an outgoing or not-yet-attached row has
            // no such step. Record the same shape, not a square bitmap under
            // a separately rounded background. Do not double-clip live rows.
            if(Build.VERSION.SDK_INT<33 || canvas.isHardwareAccelerated() ||
                    !getClipToOutline() || getOutlineProvider()!=ViewOutlineProvider.BACKGROUND ||
                    !(getBackground() instanceof SmoothShape))return -1;
            int save=canvas.save();
            // View.draw has already laid out and painted the background, so
            // its drawable bounds also match newly measured wide thumbnails.
            int sx=getScrollX(),sy=getScrollY();
            if(sx!=0||sy!=0)canvas.translate(sx,sy);
            ((SmoothShape)getBackground()).clipPaintedArea(canvas);
            if(sx!=0||sy!=0)canvas.translate(-sx,-sy);
            return save;
        }
        @Override protected void onDraw(Canvas canvas){
            int save=clipRecordedOutline(canvas);
            try{super.onDraw(canvas);}
            finally{if(save>=0)canvas.restoreToCount(save);}
        }
        @Override public void onDrawForeground(Canvas canvas){
            int save=clipRecordedOutline(canvas);
            try{super.onDrawForeground(canvas);}
            finally{if(save>=0)canvas.restoreToCount(save);}
        }
    }
    void margin(View v, int left, int top, int right, int bottom) {
        ((ViewGroup.MarginLayoutParams)v.getLayoutParams()).setMargins(dp(left),dp(top),dp(right),dp(bottom));
    }
    ImageView glyph(int resource, Tone tint) {
        ImageView view = new ImageView(this);
        view.setImageResource(resource);
        palette.icon(view,tint);
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
    }
    private void artwork(ImageView v, Track t, Bitmap bitmap) {
        v.setTag(t.id);
        // TransitionDrawable owns its layers. ImageView's reusable wrapper may be
        // cleared as soon as it is replaced by the transition.
        if (bitmap != null) v.setImageDrawable(new BitmapDrawable(getResources(),bitmap));
        else v.setImageDrawable(new MusicArtwork(MusicArtwork.COVER, t.title.hashCode()));
    }
    int coverCacheBytes(){return CoverStore.size()+songCovers.size()+(discover==null?0:discover.coverCacheBytes());}
    void clearCoverCache(){
        songCovers.clear();
        CoverStore.clear(getApplicationContext(),art);
        if(discover!=null)discover.clearCoverCache();
    }
    void downloadCover(ImageView view,DownloadLedger.Entry entry){songCovers.download(view,entry);}
    void thumbnail(ImageView v,Track t){songCovers.bind(v,t);}
    void frostThumbnail(ImageView v,Track t){songCovers.bindFrostPreview(v,t);}
    void watchCovers(ListView list){songCovers.watch(list,null);}
    private boolean frostedEntrance(View view,boolean running){
        boolean owns=false;
        if(header instanceof PlaylistHeader)owns|=((PlaylistHeader)header).sourceEntrance(view,running);
        if(searchBar instanceof PlaylistHeader)owns|=((PlaylistHeader)searchBar).sourceEntrance(view,running);
        if(discover!=null)owns|=discover.frostedEntrance(view,running);
        return owns;
    }
    private void frostedEntranceFrame(View view){
        if(header instanceof PlaylistHeader)((PlaylistHeader)header).entranceFrame(view);
        if(searchBar instanceof PlaylistHeader)((PlaylistHeader)searchBar).entranceFrame(view);
        if(discover!=null)discover.frostedEntranceFrame(view);
    }
    private void frostedSourceChanged(View view,boolean motionChange){
        if(header instanceof PlaylistHeader)((PlaylistHeader)header).sourceVisualChanged(view,motionChange);
        if(searchBar instanceof PlaylistHeader)((PlaylistHeader)searchBar).sourceVisualChanged(view,motionChange);
        if(discover!=null)discover.frostedSourceChanged(view,motionChange);
    }
    void refreshFrostedArtwork(ImageView view){frostedSourceChanged(view,false);}
    boolean frostedArtworkCrossesToolbar(ImageView view){
        return header instanceof PlaylistHeader && ((PlaylistHeader)header).artworkCrosses(view)
                || searchBar instanceof PlaylistHeader && ((PlaylistHeader)searchBar).artworkCrosses(view)
                || discover!=null && discover.frostedArtworkCrossesToolbar(view);
    }

    int dockIcon(int id){return NAV_ICONS[id];}
    String dockTitle(int id){return id==DockPreferences.CUSTOM?dockPrefs.title():DESTINATIONS[id];}
    void chooseDockPlaylist(Runnable changed){playlists.chooseDockPlaylist(changed);}
    void reorderDock(Runnable changed){playlists.reorderDock(changed);}
    boolean onDockPlaylist(){
        if(dockRoute.isEmpty())return false;
        return page==PLAYLISTS && dockRoute.equals("local:"+playlists.selected)
                || page==DISCOVER && discover.matchesDock(dockRoute);
    }
    private void orderDock(){
        if(tabletNav!=null){tabletNav.orderDock();return;}
        int custom=DockPreferences.CUSTOM;
        destinations[custom].setContentDescription(dockTitle(custom));
        navText[custom].setText(dockTitle(custom));
        dock.removeAllViews();
        boolean inline=landscape() && screenWidth()>=(dockPrefs.enabled()?760:620);
        for(int id:dockPrefs.order()){
            LinearLayout button=destinations[id];
            button.setOrientation(inline?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
            navIcon[id].getLayoutParams().width=dp(inline?36:52);
            navIcon[id].getLayoutParams().height=dp(inline || !landscape()?32:29);
            navText[id].getLayoutParams().width=inline?WRAP:FILL;
            navText[id].getLayoutParams().height=dp(inline?32:17);
            dock.addView(button);
        }
    }
    void refreshDockAppearance(){filter();}
    void refreshDock(){
        boolean wasPlaylist=onDockPlaylist();
        if(!dockPrefs.enabled() || !dockRoute.equals(dockPrefs.key()))dockRoute="";
        if(!validateDockTarget())orderDock();
        // Avoid rebuilding a hidden Home feed during the animated preference change.
        if(wasPlaylist || !settingsActive())filter();
    }
    private void dropDockPlaylist(){
        dockRoute="";
        dockPrefs.disable(true);
        orderDock();
        notice("歌单已移除，已关闭Dock栏歌单");
    }
    private boolean validateDockTarget(){
        if(!dockPrefs.enabled() || service==null || !service.ready())return false;
        Object target=playlists.dockTarget(dockPrefs.key());
        if(target==null){
            boolean lost=onDockPlaylist() && page==PLAYLISTS;
            dropDockPlaylist();
            if(lost){playlists.clearSelectionPage();page=HOME;}
        }else{
            String name=PlaylistView.entryTitle(target);
            if(name.equals(dockPrefs.title()))return false;
            dockPrefs.target(dockPrefs.key(),name);
            orderDock();
        }
        if(settingsActive())settings.syncDockOptions();
        return true;
    }
    private void openDockTab(int id){
        int pos=dock.indexOfChild(destinations[id]);
        for(int i=0;i<dock.getChildCount();i++)if(dock.getChildAt(i).isSelected())
            dockDirection=Integer.compare(pos,i);
        try{
            if(id==DockPreferences.CUSTOM)openDockPlaylist();
            else navigate(id==2?PLAYLISTS:id,TRACKS);
        }finally{dockDirection=0;}
    }
    private void openDockPlaylist(){
        if(!dockPrefs.enabled() || onDockPlaylist())return;
        if(service==null || !service.ready()){notice("歌单正在载入");return;}
        Object target=playlists.dockTarget(dockPrefs.key());
        if(target==null){dropDockPlaylist();filter();return;}
        selection.close();discover.cancelSelection();
        if(page==DISCOVER)discover.resetCollection();
        playlists.clearSelectionPage();history=false;group=null;fromStats=false;
        dockRoute=dockPrefs.key();
        if(target instanceof Playlist){
            collectionOrigin=DISCOVER;
            playlists.selected=((Playlist)target).id;page=PLAYLISTS;
        }else{
            collectionOrigin=PLAYLISTS;page=DISCOVER;
            discover.openCollection((CloudMusic.Playlist)target);
        }
        displayPage();
        enterPage(dockDirection<0?-32:32);
    }
    private int dockHeight(){return tablet()?preferences.getBoolean("dockLabels",true)?64:52:landscape()&&screenWidth()>=620?48:preferences.getBoolean("dockLabels",true)?(shortScreen()?52:56):48;}
    void updateDock(){
        if(sideRail()){recreate();return;}
        ViewGroup.LayoutParams lp=dock.getLayoutParams();
        lp.height=dp(dockHeight());dock.setLayoutParams(lp);
        for(TextView label:navText)visible(label,preferences.getBoolean("dockLabels",true));
    }
    private void buildDock() {
        dock = new LinearLayout(this){
            @Override public boolean onInterceptTouchEvent(MotionEvent event){
                return settingsActive() || hidePageDock() || super.onInterceptTouchEvent(event);
            }
        };
        dock.setGravity(Gravity.CENTER_VERTICAL);
        dock.setBackground(rounded(BAR,0));
        pad(dock, 6, 0);
        add(bottomBar, dock, landscape() ? 0 : FILL, dockHeight(), landscape() ? 1 : 0);
        for (int i = 0; i < destinations.length; i++) {
            final int key = i;
            LinearLayout button = destinations[i] = column();
            button.setGravity(Gravity.CENTER);
            button.setOnClickListener(v -> openDockTab(key));
            button.setContentDescription(dockTitle(i));
            button.setFocusable(true);
            buttonBg(button, CLEAR, 20);
            navIcon[i] = glyph(dockIcon(i), MUTED);
            navText[i] = label(dockTitle(i), 12, MUTED, false);
            navText[i].setGravity(Gravity.CENTER);
            StateListDrawable indicator=new StateListDrawable();
            indicator.addState(new int[]{android.R.attr.state_selected},rounded(SELECTED,16));
            indicator.addState(new int[0],rounded(CLEAR,16));
            navIcon[i].setBackground(indicator);
            navIcon[i].setDuplicateParentStateEnabled(true);
            navIcon[i].setScaleType(ImageView.ScaleType.FIT_CENTER);
            pad(navIcon[i],0,4);
            add(button,navIcon[i],52,32,0);
            add(button,navText[i],FILL,17,0);
            visible(navText[i],preferences.getBoolean("dockLabels",true));
            margin(navText[i], 0, 1, 0, 0);
            button.setLayoutParams(new LinearLayout.LayoutParams(0,FILL,1));
        }
        orderDock();
    }
    private void updateMiniFill(SmoothShape d){
        d.setColors(new int[]{MusicArtwork.blend(palette.color(PANEL),coverTone,.1f),
                palette.color(SOFT),palette.color(SELECTED)});
    }
    private TextView miniLabel(int size,Tone tone,boolean bold){
        TextView label=styleLabel(new TextView(this){
            @Override protected float getLeftFadingEdgeStrength(){return 0;}
            @Override protected float getRightFadingEdgeStrength(){
                Layout text=getLayout();
                int width=getWidth()-getCompoundPaddingLeft()-getCompoundPaddingRight();
                return text!=null && text.getLineWidth(0)>width?1f:0f;
            }
        },"",size,tone,bold);
        label.setEllipsize(null);
        label.setHorizontalFadingEdgeEnabled(true);
        label.setFadingEdgeLength(Math.round(label.getTextSize()));
        return label;
    }
    private void resetMiniMotion(){
        miniInfo.animate().cancel();
        miniInfo.setTranslationX(0);miniInfo.setAlpha(1);
        outgoingMini.animate().cancel();
        outgoingMini.setImageDrawable(null);outgoingMini.setVisibility(View.GONE);
    }
    private boolean commitMiniSwipe(boolean forward){
        if(service==null || service.current()==null)return false;
        long before=service.current().id;
        float offset=miniInfo.getTranslationX();
        int direction=forward?-1:1;
        // Freeze only the cropped metadata. Queue, transport and timeline never move.
        Bitmap old=null;
        if(fullMotion() && miniInfo.getWidth()>0 && miniInfo.getHeight()>0){
            old=Bitmap.createBitmap(miniInfo.getWidth(),miniInfo.getHeight(),Bitmap.Config.ARGB_8888);
            miniInfo.draw(new Canvas(old));
        }
        switchingMini=true;
        try{
            if(forward)next();else previous();
            if(service.current()==null || service.current().id==before)return false;
            if(currentId!=service.current().id)render();
        }finally{switchingMini=false;}
        resetMiniMotion();
        if(old!=null){
            outgoingMini.setImageBitmap(old);outgoingMini.setVisibility(View.VISIBLE);
            outgoingMini.setAlpha(1);outgoingMini.setTranslationX(offset);
            outgoingMini.animate().translationX(offset+direction*dp(68)).alpha(0).setDuration(155)
                    .withEndAction(()->{outgoingMini.setVisibility(View.GONE);outgoingMini.setImageDrawable(null);}).start();
        }
        enter(miniInfo,-direction*86,0);
        return true;
    }
    private void buildMini() {
        mini = new LinearLayout(this){
            private final android.graphics.Rect bounds=new android.graphics.Rect();
            private float startX,startY;
            private long startTrack;
            private boolean timeline,horizontal,consumed;
            private void settle(){
                miniInfo.animate().cancel();
                if(fullMotion() && miniInfo.getTranslationX()!=0)
                    miniInfo.animate().translationX(0).setDuration(180)
                            .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();
                else miniInfo.setTranslationX(0);
            }
            private boolean hit(View bar,MotionEvent e){
                if(bar==null || !bar.isShown() || bar.getParent()==null)return false;
                bar.getDrawingRect(bounds);
                offsetDescendantRectToMyCoords(bar,bounds);
                return bounds.contains((int)e.getX(),(int)e.getY());
            }
            private void cancelChild(MotionEvent e){
                MotionEvent cancel=MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                try{super.dispatchTouchEvent(cancel);}finally{cancel.recycle();}
                consumed=true;
            }
            @Override public boolean dispatchTouchEvent(MotionEvent e){
                int action=e.getActionMasked();
                if(action==MotionEvent.ACTION_DOWN){
                    startX=e.getRawX();startY=e.getRawY();startTrack=currentId;
                    resetMiniMotion();
                    horizontal=consumed=false;
                    timeline=hit(miniSeek,e);
                }else if(action==MotionEvent.ACTION_POINTER_DOWN || action==MotionEvent.ACTION_CANCEL){
                    settle();horizontal=miniDragging=false;
                    if(!consumed)cancelChild(e);
                }else if(!timeline && (action==MotionEvent.ACTION_MOVE || action==MotionEvent.ACTION_UP)){
                    float dx=e.getRawX()-startX,dy=startY-e.getRawY();
                    if(!consumed){
                        if(Math.abs(dx)>dp(12) && Math.abs(dx)>Math.abs(dy)*1.3f){
                            cancelChild(e);
                            horizontal=preferences.getBoolean("miniSwipe",true);
                        }else if(dy>dp(32) && dy>Math.abs(dx)*1.25f){
                            cancelChild(e);
                            expand(true);
                        }
                    }
                    if(horizontal){
                        if(action==MotionEvent.ACTION_MOVE){
                            float distance=Math.max(0,Math.abs(dx)-dp(12));
                            float limit=Math.min(miniInfo.getWidth()*.82f,dp(130));
                            miniInfo.setTranslationX(Math.copySign(Math.min(distance,limit),dx));
                        }else{
                            boolean crossed=Math.abs(dx)>=dp(52) && Math.abs(dx)>Math.abs(dy)*1.3f;
                            if(!crossed || startTrack!=currentId || !commitMiniSwipe(dx<0))settle();
                        }
                    }
                }
                if(!consumed)super.dispatchTouchEvent(e);
                return true;
            }
        };
        mini.setOrientation(LinearLayout.VERTICAL);
        SmoothShape miniFill=new SmoothShape();
        miniFill.setCornerRadius(dp(17));
        miniFill.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        palette.bind(miniFill,this::updateMiniFill);
        mini.setBackground(miniFill);
        mini.setClipToOutline(true);
        boolean besideDock=landscape()&&!tablet();
        add(bottomBar, mini, besideDock ? 0 : FILL, WRAP, besideDock ? (narrowLandscape() ? 1.6f : 1.25f) : 0);
        if(tablet())margin(mini,16+gutter(),8,16+gutter(),sideRail()?10:2);
        else margin(mini, 12, landscape()?3:5, landscape() ? 0 : 12, landscape()?3:6);
        LinearLayout strip = miniStrip = row();
        strip.setPadding(dp(9), 0, dp(5), 0);
        add(mini, strip, FILL, tablet()?68:landscape()?48:shortScreen() ? 52 : 60, 0);
        LinearLayout open = miniInfo = row();
        open.setOnClickListener(v -> expand(true));
        open.setFocusable(true);
        buttonBg(open, CLEAR, 10);
        thumb = image(9);
        add(open, thumb, 44, 44, 0);
        LinearLayout meta = column();
        pad(meta, tablet()?11:7, 0);
        title=miniLabel(15,INK,true);
        artist=miniLabel(12,MUTED,false);
        add(meta,title,FILL,23,0);
        add(meta,artist,FILL,19,0);
        add(open,meta,0,WRAP,1);
        FrameLayout window=new FrameLayout(this);
        window.addView(open,new FrameLayout.LayoutParams(FILL,FILL));
        outgoingMini=new ImageView(this);
        outgoingMini.setScaleType(ImageView.ScaleType.FIT_XY);
        outgoingMini.setVisibility(View.GONE);
        outgoingMini.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        window.addView(outgoingMini,new FrameLayout.LayoutParams(FILL,FILL));
        add(strip,window,0,FILL,1);
        open.setContentDescription("展开播放器");
        int slot=tablet()?48:screenWidth()<360 || narrowLandscape()?40:44;
        ImageButton back=icon(R.drawable.previous,"上一首",v->previous());
        ImageButton forward=icon(R.drawable.next,"下一首",v->next());
        ImageButton queueButton=icon(R.drawable.queue,"播放队列",v->upcoming());
        for(ImageButton button:new ImageButton[]{back,forward,queueButton})pad(button,(slot-24)/2,12);
        add(strip,back,slot,48,0);
        miniPlay = icon(R.drawable.play,"播放",v -> toggle());
        palette.icon(miniPlay,PRIMARY);
        pad(miniPlay,9,9);
        add(strip,miniPlay,48,48,0);
        add(strip,forward,slot,48,0);
        timelineIndex=strip.getChildCount();
        miniTrack=row();
        miniTrack.setVisibility(View.GONE);
        miniElapsed=label("",tablet()?13:12,MUTED,false);miniTotal=label("",tablet()?13:12,MUTED,false);
        miniElapsed.setGravity(Gravity.CENTER);miniTotal.setGravity(Gravity.CENTER);
        miniSeek=new SeekBar(this);miniSeek.setContentDescription("迷你播放器进度");
        palette.progress(miniSeek);pad(miniSeek,8,0);
        miniSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            private long track;
            public void onStartTrackingTouch(SeekBar s){track=currentId;miniDragging=true;}
            public void onProgressChanged(SeekBar s,int value,boolean user){if(user)miniElapsed.setText(time(value));}
            public void onStopTrackingTouch(SeekBar s){
                if(miniDragging && service!=null && currentId==track)service.seek(s.getProgress());
                miniDragging=false;
            }
        });
        add(miniTrack,miniElapsed,58,FILL,0);
        add(miniTrack,miniSeek,0,FILL,1);
        add(miniTrack,miniTotal,58,FILL,0);
        if(sideRail()&&contentWidth()>=800)add(strip,icon(R.drawable.equalizer,"均衡器",v->{if(settingsActive())settings.restore(SettingsView.EQ,0);else drawerSettings(SettingsView.EQ);}),48,48,0);
        add(strip,queueButton,slot,48,0);
    }
    int timelineOptions(){return layoutChoice("miniSeek",timelineDefault());}
    void miniTimeline(float amount,int options){
        // A phone sharing a row with the dock needs a separate line for the scrubber.
        boolean inline=tablet()?contentWidth()>=660:landscape() && screenWidth()>=620 && (options&2)==0;
        if(miniTrack.getParent()==null || inlineTimeline!=inline){
            if(miniTrack.getParent()!=null)((ViewGroup)miniTrack.getParent()).removeView(miniTrack);
            inlineTimeline=inline;
            if(inline){
                miniStrip.addView(miniTrack,timelineIndex,new LinearLayout.LayoutParams(0,dp(48),1));
            }else add(mini,miniTrack,FILL,38,0);
        }
        visible(miniTrack,amount>0);
        miniTrack.setAlpha(amount);
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)miniTrack.getLayoutParams();
        if(inlineTimeline)lp.weight=amount*1.15f;
        else lp.height=Math.round(dp(38)*amount);
        miniTrack.requestLayout();
    }
    private void toggle() { discover.cancelSelection(); if (service != null) service.toggle(); }
    private void previous() { discover.cancelSelection(); if(service!=null)service.previous(); }
    private void next() { discover.cancelSelection(); if (service != null) service.advance(true); }
    // Keep ordinary taps and accessibility actions on the same click handlers.
    private final class PlayerGestures implements View.OnTouchListener {
        private float x, y;
        @Override public boolean onTouch(View v, MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                x=e.getRawX(); y=e.getRawY();
                v.drawableHotspotChanged(e.getX(),e.getY());
                v.setPressed(true);
                return true;
            }
            if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) v.setPressed(false);
            if (e.getActionMasked() != MotionEvent.ACTION_UP) return true;
            v.setPressed(false);
            float dx=e.getRawX()-x, dy=e.getRawY()-y;
            if (Math.max(Math.abs(dx),Math.abs(dy)) < dp(14)) return v.performClick();
            if (Math.abs(dx)>dp(58) && Math.abs(dx)>Math.abs(dy)*1.3f) {
                if (dx<0) next();
                else if (service!=null) service.previous();
            } else if (Math.abs(dy)>dp(38) && Math.abs(dy)>Math.abs(dx) && (dy>0)==expanded) {
                expand(!expanded);
            }
            return true;
        }
    }
    private void buildLibrary() {
        library = column();
        library.setFocusableInTouchMode(true);
        library.setDefaultFocusHighlightEnabled(false);
        header = new PlaylistHeader(this);
        header.setPadding(dp(4),0,dp(8),0);
        add(library,header,FILL,topHeight(),0);
        menuButton=menuIcon();
        add(header,menuButton,48,48,0);
        margin(menuButton,2,0,4,0);
        goBack = icon(R.drawable.back,"返回",v -> onBackPressed());
        add(header,goBack,48,48,0);
        heading = label("首页",25,INK,true);
        add(header,heading,0,FILL,1);
        categories = row();
        if (landscape()||tablet()) {
            if(tablet())add(header,categories,Math.min(322,contentWidth()/2),46,0);
            else add(header,categories,0,48,1);
            margin(categories,0,0,8,0);
        }
        importButton = icon(R.drawable.add,"导入音乐",v -> {
            if(page==PLAYLISTS)playlists.headerAction();else importMusic();
        });
        pad(importButton,9,9);
        homePlatform=platforms.button();
        add(header,homePlatform,48,48,0);
        headerSearch=icon(R.drawable.search,"搜索",v->{
            boolean platformVisible=homePlatform.getVisibility()==View.VISIBLE && !onDockPlaylist();
            finder.show(header,platformVisible?homePlatform:null,!platformVisible,platformVisible,"");
        });
        add(header,headerSearch,48,48,0);
        add(header,importButton,48,48,0);
        buildSearch();

        if (!landscape()&&!tablet()) {
            add(library,categories,FILL,48,0);
            margin(categories,16,0,16,6);
        }
        for (int i=0;i<3;i++) {
            int section = i;
            TextView t = tabs[i] = label(CATEGORIES[i],16,MUTED,true);
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(v -> navigate(LIBRARY,section));
            add(categories,t,0,FILL,1);
        }
        resultsHeader = row();
        resultsHeader.setPadding(dp(14),0,dp(8),0);
        playAll = row();
        add(playAll,glyph(R.drawable.play,ACCENT),24,24,0);
        add(playAll,label("播放全部",15,INK,true),WRAP,48,0);
        buttonBg(playAll,CLEAR,12);
        playAll.setOnClickListener(v -> {
            if (service == null || rows.isEmpty()) return;
            dismissKeyboard();
            List<Long> ids = new ArrayList<>(rows.size());
            for (Track t : rows) ids.add(t.id);
            service.playAll(ids,page==PLAYLISTS?playlists.current:null);
        });
        add(resultsHeader,playAll,WRAP,48,0);
        margin(playAll,0,0,12,0);
        counter = label("",14,MUTED,false);
        add(resultsHeader,counter,0,48,1);
        sort = icon(R.drawable.sort,"排序",v -> {
            alphabetical = !alphabetical;
            filter();
            selectSong(0,0);
            if (service != null) service.message(alphabetical ? "按歌名排序" : "按导入顺序排列");
        });
        listMenu=icon(R.drawable.more,"歌曲列表操作",v->songListOptions(rows,selectionTitle(),()->startSelection(null)));
        add(resultsHeader,listMenu,46,44,0);
        add(resultsHeader,sort,48,48,0);
        LinearLayout tracks=library;
        if(tablet()){
            libraryBody=row();libraryBody.setGravity(Gravity.TOP);
            add(library,libraryBody,FILL,0,1);
            groupList=new PressFeedback.Rows(this);groupList.setDivider(null);listFeedback(groupList);
            groupList.setBackground(rounded(SOFT,20));groupList.setClipToOutline(true);
            groupAdapter=new BaseAdapter(){
                public int getCount(){return groupNames.size();}
                public String getItem(int index){return groupNames.get(index);}
                public long getItemId(int index){return index;}
                public View getView(int i,View old,ViewGroup parent){
                    GroupRow row=old instanceof GroupRow?(GroupRow)old:new GroupRow();
                    String key=getItem(i);row.bind(key);
                    boolean active=key.equals(group);
                    row.setBackground(active?rounded(SELECTED,18):null);
                    palette.text(row.title,active?ACCENT:INK);
                    return row;
                }
            };
            groupList.setAdapter(groupAdapter);
            groupList.setOnItemClickListener((p,v,i,id)->{
                int direction=Integer.compare(i,groupNames.indexOf(group));
                if(direction==0)return;
                selection.close();group=groupNames.get(i);filter();selectSong(0,0);
                enter(songs,0,22*direction);enter(counter,0,12*direction);
            });
            add(libraryBody,groupList,Math.min(310,contentWidth()/3),FILL,0);
            margin(groupList,14,6,6,12);
            if(twinPane()){
                playlistSummary=new PlaylistSummary(this);
                add(libraryBody,playlistSummary,PlaylistSummary.width(this),FILL,0);
            }
            tracks=column();add(libraryBody,tracks,0,FILL,1);
        }
        add(tracks,resultsHeader,FILL,48,0);

        songs = new PressFeedback.Rows(this);
        songs.setDivider(null);
        songs.setAdapter(adapter);
        songCovers.watch(songs,songActions);
        songs.setOnItemClickListener((p,v,i,id) -> {
            if (showGroups()) {
                groupTop=songs.getFirstVisiblePosition();groupOffset=listOffset();
                group = groupNames.get(i);
                displayPage();
                enterPage(34);
            } else playRow(i);
        });
        songs.setOnItemLongClickListener((p,v,i,id) -> {
            if (showGroups()) return false;
            if(!selection.toggle(rows.get(i)))startSelection(rows.get(i));
            return true;
        });
        add(tracks,songs,FILL,0,1);
        empty = column();
        empty.setGravity(Gravity.CENTER);
        add(tracks,empty,FILL,0,1);
        emptyArt = glyph(R.drawable.headphones,ACCENT);
        add(empty,emptyArt,42,42,0);
        emptyTitle = label("",19,INK,true);
        emptyTitle.setGravity(Gravity.CENTER);
        add(empty, emptyTitle,FILL,36,0);
        margin(emptyTitle,0,12,0,0);
        emptyText = label("",14,MUTED,false);
        emptyText.setGravity(Gravity.CENTER);
        add(empty,emptyText,FILL,28,0);
        TextView action = label("导入音乐",15,ON_PRIMARY,true);
        action.setGravity(Gravity.CENTER);
        buttonBg(action,PRIMARY,24);
        action.setOnClickListener(v -> importMusic());
        addFirst = action;
        add(empty,action,152,48,0);
        margin(action,0,20,0,0);
    }
    void showHistory() {
        historyOrigin=page;
        page=HOME;
        history=true;
        group=null;
        displayPage();
        enterPage(34);
    }
    private void buildSearch() {
        searchBar = new PlaylistHeader(this);
        searchBar.setBackground(searchField());
        add(library,searchBar,FILL,48,0);
        margin(searchBar,searchInset(),(topHeight()-48)/2,8,(topHeight()-48)/2);
        add(searchBar,icon(R.drawable.back,"退出本地搜索",v->closeSearch()),44,48,0);
        ImageView localIcon=glyph(R.drawable.library,ACCENT);
        pad(localIcon,10,11);add(searchBar,localIcon,44,48,0);
        search = new EditText(this);styleInput(search);
        search.setHint("搜索本地歌曲、歌手或专辑");
        search.setTextSize(15);
        search.setSingleLine();
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setOnEditorActionListener((v, action, event) -> { dismissKeyboard(); return true; });
        palette.input(search);
        search.setBackground(null);
        pad(search,2,0);
        add(searchBar,search,0,FILL,1);
        clearSearch=icon(R.drawable.close,"清空搜索",v->finder.show(searchBar,null,true,false,""));
        add(searchBar,clearSearch,32,44,0);pad(clearSearch,6,12);
        search.setFocusable(false);
        search.setOnClickListener(v->finder.show(searchBar,null,true,false,search.getText().toString()));
        add(searchBar,icon(R.drawable.search,"搜索本地音乐",v->search.performClick()),48,48,0);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int a,int b,int c) {}
            public void onTextChanged(CharSequence s,int a,int b,int c) {}
            public void afterTextChanged(Editable s) {
                if (page == SEARCH) { filter(); selectSong(0,0); }
            }
        });
    }

    private boolean splitGroups(){return tablet() && contentWidth()>=680 && page==LIBRARY && category!=TRACKS;}
    private boolean showGroups() { return page == LIBRARY && category != TRACKS && group == null && !splitGroups(); }
    private String categoryName(Track track) {
        return category == ARTISTS ? credit(track) : track.album.isEmpty() ? "未知专辑" : track.album;
    }
    private void filter() {
        // Observe logical destinations, not visibility changes from settings,
        // dialogs, keyboard, layout or a newly recreated Activity.
        boolean atHome=homeShowing();
        if(atHome && Boolean.FALSE.equals(previousHomeDestination)
                && preferences.getBoolean("homeAutoTop",true))home.resetViewport();
        previousHomeDestination=atHome;
        songActions.close();
        boolean landing = page == HOME && !history;
        boolean browsing = page == LIBRARY,downloading=page==DOWNLOADS;
        if (group != null && service != null && service.ready()
                && service.library().stream().noneMatch(t -> categoryName(t).equals(group))) {
            group = null;
        }
        boolean listPage=page==PLAYLISTS;
        if(listPage)playlists.bind(service);
        Playlist selectedList=listPage?playlists.current:null;
        boolean awaitingDock=listPage && selectedList==null && onDockPlaylist() && (service==null || !service.ready());
        boolean index=listPage && selectedList==null && !awaitingDock;
        if(index)discover.loadProfile(false);
        boolean liked=selectedList!=null && selectedList.id==Playlist.FAVORITES;
        if(playlistSummary!=null){
            visible(playlistSummary,selectedList!=null);
            if(selectedList!=null)playlistSummary.local(selectedList,selectedList.ids.isEmpty()?null:service.local(selectedList.ids.get(0)));
            else playlistSummary.scrollTo(0,0);
        }
        visible(playlists,index);
        visible(home,landing);
        visible(stats,page==STATS);
        visible(downloadPage,downloading);
        visible(headerSearch,!downloading&&page!=STATS);
        boolean custom=onDockPlaylist();
        visible(homePlatform,custom?dockPrefs.showsLogo():landing || index);
        heading.setTextSize(tablet()?29:screenWidth()<360?22:25);
        visible(goBack,!custom && (page==STATS || browsing || history || downloading || group!=null || selectedList!=null));
        visible(menuButton,custom?!sideRail():
                page!=STATS && !sideRail() && !browsing && !history && !downloading && group==null && selectedList==null);
        visible(importButton,!selection.active() && selectedList!=null && !liked);
        importButton.setImageResource(selectedList==null?R.drawable.add:R.drawable.more);
        importButton.setContentDescription(index?"新建歌单":selectedList!=null?"管理歌单":"导入音乐");
        visible(searchBar,page==SEARCH && !selection.active());
        visible(clearSearch,search.length()>0);
        visible(categories,browsing && (group==null||splitGroups()));
        if(libraryBody!=null){
            visible(libraryBody,!(page==DISCOVER||index||landing||downloading||page==STATS));
            visible(groupList,splitGroups());
        }
        visible(heading,tablet() || !landscape() || !browsing || group != null);
        if(tablet()){
            int homeBleed=dp(gutter());
            header.setPadding(dp(goBack.getVisibility()==View.VISIBLE||menuButton.getVisibility()==View.VISIBLE||!sideRail()?2:18)+homeBleed,
                    0,dp(8)+homeBleed,0);
        }
        updateChrome();
        if(custom && selectedList!=null && playlistSummary==null)
            localPlaylistCredit(heading,selectedList,AREA_DOCK,selectedList.name);
        else{
            mark(heading,null,false);heading.setContentDescription(null);
            heading.setText(custom && listPage?selectedList==null?dockPrefs.title():selectedList.name:page==STATS?"本地主页":landing ? "首页" : history ? "最近播放" : downloading?"下载记录":group != null&&!splitGroups() ? group :
                selectedList!=null ? playlistSummary==null||liked?selectedList.name:"我的歌单" : page==SEARCH?"搜索":listPage?"我的":browsing?"本地音乐":DESTINATIONS[page]);
        }
        int origin=downloading?downloadOrigin:history || browsing?PLAYLISTS:page==SEARCH?searchOrigin:page;
        if(origin==LIBRARY)origin=PLAYLISTS;
        if(page==DISCOVER && collectionOrigin!=DISCOVER)origin=collectionOrigin;
        if(origin==STATS)origin=-1;
        if(tabletNav!=null){
            int active=history?4:browsing?3:liked?5:downloading?6:origin==PLAYLISTS?2:origin;
            tabletNav.select(custom?TabletNav.CUSTOM:active);
        }else for(int i=0;i<destinations.length;i++) {
            boolean on = (custom?DockPreferences.CUSTOM:origin==PLAYLISTS?2:origin)==i;
            Tone tint = on ? ACCENT : MUTED;
            destinations[i].setSelected(on);
            palette.text(navText[i],tint);
            palette.icon(navIcon[i],on?PRIMARY:MUTED);
        }
        discover.display(page == DISCOVER, service);
        if(page==DISCOVER)discover.updateToolbar();
        if(page!=DISCOVER)refreshPlaylistBackdrop();
        if(landing)home.bind();
        if (page == DISCOVER || index || landing || downloading || page==STATS) {
            if(page==STATS)stats.bind(service);
            if(downloading)downloadPage.bind(service);
            visible(songs,false);
            visible(empty,false);
            visible(resultsHeader,false);
            return;
        }
        for(int i=0;i<tabs.length;i++) {
            boolean on = category==i;
            tabs[i].setSelected(on);
            palette.text(tabs[i],on?ACCENT:MUTED);
            buttonBg(tabs[i],on?SELECTED:CLEAR,14);
        }
        if (service==null || !service.ready()) {
            visible(songs,false);
            visible(empty,false);
            visible(resultsHeader,false);
            return;
        }
        String q = page == SEARCH ? search.getText().toString().trim().toLowerCase(Locale.ROOT) : "";
        rows.clear();
        groups.clear();
        groupNames.clear();
        long ms=0;
        if(selectedList!=null){
            for(long id:selectedList.ids){
                Track t=service.local(id);
                if(t!=null){rows.add(t);ms+=t.duration;}
            }
        }else for (Track t : history?service.history():service.library()) {
            if (page == HOME && t.lastPlayed == 0) continue;
            if(splitGroups()){
                String key=categoryName(t);
                groups.computeIfAbsent(key,k->new ArrayList<>()).add(t);
                if(group==null)group=key;
                if(!key.equals(group))continue;
            }else if (group != null && !categoryName(t).equals(group)) continue;
            if (!q.isEmpty() && !(t.title+" "+t.artist+" "+t.album).toLowerCase(Locale.ROOT).contains(q)) continue;
            if (showGroups()) groups.computeIfAbsent(categoryName(t),key -> new ArrayList<>()).add(t);
            rows.add(t);
            ms += t.duration;
        }
        if (page == HOME) rows.sort((a,b) -> Long.compare(b.lastPlayed,a.lastPlayed));
        else if (alphabetical && !listPage) rows.sort((a,b) -> a.title.compareToIgnoreCase(b.title));
        groupNames.addAll(groups.keySet());
        if(groupList!=null){
            visible(groupList,splitGroups()&&!groupNames.isEmpty());
            groupAdapter.notifyDataSetChanged();
        }
        if(selection.active())selection.reconcile(selectionScope(),rows);
        boolean none=rows.isEmpty();
        visible(resultsHeader,!selection.active() && !landing && !none && !(keyboard && landscape()));
        visible(sort,!selection.active() && !showGroups() && !history && !listPage);
        visible(listMenu,!showGroups() && (selectedList==null || liked));
        palette.icon(sort,alphabetical ? ACCENT : MUTED);
        visible(playAll,!selection.active() && !showGroups());
        counter.setText(showGroups() ? groupNames.size()+(category == ARTISTS ? " 位歌手" : " 张专辑") :
                (splitGroups()?group+"   ·   ":"")+rows.size()+" 首   ·   "+time(ms));
        visible(songs,!landing && !none);
        visible(empty,!landing && none);
        if(!landing && none) {
            boolean first = service.library().isEmpty();
            boolean noMatch = !q.isEmpty();
            boolean choose=selectedList!=null && !liked && !first;
            visible(addFirst,!history && !liked && (first || choose) && !noMatch && !keyboard);
            ((TextView)addFirst).setText(choose?"选择歌曲":"导入音乐");
            addFirst.setOnClickListener(v->{
                if(choose)playlists.pickTracks(selectedList,selectedList.name);else importMusic();
            });
            visible(emptyArt,!keyboard && !landscape());
            emptyArt.setImageResource(history?R.drawable.history:liked?R.drawable.outline:listPage?R.drawable.playlists:
                    page==SEARCH?R.drawable.search:R.drawable.headphones);
            emptyTitle.setText(noMatch?"没有找到歌曲":history?"还没有播放记录":liked?"还没有收藏":listPage?"歌单还是空的":"曲库是空的");
            emptyText.setText(noMatch?"换个关键词试试":history?"播放过的歌曲会显示在这里":
                    liked?"轻点歌曲旁的爱心来收藏":listPage && !first?"从曲库挑几首喜欢的歌":"选择手机里的音乐，随时离线听");
        }
        adapter.notifyDataSetChanged();
    }
    boolean expandCurrent(Track t){
        if(service==null || t==null || service.current()==null)return false;
        Track now=service.current();
        boolean same=currentVideo(t);
        if(!same && (t.cloudId==0)!=(now.cloudId==0)){
            Track local=service.match(t.cloudId==0?now:t);
            same=local!=null && local.id==(t.cloudId==0?t.id:now.id);
        }
        if(!same)return false;
        if(!expanded)expand(true);
        return true;
    }
    void selectionChanged(){
        songActions.close();
        boolean normal=!selection.active();
        if(!normal && tip!=null && tip.getParent()!=null){
            ((ViewGroup)tip.getParent()).removeView(tip);tip=null;
        }
        visible(importButton,normal && page==PLAYLISTS && playlists.current!=null && playlists.current.id>0);
        visible(sort,normal && !showGroups() && !history && page!=PLAYLISTS);
        visible(searchBar,normal && page==SEARCH);
        if(page!=DISCOVER && !homeShowing()){
            visible(resultsHeader,normal && !rows.isEmpty() && !(keyboard && landscape()));
        }
        visible(playAll,normal && !showGroups());
        adapter.notifyDataSetChanged();
        if(page==DISCOVER)discover.selectionChanged();
        else if(homeShowing())home.selectionChanged();
    }
    String selectionTitle(){
        if(page==DISCOVER)return discover.selectionTitle();
        if(homeShowing())return "今日随听";
        if(page==PLAYLISTS && playlists.current!=null)return playlists.current.name;
        if(page==SEARCH)return search.getText().toString();
        return heading.getText().toString();
    }
    void songListOptions(List<Track> source,String label,Runnable select){
        if(source.isEmpty())return;
        List<Track> snapshot=new ArrayList<>(source);
        LinearLayout panel=sheetContent(label);
        option(panel,R.drawable.automatic,"多选",select);
        option(panel,R.drawable.add_next,"下一首播放",()->service.enqueueSongs(snapshot,true));
        option(panel,R.drawable.queue,"加入队尾",()->service.enqueueSongs(snapshot,false));
        option(panel,R.drawable.playlists,"加入歌单",()->addToList(snapshot,""));
        presentSheet();
    }
    void selectLocalSongs(){startSelection(null);}
    private void startSelection(Track initial){
        if(homeShowing()){home.startSelection(initial);return;}
        selection.start(selectionScope(),rows,ListenList.local(page==PLAYLISTS?playlists.current:null),initial);
    }
    private SongSelection.Scope selectionScope(){
        Playlist list=page==PLAYLISTS?playlists.current:null;
        return history?SongSelection.Scope.HISTORY:list==null?SongSelection.Scope.LIBRARY:
                list.id==Playlist.FAVORITES?SongSelection.Scope.FAVORITES:SongSelection.Scope.PLAYLIST;
    }
    private void playRow(int index) {
        if(index>=0 && index<rows.size() && selection.toggle(rows.get(index)))return;
        if (service == null || index<0 || index >= rows.size() || expandCurrent(rows.get(index))) return;
        dismissKeyboard();
        List<Long> ids = new ArrayList<>(rows.size());
        for (Track track : rows) ids.add(track.id);
        service.play(ids,rows.get(index).id,page==PLAYLISTS?playlists.current:null);
    }
    final class SongRow extends LinearLayout {
        final ImageView artView = image(9);
        final TextView name = label("",16,INK,true), by = label("",13,MUTED,false);
        final TextView played=label("",tablet()?14:12,MUTED,false);
        final TextView album=tablet()?label("",14,MUTED,false):null;
        final TextView length=tablet()?label("",14,MUTED,false):null;
        final ImageButton like = icon(R.drawable.outline,"收藏",v -> {
            if (service != null) {bounce(v);service.setFavorite((Track)v.getTag());}
        });
        final ImageButton menu = icon(R.drawable.more,"歌曲操作",v -> options((Track)v.getTag()));
        final FrameLayout playbackSource=new FrameLayout(MainActivity.this);
        final ImageView playbackLogo=new ImageView(MainActivity.this);
        final TextView playbackLocal=label("本",13,MUTED,true);
        final SwipeRow swipe;
        final TextView removeAction,check;
        SongRow() {
            super(MainActivity.this);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(18),dp(8),dp(6),dp(8));
            add(this,artView,48,48,0);
            LinearLayout text = column();
            pad(text,12,0);
            add(text,name,FILL,25,0);
            add(text,by,FILL,21,0);
            if(!tablet())add(text,played,FILL,20,0);
            add(this,text,0,WRAP,1);
            if(tablet()){
                add(this,album,0,48,.68f);
                add(this,played,145,48,0);
                length.setGravity(Gravity.CENTER);add(this,length,76,48,0);
            }
            like.setFocusable(false);
            menu.setFocusable(false);
            palette.icon(menu,MUTED);
            add(this,like,48,48,0);
            playbackSource.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            playbackSource.addView(playbackLogo,new FrameLayout.LayoutParams(dp(24),dp(24),Gravity.CENTER));
            playbackLogo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            playbackLogo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            playbackLocal.setGravity(Gravity.CENTER);
            playbackLocal.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            // Box and text follow the app palette, independent of branded icon colors.
            SmoothShape localBox=rounded(CLEAR,5);
            palette.bind(localBox,d->d.setStroke(dp(1),palette.color(MUTED)));
            playbackLocal.setBackground(localBox);
            playbackSource.addView(playbackLocal,new FrameLayout.LayoutParams(dp(25),dp(25),Gravity.CENTER));
            add(this,playbackSource,43,48,0);
            add(this,menu,48,48,0);
            check=selection.marker(this);
            swipe=new SwipeRow(MainActivity.this,songActions,this,text);
            TextView next=swipe.action(R.drawable.add_next,"下一首",false);
            TextView addList=swipe.action(R.drawable.playlists,"加歌单",false);
            removeAction=swipe.action(R.drawable.trash,"移除",true);
            swipe.onAction(next,()->service.enqueue(((Track)getTag()).id,true));
            swipe.onAction(addList,()->playlists.addSong((Track)getTag()));
            touchFeedback(this,14);
            setOnLongClickListener(v->{Track t=(Track)getTag();if(!selection.toggle(t))startSelection(t);return true;});
        }
        void bind(Track t){bind(t,false);}
        void bind(Track t,boolean preview) {
            setTag(t);
            Playlist list=page==PLAYLISTS && !expanded?playlists.current:null;
            long scope=list==null?Playlist.NONE:list.id;
            swipe.bind(t.id,scope,!selection.active() && (t.cloudId==0 || list!=null));
            selection.bind(check,t);
            removeAction.setText(list==null?"移除":scope==Playlist.FAVORITES?"取消喜欢":"移出歌单");
            swipe.onAction(removeAction,()->{
                if(list==null) confirmRemoval(t);
                else if(scope>0) service.removeMember(scope,t.id);
                else if(t.favorite) service.setFavorite(t);
            });
            landscapeSongTitle(name,t);
            int area=list!=null && onDockPlaylist()?AREA_DOCK:homeShowing() || list!=null && playlists.fromHome?AREA_HOME:
                    AREA_CREATED;
            palette.text(name,service!=null && service.current()!=null && service.current().id==t.id ? ACCENT : INK);
            boolean wideRow=tablet()&&!homeShowing()&&(!splitGroups()||contentWidth()>=900);
            if(tablet()){
                visible(album,wideRow&&!history&&!splitGroups()&&!(list!=null&&playlistSummary!=null)&&contentWidth()>=700);
                visible(length,wideRow);
                album.setText(t.album);length.setText(time(t.duration));
            }
            songCredit(by,t,t.midi && t.duration==0?"MIDI  ·  首次播放时合成":
                    wideRow?credit(t):landscape()&&!tablet()?time(t.duration):credit(t)+"  ·  "+time(t.duration),history?0:area);
            if(history){
                java.time.LocalDateTime when=java.time.Instant.ofEpochMilli(t.lastPlayed).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
                long days=java.time.temporal.ChronoUnit.DAYS.between(when.toLocalDate(),java.time.LocalDate.now());
                String stamp=(days==0?"今天 ":days==1?"昨天 ":"")+when.format(java.time.format.DateTimeFormatter.ofPattern(
                        days==0 || days==1?"HH:mm":"yyyy-MM-dd HH:mm",Locale.CHINA));
                played.setText(stamp);
                MusicPlatform platform=t.cloudId>0?t.platform:null;
                playbackSource.setContentDescription(platform==null?"本地":platform.title);
                visible(playbackLogo,platform!=null);
                visible(playbackLocal,platform==null);
                if(platform!=null)playbackLogo.setImageResource(platforms.icon(platform));
            }
            visible(played,history);
            menu.setTag(t);
            like.setTag(t);
            visible(menu,!selection.active());
            visible(like,!selection.active() && !history && (t.cloudId==0 || list!=null));
            visible(playbackSource,history && !selection.active());
            menu.setImageResource(R.drawable.more);
            menu.setContentDescription("歌曲操作");
            setHeart(like,service!=null && service.liked(t));
            sizeThumbnail(artView,t,48);
            if(preview)frostThumbnail(artView,t);else thumbnail(artView,t);
        }
    }
    private final class GroupRow extends LinearLayout {
        final ImageView artView = image(category == ARTISTS ? 28 : 10);
        final TextView title = label("",16,INK,true), count = label("",13,MUTED,false);
        GroupRow() {
            super(MainActivity.this);
            pad(this,18,9);touchFeedback(this,14);
            setGravity(Gravity.CENTER_VERTICAL);
            add(this,artView,56,56,0);
            LinearLayout text=column();
            pad(text,14,0);
            add(text,title,FILL,26,0);
            add(text,count,FILL,20,0);
            add(this,text,0,WRAP,1);
            add(this,glyph(R.drawable.forward,MUTED),18,18,0);
        }
        void bind(String key) {
            List<Track> items = groups.get(key);
            title.setText(key);
            count.setText(items.size()+" 首歌曲");
            artView.setBackground(rounded(SOFT,category == ARTISTS ? 28 : 10));
            thumbnail(artView,items.get(0));
        }
    }
    private final class TrackAdapter extends BaseAdapter implements PlaylistHeader.PreviewSource {
        public int getCount() { return showGroups()?groupNames.size():rows.size(); }
        public Object getItem(int i) { return showGroups()?groupNames.get(i):rows.get(i); }
        public long getItemId(int i) { return i<0 || i>=getCount()?AdapterView.INVALID_ROW_ID:showGroups()?i:rows.get(i).id; }
        public int getViewTypeCount() { return 2; }
        public int getItemViewType(int i) { return showGroups()?1:0; }
        @Override public View bindFrostPreview(int i,View recycled){
            if(showGroups()||i<0||i>=rows.size())return null;
            SongRow view=recycled instanceof SwipeRow?(SongRow)((SwipeRow)recycled).face:new SongRow();
            view.bind(rows.get(i),true);
            return view.swipe;
        }
        public View getView(int i,View recycled,ViewGroup parent) {
            if (showGroups()) {
                GroupRow view = recycled instanceof GroupRow ? (GroupRow)recycled : new GroupRow();
                view.bind(groupNames.get(i));
                return view;
            }
            SongRow view = recycled instanceof SwipeRow ? (SongRow)((SwipeRow)recycled).face : new SongRow();
            Track track=rows.get(i);
            view.bind(track);
            view.setOnClickListener(v->playRow(rows.indexOf(track)));
            return view.swipe;
        }
    }
    /** In landscape keep the title and artist on the original title baseline and font size. */
    void landscapeSongTitle(TextView label,Track song){
        String title=song.title,artist=song.artist==null?"":song.artist.trim();
        if(landscape()&&!tablet()&&!artist.isEmpty()&&!artist.equals("未知歌手")&&!artist.equals("未知艺术家"))
            label.setText(title+" - "+artist);
        else label.setText(title);
    }
    private static String credit(Track t) { return t.artist.isEmpty() ? "未知歌手" : t.artist; }
    static String time(long ms) {
        long s = ms / 1000;
        return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s/3600, s/60%60, s%60)
                : String.format(Locale.ROOT, "%d:%02d", s/60, s%60);
    }
    private void setHeart(ImageButton v, boolean on) {
        v.setImageResource(on ? R.drawable.heart : R.drawable.outline);
        palette.icon(v,on ? ACCENT : MUTED);
        v.setContentDescription(on ? "取消收藏" : "收藏");
    }

    LinearLayout sheetContent(String title) { return sheetContent(title,null); }
    private LinearLayout sheetContent(String title, View action) {
        songActions.close();
        dismissKeyboard();
        if (sheet != null) sheet.dismiss();
        sheet = new Dialog(this,android.R.style.Theme_Material_NoActionBar_TranslucentDecor);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout content = column();
        SmoothShape panel = rounded(PANEL,26);
        palette.bind(panel,d->{d.setColor(palette.color(PANEL));d.setStroke(dp(1),palette.color(LINE));});
        content.setBackground(panel);
        content.setClipToOutline(true);
        content.setPadding(0,dp(10),0,dp(13));
        FrameLayout outside=new FrameLayout(this);
        outside.setPadding(dp(10),0,dp(10),dp(10));
        outside.addView(content,new FrameLayout.LayoutParams(FILL,WRAP));
        if (Build.VERSION.SDK_INT >= 30) {
            outside.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets safe=insets.getInsets(WindowInsets.Type.navigationBars() | WindowInsets.Type.displayCutout());
                v.setPadding(dp(10)+safe.left,0,dp(10)+safe.right,dp(10)+safe.bottom);
                return insets;
            });
        }
        View handle = new View(this);
        handle.setBackground(rounded(TRACK,2));
        add(content,handle,36,4,0);
        if(tablet())handle.setVisibility(View.GONE);
        ((LinearLayout.LayoutParams)handle.getLayoutParams()).gravity=Gravity.CENTER_HORIZONTAL;
        LinearLayout caption = row();
        caption.setPadding(dp(22),dp(6),dp(10),0);
        add(caption,label(title,19,INK,true),0,52,1);
        if(action!=null)add(caption,action,WRAP,42,0);
        add(caption,icon(R.drawable.close,"关闭",v -> sheet.dismiss()),48,48,0);
        add(content,caption,FILL,WRAP,0);
        // The sheet header drags independently of the scrolling song list.
        content.setOnTouchListener(new View.OnTouchListener() {
            float startY;
            @Override public boolean onTouch(View panel, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        if (event.getY() > caption.getBottom()) return false;
                        panel.animate().cancel();
                        startY = event.getRawY() - panel.getTranslationY();
                        break;
                    case MotionEvent.ACTION_MOVE:
                        panel.setTranslationY(Math.max(0, event.getRawY() - startY));
                        break;
                    case MotionEvent.ACTION_UP:
                        if (panel.getTranslationY() > dp(48)) {
                            sheet.dismiss();
                            return true;
                        }
                        panel.animate().translationY(0).setDuration(motion()?150:0).start();
                        break;
                    case MotionEvent.ACTION_CANCEL:
                        panel.animate().translationY(0).setDuration(motion()?150:0).start();
                        break;
                }
                return true;
            }
        });
        sheet.setContentView(outside);
        sheet.setCanceledOnTouchOutside(true);
        Window w = sheet.getWindow();
        palette.systemBars(w);
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        if(immersiveMode()){
            sheet.setOnShowListener(dialog->{
                if(Build.VERSION.SDK_INT>=30){
                    WindowInsetsController control=w.getInsetsController();
                    if(control!=null){
                        control.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                        control.hide(WindowInsets.Type.systemBars());
                    }
                }else w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        |View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
            });
        }
        w.setGravity(tablet()?Gravity.CENTER:Gravity.BOTTOM);
        w.setWindowAnimations(fullMotion()?(tablet()?android.R.style.Animation_Dialog:R.style.RelaxerSheetMotion):0);
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(.54f);
        return content;
    }
    void dismissSheet(){if(sheet!=null)sheet.dismiss();}
    Dialog presentEditor(LinearLayout content){return presentEditor(content,true);}
    Dialog presentEditor(LinearLayout content,boolean showKeyboard){
        Dialog dialog=sheet;
        Window window=dialog.getWindow();
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | (showKeyboard?WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE:
                        WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN));
        // Use the full height so IME insets are not clipped to the original dialog height.
        FrameLayout outside=(FrameLayout)content.getParent();
        ((FrameLayout.LayoutParams)content.getLayoutParams()).gravity=tablet()?Gravity.CENTER:Gravity.BOTTOM;
        outside.setOnClickListener(v->dialog.dismiss());
        content.setClickable(true);
        if(Build.VERSION.SDK_INT>=30){
            window.setDecorFitsSystemWindows(false);
            outside.setOnApplyWindowInsetsListener((v,insets)->{
                Insets safe=insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
                v.setPadding(dp(10)+safe.left,safe.top,dp(10)+safe.right,safe.bottom+dp(8));
                return insets;
            });
        }
        dialog.show();
        int width=root.getWidth()>0?root.getWidth():getResources().getDisplayMetrics().widthPixels;
        window.setLayout(Math.min(width,dp(540)),FILL);
        return dialog;
    }
    Dialog presentSheet() {
        sheet.show();
        sheet.getWindow().setLayout(Math.min(root.getWidth(),dp(540)),WRAP);
        return sheet;
    }
    void confirm(String title,String text,String action,Runnable accept){
        confirm(title,text,action,accept,false);
    }
    void confirmRemoval(String title,String text,String action,Runnable accept){
        confirm(title,text,action,accept,true);
    }
    private void confirm(String title,String text,String action,Runnable accept,boolean destructive){
        LinearLayout panel=sheetContent(title);
        TextView body=label(text,15,MUTED,false);
        body.setSingleLine(false);
        body.setMaxLines(5);
        body.setLineSpacing(dp(4),1);
        pad(body,22,4);
        ScrollView scroll=new PressFeedback.Scroll(this);
        scroll.addView(body);
        add(panel,scroll,FILL,Math.min(84,Math.max(38,availableDp()-180)),0);
        LinearLayout actions=row();
        pad(actions,14,4);
        add(panel,actions,FILL,60,0);
        TextView cancel=label("取消",15,INK,true);
        TextView ok=label(action,15,destructive?WHITE:ON_PRIMARY,true);
        cancel.setGravity(Gravity.CENTER);ok.setGravity(Gravity.CENTER);
        buttonBg(cancel,RAISED,24);buttonBg(ok,destructive?DELETE:PRIMARY,24);
        add(actions,cancel,0,48,1);add(actions,ok,0,48,1.28f);
        margin(ok,10,0,0,0);
        Dialog dialog=sheet;
        cancel.setOnClickListener(v->dialog.dismiss());
        ok.setOnClickListener(v->{dialog.dismiss();accept.run();});
        presentSheet();
    }
    void option(LinearLayout target,int icon,String text,Runnable cb) {
        LinearLayout button=row();
        pad(button,23,0);
        buttonBg(button,CLEAR,12);
        Tone color=icon==R.drawable.trash?DANGER:INK;
        ImageView mark=glyph(icon,color);
        if(icon==R.drawable.netease || icon==R.drawable.qq || icon==R.drawable.bilibili || icon==R.drawable.kugou || icon==R.drawable.qishui)palette.icon(mark,null);
        add(button,mark,22,22,0);
        TextView t=label(text,16,color,false);
        pad(t,16,0);
        add(button,t,0,FILL,1);
        button.setOnClickListener(v -> {
            sheet.dismiss();
            if (service!=null) cb.run();
        });
        add(target,button,FILL,54,0);
    }
    void collectionOptions(List<Track> source,String name){
        List<Track> songs=new ArrayList<>(source);
        if(songs.isEmpty())return;
        ListenList origin=discover.listeningList();
        LinearLayout panel=sheetContent(name);
        option(panel,R.drawable.automatic,"多选",discover::selectSongs);
        option(panel,R.drawable.play,"播放全部",()->discover.playFirstAvailable(songs));
        option(panel,R.drawable.shuffle,"随机播放",()->{
            Collections.shuffle(songs);service.playCatalog(songs,songs.get(0),true,origin);
        });
        option(panel,R.drawable.add_next,"下一首播放整张歌单",()->service.enqueueSongs(songs,true,origin));
        option(panel,R.drawable.queue,"全部加入队尾",()->service.enqueueSongs(songs,false,origin));
        option(panel,R.drawable.playlists,"添加到 Relaxer 歌单",()->addToList(songs,name));
        presentSheet();
    }
    private boolean currentVideo(Track t){
        Track now=service==null?null:service.current();
        return now!=null && (now.id==t.id || t.isBili() && t.mediaMid.isEmpty() && now.isBili() && now.mid.equals(t.mid));
    }
    private void showVideo(Track t){
        if(service==null)return;
        if(!currentVideo(t))service.playCatalog(Collections.singletonList(t),t,false);
        if(service.current()==null)return;
        videoOverride=service.current().id;
        closeParts();
        if(!expanded)expand(true);
        else selectPlayerTab(false);
    }
    private void requestParts(Track t,boolean explicit){
        if(service==null)return;
        if(!currentVideo(t)){discover.parts(t,false);return;}
        Track now=service.current();
        if(!expanded)expand(true);
        if(showingParts)return;
        List<Track> parts=service.partsFor(now);
        if(!parts.isEmpty()){
            if(parts.size()>1)partOptions(now,parts,true);
            else if(explicit)notice("这个视频只有一集");
        }else if(now.album.isEmpty() && !now.mediaMid.isEmpty()){
            if(explicit)notice("这个视频只有一集");
        }else discover.parts(now,true);
    }
    void partOptions(Track video,List<Track> parts,boolean inline){
        if(inline){
            if(!expanded || showingParts || !currentVideo(video) || parts.size()<2)return;
            selectPlayerTab(false);
            inlineParts=new VideoPartsPanel(this,video,parts);
            partsLayer.animate().cancel();
            partsLayer.removeAllViews();
            partsLayer.addView(inlineParts.embed(this::closeParts),new FrameLayout.LayoutParams(FILL,FILL));
            showingParts=true;
            fadeParts(true);
            return;
        }
        VideoPartsPanel next=new VideoPartsPanel(this,video,parts);
        partsPanel=next;
        next.show().setOnDismissListener(d->{if(partsPanel==next)partsPanel=null;});
    }
    private void toggleStage(){
        if(showingParts){closeParts();return;}
        Track now=service==null?null:service.current();
        if(now==null)return;
        if(now.isBili())requestParts(now,false);
        else if(!now.hasPicture()){
            if(landscape()||tablet())lines.follow(true);
            else selectPlayerTab(!showLyrics);
        }
    }
    private void closeParts(){
        if(!showingParts)return;
        showingParts=false;inlineParts=null;
        partsLayer.clearFocus();dismissKeyboard();
        visible(controls,true);
        fadeParts(false);
        if(expanded && !playerTransition)updateTime();
    }
    private void fadeParts(boolean open){
        for(View layer:new View[]{mediaLayer,partsLayer}){
            boolean show=open==(layer==partsLayer);
            layer.animate().cancel();
            if(layer.getVisibility()!=View.VISIBLE)layer.setAlpha(0f);
            visible(layer,true);
            Runnable finish=()->{
                if(open!=showingParts)return;
                visible(layer,show);
                if(!show && layer==partsLayer)partsLayer.removeAllViews();
                if(!show && layer==mediaLayer)picture.clear();
            };
            if(expanded && motion())layer.animate().alpha(show?1f:0f).setDuration(fullMotion()?240:115).withEndAction(finish).start();
            else{layer.setAlpha(show?1f:0f);finish.run();}
        }
    }
    void options(Track t) {
        LinearLayout content=sheetContent(t.title);
        ScrollView scroll=new PressFeedback.Scroll(this);
        LinearLayout actions=column();scroll.addView(actions);
        Track source=service.origin(t);
        MusicPlatform provider=source==null?null:source.platform;
        boolean offline=t.cloudId!=0 && service.match(t)!=null;
        boolean preview=!offline && (service.current()!=null && service.current().id==t.id?service.preview():t.preview);
        int area=currentSongArea();
        String text=t.midi?"MIDI · FluidSynth":provider==null?"本地音乐":"";
        if(preview)text=ProviderBadge.join(text,"试听");
        if(!t.album.isEmpty())text=ProviderBadge.join(text,t.album);
        if(offline)text=ProviderBadge.join(text,"本地优先");
        final String summary=text;
        TextView info=label("",13,MUTED,false);
        pad(info,23,0);add(actions,info,FILL,40,0);
        providerCredit(info,provider,area,false,summary);
        if(!offline && t.cloudId>0 && PlaybackCache.enabled(this)){
            art.execute(()->{
                if(PlaybackCache.available(this,t))
                    handler.post(()->providerCredit(info,provider,area,false,ProviderBadge.join(summary,"音频已缓存")));
            });
        }
        boolean liked=service.liked(t);
        option(actions,liked?R.drawable.heart:R.drawable.outline,liked?"取消喜欢":"加入我喜欢",()->service.setFavorite(t));
        option(actions,R.drawable.playlists,"添加到歌单",()->playlists.addSong(t));
        if(t.hasPicture())option(actions,R.drawable.play,"播放视频",()->showVideo(t));
        if(t.isBili())option(actions,R.drawable.menu,"查看分P",()->requestParts(t,true));
        if(t.platform==MusicPlatform.QISHUI && t.mid.matches("[1-9][0-9]{14,18}")){
            option(actions,R.drawable.download,"前往汽水音乐查看下载权限",()->{
                Uri link=Uri.parse("https://www.qishui.com/share/track?track_id="+t.mid);
                try{startActivity(new Intent(Intent.ACTION_VIEW,link));}
                catch(ActivityNotFoundException unavailable){notice("请在汽水音乐官方应用中查看下载权限");}
            });
        }else if(t.cloudId>0)option(actions,R.drawable.download,offline?"已匹配本地音乐 · 重新下载":preview?"检查完整版下载权限":"下载到本地音乐",
                ()->service.download(t));
        if(!t.midi && !t.isBili())option(actions,R.drawable.lyrics,"歌词显示与延时",()->lyricSettings(t));
        if(t.cloudId==0 && !t.midi)option(actions,R.drawable.wave,"转换音频格式",()->convert(t));
        option(actions,R.drawable.add_next,"下一首播放",()->service.enqueueSongs(Collections.singletonList(t),true));
        option(actions,R.drawable.queue,"加入队尾",()->service.enqueueSongs(Collections.singletonList(t),false));
        if(page==PLAYLISTS && !expanded && playlists.current!=null && playlists.current.id>0){
            Playlist list=playlists.current;
            option(actions,R.drawable.edit,"从这张歌单移除",()->service.removeMember(list.id,t.id));
        }
        if(t.cloudId>0)option(actions,R.drawable.external,"在"+t.platform.title+"中打开",()->discover.openSong(t));
        else{
            option(actions,R.drawable.lyrics,"关联歌词文件",()->{lyricTrack=t.id;pick(LRC);});
            option(actions,R.drawable.trash,"从曲库移除",()->confirmRemoval(t));
        }
        add(content,scroll,FILL,Math.min(actions.getChildCount()*54-14,Math.max(56,availableDp()-126)),0);
        presentSheet();
    }
    private void convert(Track t){
        LinearLayout panel=sheetContent("另存为 · "+t.title);
        option(panel,R.drawable.wave,"M4A · AAC",()->service.convert(t,false));
        option(panel,R.drawable.wave,"WAV · PCM",()->service.convert(t,true));
        presentSheet();
    }
    void lyricStyleChanged(){lines.bind(displayedLyrics);updateTime();}
    int lyricMode(){return preferences.getInt("lyricMode",0);}
    int lyricDelay(){return preferences.getInt("delay."+currentId,0)-(service==null?0:service.lyricOffset());}
    private void lyricSettings(Track t){
        LinearLayout panel=sheetContent("歌词 · "+t.title);
        String status=lines.timingLabel();
        TextView timing=label(status,13,MUTED,false);
        pad(timing,21,0);add(panel,timing,FILL,34,0);
        String[] modes={"全部","原文","中文译文"};
        LinearLayout bar=row();add(panel,bar,FILL,48,0);margin(bar,16,0,16,8);
        for(int i=0;i<modes.length;i++){
            int index=i;
            TextView choice=label(modes[i],15,lyricMode()==i?ACCENT:INK,true);
            choice.setGravity(Gravity.CENTER);buttonBg(choice,lyricMode()==i?SELECTED:CLEAR,16);
            add(bar,choice,0,48,1);
            choice.setOnClickListener(v->{
                preferences.edit().putInt("lyricMode",index).apply();
                for(int j=0;j<bar.getChildCount();j++){
                    TextView item=(TextView)bar.getChildAt(j);
                    palette.text(item,j==index?ACCENT:INK);buttonBg(item,j==index?SELECTED:CLEAR,16);
                }
                lines.bind(displayedLyrics);updateTime();
            });
        }
        TextView tip=label("缺少译文的行保留原文。延时仅对当前歌曲生效。",13,MUTED,false);
        tip.setSingleLine(false);pad(tip,21,0);add(panel,tip,FILL,48,0);
        LinearLayout delay=row();add(panel,delay,FILL,54,0);margin(delay,12,0,12,8);
        String key="delay."+t.id;
        TextView value=label("",16,INK,true);value.setGravity(Gravity.CENTER);
        java.util.function.IntConsumer apply=n->{
            int ms=Math.max(-30000,Math.min(30000,n));
            preferences.edit().putInt(key,ms).apply();
            value.setText(ms==0?"已同步":String.format(Locale.ROOT,"%+.1f 秒",ms/1000f));
            updateTime();
        };
        apply.accept(preferences.getInt(key,0));
        for(int dir:new int[]{-1,1}){
            TextView button=label(dir<0?"提前 0.1s":"延后 0.1s",14,ACCENT,true);
            button.setGravity(Gravity.CENTER);buttonBg(button,SELECTED,16);
            button.setOnClickListener(v->apply.accept(preferences.getInt(key,0)+dir*100));
            add(delay,button,0,48,1);
            if(dir<0)add(delay,value,0,48,1);
        }
        add(delay,icon(R.drawable.reset,"重置歌词延时",v->apply.accept(0)),48,48,0);
        presentSheet();
    }
    private void confirmRemoval(Track t) {
        confirmRemoval("移除《"+t.title+"》？",
                "手机中的原文件会保留。收藏、歌单中的这首歌、播放记录和关联的歌词将一并移除。","移除",
                ()->{if(service!=null)service.remove(t.id);});
    }
    int availableDp() {
        return Math.round((root.getHeight()-root.getPaddingTop()-root.getPaddingBottom())/
                getResources().getDisplayMetrics().density);
    }
    private void upcoming() {
        if (service==null || service.current()==null) return;
        discover.cancelSelection();
        queuePanel=new QueuePanel();
    }
    SmoothShape checkCircle(boolean checked){
        SmoothShape circle=rounded(checked?PRIMARY:CLEAR,12);
        if(!checked)palette.bind(circle,d->d.setStroke(dp(1),palette.color(MUTED)));
        return circle;
    }
    private final class QueuePanel extends BaseAdapter {
        final SwipeRow.Group actions=new SwipeRow.Group();
        final ListView pending=new PressFeedback.Rows(MainActivity.this);
        final Set<Long> checked=new HashSet<>();
        final ImageButton more=icon(R.drawable.more,"更多批量操作",v->moreSelected());
        final TextView edit=chip("多选",ACCENT), all=chip("全选",INK), remove=chip("移除",DANGER);
        final TextView now=label("",14,ACCENT,false), count=label("",14,MUTED,false);
        final TextView end=label("暂无待播歌曲",15,MUTED,false);
        final LinearLayout tools=row();
        final TextView local=chip("上次本地",INK);
        final Dialog dialog;
        List<Track> list=Collections.emptyList();
        PlayerService owner;
        List<Long> items;
        long playing,version;
        int mode;
        boolean editing;

        QueuePanel() {
            NativeScrollBars.vertical(MainActivity.this,pending,NativeScrollBars.COMPACT);
            LinearLayout headerActions=row();
            int space=Math.max(0,screenWidth()-190);
            add(headerActions,local,Math.min(82,Math.max(62,space-62)),38,0);
            add(headerActions,edit,Math.min(68,Math.max(48,space/2-6)),38,0);
            margin(local,0,0,6,0);
            LinearLayout content=sheetContent("播放队列",headerActions);
            dialog=sheet;
            pad(now,22,0);
            add(content,now,FILL,48,0);
            pad(tools,16,0);
            add(tools,all,78,38,0);
            count.setGravity(Gravity.CENTER);
            add(tools,count,0,40,1);
            add(tools,remove,64,38,0);
            add(tools,more,44,44,0);
            add(content,tools,FILL,48,0);
            local.setOnClickListener(v->{dialog.dismiss();if(service!=null)service.returnLocal();});
            end.setGravity(Gravity.CENTER);
            add(content,end,FILL,62,0);
            pending.setDivider(null);
            pending.setAdapter(this);
            actions.watch(pending);
            add(content,pending,FILL,58,0);
            edit.setOnClickListener(v->setEditing(!editing));
            all.setOnClickListener(v->{
                if(checked.size()==list.size())checked.clear();
                else for(Track song:list)checked.add(song.id);
                updateSelection();
            });
            remove.setOnClickListener(v->{
                if(service==null || checked.isEmpty())return;
                Set<Long> ids=new HashSet<>(checked);
                setEditing(false);
                service.removeUpcoming(ids);
            });
            dialog.setOnKeyListener((d,key,e)->{
                if(key!=KeyEvent.KEYCODE_BACK || e.getAction()!=KeyEvent.ACTION_UP)return false;
                if(actions.close())return true;
                if(!editing)return false;
                setEditing(false);
                return true;
            });
            dialog.setOnDismissListener(d->{if(queuePanel==this)queuePanel=null;});
            refresh();
            presentSheet();
        }

        TextView chip(String title,Tone color) {
            TextView button=label(title,14,color,true);
            button.setGravity(Gravity.CENTER);
            buttonBg(button,color==DANGER?DANGER_FILL:color==ACCENT?SELECTED:RAISED,19);
            return button;
        }

        void refresh() {
            Track current=service.current();
            if(current==null){dialog.dismiss();return;}
            if(owner==service && items==service.queueItems() && playing==current.id
                    && version==service.libraryVersion && mode==service.mode())return;
            actions.close();
            owner=service;
            items=service.queueItems();
            playing=current.id;
            version=service.libraryVersion;
            mode=service.mode();
            list=service.upcoming();
            Set<Long> valid=new HashSet<>();
            for(Track song:list)valid.add(song.id);
            checked.retainAll(valid);
            now.setText("当前歌曲   ·   "+current.title);
            visible(edit,!list.isEmpty());
            visible(end,list.isEmpty());
            visible(pending,!list.isEmpty());
            int room=Math.max(58,availableDp()*3/4-138);
            pending.getLayoutParams().height=dp(Math.min(list.size()*58,room));
            pending.requestLayout();
            if(list.isEmpty())editing=false;
            updateSelection();
        }

        void setEditing(boolean value) {
            actions.close();
            editing=value;
            checked.clear();
            updateSelection();
            enter(editing?tools:now,0,5);
        }

        void moreSelected(){
            List<Track> picked=new ArrayList<>();
            for(Track t:list)if(checked.contains(t.id))picked.add(t);
            if(picked.isEmpty())return;
            dialog.dismiss();
            LinearLayout panel=sheetContent("已选 "+picked.size()+" 首");
            option(panel,R.drawable.playlists,"加入歌单",()->addToList(picked,""));
            if(picked.stream().anyMatch(SongSelection::canDownload))
                option(panel,R.drawable.download,"下载",()->service.downloadBatch(picked));
            option(panel,R.drawable.heart,"加入我喜欢",()->service.editSongs(picked,MusicLibrary.Edit.LIKE,0,"已加入我喜欢"));
            presentSheet();
        }
        void updateSelection() {
            visible(now,!editing);
            visible(local,!editing && service!=null && service.canReturnLocal());
            visible(tools,editing);
            edit.setText(editing?"取消":"多选");
            all.setText(checked.size()==list.size()?"取消全选":"全选");
            count.setText("已选 "+checked.size()+" 首");
            more.setEnabled(!checked.isEmpty());more.setAlpha(checked.isEmpty()?.4f:1f);
            remove.setEnabled(!checked.isEmpty());
            remove.setAlpha(checked.isEmpty()?.4f:1f);
            notifyDataSetChanged();
        }

        public int getCount(){return list.size();}
        public Track getItem(int i){return list.get(i);}
        public long getItemId(int i){return i<0 || i>=getCount()?AdapterView.INVALID_ROW_ID:list.get(i).id;}
        public boolean hasStableIds(){return true;}

        public View getView(int i,View recycled,ViewGroup parent) {
            QueueCell cell=recycled==null?new QueueCell():(QueueCell)((SwipeRow)recycled).face;
            cell.bind(getItem(i),i);
            return cell.swipe;
        }

        final class QueueCell extends LinearLayout {
            final SwipeRow swipe;
            final TextView number=label("",13,MUTED,false), name=label("",16,INK,true);
            final TextView by=label("",13,MUTED,false), length=label("",12,MUTED,false);
            final ImageView cover=image(8);
            Track song;

            QueueCell() {
                super(MainActivity.this);
                setGravity(Gravity.CENTER_VERTICAL);
                pad(this,16,7);
                number.setGravity(Gravity.CENTER);
                add(this,number,23,23,0);
                add(this,cover,44,44,0);
                margin(cover,12,0,0,0);
                LinearLayout data=column();
                pad(data,12,0);
                add(data,name,FILL,24,0);
                add(data,by,FILL,20,0);
                add(this,data,0,WRAP,1);
                add(this,length,WRAP,WRAP,0);
                touchFeedback(this,14);
                swipe=new SwipeRow(MainActivity.this,actions,this,data);
                swipe.onAction(swipe.action(R.drawable.add_next,"下一首",false),()->service.enqueue(song.id,true));
                swipe.onAction(swipe.action(R.drawable.trash,"移除",true),
                        ()->service.removeUpcoming(Collections.singleton(song.id)));
                setOnClickListener(v->{
                    if(editing) {
                        if(!checked.add(song.id))checked.remove(song.id);
                        updateSelection();
                    } else if(service!=null) {
                        dialog.dismiss();
                        if(!expandCurrent(song))service.jump(song.id);
                    }
                });
            }

            void bind(Track t,int index) {
                song=t;
                swipe.bind(t.id,0,!editing);
                boolean selected=checked.contains(t.id);
                setSelected(selected);
                number.setText(editing?(selected?"✓":""):String.valueOf(index+1));
                palette.text(number,selected?ON_PRIMARY:MUTED);
                number.setBackground(editing?checkCircle(selected):null);
                number.setContentDescription(editing?(selected?"已选":"未选"):null);
                landscapeSongTitle(name,t);
                palette.text(name,selected?ACCENT:INK);
                songCredit(by,t,landscape()&&!tablet()?"":credit(t));
                length.setText(time(t.duration));
                sizeThumbnail(cover,t,44);thumbnail(cover,t);
            }
        }
    }
    private void playerColors(GradientDrawable background){
        int base=palette.color(BG);
        background.setColors(new int[]{MusicArtwork.blend(palette.color(SELECTED),coverTone,.13f),
                MusicArtwork.blend(base,coverTone,.08f),base});
    }
    private int tabletArtSize(int w,int h){
        return Math.max(0,Math.round(Math.min(w-dp(28),h-dp(26))*.8f));
    }
    private final class TabletPlayerColumn extends LinearLayout {
        TabletPlayerColumn(){
            super(MainActivity.this);setOrientation(VERTICAL);setGravity(Gravity.CENTER_HORIZONTAL);
            setClipChildren(false);
        }
        @Override protected void onMeasure(int w,int h){
            super.onMeasure(w,h);
            // Resolve the weighted artwork slot first, then measure both rows at
            // their final width so the title yields space to all four buttons.
            View slot=getChildAt(0);
            int side=tabletArtSize(slot.getMeasuredWidth(),slot.getMeasuredHeight());
            int span=Math.max(dp(300),side);
            if(service!=null&&service.current()!=null&&service.current().hasPicture())
                span=bar.getLayoutParams().width-dp(32);
            fit(bar,span);fit(controls,span);
        }
        private void fit(View row,int span){
            int width=Math.min(getMeasuredWidth(),span+row.getPaddingLeft()+row.getPaddingRight());
            row.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(row.getMeasuredHeight(),MeasureSpec.EXACTLY));
        }
    }
    static final String SHRINK_PAUSED_COVER="shrinkPausedCover";
    private android.animation.ValueAnimator coverScaleMotion;
    private float coverScaleTarget=1f;
    void updatePausedCover(){syncCoverScale(true);}
    private void syncCoverScale(boolean allowMotion){
        if(cover==null)return;
        Track track=service==null?null:service.current();
        boolean musicCover=track!=null && !track.hasPicture();
        float target=musicCover && service.pausedForCover() && sound().getBoolean(SHRINK_PAUSED_COVER,false)?.85f:1f;
        boolean animate=allowMotion && musicCover && expanded && cover.isShown() && motion();
        if(target==coverScaleTarget){
            if(coverScaleMotion!=null && coverScaleMotion.isRunning()){
                if(animate)return;
            }else if(cover.getScaleX()==target && cover.getScaleY()==target)return;
        }
        coverScaleTarget=target;
        if(coverScaleMotion!=null){coverScaleMotion.cancel();coverScaleMotion=null;}
        if(!animate){
            applyCoverScale(target);
            return;
        }
        // The view pivot is its center; controls and the weighted stage stay laid out.
        coverScaleMotion=android.animation.ValueAnimator.ofFloat(cover.getScaleX(),target);
        coverScaleMotion.setDuration(fullMotion()?245:135);
        coverScaleMotion.setInterpolator(new android.view.animation.DecelerateInterpolator(1.7f));
        coverScaleMotion.addUpdateListener(animator->{
            applyCoverScale((Float)animator.getAnimatedValue());
        });
        coverScaleMotion.start();
    }
    private void applyCoverScale(float scale){
        cover.setScaleX(scale);cover.setScaleY(scale);
        // The tablet paints its cached soft shadow in the parent display list.
        if(mediaLayer instanceof CoverStage)mediaLayer.invalidate();
    }
    private void sizeCover(){
        View stage=(View)cover.getParent();
        Track t=service==null?null:service.current();
        boolean wide=t!=null && t.hasPicture();
        int width=Math.max(0,stage.getWidth()-dp(wide || landscape()?28:58));
        int height=Math.max(0,stage.getHeight()-dp(wide?16:26));
        if(wide){
            width=Math.min(width,Math.round(height*16f/9));
            height=Math.round(width*9f/16);
        }else{
            int side=Math.min(width,height);
            if(!tablet()&&!landscape()){
                int previous=Math.round(side*.80f);
                side=Math.round(previous*1.10f);
            }
            width=height=side;
        }
        int lift=0;
        if(tablet()&&!landscape()&&!wide){
            width=height=Math.min(width,Math.min(dp(476),Math.round(stage.getWidth()*.52f)));
        }
        if(tablet()&&landscape()&&stage.getWidth()>0&&stage.getHeight()>0){
            if(!wide){
                width=height=tabletArtSize(stage.getWidth(),stage.getHeight());
                // Share the released space above the art and below the controls.
                lift=Math.max(0,(stage.getHeight()-height-2*dp(22))/4);
            }
            bar.setTranslationY(-lift);controls.setTranslationY(-lift);
        }
        FrameLayout.LayoutParams old=(FrameLayout.LayoutParams)cover.getLayoutParams();
        if(width!=old.width || height!=old.height || old.topMargin!=lift){
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(width,height,Gravity.CENTER);
            lp.topMargin=lift;
            cover.setLayoutParams(lp);
        }
    }
    void sizeThumbnail(ImageView v,Track t,int side){
        ViewGroup.LayoutParams lp=v.getLayoutParams();
        int w=dp(t.hasPicture()?Math.round(side*1.5f):side);
        int h=t.hasPicture()?Math.round(w*9f/16):dp(side);
        if(lp.width!=w || lp.height!=h){lp.width=w;lp.height=h;v.setLayoutParams(lp);}
    }
    private void buildDetails() {
        playerBackground=new PlayerBackground();
        palette.bind(playerBackground,this::playerColors);
        details=column();
        root.addView(details,new FrameLayout.LayoutParams(FILL,FILL));
        details.setClickable(true);
        boolean portraitTablet=tablet()&&!landscape();
        boolean split=tablet()&&landscape();
        boolean wide=landscape()&&!split;
        int width=getResources().getConfiguration().screenWidthDp;
        int height=getResources().getConfiguration().screenHeightDp;
        int inset=split?Math.min(64,width/24):0;
        int panel=Math.min(Math.round(width*.44f),Math.max(304,height-218));
        int panelWidth=split?panel:tablet()?Math.min(560,width-48):FILL;
        details.setGravity(Gravity.CENTER_HORIZONTAL);
        bar=row();
        pad(bar,split?16:10,0);
        ImageButton collapse=icon(R.drawable.down,"收起播放器",v -> expand(false));
        ImageButton timer=icon(R.drawable.moon,"定时关闭",v->timeSheet());
        if(!tablet()){
            add(bar,collapse,48,48,0);
            add(bar,timer,46,48,0);
        }
        LinearLayout heading=column();
        intro=label("",tablet()?20:17,INK,true);sub=label("",tablet()?15:13,MUTED,false);
        int align=tablet()?Gravity.START|Gravity.CENTER_VERTICAL:Gravity.CENTER;
        intro.setGravity(align);sub.setGravity(align);
        add(heading,intro,FILL,tablet()?29:24,0);add(heading,sub,FILL,tablet()?23:20,0);
        touchFeedback(heading,14);
        heading.setOnClickListener(v->toggleStage());
        add(bar,heading,0,WRAP,1);
        if(portraitTablet){
            portraitLike=icon(R.drawable.outline,"加入我喜欢",v->{
                if(service!=null && service.current()!=null)service.setFavorite(service.current());
            });
            add(bar,portraitLike,46,48,0);
        }
        if(tablet())add(bar,timer,46,48,0);
        add(bar,icon(R.drawable.equalizer,"均衡器",v->openSettingsPanel(SettingsView.EQ)),46,48,0);
        detailMenu=icon(R.drawable.more,"歌曲操作",v -> {
            if(service!=null && service.current()!=null) options(service.current());
        });
        add(bar,detailMenu,48,48,0);
        if(tablet())add(bar,collapse,48,48,0);
        if(!tablet())add(details,bar,FILL,wide?48:62,0);
        LinearLayout body=landscape()?row():column();
        add(details,body,FILL,0,1);
        LinearLayout player=split?new TabletPlayerColumn():body;
        if(split){
            body.setPadding(dp(inset),0,dp(inset),0);
            player.setPadding(0,dp(12),0,dp(Math.min(44,height/28)));
            add(body,player,panel,FILL,0);
        }
        if(!wide)player.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout stage=new FrameLayout(this);
        add(player,stage,wide?0:FILL,wide?FILL:0,1);
        if(portraitTablet){
            body.setPadding(0,dp(24),0,dp(28));
            ((LinearLayout.LayoutParams)stage.getLayoutParams()).weight=1.7f;
        }
        if(split)add(player,bar,panel,64,0);
        if(split)stage.setClipChildren(false);
        mediaLayer=tablet()?new CoverStage(this):new FrameLayout(this);
        stage.addView(mediaLayer,new FrameLayout.LayoutParams(FILL,FILL));
        cover=image(21);
        if(tablet())((CoverStage)mediaLayer).artwork(cover);
        else cover.setElevation(dp(12));
        cover.setContentDescription("显示歌词");
        mediaLayer.addView(cover,new FrameLayout.LayoutParams(0,0,Gravity.CENTER));
        picture=new PlayerVideo(this,mediaLayer);
        for(View surface:new View[]{cover,picture,mediaLayer}){
            surface.setOnTouchListener(new PlayerGestures());
            surface.setOnClickListener(v->toggleStage());
        }
        touchFeedback(cover,21);touchFeedback(picture,18);
        mediaLayer.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->sizeCover());
        lyricPane=landscape()||tablet()?new FrameLayout(this):stage;
        if(portraitTablet){
            add(body,lyricPane,Math.min(680,width-48),0,1f);
            add(player,bar,panelWidth,72,0);
        }
        if(landscape())add(body,lyricPane,0,FILL,1.16f);
        if(split){
            margin(lyricPane,inset/2,0,0,0);
        }
        lines=new LyricView(this,()->toggleStage());
        lyricPane.addView(lines,new FrameLayout.LayoutParams(FILL,FILL));
        TextView link=lyricLink=label("关联歌词文件",16,INK,true);
        link.setGravity(Gravity.CENTER);
        buttonBg(link,SOFT,25);
        link.setOnClickListener(v -> {
            if(service==null || service.current()==null) return;
            if(service.current().isBili()){toggleStage();return;}
            if(service.current().cloudId>0) { discover.openSong(service.current()); return; }
            lyricTrack=service.current().id;
            pick(LRC);
        });
        lyricPane.addView(link,new FrameLayout.LayoutParams(landscape()?WRAP:dp(206),dp(52),Gravity.CENTER));
        if(landscape())pad(link,14,0);
        partsLayer=new FrameLayout(this);
        partsLayer.setVisibility(View.GONE);
        stage.addView(partsLayer,new FrameLayout.LayoutParams(FILL,FILL));
        controls=wide?row():column();
        controls.setGravity(Gravity.CENTER_VERTICAL);
        if(wide)controls.setPadding(0,dp(4),dp(10),dp(8));
        else controls.setPadding(dp(22),dp(4),dp(22),dp(16));
        add(player,controls,wide?WRAP:panelWidth,wide?FILL:WRAP,0);
        seek=new SeekBar(this);
        seek.setContentDescription("播放进度");
        seek.setPadding(dp(8),0,dp(8),0);
        palette.progress(seek);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar s){dragging=true;}
            public void onStopTrackingTouch(SeekBar s){
                dragging=false;
                if(service!=null) service.seek(s.getProgress());
            }
            public void onProgressChanged(SeekBar s,int value,boolean user){
                if(user) elapsed.setText(time(value));
            }
        });
        elapsed=label("0:00",12,MUTED,false);
        total=label("0:00",12,MUTED,false);
        LinearLayout buttons=wide?column():row();
        mode=icon(MODES[1],"播放模式",v -> {if(service!=null)service.cycleMode();});
        transport=icon(R.drawable.play,"播放",v -> toggle());
        palette.icon(transport,ON_PRIMARY);
        buttonBg(transport,PRIMARY,40);
        ImageButton prev=icon(R.drawable.previous,"上一首",v -> {if(service!=null) service.previous();});
        ImageButton next=icon(R.drawable.next,"下一首",v -> next());
        pad(prev,12,12);pad(next,12,12);pad(mode,14,14);pad(transport,12,12);
        ImageButton queueKey=icon(R.drawable.queue,"播放队列",v->upcoming());
        pad(queueKey,14,14);
        if(wide){
            LinearLayout timeline=column();
            elapsed.setGravity(Gravity.CENTER);total.setGravity(Gravity.CENTER);
            add(timeline,total,FILL,22,0);
            add(timeline,new VerticalTimeline(this,seek),FILL,0,1);
            add(timeline,elapsed,FILL,22,0);
            add(controls,timeline,64,FILL,0);
            buttons.setGravity(Gravity.CENTER_HORIZONTAL);
            int size=Math.min(50,Math.max(38,(availableDp()-78)/5));
            for(ImageButton button:new ImageButton[]{queueKey,next,transport,prev,mode}){
                if(button==transport)add(buttons,button,size,size,0);
                else{
                    // Keep glyphs at a fixed size even on tall tablets.
                    FrameLayout slot=new FrameLayout(this);
                    slot.addView(button,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.CENTER));
                    add(buttons,slot,FILL,0,1);
                }
            }
            add(controls,buttons,56,FILL,0);
        }else{
            add(controls,seek,FILL,40,0);
            LinearLayout timeline=row();
            pad(timeline,6,0);
            add(timeline,elapsed,0,20,1);add(timeline,total,WRAP,20,0);
            add(controls,timeline,FILL,WRAP,0);
            margin(timeline,0,-6,0,8);
            add(buttons,mode,0,48,1);add(buttons,prev,0,48,1.22f);
            add(buttons,transport,56,56,0);
            add(buttons,next,0,48,1.22f);add(buttons,queueKey,0,48,1);
            add(controls,buttons,FILL,WRAP,0);
        }
    }
    private boolean lyricsVisible(){
        Track t=service==null?null:service.current();
        return landscape()||tablet()?t!=null && !t.hasPicture():showLyrics;
    }
    void videoVisible(boolean visible){
        cover.animate().cancel();
        // ImageView.setAlpha(int) changes the drawable on a 0..255 scale.
        cover.setAlpha(1f);
        cover.setVisibility(visible?View.INVISIBLE:View.VISIBLE);
    }
    private void selectPlayerTab(boolean lyrics) {
        boolean animate=expanded && showLyrics!=lyrics;
        showLyrics=lyrics;
        keepLyricsAwake();
        boolean available=displayedLyrics!=null && !displayedLyrics.lines.isEmpty();
        boolean together=(landscape()||tablet()) && lyricsVisible();
        if(landscape()||tablet()){
            visible(lyricPane,together);
            if(tablet()&&landscape()){
                View player=(View)bar.getParent();
                int target=together?bar.getLayoutParams().width:FILL;
                ViewGroup.LayoutParams lp=player.getLayoutParams();
                if(lp.width!=target){lp.width=target;player.setLayoutParams(lp);}
            }
            lyrics=together;
            animate=false;
        }
        View target=lyrics?(available?lines:lyricLink):mediaLayer;
        if(showingParts)return;
        for(View layer:new View[]{mediaLayer,lines,lyricLink}){
            boolean show=layer==target || together && layer==mediaLayer;
            layer.animate().cancel();layer.setTranslationX(0);
            if(animate && motion() && (show || layer.getVisibility()==View.VISIBLE)){
                if(layer.getVisibility()!=View.VISIBLE)layer.setAlpha(0);
                visible(layer,true);
                layer.animate().alpha(show?1f:0f).setDuration(240)
                        .withEndAction(()->visible(layer,show)).start();
            }else{
                layer.setAlpha(show?1f:0f);visible(layer,show);
            }
        }
        if(!lyrics || !expanded)lines.stopBrowsing();
        else lines.follow(false);
        updateTime();
    }
    private void render() {
        if(service==null || !service.ready()) return;
        if(menu.showing())menu.refresh();
        updateDownloads();
        if(queuePanel!=null)queuePanel.refresh();
        if(partsPanel!=null)partsPanel.refresh();
        if(previousFolder!=null){service.releaseFolder(previousFolder);previousFolder=null;}
        if(!selected.isEmpty() || selectedFolder!=null) {
            if(selectedFolder!=null || selected.size()>1)
                notice(selectedFolder!=null?"正在扫描文件夹和子文件夹…":"正在导入 "+selected.size()+" 首歌曲…");
            service.add(new ArrayList<>(selected),selectedFolder);
            selected.clear();selectedFolder=null;
        }
        if(lyricUri!=null){service.importLyrics(lyricTrack,lyricUri);lyricUri=null;}
        Track t=service.current();
        if(lastVersion!=service.libraryVersion || (t==null?-1:t.id)!=currentId){
            lastVersion=service.libraryVersion;
            validateDockTarget();
            filter();
        }
        if(t==null){
            expanded=false;closeParts();
            currentId=-1;
            currentArt=null;refreshBlur();
            updatePausedCover();
            updateChrome();
            return;
        }
        if(showingParts){
            if(inlineParts.matches(t))inlineParts.refresh();
            else closeParts();
        }
        if(t.id!=currentId && t.id!=videoOverride)videoOverride=0;
        if(!TextUtils.equals(title.getText(),t.title))title.setText(t.title);
        String artistLine=(service.preview()?"试听 · ":"")+credit(t);
        artist.setText(artistLine);
        intro.setText(t.title);
        if(portraitLike!=null)setHeart(portraitLike,service.liked(t));
        String stageLabel=t.hasPicture()?(t.isBili() && !t.album.isEmpty()?"查看分P":"视频画面"):landscape()?"回到当前歌词":"显示歌词";
        cover.setContentDescription(stageLabel);picture.setContentDescription(stageLabel);
        sub.setText(artistLine);
        detailMenu.setImageResource(R.drawable.more);
        detailMenu.setContentDescription("歌曲操作");
        lyricLink.setText(t.isBili()?"查看视频分P":t.cloudId>0 ? "在"+t.platform.title+"查看歌词" : "关联歌词文件");
        boolean active=service.active();
        syncCoverScale(currentId==t.id);
        for(ImageButton button:new ImageButton[]{transport,miniPlay}){
            button.setImageResource(active?R.drawable.pause:R.drawable.play);
            button.setContentDescription(active?"暂停":"播放");
        }
        mode.setImageResource(MODES[service.mode()]);
        mode.setContentDescription(PlayerService.MODES[service.mode()]);
        if(t.id!=currentId || currentArt!=service.cover() || pendingArt && service.coverReady()) {
            if(t.id!=currentId && currentId!=-1){
                int dir=service.trackDirection();

                // Animate each pair together, including consecutive tracks by the same artist.
                if(switchingMini){
                    View meta=(View)title.getParent();
                    meta.animate().cancel();meta.setAlpha(1);meta.setTranslationX(0);
                }else{
                    resetMiniMotion();
                    enter((View)title.getParent(),dir*12,0);
                }
                enter((View)intro.getParent(),dir*16,0);
            }
            boolean switched=t.id!=currentId;
            currentId=t.id;
            sizeCover();sizeThumbnail(thumb,t,44);
            if(switched && t.hasPicture())selectPlayerTab(false);
            else if(switched && (landscape()||tablet()))selectPlayerTab(showLyrics);
            currentArt=service.cover();
            pendingArt=currentArt==null && !service.coverReady();
            if(switchingMini && pendingArt){
                thumb.setImageDrawable(null);
                thumbnail(thumb,t);
            }
            if(!pendingArt || cover.getDrawable()==null){
                for(ImageView view:new ImageView[]{thumb,cover}){
                    Drawable previous=view.getDrawable();
                    if(previous instanceof TransitionDrawable)previous=((TransitionDrawable)previous).getDrawable(1);
                    artwork(view,t,currentArt);
                    if(previous!=null && !(switchingMini && view==thumb) && fullMotion() && view.isShown()){
                        Drawable next=view.getDrawable();
                        TransitionDrawable fade=new TransitionDrawable(new Drawable[]{previous,next});
                        fade.setCrossFadeEnabled(true);
                        view.setImageDrawable(fade);fade.startTransition(210);
                        view.postDelayed(()->{
                            if(view.getDrawable()==fade){
                                next.setAlpha(255);view.setImageDrawable(next);
                            }
                        },230);
                    }
                }
            }
            int tint=pendingArt?coverTone:MusicArtwork.tone(t.title.hashCode());
            if(currentArt!=null){
                int r=0,g=0,b=0;
                for(int i=1;i<8;i++)for(int j=1;j<8;j++){
                    int px=currentArt.getPixel(i*currentArt.getWidth()/8,j*currentArt.getHeight()/8);
                    r+=Color.red(px);g+=Color.green(px);b+=Color.blue(px);
                }
                tint=Color.rgb(r/49,g/49,b/49);
            }
            if(!pendingArt)refreshBlur();
            coverTone=tint;
            playerColors(playerBackground);
            updateMiniFill((SmoothShape)mini.getBackground());
        }
        if(displayedLyrics!=service.lyrics()){
            if(t.isBili() || t.video)showLyrics=false;
            displayedLyrics=service.lyrics();
            lines.bind(displayedLyrics);
            selectPlayerTab(showLyrics);
        }
        updateChrome();
        updateTime();
    }
    private final Runnable tick = new Runnable() {
        public void run(){ updateTime(); handler.postDelayed(this,service!=null && service.active()?250:750); }
    };
    private void updateTime() {
        if(settingsActive())settings.tick();
        if(menu.showing())menu.tick();
        if(homeShowing())home.tick();
        if(service==null || service.current()==null || dragging) return;
        int ms=service.position(),duration=service.duration();
        if(miniSeek!=null&&!miniDragging){
            miniSeek.setMax(Math.max(1,duration));miniSeek.setProgress(ms);miniSeek.setEnabled(duration>0);
            miniElapsed.setText(time(ms));miniTotal.setText(time(duration));
        }
        if(!showingParts)picture.update(expanded && !showLyrics && !playerTransition,videoOverride==service.current().id);
        if(!expanded)return;
        seek.setMax(Math.max(1,duration));
        seek.setEnabled(duration>0);
        seek.setProgress(ms);
        elapsed.setText(time(ms));
        total.setText(time(duration));
        if(!lyricsVisible() || displayedLyrics==null || !displayedLyrics.timed) return;
        lines.sync(ms,service.lyricRunning() && lightingResumed);
    }
    private static final int KUGOU_LIST=19,QISHUI_LIST=20;
    void importQishuiList(){pick(QISHUI_LIST);}
    void importKugouList(){pick(KUGOU_LIST);}
    private void pick(int request) {
        boolean folder=request==FOLDER || request==MUSIC_TREE || request==DOWNLOAD_TREE;
        Intent i=new Intent(folder?Intent.ACTION_OPEN_DOCUMENT_TREE:Intent.ACTION_OPEN_DOCUMENT)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if(folder){
            i.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
            if(request!=FOLDER){
                i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                String old=preferences.getString(request==DOWNLOAD_TREE?"downloadTree":"musicTree","");
                if(!old.isEmpty())i.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,Uri.parse(old));
            }
        }else i.addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        if(request==KUGOU_LIST || request==QISHUI_LIST)i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/plain","application/octet-stream"});
        if (request == MUSIC || request == MIDI) {
            i.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            if(request==MUSIC)i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"audio/*","video/*"});
            if(request==MIDI)i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"audio/midi","audio/x-midi","audio/mid","application/x-midi","application/octet-stream"});
        }
        try { startActivityForResult(i, request); }
        catch (ActivityNotFoundException e) {
            notice("此设备没有系统文件选择器");
        }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null) return;
        if(request==AVATAR||request==PROFILE_CARD){
            Uri uri=data.getData();
            if(uri!=null && "content".equals(uri.getScheme())){
                if(profileEditor==null)editProfile();
                profileEditor.selected(uri,request==AVATAR?ProfileEditor.AVATAR:ProfileEditor.CARD);
            }
            return;
        }
        if(request==QISHUI_LIST){
            Uri uri=data.getData();
            if(uri==null||!"content".equals(uri.getScheme())){notice("请使用系统选择器打开本地歌单文件");return;}
            art.execute(()->{
                try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
                    PlaylistTransfer list=PlaylistTransfer.read(in);
                    handler.post(()->{
                        if(isDestroyed() || isFinishing())return;
                        String skipped=list.duplicates>0?"，跳过 "+list.duplicates+" 首重复歌曲":"";
                        confirm("导入《"+list.name+"》？","将新建本地歌单，共 "+list.tracks.size()+" 首"+skipped+
                                "。不导入账号或音频，可播放内容以公开曲库为准。","导入",()->{
                                    if(service==null || !service.ready()){notice("播放器尚未就绪，请稍后重试");return;}
                                    service.importPlaylistTransfer(list);
                                });
                    });
                }catch(java.io.IOException|SecurityException invalid){
                    String reason=invalid instanceof PlaylistTransfer.Invalid?invalid.getMessage():"无法读取歌单文件";
                    handler.post(()->{if(!isDestroyed()&&!isFinishing())notice(reason);});
                }
            });
            return;
        }
        if(request==KUGOU_LIST){
            Uri uri=data.getData();
            if(uri==null)return;
            art.execute(()->{
                try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
                    Kugou.Imported list=Kugou.readDesktop(in);
                    handler.post(()->{
                        if(isDestroyed() || isFinishing())return;
                        if(service==null){notice("播放器尚未就绪，请稍后重试");return;}
                        addToList(list.tracks,list.name);
                    });
                }catch(Exception error){
                    handler.post(()->{if(!isDestroyed())notice("未读到酷狗歌曲，请选择桌面版固定歌单的JSON文件");});
                }
            });
            return;
        }
        if(request==KugouWeb.REQUEST){platforms.kugouResult(data);return;}
        if(request==FONT){if(data.getData()!=null)applyFont(data.getData());return;}
        if(request==MUSIC_TREE || request==DOWNLOAD_TREE){
            Uri tree=data.getData();
            int mode=Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
            if(tree==null || !android.provider.DocumentsContract.isTreeUri(tree) || (data.getFlags()&mode)!=mode){
                notice("请选择可读取、可写入的文件夹");return;
            }
            try{
                getContentResolver().takePersistableUriPermission(tree,mode);
                directoryChanged(request==DOWNLOAD_TREE?"downloadTree":"musicTree",tree.toString());
            }catch(SecurityException denied){notice("无法保留目录授权，请重新选择");}
            return;
        }
        if(request==BANK){if(data.getData()!=null)importSoundFont(data.getData());return;}
        if (request == MUSIC || request==MIDI || request==FOLDER) {
            if(request==FOLDER){
                selectedFolder=data.getData();
                if(selectedFolder==null)return;
            }else if (data.getClipData() != null) {
                ClipData clip = data.getClipData();
                for (int i = 0; i < clip.getItemCount(); ++i){
                    Uri uri=clip.getItemAt(i).getUri();
                    if(uri!=null)selected.add(uri);
                }
            } else if (data.getData() != null) selected.add(data.getData());
            search.setText("");
            navigate(LIBRARY, TRACKS);
        } else if (request == LRC) lyricUri = data.getData();
        render();
    }
}
