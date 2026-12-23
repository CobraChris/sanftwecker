import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const read=n=>readFileSync(new URL('../alarm/src/main/java/com/cobrachris/sanftwecker/'+n+'.java',import.meta.url),'utf8');
test('regular alarm has independent persisted timestamp and receiver identity',()=>{
 const s=read('ReminderStore'),r=read('ReminderReceiver'),a=read('ReminderScheduler');
 assert.match(s,/putLong\(id\+"_due",occurrence.openAt\)\s*\.putLong\(id\+"_next_series",occurrence.nextAt\)/);
 assert.match(s,/ReminderSeries.advance\(item.anchorAt,item.nextSeriesAt,scheduled,now,item.repeat\)/);
 assert.match(a,/setAlarmClock\(new AlarmManager.AlarmClockInfo\(item.nextSeriesAt,open\),\s*pending\(c,id,item.nextSeriesAt,SERIES\)\)/);
 assert.match(r,/SERIES.equals\(action\)[\s\S]*?advanceSeries\(c,id,due,System.currentTimeMillis\(\)\)[\s\S]*?action=ReminderScheduler.FIRE/);
 const fire=r.slice(r.indexOf('if(ReminderScheduler.FIRE.equals(action)){'),r.indexOf('}else if(ReminderScheduler.ESCALATE'));
 assert.ok(fire.indexOf('scheduleSeries(c,id)')>=0&&fire.indexOf('scheduleSeries(c,id)')<fire.indexOf('ReminderWatchBridge.start(c,item)'));
 assert.ok(fire.indexOf('scheduleSeries(c,id)')<fire.indexOf('ReminderToneService.start(c,item)'));
});
test('stop only cancels current delivery, delete cancels both; reboot repairs stopped and overdue items',()=>{
 const r=read('ReminderReceiver'),a=read('ReminderScheduler'),s=read('ReminderStore');
 const stop=r.slice(r.indexOf('}else if(ReminderScheduler.STOP.equals(action))'));
 assert.match(stop,/cancelCurrent\(c,id\)/);assert.doesNotMatch(stop,/ReminderScheduler.cancel\(c,id\)/);
 assert.match(a,/public static void cancel\(Context c,int id\)[\s\S]*?manager.cancel\(pending\(c,id,0,SERIES\)\)/);
 assert.match(a,/public static void restore\(Context c\)\{\s*restoreSeries\(c\)/);
 assert.match(s,/ReminderSeries.migrate\(item.anchorAt,item.dueAt,now,item.repeat\)/);
 assert.match(read('ReminderActivity'),/ReminderScheduler.restoreSeries\(this\)/);
 assert.match(read('ReminderActivity'),/Nächster Alarm:/);
 assert.match(s,/remove\(id\+"_next_series"\)/);
});
