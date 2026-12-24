package standin;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;

public class Receiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if ("tk.glucodata.test.FORWARD".equals(intent.getAction())) {
            Intent out = new Intent(intent.getStringExtra("action")).addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES).putExtras(intent.getBundleExtra("extras"));
            // AAPS also looks up the apps that listen, and sends to each of them.
            for (ResolveInfo app : context.getPackageManager().queryBroadcastReceivers(out, 0))
                context.sendBroadcast(new Intent(out).setPackage(app.activityInfo.packageName));
            return;
        }
        context.sendBroadcast(new Intent("tk.glucodata.test.ECHO").setPackage("tk.glucodata.debug").putExtras(intent));
    }
}
