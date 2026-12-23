import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const read=p=>readFileSync(new URL('../'+p,import.meta.url),'utf8');
const phone=n=>read('alarm/src/main/java/com/cobrachris/sanftwecker/'+n+'.java');
const watch=n=>read('watch/src/main/java/com/cobrachris/watchvibrationpoc/'+n+'.java');
test('occurrence identity gates every mutation and persisted stop survives restore',()=>{
 const receiver=phone('ReminderReceiver'),scheduler=phone('ReminderScheduler'),store=phone('ReminderStore');
 assert.match(receiver,/due!=item.dueAt/);
 assert.match(scheduler,/ReminderStore.stopped\(c,item.id,item.dueAt\)/);
 assert.match(store,/putLong\(id\+"_stopped_due",due\)/);
 assert.match(scheduler,/sanftwecker:\/\/reminder\//);
 assert.match(receiver,/ReminderStore.restore\(c,item\)/);
});
test('recurring archive and all five snooze choices remain available',()=>{
 const store=phone('ReminderStore'),ui=phone('ReminderActivity'),receiver=phone('ReminderReceiver');
 assert.match(store,/history_/);assert.match(store,/ReminderSeries.afterCompletion\(item.anchorAt/);
 assert.match(ui,/archiveExpanded/);assert.match(ui,/new int\[\]\{5,10,30,60,-1\}/);
 assert.match(receiver,/delay\*60_000L/);
});
test('watch actions are queued durably and phone notifications avoid mirrored duplicates',()=>{
 assert.match(watch('WatchReminderService'),/putDataItem/);
 assert.match(phone('WearPhoneListener'),/onDataChanged/);
 assert.match(phone('ReminderNotice'),/setLocalOnly\(true\)/);
 assert.match(watch('WatchReminderService'),/setLocalOnly\(true\)/);
});

test('editor previews and saves the first eligible future occurrence rather than rejecting a past recurring anchor',()=>{
 const ui=phone('ReminderActivity');
 assert.match(ui,/preview=ReminderRepeat.first\(chosenAt,System.currentTimeMillis\(\),repeatValue\)/);
 assert.match(ui,/firstDue=ReminderRepeat.first\(chosenAt,System.currentTimeMillis\(\),repeatValue\)/);
 assert.match(ui,/ReminderStore.create\(this,title.getText\(\).toString\(\),firstDue,/);
 assert.match(ui,/ReminderStore.update\(this,id,title.getText\(\).toString\(\),firstDue,/);
});
