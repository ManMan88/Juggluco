/*      This file is part of Juggluco, an Android app to receive and display         */
/*      glucose values from Freestyle Libre 2 and 3 sensors.                         */
/*                                                                                   */
/*      Juggluco is free software: you can redistribute it and/or modify             */
/*      it under the terms of the GNU General Public License as published            */
/*      by the Free Software Foundation, either version 3 of the License, or         */
/*      (at your option) any later version.                                          */
/*                                                                                   */
/*      Juggluco is distributed in the hope that it will be useful, but              */
/*      WITHOUT ANY WARRANTY; without even the implied warranty of                   */
/*      MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.                         */
/*      See the GNU General Public License for more details.                         */
/*                                                                                   */
/*      You should have received a copy of the GNU General Public License            */
/*      along with Juggluco. If not, see <https://www.gnu.org/licenses/>.            */

package tk.glucodata;

import android.content.Intent;
import android.media.RingtoneManager;
import android.os.Build;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import tk.glucodata.nums.item;
import tk.glucodata.nums.numio;
import tk.glucodata.settings.AppTheme;
import tk.glucodata.settings.Broadcasts;
import tk.glucodata.settings.LabelsClass;
import tk.glucodata.settings.LibreNumbers;
import tk.glucodata.settings.Settings;
import tk.glucodata.ui.EntryKind;
import tk.glucodata.ui.GlucoseText;
import tk.glucodata.ui.Readings;
import tk.glucodata.ui.Receivers;
import tk.glucodata.ui.SensorState;

import static tk.glucodata.MainActivity.REQUEST_BARCODE;

