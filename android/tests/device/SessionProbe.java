package io.github.queqian1961.relaxer;

import android.app.Instrumentation;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.graphics.Bitmap;
import static io.github.queqian1961.relaxer.MusicPlatform.*;

/** Runs only in the isolated probe APK. Each phase runs in a fresh Android process. */
public final class SessionProbe extends Instrumentation {
    private String phase;
    private static void check(boolean valid){if(!valid)throw new AssertionError();}
    @Override public void onCreate(Bundle args){phase=args.getString("phase");start();}
    @Override public void onStart(){
        Bundle report=new Bundle();
        try {
            check(getTargetContext().getPackageName().equals("io.github.queqian1961.relaxer.sessionprobe"));
            MusicAccount.init(getTargetContext());
            SharedPreferences store=getTargetContext().getSharedPreferences("music_sessions",0);
            switch(phase){
                case "write":
                    for(MusicPlatform p:values()){
                        MusicAccount sample=new MusicAccount(p,"fixture-"+p.name(),"100","sample",2);
                        MusicAccount.accept(sample,sample.seal());
                        String raw=store.getString(p.name(),"");
                        check(!raw.isEmpty() && !raw.contains("fixture-") && !raw.contains("sample"));
                    }
                    break;
                case "read":
                    for(MusicPlatform p:values()){
                        MusicAccount account=MusicAccount.current(p);
                        check(account!=null && account.platform==p && account.token.equals("fixture-"+p.name()));
                        check(account.cookies().contains(p==QQ?"qm_keyst=":"MUSIC_U="));
                        check(!account.cookies().contains(p.other().name()));
                    }
                    MusicAccount.forget(NETEASE);
                    check(MusicAccount.current(NETEASE)==null && MusicAccount.saved(QQ));
                    break;
                case "separation":
                    check(!MusicAccount.saved(NETEASE) && MusicAccount.current(QQ)!=null);
                    store.edit().putString("NETEASE",store.getString("QQ",null)).commit();
                    check(MusicAccount.current(NETEASE)==null);
                    MusicAccount.forget(NETEASE);MusicAccount.forget(QQ);
                    break;
                case "clear":
                    for(MusicPlatform p:values())check(!MusicAccount.saved(p) && MusicAccount.current(p)==null);
                    break;
                case "NETEASE":case "QQ":
                    MusicPlatform p=MusicPlatform.valueOf(phase);
                    check(!MusicAccount.saved(p));
                    ScanLogin login=new ScanLogin(p);
                    Bitmap image=login.start();
                    check(image.getWidth()>100 && image.getHeight()==image.getWidth());
                    image.recycle();
                    Thread.sleep(2000);
                    check(login.poll()==ScanLogin.State.WAIT);
                    check(!MusicAccount.saved(p));
                    break;
                default:throw new IllegalArgumentException();
            }
            check(store.edit().commit());
            report.putString("result","PASS "+phase);
            finish(-1,report);
        }catch(Throwable error){
            report.putString("result","FAIL "+phase+" "+error.getClass().getSimpleName());
            finish(0,report);
        }
    }
}
