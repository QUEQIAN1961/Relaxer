package io.github.queqian1961.relaxer;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.util.LruCache;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int MUSIC = 10, LRC = 11, FILL = -1, WRAP = -2;
    static final int BG = 0xff101015, BAR = 0xff15151b, SOFT = 0xff25252f;
    static final int INK = 0xfffaf9fc, MUTED = 0xffaaa9b9, RED = 0xffff6685;
    private static final int HOME = 0, DISCOVER = 1, LIBRARY = 2, LIKES = 3, SEARCH = 4;
    private static final int TRACKS = 0, ALBUMS = 1, ARTISTS = 2;
    private static final String[] CATEGORIES = {"歌曲", "专辑", "歌手"};
    private static final int[] MODES = {R.drawable.seq, R.drawable.repeat, R.drawable.one, R.drawable.shuffle};
    private static final int[] NAV_ICONS = {R.drawable.home, R.drawable.discover, R.drawable.library,
            R.drawable.outline, R.drawable.search};
    private static final String[] DESTINATIONS = {"首页", "发现", "曲库", "喜欢", "搜索"};
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService art = Executors.newSingleThreadExecutor();
    private final LruCache<Long, Bitmap> thumbnails = new LruCache<>(60);
    private final Set<Long> inFlight = new HashSet<>(), noThumbnail = new HashSet<>();
    private final List<Track> rows = new ArrayList<>();
    private final List<Uri> selected = new ArrayList<>();
    private final List<String> groupNames = new ArrayList<>();
    private final Map<String,List<Track>> groups = new LinkedHashMap<>();
    private final TrackAdapter adapter = new TrackAdapter();
    private final TextView[] tabs = new TextView[3];
    private final LinearLayout[] destinations = new LinearLayout[DESTINATIONS.length];
    private final ImageView[] navIcon = new ImageView[DESTINATIONS.length];
    private final TextView[] navText = new TextView[DESTINATIONS.length];
    private DiscoverView discover;
    private PlayerService service;
    private boolean bound, dragging, expanded, showLyrics, history, alphabetical, keyboard;
    private long lyricTrack;
    private Uri lyricUri;
    private int page, category, lastLine = -2;
    private String group;
    private Lyrics displayedLyrics;
    private LinearLayout root, library, details, bottomBar, mini, dock, categories, resultsHeader, searchBar;
    private LinearLayout header, recentRows, empty, bar, controls;
    private ScrollView home;
    private ListView songs, lines;
    private ImageButton favorite, transport, miniPlay, mode, sort, goBack, importButton, historyButton;
    private ImageButton detailMenu;
    private ImageView cover, thumb, logo, emptyArt, heroIcon;
    private TextView heading, title, artist, elapsed, total, intro, sub, emptyTitle, emptyText, counter;
    private TextView heroTitle, heroSub, heroAction, recentLabel, moreRecent, albumTab, lyricTab;
    private View addFirst, noRecent, clearSearch;
    private LinearLayout playAll;
    private Drawable browseBackground, playerBackground;
    private ProgressBar miniProgress;
    private EditText search;
    private SeekBar seek;
    private Bitmap currentArt;
    private long currentId = -1;
    private Dialog sheet;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        if (state != null) {
            page = state.getInt("page");
            category = state.getInt("category");
            group = state.getString("group");
            alphabetical = state.getBoolean("alphabetical");
            history = state.getBoolean("history");
            expanded = state.getBoolean("expanded");
            showLyrics = state.getBoolean("lyrics");
            lyricTrack = state.getLong("lyricTrack");
        }
        root = column();
        browseBackground = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xff211722, BG, BG});
        root.setBackground(browseBackground);
        buildLibrary();
        discover = new DiscoverView(this, state);
        add(library, discover, FILL, 0, 1);
        bottomBar = landscape() ? row() : column();
        if (landscape()) bottomBar.setBackgroundColor(BAR);
        add(root, bottomBar, FILL, WRAP, 0);
        buildMini();
        buildDock();
        buildDetails();
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets b = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
                v.setPadding(b.left, b.top, b.right, b.bottom);
                boolean oldKeyboard = keyboard;
                keyboard = insets.isVisible(WindowInsets.Type.ime());
                updateChrome();
                if (oldKeyboard != keyboard && page == SEARCH) filter();
                return insets;
            });
        }
        if (state != null) search.setText(state.getString("query", ""));
        updateChrome();
        filter();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        discover.save(state);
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
            service.listen(MainActivity.this::render);
            render();
        }
        @Override public void onServiceDisconnected(ComponentName name) { service = null; }
    };
    @Override protected void onStart() {
        super.onStart();
        bound = bindService(new Intent(this, PlayerService.class), connection, BIND_AUTO_CREATE);
        handler.post(tick);
    }
    @Override protected void onStop() {
        discover.cancelSelection();
        handler.removeCallbacks(tick);
        if (service != null) { service.listen(null); service.save(false); }
        if (bound) unbindService(connection);
        bound = false;
        service = null;
        super.onStop();
    }
    @Override protected void onDestroy() {
        if (sheet != null) sheet.dismiss();
        discover.close();
        art.shutdownNow();
        super.onDestroy();
    }
    @Override public void onBackPressed() {
        if (expanded) expand(false);
        else if (page == DISCOVER && discover.back()) return;
        else if (group != null) { group = null; displayPage(); }
        else if (history || page != HOME) navigate(HOME, TRACKS);
        else super.onBackPressed();
    }
    private void navigate(int to, int section) {
        if (page == DISCOVER && to == DISCOVER) discover.back();
        history = false;
        page = to;
        group = null;
        category = section;
        displayPage();
        if (page == SEARCH && service != null && !service.library().isEmpty()) {
            search.requestFocus();
            search.post(() -> getSystemService(InputMethodManager.class)
                    .showSoftInput(search, InputMethodManager.SHOW_IMPLICIT));
        }
    }
    private void displayPage() {
        if (page != SEARCH) dismissKeyboard();
        filter();
        songs.setSelection(0);
        if (page == HOME && !history) home.scrollTo(0, 0);
    }
    void dismissKeyboard() {
        search.clearFocus();
        discover.clearFocus();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(), 0);
    }
    private void expand(boolean open) {
        if (open && (service == null || service.current() == null)) return;
        discover.cancelSelection();
        expanded = open;
        if (open) dismissKeyboard();
        updateChrome();
        selectPlayerTab(showLyrics);
        View target = open ? details : library;
        target.animate().cancel();
        target.setTranslationY(dp(open ? 36 : -10));
        target.setAlpha(.5f);
        target.animate().translationY(0).alpha(1).setDuration(180).start();
    }
    private void updateChrome() {
        boolean compact = keyboard && (page == SEARCH || page == DISCOVER);
        root.setBackground(expanded && playerBackground != null ? playerBackground : browseBackground);
        visible(library, !expanded);
        visible(details, expanded);
        visible(bottomBar, !expanded && !compact);
        visible(mini, service != null && service.current() != null);
        visible(header, page != DISCOVER && !compact && !(landscape() && page == SEARCH));
        discover.setKeyboard(keyboard && page == DISCOVER);
    }
    private static void visible(View v, boolean show) { v.setVisibility(show ? View.VISIBLE : View.GONE); }
    boolean landscape() {
        return getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
    }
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
    private void pad(View v, int x, int y) { v.setPadding(dp(x), dp(y), dp(x), dp(y)); }
    GradientDrawable rounded(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }
    void buttonBg(View v, int color, int radius) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30ffffff), rounded(color, radius),
                rounded(Color.WHITE, radius)));
    }
    TextView label(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return t;
    }
    ImageButton icon(int res, String desc, View.OnClickListener cb) {
        ImageButton v = new ImageButton(this);
        v.setImageResource(res);
        v.setColorFilter(INK);
        v.setContentDescription(desc);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        pad(v, 12, 12);
        buttonBg(v, Color.TRANSPARENT, 28);
        v.setOnClickListener(cb);
        return v;
    }
    ImageView image(int radius) {
        ImageView v = new ImageView(this);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        v.setBackground(rounded(SOFT, radius));
        v.setClipToOutline(true);
        return v;
    }
    void margin(View v, int left, int top, int right, int bottom) {
        ((ViewGroup.MarginLayoutParams)v.getLayoutParams()).setMargins(dp(left),dp(top),dp(right),dp(bottom));
    }
    private ImageView glyph(int resource, int tint) {
        ImageView view = new ImageView(this);
        view.setImageResource(resource);
        view.setColorFilter(tint);
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
    }
    private void artwork(ImageView v, Track t, Bitmap bitmap) {
        v.setTag(t.id);
        if (bitmap != null) v.setImageBitmap(bitmap);
        else v.setImageDrawable(new MusicArtwork(MusicArtwork.COVER, t.title.hashCode()));
    }
    private void thumbnail(ImageView v, Track t) {
        if (t.cloudId > 0) { discover.artwork(v, t.artworkUrl, t.title); return; }
        Bitmap cached = thumbnails.get(t.id);
        artwork(v, t, cached);
        if (cached != null || noThumbnail.contains(t.id) || art.isShutdown() || !inFlight.add(t.id)) return;
        art.execute(() -> {
            Bitmap b = MusicLibrary.cover(getApplicationContext(), t.uri, 180);
            handler.post(() -> {
                if (isDestroyed()) return;
                inFlight.remove(t.id);
                if (b == null) { noThumbnail.add(t.id); return; }
                thumbnails.put(t.id, b);
                if (Objects.equals(v.getTag(), t.id)) v.setImageBitmap(b);
            });
        });
    }

    private void buildDock() {
        dock = row();
        dock.setBackgroundColor(BAR);
        pad(dock, 6, 0);
        add(bottomBar, dock, landscape() ? 0 : FILL, shortScreen() ? 56 : 68, landscape() ? 1 : 0);
        for (int i = 0; i < destinations.length; i++) {
            final int key = i;
            LinearLayout button = destinations[i] = column();
            button.setGravity(Gravity.CENTER);
            button.setOnClickListener(v -> navigate(key, TRACKS));
            button.setContentDescription(DESTINATIONS[i]);
            button.setFocusable(true);
            buttonBg(button, Color.TRANSPARENT, 20);
            navIcon[i] = glyph(NAV_ICONS[i], MUTED);
            navText[i] = label(DESTINATIONS[i], 12, MUTED, false);
            navText[i].setGravity(Gravity.CENTER);
            add(button, navIcon[i], 24, 24, 0);
            add(button, navText[i], FILL, 19, 0);
            margin(navText[i], 0, 3, 0, 0);
            add(dock, button, 0, FILL, 1);
        }
    }
    private void buildMini() {
        mini = column();
        mini.setBackground(rounded(SOFT,15));
        mini.setClipToOutline(true);
        add(bottomBar, mini, landscape() ? 0 : FILL, WRAP, landscape() ? (narrowLandscape() ? .92f : 1.1f) : 0);
        margin(mini, 12, 5, landscape() ? 0 : 12, 6);
        LinearLayout strip = row();
        strip.setPadding(dp(9), 0, dp(5), 0);
        add(mini, strip, FILL, shortScreen() ? 52 : 60, 0);
        LinearLayout open = row();
        open.setOnClickListener(v -> expand(true));
        open.setOnTouchListener(new PlayerGestures());
        open.setFocusable(true);
        buttonBg(open, 0, 10);
        thumb = image(9);
        add(open, thumb, 44, 44, 0);
        LinearLayout meta = column();
        pad(meta, 11, 0);
        title = label("",15,INK,true);
        artist = label("",12,MUTED,false);
        add(meta,title,FILL,23,0);
        add(meta,artist,FILL,19,0);
        add(open,meta,0,WRAP,1);
        add(strip,open,0,FILL,1);
        open.setContentDescription("展开播放器");
        miniPlay = icon(R.drawable.play,"播放",v -> toggle());
        pad(miniPlay,9,9);
        add(strip,miniPlay,48,48,0);
        if (!narrowLandscape())
            add(strip,icon(R.drawable.next,"下一首",v -> next()),48,48,0);
        add(strip,icon(R.drawable.queue,"播放队列",v -> upcoming()),48,48,0);
        miniProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        miniProgress.setProgressTintList(ColorStateList.valueOf(RED));
        miniProgress.setProgressBackgroundTintList(ColorStateList.valueOf(0x23ffffff));
        miniProgress.setPadding(0,0,0,0);
        add(mini,miniProgress,FILL,3,0);
    }
    private void toggle() { discover.cancelSelection(); if (service != null) service.toggle(); }
    private void next() { discover.cancelSelection(); if (service != null) service.advance(true); }
    // Keep ordinary taps and accessibility actions on the same click handlers.
    private final class PlayerGestures implements View.OnTouchListener {
        private float x, y;
        @Override public boolean onTouch(View v, MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                x=e.getRawX(); y=e.getRawY();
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
        add(root, library, FILL, 0, 1);
        header = row();
        header.setPadding(dp(18),0,dp(8),0);
        add(library,header,FILL,shortScreen()?52:68,0);
        goBack = icon(R.drawable.back,"返回",v -> onBackPressed());
        add(header,goBack,48,48,0);
        margin(goBack,-14,0,0,0);
        logo = glyph(R.drawable.mark, RED);
        add(header,logo,30,30,0);
        margin(logo,0,0,10,0);
        heading = label("Relaxer",26,INK,true);
        heading.setLetterSpacing(-.025f);
        add(header,heading,0,FILL,1);
        categories = row();
        if (landscape()) {
            add(header,categories,0,48,1);
            margin(categories,0,0,8,0);
        }
        historyButton = icon(R.drawable.history,"播放记录",v -> showHistory());
        importButton = icon(R.drawable.add,"导入音乐",v -> pick(MUSIC));
        pad(importButton,9,9);
        add(header,historyButton,48,48,0);
        add(header,importButton,48,48,0);
        buildHome();
        buildSearch();

        if (!landscape()) {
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
        resultsHeader.setPadding(dp(18),0,dp(8),0);
        playAll = row();
        add(playAll,glyph(R.drawable.play,RED),24,24,0);
        add(playAll,label("播放全部",15,INK,true),WRAP,48,0);
        buttonBg(playAll,0,12);
        playAll.setOnClickListener(v -> {
            if (service == null || rows.isEmpty()) return;
            dismissKeyboard();
            List<Long> ids = new ArrayList<>(rows.size());
            for (Track t : rows) ids.add(t.id);
            service.playAll(ids);
        });
        add(resultsHeader,playAll,WRAP,48,0);
        margin(playAll,-4,0,12,0);
        counter = label("",14,MUTED,false);
        add(resultsHeader,counter,0,48,1);
        sort = icon(R.drawable.sort,"排序",v -> {
            alphabetical = !alphabetical;
            filter();
            songs.setSelection(0);
            if (service != null) service.message(alphabetical ? "按歌名排序" : "按导入顺序排列");
        });
        add(resultsHeader,sort,48,48,0);
        add(library,resultsHeader,FILL,48,0);

        songs = new ListView(this);
        songs.setDivider(null);
        songs.setAdapter(adapter);
        songs.setOnItemClickListener((p,v,i,id) -> {
            if (showGroups()) {
                group = groupNames.get(i);
                displayPage();
            } else playRow(i);
        });
        songs.setOnItemLongClickListener((p,v,i,id) -> {
            if (showGroups()) return false;
            options(rows.get(i));
            return true;
        });
        add(library,songs,FILL,0,1);
        empty = column();
        empty.setGravity(Gravity.CENTER);
        add(library,empty,FILL,0,1);
        emptyArt = glyph(R.drawable.headphones,RED);
        add(empty,emptyArt,42,42,0);
        emptyTitle = label("",19,INK,true);
        emptyTitle.setGravity(Gravity.CENTER);
        add(empty, emptyTitle,FILL,36,0);
        margin(emptyTitle,0,12,0,0);
        emptyText = label("",14,MUTED,false);
        emptyText.setGravity(Gravity.CENTER);
        add(empty,emptyText,FILL,28,0);
        TextView action = label("导入音乐",15,Color.WHITE,true);
        action.setGravity(Gravity.CENTER);
        buttonBg(action,0xffcf395b,24);
        action.setOnClickListener(v -> pick(MUSIC));
        addFirst = action;
        add(empty,action,152,48,0);
        margin(action,0,20,0,0);
    }
    private void buildHome() {
        home = new ScrollView(this);
        home.setVerticalScrollBarEnabled(false);
        home.setFillViewport(true);
        add(library,home,FILL,0,1);
        LinearLayout content = column();
        home.addView(content,new ScrollView.LayoutParams(FILL,WRAP));
        boolean split = landscape();
        boolean compact = narrowLandscape();
        LinearLayout heroParent=content, tileParent=content;
        if (split) {
            heroParent = row();
            add(content,heroParent,FILL,156,0);
            tileParent = column();
        }
        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(rounded(SOFT,22));
        hero.setClipToOutline(true);
        hero.setOnClickListener(v -> startMix());
        hero.setForeground(new RippleDrawable(ColorStateList.valueOf(0x22ffffff),null,rounded(INK,22)));
        add(heroParent,hero,split?0:FILL,split || shortScreen()?146:184,split?1:0);
        margin(hero,18,6,split?0:18,4);
        if (split) add(heroParent,tileParent,0,FILL,1.1f);
        ImageView sky = new ImageView(this);
        sky.setImageDrawable(new MusicArtwork(MusicArtwork.PANORAMA,312));
        sky.setScaleType(ImageView.ScaleType.FIT_XY);
        hero.addView(sky,new FrameLayout.LayoutParams(FILL,FILL));
        LinearLayout story = column();
        story.setGravity(Gravity.CENTER_VERTICAL);
        pad(story,compact?14:21,0);
        hero.addView(story,new FrameLayout.LayoutParams(FILL,FILL));
        heroTitle=label("本地音乐",27,Color.WHITE,true);
        heroSub=label("",13,0xfff3dce7,false);
        add(story,heroTitle,FILL,40,0);
        add(story,heroSub,FILL,23,0);
        LinearLayout cta = row();
        cta.setBackground(rounded(0xfffff7f8,24));
        pad(cta,16,0);
        heroIcon = glyph(R.drawable.add,0xff36162a);
        heroAction=label("导入音乐",14,0xff36162a,true);
        add(cta,heroIcon,18,18,0);
        add(cta,heroAction,WRAP,FILL,0);
        margin(heroAction,6,0,0,0);
        add(story,cta,WRAP,40,0);
        margin(cta,0,split || shortScreen()?10:21,0,0);
        LinearLayout section = row();
        pad(section,18,0);
        add(section,label("分类浏览",19,INK,true),0,FILL,1);
        add(tileParent,section,FILL,compact?54:split || shortScreen()?44:55,0);
        LinearLayout tiles = row();
        pad(tiles,18,0);
        add(tileParent,tiles,FILL,compact?82:shortScreen() && !split?86:108,0);
        for (int i=0;i<3;i++) {
            final int key=i;
            FrameLayout tile = new FrameLayout(this);
            tile.setBackground(rounded(SOFT,16));
            tile.setClipToOutline(true);
            tile.setForeground(new RippleDrawable(ColorStateList.valueOf(0x28ffffff),null,rounded(INK,16)));
            tile.setOnClickListener(v -> navigate(LIBRARY,key));
            ImageView art = new ImageView(this);
            art.setImageDrawable(new MusicArtwork(i,0));
            art.setScaleType(ImageView.ScaleType.FIT_XY);
            tile.addView(art,new FrameLayout.LayoutParams(FILL,FILL));
            TextView name = label(CATEGORIES[i],compact?14:16,INK,true);
            name.setPadding(dp(compact?8:13),0,0,dp(compact?6:11));
            name.setGravity(Gravity.BOTTOM);
            tile.addView(name,new FrameLayout.LayoutParams(FILL,FILL));
            add(tiles,tile,0,FILL,1);
            if (i>0) margin(tile,compact?6:11,0,0,0);
        }
        LinearLayout recent = row();
        recent.setPadding(dp(18),0,dp(10),0);
        recentLabel = label("最近播放",19,INK,true);
        add(recent,recentLabel,0,WRAP,1);
        moreRecent = label("查看全部",13,MUTED,false);
        moreRecent.setGravity(Gravity.CENTER);
        buttonBg(moreRecent,0,12);
        moreRecent.setOnClickListener(v -> openMore());
        add(recent,moreRecent,76,48,0);
        add(content,recent,FILL,54,0);
        margin(recent,0,10,0,0);
        recentRows = column();
        add(content,recentRows,FILL,WRAP,0);
        LinearLayout hint = column();
        hint.setGravity(Gravity.CENTER);
        add(hint,glyph(R.drawable.wave,0xff696373),45,45,0);
        TextView info = label("还没有播放记录",14,MUTED,false);
        info.setGravity(Gravity.CENTER);
        add(hint,info,FILL,38,0);
        add(content,hint,FILL,104,1);
        noRecent = hint;
        content.setPadding(0,0,0,dp(12));
    }
    private void startMix() {
        if (service == null || !service.ready()) return;
        if (service.library().isEmpty()) pick(MUSIC);
        else service.shuffleLibrary();
    }
    private void showHistory() {
        page=HOME;
        history=true;
        group=null;
        displayPage();
    }
    private void openMore() {
        if (rows.isEmpty() || rows.get(0).lastPlayed>0) showHistory();
        else navigate(LIBRARY,TRACKS);
    }
    private void bindHome() {
        boolean first = service.library().isEmpty();
        heroTitle.setText(first ? "本地音乐" : "随心听");
        heroSub.setText(first ? "把喜欢的音乐带到这里" : narrowLandscape()
                ? "曲库共" + service.library().size() + "首歌"
                : "从曲库的" + service.library().size() + "首歌中随机播放");
        heroIcon.setImageResource(first ? R.drawable.add : R.drawable.play);
        heroAction.setText(first ? "导入音乐" : "随机播放");
        boolean recent = !rows.isEmpty();
        recentLabel.setText(recent || first ? "最近播放" : "最近添加");
        if (!recent && !first) {
            rows.addAll(service.library());
            Collections.reverse(rows);
        }
        visible(noRecent,first);
        visible(moreRecent,!first);
        int count = Math.min(5, rows.size());
        while (recentRows.getChildCount()<count) {
            final int index=recentRows.getChildCount();
            SongRow item=new SongRow();
            item.setOnClickListener(v -> playRow(index));
            item.setOnLongClickListener(v -> { options(rows.get(index)); return true; });
            buttonBg(item,0,12);
            add(recentRows,item,FILL,WRAP,0);
        }
        for (int i=0;i<recentRows.getChildCount();i++) {
            SongRow row = (SongRow)recentRows.getChildAt(i);
            visible(row,i<count);
            if(i<count) row.bind(rows.get(i));
        }
    }
    private void buildSearch() {
        searchBar = row();
        searchBar.setBackground(rounded(SOFT,16));
        searchBar.setPadding(dp(14),0,0,0);
        add(library,searchBar,FILL,50,0);
        margin(searchBar,16,6,16,8);
        add(searchBar,glyph(R.drawable.search,MUTED),21,21,0);
        search = new EditText(this);
        search.setHint("搜索本地歌曲、歌手或专辑");
        search.setTextSize(15);
        search.setSingleLine();
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        search.setOnEditorActionListener((v, action, event) -> { dismissKeyboard(); return true; });
        search.setTextColor(INK);
        search.setHintTextColor(MUTED);
        search.setBackground(null);
        pad(search,12,0);
        add(searchBar,search,0,FILL,1);
        clearSearch=icon(R.drawable.close,"清空搜索",v -> search.setText(""));
        add(searchBar,clearSearch,48,48,0);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int a,int b,int c) {}
            public void onTextChanged(CharSequence s,int a,int b,int c) {}
            public void afterTextChanged(Editable s) {
                if (page == SEARCH) { filter(); songs.setSelection(0); }
            }
        });
    }

    private boolean showGroups() { return page == LIBRARY && category != TRACKS && group == null; }
    private String categoryName(Track track) {
        return category == ARTISTS ? credit(track) : track.album.isEmpty() ? "未知专辑" : track.album;
    }
    private void filter() {
        boolean landing = page == HOME && !history;
        boolean browsing = page == LIBRARY;
        if (group != null && service != null && service.ready()
                && service.library().stream().noneMatch(t -> categoryName(t).equals(group))) {
            group = null;
        }
        visible(home,landing);
        visible(logo,landing);
        visible(goBack,history || group != null);
        visible(historyButton,landing);
        visible(importButton,!history);
        visible(searchBar,page == SEARCH);
        visible(clearSearch,search.length()>0);
        visible(categories,browsing && group == null);
        visible(heading,!landscape() || !browsing || group != null);
        updateChrome();
        heading.setText(landing ? "Relaxer" : history ? "最近播放" : group != null ? group :
                page == LIKES ? "我喜欢" : DESTINATIONS[page]);
        for(int i=0;i<destinations.length;i++) {
            boolean on = page==i;
            int tint = on ? RED : MUTED;
            destinations[i].setSelected(on);
            navText[i].setTextColor(tint);
            navIcon[i].setColorFilter(tint);
            if (i==LIKES) navIcon[i].setImageResource(on ? R.drawable.heart : R.drawable.outline);
        }
        discover.display(page == DISCOVER, service);
        if (page == DISCOVER) {
            visible(songs,false);
            visible(empty,false);
            visible(resultsHeader,false);
            return;
        }
        for(int i=0;i<tabs.length;i++) {
            boolean on = category==i;
            tabs[i].setSelected(on);
            tabs[i].setTextColor(on?RED:MUTED);
            buttonBg(tabs[i],on?0xff39232f:0,14);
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
        for (Track t : service.library()) {
            if (page == LIKES && !t.favorite || page == HOME && t.lastPlayed == 0) continue;
            if (group != null && !categoryName(t).equals(group)) continue;
            if (!q.isEmpty() && !(t.title+" "+t.artist+" "+t.album).toLowerCase(Locale.ROOT).contains(q)) continue;
            if (showGroups()) groups.computeIfAbsent(categoryName(t),key -> new ArrayList<>()).add(t);
            rows.add(t);
            ms += t.duration;
        }
        if (page == HOME) rows.sort((a,b) -> Long.compare(b.lastPlayed,a.lastPlayed));
        else if (alphabetical) rows.sort((a,b) -> a.title.compareToIgnoreCase(b.title));
        groupNames.addAll(groups.keySet());
        if (landing) bindHome();
        boolean none=rows.isEmpty();
        visible(resultsHeader,!landing && !none && !(keyboard && landscape()));
        visible(sort,!showGroups() && !history);
        sort.setColorFilter(alphabetical ? RED : MUTED);
        visible(playAll,!showGroups());
        counter.setText(showGroups() ? groupNames.size()+(category == ARTISTS ? " 位歌手" : " 张专辑") :
                rows.size()+" 首   ·   "+time(ms));
        visible(songs,!landing && !none);
        visible(empty,!landing && none);
        if(!landing && none) {
            boolean first = service.library().isEmpty();
            boolean noMatch = !q.isEmpty();
            visible(addFirst,first && !noMatch && !keyboard);
            visible(emptyArt,!keyboard && !landscape());
            emptyArt.setImageResource(history?R.drawable.history:page==LIKES?R.drawable.outline:
                    page==SEARCH?R.drawable.search:R.drawable.headphones);
            emptyTitle.setText(noMatch?"没有找到歌曲":history?"还没有播放记录":page==LIKES?"还没有收藏":"曲库是空的");
            emptyText.setText(noMatch?"换个关键词试试":history?"播放过的歌曲会显示在这里":
                    page==LIKES?"轻点歌曲旁的爱心来收藏":"选择手机里的音乐，随时离线听");
        }
        adapter.notifyDataSetChanged();
    }
    private void playRow(int index) {
        if (service == null || index<0 || index >= rows.size()) return;
        dismissKeyboard();
        List<Long> ids = new ArrayList<>(rows.size());
        for (Track track : rows) ids.add(track.id);
        service.play(ids, rows.get(index).id);
    }
    private final class SongRow extends LinearLayout {
        final ImageView artView = image(9);
        final TextView name = label("",16,INK,true), by = label("",13,MUTED,false);
        final ImageButton like = icon(R.drawable.outline,"收藏",v -> {
            if (service != null) service.setFavorite((Track)v.getTag());
        });
        final ImageButton menu = icon(R.drawable.more,"歌曲操作",v -> options((Track)v.getTag()));
        SongRow() {
            super(MainActivity.this);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(18),dp(8),dp(6),dp(8));
            add(this,artView,48,48,0);
            LinearLayout text = column();
            pad(text,12,0);
            add(text,name,FILL,25,0);
            add(text,by,FILL,21,0);
            add(this,text,0,WRAP,1);
            like.setFocusable(false);
            menu.setFocusable(false);
            menu.setColorFilter(MUTED);
            add(this,like,48,48,0);
            add(this,menu,48,48,0);
        }
        void bind(Track t) {
            name.setText(t.title);
            name.setTextColor(service!=null && service.current()!=null && service.current().id==t.id ? RED : INK);
            by.setText(credit(t)+"  ·  "+time(t.duration));
            menu.setTag(t);
            like.setTag(t);
            setHeart(like,t.favorite);
            thumbnail(artView,t);
        }
    }
    private final class GroupRow extends LinearLayout {
        final ImageView artView = image(category == ARTISTS ? 28 : 10);
        final TextView title = label("",16,INK,true), count = label("",13,MUTED,false);
        GroupRow() {
            super(MainActivity.this);
            pad(this,18,9);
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
    private final class TrackAdapter extends BaseAdapter {
        public int getCount() { return showGroups()?groupNames.size():rows.size(); }
        public Object getItem(int i) { return showGroups()?groupNames.get(i):rows.get(i); }
        public long getItemId(int i) { return showGroups()?i:rows.get(i).id; }
        public int getViewTypeCount() { return 2; }
        public int getItemViewType(int i) { return showGroups()?1:0; }
        public View getView(int i,View recycled,ViewGroup parent) {
            if (showGroups()) {
                GroupRow view = recycled instanceof GroupRow ? (GroupRow)recycled : new GroupRow();
                view.bind(groupNames.get(i));
                return view;
            }
            SongRow view = recycled instanceof SongRow ? (SongRow)recycled : new SongRow();
            view.bind(rows.get(i));
            return view;
        }
    }
    private static String credit(Track t) { return t.artist.isEmpty() ? "未知歌手" : t.artist; }
    private static String time(long ms) {
        long s = ms / 1000;
        return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s/3600, s/60%60, s%60)
                : String.format(Locale.ROOT, "%d:%02d", s/60, s%60);
    }
    private void setHeart(ImageButton v, boolean on) {
        v.setImageResource(on ? R.drawable.heart : R.drawable.outline);
        v.setColorFilter(on ? RED : MUTED);
        v.setContentDescription(on ? "取消收藏" : "收藏");
    }

    private LinearLayout sheetContent(String title) {
        dismissKeyboard();
        if (sheet != null) sheet.dismiss();
        sheet = new Dialog(this,android.R.style.Theme_Material_NoActionBar_TranslucentDecor);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout content = column();
        GradientDrawable panel = rounded(0xff202027,24);
        float r=dp(24);
        panel.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});
        content.setBackground(panel);
        content.setPadding(0,dp(10),0,dp(16));
        if (Build.VERSION.SDK_INT >= 30) {
            content.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets safe=insets.getInsets(WindowInsets.Type.navigationBars() | WindowInsets.Type.displayCutout());
                v.setPadding(safe.left,dp(10),safe.right,dp(16)+safe.bottom);
                return insets;
            });
        }
        View handle = new View(this);
        handle.setBackground(rounded(0xff5e5d6b,2));
        add(content,handle,36,4,0);
        ((LinearLayout.LayoutParams)handle.getLayoutParams()).gravity=Gravity.CENTER_HORIZONTAL;
        LinearLayout caption = row();
        caption.setPadding(dp(22),dp(6),dp(10),0);
        add(caption,label(title,19,INK,true),0,52,1);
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
                        panel.animate().translationY(0).setDuration(150).start();
                        break;
                    case MotionEvent.ACTION_CANCEL:
                        panel.animate().translationY(0).setDuration(150).start();
                        break;
                }
                return true;
            }
        });
        sheet.setContentView(content);
        sheet.setCanceledOnTouchOutside(true);
        Window w = sheet.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setGravity(Gravity.BOTTOM);
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(.54f);
        return content;
    }
    private void presentSheet() {
        sheet.show();
        sheet.getWindow().setLayout(Math.min(root.getWidth(),dp(540)),WRAP);
        View panel=sheet.getWindow().getDecorView();
        panel.setTranslationY(dp(24));
        panel.animate().translationY(0).setDuration(160).start();
    }
    private void option(LinearLayout target,int icon,String text,Runnable cb) {
        LinearLayout button=row();
        pad(button,23,0);
        buttonBg(button,0,12);
        int color=icon==R.drawable.trash?RED:INK;
        add(button,glyph(icon,color),22,22,0);
        TextView t=label(text,16,color,false);
        pad(t,16,0);
        add(button,t,0,FILL,1);
        button.setOnClickListener(v -> {
            sheet.dismiss();
            if (service!=null) cb.run();
        });
        add(target,button,FILL,54,0);
    }
    private void options(Track t) {
        if (t.cloudId > 0) { discover.openSong(t); return; }
        LinearLayout content=sheetContent(t.title);
        ScrollView scroll=new ScrollView(this);
        LinearLayout actions=column();
        scroll.addView(actions);
        option(actions,R.drawable.add_next,"下一首播放",() -> service.enqueue(t.id,true));
        option(actions,R.drawable.queue,"加入队尾",() -> service.enqueue(t.id,false));
        option(actions,R.drawable.lyrics,"关联歌词文件",() -> { lyricTrack=t.id; pick(LRC); });
        option(actions,R.drawable.trash,"从曲库移除",() ->
            new AlertDialog.Builder(this).setTitle("移除《"+t.title+"》？")
                .setMessage("手机中的原文件会保留。收藏、播放记录和关联的歌词将一并移除。")
                .setNegativeButton("取消",null).setPositiveButton("移除",(a,b) -> {
                    if (service!=null) service.remove(t.id);
                }).show());
        add(content,scroll,FILL,Math.min(216,Math.max(56,availableDp()-126)),0);
        presentSheet();
    }
    private int availableDp() {
        return Math.round((root.getHeight()-root.getPaddingTop()-root.getPaddingBottom())/
                getResources().getDisplayMetrics().density);
    }
    private void upcoming() {
        if (service==null || service.current()==null) return;
        List<Track> list=service.upcoming();
        Track current=service.current();
        LinearLayout content=sheetContent("播放队列");
        TextView now=label("当前歌曲   ·   "+current.title,14,RED,false);
        pad(now,22,0);
        add(content,now,FILL,40,0);
        if(list.isEmpty()) {
            TextView end=label("已经是最后一首",15,MUTED,false);
            end.setGravity(Gravity.CENTER);
            add(content,end,FILL,72,0);
        } else {
            ListView pending=new ListView(this);
            pending.setDivider(null);
            pending.setAdapter(new BaseAdapter() {
                public int getCount(){return list.size();}
                public Track getItem(int i){return list.get(i);}
                public long getItemId(int i){return i;}
                public View getView(int i,View recycled,ViewGroup parent){
                    LinearLayout cell = (LinearLayout)recycled;
                    if(cell == null) {
                        cell = row();
                        pad(cell,18,7);
                        add(cell,label("",13,MUTED,false),34,WRAP,0);
                        add(cell,image(8),44,44,0);
                        LinearLayout data=column();
                        pad(data,12,0);
                        add(data,label("",16,INK,true),FILL,24,0);
                        add(data,label("",13,MUTED,false),FILL,20,0);
                        add(cell,data,0,WRAP,1);
                        add(cell,label("",12,MUTED,false),WRAP,WRAP,0);
                    }
                    Track song=getItem(i);
                    ((TextView)cell.getChildAt(0)).setText(String.valueOf(i+1));
                    thumbnail((ImageView)cell.getChildAt(1),song);
                    LinearLayout data=(LinearLayout)cell.getChildAt(2);
                    ((TextView)data.getChildAt(0)).setText(song.title);
                    ((TextView)data.getChildAt(1)).setText(credit(song));
                    ((TextView)cell.getChildAt(3)).setText(time(song.duration));
                    return cell;
                }
            });
            pending.setOnItemClickListener((p,v,i,id) -> {
                sheet.dismiss();
                if(service==null) return;
                List<Track> updated=service.upcoming();
                if(service.current()!=null && service.current().id==current.id && i<updated.size()
                        && updated.get(i).id==list.get(i).id) service.jump(i);
                else service.message("队列有变化，请重新选择");
            });
            add(content,pending,FILL,Math.min(list.size()*58, Math.max(64,availableDp()*2/3-108)),0);
        }
        presentSheet();
    }
    private void buildDetails() {
        details=column();
        add(root,details,FILL,0,1);
        bar=row();
        pad(bar,10,0);
        add(bar,icon(R.drawable.down,"收起播放器",v -> expand(false)),48,48,0);
        add(bar,new View(this),0,1,1);
        albumTab=label("封面",16,INK,true);
        lyricTab=label("歌词",16,MUTED,true);
        albumTab.setGravity(Gravity.CENTER);
        lyricTab.setGravity(Gravity.CENTER);
        albumTab.setOnClickListener(v -> selectPlayerTab(false));
        lyricTab.setOnClickListener(v -> selectPlayerTab(true));
        add(bar,albumTab,64,48,0);
        add(bar,lyricTab,64,48,0);
        add(bar,new View(this),0,1,1);
        detailMenu=icon(R.drawable.more,"歌曲操作",v -> {
            if(service!=null && service.current()!=null) options(service.current());
        });
        add(bar,detailMenu,48,48,0);
        add(details,bar,FILL,landscape()?48:62,0);
        LinearLayout body=landscape()?row():column();
        add(details,body,FILL,0,1);
        FrameLayout stage=new FrameLayout(this);
        add(body,stage,landscape()?0:FILL,landscape()?FILL:0,1);
        cover=image(21);
        cover.setElevation(dp(12));
        cover.setContentDescription("显示歌词");
        cover.setOnClickListener(v -> selectPlayerTab(true));
        cover.setOnTouchListener(new PlayerGestures());
        stage.addView(cover,new FrameLayout.LayoutParams(0,0,Gravity.CENTER));
        stage.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            int side=Math.max(0,Math.min(r-l-dp(landscape()?28:58),b-t-dp(26)));
            if(side!=cover.getLayoutParams().width)
                cover.setLayoutParams(new FrameLayout.LayoutParams(side,side,Gravity.CENTER));
        });
        lines=new ListView(this);
        lines.setDivider(null);
        lines.setClipToPadding(false);
        lines.setVerticalFadingEdgeEnabled(true);
        lines.setFadingEdgeLength(dp(32));
        lines.setPadding(0,dp(32),0,dp(48));
        lines.setOnItemClickListener((p,v,i,id) -> {
            if(service!=null && displayedLyrics!=null && displayedLyrics.timed)
                service.seek((int)Math.min(Integer.MAX_VALUE,displayedLyrics.times.get(i)));
        });
        stage.addView(lines,new FrameLayout.LayoutParams(FILL,FILL));
        TextView link=label("关联LRC或文本歌词",16,INK,true);
        link.setGravity(Gravity.CENTER);
        buttonBg(link,0x16ffffff,25);
        link.setOnClickListener(v -> {
            if(service==null || service.current()==null) return;
            if(service.current().cloudId>0) { discover.openSong(service.current()); return; }
            lyricTrack=service.current().id;
            pick(LRC);
        });
        stage.addView(link,new FrameLayout.LayoutParams(dp(206),dp(52),Gravity.CENTER));
        lines.setEmptyView(link);
        lines.setAdapter(new BaseAdapter() {
            public int getCount(){return displayedLyrics==null?0:displayedLyrics.lines.size();}
            public String getItem(int i){return displayedLyrics.lines.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                TextView text=recycled==null?label("",20,MUTED,true):(TextView)recycled;
                text.setSingleLine(false);
                text.setGravity(Gravity.CENTER_VERTICAL);
                text.setText(getItem(i));
                boolean current = lastLine >= 0 && displayedLyrics.times.get(i).equals(displayedLyrics.times.get(lastLine));
                text.setTextColor(current ? INK : displayedLyrics.timed ? 0x92ffffff : INK);
                text.setTextSize(current ? 23 : 19);
                pad(text,28,12);
                return text;
            }
        });

        controls=column();
        controls.setGravity(Gravity.CENTER_VERTICAL);
        boolean wide=landscape();
        controls.setPadding(dp(wide?6:22),dp(wide?0:12),dp(22),dp(wide?6:28));
        add(body,controls,wide?0:FILL,wide?FILL:WRAP,wide?1.1f:0);
        LinearLayout meta=row();
        LinearLayout info=column();
        intro=label("",24,INK,true);
        sub=label("",15,0xffc7c1cc,false);
        add(info,intro,FILL,35,0);
        add(info,sub,FILL,25,0);
        add(meta,info,0,WRAP,1);
        favorite=icon(R.drawable.outline,"收藏",v -> {
            if(service!=null && service.current()!=null) service.setFavorite(service.current());
        });
        pad(favorite,10,10);
        add(meta,favorite,48,48,0);
        add(controls,meta,FILL,WRAP,0);
        margin(meta,6,0,0,wide?4:13);
        seek=new SeekBar(this);
        seek.setContentDescription("播放进度");
        seek.setPadding(dp(8),0,dp(8),0);
        seek.setProgressTintList(ColorStateList.valueOf(INK));
        seek.setProgressBackgroundTintList(ColorStateList.valueOf(0x4cffffff));
        seek.setThumbTintList(ColorStateList.valueOf(INK));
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
        add(controls,seek,FILL,40,0);
        LinearLayout timeline=row();
        pad(timeline,6,0);
        elapsed=label("0:00",12,MUTED,false);
        total=label("0:00",12,MUTED,false);
        add(timeline,elapsed,0,20,1);
        add(timeline,total,WRAP,20,0);
        add(controls,timeline,FILL,WRAP,0);
        margin(timeline,0,-6,0,wide?5:16);
        LinearLayout buttons=row();
        mode=icon(MODES[1],"播放模式",v -> {if(service!=null)service.cycleMode();});
        transport=icon(R.drawable.play,"播放",v -> toggle());
        transport.setColorFilter(0xff201a24);
        buttonBg(transport,INK,40);
        ImageButton prev=icon(R.drawable.previous,"上一首",v -> {if(service!=null) service.previous();});
        ImageButton next=icon(R.drawable.next,"下一首",v -> next());
        pad(prev,9,9);
        pad(next,9,9);
        add(buttons,mode,0,48,1);
        add(buttons,prev,0,54,1.22f);
        int size=wide?62:72;
        add(buttons,transport,size,size,0);
        add(buttons,next,0,54,1.22f);
        add(buttons,icon(R.drawable.queue,"播放队列",v -> upcoming()),0,48,1);
        add(controls,buttons,FILL,WRAP,0);
    }
    private void selectPlayerTab(boolean lyrics) {
        showLyrics=lyrics;
        albumTab.setSelected(!lyrics);
        lyricTab.setSelected(lyrics);
        albumTab.setTextColor(lyrics?MUTED:INK);
        lyricTab.setTextColor(lyrics?INK:MUTED);
        boolean available=displayedLyrics!=null && !displayedLyrics.lines.isEmpty();
        visible(cover,!lyrics);
        visible(lines,lyrics && available);
        visible(lines.getEmptyView(),lyrics && !available);
        lastLine=-2;
        updateTime();
    }
    private void render() {
        if(service==null || !service.ready()) return;
        if(!selected.isEmpty()) {
            service.add(new ArrayList<>(selected));
            selected.clear();
        }
        if(lyricUri!=null){service.importLyrics(lyricTrack,lyricUri);lyricUri=null;}
        filter();
        Track t=service.current();
        if(t==null){
            expanded=false;
            currentId=-1;
            currentArt=null;
            updateChrome();
            return;
        }
        title.setText(t.title);
        artist.setText(credit(t));
        intro.setText(t.title);
        sub.setText(credit(t)+(t.album.isEmpty()?"":"  ·  "+t.album));
        setHeart(favorite,t.favorite);
        visible(favorite,t.cloudId==0);
        detailMenu.setImageResource(t.cloudId==0?R.drawable.more:R.drawable.external);
        detailMenu.setContentDescription(t.cloudId==0?"歌曲操作":"在网易云音乐中打开");
        ((TextView)lines.getEmptyView()).setText(t.cloudId>0 ? "在网易云音乐查看歌词" : "关联LRC或文本歌词");
        boolean active=service.active();
        for(ImageButton button:new ImageButton[]{transport,miniPlay}){
            button.setImageResource(active?R.drawable.pause:R.drawable.play);
            button.setContentDescription(active?"暂停":"播放");
        }
        mode.setImageResource(MODES[service.mode()]);
        mode.setContentDescription(PlayerService.MODES[service.mode()]);
        if(t.id!=currentId || currentArt!=service.cover()) {
            currentId=t.id;
            currentArt=service.cover();
            artwork(thumb,t,currentArt);
            artwork(cover,t,currentArt);
            int tint=MusicArtwork.tone(t.title.hashCode());
            if(currentArt!=null){
                int r=0,g=0,b=0;
                for(int i=1;i<8;i++)for(int j=1;j<8;j++){
                    int px=currentArt.getPixel(i*currentArt.getWidth()/8,j*currentArt.getHeight()/8);
                    r+=Color.red(px);g+=Color.green(px);b+=Color.blue(px);
                }
                tint=Color.rgb(r/49,g/49,b/49);
            }
            mini.setBackground(rounded(MusicArtwork.blend(SOFT,tint,.25f),15));
            playerBackground = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{MusicArtwork.blend(BG,tint,.56f),MusicArtwork.blend(BG,tint,.27f),BG});
        }
        if(displayedLyrics!=service.lyrics()){
            displayedLyrics=service.lyrics();
            lastLine=-2;
            ((BaseAdapter)lines.getAdapter()).notifyDataSetChanged();
            lines.setSelection(0);
            selectPlayerTab(showLyrics);
        }
        updateChrome();
        updateTime();
    }
    private final Runnable tick = new Runnable() {
        public void run(){ updateTime(); handler.postDelayed(this,service!=null && service.active()?250:750); }
    };
    private void updateTime() {
        if(service==null || service.current()==null || dragging) return;
        int ms=service.position(),duration=service.duration();
        miniProgress.setMax(Math.max(1,duration));
        miniProgress.setProgress(ms);
        if(!expanded)return;
        seek.setMax(Math.max(1,duration));
        seek.setEnabled(duration>0);
        seek.setProgress(ms);
        elapsed.setText(time(ms));
        total.setText(time(duration));
        if(!showLyrics || displayedLyrics==null || !displayedLyrics.timed) return;
        int line=displayedLyrics.indexAt(ms);
        if(line!=lastLine){
            lastLine=line;
            lines.invalidateViews();
            if(line>=0) lines.smoothScrollToPositionFromTop(line,lines.getHeight()/3,260);
        }
    }
    private void pick(int request) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(request == MUSIC ? "audio/*" : "*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (request == MUSIC) {
            i.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        }
        try { startActivityForResult(i, request); }
        catch (ActivityNotFoundException e) {
            Toast.makeText(this, "此设备没有系统文件选择器", Toast.LENGTH_SHORT).show();
        }
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null) return;
        if (request == MUSIC) {
            if (data.getClipData() != null) {
                ClipData clip = data.getClipData();
                for (int i = 0; i < clip.getItemCount(); ++i) selected.add(clip.getItemAt(i).getUri());
            } else if (data.getData() != null) selected.add(data.getData());
            search.setText("");
            navigate(LIBRARY, TRACKS);
        } else if (request == LRC) lyricUri = data.getData();
        render();
    }
}
