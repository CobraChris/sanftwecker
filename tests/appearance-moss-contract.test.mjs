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

test('material cards use portrait, tall and wide photo regions with uniform corner scaling',()=>{
 const moss=read('MossSurface'), ui=read('UiKit');
 assert.match(moss,/material=kind==Kind\.CARD\?materialTexture\(context\):null/);
 assert.match(moss,/region\.set\(x,y,x\+360,y\+430\)/);
 assert.match(moss,/region\.set\(0,1670,720,2380\)/);
 assert.match(moss,/region\.set\(0,y,720,y\+270\)/);
 assert.match(moss,/float scale=Math\.min\(w\/region\.width\(\),h\/region\.height\(\)\)/);
 assert.match(moss,/canvas\.drawBitmap\(material,slice,dest,imagePaint\)/);
 assert.match(read('TimerActivity'),/UiKit\.mossCardFormat\(card,1,t\.id\)/);
 assert.match(read('ReminderActivity'),/UiKit\.mossCardFormat\(card,2,item\.id\)/);
 assert.match(ui,/if\(isMoss\(\)&&card\.getBackground\(\) instanceof MossSurface\)/);
 assert.match(moss,/if\(controls!=null\)materialControl\(canvas,true\)/);
 for(const [name,sha] of [['moss_material_cards.webp','efc34ee939f63ea43ac15d487328fa0abf27f0f381cd333f8e7e718c12093d70'],['moss_material_controls.webp','76b9be488c5f9d65002a168ee73294b10f0d5b7bf08aff72246ccc8815ca997a']]){
   const f=readFileSync(new URL('../alarm/src/main/res/drawable-nodpi/'+name,import.meta.url));
   assert.equal(f.subarray(8,12).toString(),'WEBP');
   assert.ok(f.length<300000);
   assert.equal(createHash('sha256').update(f).digest('hex'),sha);
 }
});

test('natural photographic grading is cached, alpha preserving and only part of Moos',()=>{
 const moss=read('MossSurface'), grade=read('MossColorGrade'), ui=read('UiKit');
 assert.match(moss,/options\.inMutable=true/);
 assert.match(moss,/gradeInPlace\(image,surface\)/);
 assert.match(moss,/new int\[width\]/);
 assert.match(moss,/MossColorGrade\.apply\(row\[x\],surface\)/);
 assert.match(grade,/return \(alpha<<24\)\|\(rr<<16\)\|\(gg<<8\)\|bb/);
 assert.match(grade,/shadow=q\*q\*\(3f-2f\*q\)/);
 assert.match(ui,/if\(isMoss\(\) && \(color==CARD \|\| color==CARD_2 \|\| color==BLUE\)\)/);
 assert.match(read('SkinPalette'),/0xffb6c393/);
});

test('interior finish uses cached photographic detail and smooth local light',()=>{
 const moss=read('MossSurface'),grade=read('MossColorGrade');
 assert.match(moss,/integrateCardAtlas\(image,texture\(c\)\)/);
 assert.match(moss,/integrateRegion\(bitmap,\(i%2\)\*360,810\+\(i\/2\)\*430,360,430/);
 assert.match(moss,/donor\.getPixels\(photo,0,tw,INTERIOR\.left,INTERIOR\.top,tw,th\)/);
 assert.match(moss,/MossColorGrade\.integrateInterior\(row\[x\],row\[x\],local,/);
 assert.match(grade,/1f-smooth\(\(y-40f\)\/70f\)/);
 assert.match(grade,/if\(alpha<160\)return graded/);
 assert.match(grade,/if\(mask<=0f\)return graded/);
});

test('crisp moss adds cached local luminance detail only to card atlases',()=>{
 const moss=read('MossSurface'),grade=read('MossColorGrade');
 assert.match(moss,/integrateCardAtlas\(image,texture\(c\)\);\s*crispCardAtlas\(image\);/);
 assert.match(moss,/crispRegion\(bitmap,\(i%2\)\*360,810\+\(i\/2\)\*430,360,430\)/);
 assert.match(moss,/int\[\]\[\] raw=new int\[5\]\[w\]/);
 assert.match(moss,/MossColorGrade\.enhanceRim\(c,fine,broad\)/);
 assert.match(grade,/smooth\(\(y-52f\)\/58f\)\*rimAlphaWeight\(c\)/);
 assert.match(grade,/if\(mask<=0f\)return c/);
 assert.match(grade,/Math\.min\(34f,detail\+highlight\)/);
 assert.match(grade,/\(\(r\+d\)<<16\)\|\(\(g\+d\)<<8\)\|\(b\+d\)/);
 assert.doesNotMatch(moss.slice(moss.indexOf('@Override public void draw(Canvas canvas)')),/crispCardAtlas|crispRegion/);
});
