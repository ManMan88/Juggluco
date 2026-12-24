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

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.view.ViewGroup;

import tk.glucodata.ui.PageStack;
import tk.glucodata.ui.Shell;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

/**
 * Calls from the activity to the tabbed screens of tk.glucodata.ui.
 * The screens lie over the graph of GlucoseCurve, and the older screens open on top of them.
 */
public class NewUi {
static final private String LOG_ID="NewUi";
static final int NO_ORIENTATION=Integer.MIN_VALUE;
static private Shell shell=null;
/** Survives the recreation of the activity after a change of theme. */
static private PageStack pages=new PageStack();

static public SharedPreferences prefs() {
    return Applic.app.getSharedPreferences("ui",Context.MODE_PRIVATE);
    }
static public boolean enabled() {
    return prefs().getBoolean("tabs",true);
    }
static public boolean sideGraph() {
    return prefs().getBoolean("side",true);
    }
static public void setSideGraph(MainActivity act,boolean val) {
    prefs().edit().putBoolean("side",val).apply();
    act.applyScreenOrientation(act.getResources().getConfiguration());
    }

static public void setEnabled(MainActivity act,boolean val) {
    prefs().edit().putBoolean("tabs",val).apply();
    pages=new PageStack();
    if(!val)
        act.showui=false;
    act.recreate();
    }

static void attach(MainActivity act) {
    if(!enabled()||!Applic.Nativesloaded)
        return;
    try {
        shell=new Shell(act,pages);
        act.addContentView(shell,new ViewGroup.LayoutParams(MATCH_PARENT,MATCH_PARENT));
        act.applyScreenOrientation(act.getResources().getConfiguration());
        if(prefs().getBoolean("welcome",false))
            shell.welcome();
        }
    catch(Throwable th) {
        // The graph below has everything that is needed.
        Log.stack(LOG_ID,"attach",th);
        shell=null;
        }
    }
static void detach(Activity act) {
    if(shell!=null&&shell.getContext()==act) {
        shell.stop();
        shell=null;
        }
    }
static void started(MainActivity act) {
    if(shell!=null&&shell.getContext()==act)
        shell.start();
    }
/** An activity can stop after the one that replaces it has started. */
static void stopped(MainActivity act) {
    if(shell!=null&&shell.getContext()==act)
        shell.stop();
    }
static void configurationChanged(MainActivity act) {
    if(shell!=null)
        shell.rebuild();
    }
static boolean back() {
    return shell!=null&&shell.back();
    }
/** Shows the steps for a first start instead of the older introduction. */
static boolean welcome() {
    if(shell==null)
        return false;
    prefs().edit().putBoolean("welcome",true).apply();
    shell.welcome();
    return true;
    }
static public void welcomed() {
    prefs().edit().putBoolean("welcome",false).apply();
    }
/** The unit is asked in the steps for a first start. */
static boolean needsUnit() {
    final int unit=Natives.getunit();
    return unit!=1&&unit!=2&&welcome();
    }
static int orientation() {
    if(shell==null||shell.isAway())
        return NO_ORIENTATION;
    return sideGraph()?ActivityInfo.SCREEN_ORIENTATION_FULL_USER:ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
    }
/** True when the banner of the tabs shows the alarm, so that no dialog is needed. */
static boolean showsAlarm() {
    return shell!=null&&shell.isInFront();
    }
}
