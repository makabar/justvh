package de.tvprobe;

import java.util.*;
import java.util.regex.*;

/**
 * Pure matching rules shared by provider schedules and the public index.
 * A schedule has an airtime. The timestamp of an indexed file may be its
 * publication date. They deliberately use different evidence.
 */
final class Catalogue {
    static final int QUERY_LIMIT=4;
    private static final Pattern PART=Pattern.compile("\\(\\s*0*(\\d{1,3})\\s*/\\s*\\d{1,3}\\s*\\)");
    private static final Pattern EP=Pattern.compile("\\b(?:folge|episode|teil|s\\d{1,4}\\s*e)\\s*0*(\\d{1,5})\\b");
    private static final Pattern SEASON=Pattern.compile("\\b(?:staffel\\s*|s)0*(\\d{1,4})(?=\\b|e)");
    private static final Pattern EXTRA=Pattern.compile("\\b(trailer|teaser|vorschau|ausschnitt|kurzfassung|making of|livestream|live stream)\\b");
    private static final Pattern VERSION=Pattern.compile("(?iu)\\s*\\((mit untertiteln?|untertitel|audiodeskription|mit audiodeskription|ad|ut|deutsche fassung|originalfassung|klare sprache|hd|uhd)\\)\\s*$");
    private static final Pattern PARTS=Pattern.compile("\\s+[-–—|]\\s+|[:.]\\s+");
    private static final Pattern GENERIC=Pattern.compile("(?:neue )?(?:folge|teil|episode|staffel) [0-9 ]+|live|wiederholung|nachrichten|reportage|dokumentation|untertitel|magazin|fernsehfilm|krimi|doku|serie|(?:dokumentarfilm |dokumentation |film |reportage |doku )?(?:deutschland|frankreich|italien|osterreich|schweiz|usa|grossbritannien)(?: [a-z]+){0,2}(?: (?:19|20)[0-9]{2})?");
    private static final Pattern REGULAR=Pattern.compile("\\b(aktuell|magazin|live|sport|heute|nachrichten|show|extra|spezial|journal|reportage|folge|teil|staffel|episode|woche|concert|konzert)\\b");
    private static String value(Pattern p,String s){
        Matcher m=p.matcher(s);
        return m.find()?m.group(1):"";
    }
    private static boolean conflict(String a,String b){return !a.isEmpty()&&!b.isEmpty()&&!a.equals(b);}
    static String stripVersion(String s){return VERSION.matcher(s).replaceFirst("").trim();}
    private static String clean(String s){
        return ReplayRules.norm(PART.matcher(stripVersion(s)).replaceAll(" "));
    }
    static boolean specific(String s){
        String n=ReplayRules.norm(s);
        return n.length()>=6&&!GENERIC.matcher(n).matches();
    }
    private static boolean contains(String text,String term){
        if(term.isEmpty())return false;
        int from=0;
        while((from=text.indexOf(term,from))>=0){
            int end=from+term.length();
            if((from==0||text.charAt(from-1)==' ')&&(end==text.length()||text.charAt(end)==' '))return true;
            from++;
        }
        return false;
    }
    private static Set<String> words(String s){
        return wordsFromNormal(ReplayRules.norm(s.substring(0,Math.min(s.length(),1600))));
    }
    private static Set<String> wordsFromNormal(String normalized){
        HashSet<String> set=new HashSet<>();
        for(String w:normalized.split(" "))
            if(w.length()>=5)set.add(w);
        return set;
    }
    private static boolean related(String a,String b){
        if(a.isEmpty()||b.isEmpty())return false;
        if(a.equals(b))return true;
        if(specific(a)&&contains(b,a)||specific(b)&&contains(a,b))return true;
        Set<String> x=words(a),y=words(b);
        int needed=Math.max(3,(Math.max(x.size(),y.size())*4+4)/5);
        x.retainAll(y);
        return x.size()>=needed;
    }
    private static void addTerm(Map<String,String> terms,String text){
        String term=text.trim().replaceAll("\\s+"," ");
        if(term.isEmpty()||term.length()>150||term.contains("://")||term.contains("@"))return;
        String key=ReplayRules.norm(term);
        if(!key.isEmpty()&&!terms.containsKey(key))terms.put(key,term);
    }
    static List<String> queries(String name,String sub,boolean split){
        Map<String,String> terms=new LinkedHashMap<>();
        if(name.contains("://")||name.contains("@")||name.length()>512)return new ArrayList<>();
        addTerm(terms,stripVersion(name));
        if(specific(sub))addTerm(terms,sub);
        String unnumbered=PART.matcher(stripVersion(name)).replaceAll(" ").trim();
        if(specific(unnumbered))addTerm(terms,unnumbered);
        if(split){
            String[] parts=PARTS.split(unnumbered,2);
            if(parts.length==2){
                if(specific(parts[1]))addTerm(terms,parts[1]);
                if(specific(parts[0]))addTerm(terms,parts[0]);
            }
        }
        return new ArrayList<>(terms.values());
    }
    final String title,sub;
    final long start,duration;
    private final String part,episode,season;
    private final Set<String> evidence;
    private final boolean distinctTitle,distinctSub,numbered;
    Catalogue(String name,String subtitle,String description,long at,long length){
        title=clean(name);sub=clean(subtitle);
        start=at;duration=length;
        distinctTitle=specific(title);distinctSub=specific(sub);
        String both=title+" "+sub;
        part=value(PART,name+" "+subtitle);
        episode=value(EP,both);season=value(SEASON,both);
        numbered=!part.isEmpty()||!episode.isEmpty()||!season.isEmpty();
        evidence=words(description);evidence.removeAll(words(both));
    }
    private boolean conflicts(String name,String extra){
        if(!numbered)return false;
        String raw=name+" "+extra;
        String n=ReplayRules.norm(raw);
        String theirPart=value(PART,raw),theirEpisode=value(EP,n);
        return conflict(part,theirPart)||conflict(episode,theirEpisode)||conflict(season,value(SEASON,n))
            ||(episode.isEmpty()&&theirPart.isEmpty()&&conflict(part,theirEpisode))
            ||(part.isEmpty()&&theirEpisode.isEmpty()&&conflict(episode,theirPart));
    }
    private boolean sameStory(String text,String normalized){
        if(evidence.size()<6||text.isEmpty())return false;
        Set<String> other=normalized!=null&&text.length()<=1600?wordsFromNormal(normalized):words(text);
        int min=Math.max(6,(Math.min(other.size(),evidence.size())*3+4)/5);
        other.retainAll(evidence);
        return other.size()>=min;
    }
    static boolean runtime(long slot,long video,boolean timed){
        if(slot<=0||video<=0||slot>86400||video>86400)return false;
        long diff=Math.abs(slot-video);
        // EPG slots include station breaks. Never mistake a trailer for the film.
        // Short interstitials often occupy a five-minute EPG slot.
        if(timed&&slot<=600&&video<=slot&&video*2>=slot&&diff<=150)return true;
        return video*3>=slot*2&&video*2<=slot*3&&diff<=Math.max(75,Math.min(timed?720:480,slot/(timed?4:5)));
    }
    int scheduleScore(String name,String subtitle,String text,long at,long length){
        if(at<=0||start<=0||duration<=0||length<=0||duration>86400||length>86400)return 0;
        long delta=Math.abs(start-at);
        if(delta>Math.min(480,Math.min(duration,length)/3)||conflicts(name,subtitle))return 0;
        String main=clean(name),detail=clean(subtitle);
        if(main.isEmpty()||title.isEmpty())return 0;
        boolean story=sameStory(text,null);
        boolean distinctDetail=specific(detail);
        boolean exact=title.equals(main);
        boolean named=related(title,main)||related(title,main+" "+detail)
            ||(distinctDetail&&title.equals(detail))||main.equals(title+" "+sub)||distinctSub&&related(title+" "+sub,main);
        boolean episodeMatch=distinctDetail&&(related(sub,detail)||contains(title,detail));
        // Some TV feeds split "Re:" and the title, or omit the subtitle entirely.
        boolean shortSeries=title.equals("re")&&main.startsWith("re ")&&sub.isEmpty()&&delta<=60;
        if(!named&&!story&&!shortSeries)return 0;
        if(!exact&&!story&&!episodeMatch&&delta>180)return 0;
        if(exact&&distinctDetail&&distinctSub&&!episodeMatch&&!story)return 0;
        if(!exact&&!story&&distinctDetail&&title.startsWith(main+" ")){
            String suffix=title.substring(main.length()+1);
            if(specific(suffix)&&!related(suffix,detail))return 0;
        }
        if(!runtime(duration,length,true)){
            // Gaps in EPG data can include a break or the remainder of the night.
            // Only a timed broadcaster schedule can establish this exception.
            if(delta>60||length<480||length>duration||duration-length>2400||length*5<duration)return 0;
            if(!exact||!specific(main)||EXTRA.matcher(main).find())return 0;
            if(!episodeMatch&&!story&&!sub.isEmpty()&&distinctSub)return 0;
        }
        return 120+(exact?20:0)+(episodeMatch?30:0)+(story?15:0)-(int)(delta/30);
    }
    int score(String name,String topic,String description,long at,long length,boolean arte){
        if(at>100000000000L)at/=1000L;
        if(start<=0||title.isEmpty()||!runtime(duration,length,false)||conflicts(name,topic))return 0;
        String t=clean(name),series=clean(topic);
        if(t.isEmpty()||EXTRA.matcher(t).find())return 0;
        long diff=Math.abs(duration-length);
        boolean same=t.equals(title);
        boolean seriesMatch=series.equals(title)||distinctTitle&&contains(series,title);
        boolean joint=!series.isEmpty()&&specific(t)&&title.equals(series+" "+t);
        boolean subInTitle=distinctSub&&contains(t,sub);
        boolean named=same||joint||contains(t,title)&&(seriesMatch||distinctTitle||subInTitle);
        if(!seriesMatch&&!named&&evidence.size()<6)return 0;
        String normalized=distinctSub||(!seriesMatch&&!named)?ReplayRules.norm(description):null;
        boolean story=sameStory(description,normalized);
        if(!seriesMatch&&!named&&(!story||!contains(normalized,title)))return 0;
        boolean subInText=distinctSub&&contains(normalized,sub);
        boolean sameEpisode=!episode.isEmpty()&&episode.equals(value(EP,t))&&
            (season.isEmpty()||season.equals(value(SEASON,t)));
        long delta=Math.abs(start-at);
        boolean timed=at>0&&delta<=Math.min(600,duration/3);
        if(timed){
            boolean near=delta<=120&&diff<=Math.max(75,duration/8);
            if(!named&&!subInTitle&&!story&&!subInText&&!sameEpisode&&!(seriesMatch&&near&&!distinctSub))return 0;
            if(named&&!same&&!joint&&distinctSub&&!subInTitle&&!story&&!subInText&&!sameEpisode)return 0;
            return 100+(near?15:0)+(same?5:0)+(subInTitle?30:0)+(story?20:0)+(subInText?10:0)+(sameEpisode?25:0);
        }
        // Indexed date differs from airtime. Require proof of the episode or a distinctive long film.
        if(diff>Math.max(60,Math.min(300,duration/8)))return 0;
        if(story||joint||subInTitle||(subInText&&seriesMatch&&named)||
                (sameEpisode&&!season.isEmpty()&&seriesMatch))
            return 60+(story?15:0)+(joint?10:0)+(subInTitle?20:0)+(subInText?5:0)+(sameEpisode?25:0);
        if(!same||!episode.isEmpty()||!part.isEmpty()||REGULAR.matcher(title).find()||
                (distinctSub&&!sub.equals(title)))return 0;
        if(arte&&duration>=2400&&title.length()>=24&&title.split(" ").length>=4&&diff<=Math.min(240,duration/16))return 42;
        return !seriesMatch&&duration>=3900&&title.length()>=14&&diff<=duration/20?35:0;
    }
    /** An equal score is safe only for versions of the same programme. */
    static final class Best {
        int index=-1,score;
        String signature="";
        boolean ambiguous;
        void offer(int i,int rank,String identity){
            if(rank<=0||rank<score)return;
            if(rank>score){index=i;signature=identity;score=rank;ambiguous=false;}
            else if(!signature.equals(identity))ambiguous=true;
        }
        int choice(){return ambiguous?-1:index;}
    }
}
