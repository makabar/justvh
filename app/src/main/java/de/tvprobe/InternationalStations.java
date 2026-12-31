package de.tvprobe;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Offline candidate routing only. Recognition never authorizes network access. */
final class InternationalStations {
    enum Provider { RTVE, FRANCE_TV, CESKA_TELEVIZE, STVR, TVP, BBC, ORF, SRF, RTS, RSI, SMOTRIM, ARTE }
    private static final Pattern QUALITY = Pattern.compile("\\b(full hd|uhd|hdtv|hd|sd|4k|720p|1080i|1080p|2160p)\\b");
    private static final Map<String, Provider> NAMES = new HashMap<>();
    private static String key(String name) {
        if (name == null) return "";
        String n = Normalizer.normalize(name.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "").replace('ł','l').replaceAll("[^\\p{L}\\p{N}]+", " ");
        return QUALITY.matcher(n).replaceAll(" ").replace(" ", "");
    }
    private static void add(Provider provider, String... names) {
        for (String name : names) {
            Provider previous = NAMES.putIfAbsent(key(name), provider);
            if (previous != null && previous != provider) throw new IllegalStateException("Ambiguous station alias: " + name);
        }
    }
    static Provider lookup(String name) { return NAMES.get(key(name)); }
    static {
        add(Provider.RTVE, "La 1", "La 2", "TVE Internacional", "Clan", "Teledeporte", "TVE La 1", "TVE La 2");
        add(Provider.FRANCE_TV, "France 2", "France 3", "France 4", "France 5", "franceinfo");
        add(Provider.CESKA_TELEVIZE, "ČT1", "ČT2", "ČT24", "ČT sport", "ČT art", "ČT :D");
        add(Provider.STVR, "Jednotka", "Dvojka", "STVR 24", "STVR Šport", "RTVS 24", "RTVS Šport");
        add(Provider.TVP, "TVP1", "TVP2", "TVP Info", "TVP Kultura", "TVP Sport", "TVP Polonia");
        add(Provider.BBC, "BBC One", "BBC Two", "BBC Three", "BBC Four", "BBC One London", "BBC One Scotland", "BBC One Wales", "BBC One Northern Ireland");
        add(Provider.ORF, "ORF 1", "ORF 2", "ORF III", "ORF Sport Plus", "ORF 2 Wien", "ORF 2 Niederösterreich", "ORF 2 Burgenland", "ORF 2 Kärnten", "ORF 2 Oberösterreich", "ORF 2 Salzburg", "ORF 2 Steiermark", "ORF 2 Tirol", "ORF 2 Vorarlberg");
        add(Provider.SRF, "SRF 1", "SRF zwei", "SRF info");
        add(Provider.RTS, "RTS 1", "RTS 2", "RTS Un", "RTS Deux");
        add(Provider.RSI, "RSI LA 1", "RSI LA 2");
        add(Provider.SMOTRIM, "Россия 1", "Россия 24", "Россия Культура", "Rossiya 1", "Rossiya 24", "Rossiya Kultura");
        add(Provider.ARTE, "ARTE FR", "ARTE France");
    }
    static final class Route {
        final Provider international;
        final Broadcasters domestic;
        Route(String station){
            international=lookup(station);
            // Do not turn e.g. "ZDF Россия" into "ZDF" as a side effect of ASCII normalization.
            boolean latin=station!=null&&station.codePoints().noneMatch(c->Character.isLetter(c)
                    &&Character.UnicodeScript.of(c)!=Character.UnicodeScript.LATIN);
            domestic=international==null&&latin?Broadcasters.lookup(station):null;
        }
    }
    private InternationalStations() {}
}
