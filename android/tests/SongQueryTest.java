package io.github.queqian1961.relaxer;

public final class SongQueryTest {
    public static void main(String[] args) {
        SongQuery artist = new SongQuery("Beyond");
        assert !artist.matches("北京北京","汪峰");
        assert !artist.matches("夜空中最亮的星","逃跑计划");
        assert artist.matches("灰色轨迹","BEYOND");
        SongQuery title = new SongQuery(" Pale   Moonlight ");
        assert title.matches("Pale Moonlight","宋骏宇");
        assert !title.matches("恋爱频率","Sasa","Cover");
        assert !title.matches("Moonlight","有人");
        assert new SongQuery("Ｂｅｙｏｎｄ 轨迹").matches("灰色轨迹","Beyond");
        assert new SongQuery("周杰伦  晴天").matches("晴天","周杰伦");
        assert new SongQuery("紅豆").matches("红豆","王菲","紅豆");
        System.out.println("PASS SongQueryTest: 9 checks");
    }
}
