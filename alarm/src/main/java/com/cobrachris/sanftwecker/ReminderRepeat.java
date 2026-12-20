package com.cobrachris.sanftwecker;

import java.util.Calendar;

/** 0/1/2 retain the existing on-disk meaning. Weekday bits start with Monday. */
public final class ReminderRepeat {
    private ReminderRepeat(){}
    public static boolean valid(int value){
        return value>=0&&value<=2 || value>=129&&value<=255 || value>=258&&value<=286;
    }
    public static int weekdays(int mask){return 128+(mask&127);}
    public static int interval(int days){return 256+days;}
    /** First eligible occurrence, including the selected anchor if still in the future. */
    public static long first(long anchor,long now,int repeat){
        if(!valid(repeat))throw new IllegalArgumentException("Ungültige Wiederholung");
        if(repeat==0){
            if(anchor<=now)throw new IllegalArgumentException("Einmaliger Termin liegt in der Vergangenheit");
            return anchor;
        }
        Calendar selected=Calendar.getInstance();
        selected.setTimeInMillis(anchor);
        boolean allowed=repeat<129||repeat>255||
            ((repeat-128)&(1<<((selected.get(Calendar.DAY_OF_WEEK)+5)%7)))!=0;
        return anchor>now&&allowed?anchor:next(anchor,now,repeat);
    }
    public static long next(long anchor,long now,int repeat){
        if(!valid(repeat)||repeat==0)throw new IllegalArgumentException("Invalid repeat");
        Calendar cal=Calendar.getInstance();
        cal.setTimeInMillis(anchor);
        int hour=cal.get(Calendar.HOUR_OF_DAY), minute=cal.get(Calendar.MINUTE);
        int second=cal.get(Calendar.SECOND), ms=cal.get(Calendar.MILLISECOND);
        do{
            if(repeat==2)cal.add(Calendar.WEEK_OF_YEAR,1);
            else cal.add(Calendar.DAY_OF_YEAR,repeat>=256?repeat-256:1);
            cal.set(Calendar.HOUR_OF_DAY,hour);cal.set(Calendar.MINUTE,minute);
            cal.set(Calendar.SECOND,second);cal.set(Calendar.MILLISECOND,ms);
        }while(cal.getTimeInMillis()<=now || (repeat>=129&&repeat<=255 &&
                ((repeat-128)&(1<<((cal.get(Calendar.DAY_OF_WEEK)+5)%7)))==0));
        return cal.getTimeInMillis();
    }
    public static String label(int repeat){
        if(repeat==0)return "Einmalig";
        if(repeat==1)return "Täglich";
        if(repeat==2)return "Wöchentlich";
        if(repeat>=256)return "Alle "+(repeat-256)+" Tage";
        String[] days={"Mo","Di","Mi","Do","Fr","Sa","So"};
        StringBuilder text=new StringBuilder();
        for(int i=0;i<7;i++)if(((repeat-128)&(1<<i))!=0){
            if(text.length()>0)text.append(", ");
            text.append(days[i]);
        }
        return text.toString();
    }
}
