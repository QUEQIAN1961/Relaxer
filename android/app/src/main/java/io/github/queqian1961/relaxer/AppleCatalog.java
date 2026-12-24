package io.github.queqian1961.relaxer;

import android.content.Context;
import android.os.*;
import android.webkit.WebView;
import java.io.*;
import java.util.concurrent.*;
import org.json.*;

/** Read only public catalog resources through the Apple page's MusicKit instance.
 * Work is submitted from the existing network pool. WebView stays on the main thread.
 */
final class AppleCatalog implements AppleMusic.Catalog {
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Context context;
    private WebView web;
    private int serial,requests;
    private final Runnable expire=()->{
        if(web!=null && requests==0){web.destroy();web=null;}
    };
    AppleCatalog(Context context){this.context=context.getApplicationContext();}
    @Override public JSONArray get(String market,String path,String type)throws IOException,JSONException{
        if(Looper.myLooper()==Looper.getMainLooper())throw new IOException("Catalog on UI thread");
        Request r=new Request("/v1/catalog/"+market+"/"+path,type);
        ui.post(r::start);
        try{
            // Artist search and top tracks have public iTunes fallbacks. A cold
            // MusicKit page should not hold up the entire artist screen.
            boolean artist="artists".equals(type) || path.startsWith("artists/");
            String reply=r.result.get(artist?6:22,TimeUnit.SECONDS);
            if("null".equals(reply) || reply==null)throw new IOException("Apple Music catalog unavailable");
            return new JSONArray(reply);
        }catch(InterruptedException e){
            Thread.currentThread().interrupt();throw new InterruptedIOException();
        }catch(TimeoutException|ExecutionException e){throw new IOException(e);}
        finally{ui.post(r::finish);}
    }
    private final class Request {
        final CompletableFuture<String> result=new CompletableFuture<>();
        final String path,type;
        String key;
        boolean sent,finished;
        Request(String path,String type){this.path=path;this.type=type;}
        void start(){
            ++requests;ui.removeCallbacks(expire);
            key="relaxerCatalog"+(++serial);
            try{
                if(web==null){
                    web=AppleSession.browser(context.getApplicationContext(),false);
                    web.loadUrl(AppleSession.home());
                }
                check();
            }catch(RuntimeException e){result.completeExceptionally(e);}
        }
        void check(){
            if(finished)return;
            String select=type.isEmpty()?"res.data.data":"res.data.results["+JSONObject.quote(type)+"]?.data||[]";
            String js=sent?"return window."+key+";":
                "window."+key+"=null;m.api.music("+JSONObject.quote(path)+").then(function(res){"+
                "window."+key+"="+select+";}).catch(function(){window."+key+"=false;});return true;";
            AppleSession.evaluate(web,js,value->{
                if(finished)return;
                if("false".equals(value)){result.complete(null);return;}
                if(sent && value!=null && value.startsWith("[")){result.complete(value);return;}
                if("true".equals(value))sent=true;
                ui.postDelayed(this::check,200);
            });
        }
        void finish(){
            finished=true;
            if(web!=null && sent)AppleSession.evaluate(web,"delete window."+key+";return true;",null);
            if(--requests==0)ui.postDelayed(expire,45000);
        }
    }
}
