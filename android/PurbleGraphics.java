package org.popcap.bridge;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import java.util.Locale;

/** Android image codecs and text services used by the Win32 translation layer.
 * The Java side never receives a guest address, a path, or an activity instance. */
final class PurbleGraphics {
    private PurbleGraphics() {}
    static native void bind();
    static int[] analyze(String text) { return PurbleText.analyze(text); }
    static int[] dialog(int[] ids,String[] text) { return PurbleDialogs.ask(ids,text); }
    static int currentPolicy() { return PurblePolicy.check(); }
    private static final int MAX_PIXELS = 16 * 1024 * 1024;
    static int[] decode(byte[] data) {
        if (data == null || data.length == 0) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        o.inScaled = false;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (o.outWidth <= 0 || o.outHeight <= 0 || o.outWidth > 8192 || o.outHeight > 8192 ||
                (long)o.outWidth * o.outHeight > MAX_PIXELS) return null;
        o.inJustDecodeBounds = false;
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        o.inPremultiplied = false;
        Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (b == null) return null;
        try {
            final int w = b.getWidth(), h = b.getHeight();
            if (w <= 0 || h <= 0 || (long)w * h > MAX_PIXELS) return null;
            int[] result = new int[2 + w * h];
            result[0] = w; result[1] = h;
            b.getPixels(result, 2, w, 0, 0, w, h);
            return result;
        } finally { b.recycle(); }
    }
    private static Paint font(String face, int size, int style) {
        String name = face == null ? "" : face.toLowerCase(Locale.ROOT);
        String family = name.contains("courier") || name.contains("mono") ? "monospace" :
                name.contains("times") || name.contains("georgia") ? "serif" :
                name.contains("comic") ? "casual" : "sans-serif";
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(Typeface.create(family, style & 3));
        p.setTextSize(Math.max(1, Math.min(512, size)));
        p.setUnderlineText((style & 4) != 0);
        p.setStrikeThruText((style & 8) != 0);
        return p;
    }
    static int[] widths(String face, int size, int style, String glyphs) {
        if(glyphs==null || glyphs.length()>65535)return null;
        int n=glyphs.length();
        int[] result=new int[n*3];
        Paint p=font(face,size,style);
        android.graphics.Rect box=new android.graphics.Rect();
        for(int i=0;i<n;i++){
            p.getTextBounds(glyphs,i,i+1,box);
            int advance=Math.round(p.measureText(glyphs,i,i+1));
            result[3*i]=box.left;
            result[3*i+1]=Math.max(box.width(),0);
            result[3*i+2]=advance-result[3*i]-result[3*i+1];
        }
        return result;
    }
    static int[] coverage(String face, int size, int style, String text) {
        Paint p=font(face,size,style);
        int[] result=new int[text.length()];
        for(int i=0;i<result.length;i++)
            result[i]=p.hasGlyph(text.substring(i,i+1))?1:0;
        return result;
    }
    static int[] measure(String face, int size, int style, String text) {
        Paint p = font(face, size, style);
        Paint.FontMetricsInt fm = p.getFontMetricsInt();
        int n = text == null ? 0 : text.length();
        int[] out = new int[8 + n];
        out[0] = -fm.ascent; out[1] = fm.descent; out[2] = fm.leading;
        out[3] = Math.round(p.measureText("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz") / 52f);
        out[4] = Math.round(p.measureText("W")); out[5] = -fm.top; out[6] = fm.bottom;
        if (n > 0) {
            out[7] = Math.round(p.measureText(text));
            float[] widths = new float[n];
            p.getTextWidths(text, widths);
            float pen = 0;
            int old = 0;
            for (int i = 0; i < n; ++i) {
                pen += widths[i];
                int end = Math.round(pen);
                out[8+i] = end - old;
                old = end;
            }
        }
        return out;
    }
    static int[] glyphs(String face, int size, int style, String text, int color, int width, int height) {
        if (text == null || width < 1 || height < 1 || (long)width * height > MAX_PIXELS) return null;
        Paint p = font(face, size, style);
        p.setColor(color);
        Bitmap b = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        try {
            Canvas c = new Canvas(b);
            c.drawText(text, 0, -p.getFontMetricsInt().ascent, p);
            int[] out = new int[width * height];
            b.getPixels(out, 0, width, 0, 0, width, height);
            return out;
        } finally { b.recycle(); }
    }
}
