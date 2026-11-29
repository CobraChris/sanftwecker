import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const read=n=>readFileSync(new URL('../alarm/src/main/java/com/cobrachris/sanftwecker/'+n+'.java',import.meta.url),'utf8');

test('appearance is opt-in and separate from saved alarm state',()=>{
 const ui=read('UiKit');
 assert.match(ui,/SKIN_PREFS="appearance_only_v1"/);
 assert.match(ui,/getString\("skin","original"\)/);
 assert.match(ui,/putString\("skin",skin\.id\)\.apply\(\)/);
 assert.match(ui,/SkinPalette\[\] choices=\{SkinPalette\.ORIGINAL,SkinPalette\.MOSS\}/);
 assert.match(ui,/selectSkin\(c,choices\[index\]\);\s*c\.recreate\(\)/);
 assert.match(ui,/public static void window\(Activity c\) \{\s*loadSkin\(c\)/);
 assert.doesNotMatch(ui,/AlarmRepository|AlarmScheduler|ReminderRepository|ReminderScheduler|RingingService/);
 assert.match(read('MainActivity'),/add\("Erscheinungsbild"\).*?[\s\S]*?UiKit\.showAppearance\(this\)/);
});
test('original uses original drawing path and moss shares bounded static texture',()=>{
 const ui=read('UiKit'), moss=read('MossSurface');
 assert.match(ui,/if\(isMoss\(\) && \(color==CARD \|\| color==CARD_2 \|\| color==BLUE\)\)/);
 assert.match(ui,/else view\.setBackgroundColor\(BG\)/);
 assert.match(ui,/GradientDrawable d = new GradientDrawable\(\)/);
 assert.match(moss,/private static Bitmap tile/);
 assert.match(moss,/if\(tile!=null\)return tile/);
 assert.match(moss,/Bitmap\.createBitmap\(256,256,Bitmap\.Config\.ARGB_8888\)/);
 assert.match(moss,/new Random\(5829L\)/);
 assert.doesNotMatch(moss,/postDelayed|ValueAnimator|invalidateSelf|BitmapFactory|https?:/);
});
test('common screens load the chosen skin through the shared UI kit',()=>{
 for(const n of ['MainActivity','DetailActivity','ReminderActivity','ReminderOptionsActivity','TimerActivity','TimerDetailActivity','TimerRingActivity','StopwatchActivity','WorldClockActivity','SetupAssistantActivity','UpdateActivity','WatchUpdateActivity']){
   assert.match(read(n),/UiKit\.window\(this\)/,n);
 }
 assert.match(read('DetailActivity'),/UiKit\.background\(this,shell\)/);
 assert.match(read('TimerDetailActivity'),/UiKit\.background\(this,page\)/);
 assert.match(read('WorldClockActivity'),/else list\.setBackgroundColor\(UiKit\.CARD\)/);
});
