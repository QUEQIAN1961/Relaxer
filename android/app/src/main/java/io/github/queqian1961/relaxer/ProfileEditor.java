package io.github.queqian1961.relaxer;

import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.*;
import android.net.Uri;
import android.text.InputFilter;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.Executor;
import static io.github.queqian1961.relaxer.Tone.*;

/** Keeps unsaved pictures and text local to a single edit, including during rotation. */
final class ProfileEditor {
    static final float CARD_RATIO=3.3f;
    static final int AVATAR=0,CARD=1,COVER=2;
    private static final int FILL=-1,WRAP=-2;
    private static final String[] KEY={"localAvatar","localCard","localCover"};
    private static final String[] LABEL={"头像","侧栏背景","主页封面"};
    private final MainActivity a;
    private final Draft draft;
    private final Executor worker;
    private final Dialog dialog;
    private final LinearLayout body;
    private final ScrollView scroll;
    private EditText username,bio;
    private final TextView status;
    private boolean busy;
    static final class Draft {
        String name,signature;
        final Bitmap[] pictures=new Bitmap[3];
        final boolean[] changed=new boolean[3];
        ProfileCrop.Selection selection;
        Uri pending;
        int slot;
        Draft(MainActivity a){
            name=a.sound().getString("localName","音乐旅人");
            signature=a.sound().getString("localBio","");
            pictures[AVATAR]=read(a,AVATAR);pictures[CARD]=read(a,CARD);pictures[COVER]=read(a,COVER);
        }
    }
    static Bitmap read(MainActivity a,int slot){
        String name=a.sound().getString(KEY[slot],slot==AVATAR?"profile.jpg":"");
        if(name.isEmpty())return null;
        File f=new File(a.getFilesDir(),name);
        return f.isFile()?BitmapFactory.decodeFile(f.getPath()):null;
    }
    ProfileEditor(MainActivity a,Draft draft,Executor worker){
        this.a=a;this.draft=draft;this.worker=worker;
        LinearLayout panel=a.sheetContent("编辑个人资料");
        scroll=new PressFeedback.Scroll(a);
        a.add(panel,scroll,FILL,WRAP,1);
        body=a.column();a.pad(body,18,0);scroll.addView(body);
        status=a.label("",14,ACCENT,false);status.setGravity(Gravity.CENTER);
        status.setVisibility(View.GONE);a.add(panel,status,FILL,38,0);
        dialog=a.presentEditor(panel,false);
        dialog.setOnDismissListener(d->a.editorClosed(this));
        dialog.setOnKeyListener((d,k,e)->{
            if(k!=KeyEvent.KEYCODE_BACK||draft.selection==null)return false;
            if(e.getAction()==KeyEvent.ACTION_UP)form();
            return true;
        });
        if(draft.selection==null)form();else crop();
        if(draft.pending!=null)selected(draft.pending,draft.slot);
    }
    Draft retain(){
        if(username!=null){
            draft.name=username.getText().toString();
            draft.signature=bio.getText().toString();
        }
        return draft;
    }
    private void clear(){
        body.removeAllViews();scroll.scrollTo(0,0);
        status.setVisibility(View.GONE);username=bio=null;
    }
    private void message(String text){
        status.setText(text);status.setVisibility(text.isEmpty()?View.GONE:View.VISIBLE);
    }
    private TextView button(String text,boolean primary,Runnable action){
        TextView v=a.label(text,15,primary?ON_PRIMARY:ACCENT,true);
        v.setGravity(Gravity.CENTER);a.buttonBg(v,primary?PRIMARY:SELECTED,18);
        v.setOnClickListener(view->{if(!busy)action.run();});return v;
    }
    private void form(){
        clear();draft.selection=null;
        int side=Math.min(86,(int)((Math.min(a.screenWidth(),540)-72)/(1+CARD_RATIO)));
        LinearLayout images=a.row();images.setGravity(Gravity.CENTER);a.add(body,images,FILL,side+14,0);
        ImageView face=a.image((side+1)/2);
        a.add(images,face,side,side,0);a.margin(face,0,0,12,0);
        if(draft.pictures[AVATAR]!=null)face.setImageBitmap(draft.pictures[AVATAR]);
        else{face.setBackground(a.rounded(PRIMARY,(side+1)/2));face.setImageResource(R.drawable.mark);a.pad(face,side/4,side/4);}
        ImageView sky=a.image(16);a.add(images,sky,Math.round(side*CARD_RATIO),side,0);
        if(draft.pictures[CARD]!=null)sky.setImageBitmap(draft.pictures[CARD]);
        else sky.setImageDrawable(MusicArtwork.panorama(a.palette,4));
        LinearLayout buttons=a.row();a.add(body,buttons,FILL,46,0);
        for(int i=0;i<2;i++){
            int slot=i;
            ImageView preview=i==AVATAR?face:sky;
            preview.setContentDescription(UiText.t("编辑")+LABEL[i]);a.touchFeedback(preview,i==AVATAR?(side+1)/2:16);
            preview.setOnClickListener(v->{
                if(busy)return;
                if(draft.pictures[slot]==null){a.pickProfileImage(slot);return;}
                retain();draft.slot=slot;draft.selection=new ProfileCrop.Selection(draft.pictures[slot],slot==AVATAR);crop();
            });
            TextView pick=button("更换"+LABEL[i],false,()->a.pickProfileImage(slot));
            a.add(buttons,pick,0,42,1);if(i==CARD)a.margin(pick,10,0,0,0);
        }
        LinearLayout reset=a.row();a.add(body,reset,FILL,38,0);
        for(int i=0;i<2;i++){
            int slot=i;
            TextView v=a.label("恢复默认"+LABEL[i],13,MUTED,false);v.setGravity(Gravity.CENTER);
            a.add(reset,v,0,38,1);a.touchFeedback(v,14);
            v.setEnabled(draft.pictures[i]!=null);v.setAlpha(v.isEnabled()?1:.45f);
            v.setOnClickListener(view->{
                if(busy)return;
                retain();draft.pictures[slot]=null;draft.changed[slot]=true;form();
            });
        }
        ImageView cover=a.image(16);a.add(body,cover,FILL,94,0);
        if(draft.pictures[COVER]!=null)cover.setImageBitmap(draft.pictures[COVER]);
        else cover.setImageDrawable(MusicArtwork.panorama(a.palette,4));
        cover.setOnClickListener(v->{
            if(busy)return;
            if(draft.pictures[COVER]==null){a.pickProfileImage(COVER);return;}
            retain();draft.slot=COVER;draft.selection=new ProfileCrop.Selection(draft.pictures[COVER],false);crop();
        });
        LinearLayout coverActions=a.row();a.add(body,coverActions,FILL,48,0);
        a.add(coverActions,button("更换主页封面",false,()->a.pickProfileImage(COVER)),0,42,1);
        a.add(coverActions,button("恢复默认封面",false,()->{retain();draft.pictures[COVER]=null;draft.changed[COVER]=true;form();}),0,42,1);
        username=input("用户名",draft.name,24);bio=input("个性签名",draft.signature,80);
        TextView save=button("保存",true,this::save);
        a.add(body,save,FILL,48,0);a.margin(save,0,12,0,6);
    }
    private EditText input(String title,String value,int length){
        EditText v=new EditText(a);a.styleInput(v);v.setSingleLine();v.setHint(title);
        v.setContentDescription(title);v.setText(value);v.setTextSize(16);
        v.setFilters(new InputFilter[]{new InputFilter.LengthFilter(length)});
        a.palette.input(v);v.setBackground(a.rounded(SOFT,16));
        a.pad(v,14,0);a.add(body,v,FILL,50,0);a.margin(v,0,6,0,6);
        return v;
    }
    void selected(Uri uri,int slot){
        retain();draft.pending=uri;draft.slot=slot;
        message("正在读取图片…");busy=true;
        worker.execute(()->{
            Bitmap loaded;
            try{loaded=ProfileCrop.decode(a,uri);}
            catch(IOException|RuntimeException bad){loaded=null;}
            Bitmap source=loaded;
            a.runOnUiThread(()->{
                if(!dialog.isShowing()||a.isDestroyed())return;
                draft.pending=null;busy=false;
                if(source==null){message("无法读取这张图片，请换一张");return;}
                retain();draft.slot=slot;draft.selection=new ProfileCrop.Selection(source,slot==AVATAR);crop();
            });
        });
    }
    private void crop(){
        clear();
        boolean avatar=draft.selection.avatar;
        TextView hint=a.label(LABEL[draft.slot]+"  ·  拖动调整位置，双指缩放",14,MUTED,false);
        a.add(body,hint,FILL,38,0);
        SeekBar zoom=new SeekBar(a);a.palette.progress(zoom);
        ProfileCrop area=new ProfileCrop(a,draft.selection,zoom);
        int height=Math.max(142,Math.min(avatar?360:240,a.getResources().getConfiguration().screenHeightDp-278));
        a.add(body,area,FILL,height,0);
        LinearLayout scale=a.row();a.add(body,scale,FILL,56,0);
        a.add(scale,a.label("缩放",14,INK,true),42,48,0);
        a.add(scale,zoom,0,48,1);
        a.add(scale,a.icon(R.drawable.reset,"重置裁切",v->area.reset()),46,46,0);
        LinearLayout footer=a.row();a.add(body,footer,FILL,54,0);
        a.add(footer,button("取消",false,this::form),0,46,1);
        TextView apply=button("完成裁切",true,()->{
            if(area.getWidth()==0)return;
            int slot=draft.slot;
            draft.pictures[slot]=area.result();draft.changed[slot]=true;form();
        });
        a.add(footer,apply,0,46,1);a.margin(apply,12,0,0,0);
    }
    private void save(){
        retain();
        if(draft.name.trim().isEmpty()){username.setError("请输入用户名");return;}
        busy=true;dialog.setCancelable(false);message("正在保存…");
        worker.execute(()->{
            boolean saved=store();
            a.runOnUiThread(()->{
                if(a.isDestroyed())return;
                busy=false;dialog.setCancelable(true);
                if(saved){dialog.dismiss();a.profileChanged();}
                else message("保存失败，请检查存储空间");
            });
        });
    }
    private boolean store(){
        SharedPreferences prefs=a.sound();
        SharedPreferences.Editor update=prefs.edit().putString("localName",draft.name.trim())
                .putString("localBio",draft.signature.trim());
        File[] before=new File[3],staged=new File[3];
        boolean done=false;
        try{
            for(int i=0;i<3;i++){
                if(!draft.changed[i])continue;
                String old=prefs.getString(KEY[i],i==AVATAR?"profile.jpg":"");
                if(!old.isEmpty())before[i]=new File(a.getFilesDir(),old);
                if(draft.pictures[i]==null){update.putString(KEY[i],"");continue;}
                staged[i]=File.createTempFile("profile-",".jpg",a.getFilesDir());
                try(FileOutputStream out=new FileOutputStream(staged[i])){
                    if(!draft.pictures[i].compress(Bitmap.CompressFormat.JPEG,94,out))return false;
                }
                update.putString(KEY[i],staged[i].getName());
            }
            done=update.commit();return done;
        }catch(IOException failed){return false;}
        finally{for(File f:done?before:staged)if(f!=null)f.delete();}
    }
}
