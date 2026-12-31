package de.tvprobe;

import java.util.ArrayList;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Normalize display text only. Player IDs and the order of the tracks stay with AudioChoices. */
final class AudioLabels {
    private static Pattern pattern(String s){
        return Pattern.compile(s,Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
    }
    enum Role {
        DESCRIPTION("(?:audio[ -]?description|descriptive audio|audio described)(?:[ -]+(?:for[ -]+)?(?:the[ -]+)?(?:visually[ -]+impaired|blind|visually(?=\\s*(?:…|\\.\\.\\.)))|[ -]+for the blind)?|(?:for (?:the )?)?visually[ -]+impaired(?: commentary)?|visual[ -]+impaired commentary|audiodeskription|hörfilm"),
        CLEAN("clean[ -]?audio|clear (?:audio|speech|dialogue?)|enhanced (?:dialogue?(?: intelligibility)?|speech)|klare sprache"),
        HEARING("(?:audio )?(?:for (?:the )?)?(?:hearing[ -]+impaired|hard[ -]+of[ -]+hearing|deaf(?: and hard of hearing)?)|für hörgeschädigte"),
        ORIGINAL("original(?:[ -]+(?:language|version|audio|sound(?:track)?|ton))?"),
        DUB("dubbed(?: (?:audio|version))?|synchronfassung"),
        COMMENTARY("audio[ -]?commentary|commentary|kommentar");
        final Pattern expression;
        Role(String regex){expression=pattern("\\b(?:"+regex+")\\b(?:\\s*(?:…|\\.\\.\\.))?");}
    }
    private static final Pattern ID=pattern("\\b(?:(?:audio|track|stream)[ _-]*)?(?:a?pid|id)\\s*[:=#-]?\\s*(?:0x[0-9a-f]+|\\d+(?:/\\d+)?)\\b(?:\\s*\\(0x[0-9a-f]+\\))?");
    private static final Pattern NUMBER=pattern("^(?:(?:audio[ -]?)?track|tonspur|spur|titel|piste|pista|stopa|ścieżka|дорожка)\\s*[:#-]?\\s*\\d+\\b(?!\\.\\d)");
    private static final Pattern RAW_ID=pattern("^(?:#?\\d+(?:/\\d+)?|0x[0-9a-f]+)$");
    private static final Pattern BREAK=pattern("\\s+[-–—/]\\s+|[\\[\\](){},;|·]+");
    private static final Pattern EDGES=pattern("^[\\s:–—-]+|[\\s:–—-]+$");
    private final Locale locale;
    private final Function<Role,String> translation;
    private final ArrayList<String> details=new ArrayList<>();
    private final String language,encoding;
    private static final String[] LANGUAGES={"de","en","es","fr","pl","cs","sk","ru","it","nl","pt","tr"};

    AudioLabels(String code,String codec,Locale locale,Function<Role,String> translation){
        this.locale=locale;
        this.translation=translation;
        language=AudioInfo.language(code,locale);
        encoding=AudioInfo.codec(codec);
    }
    private void add(String s){
        if(s.isEmpty()||language.equalsIgnoreCase(s)||encoding.equalsIgnoreCase(s))return;
        for(String old:details)if(old.equalsIgnoreCase(s))return;
        details.add(s);
    }
    void role(Role role){add(translation.apply(role));}
    void read(String text){
        if(text==null||text.isEmpty())return;
        String cleaned=ID.matcher(text.replace('\u00a0',' ')).replaceAll(" ");
        for(String part:BREAK.split(cleaned)){
            String s=EDGES.matcher(NUMBER.matcher(part.trim()).replaceFirst("")).replaceAll("");
            if(s.isEmpty()||RAW_ID.matcher(s).matches())continue;
            // VLC may include a language in brackets even when metadata already gives it.
            for(String code:LANGUAGES){
                Locale l=Locale.forLanguageTag(code);
                if(s.equalsIgnoreCase(l.getDisplayLanguage(Locale.ENGLISH))||s.equalsIgnoreCase(l.getDisplayLanguage(l))){
                    s=l.getDisplayLanguage(locale);
                    break;
                }
            }
            if(s.equalsIgnoreCase("AD")){role(Role.DESCRIPTION);continue;}
            if(s.equalsIgnoreCase("AC3")&&encoding.startsWith("AC-3"))continue;
            for(Role role:Role.values()){
                if(role.expression.matcher(s).find()){
                    role(role);
                    s=role.expression.matcher(s).replaceAll(" ");
                }
            }
            s=EDGES.matcher(s).replaceAll("").replaceAll("\\s+"," ");
            if(!RAW_ID.matcher(s).matches())add(s);
        }
    }
    String text(){return String.join(" · ",details);}
}
