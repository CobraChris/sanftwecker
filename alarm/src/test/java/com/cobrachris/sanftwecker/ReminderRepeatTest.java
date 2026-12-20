package com.cobrachris.sanftwecker;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Calendar;
import java.util.TimeZone;

public class ReminderRepeatTest {
    private static long at(int month,int day,int hour){
        Calendar c=Calendar.getInstance();c.clear();c.set(2026,month-1,day,hour,0);return c.getTimeInMillis();
    }
    @Test public void recurrenceKeepsLocalCadenceAcrossDST(){
        TimeZone old=TimeZone.getDefault();
        try{
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"));
            assertEquals(at(3,29,8),ReminderRepeat.next(at(3,28,8),at(3,28,9),1));
            assertEquals(at(3,30,8),ReminderRepeat.next(at(3,23,8),at(3,23,7),2));
            assertEquals(at(3,30,8),ReminderRepeat.next(at(3,27,8),at(3,27,9),ReminderRepeat.weekdays(31)));
            assertEquals(at(4,3,8),ReminderRepeat.next(at(3,27,8),at(4,2,9),ReminderRepeat.interval(7)));
            assertEquals(at(4,1,8),ReminderRepeat.next(at(3,28,8),at(3,31,9),1));
        }finally{TimeZone.setDefault(old);}
    }
    @Test public void initialOccurrenceRollsForwardWithoutChangingLocalTime(){
        long sunday=at(12,20,19),now=sunday+55*60_000L;
        assertEquals(at(12,21,19),ReminderRepeat.first(sunday,now,1));
        assertEquals(at(12,27,19),ReminderRepeat.first(sunday,now,2));
        assertEquals(at(12,22,19),ReminderRepeat.first(sunday,now,ReminderRepeat.interval(2)));
        assertEquals(at(12,21,19),ReminderRepeat.first(sunday,now,ReminderRepeat.weekdays(1)));
        assertEquals(at(12,21,19),ReminderRepeat.first(sunday,sunday-60_000L,ReminderRepeat.weekdays(1)));
        assertEquals(sunday,ReminderRepeat.first(sunday,sunday-60_000L,1));
        assertEquals(at(12,21,19),ReminderRepeat.first(sunday,sunday,1));
        assertEquals(sunday,ReminderRepeat.first(sunday,sunday-60_000L,0));
        try{ReminderRepeat.first(sunday,now,0);fail("Past one-time reminder must be rejected");}
        catch(IllegalArgumentException expected){assertTrue(expected.getMessage().contains("Vergangenheit"));}
    }
    @Test public void encodingRetainsLegacyAndRejectsEmptyMasks(){
        assertTrue(ReminderRepeat.valid(0));assertTrue(ReminderRepeat.valid(1));assertTrue(ReminderRepeat.valid(2));
        assertFalse(ReminderRepeat.valid(128));assertFalse(ReminderRepeat.valid(257));assertFalse(ReminderRepeat.valid(287));
        assertEquals("Mo, Fr",ReminderRepeat.label(ReminderRepeat.weekdays(17)));
    }
}