/** Everything that the screens in tk.glucodata.ui read from and change in the rest of the app. */
public class UiLink {
static final private String LOG_ID="UiLink";
public static final int STREAM=0,HISTORY=1,SCANS=2;

private UiLink() {}

/* ---------------------------------------------------------------- glucose */

public static boolean mmol() {
    return Natives.getunit()==1;
    }
public static Readings readings(int kind,long startsec,long endsec) {
    return Readings.decode(Natives.uiReadings(kind,Math.max(0L,startsec),endsec));
    }
/** Streamed readings, or the history of the sensor when nothing was streamed. */
public static Readings mainReadings(long startsec,long endsec) {
    final var stream=readings(STREAM,startsec,endsec);
    return stream.size()>0?stream:readings(HISTORY,startsec,endsec);
    }
public static SensorState sensor() {
    return SensorState.decode(Natives.uiSensor());
    }
public static strGlucose lastGlucose() {
    return Natives.lastglucose();
    }
public static float targetLow() {
    return GlucoseText.toMgdl(Natives.targetlow(),mmol());
    }
public static float targetHigh() {
    return GlucoseText.toMgdl(Natives.targethigh(),mmol());
    }

/* ---------------------------------------------------------------- entries */

public static final class Entry {
    public final int base,pos,label,meal;
    public final long time;
    public final float value;
    Entry(int base,int pos,item it) {
        this.base=base;
        this.pos=pos;
        time=it.time;
        value=it.value;
        label=it.label;
        meal=it.mealptr;
        }
    boolean same(item it) {
        return it!=null&&it.time==time&&it.value==value&&it.label==label&&it.mealptr==meal;
        }
    }
/** Entries between two moments in seconds, latest first. */
public static List<Entry> entries(long startsec,long endsec,int max) {
    final var all=new ArrayList<Entry>();
    for(int base=0;base<numio.numptrs.length;base++) {
        final long ptr=numio.numptrs[base];
        if(ptr==0L)
            continue;
        final int first=Natives.getfirstNum(ptr);
        int found=0;
        for(int pos=Natives.getlastNum(ptr)-1;pos>=first&&found<max;pos--) {
            final item it=Natives.getNumitem(ptr,pos);
            if(it==null||it.time>endsec)
                continue;
            if(it.time<startsec)
                break;
            all.add(new Entry(base,pos,it));
            ++found;
            }
        }
    all.sort((a,b)->Long.compare(b.time,a.time));
    return all.size()>max?new ArrayList<>(all.subList(0,max)):all;
    }
/** Changes when an entry is added or removed. */
public static long entriesMark() {
    long mark=0;
    for(long ptr:numio.numptrs)
        if(ptr!=0L)
            mark=mark*100003L+Natives.getlastNum(ptr);
    return mark*31L+Natives.getnumlasttime();
    }
public static List<String> labels() {
    final var labels=Natives.getLabels();
    if(!labels.isEmpty())
        labels.remove(labels.size()-1);
    return labels;
    }
public static EntryKind kind(int label,String name) {
    return EntryKind.of(name,label,Natives.getbloodvar(),Natives.getInsulinType(label),
        Math.max(sentAs(0,label),sentAs(1,label)),label==Natives.getmealvar());
    }
private static int sentAs(int service,int label) {
    final int kind=Natives.getlibrenumkind(service,label);
    return kind>=1&&kind<=3?kind:0;
    }
public static boolean entriesLocked() {
    return Natives.staticnum();
    }
/** Entries with a meal or an activity from Health Connect behind them need the older editor. */
public static boolean needsOldEditor(Entry entry) {
    return entry.meal!=0&&entry.label!=Natives.getbloodvar();
    }
public static boolean calibrates(int label) {
    return label==Natives.getbloodvar()&&Natives.getDoCalibrate();
    }
public static boolean mustExclude(long sec) {
    return Natives.shouldExclude(sec*1000L);
    }
private static final int HERE=1;
private static void changed(int base) {
    Applic.app.numdata.changedback(base);
    Applic.app.redraw();
    }
public static void addEntry(long sec,float value,int label,boolean exclude) {
    Natives.saveNum(numio.numptrs[HERE],sec,value,label,label==Natives.getbloodvar()&&exclude?1:0);
    changed(HERE);
    }
public static Entry findEntry(long sec,float value,int label) {
    for(var entry:entries(sec,sec,100))
        if(entry.label==label&&entry.value==value)
            return entry;
    return null;
    }
/** The current position of an entry, because positions move when others are added or removed. */
private static long hit(Entry entry) {
    final long ptr=numio.numptrs[entry.base];
    if(ptr==0L)
        return 0L;
    if(entry.pos<Natives.getlastNum(ptr)&&entry.same(Natives.getNumitem(ptr,entry.pos)))
        return Natives.mkhitptr(ptr,entry.pos);
    for(var now:entries(entry.time,entry.time,1000))
        if(now.base==entry.base&&now.label==entry.label&&now.value==entry.value&&now.meal==entry.meal)
            return Natives.mkhitptr(ptr,now.pos);
    return 0L;
    }
public static boolean changeEntry(Entry entry,long sec,float value,int label) {
    final long hit=hit(entry);
    if(hit==0L)
        return false;
    final boolean blood=label==Natives.getbloodvar()&&entry.label==label;
    Natives.hitchange(hit,sec,value,label,blood?entry.meal:0);
    Natives.freehitptr(hit);
    changed(entry.base);
    return true;
    }
public static boolean deleteEntry(Entry entry) {
    final long hit=hit(entry);
    if(hit==0L)
        return false;
    final int waslast=numio.getlastnum(entry.base);
    final int pos=Natives.hitremove(hit);
    final int last=numio.getlastnum(entry.base);
    Applic.app.numdata.deletelast(entry.base,last,waslast);
    if(pos<last)
        Applic.app.numdata.changedback(entry.base);
    Natives.freehitptr(hit);
    Applic.app.redraw();
    return true;
    }
public static void openOldEditor(MainActivity act,Entry entry) {
    act.curve.numberview.addnumberview(act,entry.base,entry.pos);
    }
public static void openMeal(MainActivity act) {
    final var numberview=act.curve.numberview;
    numberview.addnumberview(act);
    if(numberview.spinner!=null)
        numberview.spinner.setSelection(Natives.getmealvar());
    }

/* ---------------------------------------------------------------- alarms */

/** The kind of alarm that rings now, or -1. */
public static int ringing() {
    return Natives.getisalarm()?Notify.ringingalarm():-1;
    }
public static void stopAlarm() {
    Notify.stopalarm();
    }
public static void snooze(int kind,int minutes) {
    if(ExtraAlarms.isExtra(kind))
        ExtraAlarms.snooze(kind,minutes);
    else
        SuperGattCallback.snoozealarm(kind,minutes);
    Notify.stopalarm();
    }
public static boolean canSnooze(int kind) {
    return kind==AlarmKinds.FALLING||kind==AlarmKinds.RISING||AlarmKinds.silencedWith(kind).length>0;
    }

public static boolean alarmOn(int kind) {
    if(ExtraAlarms.isExtra(kind))
        return ExtraAlarms.on(kind);
    switch(kind) {
        case AlarmKinds.LOW: return Natives.hasalarmlow();
        case AlarmKinds.HIGH: return Natives.hasalarmhigh();
        case AlarmKinds.LOSS: return Natives.hasalarmloss();
        case AlarmKinds.VERY_LOW: return Natives.hasalarmverylow();
        case AlarmKinds.VERY_HIGH: return Natives.hasalarmveryhigh();
        case AlarmKinds.PRE_LOW: return Natives.hasalarmprelow();
        case AlarmKinds.PRE_HIGH: return Natives.hasalarmprehigh();
        default: return Natives.hasvaluealarm();
        }
    }
/** Level of a glucose alarm in the unit of the user. */
public static float alarmLevel(int kind) {
    switch(kind) {
        case AlarmKinds.LOW: return Natives.alarmlow();
        case AlarmKinds.HIGH: return Natives.alarmhigh();
        case AlarmKinds.VERY_LOW: return Natives.alarmverylow();
        case AlarmKinds.VERY_HIGH: return Natives.alarmveryhigh();
        case AlarmKinds.PRE_LOW: return Natives.alarmprelow();
        case AlarmKinds.PRE_HIGH: return Natives.alarmprehigh();
        default: return Float.NaN;
        }
    }
/** Changes one alarm and keeps the others as they are. */
public static void setAlarm(int kind,boolean on,float level) {
    if(ExtraAlarms.isExtra(kind)) {
        ExtraAlarms.setOn(kind,on);
        return;
        }
    if(kind<=AlarmKinds.LOSS) {
        Natives.setalarms(kind==AlarmKinds.LOW?level:Natives.alarmlow(),
            kind==AlarmKinds.HIGH?level:Natives.alarmhigh(),
            kind==AlarmKinds.LOW?on:Natives.hasalarmlow(),
            kind==AlarmKinds.HIGH?on:Natives.hasalarmhigh(),
            kind==AlarmKinds.AVAILABLE?on:Natives.hasvaluealarm(),
            kind==AlarmKinds.LOSS?on:Natives.hasalarmloss());
        }
    else {
        Natives.setAdvancedAlarms(kind==AlarmKinds.VERY_LOW?level:Natives.alarmverylow(),
            kind==AlarmKinds.VERY_HIGH?level:Natives.alarmveryhigh(),
            kind==AlarmKinds.VERY_LOW?on:Natives.hasalarmverylow(),
            kind==AlarmKinds.VERY_HIGH?on:Natives.hasalarmveryhigh(),
            kind==AlarmKinds.PRE_LOW?on:Natives.hasalarmprelow(),
            kind==AlarmKinds.PRE_HIGH?on:Natives.hasalarmprehigh(),
            kind==AlarmKinds.PRE_LOW?level:Natives.alarmprelow(),
            kind==AlarmKinds.PRE_HIGH?level:Natives.alarmprehigh());
        }
    }
/** Minutes an alarm stays quiet after it rang; for loss of signal the minutes without readings. */
public static int quietMinutes(int kind) {
    return ExtraAlarms.isExtra(kind)?ExtraAlarms.quietMinutes(kind):Natives.readalarmsuspension(kind);
    }
public static void setQuietMinutes(int kind,int minutes) {
    if(ExtraAlarms.isExtra(kind))
        ExtraAlarms.setQuietMinutes(kind,minutes);
    else if(kind==AlarmKinds.LOSS) {
        if(minutes!=Natives.readalarmsuspension(kind)) {
            Natives.writealarmsuspension(kind,(short)minutes);
            if(SuperGattCallback.glucosealarms!=null)
                SuperGattCallback.glucosealarms.setLossAlarm();
            }
        }
    else
        SuperGattCallback.writealarmsuspension(kind,(short)minutes);
    }
public static String ring(int kind) {
    final String uri=ExtraAlarms.isExtra(kind)?ExtraAlarms.ring(kind):Natives.readring(kind);
    return uri==null?"":uri;
    }
public static boolean sound(int kind) {
    return ExtraAlarms.isExtra(kind)?ExtraAlarms.sound(kind):Natives.alarmhassound(kind);
    }
public static boolean flash(int kind) {
    return ExtraAlarms.isExtra(kind)?ExtraAlarms.flash(kind):Natives.alarmhasflash(kind);
    }
public static boolean vibrate(int kind) {
    return ExtraAlarms.isExtra(kind)?ExtraAlarms.vibrate(kind):Natives.alarmhasvibration(kind);
    }
public static boolean disturb(int kind) {
    return ExtraAlarms.isExtra(kind)?ExtraAlarms.disturb(kind):Natives.getalarmdisturb(kind);
    }
public static int duration(int kind) {
    return ExtraAlarms.isExtra(kind)?ExtraAlarms.duration(kind):Natives.readalarmduration(kind);
    }
public static void setRing(int kind,String uri,boolean sound,boolean flash,boolean vibrate) {
    if(ExtraAlarms.isExtra(kind)) {
        ExtraAlarms.setRing(kind,uri==null?"":uri);
        ExtraAlarms.setSound(kind,sound);
        ExtraAlarms.setFlash(kind,flash);
        ExtraAlarms.setVibrate(kind,vibrate);
        return;
        }
    Natives.writering(kind,uri==null?"":uri,sound,flash,vibrate);
    }
public static void setSound(int kind,boolean val) {
    setRing(kind,ring(kind),val,flash(kind),vibrate(kind));
    }
public static void setFlash(int kind,boolean val) {
    setRing(kind,ring(kind),sound(kind),val,vibrate(kind));
    }
public static void setVibrate(int kind,boolean val) {
    setRing(kind,ring(kind),sound(kind),flash(kind),val);
    }
public static void setDisturb(int kind,boolean val) {
    if(ExtraAlarms.isExtra(kind))
        ExtraAlarms.setDisturb(kind,val);
    else
        Natives.setalarmdisturb(kind,val);
    }
public static void setDuration(int kind,int seconds) {
    if(ExtraAlarms.isExtra(kind))
        ExtraAlarms.setDuration(kind,seconds);
    else
        Natives.writealarmduration(kind,seconds);
    }
public static boolean hasFlash(MainActivity act) {
    return Flash.hasFlash(act);
    }
public static String ringName(MainActivity act,int kind) {
    final String uri=ring(kind);
    if(uri.isEmpty())
        return act.getString(R.string.ui_juggluco_sound);
    try {
        return Notify.mkrings(uri,kind).getTitle(act);
        }
    catch(Throwable th) {
        Log.stack(LOG_ID,"ringName",th);
        return "";
        }
    }
public static void testAlarm(int kind,int seconds) {
    try {
        Notify.playring(Notify.mkrings(ring(kind),kind),seconds,sound(kind),flash(kind),vibrate(kind),disturb(kind),kind);
        }
    catch(Throwable th) {
        Log.stack(LOG_ID,"testAlarm",th);
        }
    }
static private class PickedRing extends RingTones {
    final private Runnable saved;
    PickedRing(int kind,Runnable saved) {
        super(ExtraAlarms.isExtra(kind)?AlarmKinds.LOW:kind);
        this.kind=kind;
        this.saved=saved;
        }
    @Override void setringer(int kind,String uri) {
        if(kind!=this.kind)
            return;
        setRing(kind,uri,true,flash(kind),vibrate(kind));
        saved.run();
        }
    }
public static void pickRing(MainActivity act,int kind,Runnable saved) {
    new PickedRing(kind,saved);
    final var intent=new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
    intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE,RingtoneManager.TYPE_ALL);
    intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT,false);
    intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT,false);
    try {
        act.startActivityForResult(Intent.createChooser(intent,null),MainActivity.REQUEST_RINGTONE|kind);
        }
    catch(Throwable th) {
        Applic.argToaster(act,R.string.no_ringtone_picker_found,Toast.LENGTH_LONG);
        }
    }
