package com.cobrachris.sanftwecker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import java.util.Calendar;

public final class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent intent){
        if(intent==null)return;
        String action=intent.getAction();
        int id=intent.getIntExtra(ReminderScheduler.ID,-1);
        long due=intent.getLongExtra(ReminderScheduler.DUE,0L);
        ReminderStore.Item item=ReminderStore.get(c,id);
        String queue=intent.getStringExtra("reminder_queue_uri");
        if(ReminderScheduler.SERIES.equals(action)){
            if(item==null||item.done||!ReminderStore.advanceSeries(c,id,due,System.currentTimeMillis()))return;
            ReminderScheduler.cancelCurrent(c,id);
            ReminderNotice.clear(c,id);
            ReminderWatchBridge.stop(c,item);
            ReminderToneService.stop(c,item);
            PhoneVibration.stopReminder(c,item.id,item.dueAt);
            item=ReminderStore.get(c,id);
            // The common FIRE path arms the following alarm before starting either device.
            action=ReminderScheduler.FIRE;
        }
        if(item==null||item.done||due!=item.dueAt){clearQueue(c,queue);return;}
        if((ReminderScheduler.FIRE.equals(action)||ReminderScheduler.ESCALATE.equals(action))
                &&ReminderStore.stopped(c,id,due))return;
        if((ReminderScheduler.CHOICE.equals(action)||ReminderScheduler.LATER.equals(action))
                &&!AlarmScheduler.canSchedule(c))return;
        if(ReminderScheduler.FIRE.equals(action)){
            if(due>System.currentTimeMillis())return;
            try{ReminderScheduler.scheduleSeries(c,id);}
            catch(RuntimeException e){Log.e("Sanftwecker","Following repeat could not be scheduled",e);}
            AlarmProfile profile=ReminderAlarmConfig.profile(c);
            if(System.currentTimeMillis()-due>=WakeCascade.duration(false,false,
                    profile.cascadeEnabled,profile.autoStopMinutes)){
                ReminderNotice.show(c,item,false);return;
            }
            ReminderPlaybackStatus.fired(c,item.id,item.dueAt);
            AlarmRepository.diagnostic(c,"Erinnerung ausgelöst: ID "+item.id+
                    " / Zeitabweichung "+(System.currentTimeMillis()-due)+" ms");
            // Keep the persistent open-item notification as a safety fallback.
            // The actual full-screen alert now comes from RingingService,
            // exactly as for the reference Testwecker.
            ReminderNotice.show(c,item,false);
            ReminderWatchBridge.start(c,item);
            // Same tone engine for every reminder; cascade controls the ramp.
            ReminderToneService.start(c,item);
            if(ReminderAlarmConfig.profile(c).cascadeEnabled){
                try{ReminderScheduler.scheduleEscalation(c,item);}
                catch(RuntimeException e){Log.w("Sanftwecker","Reminder escalation unavailable",e);}
            }
        }else if(ReminderScheduler.ESCALATE.equals(action)){
            AlarmProfile profile=ReminderAlarmConfig.profile(c);
            if(System.currentTimeMillis()-due>=WakeCascade.duration(false,false,
                    profile.cascadeEnabled,profile.autoStopMinutes))return;
            ReminderNotice.show(c,item,true);
            ReminderWatchBridge.escalate(c,item);
            ReminderToneService.start(c,item);
            AlarmProfile settings=ReminderAlarmConfig.profile(c);
            if(settings.cascadeEnabled)PhoneVibration.startReminder(c,
                    WakeCascade.phoneMode(settings.vibrationMode),item.id,item.dueAt);
        }else if(ReminderScheduler.DONE.equals(action)){
            if(!ReminderStore.complete(c,id))return;
            ReminderScheduler.cancel(c,id);
            ReminderNotice.clear(c,id);
            ReminderWatchBridge.stop(c,item);
            ReminderToneService.stop(c,item);
            PhoneVibration.stopReminder(c,item.id,item.dueAt);
            // Completing only closes the current occurrence; the regular cadence is retained.
            ReminderStore.Item next=ReminderStore.get(c,id);
            if(next!=null&&!next.done){
                try{ReminderScheduler.schedule(c,id);}
                catch(RuntimeException e){Log.e("Sanftwecker","Recurring reminder not scheduled",e);}
            }
        }else if(ReminderScheduler.CHOICE.equals(action)){
            int delay=intent.getIntExtra(ReminderScheduler.DELAY,0);
            if(delay!=5&&delay!=10&&delay!=30&&delay!=60&&delay!=-1)return;
            long next;
            if(delay==-1){
                // Tomorrow, at the original local reminder clock time.
                Calendar tomorrow=Calendar.getInstance();
                Calendar original=Calendar.getInstance();
                original.setTimeInMillis(item.anchorAt);
                tomorrow.add(Calendar.DAY_OF_YEAR,1);
                tomorrow.set(Calendar.HOUR_OF_DAY,original.get(Calendar.HOUR_OF_DAY));
                tomorrow.set(Calendar.MINUTE,original.get(Calendar.MINUTE));
                tomorrow.set(Calendar.SECOND,0);
                tomorrow.set(Calendar.MILLISECOND,0);
                next=tomorrow.getTimeInMillis();
            }else next=System.currentTimeMillis()+delay*60_000L;
            if(!AlarmScheduler.canSchedule(c)||!ReminderStore.postpone(c,id,next))return;
            ReminderScheduler.cancel(c,id);
            ReminderNotice.clear(c,id);
            ReminderWatchBridge.stop(c,item);
            ReminderToneService.stop(c,item);
            PhoneVibration.stopReminder(c,item.id,item.dueAt);
            try{ReminderScheduler.schedule(c,id);}
            catch(RuntimeException error){
                ReminderStore.restore(c,item);
                try{ReminderScheduler.scheduleSeries(c,id);
                    if(item.dueAt>System.currentTimeMillis())ReminderScheduler.schedule(c,id);}
                catch(RuntimeException ignored){}
                Log.e("Sanftwecker","Snoozed reminder could not be scheduled",error);
                ReminderNotice.show(c,item,false);
                return;
            }
        }else if(ReminderScheduler.LATER.equals(action)){
            onReceive(c,new Intent(c,ReminderReceiver.class).setAction(ReminderScheduler.CHOICE)
                    .putExtra(ReminderScheduler.ID,id).putExtra(ReminderScheduler.DUE,due)
                    .putExtra(ReminderScheduler.DELAY,item.postponeMinutes)
                    .putExtra("reminder_queue_uri",queue));
            return;
        }else if(ReminderScheduler.STOP.equals(action)){
            // Stopping output is not completing the reminder.
            ReminderStore.markStopped(c,id,due);
            ReminderScheduler.cancelCurrent(c,id);
            try{ReminderScheduler.scheduleSeries(c,id);}
            catch(RuntimeException e){Log.e("Sanftwecker","Following repeat could not be scheduled",e);}
            ReminderNotice.show(c,item,false);
            ReminderWatchBridge.stop(c,item);
            ReminderToneService.stop(c,item);
            PhoneVibration.stopReminder(c,item.id,item.dueAt);
        }
        clearQueue(c,queue);
    }
    private static void clearQueue(Context c,String queue){
        if(queue==null)return;
        try{
            com.google.android.gms.wearable.Wearable.getDataClient(c)
                .deleteDataItems(android.net.Uri.parse(queue));
        }catch(RuntimeException ignored){}
    }
}
