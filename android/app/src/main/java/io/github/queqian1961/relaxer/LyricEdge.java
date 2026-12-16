package io.github.queqian1961.relaxer;

import android.graphics.*;
import android.os.Build;
import android.view.View;
import android.widget.TextView;

/** A viewport-relative fade per text line. Only edge glyphs need a blur layer. */
final class LyricEdge {
    private static final int STEPS=16;
    private final float radius;
    private final BlurMaskFilter[] masks=new BlurMaskFilter[STEPS+1];
    private final Effects effects;
    LyricEdge(float density){
        radius=4.5f*density;
        effects=Build.VERSION.SDK_INT>=31?new Effects(radius):null;
    }
    private static final class Effects {
        final RenderEffect[] blur=new RenderEffect[STEPS+1];
        final float radius;
        Effects(float radius){this.radius=radius;}
        void apply(TextView text,int step){
            if(step!=0 && blur[step]==null){
                float r=radius*step/STEPS;
                blur[step]=RenderEffect.createBlurEffect(r,r,Shader.TileMode.DECAL);
            }
            text.setRenderEffect(blur[step]);
        }
    }
    final class Line {
        private final TextView text;
        private final Matrix matrix=new Matrix();
        private LinearGradient fade;
        private int ink,level;
        private boolean shaded;
        Line(TextView text){this.text=text;}
        void position(float top,int viewport){
            float band=viewport*.18f;
            float h=text.getHeight();
            float bottom=viewport-top-h;
            float distance=Math.min(top,bottom);
            if(text.getVisibility()!=View.VISIBLE||h<=0||band<=0||distance>=band){
                if(shaded){
                    text.getPaint().setShader(null);
                    shaded=false;blur(0);text.invalidate();
                }
                return;
            }
            int color=text.getCurrentTextColor()|0xff000000;
            if(fade==null||ink!=color){
                ink=color;
                fade=new LinearGradient(0,0,0,1,new int[]{color&0xffffff,(color&0xffffff)|0x1a000000,
                        (color&0xffffff)|0xb3000000,color},new float[]{0,.2f,.65f,1},Shader.TileMode.CLAMP);
            }
            // The two gradients meet the clear center at full opacity.
            boolean upper=top<=bottom;
            matrix.setScale(1,upper?band:-band);
            matrix.postTranslate(0,upper?-top:viewport-top);
            fade.setLocalMatrix(matrix);
            text.getPaint().setShader(fade);shaded=true;
            float amount=Math.min(1,Math.max(0,1-(distance+h*.5f)/band));
            blur(Math.round(STEPS*amount*amount));
            text.invalidate();
        }
        private void blur(int step){
            if(step==level)return;
            level=step;
            if(effects!=null){effects.apply(text,step);return;}
            if(step!=0&&masks[step]==null)masks[step]=new BlurMaskFilter(radius*step/STEPS,BlurMaskFilter.Blur.NORMAL);
            text.setLayerType(step==0?View.LAYER_TYPE_NONE:View.LAYER_TYPE_SOFTWARE,null);
            text.getPaint().setMaskFilter(masks[step]);
        }
    }
}
