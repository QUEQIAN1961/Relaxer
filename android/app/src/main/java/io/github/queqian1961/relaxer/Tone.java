package io.github.queqian1961.relaxer;

/** Colors are scoped to the active catalog, independent of the playing track. */
enum Tone {
    //               NetEase (light, dark)    QQ                      Bilibili                Kugou                   Qishui
    BG            (0xfff6f7fb,0xff101016,   0xfff5f9f8,0xff0e1416,   0xfffff7fb,0xff161018,   0xfff5f9fd,0xff0d131b,   0xfff8f9f4,0xff090b0a),
    BAR           (0xfffcfcff,0xff191920,   0xfffbfefd,0xff171e20,   0xfffffcfe,0xff201920,   0xfffbfdff,0xff161e29,   0xfffdfef9,0xff121511),
    PANEL         (0xffffffff,0xff22222c,   0xffffffff,0xff20292b,   0xffffffff,0xff2c222b,   0xffffffff,0xff1c2836,   0xffffffff,0xff1a1e19),
    SOFT          (0xffeaecf3,0xff2b2b36,   0xffe7eeed,0xff293436,   0xfff6eaf2,0xff392d37,   0xffe7eff6,0xff263545,   0xffecefe4,0xff282e23),
    RAISED        (0xffe2e5ee,0xff3b3b48,   0xffdde9e6,0xff354345,   0xffeedfe9,0xff483747,   0xffdae8f2,0xff354658,   0xffe2e8d9,0xff373e32),
    INK           (0xff202133,0xfff7f7fc,   0xff202133,0xfff7f7fc,   0xff2d1d2a,0xfffff5fb,   0xff162335,0xfff5fbff,   0xff161a12,0xfffafbf4),
    MUTED         (0xff606276,0xffb0b1c1,   0xff526562,0xffabbfbc,   0xff735566,0xffcdb6c8,   0xff4e6174,0xffb6c7d8,   0xff59604f,0xffbdc8b3),
    ACCENT        (0xffc01828,0xffff7069,   0xff006d49,0xff4ce0a3,   0xffaf1768,0xffff9ed0,   0xff005fa7,0xff78cfff,   0xff40620b,0xffd4fc46),
    PRIMARY       (0xffbb2353,0xffff739d,   0xff3a711b,0xff9bd854,   0xffad2f70,0xffffbedb,   0xff006b89,0xff5fd8ff,   0xff628700,0xffb9f632),
    ON_PRIMARY    (0xffffffff,0xff240612,   0xffffffff,0xff05261e,   0xffffffff,0xff30071e,   0xffffffff,0xff032334,   0xff0a1005,0xff0a1005),
    SELECTED      (0xffffe6e6,0xff421f25,   0xffd7f6e8,0xff123d33,   0xffffe2f3,0xff481f39,   0xffd8eeff,0xff103951,   0xffe9f7be,0xff304119),
    EMPHASIS      (0xffffdedc,0xff4c2328,   0xffbbf0da,0xff135140,   0xffffd8ec,0xff572143,   0xffc4e6ff,0xff0f4965,   0xffdcf69c,0xff374e18),
    HERO          (0xffffdad6,0xff68252a,   0xffbaf1dc,0xff105342,   0xffffd8eb,0xff68234a,   0xffbce5ff,0xff0c4a6a,   0xfffff39e,0xff48400a),
    HERO_END      (0xffffe8dd,0xff371e2c,   0xffdaf2f6,0xff18323b,   0xffefdfff,0xff3c2344,   0xffdceaff,0xff192e52,   0xffbdf9bd,0xff083c2c),
    HERO_TEXT     (0xff84202a,0xffffc0c0,   0xff075c42,0xffa6f3d1,   0xff82124d,0xffffc2e3,   0xff074669,0xffc0edff,   0xff294900,0xffe8ffa0),
    HAZE          (0xffe2e3ff,0xff19162f,   0xffdaebff,0xff14253a,   0xffefe4ff,0xff281832,   0xffe3eaff,0xff152035,   0xffe6e9e1,0xff050606),
    GLOW          (0xffffd8d5,0xff45151a,   0xffb9f5de,0xff0b3d30,   0xffffcde9,0xff521637,   0xffb8e5ff,0xff0c3962,   0xffadf7a2,0xff004d29),
    SKY           (0xff673049,0xff401f32,   0xff115960,0xff0b2840,   0xff7c327e,0xff481b58,   0xff184b81,0xff102647,   0xff0c1611,0xff040907),
    HORIZON       (0xffff776c,0xffeb5154,   0xff65ddad,0xff22b796,   0xffff80c4,0xffeb5fab,   0xff58baff,0xff109dfe,   0xff76df4e,0xff4abb43),
    SUN           (0xffffeab6,0xffffd5bd,   0xffffffc1,0xffcffbe5,   0xffffe5eb,0xffffc9e5,   0xfffff2c6,0xffceefff,   0xffffed44,0xffffed38),
    RIDGE         (0xffc4464a,0xff992f43,   0xff279f89,0xff15726a,   0xffc4458a,0xff9f356e,   0xff2681c8,0xff155d89,   0xff358350,0xff196643),
    FOREST        (0xff511d36,0xff3a1529,   0xff0a4553,0xff073444,   0xff5b1d58,0xff361635,   0xff124b71,0xff0a3453,   0xff0d3324,0xff072318),
    LAKE          (0xff240f22,0xff130e1a,   0xff092537,0xff061a26,   0xff24102f,0xff170d1e,   0xff092139,0xff061526,   0xff060909,0xff020604),
    TRACK         (0xffc5c9d7,0xff555765,   0xffbecfca,0xff4d605e,   0xffdbc2d3,0xff664c5e,   0xffbccfdf,0xff485d72,   0xffc2ceb4,0xff505d43),
    LINE          (0x19222745,0x20ffffff),
    RIPPLE        (0x2017223e,0x30ffffff),
    DANGER        (0xffb61c33,0xffff91a2),
    DELETE        (0xffc51d3f,0xffc51d3f),
    DANGER_FILL   (0xffffe2e8,0xff542737),
    WHITE         (0xffffffff,0xffffffff),
    CLEAR         (0,0),
    // Background pigments: the two named colors and an interleaved blended light.
    LIGHT_CORE    (0xfff25772,0xffc62d54,   0xff28bf83,0xff238a5b,   0xfff879ac,0xffb63579,   0xff439aff,0xff1e63bc,   0,0),
    LIGHT_SPARK   (0xffa06cf5,0xff783ccb,   0xffe7da3f,0xffab9026,   0xffffffff,0xffffffff,   0xff53e1f9,0xff2196b1,   0,0),
    LIGHT_MIX     (0xffcf62c4,0xffab4caa,   0xff8fd45e,0xff648f31,   0xfff8aed1,0xffc65d95,   0xff5bbbe9,0xff287ba6,   0,0),
    // These three stops interpolate along with every other role during platform changes.
    AURA          (0xffffef86,0xff584600),
    ACTION_START  (0xffffe838,0xffffea38),
    ACTION_END    (0xff50eb68,0xff41fa90);

