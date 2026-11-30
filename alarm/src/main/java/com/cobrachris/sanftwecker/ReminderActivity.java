package com.cobrachris.sanftwecker;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import com.google.android.gms.wearable.Wearable;
import android.speech.RecognizerIntent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public final class ReminderActivity extends Activity {
    private static final int VOICE=8301;
    private LinearLayout list;
    private TextView watchVersionLabel;
    private final Handler uiHandler=new Handler(Looper.getMainLooper());
    private EditText title;
    private TextView whenLabel;
    private Spinner recurrence,postpone;
    private long chosenAt;
    private int editingId=-1;
    private boolean timeConfirmed;
    private final SimpleDateFormat format=
        new SimpleDateFormat("dd.MM.yyyy · HH:mm",Locale.GERMANY);

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        UiKit.window(this);
        build();
    }
    private void build(){
        LinearLayout root=UiKit.mainColumn(this);
        ClockTabs.add(this,root,ClockTabs.REMINDERS);
        root.addView(UiKit.heading(this,"Erinnerungen"));
        root.addView(UiKit.label(this,"Offen bis Erledigt – Stoppen beendet nur den Alarm.",14,UiKit.MUTED));
        watchVersionLabel=UiKit.label(this,"Galaxy Watch: Version wird geprüft",13,UiKit.MUTED);
        root.addView(watchVersionLabel);
        Button newButton=UiKit.button(this,"+ Neue Erinnerung",true);
        root.addView(newButton);
        newButton.setOnClickListener(v->editor(null));
        list=UiKit.column(this);
        root.addView(list);
        setContentView(ClockTabs.pin(this,root,UiKit.scroll(this,root)));
        render();
    }
    @Override protected void onResume(){
        super.onResume();
        if(list!=null)render();
        renderWatchVersion();
        requestWatchVersion();
    }
    @Override protected void onPause(){
        uiHandler.removeCallbacksAndMessages(null);
        super.onPause();
    }
    private long phoneVersion(){
        try{
            android.content.pm.PackageInfo info=getPackageManager().getPackageInfo(
                    getPackageName(),0);
            return Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;
        }catch(Exception ignored){return 0;}
    }
    private void renderWatchVersion(){
        if(watchVersionLabel==null)return;
        android.content.SharedPreferences p=getSharedPreferences(
                "sanftwecker_watch_relay",MODE_PRIVATE);
        long code=p.getLong("installed_watch_code",0L);
        long checked=p.getLong("installed_watch_checked",0L);
        if(code<=0||checked<=0||System.currentTimeMillis()-checked>30*60_000L){
            watchVersionLabel.setText("Galaxy Watch: installierte Version noch nicht bestätigt");
            return;
        }
        long phone=phoneVersion();
        watchVersionLabel.setText("Galaxy Watch v"+code+
                (phone>0&&code<phone?" – Update auf v"+phone+" erforderlich":
                phone>0&&code==phone?" – mit Handy synchron":" – Version geprüft"));
    }
    private void requestWatchVersion(){
        android.content.SharedPreferences p=getSharedPreferences(
                "sanftwecker_watch_relay",MODE_PRIVATE);
        long now=System.currentTimeMillis();
        if(now-p.getLong("last_reminder_version_query",0L)<30_000L)return;
        p.edit().putLong("last_reminder_version_query",now).apply();
        try{
            Wearable.getNodeClient(this).getConnectedNodes()
                    .addOnSuccessListener(nodes->{
                        if(nodes.isEmpty()){
                            if(watchVersionLabel!=null)
                                watchVersionLabel.setText("Galaxy Watch: nicht verbunden");
                            return;
                        }
                        for(com.google.android.gms.wearable.Node node:nodes)
                            Wearable.getMessageClient(this).sendMessage(node.getId(),
                                    "/sanftwecker/update/v1/version-request",new byte[0]);
                        uiHandler.postDelayed(this::renderWatchVersion,3000L);
                    });
        }catch(RuntimeException ignored){
            // A disconnected or unsupported Watch must never block reminders.
        }
    }
    private void render(){
        list.removeAllViews();
        for(ReminderStore.Item item:ReminderStore.all(this)){
            LinearLayout card=UiKit.card(this);
            if(UiKit.isMoss()){
                UiKit.mossCardFormat(card,2,item.id);
                card.setPadding(UiKit.dp(this,24),UiKit.dp(this,22),
                        UiKit.dp(this,24),UiKit.dp(this,23));
            }
            card.addView(UiKit.heading(this,item.title));
            card.addView(UiKit.label(this,format.format(new Date(item.dueAt))+
                (item.done?" · Erledigt":item.dueAt<System.currentTimeMillis()?
                " · Überfällig":" · Offen")+
                " · Ausgabe wie Testwecker"+
                (item.repeat==1?" · Täglich":item.repeat==2?" · Wöchentlich":""),14,UiKit.MUTED));
            // This reflects the last real device attempt, not an assumed
            // outcome from passing source-code/CI tests.
            String status=ReminderPlaybackStatus.summary(this,item.id,item.dueAt);
            if(!status.isEmpty())
                card.addView(UiKit.label(this,"Letzter Auslöseversuch: "+status,
                        13,UiKit.MUTED));
            Button edit=UiKit.button(this,"Erinnerung bearbeiten",false);
            edit.setOnClickListener(v->editor(item));
            UiKit.mossButtonGap(this,card,edit);
            card.addView(edit);
            if(!item.done){
                Button done=UiKit.button(this,"Erledigt",false);
                done.setOnClickListener(v->{
                    ReminderStore.complete(this,item.id);
                    ReminderScheduler.cancel(this,item.id);
                    ReminderNotice.clear(this,item.id);
                    ReminderWatchBridge.stop(this,item);
                    ReminderToneService.stop(this,item);
                    PhoneVibration.stopReminder(this,item.id,item.dueAt);
                    ReminderStore.Item next=ReminderStore.get(this,item.id);
                    if(next!=null&&!next.done){
                        try{ReminderScheduler.schedule(this,next.id);}
                        catch(RuntimeException failure){toast("Nächste Erinnerung nicht planbar");}
                    }
                    render();
                });
                UiKit.mossButtonGap(this,card,done);
            card.addView(done);
                Button later=UiKit.button(this,"In "+item.postponeMinutes+" Minuten erinnern",false);
                later.setOnClickListener(v->{
                    ReminderScheduler.cancel(this,item.id);
                    ReminderNotice.clear(this,item.id);
                    ReminderWatchBridge.stop(this,item);
                    ReminderToneService.stop(this,item);
                    PhoneVibration.stopReminder(this,item.id,item.dueAt);
                    ReminderStore.postpone(this,item.id,System.currentTimeMillis()+item.postponeMinutes*60_000L);
                    try{ReminderScheduler.schedule(this,item.id);}
                    catch(RuntimeException e){toast("Genaue Alarme fehlen: "+e.getMessage());}
                    render();
                });
                UiKit.mossButtonGap(this,card,later);
            card.addView(later);
            }
            Button delete=UiKit.button(this,"Erinnerung löschen",false);
            delete.setOnClickListener(v->new android.app.AlertDialog.Builder(this)
                .setTitle("Erinnerung löschen?")
                .setMessage(item.title)
                .setPositiveButton("Löschen",(d,w)->{
                    ReminderScheduler.cancel(this,item.id);
                    ReminderNotice.clear(this,item.id);
                    ReminderWatchBridge.stop(this,item);
                    ReminderToneService.stop(this,item);
                    PhoneVibration.stopReminder(this,item.id,item.dueAt);
                    ReminderStore.delete(this,item.id);
                    render();
                })
                .setNegativeButton("Abbrechen",null).show());
            UiKit.mossButtonGap(this,card,delete);
            card.addView(delete);
            UiKit.placeCard(this,list,card);
        }
    }
    private void editor(ReminderStore.Item existing){
        editingId=existing==null?-1:existing.id;
        Calendar when=Calendar.getInstance();
        when.add(Calendar.HOUR_OF_DAY,1);
        chosenAt=existing==null?when.getTimeInMillis():existing.dueAt;
        timeConfirmed=existing!=null && existing.dueAt>System.currentTimeMillis();
        LinearLayout form=UiKit.mainColumn(this);
        title=new EditText(this);
        title.setSingleLine(false);title.setMaxLines(3);
        title.setTextColor(UiKit.TEXT);title.setHintTextColor(UiKit.MUTED);
        title.setHint("Woran möchtest du erinnert werden?");
        if(existing!=null)title.setText(existing.title);
        form.addView(title);
        Button voice=UiKit.button(this,"🎙 Erinnerung einsprechen",false);
        voice.setOnClickListener(v->{
            Intent speech=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            speech.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            speech.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"de-DE");
            speech.putExtra(RecognizerIntent.EXTRA_PROMPT,
                    "Zum Beispiel: Morgen um 17 Uhr Pflanzen gießen");
            try{startActivityForResult(speech,VOICE);}
            catch(ActivityNotFoundException missing){toast("Keine Spracherkennung installiert");}
        });
        form.addView(voice);
        whenLabel=UiKit.label(this,"",17,UiKit.TEXT);
        form.addView(whenLabel);refreshWhen();
        Button date=UiKit.button(this,"Datum und Uhrzeit auswählen",false);
        date.setOnClickListener(v->chooseDate());
        form.addView(date);
        final AlarmProfile template=ReminderAlarmConfig.profile(this);
        String templateDescription="Ausgabe wie Testwecker: "
                +ToneCatalog.LABELS[template.tone]+" · "
                +template.watchPulses+" Watch-Impulse · "
                +template.watchIntervalSeconds+" s Abstand · "
                +(template.cascadeEnabled?"2-Stufen-Kaskade":"eine Stufe")
                +" · Auto-Stopp "+template.autoStopMinutes+" min.";
        form.addView(UiKit.label(this,templateDescription,14,UiKit.TEXT));
        AlarmProfile linked=ReminderAlarmConfig.linked(this);
        if(linked==null)
            form.addView(UiKit.label(this,
                    "WARNUNG: Gespeicherter Testwecker nicht verknüpft. "
                    +"Bis zur Korrektur wird ein Ersatzprofil abgespielt.",
                    14,UiKit.MUTED));
        else if(!"Testwecker".equals(linked.name))
            form.addView(UiKit.label(this,
                    "Mit zuvor gespeichertem Testwecker verknüpft: "+linked.name,
                    14,UiKit.MUTED));
        form.addView(UiKit.label(this,"Wiederholung",15,UiKit.TEXT));
        recurrence=new Spinner(this);
        recurrence.setAdapter(new ArrayAdapter<String>(this,
            android.R.layout.simple_spinner_dropdown_item,
            new String[]{"Einmalig","Täglich","Wöchentlich"}));
        recurrence.setSelection(existing==null?0:existing.repeat);
        form.addView(recurrence);
        form.addView(UiKit.label(this,"Später erinnern um",15,UiKit.TEXT));
        postpone=new Spinner(this);
        postpone.setAdapter(new ArrayAdapter<String>(this,
            android.R.layout.simple_spinner_dropdown_item,
            new String[]{"5 Minuten","10 Minuten","30 Minuten"}));
        postpone.setSelection(existing==null?1:existing.postponeMinutes==5?0:
                existing.postponeMinutes==30?2:1);
        form.addView(postpone);
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this)
            .setTitle(existing==null?"Neue Erinnerung":"Erinnerung bearbeiten")
            .setView(UiKit.scroll(this,form))
            .setPositiveButton("Speichern",null)
            .setNegativeButton("Abbrechen",null).create();
        dialog.setOnShowListener(d->dialog.getButton(
            android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                if(save())dialog.dismiss();
            }));
        dialog.show();
    }
    private void chooseDate(){
        Calendar c=Calendar.getInstance();c.setTimeInMillis(chosenAt);
        new DatePickerDialog(this,(picker,y,m,day)->{
            c.set(y,m,day);
            new TimePickerDialog(this,(time,h,min)->{
                c.set(Calendar.HOUR_OF_DAY,h);c.set(Calendar.MINUTE,min);
                c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);
                chosenAt=c.getTimeInMillis();timeConfirmed=true;refreshWhen();
            },c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE),true).show();
        },c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show();
    }
    private void refreshWhen(){if(whenLabel!=null)
        whenLabel.setText((timeConfirmed?"Fällig: ":"Bitte Termin bestätigen: ")+
                format.format(new Date(chosenAt)));}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=VOICE||result!=RESULT_OK||data==null||title==null)return;
        ArrayList<String> results=data.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS);
        if(results==null||results.isEmpty())return;
        ReminderVoiceParser.Parsed parsed=ReminderVoiceParser.parse(
                results.get(0),System.currentTimeMillis());
        title.setText(parsed.title);
        if(parsed.due>0){
            chosenAt=parsed.due;timeConfirmed=true;refreshWhen();
        }else{
            timeConfirmed=false;
            refreshWhen();
            toast("Datum/Uhrzeit nicht sicher erkannt – bitte auswählen");
        }
    }
    private boolean save(){
        try{
            if(!timeConfirmed){
                toast("Bitte Datum und Uhrzeit bestätigen.");
                return false;
            }
            if(!AlarmScheduler.canSchedule(this)){
                toast("Genaue Alarme fehlen – im Einrichtungsassistenten erlauben.");
                return false;
            }
            int minutes=new int[]{5,10,30}[postpone.getSelectedItemPosition()];
            ReminderStore.Item previous=editingId>0?ReminderStore.get(this,editingId):null;
            int id;
            if(editingId>0){
                if(previous==null)throw new IllegalStateException("Erinnerung nicht mehr vorhanden");
                id=previous.id;
                // Preserve legacy stored values without letting them change
                // the output: all ringing and Watch settings come from Testwecker.
                ReminderStore.update(this,id,title.getText().toString(),chosenAt,
                        previous.cascade,previous.watchIntensity,
                        previous.watchPulses,previous.watchIntervalSeconds,
                        recurrence.getSelectedItemPosition(),minutes,previous.phoneSound,
                        previous.tone);
            }else{
                AlarmProfile profile=ReminderAlarmConfig.profile(this);
                id=ReminderStore.create(this,title.getText().toString(),chosenAt,
                        profile.cascadeEnabled,profile.watchIntensity,
                        Math.max(1,profile.watchPulses),profile.watchIntervalSeconds,
                        recurrence.getSelectedItemPosition(),minutes,true,profile.tone);
            }
            try{
                if(previous!=null){
                    ReminderScheduler.cancel(this,id);
                    ReminderNotice.clear(this,id);
                    ReminderWatchBridge.stop(this,previous);
                    ReminderToneService.stop(this,previous);
                    PhoneVibration.stopReminder(this,previous.id,previous.dueAt);
                }
                ReminderScheduler.schedule(this,id);
            }catch(RuntimeException failure){
                if(previous!=null){
                    ReminderStore.restore(this,previous);
                    if(!previous.done && previous.dueAt>System.currentTimeMillis()){
                        try{ReminderScheduler.schedule(this,id);}
                        catch(RuntimeException restoreError){
                            AlarmRepository.diagnostic(this,
                                    "WARNUNG: Erinnerung nach fehlgeschlagener Bearbeitung nicht eingeplant");
                        }
                    }
                }else ReminderStore.abandon(this,id);
                throw failure;
            }
            editingId=-1;
            toast("Erinnerung gespeichert und eingeplant");render();
            return true;
        }catch(RuntimeException e){
            toast("Erinnerung nicht planbar: "+e.getMessage());
            return false;
        }
    }
    private void toast(String text){Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
}