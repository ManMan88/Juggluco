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

import android.media.Ringtone;

import tk.glucodata.ui.ExtraRules;
import tk.glucodata.ui.GlucoseText;

/**
 * Alarms for glucose that changes fast and for a sensor that is about to end. They are off until the user turns them on,
 * and never replace one of the other alarms. Each profile has its own settings.
 */
public class ExtraAlarms {
static final private String LOG_ID="ExtraAlarms";
static private final int NR=3,FIRST=AlarmKinds.FALLING;
static private final long[] quietUntil=new long[NR];

public static boolean isExtra(int kind) {
    return AlarmKinds.isExtra(kind);
    }
static private String key(int kind,String name) {
    return "alarm."+Natives.getProfile()+"."+kind+"."+name;
    }
static private boolean flag(int kind,String name,boolean def) {
    return NewUi.prefs().getBoolean(key(kind,name),def);
    }
static private void setFlag(int kind,String name,boolean val) {
    NewUi.prefs().edit().putBoolean(key(kind,name),val).apply();
    }
static private int number(int kind,String name,int def) {
    return NewUi.prefs().getInt(key(kind,name),def);
    }
static private void setNumber(int kind,String name,int val) {
    NewUi.prefs().edit().putInt(key(kind,name),val).apply();
    }
public static boolean on(int kind) { return flag(kind,"on",false); }
public static void setOn(int kind,boolean val) { setFlag(kind,"on",val); }
/** Change in mg/dL per five minutes, or hours before the end of a sensor. */
public static int level(int kind) { return number(kind,"level",kind==AlarmKinds.SENSOR_ENDS?24:10); }
public static void setLevel(int kind,int val) { setNumber(kind,"level",val); }
public static int quietMinutes(int kind) { return number(kind,"quiet",20); }
public static void setQuietMinutes(int kind,int val) { setNumber(kind,"quiet",val); }
public static int duration(int kind) { return number(kind,"duration",60); }
public static void setDuration(int kind,int val) { setNumber(kind,"duration",val); }
public static boolean sound(int kind) { return flag(kind,"sound",true); }
public static void setSound(int kind,boolean val) { setFlag(kind,"sound",val); }
public static boolean flash(int kind) { return flag(kind,"flash",false); }
public static void setFlash(int kind,boolean val) { setFlag(kind,"flash",val); }
public static boolean vibrate(int kind) { return flag(kind,"vibrate",true); }
public static void setVibrate(int kind,boolean val) { setFlag(kind,"vibrate",val); }
public static boolean disturb(int kind) { return flag(kind,"disturb",false); }
public static void setDisturb(int kind,boolean val) { setFlag(kind,"disturb",val); }
public static String ring(int kind) { return NewUi.prefs().getString(key(kind,"ring"),""); }
public static void setRing(int kind,String uri) { NewUi.prefs().edit().putString(key(kind,"ring"),uri).apply(); }

static void snooze(int kind,int minutes) {
    quietUntil[kind-FIRST]=System.currentTimeMillis()/1000L+minutes*60L;
    }

/** Called for each new reading, after everything else is done with it. */
static void reading(notGlucose glucose,float gl,float rate,int alarm,long sec) {
    // An odd number is an alarm for low glucose.
    final boolean otherRang=(alarm&8)!=0,low=(alarm&1)!=0;
    final int ringing=Notify.ringingalarm();
    if(ringing==AlarmKinds.FALLING&&ExtraRules.fallIsOver(rate,level(ringing))||ringing==AlarmKinds.RISING&&ExtraRules.riseIsOver(rate,level(ringing)))
        Notify.stopalarm();
    if(!otherRang&&Natives.getisalarm())
        return;
    for(int kind:new int[]{AlarmKinds.FALLING,AlarmKinds.RISING}) {
        final int i=kind-FIRST;
        if(otherRang) {
            if(ExtraRules.quietAfter(kind==AlarmKinds.FALLING,low))
                quietUntil[i]=Math.max(quietUntil[i],sec+quietMinutes(kind)*60L);
            }
        else if(on(kind)&&(kind==AlarmKinds.FALLING?ExtraRules.fallsFast(rate,level(kind),sec,quietUntil[i])
                :ExtraRules.risesFast(rate,level(kind),sec,quietUntil[i]))) {
            quietUntil[i]=sec+quietMinutes(kind)*60L;
            ring(kind,glucose,gl);
            return;
            }
        }
    if(otherRang||!on(AlarmKinds.SENSOR_ENDS))
        return;
    final var sensor=UiLink.sensor();
    if(ExtraRules.sensorEnds(sensor,System.currentTimeMillis()/1000L,level(AlarmKinds.SENSOR_ENDS),NewUi.prefs().getLong("warnedSensor",0L))) {
        NewUi.prefs().edit().putLong("warnedSensor",sensor.start).apply();
        ring(AlarmKinds.SENSOR_ENDS,glucose,gl);
        Notify.onenot.sensorendsnotification(sensor.end*1000L);
        }
    }

static private void ring(int kind,notGlucose glucose,float gl) {
    final String message=GlucoseText.inUnit(gl,Applic.unit==1)+" "+GlucoseText.unit(Applic.unit==1)+". "+Notify.alarmtext(kind);
    Notify.onenot.extraalarm(kind,gl,message,glucose,ringtone(kind),duration(kind),sound(kind),flash(kind),vibrate(kind),disturb(kind));
    }
static Ringtone ringtone(int kind) {
    return Notify.mkrings(ring(kind),kind);
    }
}
