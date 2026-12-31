package de.tvprobe;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import java.util.Locale;

/** Holds only application resources, never a reference to the TV activity. */
final class Words {
    static volatile Locale locale;
    private static volatile Resources resources;
    static void init(Context activity,int choice){
        Context app=activity.getApplicationContext();
        Configuration config=new Configuration(app.getResources().getConfiguration());
        locale=GuideLogic.uiLocale(choice,config.getLocales().get(0));
        config.setLocale(locale);
        resources=app.createConfigurationContext(config).getResources();
    }
    static String[] menuLanguages(){
        return new String[]{text(R.string.language_system),"Deutsch","English","Español","Русский","Čeština","Slovenčina","Polski","Français"};
    }
    static String[] streamLanguages(){
        return new String[]{"Deutsch","English","Español","Русский",text(R.string.language_system),"Čeština","Slovenčina","Polski","Français"};
    }
    static String programmeCaption(String title,String time){
        return resources.getString(R.string.programme_caption,title,time);
    }
    static String format(int id,Object... args){return resources.getString(id,args);}
    static String text(int id){return resources.getString(id);}
}
