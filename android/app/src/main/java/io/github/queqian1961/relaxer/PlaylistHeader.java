package io.github.queqian1961.relaxer;

import android.annotation.TargetApi;
import android.database.DataSetObserver;
import android.graphics.*;
import android.os.Build;
import android.view.*;
import android.widget.*;
import java.util.ArrayDeque;
import java.util.function.Predicate;

/** Only the original toolbar receives a backdrop. The list, its hit targets and
 * toolbar foreground remain in their existing layout and paint normally. */
final class PlaylistHeader extends LinearLayout {
    // A single transparent sibling under the browser lets this exact same sampled strip
    // span the status bar. No additional capture, overlay bitmap or second blur pass.
    static final class Band extends View {
        private final MainActivity owner;
        private final int[] origin=new int[2],location=new int[2];
        private PlaylistHeader active;
        private int inset,offset;
        Band(MainActivity a){
            super(a);owner=a;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        void inset(int value){
            if(inset==value)return;
            inset=value;
            FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)getLayoutParams();
            lp.height=value+owner.dp(owner.topHeight());lp.topMargin=-value;
            setLayoutParams(lp);invalidate();
        }
        void release(PlaylistHeader header){
            if(active==header){active=null;invalidate();header.invalidate();}
        }
        void align(PlaylistHeader bar){
            boolean pill=bar.getBackground() instanceof SmoothShape;
            if(!bar.frosted || !bar.isShown() || !owner.mayPaintFrost(bar)
                    || (pill?!owner.separated() || bar.viewport==null:bar.getHeight()!=owner.dp(owner.topHeight()))){
                release(bar);return;
            }
            getLocationInWindow(origin);
            View anchor=pill?bar.viewport:bar;
            anchor.getLocationInWindow(location);
            int x=location[0]-origin[0];
            if(location[1]-origin[1]!=(pill?getHeight():inset) || x<0 || x+anchor.getWidth()>getWidth()){
                release(bar);return;
            }
            float opacity=1;
            for(View v=bar;v.getParent() instanceof View && v.getParent()!=getParent();v=(View)v.getParent())
                opacity*=v.getAlpha();
            if(getAlpha()!=opacity)setAlpha(opacity);
            if(active!=bar || x!=offset){
                active=bar;offset=x;invalidate();bar.invalidate();
            }
        }
        @Override protected void onDraw(Canvas canvas){
            if(active==null || !active.isShown())return;
            int save=canvas.save();
            canvas.translate(offset,0);
            active.paintFrost(canvas,inset);
            canvas.restoreToCount(save);
        }
    }
    @Override public void invalidate(){
        super.invalidate();
        if(a!=null && a.frostBand!=null && a.frostBand.active==this)a.frostBand.invalidate();
    }
    private final MainActivity a;
    private final int[] here=new int[2], listAt=new int[2], rowAt=new int[2];
    private final Paint lowCost=new Paint(Paint.DITHER_FLAG);
    /** Explicit support only for adapters with side-effect-free, exact row binding. */
    interface PreviewSource {
        default boolean canFrostPreview(Object row,Object successor){
            return row instanceof Track && successor instanceof Track;
        }
        View bindFrostPreview(int position, View recycled);
    }
    private static final int NEARBY=5, RETAINED=7, PREVIEWS=4, OVERSCAN_DP=81;
    private final ArrayDeque<RecentRow> recent=new ArrayDeque<>(RETAINED);
    private final ArrayDeque<RecentRow> previews=new ArrayDeque<>(PREVIEWS);
    private View previewView;
    private final int[] nearPositions=new int[NEARBY],nearTops=new int[NEARBY];
    private final Object[] nearItems=new Object[NEARBY];
    private int nearCount;
    private ViewTreeObserver observed;
    private View viewport,entrance;
    private PressFeedback.Stretch stretch;
    boolean sharesEdge(){
        getLocationInWindow(alignmentHeader);
        viewport.getLocationInWindow(alignmentSource);
        return alignmentHeader[1]+getHeight()==alignmentSource[1]+sourceClipTop();
    }
    private void syncStretch(){
        PressFeedback.Stretch next=frosted && isAttachedToWindow()?PressFeedback.Stretch.of(viewport):null;
        if(next==stretch)return;
        if(stretch!=null)stretch.detach(this);
        stretch=next;
        if(stretch!=null)stretch.attach(this);
    }
    private final int[] paneAt=new int[2];
    private final float[] entranceMatrix=new float[9];
    private float frameOpacity=1;
    private ListView source;
    boolean compactFrost;
    private ScrollView scrollSource;
    private View content;
    private int homeBleed;
    private ListAdapter adapter;
    private Predicate<View> song;
    private boolean frosted, hardwareUnavailable;
    private int fadeHeight, fadeColor;
    private Hardware hardware;
    private final int[] alignmentHeader=new int[2],alignmentSource=new int[2],alignmentChild=new int[2];
    private final ViewTreeObserver.OnPreDrawListener alignment=this::alignBeforeDraw;
    private final DataSetObserver rowChanges=new DataSetObserver(){
        @Override public void onChanged(){rowsChanged();}
        @Override public void onInvalidated(){rowsChanged();}
    };
    private boolean adapterObserved,frameUsable;
    private View frameFirst;
    private int frameX,frameY,frameChildX,frameChildY,frameFirstHeight,framePosition=-1,frameWidth,frameClipY;
    private void rowsChanged(){
        recent.clear();
        resetAnchor();
        invalidate();
    }
    private void resetAnchor(){
        previews.clear();
        frameFirst=null;framePosition=-1;frameUsable=false;
        for(int i=0;i<nearCount;i++)nearItems[i]=null;
        nearCount=0;
    }
    private View firstSourceView(){return source!=null?source.getChildAt(0):content;}
    private int sourceClipTop(){
        if(source!=null)return source.getClipToPadding()?source.getListPaddingTop():0;
        return scrollSource!=null&&scrollSource.getClipToPadding()?viewport.getPaddingTop():0;
    }
    private static boolean noLegacyAnimation(View view){
        android.view.animation.Animation animation=view.getAnimation();
        return animation==null||animation.hasEnded();
    }
    private static boolean atIdentity(View v){
        return v!=null&&v.getAlpha()>=.999f&&v.getMatrix().isIdentity()&&noLegacyAnimation(v);
    }
    private boolean alignedSource(View first){
        if(first==null||!accepts(first)||!atIdentity(first))return false;
        if(entrance==null)return atIdentity(viewport);
        for(View v=viewport;v!=entrance;){
            if(!atIdentity(v)||!(v.getParent() instanceof View))return false;
            v=(View)v.getParent();
        }
        // Only the app's coordinated entrance may be sampled in flight,
        // and only in the one coordinate space we can register exactly.
        if(!entrance.isShown()||!noLegacyAnimation(entrance)||entrance.getAlpha()<=0)return false;
        entrance.getMatrix().getValues(entranceMatrix);
        return entranceMatrix[Matrix.MSCALE_X]==1&&entranceMatrix[Matrix.MSCALE_Y]==1&&
                entranceMatrix[Matrix.MSKEW_X]==0&&entranceMatrix[Matrix.MSKEW_Y]==0&&
                entranceMatrix[Matrix.MPERSP_0]==0&&entranceMatrix[Matrix.MPERSP_1]==0&&
                entranceMatrix[Matrix.MPERSP_2]==1&&
                entranceMatrix[Matrix.MTRANS_X]==entrance.getTranslationX()&&
                entranceMatrix[Matrix.MTRANS_Y]==entrance.getTranslationY();
    }
    boolean sourceEntrance(View view,boolean running){
        if(!running){
            if(entrance!=view)return false;
            entrance=null;invalidate();return true;
        }
        if(!frosted||Build.VERSION.SDK_INT<33||!within(viewport,view)||within(this,view))return false;
        // A parent containing both the header and its list already moves
        // them together; it must not apply its opacity a second time.
        entrance=view;
        recent.clear();resetAnchor();invalidate();
        return true;
    }
    void entranceFrame(View view){
        if(entrance==view&&isShown())invalidate();
    }
    private boolean alignBeforeDraw(){
        a.frostBand.align(this);
        if(!frosted||!isShown()||viewport==null||!viewport.isShown())return true;
        refreshAdapter();
        View first=firstSourceView();
        if(!a.mayPaintFrost(this)||!alignedSource(first)){
            if(frameUsable){
                recent.clear();resetAnchor();invalidate();
            }
            return true;
        }
        getLocationInWindow(alignmentHeader);
        viewport.getLocationInWindow(alignmentSource);
        first.getLocationInWindow(alignmentChild);
        int vx=alignmentSource[0]-alignmentHeader[0],vy=alignmentSource[1]-alignmentHeader[1];
        int cx=alignmentChild[0]-alignmentHeader[0],cy=alignmentChild[1]-alignmentHeader[1];
        int pos=source==null?-1:source.getFirstVisiblePosition(),clip=vy+sourceClipTop(),w=viewport.getWidth();
        float opacity=entrance==null?1:entrance.getAlpha();
        if(!frameUsable||frameFirst!=first||vx!=frameX||vy!=frameY||cx!=frameChildX||cy!=frameChildY
                ||pos!=framePosition||w!=frameWidth||clip!=frameClipY||frameFirstHeight!=first.getHeight()||
                opacity!=frameOpacity){
            // Current live coordinates are the clock. When the first position
            // advances or reverses, prove continuity from a row actually mounted
            // before and after the movement, not from an arbitrary stale index.
            if(source!=null && (!frameUsable||w!=frameWidth||clip-vy!=frameClipY-frameY||
                    !continuousWindow(pos)))recent.clear();
            frameUsable=true;frameFirst=first;framePosition=pos;frameFirstHeight=first.getHeight();
            frameX=vx;frameY=vy;frameChildX=cx;frameChildY=cy;frameClipY=clip;frameWidth=w;frameOpacity=opacity;
            if(source!=null)trackWindow(pos);
            invalidate();
        }
        return true;
    }
    private Object rowKey(int position){
        if(adapter==null||position<0||position>=adapter.getCount())return null;
        Object item=adapter.getItem(position);
        if(item!=null)return item;
        // Fixed ListView headers may intentionally have null application data.
        // A fixed header has one stable owner and index for this adapter epoch.
        if(adapter instanceof HeaderViewListAdapter &&
                position<((HeaderViewListAdapter)adapter).getHeadersCount())return adapter;
        return null;
    }
    private boolean continuousWindow(int position){
        if(position<0||framePosition<0||nearCount==0||adapter==null)return false;
        int count=Math.min(NEARBY,source.getChildCount());
        for(int i=0;i<count;i++){
            int herePosition=position+i;
            Object key=rowKey(herePosition);
            if(key==null)continue;
            for(int j=0;j<nearCount;j++)if(herePosition==nearPositions[j] && key==nearItems[j]){
                int travel=nearTops[j]-source.getChildAt(i).getTop();
                if(Math.abs(travel)>a.dp(155))return false;
                return position==framePosition || (position>framePosition?travel>=-1:travel<=1);
            }
        }
        return false;
    }
    private void trackWindow(int position){
        for(int i=0;i<nearCount;i++)nearItems[i]=null;
        nearCount=Math.min(NEARBY,source.getChildCount());
        for(int i=0;i<nearCount;i++){
            nearPositions[i]=position+i;
            nearTops[i]=source.getChildAt(i).getTop();
            nearItems[i]=rowKey(nearPositions[i]);
        }
    }
    private void refreshAdapter(){
        ListAdapter next=source==null?null:source.getAdapter();
        if(adapter!=next){
            if(adapterObserved)adapter.unregisterDataSetObserver(rowChanges);
            adapter=next;adapterObserved=false;recent.clear();resetAnchor();
        }
        if(adapter!=null && !adapterObserved && observed!=null){
            adapter.registerDataSetObserver(rowChanges);adapterObserved=true;
        }
    }
    private static boolean within(View child,View owner){
        if(child==null||owner==null)return false;
        for(View current=child;current!=null;){
            if(current==owner)return true;
            ViewParent up=current.getParent();
            current=up instanceof View?(View)up:null;
        }
        return false;
    }
    void sourceVisualChanged(View changed,boolean motion){
        if(!frosted||!isShown()||!within(changed,viewport))return;
        if(motion){
            recent.clear();resetAnchor();
        }else if(source!=null){
            int length=Math.min(4,source.getChildCount()),first=source.getFirstVisiblePosition();
            for(int i=0;i<length;i++)if(within(changed,source.getChildAt(i))){
                int position=first+i;
                recent.removeIf(saved->saved.position==position);
                previews.removeIf(saved->saved.position==position);
                break;
            }
        }
        invalidate();
    }
    boolean artworkCrosses(View art){
        if(!frosted||!isShown()||!art.isShown()||!within(art,viewport)||!a.mayPaintFrost(this))return false;
        getLocationInWindow(alignmentHeader);
        art.getLocationInWindow(alignmentChild);
        int clip=alignmentHeader[1]+getHeight();
        return alignmentChild[1]<clip && alignmentChild[1]+art.getHeight()>clip;
    }
    PlaylistHeader(MainActivity owner){
        super(owner);a=owner;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setWillNotDraw(false);
        a.palette.bind(this,View::invalidate);
    }
    // Extend just the toolbar surface. The scrolling viewport and hit targets stay inset.
    void extendSurface(int gutter){
        if(gutter==0)return;
        homeBleed=gutter;
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)getLayoutParams();
        lp.leftMargin=lp.rightMargin=-gutter;
        setLayoutParams(lp);
        setPadding(getPaddingLeft()+gutter,0,getPaddingRight()+gutter,0);
    }
    void bind(ListView list,Predicate<View> matcher){
        if(viewport==list && source==list && song==matcher)return;
        if(viewport!=list)entrance=null;
        viewport=list;source=list;scrollSource=null;content=null;song=matcher;syncStretch();
        refreshAdapter();recent.clear();resetAnchor();invalidate();
    }
    void bindScroll(ScrollView scrolling,View body){bindScroll(scrolling,body,0);}
    void bindScroll(ScrollView scrolling,View body,int homeBleedPx){
        if(viewport==scrolling && scrollSource==scrolling && content==body && homeBleed==homeBleedPx)return;
        homeBleed=homeBleedPx;
        if(viewport!=scrolling)entrance=null;
        viewport=scrolling;scrollSource=scrolling;content=body;source=null;syncStretch();
        song=null;refreshAdapter();recent.clear();resetAnchor();invalidate();
    }
    private boolean accepts(View row){return song==null||song.test(row);}
    private void observe(){
        syncStretch();
        if(frosted && isAttachedToWindow() && observed==null){
            observed=getViewTreeObserver();observed.addOnPreDrawListener(alignment);refreshAdapter();
        }else if(!frosted)unobserve();
    }
    private void unobserve(){
        if(stretch!=null){stretch.detach(this);stretch=null;}
        if(observed!=null && observed.isAlive())observed.removeOnPreDrawListener(alignment);
        observed=null;
        if(adapterObserved){adapter.unregisterDataSetObserver(rowChanges);adapterObserved=false;}
    }
    void setFrosted(boolean next){
        if(frosted==next)return;
        frosted=next;
        resetAnchor();observe();
        if(!next){
            a.frostBand.release(this);
            recent.clear();previewView=null;entrance=null;
            if(hardware!=null)hardware.clear();
        }
        invalidate();
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        observe();
    }
    @Override protected void onDetachedFromWindow(){
        a.frostBand.release(this);
        unobserve();
        recent.clear();previews.clear();previewView=null;entrance=null;
        if(hardware!=null)hardware.clear();
        super.onDetachedFromWindow();
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        // A result pill samples the band in its own clipped background.
        if(a.frostBand.active!=this && !(getBackground() instanceof SmoothShape))paintFrost(canvas,0);
    }
    private void paintFrost(Canvas canvas,int status){
        boolean pill=getBackground() instanceof SmoothShape;
        int width=pill && viewport!=null?viewport.getWidth():getWidth();
        int height=pill?a.frostBand.getHeight():getHeight()+status;
        if(!frosted || width<=0 || height<=0 || viewport==null || !viewport.isShown() || !a.mayPaintFrost(this))return;
        final View first;
        final int position,clipTop;
        if(source!=null){
            first=source.getChildAt(0);
            if(!alignedSource(first)){recent.clear();return;}
            refreshAdapter();
            position=source.getFirstVisiblePosition();
            if(adapter==null || position<0 || position>=adapter.getCount())return;
            clipTop=source.getClipToPadding()?source.getListPaddingTop():0;
        }else{
            if(scrollSource.getScrollY()<=0 || !alignedSource(content))return;
            first=content;
            position=-1;
            clipTop=scrollSource.getClipToPadding()?scrollSource.getPaddingTop():0;
        }
        viewport.getLocationInWindow(listAt);
        if(pill){
            here[0]=listAt[0];here[1]=listAt[1]-height;
        }else{
            getLocationInWindow(here);here[1]-=status;
        }
        first.getLocationInWindow(rowAt);
        int offset=listAt[0]-here[0], firstX=rowAt[0]-here[0], firstY=rowAt[1]-here[1];
        int clipY=listAt[1]-here[1]+clipTop;
        int left=Math.max(0,offset),right=Math.min(width,offset+viewport.getWidth());
        float opacity=1,subpixelX=0,subpixelY=0;
        int restingEdge=clipY;
        if(entrance!=null){
            opacity=entrance.getAlpha();
            float tx=entrance.getTranslationX(),ty=entrance.getTranslationY();
            subpixelX=tx-Math.round(tx);subpixelY=ty-Math.round(ty);
            restingEdge-=Math.round(ty);
            // The source travels within its existing parent pane. A leftward
            // slide must not let its sampled pixels spill into an inspector.
            for(ViewParent p=viewport.getParent();p instanceof ViewGroup;p=p.getParent()){
                ViewGroup owner=(ViewGroup)p;
                if(within(this,owner))break;
                if(!owner.getClipChildren())continue;
                owner.getLocationInWindow(paneAt);
                int x=paneAt[0]-here[0],y=paneAt[1]-here[1];
                boolean padded=owner.getClipToPadding();
                left=Math.max(left,x+(padded?owner.getPaddingLeft():0));
                right=Math.min(right,x+owner.getWidth()-(padded?owner.getPaddingRight():0));
                clipY=Math.max(clipY,y+(padded?owner.getPaddingTop():0));
            }
        }
        int hidden=Math.max(0,clipY-firstY);
        if(position<=0 && hidden==0 && (stretch==null || !stretch.crossesEdge()))return;
        // Fade the tint on first scroll. Keep shared boundary pixels at native opacity.
        float delta=position>0?1f:Math.min(1f,hidden/(float)Math.max(1,a.dp(40)));
        float reveal=delta*delta*(3-2*delta);
        // Existing toolbar/viewport overlap determines the blur profile,
        // not a transient translation that would switch its edge to a gap.
        boolean contiguous=restingEdge==height;
        if(!contiguous)opacity*=reveal;
        if(left>=right)return;

        boolean useGpu=Build.VERSION.SDK_INT>=33 && canvas.isHardwareAccelerated() && a.motion() && !hardwareUnavailable;
        if(useGpu && position>=0){
            rememberWindow(position,hidden);
            // A playback controls row can separate the viewport from the toolbar.
            // Reconstruct its predecessors as well, at their real positions.
            preparePreceding(position,firstY,clipY,first);
        }
        boolean hasPreceding=position>0&&priorRow(position,firstY,clipY)!=null;
        // At an exact row boundary the pull can carry the first live row
        // into the header even when this adapter has no preceding preview.
        boolean pulling=stretch!=null && stretch.crossesEdge();
        if((hidden==0 || firstY>=height) && !hasPreceding && !pulling)return;
        // Never borrow pixels from an adjacent inspector, rail or album pane.
        // A split pane may touch only one of the outer gutters.
        int paintLeft=left<=homeBleed?0:left;
        int paintRight=width-right<=homeBleed?width:right;
        int save=canvas.save();
        canvas.clipRect(paintLeft,0,paintRight,height);
        boolean drawn=false;
        if(useGpu){
            try{
                if(hardware==null)hardware=new Hardware(a.getResources().getDisplayMetrics().density);
                hardware.draw(canvas,left,right,paintLeft,paintRight,height,firstX,firstY,position,clipY,contiguous,opacity,subpixelX,subpixelY);
                drawn=true;
            }catch(IllegalArgumentException|IllegalStateException unavailable){
                hardwareUnavailable=true;
                recent.clear();previews.clear();previewView=null;
                if(hardware!=null)hardware.clear();
            }
        }
        if(!drawn && firstY<height){
            // On old Android or when effects are disabled, don't paint a
            // translucent duplicate cover against the native opaque cover.
            int rgb=a.palette.color(Tone.INK)&0xffffff;
            if(fadeHeight!=height||fadeColor!=rgb){
                fadeHeight=height;fadeColor=rgb;
                lowCost.setShader(new LinearGradient(0,0,0,height,
                        new int[]{rgb|0x17000000,rgb|0x08000000,rgb},new float[]{0,.54f,1},Shader.TileMode.CLAMP));
            }
            lowCost.setAlpha(Math.round(255*opacity*(contiguous?reveal:1)));
            canvas.drawRect(paintLeft,0,paintRight,height,lowCost);
        }
        canvas.restoreToCount(save);
    }
    /**
     * Retain immutable native draw operations while a row is actually mounted.
     * Each record includes its observed successor and separation, including any
     * real divider. The live successor supplies the old row's position after
     * it is recycled; no guessed first-row coordinates or reveal threshold.
     */
    private void rememberWindow(int position,int hidden){
        int count=Math.min(3,source.getChildCount()-1);
        for(int i=0;i<count;i++){
            View child=source.getChildAt(i),successor=source.getChildAt(i+1);
            if(!accepts(child)||child.isPressed()||!atIdentity(child)||!atIdentity(successor))continue;
            Object row=rowKey(position+i),next=rowKey(position+i+1);
            int height=child.getHeight(),width=child.getWidth(),gap=successor.getTop()-child.getBottom();
            if(row==null||next==null||height<=0||width<=0||gap<0||gap>a.dp(24))continue;
            int stage=i==0 && hidden>=height*.60f?1:0;
            remember(position+i,row,next,child,width,height,gap,stage);
        }
    }
    private void remember(int pos,Object key,Object successor,View view,int width,int height,int gap,int stage){
        RecentRow saved=retained(pos,key,successor);
        int localLeft=view.getLeft();
        if(saved!=null && saved.stage>=stage && saved.width==width && saved.height==height &&
                saved.gap==gap && saved.localLeft==localLeft)return;
        if(saved!=null)recent.remove(saved);
        Picture picture=record(view,width,height);
        if(recent.size()==RETAINED)recent.removeFirst();
        recent.addLast(new RecentRow(pos,key,successor,width,height,localLeft,gap,stage,picture));
    }
    private static Picture record(View view,int width,int height){
        Picture picture=new Picture();
        Canvas recording=picture.beginRecording(width,height);
        try{
            view.draw(recording);
            return picture;
        }catch(IllegalStateException|IllegalArgumentException unsupported){
            // A hardware-only drawable cannot be copied into an immutable
            // software Picture. Don't replay a neighboring row in its place.
            return null;
        }finally{picture.endRecording();}
    }
    private RecentRow retained(int p,Object item,Object successor){
        return rowIn(recent,p,item,successor);
    }
    private static RecentRow rowIn(ArrayDeque<RecentRow> rows,int p,Object item,Object successor){
        for(RecentRow row:rows)
            if(row.position==p&&row.key==item&&row.successor==successor)return row;
        return null;
    }
    private void preparePreceding(int position,int y,int clipY,View first){
        if(position<=0||y>clipY||first.isPressed()||source.getDividerHeight()!=0)return;
        // ListView.fillUp attaches a preceding row only once its bottom
        // enters the sharp viewport. For bookmarks, restored offsets and
        // fast reversals it may never have been mounted before. Supply its
        // authentic pixels earlier, with no change to native layout or hits.
        ListAdapter raw=adapter;
        int headers=0;
        if(raw instanceof HeaderViewListAdapter){
            HeaderViewListAdapter wrapped=(HeaderViewListAdapter)raw;
            headers=wrapped.getHeadersCount();raw=wrapped.getWrappedAdapter();
        }
        if(!(raw instanceof PreviewSource))return;
        PreviewSource painter=(PreviewSource)raw;
        int width=first.getWidth(),left=first.getLeft();
        if(width<=0)return;
        // Match the actual visible row's available width and zero-gap
        // layout. Leave fixed headers, dividers and mixed item kinds alone.
        int next=Math.min(3,source.getChildCount());
        for(int i=0;i+1<next;i++){
            View row=source.getChildAt(i),following=source.getChildAt(i+1);
            if(row.getWidth()!=width||row.getLeft()!=left||following.getTop()!=row.getBottom())return;
        }
        int floor=-(int)Math.ceil(OVERSCAN_DP*a.getResources().getDisplayMetrics().density)-a.frostBand.inset;
        for(int step=0;step<PREVIEWS&&y>floor&&position>headers;step++){
            int p=position-1;
            Object item=rowKey(p),successor=rowKey(position);
            if(p-headers>=raw.getCount()||!painter.canFrostPreview(item,successor))break;
            RecentRow before=retained(p,item,successor);
            if(before==null||before.picture==null){
                before=rowIn(previews,p,item,successor);
                if(before!=null&&(before.width!=width||before.localLeft!=left)){
                    previews.remove(before);before=null;
                }
                if(before==null){
                    View view=painter.bindFrostPreview(p-headers,previewView);
                    if(view==null||view.getParent()!=null||!accepts(view)||!atIdentity(view))break;
                    previewView=view;
                    // A detached hierarchy has no parent's resolved direction.
                    // Resolve the same START/END used by the native row before
                    // TextView measures its relative provider/cloud drawable.
                    view.setLayoutDirection(first.getLayoutDirection());
                    view.forceLayout();
                    view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
                    int height=view.getMeasuredHeight();
                    if(height<=0||height>a.dp(160))break;
                    view.layout(0,0,width,height);
                    before=new RecentRow(p,item,successor,width,height,left,0,0,record(view,width,height));
                    if(previews.size()==PREVIEWS)previews.removeFirst();
                    previews.addLast(before);
                }
            }
            if(before.picture==null)break;
            y-=before.height+before.gap;position=p;
        }
    }
    private RecentRow priorRow(int successorPosition,int successorTop,int clipY){
        if(successorPosition<=0)return null;
        Object item=rowKey(successorPosition-1),successor=rowKey(successorPosition);
        if(item==null||successor==null)return null;
        RecentRow row=retained(successorPosition-1,item,successor);
        if(row==null||row.picture==null){
            row=rowIn(previews,successorPosition-1,item,successor);
            if(row!=null&&(frameFirst==null||row.width!=frameFirst.getWidth()||row.localLeft!=frameFirst.getLeft()))return null;
        }
        // Never paint a retired row over the live viewport. The old record
        // occupies exactly the gap before its authenticated successor,
        // whether that successor has just reached the edge or is far above it.
        return row!=null&&row.picture!=null&&successorTop-row.gap<=clipY?row:null;
    }
    private static final class RecentRow{
        final int position,width,height,localLeft,gap,stage;
        final Object key,successor;
        final Picture picture;
        RecentRow(int p,Object key,Object successor,int width,int height,int left,int gap,int stage,Picture picture){
            position=p;this.key=key;this.successor=successor;this.width=width;this.height=height;
            localLeft=left;this.gap=gap;this.stage=stage;this.picture=picture;
        }
    }
    @TargetApi(33)
    private final class Hardware{
        private final RenderNode strip=new RenderNode("Relaxer native toolbar backdrop");
        private RenderNode paneSource;
        private final Progressive progressive;
        private final int halo;
        private int lastHeight, extensionHeight;
        private final Paint extensionFade=new Paint(Paint.DITHER_FLAG);
        private boolean lastContiguous, extensionForList;
        private final int sample=compactFrost?3:1;
        Hardware(float density){
            strip.setClipToBounds(true);
            progressive=new Progressive(density/sample);
            if(sample>1){
                strip.setPivotX(0);strip.setPivotY(0);strip.setScaleX(sample);strip.setScaleY(sample);
            }
            // Keep real neighboring rows available to the strongest Gaussian.
            // Only the source has this overscan; its output is clipped in onDraw.
            halo=sample*(int)Math.ceil(OVERSCAN_DP*density/sample);
        }
        void draw(Canvas to,int left,int right,int paintLeft,int paintRight,int h,int firstX,int firstY,int firstPos,int clipY,boolean contiguous,
                  float opacity,float subpixelX,float subpixelY){
            int w=right-left,physicalHeight=h+2*halo;
            // A tablet pane is an image boundary, not a transparent band:
            // extend the *same* pane's edge samples before blur. DECAL on the
            // unextended texture otherwise loses roughly half of its signal
            // near each side. The replay never reads the inspector or rail.
            int side=a.tablet()?Math.min(halo+homeBleed,w):0;
            RenderNode nativePixels=strip;
            // Settings render the same physical Gaussian radii on a smaller texture.
            // Keep scrolling and overscan in window pixels, including fractional offsets.
            int rw=(w+sample-1)/sample,rh=(physicalHeight+sample-1)/sample;
            strip.setPosition(left-side,-halo,left+rw+side,rh-halo);
            if(side>0){
                if(paneSource==null){
                    paneSource=new RenderNode("Relaxer matching tablet pane samples");
                    paneSource.setClipToBounds(true);
                }
                paneSource.setPosition(0,0,w,physicalHeight);
                nativePixels=paneSource;
            }
            Canvas recording=nativePixels.beginRecording(rw,rh);
            try{
                if(sample>1)recording.scale(1f/sample,1f/sample);
                recording.translate(-left+subpixelX,halo+subpixelY);
                if(stretch!=null)stretch.transform(recording,listAt[1]-here[1]);
                if(source==null){
                    int state=recording.save();
                    recording.translate(firstX,firstY);
                    content.draw(recording);
                    recording.restoreToCount(state);
                }else{
                    int y=firstY,sourceX=listAt[0]-here[0],previousPosition=firstPos;
                    while(y>-halo){
                        RecentRow previous=priorRow(previousPosition,y,clipY);
                        if(previous==null)break;
                        y-=previous.height+previous.gap;
                        if(y+previous.height<=-halo)break;
                        int state=recording.save();
                        recording.translate(sourceX+previous.localLeft,y);
                        recording.drawPicture(previous.picture);
                        recording.restoreToCount(state);
                        previousPosition=previous.position;
                    }
                    for(int i=0;i<source.getChildCount();i++){
                        View child=source.getChildAt(i);
                        child.getLocationInWindow(rowAt);
                        int childY=rowAt[1]-here[1];
                        if(childY>=h+halo)break;
                        if(childY+child.getHeight()<=-halo || !accepts(child))continue;
                        int state=recording.save();
                        recording.translate(rowAt[0]-here[0],childY);
                        child.draw(recording);
                        recording.restoreToCount(state);
                    }
                }
            }finally{nativePixels.endRecording();}
            if(side>0){
                Canvas union=strip.beginRecording(w+2*side,physicalHeight);
                try{
                    union.translate(side,0);
                    union.drawRenderNode(nativePixels);
                    int leftMirror=union.save();
                    union.clipRect(-side,0,0,physicalHeight);
                    union.scale(-1,1,0,0);
                    union.drawRenderNode(nativePixels);
                    union.restoreToCount(leftMirror);
                    int rightMirror=union.save();
                    union.clipRect(w,0,w+side,physicalHeight);
                    union.scale(-1,1,w,0);
                    union.drawRenderNode(nativePixels);
                    union.restoreToCount(rightMirror);
                }finally{strip.endRecording();}
            }
            if(lastHeight!=h || contiguous!=lastContiguous){
                lastHeight=h;lastContiguous=contiguous;
                strip.setRenderEffect(progressive.effect((h+sample-1)/sample,halo/sample,contiguous));
            }
            // Apply the list's alpha once to the composed result, after
            // combining the Gaussian bands, using the same animator frame.
            strip.setAlpha(opacity);
            if(paintLeft==left && paintRight==right){
                to.drawRenderNode(strip);
            }else{
                // Only the genuine source interval reaches the raw lower join.
                // Mirror paint outside it fades out within tiny separate layers.
                int frame=to.save();
                to.clipRect(left,0,right,h);
                to.drawRenderNode(strip);
                to.restoreToCount(frame);
                if(extensionHeight!=h || extensionForList!=(scrollSource==null)){
                    extensionHeight=h;extensionForList=scrollSource==null;
                    extensionFade.setBlendMode(BlendMode.DST_IN);
                    extensionFade.setShader(new LinearGradient(0,0,0,h,
                            new int[]{Color.WHITE,Color.WHITE,0xddffffff,0x28ffffff,0,0},
                            extensionForList?new float[]{0,.80f,.87f,.96f,.99f,1}:
                                    new float[]{0,.45f,.55f,.69f,.80f,1},Shader.TileMode.CLAMP));
                }
                drawExtension(to,paintLeft,left,h);
                drawExtension(to,right,paintRight,h);
            }
        }
        private void drawExtension(Canvas to,int l,int r,int h){
            if(l>=r)return;
            int clip=to.save();
            to.clipRect(l,0,r,h);
            int layer=to.saveLayer(l,0,r,h,null);
            to.drawRenderNode(strip);
            to.drawRect(l,0,r,h,extensionFade);
            to.restoreToCount(layer);
            to.restoreToCount(clip);
        }
        void clear(){strip.discardDisplayList();if(paneSource!=null)paneSource.discardDisplayList();}
    }
    @TargetApi(33)
    private static final class Progressive{
        private static final int STEPS=64;
        private final RenderEffect raw=RenderEffect.createOffsetEffect(0,0);
        private final RenderEffect weak,medium,strong;
        Progressive(float density){
            weak=gaussian(2.35f*density);
            medium=gaussian(7.5f*density);
            strong=gaussian(26f*density);
        }
        RenderEffect effect(int height,int over,boolean contiguous){
            // Gaussian-filtered images share the same native-resolution source
            // and origin. Never pick sparse offset taps from that source:
            // widely spaced taps can echo text/cover pixels as visible blocks.
            int[][] colors=new int[4][STEPS+1];
            for(int i=0;i<=STEPS;i++){
                float t=i/(float)STEPS;
                float base=.29f+.11f*smooth(0,.55f,t);
                // Reach the original pixels with zero slope. A second light
                // veil at this join creates a bright stripe across dark covers.
                float coverage=contiguous?base+(1-base)*smooth(.665f,.99f,t):base*(1-smooth(.54f,1,t));
                int sum=Math.round(255*coverage);
                int light=Math.round(sum*(1-smooth(.79f,.995f,t)));
                int moderate=Math.round(sum*(1-smooth(.58f,.86f,t)));
                int opaqueDetailGone=Math.round(sum*(1-smooth(.35f,.68f,t)));
                colors[0][i]=(sum-light)<<24;
                colors[1][i]=(light-moderate)<<24;
                colors[2][i]=(moderate-opaqueDetailGone)<<24;
                colors[3][i]=opaqueDetailGone<<24;
            }
            RenderEffect edge=weighted(raw,colors[0],height,over);
            RenderEffect light=weighted(weak,colors[1],height,over);
            RenderEffect middle=weighted(medium,colors[2],height,over);
            RenderEffect upper=weighted(strong,colors[3],height,over);
            // Add premultiplied samples whose weights sum to the existing cover
            // alpha. SRC_OVER would double-attenuate blended bands. At the
            // joined lower edge only the unblurred source remains; in the upper
            // 24% no original, weak or middle detail is overlaid at all.
            return plus(plus(edge,light),plus(middle,upper));
        }
        private static RenderEffect gaussian(float sigma){
            // Android's native RenderEffect converts radius to sigma.
            float radius=Math.max(.01f,(sigma-.5f)/.57735f);
            return RenderEffect.createBlurEffect(radius,radius,Shader.TileMode.DECAL);
        }
        private static RenderEffect weighted(RenderEffect image,int[] colors,int h,int over){
            Shader alpha=new LinearGradient(0,over,0,over+h,colors,null,Shader.TileMode.CLAMP);
            return RenderEffect.createBlendModeEffect(image,RenderEffect.createShaderEffect(alpha),BlendMode.DST_IN);
        }
        private static RenderEffect plus(RenderEffect a,RenderEffect b){
            return RenderEffect.createBlendModeEffect(a,b,BlendMode.PLUS);
        }
        private static float smooth(float start,float end,float x){
            float u=Math.max(0,Math.min(1,(x-start)/(end-start)));
            return u*u*(3-2*u);
        }
    }
}