/** Reminders and changes of profile use the same system alarm. */
public static void scheduleChanged() {
    NumAlarm.handlealarm(Applic.app);
    }

/* ---------------------------------------------------------------- sensor */

public static String sensorName() {
    final String used=Natives.getUsedSensorName();
    final String name=used!=null?used:Natives.lastsensorname();
    return name!=null&&name.startsWith("XX")?name.substring(2):name;
    }
public static boolean canReconnect() {
    return SensorBluetooth.mygatts()!=null;
    }
public static void reconnect() {
    SensorBluetooth.reconnectall();
    }
public static void openConnection(MainActivity act) {
    bluediag.start(act);
    }
private static SuperGattCallback gatt() {
    final var gatts=SensorBluetooth.mygatts();
    if(gatts==null)
        return null;
    if(gatts.size()==1)
        return gatts.get(0);
    final String name=Natives.getUsedSensorName();
    for(var el:gatts)
        if(el.SerialNumber!=null&&el.SerialNumber.equals(name))
            return el;
    return null;
    }
/** Name of the sensor that finishSensor() ends, or null when this phone does not hold one. */
public static String sensorToFinish() {
    final var gatt=gatt();
    return gatt==null?null:gatt.SerialNumber;
    }
public static void finishSensor(MainActivity act,String name) {
    final var gatt=gatt();
    if(gatt==null||!name.equals(gatt.SerialNumber))
        return;
    gatt.finishSensor();
    SensorBluetooth.sensorEnded(name);
    act.requestRender();
    }
