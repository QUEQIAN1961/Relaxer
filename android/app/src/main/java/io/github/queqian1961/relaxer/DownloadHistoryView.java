package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Primary navigation page. State is the ledger, not the lifetime of a sheet. */
final class DownloadHistoryView extends FrameLayout {
    private static final int FILL=-1,WRAP=-2;
    private final MainActivity a;
    private final ListView list;
    private final TextView empty;
    private final List<DownloadLedger.Entry> records=new ArrayList<>();
    private final BaseAdapter adapter;
    private int version=-1;
    private PlayerService player;
    private long keepId=AdapterView.INVALID_ROW_ID;
    private int keepIndex,keepOffset;
    DownloadHistoryView(MainActivity owner,Bundle saved){
        super(owner);a=owner;
        if(saved!=null){
            keepId=saved.getLong("downloadTopId",AdapterView.INVALID_ROW_ID);
            keepIndex=saved.getInt("downloadTopIndex");keepOffset=saved.getInt("downloadTopOffset");
        }
        list=new PressFeedback.Rows(a);
        list.setDivider(null);list.setSelector(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        list.setClipToPadding(false);
        list.setPadding(0,a.dp(4),0,a.dp(12));
        addView(list,new FrameLayout.LayoutParams(FILL,FILL));
        LinearLayout blank=a.column();blank.setGravity(Gravity.CENTER);
        ImageView glyph=new ImageView(a);glyph.setImageResource(R.drawable.download);a.palette.icon(glyph,ACCENT);
        a.add(blank,glyph,42,42,0);
        empty=a.label("正在读取下载记录…",18,INK,true);
        empty.setGravity(Gravity.CENTER);
        a.add(blank,empty,FILL,44,0);
        TextView note=a.label("成功、失败和取消的下载都会保留在这里",13,MUTED,false);
        note.setGravity(Gravity.CENTER);note.setSingleLine(false);
        a.add(blank,note,FILL,WRAP,0);
        a.pad(blank,20,18);addView(blank,new FrameLayout.LayoutParams(FILL,FILL));
        list.setEmptyView(blank);
        adapter=new BaseAdapter(){
            @Override public int getCount(){return records.size();}
            @Override public DownloadLedger.Entry getItem(int i){return records.get(i);}
            @Override public long getItemId(int i){return getItem(i).track.id;}
            @Override public boolean hasStableIds(){return true;}

            @Override public View getView(int i,View old,ViewGroup parent){
                RecordRow view=old instanceof RecordRow?(RecordRow)old:new RecordRow();
                view.bind(getItem(i));return view;
            }
        };
        list.setItemsCanFocus(true);
        list.setAdapter(adapter);
    }
    private void remember(){
        View first=list.getChildAt(0);
        int index=list.getFirstVisiblePosition();
        if(first!=null&&index<records.size()){
            keepId=records.get(index).track.id;
            keepIndex=index;
            keepOffset=first.getTop()-list.getPaddingTop();
        }
    }
    ListView scrollList(){return list;}
    void save(Bundle state){
        remember();
        state.putLong("downloadTopId",keepId);
        state.putInt("downloadTopIndex",keepIndex);state.putInt("downloadTopOffset",keepOffset);
    }
    void bind(PlayerService service){
        if(service==null||!service.ready())return;
        if(service==player&&version==service.downloadVersion())return;
        remember();player=service;version=service.downloadVersion();
        List<DownloadLedger.Entry> latest=service.downloads();
        boolean same=latest.size()==records.size();
        if(same)for(int i=0;i<latest.size();i++)if(latest.get(i)!=records.get(i)){same=false;break;}
        if(same){
            int first=list.getFirstVisiblePosition();
            for(int i=0;i<list.getChildCount()&&first+i<records.size();i++){
                View child=list.getChildAt(i);
                if(child instanceof RecordRow)((RecordRow)child).bind(records.get(first+i));
            }
        }else{
            records.clear();records.addAll(latest);adapter.notifyDataSetChanged();
            int index=Math.max(0,Math.min(keepIndex,records.size()-1));
            if(keepId!=AdapterView.INVALID_ROW_ID)for(int i=0;i<records.size();i++)
                if(records.get(i).track.id==keepId){index=i;break;}
            if(!records.isEmpty())list.setSelectionFromTop(index,keepOffset);
        }
        empty.setText(UiText.t("暂无下载记录"));
    }
    private final class RecordRow extends LinearLayout {
        private final TextView title=a.label("",16,INK,true), status=a.label("",13,MUTED,false);
        private final TextView artist=a.label("",14,MUTED,false);
        private final ImageView cover=a.image(9);
        private final DownloadGlyph glyph=new DownloadGlyph(a);
        private final TextView action=a.label("",14,ACCENT,true);
        private DownloadLedger.Entry shown;
        private DownloadLedger.State shownState;
        RecordRow(){
            super(a);setGravity(Gravity.CENTER_VERTICAL);setPadding(a.dp(18),a.dp(8),a.dp(16),a.dp(8));
            setMinimumHeight(a.dp(69));
            ImageView icon=new ImageView(a);
            icon.setImageDrawable(glyph);a.palette.bind(icon,View::invalidate);
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            a.add(this,cover,46,46,0);
            LinearLayout copy=a.column();a.add(this,copy,0,WRAP,1);a.margin(copy,12,0,12,0);
            a.add(copy,title,FILL,25,0);
            status.setSingleLine(false);status.setMaxLines(2);
            if(a.tablet()&&a.contentWidth()>=620){
                a.add(copy,artist,FILL,23,0);
                a.add(this,status,0,WRAP,1);a.margin(status,8,0,18,0);
            }else a.add(copy,status,FILL,WRAP,0);
            a.add(this,icon,24,24,0);a.margin(icon,0,0,8,0);
            action.setGravity(Gravity.CENTER);
            a.buttonBg(action,SELECTED,18);a.add(this,action,62,44,0);
            action.setOnClickListener(v->act(shown));
        }
        void bind(DownloadLedger.Entry entry){
            if(shown!=entry || shownState!=entry.state){
                a.sizeThumbnail(cover,entry.track,46);
                a.downloadCover(cover,entry);
                shownState=entry.state;
            }
            shown=entry;
            glyph.entry(entry);
            a.landscapeSongTitle(title,entry.track);
            if(artist.getParent()!=null)a.songCredit(artist,entry.track,entry.track.artist);
            int n=entry.percent();
            String name=entry.title();
            if(n>=0&&entry.state==DownloadLedger.State.RUNNING&&!entry.committing)name+=" "+n+"%";
            String line=ProviderBadge.join(name,entry.detail);
            if(!line.contentEquals(status.getText()))status.setText(line);
            String word=entry.state==DownloadLedger.State.COMPLETE?"打开":
                    entry.state==DownloadLedger.State.RUNNING||entry.state==DownloadLedger.State.QUEUED?"取消":"重试";
            if(!word.contentEquals(action.getText())){
                action.setText(word);
                action.setContentDescription(word+" "+entry.track.title);
            }else if(!Objects.equals(action.getContentDescription(),word+" "+entry.track.title))
                action.setContentDescription(word+" "+entry.track.title);
            action.setEnabled(!entry.committing);
        }
    }
    private void act(DownloadLedger.Entry entry){
        if(player==null||entry==null)return;
        switch(entry.state){
            case COMPLETE:
                Uri file=entry.uri;
                if(file!=null&&"content".equals(file.getScheme())){
                    try{a.startActivity(new Intent(Intent.ACTION_VIEW,file).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
                    catch(ActivityNotFoundException|SecurityException unavailable){a.notice("请在系统文件应用中打开下载文件");}
                }else a.notice("请在下载目录中打开文件");
                break;
            case RUNNING:case QUEUED:player.cancelDownload(entry);break;
            default:player.download(entry.track);
        }
    }
}

