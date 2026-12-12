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
    private static final int BG = 0xff191a1f, BAR = 0xff222329, SOFT = 0xff2b2c34;
    private static final int INK = 0xfff4f3f8, MUTED = 0xffa6a8b8, RED = 0xffe54965;
    private static final int[] MODES = {R.drawable.seq, R.drawable.repeat, R.drawable.one, R.drawable.shuffle};
    private final List<Track> rows = new ArrayList<>();
    private final List<Uri> selected = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService art = Executors.newSingleThreadExecutor();
    private final LruCache<Long, Bitmap> thumbnails = new LruCache<>(64);
    private final Set<Long> requested = new HashSet<>();
    private final TextView[] tabs = new TextView[3];
    private final TrackAdapter adapter = new TrackAdapter();
    private PlayerService service;
    private boolean bound, dragging, expanded, showLyrics;
    private long lyricTrack;
    private Uri lyricUri;
    private int tab, lastLine = -2;
    private Lyrics displayedLyrics;
    private LinearLayout root, library, details, player, empty;
    private ListView songs, lines;
    private ImageButton favorite, transport, mode;
    private ImageView cover, thumb;
    private TextView counter, title, artist, elapsed, total, intro, sub, lyricButton, emptyTitle, emptyText;
    private EditText search;
    private SeekBar seek;
    private View addFirst;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        if (state != null) {
            tab = state.getInt("tab");
            expanded = state.getBoolean("expanded");
            showLyrics = state.getBoolean("lyrics");
            lyricTrack = state.getLong("lyricTrack");
        }
        root = column();
        root.setBackgroundColor(BG);
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets b = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
                v.setPadding(b.left, b.top, b.right, b.bottom);
                return insets;
            });
        }
        buildLibrary();
        buildDetails();
        buildPlayer();
        updatePages();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("tab", tab);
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
        handler.removeCallbacks(tick);
        if (service != null) { service.listen(null); service.save(false); }
        if (bound) unbindService(connection);
        bound = false;
        service = null;
        super.onStop();
    }
    @Override protected void onDestroy() { art.shutdownNow(); super.onDestroy(); }
    @Override public void onBackPressed() {
        if (expanded) { expanded = false; updatePages(); }
        else if (search.getVisibility() == View.VISIBLE) toggleSearch();
        else super.onBackPressed();
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    private void add(LinearLayout p, View v, int w, int h, float weight) {
        p.addView(v, new LinearLayout.LayoutParams(w > 0 ? dp(w) : w, h > 0 ? dp(h) : h, weight));
    }
    private void pad(View v, int x, int y) { v.setPadding(dp(x), dp(y), dp(x), dp(y)); }
    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }
    private void buttonBg(View v, int color, int radius) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30ffffff), rounded(color, radius),
                rounded(Color.WHITE, radius)));
    }
    private TextView label(String s, int size, int color, boolean bold) {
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
    private ImageButton icon(int res, String desc, View.OnClickListener cb) {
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
    private ImageView image(int radius) {
        ImageView v = new ImageView(this);
        v.setScaleType(ImageView.ScaleType.CENTER_CROP);
        v.setBackground(rounded(SOFT, radius));
        v.setClipToOutline(true);
        return v;
    }
    private void artwork(ImageView v, Track t, Bitmap bitmap, boolean large) {
        if (bitmap != null) {
            v.clearColorFilter();
            pad(v, 0, 0);
            v.setImageBitmap(bitmap);
        } else {
            v.setImageResource(R.drawable.note);
            v.setColorFilter(0xccffffff);
            int inset = large ? v.getWidth() / 4 : dp(11);
            v.setPadding(inset, inset, inset, inset);
        }
        int[][] colors = {{0xff687da0,0xff444062},{0xff457782,0xff283e5b},
                {0xffac6774,0xff6a3c58},{0xff625f99,0xff343655},{0xffb0855a,0xff733850}};
        int i = t == null ? 0 : Math.floorMod(t.title.hashCode(), colors.length);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors[i]);
        g.setCornerRadius(dp(large ? 20 : 9));
        v.setBackground(g);
    }

    private void buildLibrary() {
        library = column();
        add(root, library, FILL, 0, 1);
        LinearLayout header = row();
        header.setPadding(dp(20), dp(10), dp(8), 0);
        add(header, label("本地音乐", 27, INK, true), 0, 52, 1);
        add(header, icon(R.drawable.search, "搜索歌曲", v -> toggleSearch()), 48, 48, 0);
        ImageButton plus = icon(R.drawable.add, "导入音乐", v -> pick(MUSIC));
        plus.setColorFilter(RED);
        pad(plus, 9, 9);
        add(header, plus, 48, 48, 0);
        add(library, header, FILL, WRAP, 0);
        search = new EditText(this);
        search.setHint("搜索歌曲、歌手或专辑");
        search.setTextSize(15);
        search.setSingleLine();
        search.setTextColor(INK);
        search.setHintTextColor(MUTED);
        search.setVisibility(View.GONE);
        search.setBackground(rounded(SOFT, 12));
        pad(search, 16, 0);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { filter(); }
        });
        add(library, search, FILL, 46, 0);
        ((LinearLayout.LayoutParams)search.getLayoutParams()).setMargins(dp(18), dp(8), dp(18), 0);
        LinearLayout filters = row();
        pad(filters, 16, 12);
        String[] names = {"全部", "我喜欢", "最近播放"};
        for (int i = 0; i < names.length; i++) {
            int key = i;
            TextView button = label(names[i], 14, INK, true);
            button.setGravity(Gravity.CENTER);
            button.setOnClickListener(v -> { tab = key; filter(); songs.setSelection(0); });
            tabs[i] = button;
            add(filters, button, 0, 40, 1);
        }
        add(library, filters, FILL, WRAP, 0);
        counter = label("", 13, MUTED, false);
        pad(counter, 20, 0);
        add(library, counter, FILL, 32, 0);
        songs = new ListView(this);
        songs.setDivider(null);
        songs.setAdapter(adapter);
        songs.setOnItemClickListener((p,v,index,id) -> playRow(index));
        songs.setOnItemLongClickListener((p,v,index,id) -> { options(rows.get(index)); return true; });
        add(library, songs, FILL, 0, 1);
        empty = column();
        empty.setGravity(Gravity.CENTER);
        ImageView logo = image(16);
        logo.setImageResource(R.drawable.relaxer);
        logo.setBackground(null);
        add(empty, logo, 78, 78, 0);
        emptyTitle = label("Relaxer", 23, INK, true);
        emptyTitle.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        add(empty, emptyTitle, FILL, 52, 0);
        emptyText = label("", 14, MUTED, false);
        emptyText.setGravity(Gravity.CENTER);
        add(empty, emptyText, FILL, 44, 0);
        TextView first = label("导入本地音乐", 16, Color.WHITE, true);
        first.setGravity(Gravity.CENTER);
        buttonBg(first, RED, 14);
        first.setOnClickListener(v -> pick(MUSIC));
        addFirst = first;
        add(empty, first, 184, 50, 0);
        ((LinearLayout.LayoutParams)first.getLayoutParams()).topMargin = dp(14);
        add(library, empty, FILL, 0, 1);
        songs.setEmptyView(empty);
    }
    private void toggleSearch() {
        boolean show = search.getVisibility() != View.VISIBLE;
        search.setVisibility(show ? View.VISIBLE : View.GONE);
        filter();
        InputMethodManager ime = getSystemService(InputMethodManager.class);
        if (show) { search.requestFocus(); ime.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT); }
        else { search.setText(""); ime.hideSoftInputFromWindow(root.getWindowToken(), 0); }
    }
    private void filter() {
        if (service == null || !service.ready()) return;
        String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        rows.clear();
        long ms = 0;
        for (Track t : service.library()) {
            if (tab == 1 && !t.favorite || tab == 2 && t.lastPlayed == 0) continue;
            if (!q.isEmpty() && !(t.title + " " + t.artist + " " + t.album).toLowerCase(Locale.ROOT).contains(q))
                continue;
            rows.add(t);
            ms += t.duration;
        }
        if (tab == 2) rows.sort((a,b) -> Long.compare(b.lastPlayed, a.lastPlayed));
        for (int i = 0; i < 3; ++i) {
            buttonBg(tabs[i], i == tab ? RED : Color.TRANSPARENT, 12);
            tabs[i].setTextColor(i == tab ? Color.WHITE : MUTED);
        }
        counter.setVisibility(rows.isEmpty() ? View.GONE : View.VISIBLE);
        counter.setText(rows.size() + " 首   ·   " + time(ms));
        boolean first = service.library().isEmpty();
        boolean welcome = first && search.getVisibility() == View.GONE;
        empty.getChildAt(0).setVisibility(welcome ? View.VISIBLE : View.GONE);
        empty.setPadding(0, 0, 0, welcome ? dp(52) : 0);
        emptyTitle.setText(first ? "Relaxer" : !q.isEmpty() ? "没有找到歌曲" :
                tab == 1 ? "还没有收藏" : "还没有播放记录");
        emptyText.setText(first ? "选取手机中的音频文件，开始听歌" : !q.isEmpty() ?
                "换个关键词试试" : tab == 1 ? "轻点歌曲旁的爱心来收藏" : "听过的歌曲会显示在这里");
        addFirst.setVisibility(welcome ? View.VISIBLE : View.GONE);
        adapter.notifyDataSetChanged();
    }
    private void playRow(int index) {
        if (service == null || index >= rows.size()) return;
        List<Long> ids = new ArrayList<>();
        for (Track track : rows) ids.add(track.id);
        service.play(ids, rows.get(index).id);
    }
    private void options(Track t) {
        new AlertDialog.Builder(this).setTitle(t.title).setItems(
                new String[]{"下一首播放", "加入队尾", "关联歌词文件", "从资料库移除"}, (d,i) -> {
                    if (service == null) return;
                    if (i < 2) service.enqueue(t.id, i == 0);
                    if (i == 2) { lyricTrack = t.id; pick(LRC); }
                    if (i == 3) new AlertDialog.Builder(this).setTitle("移除《" + t.title + "》？")
                        .setMessage("保留手机中的原文件，移除收藏、播放记录和已关联的歌词。")
                        .setNegativeButton("取消", null).setPositiveButton("移除", (a,b) -> {
                            if (service != null) service.remove(t.id);
                        }).show();
                }).show();
    }

    private final class SongRow extends LinearLayout {
        final ImageView artView = image(9);
        final TextView name = label("", 16, INK, true), by = label("", 13, MUTED, false);
        final ImageButton like = icon(R.drawable.outline, "收藏", v -> {
            if (service != null) service.setFavorite((Track)v.getTag());
        });
        final ImageButton menu = icon(R.drawable.more, "歌曲操作", v -> options((Track)v.getTag()));
        SongRow() {
            super(MainActivity.this);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(18), dp(9), dp(6), dp(9));
            add(this, artView, 48, 48, 0);
            LinearLayout col = column();
            pad(col, 12, 0);
            add(col, name, FILL, 25, 0);
            add(col, by, FILL, 21, 0);
            add(this, col, 0, WRAP, 1);
            like.setFocusable(false);
            menu.setFocusable(false);
            add(this, like, 46, 48, 0);
            add(this, menu, 44, 48, 0);
        }
        void bind(Track t) {
            name.setText(t.title);
            name.setTextColor(service != null && service.current() != null && service.current().id == t.id ? RED : INK);
            by.setText(credit(t) + "  ·  " + time(t.duration));
            menu.setTag(t);
            like.setTag(t);
            setHeart(like, t.favorite);
            Bitmap cached = thumbnails.get(t.id);
            artwork(artView, t, cached, false);
            if (cached == null && requested.add(t.id) && !art.isShutdown()) art.execute(() -> {
                Bitmap b = MusicLibrary.cover(getApplicationContext(), t.uri, 180);
                if (b != null) handler.post(() -> {
                    if (isDestroyed()) return;
                    thumbnails.put(t.id, b);
                    requested.remove(t.id);
                    if (menu.getTag() == t) artwork(artView, t, b, false);
                    else adapter.notifyDataSetChanged();
                });
            });
        }
    }
    private final class TrackAdapter extends BaseAdapter {
        public int getCount() { return rows.size(); }
        public Track getItem(int i) { return rows.get(i); }
        public long getItemId(int i) { return rows.get(i).id; }
        public View getView(int i, View recycled, ViewGroup parent) {
            SongRow view = recycled == null ? new SongRow() : (SongRow)recycled;
            view.bind(getItem(i));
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

    private void buildDetails() {
        details = column();
        add(root, details, FILL, 0, 1);
        LinearLayout header = row();
        pad(header, 8, 6);
        add(header, icon(R.drawable.down, "返回资料库", v -> { expanded = false; updatePages(); }), 48, 48, 0);
        TextView caption = label("正在播放", 16, INK, true);
        caption.setGravity(Gravity.CENTER);
        add(header, caption, 0, 48, 1);
        add(header, icon(R.drawable.more, "歌曲操作", v -> {
            if (service != null && service.current() != null) options(service.current());
        }), 48, 48, 0);
        add(details, header, FILL, WRAP, 0);
        FrameLayout stage = new FrameLayout(this);
        add(details, stage, FILL, 0, 1);
        cover = image(20);
        cover.setContentDescription("显示歌词");
        cover.setOnClickListener(v -> { showLyrics = true; updatePages(); });
        stage.addView(cover, new FrameLayout.LayoutParams(0, 0, Gravity.CENTER));
        stage.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            int side = Math.max(0, Math.min(r - l - dp(64), b - t - dp(16)));
            if (side != cover.getLayoutParams().width) {
                cover.setLayoutParams(new FrameLayout.LayoutParams(side, side, Gravity.CENTER));
                int inset = service != null && service.cover() != null ? 0 : side / 4;
                cover.setPadding(inset, inset, inset, inset);
            }
        });
        lines = new ListView(this);
        lines.setDivider(null);
        lines.setClipToPadding(false);
        lines.setPadding(0, dp(32), 0, dp(48));
        lines.setOnItemClickListener((p,v,i,id) -> {
            if (service != null && displayedLyrics != null && displayedLyrics.timed)
                service.seek((int)Math.min(Integer.MAX_VALUE, displayedLyrics.times.get(i)));
        });
        stage.addView(lines, new FrameLayout.LayoutParams(FILL, FILL));
        TextView link = label("关联LRC或文本歌词", 16, INK, true);
        link.setGravity(Gravity.CENTER);
        buttonBg(link, SOFT, 14);
        link.setOnClickListener(v -> {
            if (service == null || service.current() == null) return;
            lyricTrack = service.current().id;
            pick(LRC);
        });
        stage.addView(link, new FrameLayout.LayoutParams(dp(212), dp(52), Gravity.CENTER));
        lines.setEmptyView(link);
        intro = label("", 23, INK, true);
        sub = label("", 15, MUTED, false);
        intro.setGravity(Gravity.CENTER);
        sub.setGravity(Gravity.CENTER);
        pad(intro, 22, 0);
        pad(sub, 22, 0);
        add(details, intro, FILL, 36, 0);
        add(details, sub, FILL, 26, 0);
        lyricButton = label("歌词", 14, RED, true);
        lyricButton.setGravity(Gravity.CENTER);
        lyricButton.setOnClickListener(v -> { showLyrics = !showLyrics; updatePages(); });
        add(details, lyricButton, FILL, 42, 0);
    }
    private void buildPlayer() {
        player = column();
        player.setBackgroundColor(BAR);
        player.setPadding(dp(8), dp(6), dp(8), dp(10));
        add(root, player, FILL, WRAP, 0);
        LinearLayout top = row();
        top.setPadding(dp(9), dp(5), dp(5), 0);
        thumb = image(9);
        add(top, thumb, 48, 48, 0);
        LinearLayout text = column();
        pad(text, 14, 0);
        title = label("", 17, INK, true);
        artist = label("", 13, MUTED, false);
        add(text, title, FILL, 26, 0);
        add(text, artist, FILL, 22, 0);
        add(top, text, 0, WRAP, 1);
        top.setOnClickListener(v -> { expanded = true; updatePages(); });
        add(top, icon(R.drawable.down, "展开播放器", v -> { expanded = true; updatePages(); }), 46, 46, 0);
        top.getChildAt(2).setRotation(180);
        add(player, top, FILL, WRAP, 0);
        LinearLayout timeline = row();
        elapsed = label("0:00", 12, MUTED, false);
        total = label("0:00", 12, MUTED, false);
        pad(elapsed, 10, 0);
        pad(total, 10, 0);
        add(timeline, elapsed, WRAP, 36, 0);
        seek = new SeekBar(this);
        seek.setContentDescription("播放进度");
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar s) { dragging = true; }
            public void onStopTrackingTouch(SeekBar s) {
                if (service != null) service.seek(s.getProgress());
                dragging = false;
            }
            public void onProgressChanged(SeekBar s, int value, boolean user) {
                if (user) elapsed.setText(time(value));
            }
        });
        add(timeline, seek, 0, 40, 1);
        add(timeline, total, WRAP, 36, 0);
        add(player, timeline, FILL, WRAP, 0);
        LinearLayout buttons = row();
        mode = icon(MODES[1], "播放模式", v -> { if (service != null) service.cycleMode(); });
        favorite = icon(R.drawable.outline, "收藏", v -> {
            if (service != null && service.current() != null) service.setFavorite(service.current());
        });
        transport = icon(R.drawable.play, "播放", v -> { if (service != null) service.toggle(); });
        buttonBg(transport, RED, 32);
        add(buttons, mode, 0, 48, 1);
        add(buttons, icon(R.drawable.previous, "上一首", v -> { if (service != null) service.previous(); }), 0, 54, 1);
        add(buttons, transport, 56, 56, 0);
        add(buttons, icon(R.drawable.next, "下一首", v -> { if (service != null) service.advance(true); }), 0, 54, 1);
        add(buttons, favorite, 0, 46, 1);
        add(buttons, icon(R.drawable.queue, "接下来播放", v -> upcoming()), 0, 46, 1);
        add(player, buttons, FILL, WRAP, 0);
    }
    private void upcoming() {
        if (service == null) return;
        List<Track> list = service.upcoming();
        if (list.isEmpty()) { service.message("没有待播歌曲"); return; }
        long current = service.current().id;
        String[] labels = new String[list.size()];
        for (int i = 0; i < list.size(); i++) labels[i] = (i+1) + "    " + list.get(i).title;
        new AlertDialog.Builder(this).setTitle("接下来播放").setItems(labels, (d,i) -> {
            if (service == null) return;
            List<Track> now = service.upcoming();
            if (service.current() != null && service.current().id == current && i < now.size()
                    && now.get(i).id == list.get(i).id) service.jump(i);
            else service.message("队列有变化，请重新选择");
        }).show();
    }
    private void updatePages() {
        library.setVisibility(expanded ? View.GONE : View.VISIBLE);
        details.setVisibility(expanded ? View.VISIBLE : View.GONE);
        player.getChildAt(0).setVisibility(expanded ? View.GONE : View.VISIBLE);
        player.setBackgroundColor(expanded ? BG : BAR);
        cover.setVisibility(showLyrics ? View.GONE : View.VISIBLE);
        lyricButton.setText(showLyrics ? "查看封面" : "查看歌词");
        lines.setVisibility(showLyrics && displayedLyrics != null && !displayedLyrics.lines.isEmpty()
                ? View.VISIBLE : View.GONE);
        lines.getEmptyView().setVisibility(showLyrics && (displayedLyrics == null || displayedLyrics.lines.isEmpty())
                ? View.VISIBLE : View.GONE);
        lastLine = -2;
        updateTime();
    }
    private void render() {
        if (service == null || !service.ready()) return;
        if (!selected.isEmpty()) {
            service.add(new ArrayList<>(selected));
            selected.clear();
        }
        if (lyricUri != null) { service.importLyrics(lyricTrack, lyricUri); lyricUri = null; }
        filter();
        Track t = service.current();
        player.setVisibility(t == null ? View.GONE : View.VISIBLE);
        if (t == null) { expanded = false; updatePages(); return; }
        intro.setText(t.title);
        title.setText(t.title);
        sub.setText(credit(t) + (t.album.isEmpty() ? "" : "  ·  " + t.album));
        artist.setText(credit(t));
        setHeart(favorite, t.favorite);
        boolean active = service.active();
        transport.setImageResource(active ? R.drawable.pause : R.drawable.play);
        transport.setContentDescription(active ? "暂停" : "播放");
        mode.setImageResource(MODES[service.mode()]);
        mode.setContentDescription(PlayerService.MODES[service.mode()]);
        artwork(thumb, t, service.cover(), false);
        artwork(cover, t, service.cover(), true);
        if (displayedLyrics != service.lyrics()) {
            displayedLyrics = service.lyrics();
            lines.setAdapter(new BaseAdapter() {
                public int getCount() { return displayedLyrics.lines.size(); }
                public String getItem(int i) { return displayedLyrics.lines.get(i); }
                public long getItemId(int i) { return i; }
                public View getView(int i, View recycled, ViewGroup parent) {
                    TextView text = recycled == null ? label("", 19, MUTED, true) : (TextView)recycled;
                    text.setSingleLine(false);
                    text.setGravity(Gravity.CENTER);
                    text.setText(getItem(i));
                    text.setTextColor(i == lastLine ? RED : displayedLyrics.timed ? MUTED : INK);
                    pad(text, 20, 13);
                    return text;
                }
            });
            updatePages();
        }
        updateTime();
    }
    private final Runnable tick = new Runnable() {
        public void run() { updateTime(); handler.postDelayed(this, 250); }
    };
    private void updateTime() {
        if (service == null || service.current() == null || dragging) return;
        int ms = service.position(), duration = service.duration();
        seek.setMax(Math.max(1, duration));
        seek.setEnabled(duration > 0);
        seek.setProgress(ms);
        total.setText(time(duration));
        elapsed.setText(time(ms));
        if (!expanded || !showLyrics || displayedLyrics == null || !displayedLyrics.timed) return;
        int line = displayedLyrics.indexAt(ms);
        if (line != lastLine) {
            lastLine = line;
            lines.invalidateViews();
            if (line >= 0) lines.smoothScrollToPositionFromTop(line, lines.getHeight() / 3, 260);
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
            tab = 0;
            if (search.getVisibility() == View.VISIBLE) toggleSearch();
        } else if (request == LRC) lyricUri = data.getData();
        render();
    }
}
