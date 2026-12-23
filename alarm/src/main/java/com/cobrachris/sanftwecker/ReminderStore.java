package com.cobrachris.sanftwecker;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Calendar;

/** Reminders are independent of wake-alarm IDs and snooze state. */
public final class ReminderStore {
    private static final String PREF="sanftwecker_reminders_v1";
    private ReminderStore(){}
    public static final class Item {
        public final int id;
        public final String title;
        public final long dueAt,anchorAt;
        public final long nextSeriesAt,stoppedDue;
        public final boolean cascade,done;
        public final int watchIntensity,watchPulses,watchIntervalSeconds,repeat,postponeMinutes,tone;
        public final boolean phoneSound;
        Item(int id,String title,long dueAt,long anchorAt,long nextSeriesAt,long stoppedDue,boolean cascade,boolean done,
                int intensity,int pulses,int interval,int repeat,int postponeMinutes,boolean phoneSound,int tone){
            this.id=id;this.title=title;this.dueAt=dueAt;this.anchorAt=anchorAt;this.nextSeriesAt=nextSeriesAt;this.stoppedDue=stoppedDue;
            this.cascade=cascade;
            this.done=done;this.watchIntensity=intensity;
            this.watchPulses=pulses;this.watchIntervalSeconds=interval;
            this.repeat=repeat;this.postponeMinutes=postponeMinutes;this.phoneSound=phoneSound;
            this.tone=tone;
        }
    }
    static SharedPreferences prefs(Context c){
        return c.getSharedPreferences(PREF,Context.MODE_PRIVATE);
    }
    public static synchronized List<Item> all(Context c){
        SharedPreferences p=prefs(c);
        List<Item> result=new ArrayList<>();
        for(int id=1;id<p.getInt("last_id",0)+1;id++){
            if(!p.contains(id+"_due"))continue;
            result.add(get(c,id));
        }
        Collections.sort(result,(a,b)->Long.compare(a.dueAt,b.dueAt));
        return result;
    }
    public static Item get(Context c,int id){
        SharedPreferences p=prefs(c);
        if(id<1||!p.contains(id+"_due"))return null;
        return new Item(id,p.getString(id+"_title","Erinnerung"),
            p.getLong(id+"_due",0),p.getLong(id+"_anchor",p.getLong(id+"_due",0)),
            p.getLong(id+"_next_series",0),p.getLong(id+"_stopped_due",0),
            p.getBoolean(id+"_cascade",true),
            p.getBoolean(id+"_done",false),p.getInt(id+"_intensity",1),
            p.getInt(id+"_pulses",6),p.getInt(id+"_interval",5),
            p.getInt(id+"_repeat",0),p.getInt(id+"_postpone",10),
            p.getBoolean(id+"_sound",true),p.getInt(id+"_tone",0));
    }
    public static synchronized int create(Context c,String title,long dueAt,
            boolean cascade,int intensity,int pulses,int interval){
        return create(c,title,dueAt,cascade,intensity,pulses,interval,0,10,true,0);
    }
    public static synchronized int create(Context c,String title,long dueAt,
            boolean cascade,int intensity,int pulses,int interval,
            int repeat,int postponeMinutes,boolean phoneSound,int tone){
        if(title==null||title.trim().isEmpty()||title.length()>200||
                dueAt<=System.currentTimeMillis()||intensity<0||intensity>2||
                pulses<1||pulses>30||interval<1||interval>60||
                !ReminderRepeat.valid(repeat)||!ToneCatalog.valid(tone)||
                !(postponeMinutes==5||postponeMinutes==10||postponeMinutes==30||postponeMinutes==60))
            throw new IllegalArgumentException("Erinnerung oder Termin ungültig");
        SharedPreferences p=prefs(c);
        int id=p.getInt("last_id",0)+1;
        if(id>9999)throw new IllegalStateException("Erinnerungslimit erreicht");
        if(!p.edit().putInt("last_id",id).putString(id+"_title",title.trim())
                .putLong(id+"_due",dueAt).putLong(id+"_anchor",dueAt)
                .putLong(id+"_next_series",ReminderSeries.next(dueAt,dueAt,repeat))
                .remove(id+"_stopped_due").putBoolean(id+"_cascade",cascade)
                .putInt(id+"_intensity",intensity).putInt(id+"_pulses",pulses)
                .putInt(id+"_interval",interval).putBoolean(id+"_done",false)
                .putInt(id+"_repeat",repeat).putInt(id+"_postpone",postponeMinutes)
                .putBoolean(id+"_sound",phoneSound).putInt(id+"_tone",tone)
                .commit())
            throw new IllegalStateException("Erinnerung nicht gespeichert");
        return id;
    }
    /** Edit the original reminder ID, atomically, without creating a duplicate. */
    public static synchronized void update(Context c,int id,String title,long dueAt,
            boolean cascade,int intensity,int pulses,int interval,
            int repeat,int postponeMinutes,boolean phoneSound,int tone){
        Item original=get(c,id);
        if(original==null)throw new IllegalArgumentException("Erinnerung nicht gefunden");
        if(title==null||title.trim().isEmpty()||title.length()>200||
                dueAt<=System.currentTimeMillis()||intensity<0||intensity>2||
                pulses<1||pulses>30||interval<1||interval>60||
                !ReminderRepeat.valid(repeat)||!ToneCatalog.valid(tone)||
                !(postponeMinutes==5||postponeMinutes==10||postponeMinutes==30||postponeMinutes==60))
            throw new IllegalArgumentException("Erinnerung oder Termin ungültig");
        SharedPreferences.Editor edit=prefs(c).edit();
        if(!edit.putString(id+"_title",title.trim())
                .putLong(id+"_due",dueAt).putLong(id+"_anchor",dueAt)
                .putLong(id+"_next_series",ReminderSeries.next(dueAt,dueAt,repeat))
                .remove(id+"_stopped_due")
                .putBoolean(id+"_cascade",cascade).putBoolean(id+"_done",false)
                .putInt(id+"_intensity",intensity).putInt(id+"_pulses",pulses)
                .putInt(id+"_interval",interval).putInt(id+"_repeat",repeat)
                .putInt(id+"_postpone",postponeMinutes).putBoolean(id+"_sound",phoneSound)
                .putInt(id+"_tone",tone)
                .remove(id+"_unified_cascade").commit())
            throw new IllegalStateException("Bearbeitung nicht gespeichert");
    }

