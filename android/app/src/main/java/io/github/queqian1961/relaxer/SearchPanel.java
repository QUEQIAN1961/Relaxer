package io.github.queqian1961.relaxer;

import android.animation.*;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import org.json.*;
import static io.github.queqian1961.relaxer.Tone.*;

/** Search starts on the current page. Commit a term before changing navigation or doing any I/O. */
final class SearchPanel extends FrameLayout {
    private final MainActivity a;
    private final LinearLayout card,bar,body;
    private final Paint scrim=new Paint();
    private final SmoothShape pill;
    private int pillLeft;
    private int scrimTop=-1,scrimEnd=-1;
    private final ImageButton logo,back,go,clear;
    private final ImageView library;
    private final EditText input;
    private final ScrollView scroll;
    private View origin,underlay;
    private boolean local,allowLocal,closing;
    private float travel,vertical,underlayAlpha,originAlpha;
    private ValueAnimator motion;
    private final List<String> history=new ArrayList<>();
    private String key;
    private int batch;
    SearchPanel(MainActivity owner){
        super(owner);a=owner;
        setVisibility(GONE);
        setOnClickListener(v->dismiss());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setWillNotDraw(false);
        card=a.column();card.setClickable(true);
        // Align the pill in the toolbar before animating. A 52dp landscape
        // toolbar cannot accommodate two 7dp insets around a 48dp field.
        int inset=Math.max(0,Math.min(7,(a.topHeight()-48)/2));
        card.setPadding(a.dp(7),a.dp(inset),a.dp(7),a.dp(inset));
        card.setClipToPadding(false);
        LayoutParams layout=new LayoutParams(-1,-2,Gravity.TOP);
        layout.setMargins(a.dp(8),Math.max(0,a.dp((a.topHeight()-62)/2)),a.dp(8),0);
        addView(card,layout);
        pill=a.searchField();
        bar=new LinearLayout(a){
            @Override protected void onDraw(Canvas canvas){
                pill.setBounds(pillLeft,0,getWidth(),getHeight());
                pill.draw(canvas);
                super.onDraw(canvas);
            }
        };
        pill.backdrop(bar,SurfaceGlass.Layer.SEARCH);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setWillNotDraw(false);
        a.add(card,bar,-1,48,0);
        back=a.icon(R.drawable.back,"收起搜索",v->dismiss());a.add(bar,back,44,48,0);
        logo=a.platforms().button();a.add(bar,logo,44,48,0);a.pad(logo,9,11);
        library=new ImageView(a);library.setImageResource(R.drawable.library);
        a.palette.icon(library,ACCENT);a.pad(library,10,11);a.add(bar,library,44,48,0);
        input=new EditText(a);a.styleInput(input);a.palette.input(input);
        input.setBackground(null);input.setSingleLine();input.setTextSize(15);a.pad(input,2,0);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(320)});
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.setOnEditorActionListener((v,id,event)->{
            if(event==null || event.getAction()==KeyEvent.ACTION_DOWN)submit();
            return true;
        });
        a.add(bar,input,0,-1,1);
        clear=a.icon(R.drawable.close,"清空输入",v->{input.setText("");a.focusSearch(input);});
        a.pad(clear,6,12);a.add(bar,clear,32,44,0);
        input.addTextChangedListener(new TextWatcher(){
            public void afterTextChanged(Editable s){clear.setVisibility(s.length()>0?VISIBLE:GONE);}
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
        });
        go=a.icon(R.drawable.search,"搜索",v->submit());a.add(bar,go,48,48,0);
        scroll=new PressFeedback.Scroll(a);
        body=a.column();body.setPadding(a.dp(9),a.dp(5),a.dp(9),a.dp(10));scroll.addView(body);
        // Paint only the suggestion body. The pill has its own rounded background;
        // the inset around it must show the live native toolbar backdrop.
        scroll.setBackground(a.glassPanel(scroll,18,SurfaceGlass.Layer.SEARCH));
        scroll.setOutlineProvider(new ViewOutlineProvider(){
            @Override public void getOutline(View view,android.graphics.Outline out){
                int left=Math.max(0,Math.min(view.getWidth(),pillLeft));
                out.setRoundRect(left,0,view.getWidth(),view.getHeight(),a.dp(18));
            }
        });
        scroll.setClipToOutline(true);
        a.add(card,scroll,-1,-2,0);
        a.margin(scroll,0,compact()?4:7,0,0);
    }
    void refreshGlass(){bar.invalidate();scroll.invalidate();}
    boolean open(){return getVisibility()==VISIBLE;}
    void save(android.os.Bundle state){
        if(open() && !closing){
            state.putString("searchDraft",input.getText().toString());
            state.putBoolean("localDraft",local);
        }
    }
    void show(View from,View icon,boolean offline,boolean both,String draft){
        if(open())return;
        a.selection.close();
        a.catalog().cancelSelection();
        origin=icon;local=offline;allowLocal=both;
        closing=false;batch=0;travel=vertical=0f;
        setVisibility(VISIBLE);
        a.browserAccessible(false);
        input.setText(draft);input.setSelection(input.length());
        refresh();
        // Keep page titles in place under the moving pill. Only replace the two
        // search icons, or the existing input field when editing a result query.
        underlay=a.searchHasTitle(from)?a.searchButton(from):from;
        underlayAlpha=underlay.getAlpha();underlay.setAlpha(0);
        if(origin!=null){originAlpha=origin.getAlpha();origin.setAlpha(0);}
        logo.setTranslationX(0);logo.setTranslationY(0);
        library.setTranslationX(0);library.setTranslationY(0);
        bar.setTranslationY(0);
        LayoutParams margins=(LayoutParams)card.getLayoutParams();
        // Use the same content edges for the overlay and the submitted search.
        margins.leftMargin=a.dp(a.visibleRailWidth()+a.gutter()+a.searchInset())-card.getPaddingLeft();
        margins.rightMargin=a.dp(1+a.gutter());
        card.setLayoutParams(margins);
        frame(0f);
        // Measure both endpoints in window coordinates, including landscape insets.
        card.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            @Override public boolean onPreDraw(){
                if(closing || !open()){
                    card.getViewTreeObserver().removeOnPreDrawListener(this);
                    return true;
                }
                // Match the actual trigger, including toolbars with a trailing action.
                View source=a.searchButton(from);
                int[] start=new int[2],end=new int[2];
                source.getLocationInWindow(start);go.getLocationInWindow(end);
                int dx=start[0]-end[0]+Math.round((source.getWidth()-go.getWidth())/2f);
                if(Math.abs(dx)>1 && margins.rightMargin==a.dp(1+a.gutter())){
                    margins.rightMargin=Math.max(0,margins.rightMargin-dx);
                    card.setLayoutParams(margins);
                    return false;
                }
                card.getViewTreeObserver().removeOnPreDrawListener(this);
                bar.setTranslationY(Math.max(-card.getPaddingTop(),start[1]-end[1]+(source.getHeight()-go.getHeight())/2f));
                travel=Math.max(0,go.getLeft()-library.getRight());vertical=0;
                if(origin!=null && origin.isShown() && !local){
                    origin.getLocationInWindow(start);logo.getLocationInWindow(end);
                    travel=start[0]-end[0]+(origin.getWidth()-logo.getWidth())/2f;
                    vertical=start[1]-end[1]+(origin.getHeight()-logo.getHeight())/2f;
                }
                reveal(true);
                return true;
            }
        });
        a.focusSearch(input);
    }
    private void reveal(boolean opening){
        if(motion!=null)motion.cancel();
        float start=opening?0:fraction;
        if(!a.motion()){frame(opening?1:0);if(!opening)hide();return;}
        motion=ValueAnimator.ofFloat(start,opening?1:0);
        motion.setDuration(a.fullMotion()?(opening?325:245):140);
        motion.setInterpolator(new android.view.animation.PathInterpolator(.22f,.1f,.15f,1));
        motion.addUpdateListener(anim->frame((float)anim.getAnimatedValue()));
        if(!opening)motion.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator animator){hide();}
        });
        motion.start();
    }
    private float fraction;
    private void frame(float f){
        fraction=f;
        float offset=a.fullMotion()?1-f:0;
        // Only the leading edge travels. Make room for the back arrow as it fades in.
        float x=travel*offset;
        float reveal=Math.min(1f,f*1.65f);
        logo.setTranslationX(x);logo.setTranslationY(vertical*offset);
        library.setTranslationX(x);library.setAlpha(reveal);
        float leading=x+back.getWidth()*(1-reveal)*offset;
        pillLeft=Math.round(leading);
        pill.setAlpha(Math.round(255*Math.min(1f,f*3)));
        back.setTranslationX(leading);back.setAlpha(reveal);
        bar.invalidate();
        scroll.invalidateOutline();
        float textAlpha=Math.max(0,Math.min(1,(f-.55f)/.45f));
        input.setClipBounds(x>0?new android.graphics.Rect(Math.min(input.getWidth(),Math.round(x)),
                0,input.getWidth(),input.getHeight()):null);
        input.setAlpha(textAlpha);
        clear.setAlpha(textAlpha);
        scroll.setAlpha(Math.max(0,2*f-1));
        scroll.setTranslationY(-a.dp(12)*offset);
        invalidate();
        requestLayout();
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        // The scrim softens the results underlay without darkening the top
        // gradient or introducing a new horizontal edge around the pill.
        int top=card.getTop()+bar.getBottom();
        int alpha=Math.round(fraction*70);
        if(alpha==0||top>=getHeight())return;
        int end=Math.min(getHeight(),top+a.dp(32));
        if(top!=scrimTop||end!=scrimEnd){
            scrimTop=top;scrimEnd=end;
            scrim.setShader(new android.graphics.LinearGradient(0,top,0,end,
                    0x00070c18,0xff070c18,android.graphics.Shader.TileMode.CLAMP));
        }
        scrim.setAlpha(alpha);
        canvas.drawRect(0,top,getWidth(),getHeight(),scrim);
    }
    @Override protected void onMeasure(int w,int h){
        super.onMeasure(w,h);
        if(open() && fraction<1 && a.fullMotion()){
            int extent=card.getMeasuredHeight(),min=Math.min(extent,card.getPaddingTop()+a.dp(48)+card.getPaddingBottom());
            card.measure(MeasureSpec.makeMeasureSpec(card.getMeasuredWidth(),MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(min+Math.round((extent-min)*fraction),MeasureSpec.EXACTLY));
        }
    }
    boolean dismiss(){
        if(!open())return false;
        if(!closing){
            closing=true;input.clearFocus();a.dismissKeyboard();reveal(false);
        }
        return true;
    }
    private void hide(){
        if(underlay!=null)underlay.setAlpha(underlayAlpha);
        if(origin!=null)origin.setAlpha(originAlpha);
        underlay=origin=null;
        bar.setTranslationY(0);pillLeft=0;
        input.clearFocus();setVisibility(GONE);fraction=0;
        a.browserAccessible(true);
    }
    void dispose(){if(motion!=null)motion.cancel();hide();}
    void refresh(){
        if(!open())return;
        logo.setVisibility(local?GONE:VISIBLE);
        library.setVisibility(local?VISIBLE:GONE);
        input.setHint(local?UiText.t("歌曲、歌手或专辑"):FusionSearch.on(a.sound())?UiText.t("融合搜索"):a.platform()==MusicPlatform.BILIBILI?UiText.t("视频或 BV 号"):a.platform().additional()?UiText.t("歌名或分享链接"):UiText.t("搜索")+a.platform().title);
        key="recentSearch."+(local?"local":FusionSearch.on(a.sound())?"fusion":a.platform().name());
        history.clear();
        try{
            JSONArray terms=new JSONArray(a.sound().getString(key,"[]"));
            for(int i=0;i<terms.length() && i<12;i++)history.add(terms.getString(i));
        }catch(JSONException invalid){history.clear();}
        populate();
    }
    private void save(){a.sound().edit().putString(key,new JSONArray(history).toString()).apply();}
    private void submit(){
        if(closing || !open())return;
        String text=input.getText().toString().trim();
        if(text.isEmpty()){a.focusSearch(input);return;}
        MusicShare shared=local?null:MusicShare.parse(text);
        if(shared!=null && shared.provider!=a.platform()){
            dismiss();a.acceptShare(shared);return;
        }
        if(shared!=null || local || !text.contains("://")){
            String term=shared==null?text:shared.link;
            history.removeIf(item->item.equalsIgnoreCase(term));
            history.add(0,term);
            if(history.size()>12)history.remove(history.size()-1);
            save();
        }
        if(motion!=null)motion.cancel();
        hide();
        a.runSearch(shared==null?text:shared.link,local);
    }
    private TextView action(LinearLayout row,String label,Runnable onTap){
        TextView t=a.label(label,13,ACCENT,true);a.pad(t,8,0);
        a.buttonBg(t,CLEAR,15);a.add(row,t,-2,38,0);
        t.setOnClickListener(v->onTap.run());
        return t;
    }
    private LinearLayout section(String title){
        LinearLayout line=a.row();
        a.add(body,line,-1,compact()?38:43,0);a.add(line,a.label(title,16,INK,true),0,-1,1);
        return line;
    }
    private boolean compact(){return a.landscape()&&!a.tablet();}
    private void populate(){
        body.removeAllViews();scroll.scrollTo(0,0);
        if(!compact() && !local && a.platform().additional()){
            String hint=a.platform()==MusicPlatform.QISHUI?"汽水公开曲库 · 支持歌曲和歌单分享链接":"酷狗公开曲库 · 支持歌曲分享链接";
            a.add(body,a.label(hint,13,MUTED,false),-1,32,0);
        }
        LinearLayout recent=section("搜索历史");
        if(!history.isEmpty()){
            ImageButton trash=a.icon(R.drawable.trash,"清空搜索历史",v->{
                history.clear();save();populate();
            });
            a.palette.icon(trash,MUTED);a.pad(trash,11,10);a.add(recent,trash,40,40,0);
        }
        if(allowLocal)action(recent,local?"搜线上":"搜本地",()->{local=!local;batch=0;refresh();a.focusSearch(input);});
        if(history.isEmpty())a.add(body,a.label("暂无搜索记录",13,MUTED,false),-1,32,0);
        else chips(history,true);
        LinearLayout suggest=section("推荐搜索");
        List<String> choices=a.suggestions(local);
        if(choices.size()>6)action(suggest,"换一批",()->{batch++;populate();a.enter(body.getChildAt(body.getChildCount()-1),0,5);});
        if(choices.isEmpty())a.add(body,a.label("导入音乐后会显示本地推荐",13,MUTED,false),-1,32,0);
        else{
            Collections.rotate(choices,-6*batch);
            chips(choices.subList(0,Math.min(6,choices.size())),false);
        }
    }
    private void chips(List<String> terms,boolean recent){
        Flow group=new Flow();a.add(body,group,-1,-2,0);
        for(String text:terms){
            TextView chip=a.label(text,14,INK,false);
            a.pad(chip,13,0);a.buttonBg(chip,SOFT,18);
            chip.setOnClickListener(v->{input.setText(text);submit();});
            if(recent)chip.setOnLongClickListener(v->{history.remove(text);save();populate();return true;});
            group.addView(chip,new ViewGroup.LayoutParams(-2,a.dp(compact()?32:36)));
        }
    }
    private final class Flow extends ViewGroup{
        Flow(){super(SearchPanel.this.a);}
        @Override protected void onMeasure(int w,int h){
            int width=MeasureSpec.getSize(w);
            for(int i=0;i<getChildCount();i++)measureChild(getChildAt(i),w,h);
            setMeasuredDimension(width,arrange(width,false));
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){arrange(r-l,true);}
        private int arrange(int width,boolean layout){
            int x=0,y=0,gap=a.dp(8),height=a.dp(compact()?32:36);
            for(int i=0;i<getChildCount();i++){
                View v=getChildAt(i);
                int w=v.getMeasuredWidth();
                if(x>0 && x+w>width){x=0;y+=height+gap;}
                if(layout)v.layout(x,y,x+w,y+height);
                x+=w+gap;
            }
            return y+height;
        }
    }
}
