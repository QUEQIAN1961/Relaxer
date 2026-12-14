package io.github.queqian1961.relaxer;

/** Colors are scoped to the active catalog, independent of the playing track. */
enum Tone {
    //            Light NetEase, dark NetEase, light QQ,    dark QQ
    BG           (0xfff6f7fb, 0xff101016, 0xfff5f9f8, 0xff0e1416),
    BAR          (0xfffcfcff, 0xff191920, 0xfffbfefd, 0xff171e20),
    PANEL        (0xffffffff, 0xff22222c, 0xffffffff, 0xff20292b),
    SOFT         (0xffeaecf3, 0xff2b2b36, 0xffe7eeed, 0xff293436),
    RAISED       (0xffe2e5ee, 0xff3b3b48, 0xffdde9e6, 0xff354345),
    INK          (0xff202133, 0xfff7f7fc),
    MUTED        (0xff606276, 0xffb0b1c1, 0xff526562, 0xffabbfbc),
    ACCENT       (0xffc51840, 0xffff657e, 0xff006d49, 0xff4ce0a3),
    PRIMARY      (0xffe01f47, 0xffff5270, 0xff008658, 0xff25d991),
    ON_PRIMARY   (0xffffffff, 0xff240612, 0xffffffff, 0xff05261e),
    SELECTED     (0xffffe4eb, 0xff42202f, 0xffd7f6e8, 0xff123d33),
    EMPHASIS     (0xffffdce3, 0xff4c2234, 0xffbbf0da, 0xff135140),
    HERO         (0xffffd6e1, 0xff68243f, 0xffbaf1dc, 0xff105342),
    HERO_END     (0xffede6ff, 0xff30243e, 0xffdaf2f6, 0xff18323b),
    HERO_TEXT    (0xff84203a, 0xffffc0d0, 0xff075c42, 0xffa6f3d1),
    HAZE         (0xffe2e3ff, 0xff19162f, 0xffdaebff, 0xff14253a),
    GLOW         (0xffffd5e2, 0xff401522, 0xffb9f5de, 0xff0b3d30),
    SKY          (0xff673069, 0xff321c55, 0xff115960, 0xff0b2840),
    HORIZON      (0xffff788c, 0xffeb5578, 0xff65ddad, 0xff22b796),
    SUN          (0xffffeab6, 0xffffd5bd, 0xffffffc1, 0xffcffbe5),
    RIDGE        (0xffc44568, 0xff99325a, 0xff279f89, 0xff15726a),
    FOREST       (0xff511d50, 0xff3a153e, 0xff0a4553, 0xff073444),
    LAKE         (0xff220f2e, 0xff130e23, 0xff092537, 0xff061a26),
    TRACK        (0xffc5c9d7, 0xff555765, 0xffbecfca, 0xff4d605e),
    LINE         (0x19222745, 0x20ffffff),
    RIPPLE       (0x2017223e, 0x30ffffff),
    DANGER       (0xffb61c33, 0xffff91a2),
    DELETE       (0xffc51d3f, 0xffc51d3f),
    DANGER_FILL  (0xffffe2e8, 0xff542737),
    WHITE        (0xffffffff, 0xffffffff),
    CLEAR        (0,0);

    private final int light,dark,qqLight,qqDark;
    Tone(int light,int dark){this(light,dark,light,dark);}
    Tone(int light,int dark,int qqLight,int qqDark){
        this.light=light;this.dark=dark;this.qqLight=qqLight;this.qqDark=qqDark;
    }
    int resolve(boolean night,MusicPlatform platform){
        if(platform==MusicPlatform.BILIBILI)switch(this){
            case PRIMARY:return night?0xffff77ac:0xffce2468;
            case ACCENT:return night?0xffff89b9:0xffad1258;
            case SELECTED:return night?0xff412039:0xffffe4f0;
            case EMPHASIS:return night?0xff4b2040:0xffffd7eb;
            case GLOW:return night?0xff481730:0xffffd4e7;
            case HORIZON:return night?0xffe75e9d:0xffff7db3;
            case HAZE:return night?0xff142536:0xffd3efff;
            case SKY:return night?0xff142649:0xff326b99;
            case RIDGE:return night?0xff8c3766:0xffae447c;
            default:break;
        }
        if(platform==MusicPlatform.QQ)return night?qqDark:qqLight;
        return night?dark:light;
    }
}
