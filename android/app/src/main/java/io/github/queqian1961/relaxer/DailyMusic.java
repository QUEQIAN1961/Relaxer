package io.github.queqian1961.relaxer;

import java.time.LocalDate;
import java.util.*;

/** Original bilingual lines and repeatable selections keyed to the device's local day. */
final class DailyMusic {
    private static final String[][] LINES={
        {"把今天的一小段，留给自己。","Keep a little of today for yourself."},
        {"风穿过树梢，替傍晚调了音。","Wind in the treetops tunes the evening."},
        {"有些路，适合慢慢听完。","Some roads are worth a slow listen."},
        {"远处的灯，正一盏盏醒来。","Distant lights wake up one by one."},
        {"给匆忙的一天，留一个休止符。","Give this busy day a moment of rest."},
        {"一首旧歌，能打开很远的窗。","An old song opens a window far away."},
        {"海浪退去，沙滩还记得节拍。","The tide goes out. The sand keeps time."},
        {"把没说完的话，交给晚风。","Let the evening breeze finish your words."},
        {"有时，沉默也有好听的回声。","Even silence has a lovely echo."},
        {"今天的云，走得比我慢。","Today the clouds move slower than I do."},
        {"让雨落在窗外，歌留在屋里。","Rain outside, music inside."},
        {"唱错的那一句，也属于你。","Even the note you missed is yours."},
        {"月光落在琴键上，夜就亮了。","Moonlight on the keys lights up the night."},
        {"走慢一点，能听见街角的春天。","Slow down. Spring is singing around the corner."},
        {"天色渐暗，旋律渐渐清晰。","As daylight fades, the melody grows clearer."},
        {"耳机里，藏着一条回家的路。","There’s a way home in these headphones."},
        {"你听，窗台的雨也会即兴。","Listen. Rain on the sill can improvise too."},
        {"日落很短，够听完一首歌。","A sunset lasts just long enough for a song."},
        {"轻轻哼几句，路就近了一点。","Hum a few bars and the road feels shorter."},
        {"给明天留点好奇，给今天一首歌。","Save a little wonder for tomorrow and a song for today."},
        {"风停了，树叶还在轻轻合唱。","The wind has stopped. The leaves are still singing."},
        {"日子有快有慢，跟着自己的拍子。","Days change tempo. Keep your own beat."},
        {"想念有时只有一段前奏那么长。","Sometimes longing lasts just an intro."},
        {"一杯茶的工夫，听一场小小的海。","A cup of tea, a little sea of sound."},
        {"留一扇窗，让清晨唱进来。","Leave a window open for the morning song."},
        {"把脚步放轻，听城市换气。","Step softly and hear the city breathe."},
        {"有些相遇，从同一首歌开始。","Some friendships begin with the same song."},
        {"夜色铺开，星星各自入座。","Night unfolds. The stars take their seats."},
        {"生活里也有值得重听的片段。","Some moments in life deserve a replay."},
        {"等红灯的短短几秒，也能跳舞。","Even a red light leaves time for a dance."},
        {"把好心情，分给回家路上的风。","Share your joy with the breeze on the way home."}
    };
    static String[] line(LocalDate day){
        return LINES[(int)Math.floorMod(day.toEpochDay(),(long)LINES.length)];
    }
    static <T> List<T> sample(Collection<T> pool,LocalDate day,int batch,int count){
        List<T> choices=new ArrayList<>(pool);
        int size=choices.size();
        if(size==0 || count<=0)return Collections.emptyList();
        Collections.shuffle(choices,new Random(day.toEpochDay()*0x9e3779b97f4a7c15L));
        int step=size>count?count:1;
        Collections.rotate(choices,-(int)((long)step*batch%size));
        return new ArrayList<>(choices.subList(0,Math.min(size,count)));
    }
}
