package io.github.voidpassenger.controllerc6k;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.function.Consumer;

final class ArtworkCrop extends View {
    private final Bitmap image;
    private final int background;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final ScaleGestureDetector pinch;
    private final float fit;
    private float x, y, zoom = 1, lastX, lastY;
    private SeekBar bar;

    ArtworkCrop(MainActivity app, LinearLayout body, Bitmap image, String brand, Consumer<Bitmap> done) {
        super(app);
        this.image = image;
        background = AppArtwork.background(brand);
        fit = Math.min(640f/image.getWidth(), 360f/image.getHeight());
        setContentDescription(app.getString(R.string.crop_area));
        setBackground(app.shape(background, 16, 0));
        setClipToOutline(true);
        body.addView(this, new LinearLayout.LayoutParams(-1,-2));
        app.paragraph(body, app.getString(R.string.crop_help));
        float fill = Math.max(640f/image.getWidth(),360f/image.getHeight())/fit;
        int max = Math.max(450, Math.min(1600, (int)Math.ceil(fill*100)));
        bar = ButtonStyle.slider(app, body, "Zoom", 100, max, 100, percent -> {
            zoom = percent/100f;
            constrain();
            invalidate();
        });
        pinch = new ScaleGestureDetector(app, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            private float start;
            @Override public boolean onScaleBegin(ScaleGestureDetector detector) { start = zoom; return true; }
            @Override public boolean onScale(ScaleGestureDetector detector) {
                start *= detector.getScaleFactor();
                bar.setProgress(Math.round(start*100)-100);
                return true;
            }
        });
        LinearLayout options = app.row();
        body.addView(options);
        TextView contain = app.pill(app.getString(R.string.fit), app.palette().panel(), app.palette().text(), 14);
        TextView cover = app.pill(app.getString(R.string.fill), app.palette().panel(), app.palette().text(), 14);
        app.addCell(options, contain, 46, true);
        app.addCell(options, cover, 46, false);
        app.click(contain, app.getString(R.string.fit), () -> { x=y=0; bar.setProgress(0); invalidate(); });
        app.click(cover, app.getString(R.string.fill), () -> { x=y=0; bar.setProgress((int)Math.ceil(fill*100)-100); invalidate(); });
        app.link(body, app.getString(R.string.save_image), () -> {
            Bitmap result = Bitmap.createBitmap(640,360,Bitmap.Config.ARGB_8888);
            drawImage(new Canvas(result));
            done.accept(result);
        });
    }

    @Override protected void onMeasure(int width, int height) {
        int w = MeasureSpec.getSize(width);
        setMeasuredDimension(w, Math.round(w*9f/16));
    }

    private void drawImage(Canvas canvas) {
        float w = image.getWidth()*zoom*fit/2, h = image.getHeight()*zoom*fit/2;
        canvas.drawColor(background);
        canvas.drawBitmap(image, null, new RectF(320+x-w,180+y-h,320+x+w,180+y+h),paint);
    }

    private void constrain() {
        float dx = Math.abs(image.getWidth()*zoom*fit/2-320);
        float dy = Math.abs(image.getHeight()*zoom*fit/2-180);
        x=Math.max(-dx,Math.min(dx,x));
        y=Math.max(-dy,Math.min(dy,y));
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.save();
        canvas.scale(getWidth()/640f, getHeight()/360f);
        drawImage(canvas);
        canvas.restore();
    }

    @Override public boolean onTouchEvent(MotionEvent ev) {
        pinch.onTouchEvent(ev);
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> getParent().requestDisallowInterceptTouchEvent(true);
            case MotionEvent.ACTION_MOVE -> {
                if (ev.getPointerCount()==1) {
                    x += (ev.getX()-lastX)*640/getWidth();
                    y += (ev.getY()-lastY)*360/getHeight();
                    constrain();
                    invalidate();
                }
            }
            case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> getParent().requestDisallowInterceptTouchEvent(false);
        }
        int index = ev.getActionMasked()==MotionEvent.ACTION_POINTER_UP && ev.getActionIndex()==0 ? 1 : 0;
        lastX=ev.getX(index);
        lastY=ev.getY(index);
        return true;
    }
}
