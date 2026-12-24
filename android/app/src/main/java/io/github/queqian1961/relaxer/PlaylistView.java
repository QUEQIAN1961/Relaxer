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
final class PlaylistView extends PressFeedback.Rows {
    private static final int FILL=-1, WRAP=-2;
    private final MainActivity a;
    final ProfileCard profileEntry;
    private final TextView heading;
    private final LinearLayout savedSection,savedTabs,savedCards;
    private final HorizontalScrollView savedRail;
    private int savedType=CatalogItem.ARTIST,savedRevision=-1;
    private final View likedShortcut;
    private final List<Object> ordered=new ArrayList<>();
    private final List<String> order=new ArrayList<>();
    private final List<Playlist> items=new ArrayList<>();
    private final List<CloudMusic.Playlist> bookmarks=new ArrayList<>();
    private final SharedPreferences saved;
    private final BaseAdapter adapter;
    private final boolean grid;
    private final int columns,coverSize;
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
                entry.remark=lists.getJSONObject(i).optString("remark","");
                if(entry.id>0 && !entry.name.isEmpty())bookmarks.add(entry);
            }
        }catch(JSONException ignored){ /* Ignore invalid cache data. */ }
        try{
            JSONArray data=new JSONArray(saved.getString("playlistOrder","[]"));
            for(int i=0;i<data.length();i++)order.add(data.getString(i));
        }catch(JSONException ignored){order.clear();}
        if(state!=null){
            selected=state.getLong("selectedPlaylist",Playlist.NONE);
            fromHome=state.getBoolean("listFromHome");fromKugou=state.getBoolean("listFromKugou");
        }
        setDivider(null);NativeScrollBars.vertical(a,this,NativeScrollBars.PRIMARY);a.listFeedback(this);
        LinearLayout top=a.column();
        profileEntry=new ProfileCard(a,false);
        int width=getResources().getConfiguration().screenWidthDp;
        grid=a.tablet()||a.landscape()&&width>=500;
        columns=a.tablet()?Math.max(3,Math.min(6,(a.contentWidth()-16)/166)):grid?2:1;
        coverSize=(a.contentWidth()-16)/columns-16;
        boolean together=a.tablet()?a.twinPane():grid&&width>=620;
        LinearLayout shortcutsHost=together?a.row():top;
        if(together){a.add(top,shortcutsHost,FILL,WRAP,0);shortcutsHost.setGravity(Gravity.CENTER_VERTICAL);}
        a.add(shortcutsHost,profileEntry,together?0:FILL,WRAP,together?1:0);
        a.margin(profileEntry,16,5,together?0:16,8);
        LinearLayout shortcuts=a.row();
        a.pad(shortcuts,16,0);
        shortcut(shortcuts,"本地",R.drawable.library,a::openLibrary);
        shortcut(shortcuts,"最近",R.drawable.history,a::showHistory);
        likedShortcut=shortcut(shortcuts,"我喜欢",R.drawable.heart,()->a.openList(Playlist.FAVORITES,false));
        shortcut(shortcuts,"下载记录",R.drawable.download,a::downloadHistory);
        a.add(shortcutsHost,shortcuts,together?0:FILL,WRAP,together?1.65f:0);a.margin(shortcuts,0,5,0,8);
        savedSection=a.column();savedSection.setVisibility(GONE);
        savedTabs=a.row();a.pad(savedTabs,16,0);a.add(savedSection,savedTabs,FILL,48,0);
        savedRail=new PressFeedback.Horizontal(a);
        savedCards=a.row();a.pad(savedCards,12,4);savedRail.addView(savedCards);
        a.add(savedSection,savedRail,FILL,WRAP,0);a.add(top,savedSection,FILL,WRAP,0);
        if(state!=null)savedType=state.getInt("savedType",CatalogItem.ARTIST);
        LinearLayout actions=a.row();a.pad(actions,17,0);
        heading=a.label("我的歌单",18,INK,true);
        a.add(actions,heading,0,52,1);
        if(a.tablet())a.add(actions,a.icon(R.drawable.add,"新建歌单",v->name(null,null)),48,48,0);
        ImageButton more=a.icon(R.drawable.more,"我的歌单选项",v->playlistActions());
        a.add(actions,more,46,48,0);a.add(top,actions,FILL,56,0);
        addHeaderView(top,null,false);
        adapter=new BaseAdapter(){
            public int getCount(){return Math.max(1,(ordered.size()+columns-1)/columns);}
            public int getItemViewType(int i){Object entry=getItem(i);return entry==null?2:grid?3:entry instanceof Playlist?0:1;}
            public int getViewTypeCount(){return 4;}
            public Object getItem(int i){
                int index=i*columns;
                return index>=0&&index<ordered.size()?ordered.get(index):null;
            }
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                if(grid&&getItem(i)!=null){
                    GridRow pair=recycled instanceof GridRow?(GridRow)recycled:new GridRow();
                    pair.bind(i*columns);return pair;
                }
                if(getItem(i) instanceof CloudMusic.Playlist){
                    CloudRow row=recycled instanceof CloudRow?(CloudRow)recycled:new CloudRow();
                    row.bind((CloudMusic.Playlist)getItem(i));return row;
                }
                if(getItem(i)==null){
                    TextView first=a.label("新建歌单，把喜欢的歌放在一起",14,MUTED,false);
                    first.setGravity(Gravity.CENTER);a.pad(first,8,24);return first;
                }
                ListRow row=recycled instanceof ListRow?(ListRow)recycled:new ListRow();
                row.bind((Playlist)getItem(i));return row;
            }
        };
        setAdapter(adapter);
        if(grid)setItemsCanFocus(true);
        setOnItemClickListener((p,v,i,id)->{
            int pos=i-getHeaderViewsCount();
            if(pos<0)return;
            Object entry=adapter.getItem(pos);
            if(entry==null||!grid)openEntry(entry);
        });
        setOnItemLongClickListener((p,v,i,id)->{
            if(grid)return false;
            Object entry=adapter.getItem(i-getHeaderViewsCount());
            if(entry instanceof CloudMusic.Playlist){manageBookmark((CloudMusic.Playlist)entry);return true;}
            if(!(entry instanceof Playlist)||((Playlist)entry).id==Playlist.FAVORITES)return false;
            manage((Playlist)entry);return true;
        });
    }
    private void openEntry(Object entry){
        if(entry==null)name(null,null);
        else if(entry instanceof CloudMusic.Playlist)a.openCollection((CloudMusic.Playlist)entry);
        else a.openList(((Playlist)entry).id,false);
    }
    private final class GridRow extends LinearLayout{
        GridRow(){super(a);setOrientation(HORIZONTAL);a.pad(this,8,0);}
        void bind(int index){
            View[] old=new View[columns];
            for(int n=0;n<columns;n++)old[n]=getChildAt(n);
            removeAllViews();
            for(int slot=0;slot<columns;slot++){
                Object entry=index+slot<ordered.size()?ordered.get(index+slot):null;
                View v;
                if(entry instanceof CloudMusic.Playlist){
                    CloudRow row=old[slot] instanceof CloudRow?(CloudRow)old[slot]:new CloudRow();
                    row.bind((CloudMusic.Playlist)entry);v=row;
                    row.setOnLongClickListener(view->{manageBookmark((CloudMusic.Playlist)entry);return true;});
                }else if(entry instanceof Playlist){
                    ListRow row=old[slot] instanceof ListRow?(ListRow)old[slot]:new ListRow();
                    row.bind((Playlist)entry);v=row;
                    boolean manageable=((Playlist)entry).id!=Playlist.FAVORITES;
                    v.setOnLongClickListener(manageable?view->{manage((Playlist)entry);return true;}:null);
                    v.setLongClickable(manageable);
                }else v=new View(a);
                if(entry!=null){
                    a.touchFeedback(v,12);
                    v.setOnClickListener(view->openEntry(entry));v.setFocusable(true);
                }
                a.add(this,v,0,WRAP,1);
            }
        }
    }
    private View shortcut(LinearLayout parent,String title,int icon,Runnable click){
        boolean inline=!a.tablet()&&a.landscape()&&a.screenWidth()>=720;
        LinearLayout card=inline?a.row():a.column();card.setGravity(Gravity.CENTER);
        a.buttonBg(card,SOFT,18);
        ImageView glyph=new ImageView(a);glyph.setImageResource(icon);a.palette.icon(glyph,ACCENT);
        a.add(card,glyph,23,23,0);
        TextView label=a.label(title,14,INK,true);label.setGravity(Gravity.CENTER);
        a.add(card,label,inline?WRAP:FILL,24,0);a.margin(label,inline?5:0,inline?0:5,0,0);
        a.add(parent,card,0,inline?50:77,1);
        if(parent.getChildCount()>1)a.margin(card,9,0,0,0);
        card.setOnClickListener(v->click.run());return card;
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
    CloudMusic.Playlist bookmark(MusicPlatform platform,long id){
        for(CloudMusic.Playlist p:bookmarks)if(p.platform==platform && p.id==id)return p;
        return null;
    }
    boolean hasBookmark(MusicPlatform platform,long id){return bookmark(platform,id)!=null;}
    private void saveRemark(CloudMusic.Playlist p,String text){
        if(bookmark(p.platform,p.id)!=p)return;
        String old=p.remark;
        p.remark=text.trim();
        if(!persist(bookmarks)){p.remark=old;return;}
        adapter.notifyDataSetChanged();a.remarkChanged();
    }
    private void manageBookmark(CloudMusic.Playlist p){
        LinearLayout panel=a.sheetContent(p.displayName());
        a.option(panel,R.drawable.edit,"修改本地备注",()->editRemark(p));
        a.option(panel,R.drawable.heart,"取消固定",()->{
            if(bookmark(p.platform,p.id)==p)a.bookmark(p);
        });
        a.presentSheet();
    }
    void editRemark(CloudMusic.Playlist p){
        LinearLayout panel=a.sheetContent("修改本地备注");
        TextView original=a.label("",14,MUTED,false);
        original.setText(p.platform.title+" · "+p.name);
        a.add(panel,original,FILL,36,0);a.margin(original,20,0,20,0);
        EditText input=new EditText(a);input.setSingleLine();a.styleInput(input);a.palette.input(input);
        input.setHint(UiText.t("留空恢复原名"));input.setTextSize(16);a.pad(input,14,0);
        input.setBackground(a.rounded(SOFT,16));
        input.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
        input.setText(p.remark);input.setSelection(input.length());
        a.add(panel,input,FILL,48,0);a.margin(input,16,0,16,12);
        TextView save=primary("保存");a.add(panel,save,FILL,46,0);a.margin(save,16,0,16,2);
        Dialog dialog=a.presentEditor(panel);
        save.setOnClickListener(v->{saveRemark(p,input.getText().toString());dialog.dismiss();});
        input.setOnEditorActionListener((v,id,event)->{
            if(event==null || event.getAction()==KeyEvent.ACTION_DOWN)save.performClick();
            return true;
        });
        a.focusSearch(input);
    }
    void toggleBookmark(CloudMusic.Playlist p){
        boolean removing=hasBookmark(p.platform,p.id);
        List<CloudMusic.Playlist> next=new ArrayList<>(bookmarks);
        if(removing)next.removeIf(item->item.platform==p.platform && item.id==p.id);else next.add(0,p);
        if(!persist(next))return;
        bookmarks.clear();bookmarks.addAll(next);rebindOrder();
        a.notice(removing?"已取消固定":"已固定到「我的」");
    }
    private boolean persist(List<CloudMusic.Playlist> next){
        JSONArray data=new JSONArray();
        try{
            for(CloudMusic.Playlist item:next){
                data.put(new JSONObject().put("platform",item.platform.name()).put("id",item.id).put("name",item.name).put("remark",item.remark).put("picUrl",item.cover).put("count",item.count));
            }
        }catch(JSONException error){a.notice("暂时无法保存歌单");return false;}
        saved.edit().putString("bookmarks",data.toString()).apply();
        return true;
    }
    private void tile(LinearLayout row,ImageView art,TextView title,TextView subtitle,ImageButton play,ImageButton more){
        row.setOrientation(LinearLayout.VERTICAL);row.setGravity(Gravity.TOP);a.pad(row,8,9);
        FrameLayout face=new FrameLayout(a);
        face.addView(art,new FrameLayout.LayoutParams(FILL,FILL));
        if(play!=null){
            a.buttonBg(play,BAR,21);a.palette.icon(play,ACCENT);
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(a.dp(42),a.dp(42),Gravity.BOTTOM|Gravity.END);
            lp.setMargins(0,0,a.dp(8),a.dp(8));face.addView(play,lp);
        }
        a.add(row,face,FILL,coverSize,0);
        LinearLayout meta=a.row(),text=a.column();
        a.add(text,title,FILL,25,0);a.add(text,subtitle,FILL,22,0);
        a.add(meta,text,0,WRAP,1);
        if(more!=null)a.add(meta,more,42,46,0);
        a.add(row,meta,FILL,52,0);a.margin(meta,0,5,0,0);
    }
    private final class CloudRow extends LinearLayout {
        final ImageView art=a.image(13);
        final TextView name=a.label("",16,INK,true);
        final TextView provider=a.label("",13,MUTED,false);
        private CloudMusic.Playlist entry;
        CloudRow(){
            super(a);setGravity(Gravity.CENTER_VERTICAL);setPadding(a.dp(17),a.dp(8),a.dp(6),a.dp(8));
            ImageButton more=a.icon(R.drawable.more,"管理歌单",v->manageBookmark(entry));
            a.palette.icon(more,MUTED);more.setFocusable(false);
            if(a.tablet()){tile(this,art,name,provider,null,more);return;}
            a.add(this,art,60,60,0);
            LinearLayout words=a.column();
            a.add(words,name,FILL,26,0);
            a.add(words,provider,FILL,22,0);
            a.add(this,words,0,WRAP,1);a.margin(words,13,0,0,0);
            a.add(this,more,46,48,0);
        }
        void bind(CloudMusic.Playlist p){
            entry=p;name.setText(p.displayName());
            a.playlistCredit(provider,p,MainActivity.AREA_PIN);
            a.catalog().playlistArtwork(art,p);
        }
    }
    private void bindSaved(){
        if(savedRevision==a.catalogFavorites.revision)return;
        savedRevision=a.catalogFavorites.revision;
        List<CatalogItem> artists=a.catalogFavorites.list(CatalogItem.ARTIST);
        List<CatalogItem> albums=a.catalogFavorites.list(CatalogItem.ALBUM);
        savedTabs.removeAllViews();savedCards.removeAllViews();
        savedSection.setVisibility(artists.isEmpty() && albums.isEmpty()?GONE:VISIBLE);
        if(artists.isEmpty())savedType=CatalogItem.ALBUM;
        if(albums.isEmpty())savedType=CatalogItem.ARTIST;
        for(int type:new int[]{CatalogItem.ARTIST,CatalogItem.ALBUM}){
            List<CatalogItem> items=type==CatalogItem.ARTIST?artists:albums;
            if(items.isEmpty())continue;
            boolean selected=savedType==type;
            TextView tab=a.label("",16,selected?INK:MUTED,selected);
            tab.setText(UiText.t(type==CatalogItem.ARTIST?"收藏的歌手":"收藏的专辑")+"  ·  "+items.size());
            tab.setSelected(selected);a.touchFeedback(tab,14);
            a.add(savedTabs,tab,WRAP,44,0);a.margin(tab,0,0,20,0);
            tab.setOnClickListener(v->{
                if(type!=savedType){savedType=type;savedRevision=-1;bindSaved();a.enter(savedRail,10,0);}
            });
            if(!selected)continue;
            for(CatalogItem item:items){
                LinearLayout card=a.column();card.setGravity(Gravity.CENTER_HORIZONTAL);
                a.touchFeedback(card,16);a.add(savedCards,card,106,WRAP,0);
                ImageView art=a.image(type==CatalogItem.ARTIST?64:16);
                a.add(card,art,88,88,0);a.catalog().artwork(art,item.cover,item.title);
                TextView name=a.label("",14,INK,true);name.setGravity(Gravity.CENTER);name.setText(item.title);
                a.add(card,name,98,25,0);a.margin(name,0,4,0,0);
                TextView provider=a.label("",12,MUTED,false);provider.setText(item.owner.title);
                a.mark(provider,a.getDrawable(a.platforms().icon(item.owner)),false);
                a.add(card,provider,WRAP,20,0);
                card.setTag(item);card.setOnClickListener(v->a.openFavorite(item));
            }
        }
        savedRail.scrollTo(0,0);
    }
    void save(Bundle b){b.putInt("savedType",savedType);b.putLong("selectedPlaylist",selected);b.putBoolean("listFromHome",fromHome);b.putBoolean("listFromKugou",fromKugou);}
    void clearSelectionPage(){selected=Playlist.NONE;current=null;fromHome=fromKugou=false;}
    void bind(PlayerService service){
        bindSaved();
        if(service==null || !service.ready())return;
        current=service.playlist(selected);
        if(current==null)clearSelectionPage();
        items.clear();items.addAll(service.playlists());
        boolean likedInList=a.sound().getBoolean("likedInLists",false);
        likedShortcut.setVisibility(likedInList?GONE:VISIBLE);
        if(likedInList)items.add(0,service.playlist(Playlist.FAVORITES));
        rebindOrder();
    }
    static String identity(Object entry){
        if(entry instanceof Playlist)return "local:"+((Playlist)entry).id;
        CloudMusic.Playlist p=(CloudMusic.Playlist)entry;
        return "cloud:"+p.platform.name()+":"+p.id;
    }
    static String entryTitle(Object entry){
        return entry instanceof Playlist?((Playlist)entry).name:((CloudMusic.Playlist)entry).displayName();
    }
    Object dockTarget(String key){
        if(key.equals("local:0"))return new Playlist(0,Playlist.LIKED,Collections.emptyList());
        if(key.startsWith("cloud:")){
            for(CloudMusic.Playlist p:bookmarks)if(identity(p).equals(key))return p;
        }else if(a.player()!=null){
            for(Playlist p:a.player().playlists())if(identity(p).equals(key))return p;
        }
        return null;
    }
    void chooseDockPlaylist(Runnable changed){
        if(a.player()==null || !a.player().ready()){a.notice("歌单正在载入");return;}
        bind(a.player());
        List<Object> choices=new ArrayList<>(ordered);
        if(!a.sound().getBoolean("likedInLists",false))choices.add(0,dockTarget("local:0"));
        LinearLayout panel=a.sheetContent("选择Dock栏歌单");
        ScrollView scroll=new PressFeedback.Scroll(a);
        LinearLayout box=a.column();scroll.addView(box);
        String selectedKey=a.dockPrefs.key();
        for(Object entry:choices){
            String key=identity(entry),name=entryTitle(entry);
            int icon=entry instanceof CloudMusic.Playlist?a.platforms().icon(((CloudMusic.Playlist)entry).platform):
                    key.equals("local:0")?R.drawable.heart:R.drawable.playlists;
            a.option(box,icon,(key.equals(selectedKey)?"✓  ":"")+name,()->{
                a.dockPrefs.target(key,name);changed.run();
            });
        }
        a.add(panel,scroll,FILL,Math.min(54*choices.size(),Math.max(100,a.availableDp()-144)),0);
        a.presentSheet();
    }
    void reorderDock(Runnable changed){
        List<Integer> ids=a.dockPrefs.order();
        LinearLayout panel=a.sheetContent("Dock栏排序");
        ReorderBoard<Integer> board=new ReorderBoard<>(ids,a::dockTitle);
        a.add(panel,board,FILL,Math.min(ids.size()*54,Math.max(92,a.availableDp()-184)),0);
        TextView save=primary("保存");
        a.add(panel,save,FILL,46,0);a.margin(save,16,8,16,0);
        Dialog dialog=a.presentSheet();
        save.setOnClickListener(v->{a.dockPrefs.saveOrder(ids);dialog.dismiss();changed.run();});
    }
    private void rebindOrder(){
        LinkedHashMap<String,Object> remaining=new LinkedHashMap<>();
        for(Playlist p:items)remaining.put(identity(p),p);
        for(CloudMusic.Playlist p:bookmarks)remaining.put(identity(p),p);
        ordered.clear();
        for(String key:order){Object entry=remaining.remove(key);if(entry!=null)ordered.add(entry);}
        ordered.addAll(remaining.values());
        heading.setText(UiText.t("我的歌单")+"  ·  "+ordered.size());
        adapter.notifyDataSetChanged();
    }
    private void playlistActions(){
        LinearLayout choices=a.sheetContent("我的歌单");
        a.option(choices,R.drawable.add,"新建歌单",()->name(null,null));
        a.option(choices,R.drawable.menu,"调整顺序",this::reorder);
        a.presentSheet();
    }
    private void reorder(){
        if(ordered.size()<2){a.notice("至少两张歌单才能调整顺序");return;}
        LinearLayout panel=a.sheetContent("调整歌单顺序");
        TextView hint=a.label("拖动三线手柄，或用上移和下移按钮。点保存才会应用。",13,MUTED,false);
        hint.setSingleLine(false);a.pad(hint,18,4);a.add(panel,hint,FILL,WRAP,0);
        ReorderBoard<Object> board=new ReorderBoard<>(new ArrayList<>(ordered),PlaylistView::entryTitle);
        a.add(panel,board,FILL,Math.min(405,Math.max(100,a.availableDp()-198)),0);
        LinearLayout actions=a.row();a.pad(actions,16,0);
        TextView cancel=primary("取消"), save=primary("保存");
        a.palette.text(cancel,INK);a.buttonBg(cancel,RAISED,20);
        a.add(actions,cancel,0,46,1);a.add(actions,save,0,46,1);a.margin(save,9,0,0,0);
        a.add(panel,actions,FILL,54,0);
        Dialog dialog=a.presentSheet();
        cancel.setOnClickListener(v->dialog.dismiss());
        save.setOnClickListener(v->{
            List<String> next=new ArrayList<>();for(Object entry:board.draft)next.add(identity(entry));
            if(!a.sound().getBoolean("likedInLists",false)&&order.contains("local:0"))
                next.add(Math.min(order.indexOf("local:0"),next.size()),"local:0");
            saved.edit().putString("playlistOrder",new JSONArray(next).toString()).apply();
            order.clear();order.addAll(next);rebindOrder();dialog.dismiss();a.notice("已保存歌单顺序");
        });
    }
    private final class ReorderBoard<T> extends PressFeedback.Scroll {
        final LinearLayout body=a.column();
        final List<T> draft;
        final java.util.function.Function<T,String> label;
        private int from=-1,to=-1;
        ReorderBoard(List<T> draft,java.util.function.Function<T,String> label){
            super(a);this.draft=draft;this.label=label;
            addView(body,new ScrollView.LayoutParams(FILL,WRAP));populate();
        }
        void move(int start,int end){
            if(start!=end&&start>=0&&end>=0&&end<draft.size())draft.add(end,draft.remove(start));
            populate();
        }
        void populate(){
            body.removeAllViews();
            for(int i=0;i<draft.size();i++){
                final int position=i;
                String title=label.apply(draft.get(i));
                LinearLayout row=a.row();a.pad(row,15,0);a.add(body,row,FILL,54,0);
                ImageButton handle=a.icon(R.drawable.menu,"拖动"+title,v->{});
                a.add(row,handle,42,48,0);
                a.add(row,a.label(title,14,INK,true),0,FILL,1);
                ImageButton up=a.icon(R.drawable.down,"上移"+title,v->move(position,position-1));up.setRotation(180);
                ImageButton down=a.icon(R.drawable.down,"下移"+title,v->move(position,position+1));
                up.setEnabled(i>0);down.setEnabled(i<draft.size()-1);
                a.add(row,up,41,46,0);a.add(row,down,41,46,0);
                handle.setOnTouchListener((v,event)->{
                    switch(event.getActionMasked()){
                        case MotionEvent.ACTION_DOWN:
                            requestDisallowInterceptTouchEvent(true);from=to=position;
                            row.setElevation(a.dp(4));row.setAlpha(.8f);
                            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);return true;
                        case MotionEvent.ACTION_MOVE:
                            if(from!=position)return true;
                            int[] board=new int[2];getLocationOnScreen(board);
                            float y=event.getRawY()-board[1];
                            if(y<a.dp(35))scrollBy(0,-a.dp(12));
                            else if(y>getHeight()-a.dp(35))scrollBy(0,a.dp(12));
                            int target=Math.max(0,Math.min(draft.size()-1,(int)((y+getScrollY())/a.dp(54))));
                            if(target!=to){
                                to=target;v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                                for(int n=0;n<body.getChildCount();n++){
                                    int slot=n==from?to:from<to&&n>from&&n<=to?n-1:from>to&&n>=to&&n<from?n+1:n;
                                    body.getChildAt(n).setTranslationY((slot-n)*a.dp(54));
                                }
                            }
                            return true;
                        case MotionEvent.ACTION_UP:
                            if(from==position){v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY_RELEASE);int targetIndex=to;from=-1;move(position,targetIndex);}
                            requestDisallowInterceptTouchEvent(false);return true;
                        case MotionEvent.ACTION_CANCEL:
                            from=-1;populate();requestDisallowInterceptTouchEvent(false);return true;
                        default:return true;
                    }
                });
            }
        }
    }
    private void play(long id){
        if(a.player()==null)return;
        Playlist p=a.player().playlist(id);
        if(p==null)return;
        if(!p.ids.isEmpty())a.player().playAll(p.ids,p);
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
        final ImageButton more;
        ListRow(){
            super(a);setGravity(Gravity.CENTER_VERTICAL);setPadding(a.dp(17),a.dp(8),a.dp(6),a.dp(8));
            ImageButton play=a.icon(R.drawable.play,"播放歌单",v->play(list.id));
            more=a.icon(R.drawable.more,"管理歌单",v->manage(list));
            a.palette.icon(more,MUTED);play.setFocusable(false);more.setFocusable(false);
            if(a.tablet()){tile(this,art,name,count,play,more);return;}
            a.add(this,art,60,60,0);
            LinearLayout words=a.column();
            a.add(words,name,FILL,26,0);a.add(words,count,FILL,22,0);
            a.add(this,words,0,WRAP,1);a.margin(words,13,0,0,0);
            a.add(this,play,46,48,0);a.add(this,more,46,48,0);
        }
        void bind(Playlist p){
            list=p;more.setVisibility(p.id==Playlist.FAVORITES?GONE:VISIBLE);name.setText(p.name);a.localPlaylistCredit(count,p,MainActivity.AREA_CREATED,p.ids.size()+" 首歌曲");
            Track t=p.ids.isEmpty() || a.player()==null?null:a.player().local(p.ids.get(0));
            if(t!=null)a.thumbnail(art,t);
            else{art.setTag(null);art.setImageDrawable(new MusicArtwork(MusicArtwork.COVER,p.name.hashCode()));}
        }
    }
    private void manage(Playlist p){
        LinearLayout panel=a.sheetContent(p.name);
        if(current!=null && current.id==p.id && !p.ids.isEmpty())a.option(panel,R.drawable.automatic,"多选",a::selectLocalSongs);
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
        ScrollView scroll=new PressFeedback.Scroll(a);LinearLayout box=a.column();scroll.addView(box);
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
        EditText input=new EditText(a);input.setSingleLine();input.setHint(UiText.t("给歌单取个名字"));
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
        if(compact)hint.setText(p==null?UiText.t("新建歌单"):UiText.t("重命名歌单"));
        boolean choose=p==null && songs==null && !a.player().library().isEmpty();
        TextView ok=primary(p!=null?"保存":choose?"下一步，选择歌曲":"创建");
        if(compact && choose)ok.setText(UiText.t("下一步"));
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
                    hint.setText(UiText.t("已有同名歌单，请换个名字"));return;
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
        ListView songs=new PressFeedback.Rows(a);songs.setDivider(null);
        NativeScrollBars.vertical(a,songs,NativeScrollBars.COMPACT);
        TextView done=primary("");
        Runnable update=()->done.setText((p==null?UiText.t("创建歌单"):UiText.t("保存"))+"  ·  "+chosen.size()+UiText.t(" 首"));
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
                a.landscapeSongTitle((TextView)words.getChildAt(0),track);
                a.songCredit((TextView)words.getChildAt(1),track,a.landscape()?"":track.artist,MainActivity.AREA_CREATED);
                TextView mark=(TextView)row.getChildAt(2);
                Runnable check=()->{
                    boolean on=chosen.contains(track.id);
                    mark.setText(on?"✓":"＋");
                    mark.setContentDescription(on?UiText.t("已选中"):UiText.t("未选中"));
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
