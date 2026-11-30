import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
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
test('original uses original drawing path and moss uses a bounded photographic asset',()=>{
 const ui=read('UiKit'), moss=read('MossSurface');
 assert.match(ui,/if\(isMoss\(\) && \(color==CARD \|\| color==CARD_2 \|\| color==BLUE\)\)/);
 assert.match(ui,/else view\.setBackgroundColor\(BG\)/);
 assert.match(ui,/GradientDrawable d = new GradientDrawable\(\)/);
 assert.match(moss,/private static Bitmap photoAtlas/);
 assert.match(moss,/if\(photoAtlas!=null\)return photoAtlas/);
 assert.match(moss,/BitmapFactory\.decodeResource\(context\.getResources\(\),R\.drawable\.moss_photo_atlas,options\)/);
 assert.match(moss,/options\.inScaled=false/);
 assert.match(moss,/loaded\.getWidth\(\)==640&&loaded\.getHeight\(\)==640/);
 assert.match(moss,/canvas\.drawBitmap\(artwork,source,dest,imagePaint\)/);
 assert.match(moss,/case CARD:/);
 assert.match(moss,/case FOREST:/);
 assert.match(moss,/case ACCENT:/);
 assert.doesNotMatch(moss,/java\.util\.Random|postDelayed|ValueAnimator|invalidateSelf|https?:/);
 const png=readFileSync(new URL('../alarm/src/main/res/drawable-nodpi/moss_photo_atlas.png',import.meta.url));
 assert.equal(png.subarray(0,8).toString('hex'),'89504e470d0a1a0a');
 assert.equal(png.readUInt32BE(16),640);
 assert.equal(png.readUInt32BE(20),640);
 assert.ok(png.length<600000);
 assert.equal(createHash('sha256').update(png).digest('hex'),'fa8abc89b3bf4154de9c69a8eceabfe445d4fd91ee7fcdef2a12b8bae87dcdd7');
});
test('photo background belongs to viewport, native disabled state remains in alarm toggle',()=>{
 const ui=read('UiKit'), main=read('MainActivity');
 assert.match(ui,/if\(isMoss\(\)\)l\.setBackgroundColor\(Color\.TRANSPARENT\)/);
 assert.match(ui,/background\(c,s\)/);
 assert.match(main,/card\.setAlpha\(p\.enabled\?1f:0\.74f\)/);
 assert.match(main,/if\(UiKit\.isMoss\(\)\)\{[\s\S]*?card\.setAlpha\(1f\)/);
 assert.match(main,/active\.setChecked\(p\.enabled\)/);
 assert.match(main,/AlarmScheduler\.toggle\(this,p\.id,isChecked\)/);
});
test('common screens load the chosen skin through the shared UI kit',()=>{
 for(const n of ['MainActivity','DetailActivity','ReminderActivity','ReminderOptionsActivity','TimerActivity','TimerDetailActivity','TimerRingActivity','StopwatchActivity','WorldClockActivity','SetupAssistantActivity','UpdateActivity','WatchUpdateActivity']){
   assert.match(read(n),/UiKit\.window\(this\)/,n);
 }
 assert.match(read('DetailActivity'),/UiKit\.background\(this,shell\)/);
 assert.match(read('TimerDetailActivity'),/UiKit\.background\(this,page\)/);
 assert.match(read('WorldClockActivity'),/else list\.setBackgroundColor\(UiKit\.CARD\)/);
});

test('organic cards use four bounded photographic variants with stable alarm IDs',()=>{
 const moss=read('MossSurface'), ui=read('UiKit'), main=read('MainActivity');
 assert.match(moss,/private static Bitmap organicAtlas/);
 assert.match(moss,/loaded\.getWidth\(\)==720&&loaded\.getHeight\(\)==1200/);
 assert.match(moss,/Math\.floorMod\(value,4\)/);
 assert.match(moss,/kind==Kind\.CARD && organic!=null/);
 assert.match(moss,/organicPart\(canvas,0,80/);
 assert.match(moss,/organicPart\(canvas,80,224/);
 assert.match(moss,/organicPart\(canvas,224,300/);
 assert.match(main,/UiKit\.mossVariant\(card,p\.id\)/);
 assert.match(ui,/if\(isMoss\(\)&&card\.getBackground\(\) instanceof MossSurface\)/);
 const webp=readFileSync(new URL('../alarm/src/main/res/drawable-nodpi/moss_organic_cards.webp',import.meta.url));
 assert.equal(webp.subarray(0,4).toString(),'RIFF');
 assert.equal(webp.subarray(8,12).toString(),'WEBP');
 assert.ok(webp.length<300000);
 assert.equal(createHash('sha256').update(webp).digest('hex'),'850fbe72fd3587101f692226a97e24e27233f4b1a61c460b5bec7076a259d9f6');
});
