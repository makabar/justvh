package de.tvprobe;

import java.util.*;

final class Nav {
    static final class Group {
        final String key;String title;
        final ArrayList<Integer> ids=new ArrayList<>();
        Group(String k,String t){key=k;title=t;}
        // The server adds channel indices in display order. The all-channels
        // group maps an index directly. Bouquets can have gaps.
        int position(int station){
            if(station<0||ids.isEmpty())return -1;
            if(station<ids.size()&&ids.get(station)==station)return station;
            int lo=0,hi=ids.size()-1;
            while(lo<=hi){
                int mid=(lo+hi)>>>1;
                int value=ids.get(mid);
                if(value<station)lo=mid+1;
                else if(value>station)hi=mid-1;
                else return mid;
            }
            return -1;
        }
        void addStation(int id){
            if(!ids.isEmpty()&&ids.get(ids.size()-1)==id)return;
            ids.add(id);
        }
        int first(int live){return position(live)>=0?live:ids.get(0);}
    }
    final ArrayList<Group> groups=new ArrayList<>();
    int active,view,focus,picker;
    private Group hidden;
    void renameAll(String name){if(hidden!=null)hidden.title=name;else if(!groups.isEmpty()&&groups.get(0).key.equals("all"))groups.get(0).title=name;}
    boolean canHide(){return hidden!=null||groups.size()>1;}
    boolean onlyBouquets(){return hidden!=null;}
    // Group zero is the synthetic "all" entry only while it is visible.
    void configure(boolean hide,int live,String preferred){
        if(hide&&hidden==null&&groups.size()>1&&groups.get(0).key.equals("all"))hidden=groups.remove(0);
        else if(!hide&&hidden!=null){groups.add(0,hidden);hidden=null;}
        active=0;
        for(int i=0;i<groups.size();i++)if(groups.get(i).key.equals(preferred)){active=i;break;}
        follow(live);open(live);
    }
    void follow(int live){
        if(groups.get(active).position(live)>=0)return;
        for(int i=0;i<groups.size();i++)if(groups.get(i).position(live)>=0){active=i;return;}
        // A numeric shortcut can still address an untagged channel.
    }
    int gridStart(int live){return Math.max(0,list().position(live));}
    Group list(){return groups.get(view);}
    int pick(int start,int delta){return Math.floorMod(start+delta,groups.size());}
    String adjacentTitle(int direction){
        return groups.size()<2?"":groups.get(pick(view,direction)).title;
    }
    void open(int live){view=picker=active;focus=list().first(live);}
    void browse(int g,int live){view=picker=g;focus=list().first(live);}
    int commit(){
        int selected=list().first(focus);
        active=view;focus=selected;picker=view;
        return selected;
    }
    void move(int delta){
        List<Integer> ids=list().ids;
        focus=ids.get(Math.floorMod(list().position(focus)+delta,ids.size()));
    }
    // A preview must not change the active bouquet while the infobar is visible.
    int neighbor(int live,int delta,boolean cross){
        return adjacent(live,delta,cross,false);
    }
    int zap(int live,int delta,boolean cross){
        return adjacent(live,delta,cross,true);
    }
    private int adjacent(int live,int delta,boolean cross,boolean commit){
        Group group=groups.get(active);
        int old=group.position(live),target=old+delta;
        if(old>=0&&target>=0&&target<group.ids.size())return group.ids.get(target);
        if(old>=0&&cross){
            int next=pick(active,delta);
            group=groups.get(next);
            if(commit)active=next;
        }
        return group.ids.get(delta>0?0:group.ids.size()-1);
    }
    static int startRow(int selected,int count,int rows){
        return Math.max(0,Math.min(selected-(rows-1)/2,count-rows));
    }
    static int progress(long a,long b,long now){
        return b<=a?0:(int)Math.max(0,Math.min(1000,1000L*(now-a)/(b-a)));
    }
    static boolean canChange(String status,long realStart,long now){
        return "scheduled".equals(status)&&realStart>now+5;
    }
}
