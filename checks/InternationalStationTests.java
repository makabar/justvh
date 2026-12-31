package de.tvprobe;
final class InternationalStationTests {
    private static int count;
    private static void check(String name, InternationalStations.Provider expected) {
        if (InternationalStations.lookup(name) != expected) throw new AssertionError("Unexpected provider: " + name);
        count++;
    }
    public static void main(String[] args) {
        check("ČT 1 HD", InternationalStations.Provider.CESKA_TELEVIZE);
        check("CT1 HD", InternationalStations.Provider.CESKA_TELEVIZE);
        check("TVP 1 HD", InternationalStations.Provider.TVP);
        check("France 2 UHD", InternationalStations.Provider.FRANCE_TV);
        check("LA 1 HD", InternationalStations.Provider.RTVE);
        check("Rossiya 1", InternationalStations.Provider.SMOTRIM);
        check("Россия 1 HD", InternationalStations.Provider.SMOTRIM);
        check("BBC One London HD", InternationalStations.Provider.BBC);
        check("ORF 2 Wien HD", InternationalStations.Provider.ORF);
        check("SRF zwei", InternationalStations.Provider.SRF);
        check("RTS Un", InternationalStations.Provider.RTS);
        check("RSI LA 1", InternationalStations.Provider.RSI);
        check("Jednotka HD", InternationalStations.Provider.STVR);
        check("ARTE FR", InternationalStations.Provider.ARTE);
        for (String name : new String[]{null,"","RTL","WDR 2","BBC One Extra","TVP Radio","ONE Russia","24","Sport","La 1 Extra"}) check(name,null);
        System.out.println("International station tests: " + count + " passed");
    }
}
