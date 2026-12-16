package io.github.queqian1961.relaxer;

import java.io.IOException;
import org.json.JSONObject;

/**
 * This build has no provider-issued account integration. Guest requests use Qishui,
 * never this boundary. A browser or official-app login is not a Relaxer grant.
 */
final class QishuiTransport {
    private QishuiTransport(){}
    static boolean accountEnabled(){return false;}
    static JSONObject request(MusicAccount user,String operation,String... params)throws IOException{
        throw QishuiClient.unsupported(0);
    }
}
