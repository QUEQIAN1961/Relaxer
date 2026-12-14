package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;
import android.view.Gravity;
import android.widget.*;
import static io.github.queqian1961.relaxer.MainActivity.*;

/** The shortcut in My Music and the expanded header share the same account data. */
final class ProfileCard extends LinearLayout {
    private final ImageView avatar;
    private final TextView name,signature;

    ProfileCard(MainActivity a,boolean expanded){
        super(a);
        setGravity(Gravity.CENTER_VERTICAL);
        a.buttonBg(this,SELECTED,22);
        a.pad(this,14,12);
        avatar=a.image(32);a.add(this,avatar,58,58,0);
        LinearLayout info=a.column();
        name=a.label("",18,INK,true);
        signature=a.label("",13,MUTED,false);
        if(expanded){signature.setSingleLine(false);signature.setMaxLines(4);}
        a.add(info,name,-1,28,0);a.add(info,signature,-1,-2,0);
        a.add(this,info,0,-2,1);a.margin(info,13,0,6,0);
        ImageView arrow=a.image(0);arrow.setBackground(null);
        arrow.setImageResource(R.drawable.forward);a.palette.icon(arrow,MUTED);
        a.add(this,arrow,18,18,0);
        setVisibility(GONE);
        setOnClickListener(v->{
            if(expanded)a.platforms().show();
            else a.openProfile();
        });
    }
    void bind(DiscoverView catalog,String title,String subtitle,String cover){
        name.setText(title);signature.setText(subtitle);
        catalog.artwork(avatar,cover,title);
    }
}
