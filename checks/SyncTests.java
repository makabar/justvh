package de.tvprobe;

final class SyncTests {
    static int checks;
    static void expect(boolean test){
        if(!test)throw new AssertionError("AudioSync "+(checks+1));
        checks++;
    }
    public static void main(String[] args){
        String stereo=AudioSync.source("a52 ",null,2),multi=AudioSync.source(null,"AC-3",6);
        expect(stereo.equals("ac3-2"));
        expect(multi.equals("ac3-6"));
        expect(AudioSync.trim(2,stereo,25,-150)==25);
        expect(AudioSync.trim(2,multi,25,-150)==-150);
        for(int mode=0;mode<2;mode++)for(String input:new String[]{stereo,multi})
            expect(AudioSync.trim(mode,input,25,-150)==0);
        for(String input:new String[]{AudioSync.source("a52",null,0),AudioSync.source("a52",null,5),AudioSync.source("eac3",null,6),AudioSync.source("aac",null,6),AudioSync.source(null,null,2),AudioSync.UNKNOWN,null})
            expect(AudioSync.trim(2,input,25,-150)==0);
        for(int base:new int[]{0,-100,100}){
            String[] changes={stereo,multi,stereo,AudioSync.UNKNOWN,multi};
            int[] shifts={25,-150,25,0,-150};
            for(int i=0;i<changes.length;i++)
                expect(AudioSync.total(base,AudioSync.trim(2,changes[i],25,-150))==base+shifts[i]);
        }
        expect(AudioSync.total(1800,300)==2000);
        expect(AudioSync.total(-1800,-300)==-2000);
        expect(AudioSync.compare(0)==500&&AudioSync.compare(500)==-500&&AudioSync.compare(-500)==500);
        expect(AudioSync.micros(-100)==-100000L);
        expect(AudioSync.step(-100,1)==-75);
        expect(AudioSync.step(-2000,-1)==-2000);
        expect(AudioSync.step(2000,1)==2000);
        System.out.println("OK: "+checks+" format sync checks");
    }
}