public static boolean hasCamera() {
    return BuildConfig.SiBionics==1;
    }
public static void scanCode(MainActivity act) {
    PhotoScan.scan(act,REQUEST_BARCODE);
    }

/* ---------------------------------------------------------------- other apps */

public static List<String> listening() {
    return Broadcasts.actionListeners(SendLikexDrip.ACTION);
    }
public static boolean sendsTo(Receivers.App app) {
    return Receivers.any(Natives.xdripRecepters(),app);
    }
/** Returns false when the app is not installed or does not listen. */
public static boolean sendTo(Receivers.App app,boolean on) {
    final var selected=Natives.xdripRecepters();
    final var changed=on?Receivers.with(selected,listening(),app):Receivers.without(selected,app);
    if(changed==null)
        return false;
    Natives.setxdripRecepters(changed);
    SendLikexDrip.setreceivers();
    return true;
    }
public static void chooseReceivers(MainActivity act) {
    final boolean[] busy={true};
    Broadcasts.setxdripreceivers(act,stand(act),new CheckDirectionBox(act),busy);
    }
public static boolean hasHealthConnect() {
    return Build.VERSION.SDK_INT>=28;
    }
public static void setHealthConnect(MainActivity act,boolean on) {
    if(Build.VERSION.SDK_INT<28)
        return;
    Natives.sethealthConnect(on);
    if(on) {
        MainActivity.tryHealth=5;
        HealthConnection.Companion.init(act);
        }
    else {
        MainActivity.tryHealth=0;
        HealthConnection.Companion.stop();
        }
    }
