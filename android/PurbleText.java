package org.popcap.bridge;

import java.text.Bidi;
import java.text.BreakIterator;
import java.util.Locale;

/** UTF-16 grapheme, word and wrapping boundaries for the game's English MUI.
 * Each character includes the Unicode script and embedding level for run
 * segmentation, not a glyph index. Android Paint still performs shaping. */
final class PurbleText {
    private PurbleText() {}
    private static void add(int[] data, String text, BreakIterator it, int mask) {
        it.setText(text);
        for(int i=it.first();i!=BreakIterator.DONE;i=it.next()){
            if (i<data.length && (i!=0 || mask!=1)) data[i]|=mask;
        }
    }
    static int[] analyze(String text) {
        int[] data=new int[text.length()];
        if (data.length==0) return data;
        Bidi order=new Bidi(text,Bidi.DIRECTION_LEFT_TO_RIGHT);
        add(data,text,BreakIterator.getLineInstance(Locale.US),1);
        add(data,text,BreakIterator.getCharacterInstance(Locale.US),4);
        add(data,text,BreakIterator.getWordInstance(Locale.US),8);
        int script=0;
        for (int i=0;i<data.length;){
            int cp=text.codePointAt(i);
            Character.UnicodeScript found=Character.UnicodeScript.of(cp);
            if (found!=Character.UnicodeScript.COMMON &&
                    found!=Character.UnicodeScript.INHERITED &&
                    found!=Character.UnicodeScript.UNKNOWN) script=1+found.ordinal();
            int level=Math.min(order.getLevelAt(i),31);
            int tag=(level<<20)|((script&1023)<<8);
            if(Character.isWhitespace(cp)||Character.isSpaceChar(cp)) data[i]|=2;
            if(cp>=0xd800 && cp<=0xdfff) data[i]|=16;
            data[i]|=tag;
            if(Character.charCount(cp)==2)data[++i]=tag;
            ++i;
        }
        return data;
    }
}
