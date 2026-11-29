import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';

const read=p=>readFileSync(new URL('../'+p,import.meta.url),'utf8');
const file=n=>read('alarm/src/main/java/com/cobrachris/sanftwecker/'+n+'.java');

test('native system bar and keyboard insets protect all phone screens',()=>{
  const kit=file('UiKit');
  assert.match(kit,/WindowCompat\.setDecorFitsSystemWindows\(c\.getWindow\(\), false\)/);
  assert.match(kit,/ViewCompat\.setOnApplyWindowInsetsListener\(content/);
  assert.match(kit,/WindowInsetsCompat\.Type\.systemBars\(\)/);
  assert.match(kit,/WindowInsetsCompat\.Type\.displayCutout\(\)/);
  assert.match(kit,/WindowInsetsCompat\.Type\.ime\(\)/);
  assert.match(kit,/Math\.max\(bars\.bottom,keyboard\.bottom\)/);
  assert.match(kit,/view\.setPadding\(bars\.left,bars\.top,bars\.right/);
  assert.match(kit,/ViewCompat\.requestApplyInsets\(content\)/);
  for(const n of ['MainActivity','TimerActivity','StopwatchActivity','WorldClockActivity']){
    assert.match(file(n),/UiKit\.window\(this\)/,n);
  }
});

test('alarm card replaces technical details with live remaining hours and minutes',()=>{
  const main=file('MainActivity');
  const countdown=file('AlarmCountdown');
  assert.match(main,/AlarmCountdown\.label\(AlarmRepository\.next/);
  assert.match(main,/countdownHandler\.postDelayed\(this, 15_000L\)/);
  assert.match(main,/countdownHandler\.removeCallbacks\(countdownTick\)/);
  assert.match(main,/@Override public void onPause\(\)/);
  assert.match(main,/countdownLabels\.clear\(\)/);
  assert.match(countdown,/long minutes = diff \/ 60000L \+ \(diff % 60000L == 0 \? 0 : 1\)/);
  assert.match(countdown,/Klingelt in /);
  assert.doesNotMatch(main,/"Ton \+" \+ p\.delaySeconds/);
  assert.doesNotMatch(main,/"Vibration: "\+VibrationPresets\.LABELS/);
  assert.match(main,/ACHTUNG: Wecker nicht eingeplant/);
  assert.match(main,/Ein Termin wird übersprungen/);
  assert.match(main,/Nächste Auslösung einmalig geändert/);
  assert.match(main,/new Intent\(this,SetupAssistantActivity.class\)/);
  assert.doesNotMatch(main,/Klingelbildschirm erlauben/);
});

test('timer cards appear in two columns on phones with short readable controls',()=>{
  const timer=file('TimerActivity');
  assert.match(timer,/for\(int i=0;i<timers\.size\(\);i\+=2\)/);
  assert.match(timer,/row\.addView\(card\(timers\.get\(i\)\),weighted\(\)\)/);
  assert.match(timer,/if\(i\+1<timers\.size\(\)\)row\.addView\(card\(timers\.get\(i\+1\)\),weighted\(\)\)/);
  assert.match(timer,/title\.setMaxLines\(2\)/);
  assert.match(timer,/title\.setEllipsize\(TextUtils\.TruncateAt\.END\)/);
  assert.match(timer,/title\.setContentDescription\(t\.name\)/);
  assert.match(timer,/value\.setAutoSizeTextTypeUniformWithConfiguration\(/);
  assert.match(timer,/Button restart=UiKit\.button\(this,"Neu starten",false\)/);
  assert.match(timer,/restart\.setSingleLine\(true\)/);
  assert.match(timer,/restart\.setContentDescription\("Timer sofort von vorne starten"\)/);
  assert.match(timer,/TimerScheduler\.restartNow\(this,id\)/);
});
test('stopwatch stays full-width on phone and navigation contrast improves',()=>{
  const stopwatch=file('StopwatchActivity');
  const tabs=file('ClockTabs');
  assert.match(stopwatch,/screenWidthDp>=600/);
  assert.match(stopwatch,/if\(!twoColumns\)\{[\s\S]*?cards\.addView\(card\(/);
  assert.match(stopwatch,/StopwatchRepository\.put\(this,s\.pause\(wall,now\)\)/);
  assert.match(tabs,/tabIds\[i\]==selected\?UiKit\.BLUE:\(UiKit\.isMoss\(\)\?UiKit\.MUTED:Color\.rgb\(194,200,219\)\)/);
});

test('alarm cards are vertically compact without sacrificing critical controls',()=>{
  const main=file('MainActivity');
  const card=main.slice(main.indexOf('private LinearLayout renderCard('),
                        main.indexOf('private LinearLayout renderCard(')+5800);
  assert.match(card,/card\.setPadding\(UiKit\.dp\(this,18\),UiKit\.dp\(this,8\),/);
  assert.match(card,/UiKit\.dp\(this,18\),UiKit\.dp\(this,10\)\)/);
  assert.match(card,/LinearLayout alarmInfo=UiKit\.column\(this\)/);
  assert.match(card,/LinearLayout actions=UiKit\.column\(this\)/);
  assert.match(card,/alarmInfo\.addView\(name\)/);
  assert.match(card,/alarmInfo\.addView\(time\)/);
  assert.match(card,/actions\.addView\(menu\)/);
  assert.match(card,/actions\.addView\(active\)/);
  assert.match(card,/name\.setEllipsize\(android\.text\.TextUtils\.TruncateAt\.END\)/);
  assert.match(card,/for\(int i=0;i<7;i\+\+\)/);
  assert.match(card,/UiKit\.chip\(this,dayNames\[i\],\(p\.days&\(1<<i\)\)!=0\)/);
  assert.match(card,/menu\.setOnClickListener\(v->showMenu\(menu,p\)\)/);
  assert.match(card,/active\.setOnCheckedChangeListener/);
  assert.match(card,/AlarmScheduler\.toggle\(this,p\.id,isChecked\)/);
  assert.match(card,/card\.setOnClickListener\(v->openDetail\(p\.id\)\)/);
  assert.match(card,/AlarmCountdown\.label/);
  assert.match(card,/ACHTUNG: Wecker nicht eingeplant/);
  assert.match(main,/spacing\.bottomMargin=UiKit\.dp\(this,8\)/);
  // Other page layouts do not inherit the alarm-specific compact padding.
  assert.doesNotMatch(file('UiKit'),/card\.setPadding\(dp\(c,18\), dp\(c,8\)/);
});
