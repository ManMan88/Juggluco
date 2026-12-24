package tk.glucodata.ui;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;

/** Lets tests of other packages open a page. */
public final class TestDoor {
    private TestDoor() {}

    public static void open(Activity activity, String page) {
        Shell shell = find(activity.findViewById(android.R.id.content));
        if (PageStack.isTab(page)) {
            shell.pages.tab(page);
            shell.render();
        } else shell.open(page);
    }

    private static Shell find(View view) {
        if (view instanceof Shell) return (Shell) view;
        if (view instanceof ViewGroup)
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                Shell found = find(((ViewGroup) view).getChildAt(i));
                if (found != null) return found;
            }
        return null;
    }
}
