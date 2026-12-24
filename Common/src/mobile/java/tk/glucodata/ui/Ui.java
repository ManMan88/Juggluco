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

package tk.glucodata.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Makes the plain views that the screens are built from. Sizes are in dp and sp. */
final class Ui {
    static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL),
            MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL), BOLD = Typeface.create("sans-serif", Typeface.BOLD);
    final Context context;
    final Palette p;
    private final float density;

    Ui(Context context, Palette palette) {
        this.context = context;
        p = palette;
        density = context.getResources().getDisplayMetrics().density;
    }

    int dp(float dp) {
        return Math.round(dp * density);
    }

    String str(int res, Object... args) {
        return context.getString(res, args);
    }

    TextView text(CharSequence text, float sp, Typeface face, int color) {
        // Without the style of the theme, because the older screens have dozens of them.
        TextView view = new TextView(context, null, 0, 0);
        view.setText(text);
        view.setTextSize(sp);
        view.setTypeface(face);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        view.setTextDirection(View.TEXT_DIRECTION_LOCALE);
        view.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        return view;
    }

    TextView oneLine(TextView view) {
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        return view;
    }

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    LinearLayout row() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        layout.setBaselineAligned(false);
        return layout;
    }

    static LinearLayout.LayoutParams wide() {
        return new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
    }

    static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
    }

    static LinearLayout.LayoutParams share(float weight) {
        return new LinearLayout.LayoutParams(0, WRAP_CONTENT, weight);
    }

    LinearLayout.LayoutParams top(LinearLayout.LayoutParams params, float dp) {
        params.topMargin = dp(dp);
        return params;
    }

    LinearLayout.LayoutParams start(LinearLayout.LayoutParams params, float dp) {
        params.setMarginStart(dp(dp));
        return params;
    }

    GradientDrawable shape(int color, float radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    Drawable touchable(Drawable content, float radius) {
        int ripple = p.dark ? 0x33FFFFFF : 0x1F0E2128;
        return new RippleDrawable(ColorStateList.valueOf(ripple), content, shape(0xFFFFFFFF, radius));
    }

    ImageView icon(String path, int color, float size) {
        ImageView view = new ImageView(context);
        view.setImageDrawable(new Icon(path, color, dp(size), 1.8f));
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
    }

    /** Makes a view work and announce itself as a button. */
    <V extends View> V button(V view, final Runnable action) {
        view.setClickable(true);
        view.setFocusable(true);
        view.setOnClickListener(v -> action.run());
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
                if (host.isSelected()) info.setSelected(true);
            }
        });
        return view;
    }

    TextView pill(CharSequence label, float sp, float height, int background, int color, Runnable action) {
        TextView view = oneLine(text(label, sp, MEDIUM, color));
        view.setGravity(Gravity.CENTER);
        view.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        view.setMinHeight(dp(height));
        view.setPadding(dp(14), 0, dp(14), 0);
        view.setBackground(touchable(shape(background, height / 2), height / 2));
        return button(view, action);
    }

    TextView primary(CharSequence label, Runnable action) {
        TextView view = pill(label, 17, 56, p.accent, p.onAccent, action);
        view.setTypeface(BOLD);
        return view;
    }

    void enable(View view, boolean on) {
        view.setEnabled(on);
        view.setAlpha(on ? 1f : 0.45f);
    }

    View iconButton(String path, int description, int color, Runnable action) {
        ImageView view = icon(path, color, 24);
        view.setScaleType(ImageView.ScaleType.CENTER);
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        view.setContentDescription(str(description));
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        view.setBackground(touchable(null, 24));
        return button(view, action);
    }

    LinearLayout card() {
        LinearLayout card = column();
        card.setBackground(shape(p.surface, 20));
        card.setClipToOutline(true);
        return card;
    }

    interface Pick {
        void picked(int index);
    }

    /** Choices next to each other, of which one is on. */
    LinearLayout segments(CharSequence[] labels, int selected, int background, float height, boolean fill, Pick pick) {
        LinearLayout row = row();
        if (background != 0) row.setBackground(shape(background, height / 2));
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            boolean on = i == selected;
            TextView view = pill(labels[i], 14, height, on ? p.accent : 0, on ? p.onAccent : p.muted, () -> pick.picked(index));
            view.setPadding(dp(fill ? 4 : 12), 0, dp(fill ? 4 : 12), 0);
            view.setSelected(on);
            row.addView(view, fill ? share(1) : wrap());
        }
        return row;
    }

    View divider() {
        View line = new View(context);
        line.setBackgroundColor(p.line);
        line.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, Math.max(1, dp(1))));
        return line;
    }

    static void clear(View view) {
        if (view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
    }
}
