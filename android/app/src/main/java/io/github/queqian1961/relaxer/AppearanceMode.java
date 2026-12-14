package io.github.queqian1961.relaxer;

enum AppearanceMode {
    SYSTEM("跟随系统"), LIGHT("浅色"), DARK("深色");
    final String title;
    AppearanceMode(String title){this.title=title;}
    static AppearanceMode read(String value){
        for(AppearanceMode mode:values())if(mode.name().equals(value))return mode;
        return SYSTEM;
    }
    boolean night(boolean systemNight){return this==SYSTEM?systemNight:this==DARK;}
}
