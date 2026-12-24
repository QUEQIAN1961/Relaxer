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
    private static int red(int c){return c>>>16&255;}
    private static int green(int c){return c>>>8&255;}
    private static int blue(int c){return c&255;}
    private static boolean pure(int c){return red(c)==green(c)&&green(c)==blue(c);}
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
        for(boolean night:new boolean[]{false,true}){
            java.util.Set<Integer> accents=new java.util.HashSet<>();
            for(MusicPlatform platform:MusicPlatform.values())
                check(accents.add(PRIMARY.resolve(night,platform)),"distinct fused button accents");
        }
        for(MusicPlatform source:MusicPlatform.values())for(boolean night:new boolean[]{false,true}){
            check((luminance(BG.resolve(night,source))<.1)==night,"surface brightness");
            for(Tone role:new Tone[]{ACCENT,GLOW,HORIZON}){
                int color=role.resolve(night,source);
                int red=(color>>16)&255,green=(color>>8)&255,blue=color&255;
                boolean matches;
                switch(source){
                    case APPLE:matches=red>green && red>blue;break;
                    case NETEASE:matches=red>green && red>blue && Math.abs(green-blue)<35;break;
                    case QQ:matches=green>blue && blue>red;break;
                    case KUGOU:matches=blue>green && green>red;break;
                    case BILIBILI:matches=red>blue && blue>green+20;break;
                    case QISHUI:matches=green>red && green>blue;break;
                    default:throw new AssertionError("missing palette test for "+source);
                }
                check(matches,"platform "+source+" "+role+" night="+night);
            }
            if(source==MusicPlatform.QISHUI){
                for(Tone role:new Tone[]{ACTION_START,AURA,SUN}){
                    int color=role.resolve(night,source);
                    check((color>>>24)==255 && (color>>16&255)>(color>>8&255) && (color>>8&255)>(color&255),
                            "Qishui yellow "+role);
                }
                int end=ACTION_END.resolve(night,source);
                check((end>>8&255)>(end>>16&255) && (end>>8&255)>(end&255),"Qishui green");
                check(luminance(LAKE.resolve(night,source))<.01,"Qishui black");
                for(Tone role:new Tone[]{INK,MUTED})contrast(night,source,role,4.5,AURA);
                for(Tone role:new Tone[]{LIGHT_CORE,LIGHT_SPARK,LIGHT_MIX})
                    check(role.resolve(night,source)==0,"existing Qishui backdrop untouched");
            }else{
                int core=LIGHT_CORE.resolve(night,source),spark=LIGHT_SPARK.resolve(night,source),
                        mix=LIGHT_MIX.resolve(night,source),button=PRIMARY.resolve(night,source);
                check((core>>>24)==255&&(spark>>>24)==255&&(mix>>>24)==255&&core!=spark&&spark!=mix&&core!=mix,"three separate pigments");
                switch(source){
                    case APPLE:check(core==0xfffa233b && spark==0xffffffff,"Apple Music red/white");break;
                    case NETEASE:
                        check(red(core)>blue(core)&&blue(core)>green(core)&&blue(spark)>red(spark)&&red(spark)>green(spark),"red/purple");
                        check(red(button)>blue(button)&&blue(button)>green(button),"raspberry");break;
                    case QQ:
                        check(green(core)>blue(core)&&green(core)>red(core)&&red(spark)>blue(spark)&&green(spark)>blue(spark),"green/yellow");
                        check(green(button)>red(button)&&red(button)>blue(button),"leaf");break;
                    case BILIBILI:
                        check(red(core)>blue(core)&&blue(core)>green(core)&&pure(spark)&&red(spark)==255,"pink/white");
                        check(red(button)>blue(button)&&blue(button)>green(button),"strawberry");break;
                    case KUGOU:
                        check(blue(core)>green(core)&&green(core)>red(core)&&blue(spark)>red(spark)&&green(spark)>red(spark),"blue/cyan");
                        check(blue(button)>green(button)&&green(button)>red(button),"azure");break;
                    default:throw new AssertionError();
                }
                check(ACTION_START.resolve(night,source)==button && ACTION_END.resolve(night,source)==button,"brand fused controls");
            }
            for(Tone role:new Tone[]{INK,MUTED})
                contrast(night,source,role,4.5,BG,BAR,PANEL,SOFT,RAISED,SELECTED,HAZE,GLOW);
            contrast(night,source,ACCENT,4.5,BG,BAR,PANEL,SOFT,SELECTED,EMPHASIS);
            contrast(night,source,ON_PRIMARY,4.5,PRIMARY,ACTION_START,ACTION_END);
            contrast(night,source,PRIMARY,3,SELECTED,SOFT,BAR);
            contrast(night,source,HERO_TEXT,4.5,HERO,HERO_END,SELECTED);
            contrast(night,source,DANGER,4.5,PANEL,DANGER_FILL);
            contrast(night,source,WHITE,4.5,DELETE);
        }
        System.out.println("PASS AppearanceTest: "+checks+" checks");
    }
}