    private final int light,dark,qqLight,qqDark,biliLight,biliDark,kugouLight,kugouDark,qishuiLight,qishuiDark;
    Tone(int light,int dark){this(light,dark,light,dark,light,dark,light,dark,light,dark);}
    Tone(int light,int dark,int qqLight,int qqDark,int biliLight,int biliDark,
          int kugouLight,int kugouDark,int qishuiLight,int qishuiDark){
        this.light=light;this.dark=dark;this.qqLight=qqLight;this.qqDark=qqDark;
        this.biliLight=biliLight;this.biliDark=biliDark;this.kugouLight=kugouLight;this.kugouDark=kugouDark;
        this.qishuiLight=qishuiLight;this.qishuiDark=qishuiDark;
    }
    int resolve(boolean night,MusicPlatform platform){
        if(platform==MusicPlatform.APPLE){
            if(this==PRIMARY || this==ACCENT || this==ACTION_END || this==ACTION_START)return night?0xffff8795:0xffbd1231;
            if(this==LIGHT_CORE)return 0xfffa233b;
            if(this==LIGHT_SPARK)return 0xffffffff;
            if(this==LIGHT_MIX)return 0xffff91a0;
        }
        if(platform==MusicPlatform.QISHUI)return night?qishuiDark:qishuiLight;
        if(this==ACTION_START || this==ACTION_END)return PRIMARY.resolve(night,platform);
        if(this==AURA)return GLOW.resolve(night,platform)&0xffffff;
        if(platform==MusicPlatform.KUGOU)return night?kugouDark:kugouLight;
        if(platform==MusicPlatform.BILIBILI)return night?biliDark:biliLight;
        if(platform==MusicPlatform.QQ)return night?qqDark:qqLight;
        return night?dark:light;
    }
}
