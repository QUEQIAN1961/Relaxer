package io.github.queqian1961.relaxer;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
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
    private static final long[] FEEDS={0,CloudMusic.HOT,CloudMusic.RISING};
    private static final String[] NAMES={"新歌速递","热歌榜","飙升榜"};
    private final MainActivity a;
    private final ExecutorService requests=Executors.newFixedThreadPool(3);
    private final ExecutorService images=Executors.newFixedThreadPool(4);
    private final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(10*1024*1024) {
        protected int sizeOf(String key,Bitmap b){return b.getByteCount();}
    };
    private final Map<String,Set<ImageView>> waiting=new HashMap<>();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final LinearLayout header, cards, featured, tabs;
    private final TextView caption, status, section;
    private final ImageButton back, clear;
    private final EditText input;
    private final ListView list;
    private final SongAdapter adapter=new SongAdapter();
    private final boolean shortPage;
    private List<Track> songs=Collections.emptyList();
    private PlayerService player;
    private int revision, featuredRevision, selection, feed;
    private boolean started, closed, failed, active;
    private long collection, highlighted, loading;
    private String query="", collectionName="";

    DiscoverView(MainActivity context, Bundle state){
        super(context);
        a=context;
        setOrientation(VERTICAL);
        if(state!=null){
            feed=state.getInt("feed");
            query=state.getString("cloudQuery","");
            collection=state.getLong("cloudList");
            collectionName=state.getString("cloudName","");
        }
        header=a.row();
        header.setPadding(a.dp(18),0,a.dp(6),0);
        back=a.icon(R.drawable.back,"返回发现",v->back());
        a.add(header,back,48,48,0);
        a.margin(back,-14,0,0,0);
        caption=a.label("发现音乐",25,INK,true);
        boolean wide=a.landscape();
        shortPage=getResources().getConfiguration().screenHeightDp<(wide?360:600);
        boolean compact=wide && getResources().getConfiguration().screenWidthDp<660;
        a.add(header,caption,wide?WRAP:0,FILL,wide?0:1);
        TextView source=a.label("网易云音乐",13,RED,true);
        source.setGravity(Gravity.CENTER);
        source.setBackground(a.rounded(0xff39232f,16));
        a.add(this,header,FILL,wide?56:62,0);

        LinearLayout search=a.row();
        search.setBackground(a.rounded(SOFT,15));
        search.setPadding(a.dp(15),0,0,0);
        input=new EditText(a);
        input.setBackground(null);
        input.setSingleLine();
        input.setTextSize(15);
        input.setTextColor(INK);
        input.setHintTextColor(MUTED);
        input.setHint(compact?"搜索网易云音乐":"在线搜索歌曲或歌手");
        input.setText(query);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.setOnEditorActionListener((v,id,event)->{
            if(event==null || event.getAction()==KeyEvent.ACTION_DOWN) submit();
            return true;
        });
        a.add(search,input,0,FILL,1);
        clear=a.icon(R.drawable.close,"清空在线搜索",v->{input.setText("");if(!query.isEmpty())back();});
        clear.setVisibility(query.isEmpty()?GONE:VISIBLE);
        input.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int i,int n,int m){}
            public void onTextChanged(CharSequence s,int i,int n,int m){}
            public void afterTextChanged(android.text.Editable text){
                clear.setVisibility(text.length()==0?GONE:VISIBLE);
            }
        });
        a.add(search,clear,44,48,0);
        a.add(search,a.icon(R.drawable.search,"搜索网易云音乐",v->submit()),48,48,0);
        if(wide) {
            a.add(header,search,0,48,1);
            a.margin(search,14,0,compact?0:12,0);
        } else {
            a.add(this,search,FILL,48,0);
            a.margin(search,17,4,17,6);
        }
        if(!compact)a.add(header,source,92,31,0);
        a.add(header,a.icon(R.drawable.refresh,"刷新发现",v->reload(true)),48,48,0);

        list=new ListView(a);
        list.setDivider(null);
        list.setVerticalScrollBarEnabled(false);
        LinearLayout top=a.column();
        featured=a.column();
        TextView title=a.label("推荐歌单",19,INK,true);
        a.add(featured,title,FILL,shortPage?28:wide?36:48,0);
        a.margin(title,18,0,0,0);
        HorizontalScrollView rail=new HorizontalScrollView(a);
        rail.setHorizontalScrollBarEnabled(false);
        cards=a.row();
        cards.setPadding(a.dp(18),0,a.dp(6),0);
        rail.addView(cards);
        a.add(featured,rail,FILL,WRAP,0);
        a.add(top,featured,FILL,WRAP,0);
        tabs=a.row();
        for(int i=0;i<NAMES.length;i++){
            final int key=i;
            TextView tab=a.label(NAMES[i],16,MUTED,true);
            tab.setGravity(Gravity.CENTER);
            tab.setOnClickListener(v->{feed=key; reload(false);});
            a.add(tabs,tab,0,46,1);
        }
        a.add(top,tabs,FILL,46,0);
        a.margin(tabs,16,shortPage?4:10,16,8);
        section=a.label("",17,INK,true);
        a.add(top,section,FILL,48,0);
        a.margin(section,18,0,18,0);
        status=a.label("",14,MUTED,false);
        status.setGravity(Gravity.CENTER);
        status.setOnClickListener(v->{if(failed)reload(true);});
        a.add(top,status,FILL,64,0);
        list.addHeaderView(top,null,false);
        list.setAdapter(adapter);
        list.setOnItemClickListener((p,v,i,id)->{
            int index=i-list.getHeaderViewsCount();
            if(index>=0 && index<songs.size()) play(songs.get(index));
        });
        a.add(this,list,FILL,0,1);
        featured.setVisibility(GONE);
    }

    void save(Bundle state){
        state.putInt("feed",feed);
        state.putString("cloudQuery",query);
        state.putLong("cloudList",collection);
        state.putString("cloudName",collectionName);
    }
    void setKeyboard(boolean visible){
        header.setVisibility(visible && !a.landscape()?GONE:VISIBLE);
    }
    void display(boolean show, PlayerService service){
        active=show;
        player=service;
        setVisibility(show?VISIBLE:GONE);
        if(!show){cancelSelection();return;}
        if(!started){started=true; reload(true);}
        long current=service==null || service.current()==null ? 0 : service.current().id;
        if(highlighted!=current){highlighted=current;adapter.notifyDataSetChanged();}
    }
    private void submit(){
        String text=input.getText().toString().trim();
        if(text.isEmpty()){if(!back()) input.requestFocus();return;}
        query=text;
        collection=0;
        reload(false);
    }
    boolean back(){
        if(query.isEmpty() && collection==0) return false;
        input.setText("");
        query="";
        collection=0;
        reload(cards.getChildCount()==0);
        return true;
    }
    private void reload(boolean refresh){
        a.dismissKeyboard();
        cancelSelection();
        int generation=++revision;
        boolean landing=collection==0 && query.isEmpty();
        back.setVisibility(landing?GONE:VISIBLE);
        caption.setText(landing?"发现音乐":collection>0?"歌单":"在线搜索");
        section.setText(collection>0?collectionName:query);
        section.setVisibility(landing?GONE:VISIBLE);
        tabs.setVisibility(landing?VISIBLE:GONE);
        for(int i=0;i<tabs.getChildCount();i++){
            TextView t=(TextView)tabs.getChildAt(i);
            t.setTextColor(i==feed?RED:MUTED);
            t.setSelected(i==feed);
            a.buttonBg(t,i==feed?0xff39232f:0,14);
        }
        featured.setVisibility(landing && cards.getChildCount()>0?VISIBLE:GONE);
        if(landing && refresh) loadPlaylists();
        songs=Collections.emptyList();
        adapter.notifyDataSetChanged();
        list.setSelection(0);
        failed=false;
        status.setText("正在加载音乐…");
        status.setVisibility(VISIBLE);
        final String text=query;
        final long id=landing?FEEDS[feed]:collection;
        requests.execute(()->{
            try {
                List<Track> result=CloudMusic.songs(id,text);
                main.post(()->{
                    if(closed || generation!=revision)return;
                    songs=result;
                    status.setText("没有找到歌曲，试试其他关键词");
                    status.setVisibility(songs.isEmpty()?VISIBLE:GONE);
                    adapter.notifyDataSetChanged();
                });
            } catch(Exception error){
                main.post(()->{
                    if(closed || generation!=revision)return;
                    failed=true;
                    status.setText("暂时无法获取歌曲，点此重试");
                });
            }
        });
    }
    private void loadPlaylists(){
        int generation=++featuredRevision;
        requests.execute(()->{
            try {
                List<CloudMusic.Playlist> result=CloudMusic.featured();
                main.post(()->{
                    if(closed || generation!=featuredRevision)return;
                    cards.removeAllViews();
                    for(CloudMusic.Playlist p:result){
                        LinearLayout card=a.column();
                        ImageView art=a.image(14);
                        artwork(art,p.cover,p.name);
                        int width=shortPage?88:a.landscape()?94:114;
                        a.add(card,art,width,a.landscape()?(shortPage?60:76):width,0);
                        TextView name=a.label(p.name,13,INK,false);
                        name.setSingleLine(false);
                        name.setMaxLines(a.landscape()?1:2);
                        name.setGravity(Gravity.TOP);
                        a.add(card,name,width,a.landscape()?21:40,0);
                        a.margin(name,0,shortPage?4:7,0,0);
                        card.setOnClickListener(v->{
                            input.setText("");
                            query="";
                            collection=p.id;
                            collectionName=p.name;
                            reload(false);
                        });
                        a.add(cards,card,width,WRAP,0);
                        a.margin(card,0,0,12,0);
                    }
                    featured.setVisibility(collection==0 && query.isEmpty() && !result.isEmpty()?VISIBLE:GONE);
                });
            } catch(Exception ignored){ /* Songs and search work independently. */ }
        });
    }

    void artwork(ImageView view,String url,String seed){
        String key=url.isEmpty()?seed:url;
        if(!Objects.equals(view.getTag(),key)){
            view.setTag(key);
            view.setImageDrawable(new MusicArtwork(MusicArtwork.COVER,seed.hashCode()));
        }
        if(url.isEmpty() || closed)return;
        Bitmap image=cache.get(url);
        if(image!=null){view.setImageBitmap(image);return;}
        Set<ImageView> targets=waiting.get(url);
        if(targets!=null){targets.add(view);return;}
        Set<ImageView> pending=new HashSet<>();
        pending.add(view);
        waiting.put(url,pending);
        images.execute(()->{
            Bitmap loaded=CloudMusic.image(url,256);
            main.post(()->{
                waiting.remove(url);
                if(closed || loaded==null)return;
                cache.put(url,loaded);
                for(ImageView target:pending) if(Objects.equals(target.getTag(),key))
                    target.setImageBitmap(loaded);
            });
        });
    }
    private void play(Track song){
        if(player==null || !player.ready() || loading==song.id)return;
        a.dismissKeyboard();
        int request=++selection;
        loading=song.id;
        adapter.notifyDataSetChanged();
        List<Track> current=songs;
        requests.execute(()->{
            try{
                Map<Long,String> urls=CloudMusic.streams(current);
                main.post(()->{
                    if(closed || request!=selection || !active || player==null)return;
                    cancelSelection();
                    if(urls.containsKey(song.cloudId)) player.playOnline(current,urls,song);
                    else new AlertDialog.Builder(a).setTitle(song.title)
                            .setMessage("网易云音乐暂未提供这首歌的公开完整音源。可前往平台查看。")
                            .setNegativeButton("取消",null)
                            .setPositiveButton("打开网易云音乐",(d,i)->openSong(song)).show();
                });
            }catch(Exception unavailable){
                main.post(()->{
                    if(closed || request!=selection)return;
                    cancelSelection();
                    Toast.makeText(a,"无法连接在线音源，请稍后重试",Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    void cancelSelection(){
        if(loading==0)return;
        ++selection;
        loading=0;
        adapter.notifyDataSetChanged();
    }
    void openSong(Track song){
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://music.163.com/song?id="+song.cloudId)));
        }catch(ActivityNotFoundException e){
            Toast.makeText(a,"未找到可以打开链接的应用",Toast.LENGTH_SHORT).show();
        }
    }
    void close(){
        closed=true;
        requests.shutdownNow();
        images.shutdownNow();
        waiting.clear();
        cache.evictAll();
    }
    private final class SongRow extends LinearLayout {
        final ImageView art=a.image(9);
        final TextView name=a.label("",16,INK,true), by=a.label("",13,MUTED,false);
        final ImageButton external=a.icon(R.drawable.external,"在网易云音乐中打开",v->openSong((Track)v.getTag()));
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
            external.setColorFilter(MUTED);
            external.setFocusable(false);
            a.add(this,external,48,48,0);
        }
        void bind(Track song){
            artwork(art,song.artworkUrl,song.title);
            name.setText(song.title);
            name.setTextColor(song.id==highlighted?RED:INK);
            by.setText(song.id==loading?"正在连接音源…":song.artist+(song.album.isEmpty()?"":" · "+song.album));
            external.setTag(song);
        }
    }
    private final class SongAdapter extends BaseAdapter {
        public int getCount(){return songs.size();}
        public Track getItem(int i){return songs.get(i);}
        public long getItemId(int i){return getItem(i).id;}
        public View getView(int i,View recycled,ViewGroup parent){
            SongRow row=recycled instanceof SongRow?(SongRow)recycled:new SongRow();
            row.bind(getItem(i));
            return row;
        }
    }
}
