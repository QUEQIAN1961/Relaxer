package io.github.queqian1961.relaxer;

import android.view.*;
import android.widget.*;
import java.util.*;
import static io.github.queqian1961.relaxer.Tone.*;

/** Context actions operate on the visible list in display order, never on recycled row indices. */
final class SongSelection extends LinearLayout {
    enum Scope { HOME, CLOUD, LIBRARY, PLAYLIST, FAVORITES, HISTORY }
    private final MainActivity a;
    final LinearLayout top;
    private final TextView title,count,all;
    private String caption;
    private final LinearLayout actions;
    private final Set<Long> checked=new HashSet<>();
    private final LinkedHashMap<Long,Track> items=new LinkedHashMap<>();
    private Scope scope;
    private ListenList origin;
    private View downloadAction;

    SongSelection(MainActivity owner){
        super(owner);a=owner;
        setVisibility(GONE);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackground(a.rounded(BAR,0));
        top=a.row();top.setVisibility(GONE);
        title=a.label("",a.tablet()?23:18,INK,true);
        a.add(top,title,0,-1,1);
        count=a.label("",14,ACCENT,true);
        a.add(top,count,-2,44,0);a.margin(count,6,0,4,0);
        all=entry("全选",()->{
            if(checked.size()==items.size())checked.clear();else checked.addAll(items.keySet());
            refresh();
        });
        a.add(top,all,70,42,0);
        LinearLayout exit=a.row();a.buttonBg(exit,CLEAR,14);
        a.add(exit,a.glyph(R.drawable.close,INK),18,18,0);
        a.add(exit,a.label("退出",14,INK,true),-2,42,0);
        exit.setContentDescription(UiText.t("取消多选"));exit.setOnClickListener(v->close());
        exit.setGravity(Gravity.CENTER);a.add(top,exit,58,44,0);
        actions=a.row();a.pad(actions,6,0);
        a.add(this,actions,-1,a.tablet()?62:56,0);
    }
    TextView entry(String label,Runnable run){
        TextView button=a.label(label,14,ACCENT,true);
        button.setGravity(Gravity.CENTER);a.buttonBg(button,CLEAR,14);
        button.setOnClickListener(v->run.run());
        return button;
    }
    boolean active(){return scope!=null;}
    boolean matches(Scope target){return scope==target;}
    void start(Scope target,List<Track> songs,ListenList source,Track initial){
        if(active() || songs.isEmpty() || a.player()==null)return;
        a.dismissKeyboard();a.catalog().cancelSelection();
        scope=target;origin=source;
        for(Track t:songs)items.put(t.id,t);
        if(initial!=null && items.containsKey(initial.id))checked.add(initial.id);
        actions.removeAllViews();
        action(R.drawable.add_next,"下一首",INK,()->enqueue(true));
        action(R.drawable.playlists,"加入歌单",INK,()->{List<Track> list=take();a.addToList(list,"");});
        downloadAction=action(R.drawable.download,"下载",INK,()->a.player().downloadBatch(take()));
        if(target!=Scope.CLOUD && target!=Scope.HOME)
            action(R.drawable.trash,target==Scope.FAVORITES?"取消喜欢":"移除",DANGER,this::remove);
        action(R.drawable.more,"更多",INK,this::more);
        caption=a.selectionTitle();
        setPadding(a.dp(a.visibleRailWidth()),0,0,0);
        top.setPadding(a.dp(a.visibleRailWidth()+a.gutter()+16),0,a.dp(a.gutter()+8),0);
        top.setVisibility(VISIBLE);a.enter(top,0,-8);
        setVisibility(VISIBLE);
        refresh();a.updateChrome();a.enter(this,0,16);
    }
    static boolean canDownload(Track t){return t.cloudId>0 && t.platform!=MusicPlatform.QISHUI && t.platform!=MusicPlatform.APPLE;}
    private View action(int icon,String name,Tone tone,Runnable callback){
        LinearLayout button=a.column();button.setGravity(Gravity.CENTER);
        a.buttonBg(button,CLEAR,14);button.setContentDescription(name);
        a.add(button,a.glyph(icon,tone),21,21,0);
        TextView label=a.label(name,12,tone,false);label.setGravity(Gravity.CENTER);
        a.add(button,label,-1,23,0);
        button.setOnClickListener(v->{if(a.player()!=null && !checked.isEmpty())callback.run();});
        a.add(actions,button,0,-1,1);
        return button;
    }
    void reconcile(Scope target,List<Track> songs){
        if(scope!=target)return;
        items.clear();
        for(Track t:songs)items.put(t.id,t);
        checked.retainAll(items.keySet());
        if(items.isEmpty())close();else refresh();
    }
    boolean toggle(Track track){
        if(!active())return false;
        if(items.containsKey(track.id)){
            if(!checked.add(track.id))checked.remove(track.id);
            refresh();
        }
        return true;
    }
    private void refresh(){
        title.setText(caption+" · "+items.size()+UiText.t(" 首"));
        count.setText(UiText.t("已选 ")+checked.size());
        all.setText(checked.size()==items.size()?UiText.t("取消全选"):UiText.t("全选"));
        downloadAction.setVisibility(items.values().stream().anyMatch(SongSelection::canDownload)?VISIBLE:GONE);
        boolean download=false;
        for(long id:checked)if(canDownload(items.get(id))){download=true;break;}
        for(int i=0;i<actions.getChildCount();i++){
            View action=actions.getChildAt(i);
            boolean enabled=!checked.isEmpty() && (download || action!=downloadAction);
            action.setEnabled(enabled);action.setAlpha(enabled?1:.38f);
        }
        a.selectionChanged();
    }
    TextView marker(LinearLayout row){
        TextView mark=a.label("",15,ON_PRIMARY,true);
        mark.setGravity(Gravity.CENTER);mark.setVisibility(GONE);
        a.add(row,mark,24,24,0);a.margin(mark,10,0,12,0);
        return mark;
    }
    void bind(TextView mark,Track track){
        mark.setVisibility(active()?VISIBLE:GONE);
        if(!active())return;
        boolean on=checked.contains(track.id);
        mark.setText(on?"✓":"");mark.setSelected(on);
        mark.setContentDescription(on?UiText.t("已选"):UiText.t("未选"));
        mark.setBackground(a.checkCircle(on));
    }
    boolean close(){
        if(!active())return false;
        scope=null;origin=null;items.clear();checked.clear();
        top.animate().cancel();top.setVisibility(GONE);
        animate().cancel();setVisibility(GONE);
        a.selectionChanged();a.updateChrome();
        return true;
    }
    private List<Track> selected(){
        List<Track> list=new ArrayList<>();
        for(Track t:items.values())if(checked.contains(t.id))list.add(t);
        return list;
    }
    private List<Track> take(){List<Track> list=selected();close();return list;}
    private void enqueue(boolean next){
        ListenList source=origin;
        a.player().enqueueSongs(take(),next,source);
    }
    private void more(){
        LinearLayout panel=a.sheetContent("已选 "+checked.size()+" 首");
        a.option(panel,R.drawable.play,"播放所选",()->{
            ListenList source=origin;List<Track> list=take();
            a.player().playCatalog(list,list.get(0),true,source);
        });
        a.option(panel,R.drawable.queue,"加入队尾",()->enqueue(false));
        if(scope!=Scope.FAVORITES)a.option(panel,R.drawable.heart,"加入我喜欢",()->
                a.player().editSongs(take(),MusicLibrary.Edit.LIKE,0,"已加入我喜欢"));
        a.option(panel,R.drawable.automatic,"反选",()->{
            for(long id:items.keySet())if(!checked.add(id))checked.remove(id);
            refresh();
        });
        a.presentSheet();
    }
    private void remove(){
        List<Track> list=selected();
        int n=list.size();
        Scope target=scope;
        long playlist=origin==null?Playlist.NONE:origin.id;
        String action,detail;
        switch(target){
            case LIBRARY:action="从本地曲库移除";detail="保留设备原文件。关联的收藏、歌单记录、歌词和播放记录会一并移除。";break;
            case HISTORY:action="移除最近播放记录";detail="歌曲、歌单与播放次数保留。";break;
            case FAVORITES:action="取消喜欢";detail="歌曲和其他歌单保留。";break;
            case PLAYLIST:action="从这张歌单移除";detail="原曲和其他歌单保留。";break;
            default:return;
        }
        a.confirmRemoval(action+"（"+n+" 首）",detail,target==Scope.FAVORITES?"取消喜欢":"移除",()->{
            close();
            if(target==Scope.LIBRARY){
                Set<Long> ids=new HashSet<>();
                for(Track t:list)if(t.cloudId==0)ids.add(t.id);
                a.player().removeLocal(ids);
            }else if(target==Scope.HISTORY)a.player().hideRecent(list);
            else a.player().editSongs(list,target==Scope.PLAYLIST?MusicLibrary.Edit.REMOVE_MEMBER:MusicLibrary.Edit.UNLIKE,
                    playlist,"已处理 "+n+" 首");
        });
    }
}
