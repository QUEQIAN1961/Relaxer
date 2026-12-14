package io.github.queqian1961.relaxer;

import static io.github.queqian1961.relaxer.Tone.*;

public final class AppearanceTest {
    private static int checks;
    private static void check(boolean pass,String message){
        if(!pass)throw new AssertionError(message);
        checks++;
    }
    private static double channel(int value){
        double n=(value&255)/255.0;
        return n<=.04045?n/12.92:Math.pow((n+.055)/1.055,2.4);
    }
    private static double luminance(int color){
        return .2126*channel(color>>16)+.7152*channel(color>>8)+.0722*channel(color);
    }
    private static void contrast(boolean night,MusicPlatform source,Tone foreground,double minimum,Tone... surfaces){
        double a=luminance(foreground.resolve(night,source))+.05;
        for(Tone surface:surfaces){
            double b=luminance(surface.resolve(night,source))+.05;
            double ratio=Math.max(a,b)/Math.min(a,b);
            check(ratio>=minimum,source+" night="+night+" "+foreground+" on "+surface+" contrast="+ratio);
        }
    }
    public static void main(String[] args){
        check(AppearanceMode.read(null)==AppearanceMode.SYSTEM,"default");
        check(AppearanceMode.read("unrecognized")==AppearanceMode.SYSTEM,"invalid preference");
        for(AppearanceMode mode:AppearanceMode.values()){
            check(AppearanceMode.read(mode.name())==mode,"persistence");
            for(boolean system:new boolean[]{false,true})
                check(mode.night(system)==(mode==AppearanceMode.DARK || mode==AppearanceMode.SYSTEM && system),"system override");
        }
        for(MusicPlatform source:MusicPlatform.values())for(boolean night:new boolean[]{false,true}){
            check((luminance(BG.resolve(night,source))<.1)==night,"surface brightness");
            for(Tone role:new Tone[]{PRIMARY,ACCENT,GLOW,HORIZON}){
                int color=role.resolve(night,source);
                int red=(color>>16)&255,green=(color>>8)&255,blue=color&255;
                check(source==MusicPlatform.BILIBILI?blue>green && green>red:
                        source==MusicPlatform.QQ?green>red && green>blue:red>green,
                        "platform "+source+" "+role);
            }
            if(source==MusicPlatform.BILIBILI){
                for(Tone role:new Tone[]{SELECTED,EMPHASIS,HERO,HERO_END,HERO_TEXT,SKY,RIDGE,FOREST,LAKE}){
                    int color=role.resolve(night,source);
                    check((color&255)>(color>>16&255),"Bilibili blue "+role);
                }
            }
            for(Tone role:new Tone[]{INK,MUTED})
                contrast(night,source,role,4.5,BG,BAR,PANEL,SOFT,RAISED,SELECTED,HAZE,GLOW);
            contrast(night,source,ACCENT,4.5,BG,BAR,PANEL,SOFT,SELECTED,EMPHASIS);
            contrast(night,source,ON_PRIMARY,4.5,PRIMARY);
            contrast(night,source,PRIMARY,3,SELECTED,SOFT,BAR);
            contrast(night,source,HERO_TEXT,4.5,HERO,HERO_END,SELECTED);
            contrast(night,source,DANGER,4.5,PANEL,DANGER_FILL);
            contrast(night,source,WHITE,4.5,DELETE);
        }
        System.out.println("PASS AppearanceTest: "+checks+" checks");
    }
}