/** Sending entries needs to know what each label means, so this can open that screen first. */
public static void setSendTreatments(MainActivity act,boolean on) {
    if(!on||Natives.canSendNumbers(1)) {
        Natives.setpostTreatments(on);
        return;
        }
    chooseMeaning(act);
    }
public static void chooseMeaning(MainActivity act) {
    final var box=new CheckDirectionBox(act);
    box.setText(R.string.sendamounts);
    box.setChecked(Natives.getpostTreatments());
    box.setOnCheckedChangeListener((view,checked)->Natives.setpostTreatments(checked));
    LibreNumbers.mklayout(act,1,box,new int[]{1},stand(act));
    }

/* ---------------------------------------------------------------- phone */

public static void saveVoice(MainActivity act,boolean active,float speed,int seconds) {
    final float pitch=Natives.getVoicePitch();
    Natives.saveVoice(speed<=0f?1f:speed,pitch<=0f?1f:pitch,seconds,Natives.getVoiceTalker(),active);
    Talker.getvalues();
    voiceChanged(act);
    }
public static void voiceChanged(MainActivity act) {
    if(Talker.shouldtalk())
        SuperGattCallback.newtalker(act);
    else
        SuperGattCallback.endtalk();
    }
public static void setFloatTime(MainActivity act,boolean on) {
    Floating.showtime=on;
    Natives.setfloattime(on);
    refreshFloat(act);
    }
