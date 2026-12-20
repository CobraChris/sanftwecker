import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';

const read=path=>readFileSync(new URL('../'+path,import.meta.url),'utf8');
test('scheduled Watch alarm keeps independent vibration and visible UI operations',()=>{
    const store=read('watch/src/main/java/com/cobrachris/watchvibrationpoc/WatchScheduleStore.java');
    assert.match(store,/m\.setAlarmClock\(info,event\)/);
    assert.match(store,/m\.setAlarmClock\(info,screen\)/);
    assert.match(store,/m\.cancel\(receiver\(c,slot,0\)\)/);
    assert.match(store,/m\.cancel\(ringScreen\(c,slot,0\)\)/);
    const fired=store.split('public static synchronized void fired(')[1]
        ?.split('public static synchronized void restore(')[0];
    assert.ok(fired);
    assert.match(fired,/forget\(c,slot\)/);
    assert.doesNotMatch(fired,/clear\(c,slot\)/);
});
test('watch ringing screen runs over lockscreen and exposes explicit actions',()=>{
    const manifest=read('watch/src/main/AndroidManifest.xml');
    assert.match(manifest,/android:name="\.WatchRingActivity"/);
    assert.match(manifest,/android:showWhenLocked="true"/);
    assert.match(manifest,/android:turnScreenOn="true"/);
    const screen=read('watch/src/main/java/com/cobrachris/watchvibrationpoc/WatchRingActivity.java');
    assert.match(screen,/setShowWhenLocked\(true\)/);
    assert.match(screen,/setTurnScreenOn\(true\)/);
    assert.match(screen,/WatchAlarmService\.SNOOZE/);
    assert.match(screen,/WatchAlarmService\.STOP/);
    assert.match(screen,/WatchAlarmScreenAck\.visible\(this,id\)/);
});
test('Wear OS notification remains actionable without unsupported full-screen intents',()=>{
    const service=read('watch/src/main/java/com/cobrachris/watchvibrationpoc/WatchAlarmService.java');
    assert.match(service,/\.setContentIntent\(openApp\(this\)\)/);
    assert.match(service,/\.addAction\(new Notification\.Action\.Builder\(/);
    assert.match(service,/WatchRingActivity\.openIntent\(c\)/);
    assert.doesNotMatch(service,/setFullScreenIntent\(/);
    const phone=read('alarm/src/main/java/com/cobrachris/sanftwecker/WatchAcknowledgement.java');
    assert.match(phone,/SCREEN_VISIBLE/);
});


test('empty watch schedule shows a factual read-only dashboard without claiming sync success',()=>{
    const main=read('watch/src/main/java/com/cobrachris/watchvibrationpoc/WatchMainActivity.java');
    const dashboard=read('watch/src/main/java/com/cobrachris/watchvibrationpoc/WatchDashboardView.java');
    assert.match(main,/dashboard\.render\(WatchScheduleStore\.upcoming\(this\)\)/);
    assert.match(dashboard,/Kein kommender Wecker auf der Uhr/);
    assert.match(dashboard,/Falls am Handy einer aktiv ist: Synchronisierung prüfen/);
    assert.doesNotMatch(main,/Noch kein Uhralarm synchronisiert/);
    assert.doesNotMatch(main,/Handy- und Uhr-App müssen dieselbe Signatur haben/);
    assert.match(dashboard,/NÄCHSTER WECKER/);
    assert.match(dashboard,/WECKER AUF DER UHR/);
    assert.match(main,/WatchAlarmService\.STOP/);
    assert.match(main,/WatchAlarmService\.SNOOZE/);
});


test('watch cascade uses finite user-counted pulses and stops all callbacks',()=>{
    const service=read('watch/src/main/java/com/cobrachris/watchvibrationpoc/WatchAlarmService.java');
    const schedule=read('watch/src/main/java/com/cobrachris/watchvibrationpoc/WatchScheduleStore.java');
    const bootstrap=read('watch/src/main/java/com/cobrachris/watchvibrationpoc/WatchDataBootstrap.java');
    const phone=read('alarm/src/main/java/com/cobrachris/sanftwecker/WearAlarmBridge.java');
    const ui=read('alarm/src/main/java/com/cobrachris/sanftwecker/DetailActivity.java');
    assert.match(service,/private final Runnable gentlePulse/);
    assert.match(service,/gentlePulseLimit/);
    assert.match(service,/gentleIntervalSeconds\*1000L/);
    assert.match(service,/gentlePulsesPlayed<gentlePulseLimit/);
    assert.match(service,/applyHaptic\(WatchCascade.gentleTimings\(activeIntensity\),\s*WatchCascade.gentleAmplitudes\(activeIntensity\),false\)/);
    assert.match(service,/int repeatIndex=repeat\?0:-1/);
    assert.match(service,/handler.removeCallbacks\(gentlePulse\)/);
    assert.match(service,/handler.removeCallbacks\(escalate\)/);
    assert.match(schedule,/putInt\(key\(slot,"pulse_count"\)/);
    assert.match(schedule,/putInt\(key\(slot,"pulse_interval_seconds"\)/);
    assert.match(schedule,/prefs.getInt\(key\(slot,"pulse_count"\),6\)/);
    assert.match(bootstrap,/WatchCascade.safePulses\(map.getInt\("watch_pulses",6\)\)/);
    assert.match(bootstrap,/WatchCascade.safeInterval\(map.getInt\("watch_interval_seconds",5\)\)/);
    assert.match(phone,/data.putInt\("watch_pulses"/);
    assert.match(phone,/data.putInt\("watch_interval_seconds"/);
    assert.match(ui,/Impulszahl und Abstand bestimmen die erste Minute/);
});


test('active Watch alarm always has manual screen access from high-priority notification',()=>{
    const watch=read('watch/src/main/java/com/cobrachris/watchvibrationpoc/WatchAlarmService.java');
    const main=read('watch/src/main/java/com/cobrachris/watchvibrationpoc/WatchMainActivity.java');
    assert.match(watch,/"Alarmansicht",openApp\(this\)/);
    assert.match(watch,/NotificationManager.IMPORTANCE_HIGH/);
    assert.match(watch,/"Stoppen",stopAction\(\)/);
    assert.match(main,/openAlarmScreen.setVisibility\(ringing\?View.VISIBLE:View.GONE\)/);
    assert.match(main,/startActivity\(WatchRingActivity.openIntent\(this\)\)/);
});
test('Watch fired captures configured pulse count and interval before deleting schedule',()=>{
    const store=read('watch/src/main/java/com/cobrachris/watchvibrationpoc/WatchScheduleStore.java');
    const fired=store.split('public static synchronized void fired(')[1]
        ?.split('public static synchronized void restore(')[0];
    assert.ok(fired);
    assert.ok(fired.indexOf('int pulseCount=')<fired.indexOf('forget(c,slot)'));
    assert.ok(fired.indexOf('int intervalSeconds=')<fired.indexOf('forget(c,slot)'));
    assert.match(fired,/pulseCount,intervalSeconds/);
});
test('phone routes full-screen and other grants through user-controlled setup',()=>{
    const main=read('alarm/src/main/java/com/cobrachris/sanftwecker/MainActivity.java');
    const wizard=read('alarm/src/main/java/com/cobrachris/sanftwecker/SetupAssistantActivity.java');
    const permission=read('alarm/src/main/java/com/cobrachris/sanftwecker/SetupPermissionStatus.java');
    const status=read('alarm/src/main/java/com/cobrachris/sanftwecker/FullScreenPermissionStatus.java');
    const receiver=read('alarm/src/main/java/com/cobrachris/sanftwecker/RescheduleReceiver.java');
    assert.match(main,/new Intent\(this,SetupAssistantActivity.class\)/);
    assert.match(main,/setupWarning.setVisibility/);
    assert.match(permission,/FullScreenPermissionStatus.isAllowed\(context\)/);
    assert.match(wizard,/Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT/);
    assert.match(wizard,/Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM/);
    assert.match(status,/canUseFullScreenIntent\(\)/);
    assert.match(receiver,/Intent.ACTION_MY_PACKAGE_REPLACED/);
    assert.match(receiver,/FullScreenPermissionStatus.label/);
    assert.doesNotMatch(main,/fullScreenPermissionButton|fullScreenPermissionStatus/);
});

test('unlocked phone has explicit alarm-screen entry and stop without bypassing FSI',()=>{
    const main=read('alarm/src/main/java/com/cobrachris/sanftwecker/MainActivity.java');
    const service=read('alarm/src/main/java/com/cobrachris/sanftwecker/RingingService.java');
    const activity=read('alarm/src/main/java/com/cobrachris/sanftwecker/AlarmActivity.java');
    const state=read('alarm/src/main/java/com/cobrachris/sanftwecker/ActiveAlarmState.java');
    const manifest=read('alarm/src/main/AndroidManifest.xml');
    assert.match(service,/ActiveAlarmState\.start\(this,ringId,ringWhen\)/);
    assert.match(service,/ActiveAlarmState\.clear\(this\)/);
    assert.match(service,/\.setFullScreenIntent\(openApp\(\), true\)/);
    assert.match(service,/action\("Stoppen",\s*STOP/);
    assert.match(service,/reminderActive\?"Erinnerung bedienen":"Alarmansicht",openApp\(\)/);
    assert.match(main,/LAUFENDEN WECKER ÖFFNEN/);
    assert.match(main,/ActiveAlarmState\.activeId\(this\)/);
    assert.match(main,/new Intent\(this,AlarmActivity\.class\)/);
    assert.match(state,/MAX_AGE=30L\*60_000L/);
    assert.match(state,/putLong\("started_at",System\.currentTimeMillis\(\)\)/);
    assert.match(activity,/RingingService\.STOP/);
    assert.match(activity,/RingingService\.SNOOZE/);
    assert.match(manifest,/android:showWhenLocked="true"/);
    assert.match(manifest,/android:turnScreenOn="true"/);
});

test('watch notification fallback exposes user-controlled Wear OS permission repair',()=>{
    const manifest=read('watch/src/main/AndroidManifest.xml');
    const main=read('watch/src/main/java/com/cobrachris/watchvibrationpoc/WatchMainActivity.java');
    const service=read('watch/src/main/java/com/cobrachris/watchvibrationpoc/WatchAlarmService.java');
    assert.match(manifest,/android.permission.POST_NOTIFICATIONS/);
    assert.match(main,/NotificationManager/);
    assert.match(main,/areNotificationsEnabled\(\)/);
    assert.match(main,/checkSelfPermission\(Manifest.permission.POST_NOTIFICATIONS\)/);
    assert.match(main,/notificationAccess.setVisibility\(!ringing&&!notificationsAllowed\(\)/);
    assert.match(main,/setText\("Alarmmeldungen erlauben"\)/);
    assert.match(main,/notificationAccess.setOnClickListener\(v->openNotificationAccess\(\)\)/);
    assert.match(main,/requestPermissions\(new String\[\]\{Manifest.permission.POST_NOTIFICATIONS\}/);
    assert.match(main,/Settings.ACTION_APP_NOTIFICATION_SETTINGS/);
    // A declined permission must not disable local stop, snooze or vibration.
    assert.match(main,/WatchAlarmService.STOP/);
    assert.match(main,/WatchAlarmService.SNOOZE/);
    assert.match(service,/applyHaptic\(WatchCascade.strongTimings\(activeIntensity\)/);
    assert.match(service,/setContentIntent\(openApp\(this\)\)/);
    assert.doesNotMatch(main,/onCreate\([\s\S]*?requestPermissions\(/,
        'do not automatically trigger an alert permission prompt');
});

test('alarm home focuses on alarms while preserving all critical maintenance paths',()=>{
    const main=read('alarm/src/main/java/com/cobrachris/sanftwecker/MainActivity.java');
    const home=main.split('private void buildScreen()')[1]?.split('private void showMainMenu(')[0];
    const menu=main.split('private void showMainMenu(')[1]?.split('private void saveSort()')[0];
    assert.ok(home && menu);
    // Live alarm access is visible directly, not hidden in the overflow.
    assert.match(home,/LAUFENDEN WECKER ÖFFNEN/);
    assert.match(home,/ActiveAlarmState.activeId\(this\)/);
    assert.match(home,/refreshActiveAlarmButton\(\)/);
    assert.match(home,/ClockTabs.add\(this,base,ClockTabs.ALARMS\)/);
    assert.match(home,/this::showMainMenu/);
    // Non-daily actions remain discoverable without taking screen space.
    assert.match(menu,/Sortieren: nächste Auslösung/);
    assert.match(menu,/Sortieren: Uhrzeit/);
    assert.match(menu,/getMenu\(\)\.add\("App aktualisieren"\)/);
    assert.match(menu,/new Intent\(this,UpdateActivity.class\)/);
    assert.match(menu,/Alarm zwangsweise stoppen/);
    assert.match(menu,/PhoneVibration.stop\(\)/);
    assert.match(menu,/AlarmScheduler.cancelTest\(this\)/);
    assert.match(menu,/RingingService.STOP/);
    assert.doesNotMatch(home,/base.addView\(updates\)/);
    assert.doesNotMatch(home,/base.addView\(stopNow\)/);
    // The setup indicator replaces the oversized full-screen banner.
    assert.match(main,/SetupPermissionStatus.missingRequired\(this\)/);
    assert.match(main,/setupWarning.setVisibility/);
    assert.doesNotMatch(home,/Klingelbildschirm erlauben/);
    const assistant=read('alarm/src/main/java/com/cobrachris/sanftwecker/SetupAssistantActivity.java');
    assert.doesNotMatch(main,/Wecker werden auf der Uhr geplant/);
    assert.match(assistant,/Wecker werden direkt auf der Uhr geplant/);
});

test('five clock navigation tabs remain pinned while each content page scrolls',()=>{
    const tabs=read('alarm/src/main/java/com/cobrachris/sanftwecker/ClockTabs.java');
    assert.match(tabs,/String\[\] names=\{"Wecker","Erinnerungen","Timer","Stoppuhr","Weltuhr"\}/);
    assert.match(tabs,/bar.setTag\(BAR_MARKER\)/);
    assert.match(tabs,/scrollColumn.removeView\(bar\)/);
    assert.match(tabs,/frame.addView\(bar,new LinearLayout.LayoutParams\(/);
    assert.match(tabs,/frame.addView\(scrollArea,new LinearLayout.LayoutParams\(/);
    assert.match(tabs,/ViewGroup.LayoutParams.MATCH_PARENT,0,1f/);
    assert.match(tabs,/if\(tabIds\[index\]==selected\)return/);
    assert.match(tabs,/Intent.FLAG_ACTIVITY_CLEAR_TOP\|Intent.FLAG_ACTIVITY_SINGLE_TOP/);
    assert.match(tabs,/c.finish\(\)/);
    const pages=[
        ['MainActivity.java','base','page','ALARMS'],
        ['TimerActivity.java','root','UiKit.scroll(this,root)','TIMERS'],
        ['StopwatchActivity.java','root','UiKit.scroll(this,root)','STOPWATCH'],
        ['WorldClockActivity.java','base','UiKit.scroll(this,base)','WORLD_CLOCK'],
        ['ReminderActivity.java','root','page','REMINDERS']
    ];
    for(const [filename,column,view,selected] of pages){
        const src=read('alarm/src/main/java/com/cobrachris/sanftwecker/'+filename);
        assert.ok(src.includes('ClockTabs.add(this,'+column+',ClockTabs.'+selected+')'),filename);
        assert.ok(src.includes('setContentView(ClockTabs.pin(this,'+column+','+view+'))'),filename);
        if(filename==='ReminderActivity.java')assert.ok(src.includes('page.addView(UiKit.scroll(this,root))'), 'Reminder scroll remains nested under pinned navigation');
    }
});