    /** Roll back a failed re-schedule, including the original recurring anchor. */
    public static synchronized void restore(Context c,Item item){
        if(item==null||get(c,item.id)==null)return;
        if(!prefs(c).edit().putString(item.id+"_title",item.title)
                .putLong(item.id+"_due",item.dueAt).putLong(item.id+"_anchor",item.anchorAt)
                .putLong(item.id+"_next_series",item.nextSeriesAt)
                .putLong(item.id+"_stopped_due",item.stoppedDue)
                .putBoolean(item.id+"_cascade",item.cascade).putBoolean(item.id+"_done",item.done)
                .putInt(item.id+"_intensity",item.watchIntensity)
                .putInt(item.id+"_pulses",item.watchPulses)
                .putInt(item.id+"_interval",item.watchIntervalSeconds)
                .putInt(item.id+"_repeat",item.repeat)
                .putInt(item.id+"_postpone",item.postponeMinutes)
                .putBoolean(item.id+"_sound",item.phoneSound)
                .putInt(item.id+"_tone",item.tone)
                .remove(item.id+"_unified_cascade").commit())
            throw new IllegalStateException("Vorherigen Zustand nicht wiederhergestellt");
    }

    /** A recurring reminder schedules the next local wall-clock occurrence.
     * One-time reminders are completed; the current occurrence is always closed.
     */
    public static synchronized boolean complete(Context c,int id){
        Item item=get(c,id);
        if(item==null||item.done)return false;
        if(item.repeat==0){
            return prefs(c).edit().putBoolean(id+"_done",true).putLong(id+"_last_completed",System.currentTimeMillis()).commit();
        }
        long next=ReminderSeries.afterCompletion(item.anchorAt,item.nextSeriesAt,System.currentTimeMillis(),item.repeat);
        return prefs(c).edit().putString("history_"+id+"_"+item.dueAt,item.title)
                .putLong(id+"_last_completed",System.currentTimeMillis())
                .putLong(id+"_due",next)
                .putLong(id+"_next_series",ReminderSeries.next(item.anchorAt,next,item.repeat))
                .remove(id+"_stopped_due")
                .putBoolean(id+"_done",false).commit();
    }
    /** Migrate legacy items atomically; do not mark a missed occurrence as done. */
    public static synchronized Item repairSeries(Context c,int id,long now,long grace){
        Item item=get(c,id);
        if(item==null||item.done||item.repeat==0)return item;
        long next=item.nextSeriesAt==0
                ?ReminderSeries.migrate(item.anchorAt,item.dueAt,now,item.repeat)
                :ReminderSeries.recover(item.anchorAt,item.nextSeriesAt,now,grace,item.repeat);
        if(next!=item.nextSeriesAt && !prefs(c).edit().putLong(id+"_next_series",next).commit())
            throw new IllegalStateException("Serientermin nicht gespeichert");
        return get(c,id);
    }
    /** A regular alarm replaces the previous open occurrence, never fabricates completion. */
    public static synchronized boolean advanceSeries(Context c,int id,long scheduled,long now){
        Item item=get(c,id);
        if(item==null||item.done||item.repeat==0)return false;
        ReminderSeries.Occurrence occurrence=ReminderSeries.advance(item.anchorAt,item.nextSeriesAt,scheduled,now,item.repeat);
        if(occurrence==null)return false;
        return prefs(c).edit().putLong(id+"_due",occurrence.openAt)
                .putLong(id+"_next_series",occurrence.nextAt).remove(id+"_stopped_due").commit();
    }
    public static final class Completion {
        public final String key,title;
        public final long dueAt;
        Completion(String key,String title,long due){this.key=key;this.title=title;this.dueAt=due;}
    }
    public static List<Completion> history(Context c){
        List<Completion> result=new ArrayList<>();
        for(java.util.Map.Entry<String,?> entry:prefs(c).getAll().entrySet()){
            if(!entry.getKey().startsWith("history_")||!(entry.getValue() instanceof String))continue;
            String[] parts=entry.getKey().split("_");
            if(parts.length!=3)continue;
            try{result.add(new Completion(entry.getKey(),(String)entry.getValue(),Long.parseLong(parts[2])));}
            catch(NumberFormatException ignored){}
        }
        Collections.sort(result,(a,b)->Long.compare(b.dueAt,a.dueAt));
        return result;
    }
    public static void removeHistory(Context c,Completion item){
        prefs(c).edit().remove(item.key).commit();
    }
    public static boolean stopped(Context c,int id,long due){
        return prefs(c).getLong(id+"_stopped_due",0L)==due;
    }
    public static void markStopped(Context c,int id,long due){
        prefs(c).edit().putLong(id+"_stopped_due",due).commit();
    }
    /** Deleted reminders must not remain in the future schedule. */
    public static synchronized void delete(Context c,int id){abandon(c,id);}
    /** Roll back an unschedulable newly created reminder. */
    public static synchronized void abandon(Context c,int id){
        SharedPreferences p=prefs(c);
        if(!p.contains(id+"_due"))return;
        p.edit().remove(id+"_due").remove(id+"_title").remove(id+"_cascade")
          .remove(id+"_intensity").remove(id+"_pulses").remove(id+"_interval")
          .remove(id+"_done").remove(id+"_repeat").remove(id+"_postpone")
          .remove(id+"_sound").remove(id+"_tone").remove(id+"_anchor")
          .remove(id+"_next_series").remove(id+"_stopped_due").remove(id+"_last_completed").remove(id+"_unified_cascade").commit();
    }
    public static synchronized boolean postpone(Context c,int id,long nextDue){
        Item item=get(c,id);
        long now=System.currentTimeMillis();
        if(item==null||item.done||nextDue<=now)return false;
        long regular=item.nextSeriesAt;
        if(item.repeat!=0&&regular<=now)regular=ReminderSeries.next(item.anchorAt,now,item.repeat);
        long snooze=ReminderSeries.snooze(nextDue,regular,now);
        // If a snooze coincides with the regular date, schedule exactly one alarm.
        if(regular>0&&snooze==regular)regular=ReminderSeries.next(item.anchorAt,regular,item.repeat);
        return prefs(c).edit().putLong(id+"_due",snooze).putLong(id+"_next_series",regular)
                .putBoolean(id+"_done",false).commit();
    }
}