public static void refreshFloat(MainActivity act) {
    if(Natives.getfloatglucose())
        Floating.rewritefloating(act);
    }
public static int floatSize() {
    final int size=Natives.getfloatingFontsize();
    return size<5||size>MainActivity.screenheight*0.8?(int)Notify.glucosesize:size;
    }

/** Gives the older screens a theme that fits. Returns true when the activity has to be made again. */
public static boolean matchTheme(boolean dark) {
    final var themes=AppTheme.values();
    final int now=Natives.getTheme();
    if(now>=0&&now<themes.length&&themes[now].isDark()==dark)
        return false;
    Natives.setTheme((dark?AppTheme.DEEP_TEAL:AppTheme.LIGHT).ordinal());
    return true;
    }

/** The file name and the status text of an export; type is the number used by Natives.exportdata. */
public static void export(MainActivity act,int type,String name,float days,TextView status) {
    Natives.settonow();
    act.curve.dialogs.exportlabel=status;
    final boolean calibrated=Natives.getDoCalibrate();
    switch(type) {
        case 4: Dialogs.algexporter(act,type,name,".html",days);break;
        case 5: Dialogs.algexporter(act,type|(calibrated?8:0),name,".csv",days);break;
        case 6: Dialogs.exporter(act,type,name,days);break;
        default: Dialogs.exporter(act,type|(calibrated?8:0),name,days);
        }
    }

/* ---------------------------------------------------------------- older screens */

/** Stands in for the parent that the older screens hide or disable while they are open. */
private static View stand(MainActivity act) {
    return new FrameLayout(act);
    }
public static boolean oldScreenOpen() {
    return MainActivity.onbacknr()>0;
    }
/** The graph shows the result of a scan or an error that has to be closed first. */
public static boolean graphHasMessage(MainActivity act) {
    return act.curve!=null&&(act.curve.render.stepresult&GlucoseCurve.STEPBACK)!=0;
    }
public static void openAlarms(MainActivity act) {
    Settings.alarmsettings(act,stand(act));
    }
public static void openSchedule(MainActivity act) {
    Settings.scheduleProfiles(act,stand(act));
    }
public static void openSettings(MainActivity act) {
    Settings.set(act);
    }
public static void openLabels(MainActivity act) {
    new LabelsClass(act).mklabellayout(stand(act));
    }
public static void openWatch(MainActivity act) {
    Watch.show(act);
    }
public static void openMeters(MainActivity act) {
    MeterList.show(act,stand(act));
    }
public static void openMirror(MainActivity act) {
    new Backup().realmkbackupview(act,false);
    }
public static void openLibreview(MainActivity act) {
    Libreview.config(act,stand(act),new CheckDirectionBox(act),new boolean[]{true});
    }
public static void openUploader(MainActivity act) {
    NightPost.config(act,stand(act));
    }
public static void openWebServer(MainActivity act) {
    Nightscout.show(act,stand(act));
    }
public static void openFloating(MainActivity act) {
    FloatingConfig.show(act,stand(act));
    }
public static void openTalk(MainActivity act) {
    Talker.config(act);
    }
public static void openInsulinTypes(MainActivity act) {
    IOB.mkview(act);
    }
public static void openChat(MainActivity act) {
    JugglucoChat.show(act);
    }
public static void openAbout(MainActivity act) {
    GlucoseCurve.doabout(act);
    }
public static void openGuide(MainActivity act) {
    help.help(R.string.introhelp,act);
    }
}
