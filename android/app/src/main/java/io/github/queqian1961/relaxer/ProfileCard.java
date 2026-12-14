package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;
import android.view.Gravity;
import android.widget.*;
import static io.github.queqian1961.relaxer.MainActivity.*;

/** The shortcut in My Music and the expanded header share the same account data. */
final class ProfileCard extends LinearLayout {
    private final MainActivity a;
    private final ImageView avatar;
    private final TextView name,signature,provider;
    private boolean vip;
    ProfileCard(MainActivity a,boolean expanded){
        super(a);this.a=a;
        avatar=a.image(expanded?42:32);
        name=a.label("",expanded?22:18,INK,true);
        signature=a.label("",13,MUTED,false);
        if(expanded){
            setOrientation(VERTICAL);setGravity(Gravity.CENTER_HORIZONTAL);
            android.graphics.drawable.GradientDrawable backdrop=new android.graphics.drawable.GradientDrawable();
            backdrop.setOrientation(android.graphics.drawable.GradientDrawable.Orientation.TL_BR);
            backdrop.setCornerRadius(a.dp(26));
            a.palette.bind(backdrop,d->d.setColors(new int[]{a.palette.color(HERO),a.palette.color(PANEL),a.palette.color(SELECTED)}));
            setBackground(backdrop);a.pad(this,18,18);
            provider=a.label("",13,ACCENT,true);
            a.buttonBg(provider,SELECTED,20);a.pad(provider,16,0);
            provider.setGravity(Gravity.CENTER);
            provider.setOnClickListener(v->a.platforms().show());
            a.add(this,avatar,80,80,0);
            name.setGravity(Gravity.CENTER);signature.setGravity(Gravity.CENTER);
            signature.setSingleLine(false);signature.setMaxLines(3);
            a.add(this,name,-2,36,0);a.margin(name,0,8,0,0);
            a.add(this,signature,-1,-2,0);
            a.add(this,provider,-2,40,0);a.margin(provider,0,12,0,0);
        }else{
            provider=null;
            setGravity(Gravity.CENTER_VERTICAL);a.buttonBg(this,SELECTED,22);a.pad(this,14,12);
            a.add(this,avatar,58,58,0);
            LinearLayout info=a.column();
            a.add(info,name,-1,28,0);a.add(info,signature,-1,-2,0);
            a.add(this,info,0,-2,1);a.margin(info,13,0,6,0);
            ImageView arrow=a.image(0);arrow.setBackground(null);
            arrow.setImageResource(R.drawable.forward);a.palette.icon(arrow,MUTED);
            a.add(this,arrow,18,18,0);
            setOnClickListener(v->a.openProfile());
        }
        setVisibility(GONE);
    }
    void updateBadge(){a.mark(name,null,vip && a.sound().getBoolean("accountVip",true));}
    void bind(DiscoverView catalog,String title,String subtitle,String cover,boolean member){
        name.setText(title);signature.setText(subtitle);
        vip=member;updateBadge();
        if(provider!=null)provider.setText(a.platform().title+"  ·  切换平台");
        catalog.artwork(avatar,cover,title);
    }
}
