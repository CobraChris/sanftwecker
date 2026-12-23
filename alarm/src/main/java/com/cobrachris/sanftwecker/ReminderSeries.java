package com.cobrachris.sanftwecker;

/** Pure local-calendar policy: open occurrence and upcoming regular alarm are independent. */
public final class ReminderSeries {
    private ReminderSeries(){}
    public static long next(long anchor,long now,int repeat){
        return repeat==0?0:ReminderRepeat.next(anchor,Math.max(anchor,now),repeat);
    }
    /** Legacy records retain their open due date and original cadence. */
    public static long migrate(long anchor,long due,long now,int repeat){
        if(repeat==0)return 0;
        // A regular future occurrence is already armed by FIRE; a deferred
        // occurrence must not hide an earlier regular alarm.
        return next(anchor,Math.max(anchor,now),repeat);
    }
    /** Catch up a missed series alarm only within the configured ringing window. */
    public static long recover(long anchor,long scheduled,long now,long grace,int repeat){
        if(repeat==0)return 0;
        if(scheduled<=0)return next(anchor,now,repeat);
        if(scheduled>now || now-scheduled<grace)return scheduled;
        // No burst of old alarms; retain the open item and arm the next future date.
        return next(anchor,now-grace,repeat);
    }
    public static boolean accepts(long scheduled,long received,long now){
        return scheduled>0&&scheduled==received&&received<=now;
    }
    public static final class Occurrence {
        public final long openAt,nextAt;
        private Occurrence(long openAt,long nextAt){this.openAt=openAt;this.nextAt=nextAt;}
    }
    /** Accept exactly the armed series occurrence, independent of previous open state. */
    public static Occurrence advance(long anchor,long scheduled,long received,long now,int repeat){
        if(repeat==0||!accepts(scheduled,received,now))return null;
        return new Occurrence(received,next(anchor,now,repeat));
    }
    /** Never push a regular recurrence out of the way of a snooze. */
    public static long snooze(long wanted,long regular,long now){
        return regular>now?Math.min(wanted,regular):wanted;
    }
    /** Completing closes this occurrence, not the series. */
    public static long afterCompletion(long anchor,long regular,long now,int repeat){
        return regular>now?regular:next(anchor,now,repeat);
    }
}
