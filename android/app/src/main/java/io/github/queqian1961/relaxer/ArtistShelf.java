package io.github.queqian1961.relaxer;

import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.Consumer;
import static io.github.queqian1961.relaxer.Tone.*;

/** Each page is one full-width column. Only the current and adjacent covers are requested. */
final class ArtistShelf extends LinearLayout {
    private final MainActivity a;
    private final DiscoverView catalog;
    private final Consumer<CatalogItem> open;
    private final TextView viewAll,message;
    final Pages scroll;
    private final LinearLayout columns;
    private List<CatalogItem> albums=Collections.emptyList();
    private int page;
    ArtistShelf(MainActivity a,DiscoverView catalog,Consumer<CatalogItem> open,Runnable retry,Runnable all){
        super(a);this.a=a;this.catalog=catalog;this.open=open;
        setOrientation(VERTICAL);
        LinearLayout header=a.row();a.pad(header,18,0);a.add(this,header,-1,52,0);
        a.add(header,a.label("专辑",17,INK,true),0,-1,1);
        viewAll=a.label("查看全部",14,ACCENT,true);a.add(header,viewAll,-2,44,0);
        a.touchFeedback(viewAll,14);a.pad(viewAll,8,0);
        message=a.label("正在搜索…",14,MUTED,false);
        a.pad(message,18,0);a.add(this,message,-1,56,0);
        message.setOnClickListener(v->retry.run());
        columns=a.row();columns.setGravity(Gravity.TOP);
        scroll=new Pages();a.add(this,scroll,-1,-2,0);
        scroll.addView(columns,new FrameLayout.LayoutParams(-2,-2));
        viewAll.setOnClickListener(v->all.run());
        setPadding(0,0,0,a.dp(12));
    }
    int currentPage(){return page;}
    void bind(List<CatalogItem> data,boolean failed,int index){
        albums=data==null?Collections.emptyList():data;
        setMinimumHeight(data==null?a.dp(280):0);
        message.setVisibility(albums.isEmpty()?VISIBLE:GONE);
        message.setEnabled(failed);
        message.setText(UiText.t(failed?"平台暂时不可用，点按重试":data==null?"正在搜索…":"没有找到相关专辑"));
        scroll.setVisibility(albums.isEmpty()?GONE:VISIBLE);
        columns.removeAllViews();
        for(int i=0;i<albums.size();i+=3){
            LinearLayout column=a.column();
            column.setGravity(Gravity.TOP);
            columns.addView(column,new LinearLayout.LayoutParams(Math.max(1,scroll.getWidth()),a.dp(72*Math.min(3,albums.size()))));
        }
        viewAll.setVisibility(albums.isEmpty()?GONE:VISIBLE);
        page=Math.max(0,Math.min(index,columns.getChildCount()-1));
        showPage(page);scroll.restore=true;scroll.requestLayout();
    }
    private void showPage(int index){
        int pages=columns.getChildCount();
        if(index<0 || index>=pages)return;
        page=index;
        for(int i=Math.max(0,index-1);i<=Math.min(pages-1,index+1);i++){
            LinearLayout column=(LinearLayout)columns.getChildAt(i);
            if(column.getChildCount()>0)continue;
            for(int row=i*3;row<Math.min(albums.size(),i*3+3);row++)cell(column,albums.get(row));
        }
    }
    private void cell(LinearLayout column,CatalogItem album){
        LinearLayout cell=a.row();cell.setTag(album);
        a.touchFeedback(cell,15);a.add(column,cell,-1,72,0);a.pad(cell,16,0);
        ImageView cover=a.image(12);a.add(cell,cover,56,56,0);
        catalog.artwork(cover,album.cover,album.title,256);
        LinearLayout text=a.column();a.add(cell,text,0,-2,1);a.margin(text,12,0,6,0);
        TextView name=a.label("",16,INK,true);name.setText(album.title);
        TextView by=a.label("",13,MUTED,false);by.setText(album.subtitle);
        a.add(text,name,-1,25,0);a.add(text,by,-1,21,0);
        if(album.count>0){
            TextView count=a.label("",13,MUTED,false);
            count.setText(album.count+" "+UiText.t("首"));a.add(cell,count,-2,44,0);a.margin(count,0,0,5,0);
        }
        ImageButton heart=a.icon(R.drawable.outline,"收藏",null);
        a.add(cell,heart,46,48,0);a.catalogFavorites.heart(heart,album);
        cell.setOnClickListener(v->open.accept(album));
    }
    final class Pages extends HorizontalScrollView {
        boolean restore,flung;
        int start;
        Pages(){super(a);setHorizontalScrollBarEnabled(false);setOverScrollMode(OVER_SCROLL_NEVER);}
        @Override protected void onMeasure(int w,int h){
            int width=MeasureSpec.getSize(w);
            for(int i=0;i<columns.getChildCount();i++){
                View column=columns.getChildAt(i);
                if(column.getLayoutParams().width!=width){
                    column.getLayoutParams().width=width;column.forceLayout();restore=true;
                }
            }
            super.onMeasure(w,h);
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
            super.onLayout(changed,l,t,r,b);
            if(restore && getWidth()>0){restore=false;scrollTo(page*getWidth(),0);}
        }
        void go(int target){
            target=Math.max(0,Math.min(target,columns.getChildCount()-1));
            showPage(target);
            if(a.motion())smoothScrollTo(target*getWidth(),0);
            else scrollTo(target*getWidth(),0);
        }
        @Override public void fling(int velocity){
            flung=true;go(start+Integer.signum(velocity));
        }
        @Override public boolean dispatchTouchEvent(MotionEvent event){
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN){start=page;flung=false;}
            return super.dispatchTouchEvent(event);
        }
        @Override public boolean onTouchEvent(MotionEvent event){
            boolean result=super.onTouchEvent(event);
            int action=event.getActionMasked();
            if((action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL) && !flung && getWidth()>0){
                int dx=getScrollX()-start*getWidth();
                go(start+(Math.abs(dx)>getWidth()*.23f?Integer.signum(dx):0));
            }
            return result;
        }
    }
}
