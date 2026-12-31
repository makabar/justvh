package de.tvprobe;

import java.util.Locale;

final class AudioLabelTests {
    private static int n;
    private static String german(AudioLabels.Role role){
        switch(role){
            case DESCRIPTION:return "Audiodeskription";
            case CLEAN:return "Klare Sprache";
            case HEARING:return "Für Hörgeschädigte";
            case COMMENTARY:return "Kommentar";
            case ORIGINAL:return "Originalton";
            case DUB:return "Synchronfassung";
            default:throw new AssertionError(role);
        }
    }
    static void same(String expected,String got){
        if(!expected.equals(got))throw new AssertionError("Expected <"+expected+"> got <"+got+">");
        n++;
    }
    static void check(String expected,String... raw){
        AudioLabels a=new AudioLabels("deu","a52",Locale.GERMAN,AudioLabelTests::german);
        for(String s:raw)a.read(s);
        same(expected,a.text());
    }
    public static void main(String[] args){
        for(String s:new String[]{"Audio description for the visually impaired","Audiodescription for the visually ...",
            "Audio Description for the Visually Impaired [German]","Track 2 - [Deutsch] - Audio description (AD)",
            "VISUALLY IMPAIRED COMMENTARY","Audio-description for the visually impaired [PID: 123]","AD",
            "Track 1 - AudioDescription for the visually … [German]","Hörfilm"})
            check("Audiodeskription",s);
        check("Klare Sprache","Clean Audio","Clean audio [German]","Klare Sprache","PID 432");
        check("Klare Sprache","Track 3 - [German]","CLEAN AUDIO (ID: 0x85)");
        check("Für Hörgeschädigte","Hearing impaired","For the hard of hearing");
        check("Kommentar","Audio Commentary");
        check("Originalton","Original language");
        check("Synchronfassung","Dubbed audio");
        check("Studio 54","Track #4 - Studio 54 (ID 456)");
        check("BBC Radio 2","BBC Radio 2");
        check("Dolby Digital 5.1","Dolby Digital 5.1");
        check("Spiel 1 · Kommentar","Spiel 1 - Commentary");
        for(String s:new String[]{null,"","123","1/524","ID: 42","[PID 502]","Track 4 - [German]",
                "Spur 2 - [Deutsch]","Track ID 376","Audio track #1","0x101","AC3","ID=109 (0x6d)"})check("",s);
        AudioLabels a=new AudioLabels("ger","a52",Locale.GERMAN,AudioLabelTests::german);
        a.role(AudioLabels.Role.DESCRIPTION);
        a.read("Track 2 - [German] - Audio description for the visually impaired");
        same("Deutsch · Audiodeskription · AC-3 (Dolby Digital) · 6 ch · 448 kbit/s",
            AudioInfo.describe("ger","a52",6,448000,a.text(),Locale.GERMAN));
        AudioLabels b=new AudioLabels(null,null,Locale.GERMAN,AudioLabelTests::german);
        b.read("Track 4 - [English]");
        same("Englisch",b.text());
        System.out.println("OK: "+n+" audio label checks");
    }
}
