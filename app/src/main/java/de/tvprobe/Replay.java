package de.tvprobe;

import okhttp3.OkHttpClient;

/** A single verified media source. Never a website, a search result or a TVH ticket. */
final class Replay {
    final String url;
    final boolean window;
    final Show show;
    Replay(Show s,String u,boolean w){show=s;url=u;window=w;}
    String source(){return window?Words.text(R.string.ui_channel_stream_412):Words.text(R.string.ui_catch_up_413);}
    String action(){return source()+Words.text(R.string.ui_start_over_389);}
    long span(){return (show.stop-show.start)*1000L;}
    static final OkHttpClient playback=ReplayNetwork.playback();
}
