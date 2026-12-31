package de.tvprobe;
import java.net.*;
final class SmartActionTests {
    static int tests;
    static void check(boolean yes){tests++;if(!yes)throw new AssertionError("SmartAction test "+tests);}
    public static void main(String[] args)throws Exception{
        InetAddress lan=InetAddress.getByName("192.168.77.1"), wan=InetAddress.getByName("8.8.8.8"), loop=InetAddress.getByName("127.0.0.1"), v6=InetAddress.getByName("::1");
        String token="a".repeat(64);
        check(SmartAction.peerAllowed(lan));check(!SmartAction.peerAllowed(wan));check(!SmartAction.peerAllowed(loop));check(!SmartAction.peerAllowed(v6));check(!SmartAction.peerAllowed(null));
        check(SmartAction.validId("gate_open"));check(SmartAction.validId("pforte_open"));check(!SmartAction.validId("gate/open"));check(!SmartAction.validId("\"bad"));check(!SmartAction.validId("a".repeat(33)));check(!SmartAction.validId(null));
        check(SmartAction.validTicket(token));check(!SmartAction.validTicket("a".repeat(63)));check(!SmartAction.validTicket("A".repeat(64)));check(!SmartAction.validTicket(null));
        check(SmartAction.usable(lan,token,"gate_close"));check(!SmartAction.usable(wan,token,"gate_close"));check(!SmartAction.usable(lan,"bad","gate_close"));check(!SmartAction.usable(lan,token,"bad/command"));
        check(SmartAction.destination(lan).toString().equals("http://192.168.77.1:1880/justvh/action"));
        try{SmartAction.destination(wan);throw new AssertionError("WAN allowed");}catch(MalformedURLException expected){tests++;}
        check(SmartAction.send(wan,token,"gate_close")==400);check(SmartAction.send(lan,token,"bad/command")==400);
        check(SmartAction.validPopupId("gate-123_abc"));check(!SmartAction.validPopupId("bad/id"));check(!SmartAction.validPopupId("a".repeat(65)));
        check(SmartAction.validCallback(1880,"/justvh/v2/action"));check(SmartAction.validCallback(1881,"/automation/justvh/v2/action"));
        check(!SmartAction.validCallback(0,"/justvh/v2/action"));check(!SmartAction.validCallback(1880,"/admin"));check(!SmartAction.validCallback(1880,"//external/justvh/v2/action"));check(!SmartAction.validCallback(1880,"/../justvh/v2/action"));check(!SmartAction.validCallback(1880,"/x?y/justvh/v2/action"));
        check(SmartAction.destination(lan,1881,"/home/justvh/v2/action").toString().equals("http://192.168.77.1:1881/home/justvh/v2/action"));
        check(SmartAction.matchPopup("p1",lan,"p1",lan));check(!SmartAction.matchPopup("p1",lan,"p2",lan));check(!SmartAction.matchPopup("p1",lan,"p1",wan));check(!SmartAction.matchPopup("",lan,"",lan));
        check(SmartAction.send(lan,token,"gate_close","p1",1880,"/admin")==400);
        check(SmartAction.validId("house_open")&&SmartAction.validScope("house"));
        check(SmartAction.cachedGate("Tor: offen (letzter Wert)"));
        check(SmartAction.displayStatus("Tor: offen (letzter Wert)").equals("Tor: offen"));
        check(SmartAction.displayStatus("Tor: geschlossen (letzter Wert)").equals("Tor: geschlossen"));
        check(!SmartAction.cachedGate("Tor: geschlossen"));
        check(SmartAction.displayStatus("Tor: offen (ermittelt, gesperrt)").equals("Tor: offen (gesperrt)"));
        check(SmartAction.displayStatus("Tor: offen (ermittelt)").equals("Tor: offen"));
        check(SmartAction.displayStatus("Tor: geschlossen (ermittelt)").equals("Tor: geschlossen"));
        check(SmartAction.displayStatus("Temperatur (letzter Wert)").equals("Temperatur (letzter Wert)"));
        check(SmartAction.fixedBasicTarget(false,1880,"/justvh/action"));
        check(SmartAction.fixedBasicTarget(true,1880,"/justvh/v2/action"));
        check(!SmartAction.fixedBasicTarget(true,1881,"/justvh/v2/action"));
        check(!SmartAction.fixedBasicTarget(true,1880,"/x/justvh/v2/action"));
        check(!SmartAction.fixedBasicTarget(true,1880,"/justvh/action"));
        check(!SmartAction.basicFor(lan,"192.168.77.1","u","p").isEmpty());
        check(SmartAction.basicFor(lan,"192.168.77.2","u","p").isEmpty());
        check(SmartAction.basicFor(lan,"192.168.77.1","u:x","p").isEmpty());
        check(!SmartAction.validAuthHost("http://192.168.77.1:1880"));
        for(boolean previous:new boolean[]{false,true})for(boolean requested:new boolean[]{false,true}){
            check(SmartAction.confirmation(previous,false,requested)==previous);
            check(SmartAction.confirmation(previous,true,requested)==requested);
        }
        System.out.println("SmartAction v2: "+tests+" checks passed");
    }
}
