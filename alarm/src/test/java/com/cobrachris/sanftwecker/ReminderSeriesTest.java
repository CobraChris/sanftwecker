package com.cobrachris.sanftwecker;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Calendar;
import java.util.TimeZone;

public class ReminderSeriesTest {
    private static long at(int month,int day,int hour){
        Calendar c=Calendar.getInstance();c.clear();c.set(2026,month-1,day,hour,0);return c.getTimeInMillis();
    }
    @Test public void fiveDailyAlarmsWithoutDoneKeepOneOpenAndOneNext(){
        long anchor=at(12,21,19),open=anchor,next=ReminderSeries.next(anchor,anchor,1);
        for(int day=22;day<=26;day++){
            long fire=at(12,day,19);
            assertEquals(fire,next);
            ReminderSeries.Occurrence transition=ReminderSeries.advance(anchor,next,fire,fire,1);
            assertNotNull(transition);
            open=transition.openAt;next=transition.nextAt;
            assertEquals(fire,open);assertEquals(at(12,day+1,19),next);
            assertNull(ReminderSeries.advance(anchor,next,fire,fire,1));
            // No completion or stop acknowledgement is needed to advance again.
        }
    }
    @Test public void staleLegacyAndRebootRetainCadence(){
        long anchor=at(12,21,19),now=at(12,23,2),grace=30*60_000L;
        long next=ReminderSeries.migrate(anchor,anchor,now,1);
        assertEquals(at(12,23,19),next);
        assertEquals(next,ReminderSeries.recover(anchor,next,now,grace,1));
        assertEquals(at(12,24,19),ReminderSeries.recover(anchor,next,at(12,24,2),grace,1));
        assertEquals(at(12,24,19),ReminderSeries.recover(anchor,next,at(12,24,19)+1000,grace,1));
        assertEquals(0,ReminderSeries.migrate(anchor,anchor,now,0));
    }
    @Test public void stopSnoozeDoneAndStaleEventsDoNotShiftOriginalTime(){
        long anchor=at(12,21,19),regular=at(12,22,19),now=anchor+60_000;
        assertEquals(now+300_000,ReminderSeries.snooze(now+300_000,regular,now));
        assertEquals(regular,ReminderSeries.snooze(at(12,23,19),regular,now));
        assertEquals(regular,ReminderSeries.afterCompletion(anchor,regular,now,1));
        assertNull(ReminderSeries.advance(anchor,regular,regular,regular-1,1));
        assertNull(ReminderSeries.advance(anchor,regular,anchor,regular,1));
        assertEquals(at(12,23,19),ReminderSeries.advance(anchor,regular,regular,regular,1).nextAt);
    }
    @Test public void weeklyWeekdayIntervalAndDSTStayAnchored(){
        TimeZone old=TimeZone.getDefault();
        try{
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"));
            long start=at(12,21,19);
            assertEquals(at(12,28,19),ReminderSeries.next(start,start,2));
            assertEquals(at(12,24,19),ReminderSeries.next(start,start,ReminderRepeat.interval(3)));
            assertEquals(at(12,25,19),ReminderSeries.next(start,start,ReminderRepeat.weekdays(17)));
            long spring=at(3,28,8),next=at(3,29,8);
            assertEquals(next,ReminderSeries.next(spring,spring,1));
            assertEquals(at(3,30,8),ReminderSeries.advance(spring,next,next,next,1).nextAt);
        }finally{TimeZone.setDefault(old);}
    }
}
