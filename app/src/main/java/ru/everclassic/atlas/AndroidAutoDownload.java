package ru.everclassic.atlas;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import java.io.*;
import java.util.*;

final class AndroidAutoDownload {
    private static int mode(Context c){return UpdatePreferences.downloadMode(c.getSharedPreferences("atlas_settings",Context.MODE_PRIVATE).getInt(UpdatePreferences.DOWNLOAD_KEY,UpdatePreferences.DEFAULT_DOWNLOAD));}
    private static final class Connection {
        final Context context;final ConnectivityManager manager;final Network network;final int mode;
        Connection(Context c){context=c;manager=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);network=manager==null?null:manager.getActiveNetwork();mode=AndroidAutoDownload.mode(c);}
        boolean allowed(){
            if(network==null||!network.equals(manager.getActiveNetwork())||mode!=AndroidAutoDownload.mode(context))return false;
            NetworkCapabilities caps=manager.getNetworkCapabilities(network);
            return UpdatePreferences.automaticDownloadAllowed(mode,caps!=null&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI));
        }
        InputStream open(String url,ReleaseNetwork.Cancel cancel)throws IOException{
            ReleaseNetwork.check(cancel);if(!allowed())throw new InterruptedIOException("Network changed");
            return ReleaseNetwork.https(url,cancel,network::openConnection);
        }
    }
    static boolean allowed(Context c){return new Connection(c).allowed();}
    static boolean prefetch(Context context,AndroidUpdateScreen.Snapshot snapshot,ReleaseNetwork.Cancel parent)throws Exception {
        Context c=context.getApplicationContext();Connection connection=new Connection(c);if(!connection.allowed())return false;
        Set<String> selected=AutoDownloadPolicy.selected(snapshot.model);
        ReleaseNetwork.Cancel cancel=()->parent.cancelled()||!connection.allowed()||snapshot.revision!=ContentMutations.revision()||AndroidApkInstaller.state(c).getInt("session",-1)>=0;
        boolean complete=true;
        for(String name:selected){ReleaseNetwork.check(cancel);if(!AndroidReleaseLoader.prefetch(c,snapshot.release,name,cancel,connection::open))complete=false;}
        return complete;
    }
    private AndroidAutoDownload(){}
}
