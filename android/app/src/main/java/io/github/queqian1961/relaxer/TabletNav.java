package io.github.queqian1961.relaxer;

import android.view.*;
import android.widget.*;
import static io.github.queqian1961.relaxer.Tone.*;

/** Permanent navigation for the browsing workspace. The player has its own full window. */
final class TabletNav extends LinearLayout {
    static final int CUSTOM=7;
    private final MainActivity a;
    private final boolean labels;
    private final LinearLayout[] links=new LinearLayout[CUSTOM+1];
    private final LinearLayout primary;
    private int selected=-1;

    TabletNav(MainActivity owner){
        super(owner);a=owner;labels=a.fullRail();
        setOrientation(VERTICAL);setBackground(a.rounded(BAR,0));
        a.pad(this,12,0);
        LinearLayout brand=a.row();
        ImageView mark=new ImageView(a);mark.setImageResource(R.drawable.mark);
        a.palette.icon(mark,ACCENT);a.add(brand,mark,32,32,0);
        if(labels){
            TextView name=a.label("Relaxer",22,INK,true);
            a.add(brand,name,0,48,1);a.margin(name,10,0,0,0);
            ImageView menu=new ImageView(a);menu.setImageResource(R.drawable.menu);
            a.palette.icon(menu,MUTED);a.add(brand,menu,21,21,0);a.pad(brand,10,0);
        }else brand.setGravity(Gravity.CENTER);
        brand.setContentDescription("打开侧栏");
        brand.setOnClickListener(a::showMenu);a.touchFeedback(brand,16);
        a.add(this,brand,-1,a.topHeight(),0);
        ScrollView scroller=new PressFeedback.Scroll(a);
        a.add(this,scroller,-1,0,1);
        LinearLayout pages=a.column();scroller.addView(pages);
        primary=a.column();a.add(pages,primary,-1,-2,0);
        for(int i=0;i<=DockPreferences.CUSTOM;i++){
            final int index=i==DockPreferences.CUSTOM?CUSTOM:i;
            links[index]=link(primary,a.dockIcon(i),a.dockTitle(i),()->a.tabletPage(index));
        }
        orderDock();
        divider(pages,"资料库");
        String[] names={"本地音乐","最近播放","我喜欢","下载记录"};
        int[] icons={R.drawable.library,R.drawable.history,R.drawable.heart,R.drawable.download};
        for(int i=0;i<names.length;i++){
            final int index=i+3;
            links[index]=link(pages,icons[i],names[i],()->a.tabletPage(index));
        }
        divider(pages,"工具");
        link(pages,R.drawable.add,"导入音乐",a::importMusic);
        link(pages,R.drawable.moon,"定时关闭",a::timeSheet);
        LinearLayout settings=link(this,R.drawable.settings,"设置",()->a.drawerSettings(SettingsView.ROOT));
        a.margin(settings,0,6,0,12);
    }
    private void divider(LinearLayout pages,String title){
        if(labels){
            TextView text=a.label(title,13,MUTED,true);
            a.add(pages,text,-1,32,0);a.margin(text,14,15,0,2);
        }else{
            View rule=new View(a);rule.setBackground(a.rounded(LINE,1));
            a.add(pages,rule,-1,1,0);a.margin(rule,8,12,8,12);
        }
    }
    private LinearLayout link(LinearLayout group,int icon,String title,Runnable click){
        LinearLayout row=a.row();
        ImageView glyph=new ImageView(a);glyph.setImageResource(icon);
        a.palette.icon(glyph,MUTED);a.add(row,glyph,23,23,0);
        if(labels){
            a.pad(row,14,0);
            TextView name=a.label(title,16,INK,true);
            a.add(row,name,0,-1,1);a.margin(name,14,0,0,0);
        }else{
            row.setGravity(Gravity.CENTER);
            row.setTooltipText(title);
        }
        row.setContentDescription(title);
        row.setOnClickListener(v->click.run());row.setFocusable(true);
        a.touchFeedback(row,15);
        a.add(group,row,-1,49,0);a.margin(row,0,2,0,2);
        return row;
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent event){
        return getAlpha()<1 || super.onInterceptTouchEvent(event);
    }
    void orderDock(){
        LinearLayout custom=links[CUSTOM];
        String title=a.dockTitle(DockPreferences.CUSTOM);
        custom.setContentDescription(title);
        if(labels)((TextView)custom.getChildAt(1)).setText(title);else custom.setTooltipText(title);
        primary.removeAllViews();
        for(int id:a.dockPrefs.order())primary.addView(links[id==DockPreferences.CUSTOM?CUSTOM:id]);
    }
    private int slot(int index){
        if(index<0)return -1;
        return index<3 || index==CUSTOM?primary.indexOfChild(links[index]):index+1;
    }
    int direction(int next){return Integer.compare(slot(next),slot(selected));}
    void select(int index){
        if(selected==index)return;
        selected=index;
        for(int i=0;i<links.length;i++){
            LinearLayout row=links[i];boolean on=i==index;
            row.setSelected(on);
            row.setBackground(on?a.rounded(SELECTED,15):null);
            a.palette.icon((ImageView)row.getChildAt(0),on?ACCENT:MUTED);
            if(labels)a.palette.text((TextView)row.getChildAt(1),on?ACCENT:INK);
        }
    }
}
