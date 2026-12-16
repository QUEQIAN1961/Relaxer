package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;
import android.app.Dialog;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import static io.github.queqian1961.relaxer.MainActivity.*;

/** Index, creation and membership editor for local playlists. Song details reuse the library. */
final class PlaylistView extends ListView {
    private static final int FILL=-1, WRAP=-2;
    private final MainActivity a;
    final ProfileCard profileEntry;
    private final TextView likedCount,heading,libraryCount,recent;
    private final List<Playlist> items=new ArrayList<>();
    private final List<CloudMusic.Playlist> bookmarks=new ArrayList<>();
    private final SharedPreferences saved;
    private final BaseAdapter adapter;
    long selected=Playlist.NONE;
    boolean fromHome,fromKugou;
    Playlist current;

    PlaylistView(MainActivity owner,Bundle state){
        super(owner);a=owner;
        saved=a.getSharedPreferences("catalog",0);
        try{
            JSONArray lists=new JSONArray(saved.getString("bookmarks","[]"));
            for(int i=0;i<lists.length();i++){
                CloudMusic.Playlist entry=new CloudMusic.Playlist(lists.getJSONObject(i));
                if(entry.id>0 && !entry.name.isEmpty())bookmarks.add(entry);
            }
        }catch(JSONException ignored){ /* Ignore invalid cache data. */ }
        if(state!=null){
            selected=state.getLong("selectedPlaylist",Playlist.NONE);
            fromHome=state.getBoolean("listFromHome");fromKugou=state.getBoolean("listFromKugou");
        }
        setDivider(null);setVerticalScrollBarEnabled(false);a.listFeedback(this);
        LinearLayout top=a.column();
        profileEntry=new ProfileCard(a,false);
        a.add(top,profileEntry,FILL,WRAP,0);a.margin(profileEntry,16,5,16,8);
        LinearLayout shortcuts=a.row();
        a.pad(shortcuts,16,0);
        libraryCount=shortcut(shortcuts,"本地",R.drawable.library,a::openLibrary);
        recent=shortcut(shortcuts,"最近",R.drawable.history,a::showHistory);
        likedCount=shortcut(shortcuts,"我喜欢",R.drawable.heart,()->a.openList(Playlist.FAVORITES,false));
        a.add(top,shortcuts,FILL,WRAP,0);a.margin(shortcuts,0,5,0,8);
        LinearLayout actions=a.row();a.pad(actions,17,0);
        heading=a.label("我的歌单",18,INK,true);
        a.add(actions,heading,0,52,1);
        TextView create=a.label("＋ 新建歌单",14,ACCENT,true);
        a.buttonBg(create,CLEAR,18);a.pad(create,6,0);
        create.setOnClickListener(v->name(null,null));
        a.add(actions,create,WRAP,48,0);a.add(top,actions,FILL,56,0);
        addHeaderView(top,null,false);
        adapter=new BaseAdapter(){
            public int getCount(){return Math.max(1,items.size()+bookmarks.size());}
            public int getItemViewType(int i){return i<items.size()?0:bookmarks.isEmpty()?2:1;}
            public int getViewTypeCount(){return 3;}
            public Object getItem(int i){
                if(i<items.size())return items.get(i);
                return bookmarks.isEmpty()?null:bookmarks.get(i-items.size());
            }
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                if(getItem(i) instanceof CloudMusic.Playlist){
                    CloudRow row=recycled instanceof CloudRow?(CloudRow)recycled:new CloudRow();
                    row.bind((CloudMusic.Playlist)getItem(i));return row;
                }
                if(items.isEmpty()){
                    TextView first=a.label("新建歌单，把喜欢的歌放在一起",14,MUTED,false);
                    first.setGravity(Gravity.CENTER);a.pad(first,8,24);return first;
                }
                ListRow row=recycled instanceof ListRow?(ListRow)recycled:new ListRow();
                row.bind(items.get(i));return row;
            }
        };
        setAdapter(adapter);
        setOnItemClickListener((p,v,i,id)->{
            int pos=i-getHeaderViewsCount();
            if(pos<0)return;
            if(items.isEmpty() && bookmarks.isEmpty())name(null,null);
            else if(pos>=items.size())a.openCollection(bookmarks.get(pos-items.size()));
            else a.openList(items.get(pos).id,false);
        });
        setOnItemLongClickListener((p,v,i,id)->{
            if(i==0 || i>items.size())return false;
            manage(items.get(i-1));return true;
        });
    }
    private TextView shortcut(LinearLayout parent,String title,int icon,Runnable click){
        LinearLayout card=a.column();card.setGravity(Gravity.CENTER);
        a.buttonBg(card,SOFT,18);
        ImageView glyph=new ImageView(a);glyph.setImageResource(icon);a.palette.icon(glyph,ACCENT);
        a.add(card,glyph,23,23,0);
        TextView label=a.label(title,14,INK,true);label.setGravity(Gravity.CENTER);
        a.add(card,label,FILL,24,0);a.margin(label,0,5,0,0);
        TextView count=a.label("",12,MUTED,false);count.setGravity(Gravity.CENTER);
        a.add(card,count,FILL,18,0);a.add(parent,card,0,92,1);
        if(parent.getChildCount()>1)a.margin(card,9,0,0,0);
        card.setOnClickListener(v->click.run());return count;
    }
    void count(MusicPlatform platform,long id,int n){
        for(CloudMusic.Playlist list:bookmarks)if(list.platform==platform && list.id==id && list.count!=n){
            list.count=n;persist(bookmarks);adapter.notifyDataSetChanged();break;
        }
    }
    List<CatalogItem> kugouLists(PlayerService player){
        List<CatalogItem> result=new ArrayList<>();
        for(CloudMusic.Playlist list:bookmarks){
            if(list.platform!=MusicPlatform.KUGOU || list.id>=KugouApi.LIST_BASE)continue;
            CatalogItem item=new CatalogItem(CatalogItem.LIST,list.id,"",list.name,list.cover,
                    list.count<0?"已固定":list.count+" 首");
            item.count=list.count;result.add(item);
        }
        if(player!=null)for(Playlist list:player.playlists()){
            Track first=null;
            for(long id:list.ids){
                Track t=player.local(id);
                if(t!=null && t.platform==MusicPlatform.KUGOU){first=t;break;}
            }
            if(first==null)continue;
            CatalogItem item=new CatalogItem(CatalogItem.LIST,list.id,"",list.name,first.artworkUrl,
                    list.ids.size()+" 首 · 本机歌单");
            item.subscribed=true;item.count=list.ids.size();result.add(item);
        }
        return result;
    }
    boolean hasBookmark(MusicPlatform platform,long id){
        for(CloudMusic.Playlist p:bookmarks)if(p.platform==platform && p.id==id)return true;
        return false;
    }
    void toggleBookmark(CloudMusic.Playlist p){
        boolean removing=hasBookmark(p.platform,p.id);
        List<CloudMusic.Playlist> next=new ArrayList<>(bookmarks);
        if(removing)next.removeIf(item->item.platform==p.platform && item.id==p.id);else next.add(0,p);
        if(!persist(next))return;
        bookmarks.clear();bookmarks.addAll(next);adapter.notifyDataSetChanged();
        a.notice(removing?"已取消固定":"已固定到「我的」");
    }
    private boolean persist(List<CloudMusic.Playlist> next){
        JSONArray data=new JSONArray();
        try{
            for(CloudMusic.Playlist item:next){
                data.put(new JSONObject().put("platform",item.platform.name()).put("id",item.id).put("name",item.name).put("picUrl",item.cover).put("count",item.count));
            }
        }catch(JSONException error){a.notice("暂时无法保存歌单");return false;}
        saved.edit().putString("bookmarks",data.toString()).apply();
        return true;
    }
    private final class CloudRow extends LinearLayout {
        final ImageView art=a.image(13);
        final TextView name=a.label("",16,INK,true);
        final TextView provider=a.label("",13,MUTED,false);
        CloudRow(){
            super(a);setGravity(Gravity.CENTER_VERTICAL);a.pad(this,17,8);
            a.add(this,art,60,60,0);
            LinearLayout words=a.column();
            a.add(words,name,FILL,26,0);
            a.add(words,provider,FILL,22,0);
            a.add(this,words,0,WRAP,1);a.margin(words,13,0,12,0);
            ImageView arrow=new ImageView(a);arrow.setImageResource(R.drawable.forward);a.palette.icon(arrow,MUTED);
            a.add(this,arrow,19,19,0);
        }
        void bind(CloudMusic.Playlist p){
            if(p.count<0)a.catalog().lookupCount(p);
            name.setText(p.name);
            a.playlistCredit(provider,p,MainActivity.AREA_PIN);
            a.catalog().playlistArtwork(art,p);
        }
    }
    void save(Bundle b){b.putLong("selectedPlaylist",selected);b.putBoolean("listFromHome",fromHome);b.putBoolean("listFromKugou",fromKugou);}
    void clearSelectionPage(){selected=Playlist.NONE;current=null;fromHome=fromKugou=false;}
    void bind(PlayerService service){
        if(service==null || !service.ready())return;
        current=service.playlist(selected);
        if(current==null)clearSelectionPage();
        items.clear();items.addAll(service.playlists());
        libraryCount.setText(service.library().size()+" 首");
        recent.setText(service.history().size()+" 首");
        likedCount.setText(service.playlist(Playlist.FAVORITES).ids.size()+" 首");
        heading.setText("我的歌单  ·  "+(items.size()+bookmarks.size()));
        adapter.notifyDataSetChanged();
    }
    private void play(long id){
        if(a.player()==null)return;
        Playlist p=a.player().playlist(id);
        if(p==null)return;
        if(!p.ids.isEmpty())a.player().playAll(p.ids);
        else a.openList(id,false);
    }
    void headerAction(){
        if(current==null)name(null,null);
        else if(current.id==Playlist.FAVORITES)a.openLibrary();
        else manage(current);
    }
    private final class ListRow extends LinearLayout {
        final ImageView art=a.image(13);
        final TextView name=a.label("",16,INK,true),count=a.label("",13,MUTED,false);
        Playlist list;
        ListRow(){
            super(a);setGravity(Gravity.CENTER_VERTICAL);setPadding(a.dp(17),a.dp(8),a.dp(6),a.dp(8));
            a.add(this,art,60,60,0);
            LinearLayout words=a.column();
            a.add(words,name,FILL,26,0);a.add(words,count,FILL,22,0);
            a.add(this,words,0,WRAP,1);a.margin(words,13,0,0,0);
            ImageButton play=a.icon(R.drawable.play,"播放歌单",v->play(list.id));
            ImageButton more=a.icon(R.drawable.more,"管理歌单",v->manage(list));
            a.palette.icon(more,MUTED);play.setFocusable(false);more.setFocusable(false);
            a.add(this,play,46,48,0);a.add(this,more,46,48,0);
        }
        void bind(Playlist p){
            list=p;name.setText(p.name);a.playlistMark(count,p,MainActivity.AREA_CREATED);count.setText(p.ids.size()+" 首歌曲");
            Track t=p.ids.isEmpty() || a.player()==null?null:a.player().local(p.ids.get(0));
            if(t!=null)a.thumbnail(art,t);
            else{art.setTag(null);art.setImageDrawable(new MusicArtwork(MusicArtwork.COVER,p.name.hashCode()));}
        }
    }
    private void manage(Playlist p){
        LinearLayout panel=a.sheetContent(p.name);
        a.option(panel,R.drawable.add,"选择歌曲",()->pickTracks(p,p.name));
        a.option(panel,R.drawable.edit,"重命名",()->name(p,null));
        a.option(panel,R.drawable.trash,"删除歌单",()->a.confirmRemoval("删除这张歌单？","删除《"+p.name+"》后，曲库和手机里的歌曲都会保留。","删除",()->{
            if(a.player()!=null)a.player().changeList(p.id,null,null,false,"已删除歌单");
        }));
        a.presentSheet();
    }
    void addSong(Track t){addSongs(Collections.singletonList(t),"");}
    void addSongs(List<Track> songs,String source){
        if(songs.isEmpty())return;
        Track t=songs.get(0);
        if(a.player()==null)return;
        LinearLayout panel=a.sheetContent("添加到歌单");
        ScrollView scroll=new ScrollView(a);LinearLayout box=a.column();scroll.addView(box);
        a.option(box,R.drawable.add,"新建歌单",()->name(null,songs,source));
        if(songs.size()==1 && t.cloudId==0 && !t.favorite)a.option(box,R.drawable.heart,Playlist.LIKED,()->{
            Track now=a.player().local(t.id);if(now!=null && !now.favorite)a.player().setFavorite(now);
        });
        for(Playlist p:a.player().playlists()){
            boolean present=songs.size()==1 && p.ids.contains(t.id);
            a.option(box,R.drawable.playlists,p.name+(present?"  ·  已添加":""),()->{
                if(present)a.notice("已在这张歌单中");
                else a.player().appendSongs(p.id,null,songs);
            });
        }
        a.add(panel,scroll,FILL,Math.min(box.getChildCount()*54,Math.max(60,a.availableDp()-140)),0);
        a.presentSheet();
    }
    private TextView primary(String title){
        TextView action=a.label(title,16,ON_PRIMARY,true);
        action.setGravity(Gravity.CENTER);
        a.buttonBg(action,PRIMARY,24);return action;
    }
    private void name(Playlist p,List<Track> songs){name(p,songs,"");}
    private void name(Playlist p,List<Track> songs,String source){
        if(a.player()==null)return;
        LinearLayout panel=a.sheetContent(p==null?"新建歌单":"重命名歌单");
        EditText input=new EditText(a);input.setSingleLine();input.setHint("给歌单取个名字");
        input.setTextSize(16);a.palette.input(input);
        input.setBackground(a.rounded(SOFT,16));a.pad(input,14,0);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
        if(!source.isEmpty())input.setText(source);
        if(p!=null){input.setText(p.name);input.setSelection(input.length());}
        boolean compact=a.landscape() && a.availableDp()<480;
        LinearLayout entry=compact?a.row():panel;
        if(compact){
            panel.removeAllViews();
            panel.setPadding(a.dp(12),a.dp(5),a.dp(12),a.dp(6));
            a.add(panel,entry,FILL,48,0);
        }
        a.add(entry,input,compact?0:FILL,compact?46:50,compact?1:0);
        if(!compact)a.margin(input,16,0,16,0);
        TextView hint=a.label("",13,ACCENT,false);
        a.add(panel,hint,FILL,compact?21:26,0);a.margin(hint,compact?8:20,0,20,0);
        if(compact)hint.setText(p==null?"新建歌单":"重命名歌单");
        boolean choose=p==null && songs==null && !a.player().library().isEmpty();
        TextView ok=primary(p!=null?"保存":choose?"下一步，选择歌曲":"创建");
        if(compact && choose)ok.setText("下一步");
        a.add(entry,ok,compact?96:FILL,compact?46:48,0);
        if(compact)a.margin(ok,10,0,0,0);else a.margin(ok,16,0,16,2);
        Dialog dialog=a.presentEditor(panel);
        ok.setOnClickListener(v->{
            if(a.player()==null)return;
            String title;
            try{title=Playlist.clean(input.getText().toString());}
            catch(IllegalArgumentException error){hint.setText(error.getMessage());return;}
            for(Playlist item:a.player().playlists()){
                if((p==null || p.id!=item.id) && title.equalsIgnoreCase(item.name)){
                    hint.setText("已有同名歌单，请换个名字");return;
                }
            }
            a.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
            dialog.dismiss();
            if(choose)pickTracks(null,title);
            else if(songs!=null)a.player().appendSongs(Playlist.NONE,title,songs);
            else a.player().changeList(p==null?Playlist.NONE:p.id,title,null,false,p==null?"已创建《"+title+"》":"已保存歌单名称");
        });
        input.setOnEditorActionListener((v,id,event)->{
            if(event==null || event.getAction()==KeyEvent.ACTION_DOWN)ok.performClick();
            return true;
        });
        a.focusSearch(input);
    }
    void pickTracks(Playlist p,String title){
        if(a.player()==null)return;
        if(a.player().library().isEmpty() && (p==null || p.ids.isEmpty())){a.importMusic();return;}
        LinearLayout panel=a.sheetContent("选择歌曲");
        LinkedHashSet<Long> chosen=new LinkedHashSet<>();
        if(p!=null)chosen.addAll(p.ids);
        List<Track> all=new ArrayList<>(a.player().library());
        if(p!=null)for(long id:p.ids){
            Track saved=a.player().local(id);
            if(saved!=null && saved.cloudId>0)all.add(saved);
        }
        ListView songs=new ListView(a);songs.setDivider(null);
        TextView done=primary("");
        Runnable update=()->done.setText((p==null?"创建歌单":"保存")+"  ·  "+chosen.size()+" 首");
        update.run();
        songs.setAdapter(new BaseAdapter(){
            public int getCount(){return all.size();}
            public Track getItem(int i){return all.get(i);}
            public long getItemId(int i){return getItem(i).id;}
            public View getView(int i,View reused,ViewGroup parent){
                LinearLayout row=(LinearLayout)reused;
                if(row==null){
                    row=a.row();a.pad(row,18,7);a.touchFeedback(row,14);
                    a.add(row,a.image(9),42,42,0);
                    LinearLayout data=a.column();a.pad(data,12,0);
                    a.add(data,a.label("",15,INK,true),FILL,23,0);
                    a.add(data,a.label("",13,MUTED,false),FILL,19,0);
                    a.add(row,data,0,WRAP,1);
                    TextView mark=a.label("",13,INK,true);mark.setGravity(Gravity.CENTER);
                    a.add(row,mark,32,30,0);
                }
                Track track=getItem(i);
                a.sizeThumbnail((ImageView)row.getChildAt(0),track,42);
                a.thumbnail((ImageView)row.getChildAt(0),track);
                LinearLayout words=(LinearLayout)row.getChildAt(1);
                ((TextView)words.getChildAt(0)).setText(track.title);
                a.songCredit((TextView)words.getChildAt(1),track,track.artist);
                TextView mark=(TextView)row.getChildAt(2);
                Runnable check=()->{
                    boolean on=chosen.contains(track.id);
                    mark.setText(on?"✓":"＋");
                    mark.setContentDescription(on?"已选中":"未选中");
                    a.palette.text(mark,on?ON_PRIMARY:INK);
                    mark.setBackground(a.rounded(on?PRIMARY:RAISED,15));
                };
                check.run();
                row.setOnClickListener(v->{
                    if(!chosen.add(track.id))chosen.remove(track.id);
                    check.run();update.run();
                });
                return row;
            }
        });
        a.add(panel,songs,FILL,Math.min(56*all.size(),Math.max(56,a.availableDp()-198)),0);
        a.add(panel,done,FILL,48,0);a.margin(done,16,10,16,0);
        Dialog dialog=a.presentSheet();
        done.setOnClickListener(v->{
            dialog.dismiss();
            if(a.player()!=null)a.player().changeList(p==null?Playlist.NONE:p.id,p==null?title:null,
                    new ArrayList<>(chosen),true,p==null?"已创建《"+title+"》":"歌单已更新");
        });
    }
}
