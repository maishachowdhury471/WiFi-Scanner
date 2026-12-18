package com.maisha.wifiscanner.app;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;

import androidx.appcompat.widget.AppCompatButton;
import androidx.core.view.ViewCompat;

/**
 * Button whose start icon and label are centered as one group.
 * A plain Button centers only the text, so icon + label looks shifted
 * right of center. Balancing the end padding by the icon width plus
 * drawable padding makes the whole group sit exactly in the middle,
 * at any width, font scale, or language.
 */
public class IconButton extends AppCompatButton {

    public IconButton(Context context) {
        super(context);
    }

    public IconButton(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public IconButton(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        Drawable[] drawables = getCompoundDrawablesRelative();
        Drawable start = drawables[0];
        if (start != null) {
            int iconWidth = start.getBounds().width();
            if (iconWidth <= 0) iconWidth = start.getIntrinsicWidth();
            int startPad = ViewCompat.getPaddingStart(this);
            int wantedEndPad = startPad + iconWidth + getCompoundDrawablePadding();
            if (ViewCompat.getPaddingEnd(this) != wantedEndPad) {
                ViewCompat.setPaddingRelative(this, startPad, getPaddingTop(),
                        wantedEndPad, getPaddingBottom());
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }
}
