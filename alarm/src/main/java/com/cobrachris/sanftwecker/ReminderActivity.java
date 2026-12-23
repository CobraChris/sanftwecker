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
    private Spinner postpone;
    private Button repeatButton;
    private int repeatValue;
    private boolean archiveExpanded;
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener changes=(prefs,key)->uiHandler.post(this::render);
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
        
        watchVersionLabel=UiKit.label(this,"Galaxy Watch: Version wird geprüft",13,UiKit.MUTED);
        root.addView(watchVersionLabel);
        list=UiKit.column(this);
        root.addView(list);
        root.setPadding(root.getPaddingLeft(),root.getPaddingTop(),root.getPaddingRight(),
                root.getPaddingBottom()+UiKit.dp(this,72));
        android.widget.FrameLayout page=new android.widget.FrameLayout(this);
        page.addView(UiKit.scroll(this,root));
        Button newButton=UiKit.button(this,"+",true);
        newButton.setTextSize(26);
        newButton.setContentDescription("Neue Erinnerung");
        android.widget.FrameLayout.LayoutParams fab=new android.widget.FrameLayout.LayoutParams(
                UiKit.dp(this,56),UiKit.dp(this,56),android.view.Gravity.BOTTOM|android.view.Gravity.END);
        fab.setMargins(0,0,UiKit.dp(this,16),UiKit.dp(this,16));
        page.addView(newButton,fab);
        newButton.setOnClickListener(v->editor(null));
        setContentView(ClockTabs.pin(this,root,page));
        render();
    }
    @Override protected void onResume(){
        super.onResume();
        ReminderStore.prefs(this).registerOnSharedPreferenceChangeListener(changes);
        ReminderScheduler.restoreSeries(this);
        if(list!=null)render();
        renderWatchVersion();
        requestWatchVersion();
        WearPhoneListener.retryQueued(this);
    }
    @Override protected void onPause(){
        ReminderStore.prefs(this).unregisterOnSharedPreferenceChangeListener(changes);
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
                phone>0&&code==phone?" – gleiche Version":" – Version geprüft"));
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
        if(list==null)return;
        list.removeAllViews();
        java.util.List<ReminderStore.Item> items=ReminderStore.all(this);
        java.util.List<ReminderStore.Completion> history=ReminderStore.history(this);
        int open=0,archived=history.size();
        for(ReminderStore.Item item:items){if(item.done)archived++;else open++;}
        list.addView(UiKit.label(this,"Offen ("+open+")",16,UiKit.TEXT));
        if(open==0)list.addView(UiKit.label(this,"Keine offenen Erinnerungen",14,UiKit.MUTED));
        long now=System.currentTimeMillis();
        int lastGroup=-1;
        Calendar tomorrow=Calendar.getInstance();
        tomorrow.add(Calendar.DAY_OF_YEAR,1);
        tomorrow.set(Calendar.HOUR_OF_DAY,0);tomorrow.set(Calendar.MINUTE,0);
        tomorrow.set(Calendar.SECOND,0);tomorrow.set(Calendar.MILLISECOND,0);
        for(ReminderStore.Item item:items){
            if(item.done)continue;
            int group=item.dueAt<now?0:item.dueAt<tomorrow.getTimeInMillis()?1:2;
            if(group!=lastGroup){
                list.addView(UiKit.label(this,new String[]{"Überfällig","Heute","Bevorstehend"}[group],13,UiKit.MUTED));
                lastGroup=group;
            }
            renderCard(item,now);
        }
        Button archive=UiKit.button(this,(archiveExpanded?"▾":"▸")+" Erledigt ("+archived+")",false);
        archive.setOnClickListener(v->{archiveExpanded=!archiveExpanded;render();});
        list.addView(archive);
        if(archiveExpanded){
            for(int i=items.size()-1;i>=0;i--)
                if(items.get(i).done)renderCard(items.get(i),now);
            for(ReminderStore.Completion completion:history){
                LinearLayout card=UiKit.card(this);
                card.setPadding(UiKit.dp(this,20),UiKit.dp(this,10),UiKit.dp(this,20),UiKit.dp(this,12));
                LinearLayout line=UiKit.row(this);
                TextView text=UiKit.label(this,completion.title+"\n"+format.format(new Date(completion.dueAt))+" · Erledigt",14,UiKit.TEXT);
                line.addView(text,new LinearLayout.LayoutParams(0,-2,1));
                TextView remove=UiKit.action(this,"⋮");
                remove.setContentDescription("Archivierten Termin löschen");
                remove.setOnClickListener(v->new android.app.AlertDialog.Builder(this)
                    .setTitle("Archivierten Termin löschen?")
                    .setPositiveButton("Löschen",(d,i)->{ReminderStore.removeHistory(this,completion);render();})
                    .setNegativeButton("Abbrechen",null).show());
                line.addView(remove);card.addView(line);UiKit.placeCard(this,list,card);
            }
        }
    }
    private void renderCard(ReminderStore.Item item,long now){
        LinearLayout card=UiKit.card(this);
        if(UiKit.isMoss())UiKit.mossCardFormat(card,2,item.id);
        card.setPadding(UiKit.dp(this,20),UiKit.dp(this,10),UiKit.dp(this,20),UiKit.dp(this,12));
        LinearLayout header=UiKit.row(this);
        TextView name=UiKit.heading(this,item.title);
        name.setTextSize(17);name.setMinHeight(UiKit.dp(this,48));
        name.setOnClickListener(v->editor(item));
        name.setContentDescription(item.title+", bearbeiten");
        header.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        TextView menu=UiKit.action(this,"⋮");
        menu.setContentDescription("Optionen für "+item.title);
        menu.setOnClickListener(v->{
            android.widget.PopupMenu popup=new android.widget.PopupMenu(this,menu);
            popup.getMenu().add("Bearbeiten").setOnMenuItemClickListener(i->{editor(item);return true;});
            popup.getMenu().add("Auslösedetails").setOnMenuItemClickListener(i->{
                String status=ReminderPlaybackStatus.summary(this,item.id,item.dueAt);
                new android.app.AlertDialog.Builder(this).setTitle(item.title)
                    .setMessage("Ausgabe wie Testwecker\nLetzter Auslöseversuch: "+
                        (status.isEmpty()?"Noch nicht erfasst":status))
                    .setPositiveButton("Schließen",null).show();
                return true;
            });
            if(!item.done)popup.getMenu().add("Später erinnern …").setOnMenuItemClickListener(i->{chooseDelay(item);return true;});
            popup.getMenu().add("Löschen").setOnMenuItemClickListener(i->{delete(item);return true;});
            popup.show();
        });
        header.addView(menu);
        card.addView(header);
        card.addView(UiKit.label(this,(!item.done&&item.repeat!=0&&item.dueAt<now?"Offen seit: ":"")+format.format(new Date(item.dueAt))+
                (item.done?" · Erledigt":item.dueAt<now?" · Überfällig":"")+
                (item.repeat==0?"":" · "+ReminderRepeat.label(item.repeat)),14,
                !item.done&&item.dueAt<now?0xffe6b487:UiKit.MUTED));
        if(!item.done&&item.repeat!=0&&item.nextSeriesAt>0){
            long next=item.dueAt>now?Math.min(item.dueAt,item.nextSeriesAt):item.nextSeriesAt;
            card.addView(UiKit.label(this,"Nächster Alarm: "+format.format(new Date(next)),14,UiKit.TEXT));
        }
        if(!item.done){
            LinearLayout actions=UiKit.row(this);
            Button done=UiKit.button(this,"Erledigt",true);
            done.setTextSize(14);
            done.setOnClickListener(v->dispatch(item,ReminderScheduler.DONE,0));
            Button later=UiKit.button(this,"+ "+item.postponeMinutes+" Min.",false);
            later.setTextSize(14);
            later.setOnClickListener(v->dispatch(item,ReminderScheduler.LATER,0));
            later.setOnLongClickListener(v->{chooseDelay(item);return true;});
            LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,-2,1);
            left.rightMargin=UiKit.dp(this,6);
            actions.addView(done,left);
            actions.addView(later,new LinearLayout.LayoutParams(0,-2,1));
            card.addView(actions);
        }
        UiKit.placeCard(this,list,card);
    }
    private void chooseDelay(ReminderStore.Item item){
        new android.app.AlertDialog.Builder(this).setTitle("Erneut erinnern")
            .setItems(new String[]{"5 Minuten","10 Minuten","30 Minuten","60 Minuten","Morgen"},
                (d,i)->dispatch(item,ReminderScheduler.CHOICE,new int[]{5,10,30,60,-1}[i])).show();
    }
    private void dispatch(ReminderStore.Item item,String action,int delay){
        if((ReminderScheduler.CHOICE.equals(action)||ReminderScheduler.LATER.equals(action))&&!AlarmScheduler.canSchedule(this)){
            toast("Genaue Alarme fehlen – im Einrichtungsassistenten erlauben.");return;
        }
        new ReminderReceiver().onReceive(this,new Intent(this,ReminderReceiver.class).setAction(action)
                .putExtra(ReminderScheduler.ID,item.id).putExtra(ReminderScheduler.DUE,item.dueAt)
                .putExtra(ReminderScheduler.DELAY,delay));
        render();
    }
    private void delete(ReminderStore.Item item){
        new android.app.AlertDialog.Builder(this).setTitle("Erinnerung löschen?")
            .setMessage(item.title).setPositiveButton("Löschen",(d,w)->{
                ReminderStore.Item current=ReminderStore.get(this,item.id);
                if(current==null||current.dueAt!=item.dueAt){render();return;}
                ReminderScheduler.cancel(this,item.id);
                ReminderNotice.clear(this,item.id);
                ReminderWatchBridge.stop(this,item);
                ReminderToneService.stop(this,item);
                PhoneVibration.stopReminder(this,item.id,item.dueAt);
                ReminderStore.delete(this,item.id);render();
            }).setNegativeButton("Abbrechen",null).show();
    }
    private void chooseRepeat(){
        new android.app.AlertDialog.Builder(this).setTitle("Wiederholung")
            .setItems(new String[]{"Einmalig","Täglich","Wöchentlich","Wochentage auswählen","Alle … Tage"},
                (d,i)->{
                    if(i<3){repeatValue=i;refreshRepeat();}
                    else if(i==3){
                        boolean[] checked=new boolean[7];
                        for(int j=0;j<7;j++)checked[j]=repeatValue>=129&&repeatValue<=255&&
                                ((repeatValue-128)&(1<<j))!=0;
                        new android.app.AlertDialog.Builder(this).setTitle("Wochentage")
                            .setMultiChoiceItems(new String[]{"Montag","Dienstag","Mittwoch","Donnerstag","Freitag","Samstag","Sonntag"},
                                checked,(dialog,which,on)->checked[which]=on)
                            .setPositiveButton("Übernehmen",(dialog,which)->{
                                int mask=0;for(int j=0;j<7;j++)if(checked[j])mask|=1<<j;
                                if(mask==0){toast("Mindestens einen Wochentag auswählen.");return;}
                                repeatValue=ReminderRepeat.weekdays(mask);refreshRepeat();
                            }).setNegativeButton("Abbrechen",null).show();
                    }else{
                        String[] intervals=new String[29];
                        for(int j=0;j<29;j++)intervals[j]="Alle "+(j+2)+" Tage";
                        new android.app.AlertDialog.Builder(this).setTitle("Intervall")
                            .setItems(intervals,(dialog,which)->{
                                repeatValue=ReminderRepeat.interval(which+2);refreshRepeat();
                            }).setNegativeButton("Abbrechen",null).show();
                    }
                }).show();
    }
    private void refreshRepeat(){repeatButton.setText(ReminderRepeat.label(repeatValue));refreshWhen();}
    private void editor(ReminderStore.Item existing){
        editingId=existing==null?-1:existing.id;
        Calendar when=Calendar.getInstance();
        when.add(Calendar.HOUR_OF_DAY,1);
        chosenAt=existing==null?when.getTimeInMillis():existing.repeat!=0?existing.anchorAt:existing.dueAt;
        timeConfirmed=existing!=null && (existing.repeat!=0 || existing.dueAt>System.currentTimeMillis());
        repeatValue=existing==null?0:existing.repeat;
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
        repeatButton=UiKit.button(this,ReminderRepeat.label(repeatValue),false);
        repeatButton.setOnClickListener(v->chooseRepeat());
        form.addView(repeatButton);
        form.addView(UiKit.label(this,"Standard für später erinnern",15,UiKit.TEXT));
        postpone=new Spinner(this);
        postpone.setAdapter(new ArrayAdapter<String>(this,
            android.R.layout.simple_spinner_dropdown_item,
            new String[]{"5 Minuten","10 Minuten","30 Minuten","60 Minuten"}));
        postpone.setSelection(existing==null?1:existing.postponeMinutes==5?0:
                existing.postponeMinutes==30?2:existing.postponeMinutes==60?3:1);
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
    private void refreshWhen(){
        if(whenLabel==null)return;
        long preview=chosenAt;
        if(timeConfirmed&&repeatValue!=0)
            preview=ReminderRepeat.first(chosenAt,System.currentTimeMillis(),repeatValue);
        whenLabel.setText((!timeConfirmed?"Bitte Termin bestätigen: ":
                preview!=chosenAt?"Nächster Termin: ":"Fällig: ")+format.format(new Date(preview)));
    }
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
            long firstDue=ReminderRepeat.first(chosenAt,System.currentTimeMillis(),repeatValue);
            int minutes=new int[]{5,10,30,60}[postpone.getSelectedItemPosition()];
            ReminderStore.Item previous=editingId>0?ReminderStore.get(this,editingId):null;
            int id;
            if(editingId>0){
                if(previous==null)throw new IllegalStateException("Erinnerung nicht mehr vorhanden");
                id=previous.id;
                // Preserve legacy stored values without letting them change
                // the output: all ringing and Watch settings come from Testwecker.
                ReminderStore.update(this,id,title.getText().toString(),firstDue,
                        previous.cascade,previous.watchIntensity,
                        previous.watchPulses,previous.watchIntervalSeconds,
                        repeatValue,minutes,previous.phoneSound,
                        previous.tone);
            }else{
                AlarmProfile profile=ReminderAlarmConfig.profile(this);
                id=ReminderStore.create(this,title.getText().toString(),firstDue,
                        profile.cascadeEnabled,profile.watchIntensity,
                        Math.max(1,profile.watchPulses),profile.watchIntervalSeconds,
                        repeatValue,minutes,true,profile.tone);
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
                    if(!previous.done){
                        try{ReminderScheduler.scheduleSeries(this,id);
                            if(previous.dueAt>System.currentTimeMillis())ReminderScheduler.schedule(this,id);}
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
