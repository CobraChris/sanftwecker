package com.cobrachris.sanftwecker;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

/**
 * Dedicated reminder alarms; never reuses a wake-alarm or timer PendingIntent.
 * Phase two must not run after completion or postponement of the occurrence.
 */
public final class ReminderScheduler {
    public static final String FIRE="com.cobrachris.sanftwecker.REMINDER_FIRE";
    public static final String SERIES="com.cobrachris.sanftwecker.REMINDER_SERIES";
    public static final String ESCALATE="com.cobrachris.sanftwecker.REMINDER_ESCALATE";
    public static final String DONE="com.cobrachris.sanftwecker.REMINDER_DONE";
    public static final String LATER="com.cobrachris.sanftwecker.REMINDER_LATER";
    public static final String STOP="com.cobrachris.sanftwecker.REMINDER_STOP";
    public static final String CHOICE="com.cobrachris.sanftwecker.REMINDER_CHOICE";
    public static final String DELAY="reminder_delay";
    public static final String ID="reminder_id",DUE="reminder_due";
    private static final int BASE=150000;
    private ReminderScheduler(){}
    public static PendingIntent pending(Context c,int id,long due,String action){
        Intent i=new Intent(c,ReminderReceiver.class).setAction(action)
            .putExtra(ID,id).putExtra(DUE,due);
        if(!FIRE.equals(action)&&!ESCALATE.equals(action)&&!SERIES.equals(action))
            i.setData(android.net.Uri.parse("sanftwecker://reminder/"+id+"/"+due+"/"+action));
        int offset=ESCALATE.equals(action)?10000:DONE.equals(action)?20000:
                LATER.equals(action)?30000:STOP.equals(action)?40000:SERIES.equals(action)?50000:0;
        return PendingIntent.getBroadcast(c,BASE+offset+id,i,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    /** Distinct immutable choices are checked again against the live occurrence. */
    public static PendingIntent choice(Context c,int id,long due,int minutes){
        if(minutes!=5&&minutes!=10&&minutes!=30&&minutes!=60&&minutes!=-1)
            throw new IllegalArgumentException("Ungültige Erinnerungsauswahl");
        Intent intent=new Intent(c,ReminderReceiver.class).setAction(CHOICE)
            .putExtra(ID,id).putExtra(DUE,due).putExtra(DELAY,minutes);
        intent.setData(android.net.Uri.parse("sanftwecker://reminder/"+id+"/"+due+"/"+minutes));
        int slot=minutes==5?5:minutes==-1?4:minutes==10?1:minutes==30?2:3;
        return PendingIntent.getBroadcast(c,200000+slot*10000+id,intent,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    public static void cancelCurrent(Context c,int id){
        AlarmManager manager=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(manager!=null){
            manager.cancel(pending(c,id,0,FIRE));
            manager.cancel(pending(c,id,0,ESCALATE));
        }
    }
    public static void cancel(Context c,int id){
        cancelCurrent(c,id);
        AlarmManager manager=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(manager!=null)manager.cancel(pending(c,id,0,SERIES));
    }
    private static long grace(Context c){
        AlarmProfile p=ReminderAlarmConfig.profile(c);
        return WakeCascade.duration(false,false,p.cascadeEnabled,p.autoStopMinutes);
    }
    /** The next regular alarm has its own PendingIntent, untouched by stopping output. */
    public static void scheduleSeries(Context c,int id){
        ReminderStore.Item item=ReminderStore.repairSeries(c,id,System.currentTimeMillis(),grace(c));
        if(item==null||item.done||item.repeat==0)return;
        if(!AlarmScheduler.canSchedule(c))
            throw new SecurityException("Genaue Alarme für Erinnerungen nicht freigegeben");
        AlarmManager manager=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(manager==null)throw new IllegalStateException("AlarmManager fehlt");
        PendingIntent open=PendingIntent.getActivity(c,320000+id,
                new Intent(c,ReminderActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        manager.setAlarmClock(new AlarmManager.AlarmClockInfo(item.nextSeriesAt,open),
                pending(c,id,item.nextSeriesAt,SERIES));
    }
    /** Also repairs legacy overdue series when the user opens or resumes the tab. */
    public static void restoreSeries(Context c){
        for(ReminderStore.Item item:ReminderStore.all(c)){
            if(item.done||item.repeat==0)continue;
            try{scheduleSeries(c,item.id);}catch(RuntimeException error){
                AlarmRepository.diagnostic(c,"WARNUNG: Wiederholung "+item.id+" nicht eingeplant");
            }
        }
    }
    public static void schedule(Context c,int id){
        ReminderStore.Item item=ReminderStore.get(c,id);
        if(item==null||item.done)return;
        if(!AlarmScheduler.canSchedule(c))
            throw new SecurityException("Genaue Alarme für Erinnerungen nicht freigegeben");
        AlarmManager manager=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(manager==null)throw new IllegalStateException("AlarmManager fehlt");
        scheduleSeries(c,id);
        item=ReminderStore.get(c,id);
        if(item.repeat!=0&&item.nextSeriesAt<=item.dueAt)return;
        // The user explicitly requested the SAME alarm-grade delivery as
        // Testwecker. An alarm-clock occurrence receives the same Doze and
        // foreground-start handling as AlarmScheduler.schedule().
        // Android may show the next reminder in its next-alarm indicator.
        PendingIntent open=PendingIntent.getActivity(c,320000+id,
                new Intent(c,ReminderActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        manager.setAlarmClock(new AlarmManager.AlarmClockInfo(item.dueAt,open),
                pending(c,id,item.dueAt,FIRE));
    }
    public static void restore(Context c){
        restoreSeries(c);
        for(ReminderStore.Item item:ReminderStore.all(c)){
            if(item.done)continue;
            if(ReminderStore.stopped(c,item.id,item.dueAt)){ReminderNotice.show(c,item,false);continue;}
            AlarmProfile profile=ReminderAlarmConfig.profile(c);
            long age=System.currentTimeMillis()-item.dueAt;
            if(age<WakeCascade.duration(false,false,profile.cascadeEnabled,profile.autoStopMinutes)){
                try{schedule(c,item.id);}catch(RuntimeException error){
                    AlarmRepository.diagnostic(c,"WARNUNG: Erinnerung "+item.id+" nicht wiederhergestellt");
                }
            }else{
                // Missed reminders are retained as open, never silently marked done.
                ReminderNotice.show(c,item,false);
            }
        }
    }
    public static void scheduleEscalation(Context c,ReminderStore.Item item){
        if(item==null||!ReminderAlarmConfig.profile(c).cascadeEnabled)return;
        AlarmManager manager=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(manager==null)return;
        manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
            item.dueAt+WakeCascade.SECOND_STAGE_MS,
            pending(c,item.id,item.dueAt,ESCALATE));
    }
}
