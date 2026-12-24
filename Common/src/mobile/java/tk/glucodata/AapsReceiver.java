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

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import tk.glucodata.ui.AapsBoard;
import tk.glucodata.ui.AapsEntry;

/**
 * Receives the doses, the carbs and the insulin and carbs on board that AAPS sends to other apps.
 * They are only shown. They are kept apart from the entries of the user, so that they are never uploaded, exported,
 * sent back to AAPS or used for an alarm or a calculation. Any app can send such a message, which is one more reason.
 */
public class AapsReceiver extends BroadcastReceiver {
static final private String LOG_ID="AapsReceiver";
static final String STATUS="info.nightscout.androidaps.status";
/** AAPS sends treatments with the action that is named after food. */
static final String TREATMENTS="info.nightscout.client.NEW_FOOD",NEW_TREATMENT="info.nightscout.client.NEW_TREATMENT";
static final private long KEEP_DAYS=400;
static private volatile AapsBoard board=null;
static private volatile long changes=0L;
static private Store store=null;

/** AAPS only sends to apps that listen, so the receiver is off until the user asks for it. */
public static boolean isOn() {
    return NewUi.prefs().getBoolean("aaps",false);
    }
public static void setOn(boolean on) {
    NewUi.prefs().edit().putBoolean("aaps",on).apply();
    Applic.app.getPackageManager().setComponentEnabledSetting(new ComponentName(Applic.app,AapsReceiver.class),
        on?PackageManager.COMPONENT_ENABLED_STATE_ENABLED:PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP);
    if(!on) {
        board=null;
        NewUi.prefs().edit().remove("aapsBoard").apply();
        }
    ++changes;
    }

@Override
public void onReceive(Context context,Intent intent) {
    if(!isOn()||intent==null||intent.getAction()==null)
        return;
    try {
        switch(intent.getAction()) {
            case STATUS: status(intent);break;
            case TREATMENTS:
            case NEW_TREATMENT: {
                final String json=intent.getStringExtra("treatments");
                if(json==null)
                    return;
                final var result=goAsync();
                Applic.scheduler.execute(()-> {
                    try {
                        save(AapsEntry.read(json));
                        }
                    catch(Throwable th) {
                        Log.stack(LOG_ID,"treatments",th);
                        }
                    finally {
                        result.finish();
                        }
                    });
                };break;
            }
        }
    catch(Throwable th) {
        Log.stack(LOG_ID,"onReceive",th);
        }
    }

static private void status(Intent intent) {
    final var now=System.currentTimeMillis();
    final var next=AapsBoard.of(intent.getDoubleExtra("iob",Double.NaN),intent.getDoubleExtra("cob",-1),now);
    if(next==null)
        return;
    board=next;
    // The app can be started again between two messages.
    NewUi.prefs().edit().putString("aapsBoard",next.iob+" "+next.cob+" "+next.received).apply();
    ++changes;
    }

/** The last numbers of AAPS, fresh or not, or null when there are none. */
public static AapsBoard board() {
    if(!isOn())
        return null;
    if(board==null) {
        final String saved=NewUi.prefs().getString("aapsBoard",null);
        if(saved!=null) {
            try {
                final String[] parts=saved.split(" ");
                board=new AapsBoard(Double.parseDouble(parts[0]),Double.parseDouble(parts[1]),Long.parseLong(parts[2]));
                }
            catch(RuntimeException e) {
                Log.stack(LOG_ID,"board",e);
                }
            }
        }
    return board;
    }
/** Changes when something arrived. */
public static long mark() {
    return changes;
    }

/* ---------------------------------------------------------------- doses and carbs */

static private class Store extends SQLiteOpenHelper {
    Store(Context context) {
        super(context,"aaps.db",null,1);
        }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE entry (id TEXT PRIMARY KEY, time INTEGER, amount REAL, insulin INTEGER, automatic INTEGER, unconfirmed TEXT)");
        db.execSQL("CREATE INDEX entrytime ON entry (time)");
        }
    @Override public void onUpgrade(SQLiteDatabase db,int from,int to) { }
    }
static private synchronized SQLiteDatabase database() {
    if(store==null)
        store=new Store(Applic.app);
    return store.getWritableDatabase();
    }

/** Doses of the same pump that wait for a confirmed one. None when this one came before, because then it already took its place. */
static private List<AapsEntry> unconfirmed(SQLiteDatabase db,AapsEntry entry) {
    if(entry.temporary||entry.pump.isEmpty())
        return Collections.emptyList();
    try(Cursor c=db.query("entry",null,"id=?",new String[]{entry.key},null,null,null)) {
        if(c.moveToFirst())
            return Collections.emptyList();
        }
    try(Cursor c=db.query("entry",null,"unconfirmed=? AND time>=? AND time<=?",new String[]{entry.pump,
            String.valueOf(entry.time-AapsEntry.CONFIRMED_WITHIN),String.valueOf(entry.time+AapsEntry.CONFIRMED_WITHIN)},null,null,null)) {
        return read(c);
        }
    }
static private List<AapsEntry> read(Cursor c) {
    final var all=new ArrayList<AapsEntry>();
    while(c.moveToNext())
        all.add(new AapsEntry(c.getString(0),c.getLong(1),c.getFloat(2),c.getInt(3)!=0,c.getInt(4)!=0,true));
    return all;
    }

static void save(List<AapsEntry> entries) {
    if(entries.isEmpty())
        return;
    final var db=database();
    db.beginTransaction();
    try {
        for(var entry:entries) {
            final var replaced=AapsEntry.replacedBy(entry,unconfirmed(db,entry));
            if(replaced!=null)
                db.delete("entry","id=?",new String[]{replaced.key});
            if(!entry.valid) {
                db.delete("entry","id=?",new String[]{entry.key});
                continue;
                }
            final var row=new ContentValues();
            row.put("id",entry.key);
            row.put("time",entry.time);
            row.put("amount",entry.amount);
            row.put("insulin",entry.insulin?1:0);
            row.put("automatic",entry.automatic?1:0);
            row.put("unconfirmed",entry.temporary?entry.pump:null);
            db.insertWithOnConflict("entry",null,row,SQLiteDatabase.CONFLICT_REPLACE);
            }
        db.delete("entry","time<?",new String[]{String.valueOf(System.currentTimeMillis()/1000L-KEEP_DAYS*86400L)});
        db.setTransactionSuccessful();
        }
    finally {
        db.endTransaction();
        }
    ++changes;
    }

/** Doses and carbs between two moments in seconds, latest first. */
public static List<AapsEntry> entries(long startsec,long endsec,boolean withAutomatic,int max) {
    if(!isOn())
        return Collections.emptyList();
    try(Cursor c=database().query("entry",null,"time>=? AND time<=?"+(withAutomatic?"":" AND automatic=0"),
            new String[]{String.valueOf(startsec),String.valueOf(endsec)},null,null,"time DESC",String.valueOf(max))) {
        return read(c);
        }
    catch(RuntimeException e) {
        Log.stack(LOG_ID,"entries",e);
        return Collections.emptyList();
        }
    }
}
