package io.github.queqian1961.relaxer;

import android.app.Dialog;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.util.AtomicFile;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import static io.github.queqian1961.relaxer.Tone.*;

/** Device-local identity and history, independent of provider login. */
final class ListeningPage extends FrameLayout {
    private static final int FILL=-1,WRAP=-2;
    private final MainActivity a;
    private final ImageView avatar;
    private final TextView name,signature,empty;
    private final TextView[] totals=new TextView[3],tabs=new TextView[2],sources=new TextView[3],sort=new TextView[2];
    private final ListView list;
    private final Rows adapter=new Rows();
    private final List<ListenSong> songs=new ArrayList<>();
    private List<ListenSong> allSongs=Collections.emptyList();
    private final List<ListenList> playlists=new ArrayList<>();
    private List<ListenList> history=Collections.emptyList();
    private final SimpleDateFormat format=new SimpleDateFormat("yyyy.MM.dd HH:mm",Locale.CHINA);
    private PlayerService player;
    private int type,scope,order,revision;
    private long version=-1;

    ListeningPage(MainActivity owner,Bundle state){
        super(owner);a=owner;
        if(state!=null){
            type=state.getInt("listen.type");scope=state.getInt("listen.scope");order=state.getInt("listen.order");
        }
        list=new ListView(a);list.setDivider(null);list.setVerticalScrollBarEnabled(false);
        list.setSelector(android.R.color.transparent);a.watchCovers(list);
        addView(list,new LayoutParams(FILL,FILL));
        LinearLayout head=a.column();a.pad(head,16,0);
        LinearLayout card=a.column();card.setBackground(a.rounded(PANEL,24));
        a.add(head,card,FILL,WRAP,0);a.margin(card,0,6,0,14);
        LinearLayout info=a.row();a.pad(info,16,0);a.add(card,info,FILL,98,0);
        avatar=a.image(32);a.add(info,avatar,64,64,0);
        avatar.setContentDescription("更换头像");avatar.setOnClickListener(v->a.chooseAvatar());
        LinearLayout words=a.column();a.add(info,words,0,WRAP,1);a.margin(words,14,0,6,0);
        name=a.label("",21,INK,true);signature=a.label("",14,MUTED,false);
        signature.setSingleLine(false);signature.setMaxLines(2);
        a.add(words,name,FILL,32,0);a.add(words,signature,FILL,WRAP,0);
        TextView edit=a.label("编辑",14,ACCENT,true);edit.setGravity(Gravity.CENTER);
        a.add(info,edit,54,40,0);a.buttonBg(edit,SELECTED,18);edit.setOnClickListener(v->edit());
        words.setOnClickListener(v->edit());
        identity();
        LinearLayout grid=a.row();a.add(card,grid,FILL,72,0);
        String[] labels={"有效播放","听过歌曲","听过歌单"};
        for(int i=0;i<3;i++){
            LinearLayout col=a.column();a.add(grid,col,0,WRAP,1);
            TextView num=totals[i]=a.label("0",22,i==0?ACCENT:INK,true);
            TextView label=a.label(labels[i],13,MUTED,false);
            for(TextView v:new TextView[]{num,label}){v.setGravity(Gravity.CENTER);a.add(col,v,FILL,v==num?30:22,0);}
        }
        LinearLayout filters=a.row();a.add(head,filters,FILL,50,0);
        for(int i=0;i<2;i++){
            int n=i;
            tabs[i]=choice(filters,i==0?"歌曲":"歌单",17,56,()->type=n);
        }
        a.add(filters,new View(a),0,1,1);
        for(int i=0;i<2;i++){
            int n=i;
            sort[i]=choice(filters,i==0?"按次数":"按时间",14,70,()->order=n);
        }
        LinearLayout group=a.row();a.add(head,group,FILL,48,0);
        for(int i=0;i<3;i++){
            int n=i;
            sources[i]=choice(group,new String[]{"全部","本地","云端"}[i],14,64,()->scope=n);
        }
        TextView hint=a.label("次数 / 最近播放",12,MUTED,false);
        hint.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);a.add(group,hint,0,36,1);a.margin(hint,0,0,8,0);
        empty=a.label("",14,MUTED,false);empty.setGravity(Gravity.CENTER);
        empty.setSingleLine(false);a.add(head,empty,FILL,100,0);
        list.addHeaderView(head,null,false);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent,v,pos,id)->open(pos-list.getHeaderViewsCount()));
        render();
    }
    void save(Bundle b){
        b.putInt("listen.type",type);b.putInt("listen.scope",scope);b.putInt("listen.order",order);
    }
    private TextView choice(LinearLayout target,String text,int size,int width,Runnable apply){
        TextView v=a.label(text,size,INK,true);v.setGravity(Gravity.CENTER);
        a.add(target,v,width,38,0);a.touchFeedback(v,18);
        v.setOnClickListener(x->{apply.run();render();list.setSelection(0);});
        return v;
    }
    private void highlight(TextView[] options,int selected){
        for(int i=0;i<options.length;i++){
            boolean on=i==selected;
            TextView v=options[i];v.setSelected(on);a.palette.text(v,on?ACCENT:MUTED);
            v.setBackground(on?a.rounded(SELECTED,18):null);
        }
    }
    void bind(PlayerService next){
        if(next==null||!next.ready()||player==next&&version==next.libraryVersion)return;
        player=next;version=next.libraryVersion;
        allSongs=ListenSong.merge(player.history(),player::local);
        int token=++revision;
        render();
        player.listHistory(data->{
            if(token!=revision||a.isDestroyed())return;
            history=data;render();
        });
    }
    private void render(){
        highlight(tabs,type);highlight(sources,scope);highlight(sort,order);
        songs.clear();playlists.clear();
        long total=0;
        for(ListenSong row:allSongs){
            total+=row.count;
            if(row.track(scope)!=null && (order!=0||row.count>0))songs.add(row);
        }
        totals[0].setText(String.valueOf(total));
        totals[1].setText(String.valueOf(allSongs.size()));
        totals[2].setText(String.valueOf(history.size()));
        for(ListenList item:history)if((scope==0||scope==(item.source.isEmpty()?1:2))&&(order!=0||item.plays>0))playlists.add(item);
        // The input is already newest first. Stable sorting keeps recency as the tie breaker.
        if(order==0){
            songs.sort((x,y)->Long.compare(y.count,x.count));
            playlists.sort((x,y)->Long.compare(y.plays,x.plays));
        }
        empty.setVisibility(adapter.getCount()==0?VISIBLE:GONE);
        empty.setText(order==1?"还没有播放记录":type==0?"听满设置中的有效播放比例后，这里会显示次数":"从歌单播放歌曲并达到有效播放比例后，这里会显示次数");
        adapter.notifyDataSetChanged();
    }
    private void open(int i){
        if(player==null||i<0||i>=adapter.getCount())return;
        if(type==0){
            Track song=songs.get(i).track(scope);
            if(a.expandCurrent(song))return;
            List<Long> ids=new ArrayList<>();
            for(ListenSong row:songs)ids.add(row.track(scope).id);
            player.play(ids,song.id);
        }else{
            ListenList ref=playlists.get(i);
            if(!ref.source.isEmpty())a.openCollection(new CloudMusic.Playlist(MusicPlatform.read(ref.source),ref.id,ref.name,ref.cover));
            else if(player.playlist(ref.id)!=null)a.openList(ref.id,false);
            else a.notice("这个歌单已删除，仅保留播放统计");
        }
    }
    private final class Rows extends BaseAdapter {
        public int getCount(){return type==0?songs.size():playlists.size();}
        public Object getItem(int i){return type==0?songs.get(i):playlists.get(i);}
        public long getItemId(int i){return i;}
        public View getView(int i,View reuse,ViewGroup parent){
            Row r=reuse instanceof Row?(Row)reuse:new Row();
            if(type==0){
                ListenSong item=songs.get(i);
                Track t=item.track(scope);a.thumbnail(r.art,t);
                String origin=item.cloud==null?"本地":(item.local==null?"":"本地 / ")+item.cloud.platform.title;
                r.title.setText(t.title);r.meta.setText(origin+" · "+t.artist);
                r.stats(item.count,item.last);
            }else{
                ListenList ref=playlists.get(i);boolean local=ref.source.isEmpty();
                Playlist p=local?player.playlist(ref.id):null;
                Track first=p==null||p.ids.isEmpty()?null:player.local(p.ids.get(0));
                if(first!=null)a.thumbnail(r.art,first);
                else if(!ref.cover.isEmpty())a.catalog().artwork(r.art,ref.cover,ref.name);
                else{r.art.setTag(null);r.art.setImageDrawable(MusicArtwork.panorama(a.palette,2));}
                r.title.setText(ref.name);r.meta.setText(local?p==null?"本地 · 已删除":"本地歌单":MusicPlatform.read(ref.source).title);
                r.stats(ref.plays,ref.last);
            }
            return r;
        }
    }
    private final class Row extends LinearLayout {
        final ImageView art=a.image(11);
        final TextView title=a.label("",16,INK,true),meta=a.label("",12,MUTED,false),
                count=a.label("",16,ACCENT,true),time=a.label("",11,MUTED,false);
        Row(){
            super(a);setGravity(Gravity.CENTER_VERTICAL);a.pad(this,18,0);a.touchFeedback(this,15);
            a.add(this,art,48,48,0);
            LinearLayout text=a.column(),numbers=a.column();
            a.add(this,text,0,72,1);a.margin(text,12,0,4,0);text.setGravity(Gravity.CENTER_VERTICAL);
            a.add(text,title,FILL,26,0);a.add(text,meta,FILL,22,0);
            a.add(this,numbers,WRAP,WRAP,0);
            for(TextView t:new TextView[]{count,time}){
                t.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);a.add(numbers,t,FILL,t==count?26:22,0);
            }
        }
        void stats(long times,long when){count.setText(times+" 次");time.setText(format.format(new Date(when)));}
    }
    void identity(){identity(a,avatar,name,signature);}
    static void identity(MainActivity a,ImageView avatar,TextView name,TextView signature){
        name.setText(a.sound().getString("localName","音乐旅人"));
        String bio=a.sound().getString("localBio","");
        signature.setText(bio.isEmpty()?"写一句个性签名":bio);
        Bitmap image=BitmapFactory.decodeFile(new File(a.getFilesDir(),"profile.jpg").getPath());
        if(image!=null){
            avatar.setPadding(0,0,0,0);avatar.setImageBitmap(image);
        }else{
            avatar.setImageResource(R.drawable.mark);
            a.pad(avatar,12,12);
            avatar.setBackground(a.rounded(PRIMARY,36));
        }
    }
    static boolean importAvatar(MainActivity a,Uri uri){
        try{
            BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
            try(InputStream in=a.getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
            if(o.outWidth<1||o.outHeight<1)return false;
            o.inJustDecodeBounds=false;o.inSampleSize=1;
            while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1024)o.inSampleSize*=2;
            Bitmap img;
            try(InputStream in=a.getContentResolver().openInputStream(uri)){img=BitmapFactory.decodeStream(in,null,o);}
            if(img==null)return false;
            Bitmap square=android.media.ThumbnailUtils.extractThumbnail(img,256,256);
            AtomicFile dest=new AtomicFile(new File(a.getFilesDir(),"profile.jpg"));
            FileOutputStream out=dest.startWrite();
            if(!square.compress(Bitmap.CompressFormat.JPEG,92,out)){dest.failWrite(out);return false;}
            dest.finishWrite(out);return true;
        }catch(IOException|RuntimeException e){return false;}
    }
    private EditText input(LinearLayout panel,String label,String value,int length){
        EditText v=new EditText(a);a.styleInput(v);v.setSingleLine();v.setHint(label);
        v.setContentDescription(label);v.setText(value);v.setTextSize(16);
        v.setFilters(new InputFilter[]{new InputFilter.LengthFilter(length)});
        a.palette.text(v,INK);v.setHintTextColor(a.palette.color(MUTED));v.setBackground(a.rounded(SOFT,16));
        a.pad(v,14,0);a.add(panel,v,FILL,52,0);a.margin(v,20,6,20,6);
        return v;
    }
    private void edit(){
        LinearLayout panel=a.sheetContent("编辑个人资料");
        EditText username=input(panel,"用户名",name.getText().toString(),24);
        EditText bio=input(panel,"个性签名",a.sound().getString("localBio",""),80);
        TextView save=a.label("保存",16,ON_PRIMARY,true);save.setGravity(Gravity.CENTER);
        a.buttonBg(save,PRIMARY,22);a.add(panel,save,FILL,48,0);a.margin(save,20,12,20,10);
        Dialog dialog=a.presentSheet();
        save.setOnClickListener(v->{
            String user=username.getText().toString().trim();
            if(user.isEmpty()){username.setError("请输入用户名");return;}
            a.sound().edit().putString("localName",user).putString("localBio",bio.getText().toString().trim()).apply();
            dialog.dismiss();a.profileChanged();
        });
    }
}
