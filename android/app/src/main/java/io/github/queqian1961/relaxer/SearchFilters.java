package io.github.queqian1961.relaxer;

import android.view.*;
import android.widget.*;
import java.util.*;
import static io.github.queqian1961.relaxer.Tone.*;

/** Keep the draft local to the sheet. Closing without applying preserves the list and scroll. */
final class SearchFilters {
    interface Apply { void run(MusicPlatform provider,int type,boolean merged); }
    private final MainActivity a;
    private final List<MusicPlatform> order;
    private final Apply apply;
    private final LinearLayout body;
    private final boolean defaultMerge;
    private MusicPlatform source;
    private int type;
    private boolean merge;
    SearchFilters(MainActivity a,List<MusicPlatform> order,MusicPlatform source,int type,boolean merge,Apply apply){
        this.a=a;this.order=order;this.source=source;this.type=type;this.merge=merge;this.apply=apply;
        body=a.column();defaultMerge=a.sound().getBoolean("mergeSongs",true);
    }
    private boolean supports(int kind){
        return source!=null?SearchMedia.supports(source,kind):order.stream().anyMatch(p->SearchMedia.supports(p,kind));
    }
    void show(){
        LinearLayout panel=a.sheetContent("筛选搜索结果");
        ScrollView scroll=new PressFeedback.Scroll(a);
        scroll.addView(body);a.pad(body,16,0);
        a.add(panel,scroll,-1,-2,1);
        LinearLayout actions=a.row();
        a.add(panel,actions,-1,52,0);a.margin(actions,16,12,16,0);
        TextView reset=button("重置",false,()->{
            source=null;type=supports(SearchMedia.ALL)?SearchMedia.ALL:SearchMedia.VIDEO;merge=defaultMerge;render();
        });
        TextView done=button("应用筛选",true,()->{a.dismissSheet();apply.run(source,type,merge);});
        a.palette.text(done,ON_PRIMARY);a.buttonBg(done,PRIMARY,21);
        a.add(actions,reset,0,46,1);a.add(actions,done,0,46,2);a.margin(done,10,0,0,0);
        render();a.presentSheet();
    }
    private TextView button(String title,boolean chosen,Runnable click){
        TextView v=a.label(title,14,chosen?ACCENT:INK,chosen);
        v.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        v.setGravity(Gravity.CENTER);v.setSelected(chosen);a.buttonBg(v,chosen?SELECTED:SOFT,17);
        v.setOnClickListener(view->click.run());return v;
    }
    private void grid(String title,List<TextView> buttons,int columns){
        TextView heading=a.label(title,15,INK,true);
        a.add(body,heading,-1,39,0);a.margin(heading,4,3,0,0);
        for(int i=0;i<buttons.size();i+=columns){
            LinearLayout row=a.row();a.add(body,row,-1,48,0);
            for(int j=0;j<columns;j++){
                View cell=i+j<buttons.size()?buttons.get(i+j):new Space(a);
                a.add(row,cell,0,41,1);a.margin(cell,3,0,3,0);
            }
        }
    }
    private void provider(List<TextView> cells,MusicPlatform p){
        TextView cell=button(p==null?"全部平台":p.title,source==p,()->{
            source=p;
            if(!supports(type))type=supports(SearchMedia.ALL)?SearchMedia.ALL:SearchMedia.VIDEO;
            render();
        });
        if(p!=null){
            a.mark(cell,a.getDrawable(a.platforms().icon(p)),false);
            a.pad(cell,7,0);
        }
        cells.add(cell);
    }
    private void render(){
        body.removeAllViews();
        int columns=a.getResources().getConfiguration().screenWidthDp<360?2:3;
        if(order.size()>1){
            List<TextView> sources=new ArrayList<>();
            provider(sources,null);
            for(MusicPlatform p:order)provider(sources,p);
            grid("音乐平台",sources,columns);
        }
        List<TextView> kinds=new ArrayList<>();
        for(int kind:SearchMedia.FILTERS){
            if(!supports(kind))continue;
            kinds.add(button(SearchMedia.NAMES[kind],kind==type,()->{type=kind;render();}));
        }
        grid("内容类型",kinds,columns);
        if(order.size()>1 && source==null && (type==SearchMedia.ALL || type==0 || type==SearchMedia.LYRIC))
            grid("同一首歌",Arrays.asList(button("合并同曲",merge,()->{merge=true;render();}),
                    button("分平台显示",!merge,()->{merge=false;render();})),2);
    }
}
